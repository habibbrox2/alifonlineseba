<?php

declare(strict_types=1);

namespace App\Web\Api\Admin;

use App\Auth\Identity;
use App\Repository\ActivityLogRepository;
use App\Repository\UserRepository;
use App\Service\Api;
use App\Service\PermissionService;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;

final readonly class AdminUsersApiAction
{
    private const PER_PAGE = 15;

    public function __construct(
        private UserRepository $users,
        private PermissionService $permissions,
        private ActivityLogRepository $logs,
    ) {}

    public function __invoke(ServerRequestInterface $request): ResponseInterface
    {
        /** @var Identity $identity */
        $identity = $request->getAttribute('identity');
        if (!$this->permissions->canAccessRoute($identity, 'admin-users')) {
            return Api::forbidden();
        }

        if ($request->getMethod() === 'POST') {
            return $this->handlePost((array) $request->getParsedBody(), $identity);
        }

        $params = $request->getQueryParams();
        $page = max(1, (int) ($params['page'] ?? '1'));
        $q = trim((string) ($params['q'] ?? ''));
        $sort = (string) ($params['sort'] ?? 'id');
        $dir = (string) ($params['dir'] ?? 'desc');
        $deleted = match ((string) ($params['trashed'] ?? '')) {
            UserRepository::DELETED_ONLY => UserRepository::DELETED_ONLY,
            UserRepository::DELETED_ALL => UserRepository::DELETED_ALL,
            default => UserRepository::DELETED_EXCLUDE,
        };

        $data = $this->users->paginate($page, self::PER_PAGE, $q, $sort, $dir, $deleted);

        return Api::ok([
            // paginate() runs SELECT *; a credential hash has no business in
            // a JSON response no matter how trusted the caller is.
            'rows' => array_map(static fn (array $row): array => array_diff_key(
                $row,
                array_flip(['password_hash', 'remember_token']),
            ), $data['rows']),
            'total' => $data['total'],
            'page' => $page,
            'perPage' => self::PER_PAGE,
            'trashedCount' => $this->users->countTrashed(),
        ]);
    }

    /** @param array<string, mixed> $input */
    private function handlePost(array $input, Identity $identity): ResponseInterface
    {
        $action = (string) ($input['do'] ?? '');

        if ($action === 'create') {
            if (!$this->permissions->canAccessRoute($identity, 'admin-user-create')) {
                return Api::forbidden('আপনার ইউজার তৈরি করার অনুমতি নেই।');
            }
            return $this->createUser($input, $identity);
        }

        if ($action === 'restore_all') {
            if (!$this->permissions->canAccessRoute($identity, 'admin-user-restore')) {
                return Api::forbidden('আপনার এই অ্যাকশন করার অনুমতি নেই।');
            }
            return $this->restoreAllUsers($identity);
        }

        $userId = (int) ($input['user_id'] ?? 0);
        if ($userId <= 0) {
            return Api::fail('ইউজার আইডি প্রয়োজন।');
        }

        $row = $this->users->findById($userId, $action === 'restore');
        if ($row === null) {
            return Api::fail('ইউজারটি পাওয়া যায়নি।', [], 404);
        }

        // RBAC: check if current user can manage the target user
        if (!$identity->canManageRole((string) $row['role'])) {
            return Api::forbidden('এই ভূমিকার অ্যাকাউন্ট পরিবর্তন করার অনুমতি নেই।');
        }

        return match ($action) {
            'toggle' => $this->checkPermission($identity, 'admin-user-status-update')
                ? $this->toggleUser($userId, $row, $identity)
                : Api::forbidden('আপনার এই অ্যাকশন করার অনুমতি নেই।'),
            'role' => $this->checkPermission($identity, 'admin-user-role-update')
                ? $this->changeRole($userId, $row, $input, $identity)
                : Api::forbidden('আপনার এই অ্যাকশন করার অনুমতি নেই।'),
            'reset' => $this->checkPermission($identity, 'admin-user-password-reset')
                ? $this->resetPassword($userId, $row, $identity)
                : Api::forbidden('আপনার এই অ্যাকশন করার অনুমতি নেই।'),
            'delete' => $this->checkPermission($identity, 'admin-user-delete')
                ? $this->deleteUser($userId, $row, $identity)
                : Api::forbidden('আপনার এই অ্যাকশন করার অনুমতি নেই।'),
            'restore' => $this->checkPermission($identity, 'admin-user-restore')
                ? $this->restoreUser($userId, $row, $identity)
                : Api::forbidden('আপনার এই অ্যাকশন করার অনুমতি নেই।'),
            default => Api::fail('অজানা অ্যাকশন।'),
        };
    }

    /** @param array<string, mixed> $input */
    private function createUser(array $input, Identity $identity): ResponseInterface
    {
        $username = trim((string) ($input['username'] ?? ''));
        $phone = trim((string) ($input['phone'] ?? ''));
        $password = (string) ($input['password'] ?? '');
        $fullName = trim((string) ($input['full_name'] ?? ''));

        $errors = [];
        if (!preg_match('/^[a-zA-Z0-9._-]{3,32}$/', $username)) {
            $errors[] = 'ইউজারনেম ৩–৩২ অক্ষরের হতে হবে (a-z, 0-9, . _ -)।';
        }
        if ($this->users->usernameExists($username)) {
            $errors[] = 'এই ইউজারনেম আগে থেকেই আছে।';
        }
        if (!preg_match('/^01[3-9][0-9]{8}$/', $phone)) {
            $errors[] = 'সঠিক ১১ ডিজিটের মোবাইল নম্বর দিন (যেমন 01712345678)।';
        }
        if ($this->users->phoneExists($phone)) {
            $errors[] = 'এই নম্বরে অ্যাকাউন্ট আছে।';
        }
        if (strlen($password) < 8) {
            $errors[] = 'পাসওয়ার্ড কমপক্ষে ৮ অক্ষরের হতে হবে।';
        }

        if ($errors !== []) {
            return Api::fail(implode(' ', $errors), $errors);
        }

        $role = in_array($input['role'] ?? '', ['user', 'staff', 'admin'], true) ? $input['role'] : 'user';
        $id = $this->users->create([
            'full_name' => $fullName === '' ? null : mb_substr($fullName, 0, 120),
            'username' => $username,
            'phone' => $phone,
            'email' => trim((string) ($input['email'] ?? '')) ?: null,
            'password_hash' => password_hash($password, PASSWORD_DEFAULT),
            'role' => $role,
            'balance' => max(0, (float) ($input['balance'] ?? 0)),
        ]);

        $this->logs->create([
            'user_id' => (int) $identity->id,
            'action' => 'admin.user.created',
            'description' => "User '{$username}' created with role '{$role}'",
            'metadata' => ['user_id' => $id, 'role' => $role],
        ]);

        return Api::ok([
            'user_id' => $id,
            'message' => "ইউজার '{$username}' তৈরি হয়েছে।",
        ]);
    }

    /** @param array<string, mixed> $row */
    private function toggleUser(int $userId, array $row, Identity $identity): ResponseInterface
    {
        if ($userId === (int) $identity->id) {
            return Api::fail('নিজের অ্যাকাউন্ট ব্লক করতে পারবেন না।');
        }
        if ($row['role'] === 'superadmin' && $row['status'] === 'active' && !$this->users->hasOtherSuperAdmin($userId)) {
            return Api::fail('শেষ সুপারএডমিনকে ব্লক করা যাবে না।');
        }

        $next = $row['status'] === 'active' ? 'disabled' : 'active';
        $this->users->update($userId, ['status' => $next]);
        $this->logs->create([
            'user_id' => (int) $identity->id,
            'action' => 'admin.user.status_updated',
            'description' => "User '{$row['username']}' status changed to '{$next}'",
            'metadata' => ['user_id' => $userId, 'status' => $next],
        ]);

        return Api::ok(['message' => 'ইউজার আপডেট হয়েছে।']);
    }

    /**
     * @param array<string, mixed> $row
     * @param array<string, mixed> $input
     */
    private function changeRole(int $userId, array $row, array $input, Identity $identity): ResponseInterface
    {
        if ($userId === (int) $identity->id) {
            return Api::fail('নিজের রোল পরিবর্তন করতে পারবেন না।');
        }

        $allowedRoles = ['user', 'staff', 'admin'];
        if ($identity->isSuperAdmin()) {
            $allowedRoles[] = 'superadmin';
        }
        $role = in_array($input['role'] ?? '', $allowedRoles, true) ? (string) $input['role'] : 'user';
        if ($row['role'] === 'superadmin' && $role !== 'superadmin' && !$this->users->hasOtherSuperAdmin($userId)) {
            return Api::fail('শেষ সুপারএডমিনের রোল নামানো যাবে না।');
        }

        $this->users->update($userId, ['role' => $role]);
        $this->logs->create([
            'user_id' => (int) $identity->id,
            'action' => 'admin.user.role_updated',
            'description' => "User '{$row['username']}' role changed to '{$role}'",
            'metadata' => ['user_id' => $userId, 'role' => $role],
        ]);

        return Api::ok(['message' => 'রোল আপডেট হয়েছে।']);
    }

    /** @param array<string, mixed> $row */
    private function resetPassword(int $userId, array $row, Identity $identity): ResponseInterface
    {
        $temporary = self::generatePassword();
        $this->users->update($userId, [
            'password_hash' => password_hash($temporary, PASSWORD_DEFAULT),
        ]);
        $this->logs->create([
            'user_id' => (int) $identity->id,
            'action' => 'admin.user.password_reset',
            'description' => "Temporary password issued for '{$row['username']}'",
            'metadata' => ['user_id' => $userId],
        ]);

        return Api::ok([
            'temporary_password' => $temporary,
            'message' => 'পাসওয়ার্ড রিসেট হয়েছে।',
        ]);
    }

    /** @param array<string, mixed> $row */
    private function deleteUser(int $userId, array $row, Identity $identity): ResponseInterface
    {
        if ($userId === (int) $identity->id) {
            return Api::fail('নিজের অ্যাকাউন্ট মুছতে পারবেন না।');
        }
        if (in_array($row['role'], ['admin', 'superadmin'], true)) {
            return Api::fail('অ্যাডমিন অ্যাকাউন্ট মুছতে পারবেন না — আগে রোল বদলান।');
        }
        if ($row['deleted_at'] !== null) {
            return Api::fail('ইউজারটি ইতিমধ্যে ট্র্যাশে আছে।');
        }
        if (!$this->users->softDelete($userId)) {
            return Api::fail('ইউজারটি মুছে ফেলা যায়নি।');
        }

        $this->logs->create([
            'user_id' => (int) $identity->id,
            'action' => 'admin.user.deleted',
            'description' => "User '{$row['username']}' moved to trash",
            'metadata' => ['user_id' => $userId],
        ]);

        return Api::ok(['message' => "ইউজার '{$row['username']}' ট্র্যাশে পাঠানো হয়েছে।"]);
    }

    /** @param array<string, mixed> $row */
    private function restoreUser(int $userId, array $row, Identity $identity): ResponseInterface
    {
        if ($row['deleted_at'] === null) {
            return Api::fail('ট্র্যাশে থাকা ইউজারটি পাওয়া যায়নি।');
        }
        if (!$this->users->restore($userId)) {
            return Api::fail('ইউজারটি রিস্টোর করা যায়নি।');
        }

        $this->logs->create([
            'user_id' => (int) $identity->id,
            'action' => 'admin.user.restored',
            'description' => "User '{$row['username']}' restored from trash",
            'metadata' => ['user_id' => $userId],
        ]);

        return Api::ok(['message' => "ইউজার '{$row['username']}' ফিরিয়ে আনা হয়েছে।"]);
    }

    private function restoreAllUsers(Identity $identity): ResponseInterface
    {
        $count = $this->users->restoreAll();

        if ($count === 0) {
            return Api::fail('ট্র্যাশে কোনো ইউজার নেই।');
        }

        $this->logs->create([
            'user_id' => (int) $identity->id,
            'action' => 'admin.user.restored_all',
            'description' => "{$count} trashed users restored",
            'metadata' => ['count' => $count],
        ]);

        return Api::ok(['message' => "{$count} জন ইউজার ফিরিয়ে আনা হয়েছে।"]);
    }

    /** Ambiguous glyphs (0/O, 1/l) are left out so the value can be read aloud. */
    private static function generatePassword(int $length = 14): string
    {
        $alphabet = 'abcdefghijkmnopqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789!@#$%';
        $max = strlen($alphabet) - 1;
        $password = '';

        for ($i = 0; $i < $length; $i++) {
            $password .= $alphabet[random_int(0, $max)];
        }

        return $password;
    }

    private function checkPermission(Identity $identity, string $permission): bool
    {
        return $this->permissions->canAccessRoute($identity, $permission);
    }
}
