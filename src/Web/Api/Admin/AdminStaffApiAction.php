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

final readonly class AdminStaffApiAction
{
    private const PER_PAGE = 20;

    public function __construct(
        private UserRepository $users,
        private PermissionService $permissions,
        private ActivityLogRepository $logs,
    ) {}

    public function __invoke(ServerRequestInterface $request): ResponseInterface
    {
        /** @var Identity $identity */
        $identity = $request->getAttribute('identity');
        if (!$this->permissions->canAccessRoute($identity, 'admin-staff')) {
            return Api::forbidden();
        }

        if ($request->getMethod() === 'POST') {
            return $this->handlePost((array) $request->getParsedBody(), $identity);
        }

        $params = $request->getQueryParams();
        $page = max(1, (int) ($params['page'] ?? '1'));
        $q = trim((string) ($params['q'] ?? ''));
        $sort = (string) ($params['sort'] ?? 'role');
        $dir = (string) ($params['dir'] ?? 'asc');
        $trashed = match ((string) ($params['trashed'] ?? '')) {
            UserRepository::DELETED_ONLY => UserRepository::DELETED_ONLY,
            UserRepository::DELETED_ALL => UserRepository::DELETED_ALL,
            default => UserRepository::DELETED_EXCLUDE,
        };

        $data = $this->users->paginateStaff($page, self::PER_PAGE, $q, $sort, $dir, $trashed);

        return Api::ok([
            'rows' => array_map(static fn (array $row): array => array_diff_key(
                $row,
                array_flip(['password_hash', 'remember_token']),
            ), $data['rows']),
            'total' => $data['total'],
            'page' => $page,
            'perPage' => self::PER_PAGE,
            'q' => $q,
            'trashedCount' => $this->users->countTrashed(),
        ]);
    }

    /** @param array<string, mixed> $input */
    private function handlePost(array $input, Identity $identity): ResponseInterface
    {
        $action = (string) ($input['do'] ?? '');
        $userId = (int) ($input['user_id'] ?? 0);
        if ($userId <= 0) {
            return Api::fail('স্টাফ ইউজার আইডি প্রয়োজন।');
        }

        $row = $this->users->findById($userId);
        if ($row === null) {
            return Api::fail('ইউজারটি পাওয়া যায়নি।', [], 404);
        }

        if (!in_array($row['role'], ['admin', 'staff', 'superadmin'], true)) {
            return Api::fail('এই অ্যাকাউন্টটি স্টাফ নয়।');
        }

        if ($userId === (int) $identity->id) {
            return Api::fail('নিজের অ্যাকাউন্ট এখানে পরিবর্তন করতে পারবেন না।');
        }

        if (!$identity->canManageRole((string) $row['role'])) {
            return Api::forbidden('এই ভূমিকার অ্যাকাউন্ট পরিবর্তন করার অনুমতি নেই।');
        }

        return match ($action) {
            'reset' => $this->permissions->canAccessRoute($identity, 'admin-staff-password-reset')
                ? $this->resetPassword($userId, $row, $identity)
                : Api::forbidden('আপনার এই অ্যাকশন করার অনুমতি নেই।'),
            'toggle' => $this->permissions->canAccessRoute($identity, 'admin-staff-status-update')
                ? $this->toggleStatus($userId, $row, $identity)
                : Api::forbidden('আপনার এই অ্যাকশন করার অনুমতি নেই।'),
            'role' => $this->permissions->canAccessRoute($identity, 'admin-staff-role-update')
                ? $this->changeRole($userId, $row, $input, $identity)
                : Api::forbidden('আপনার এই অ্যাকশন করার অনুমতি নেই।'),
            default => Api::fail('অজানা অ্যাকশন।'),
        };
    }

    /** @param array<string, mixed> $row */
    private function resetPassword(int $userId, array $row, Identity $identity): ResponseInterface
    {
        if ($row['role'] === 'superadmin' && !$this->users->hasOtherSuperAdmin($userId)) {
            return Api::fail('শেষ সুপারএডমিনের পাসওয়ার্ড রিসেট করা যাবে না।');
        }

        $temporary = self::generatePassword();
        $this->users->update($userId, [
            'password_hash' => password_hash($temporary, PASSWORD_DEFAULT),
        ]);
        $this->logs->create([
            'user_id' => (int) $identity->id,
            'action' => 'admin.staff.password_reset',
            'description' => "Temporary password issued for staff '{$row['username']}'",
            'metadata' => ['user_id' => $userId],
        ]);

        return Api::ok([
            'temporary_password' => $temporary,
            'message' => 'পাসওয়ার্ড রিসেট হয়েছে।',
        ]);
    }

    /** @param array<string, mixed> $row */
    private function toggleStatus(int $userId, array $row, Identity $identity): ResponseInterface
    {
        if ($row['role'] === 'superadmin' && $row['status'] === 'active' && !$this->users->hasOtherSuperAdmin($userId)) {
            return Api::fail('শেষ সুপারএডমিনকে ব্লক করা যাবে না।');
        }

        $next = $row['status'] === 'active' ? 'disabled' : 'active';
        $this->users->update($userId, ['status' => $next]);
        $this->logs->create([
            'user_id' => (int) $identity->id,
            'action' => 'admin.staff.status_updated',
            'description' => "Staff '{$row['username']}' status changed to '{$next}'",
            'metadata' => ['user_id' => $userId, 'status' => $next],
        ]);

        return Api::ok(['message' => 'স্টাফ স্ট্যাটাস আপডেট হয়েছে।']);
    }

    /**
     * @param array<string, mixed> $row
     * @param array<string, mixed> $input
     */
    private function changeRole(int $userId, array $row, array $input, Identity $identity): ResponseInterface
    {
        $role = (string) ($input['role'] ?? '');
        $allowed = ['user', 'staff', 'admin'];
        if ($identity->isSuperAdmin()) {
            $allowed[] = 'superadmin';
        }
        if (!in_array($role, $allowed, true)) {
            return Api::fail('অবৈধ রোল নির্বাচন।');
        }
        if ($row['role'] === 'superadmin' && $role !== 'superadmin' && !$this->users->hasOtherSuperAdmin($userId)) {
            return Api::fail('শেষ সুপারএডমিনের রোল নামানো যাবে না।');
        }

        $this->users->update($userId, ['role' => $role]);
        $this->logs->create([
            'user_id' => (int) $identity->id,
            'action' => 'admin.staff.role_updated',
            'description' => "Staff '{$row['username']}' role changed to '{$role}'",
            'metadata' => ['user_id' => $userId, 'role' => $role],
        ]);

        return Api::ok(['message' => 'স্টাফ রোল আপডেট হয়েছে।']);
    }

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
}
