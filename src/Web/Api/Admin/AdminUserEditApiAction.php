<?php

declare(strict_types=1);

namespace App\Web\Api\Admin;

use App\Auth\Identity;
use App\Repository\ActivityLogRepository;
use App\Repository\UserRepository;
use App\Service\Api;
use App\Service\PermissionService;
use App\Service\ServiceDate;
use App\Service\UserFields;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;
use Yiisoft\Router\CurrentRoute;

final readonly class AdminUserEditApiAction
{
    public function __construct(
        private UserRepository $users,
        private ActivityLogRepository $logs,
        private PermissionService $permissions,
    ) {}

    public function __invoke(ServerRequestInterface $request, CurrentRoute $route): ResponseInterface
    {
        /** @var Identity $identity */
        $identity = $request->getAttribute('identity');
        if (!$this->permissions->canAccessRoute($identity, 'admin-user-edit')) {
            return Api::forbidden();
        }

        $id = (int) $route->getArgument('id', '0');
        $row = $id > 0 ? $this->users->findById($id, true) : null;
        if ($row === null) {
            return Api::fail('ইউজার পাওয়া যায়নি।', [], 404);
        }

        if ($id !== (int) $identity->id && !$identity->canManageRole((string) $row['role'])) {
            return Api::forbidden('এই ভূমিকার অ্যাকাউন্ট সম্পাদনার অনুমতি নেই।');
        }

        if ($request->getMethod() === 'POST') {
            $input = (array) $request->getParsedBody();
            $checked = UserFields::validate($input);
            $values = $checked['values'];
            $errors = $checked['errors'];

            if (!isset($errors['username']) && $this->users->usernameExists((string) $values['username'], $id)) {
                $errors['username'] = 'এই ইউজারনেম আগে থেকেই আছে।';
            }
            if (!isset($errors['phone']) && $this->users->phoneExists((string) $values['phone'], $id)) {
                $errors['phone'] = 'এই নম্বরে অ্যাকাউন্ট আছে।';
            }

            if ($errors !== []) {
                return Api::fail(implode(' ', array_values($errors)), $errors);
            }

            $this->users->update($id, $values);
            $this->logs->create([
                'user_id' => (int) $identity->id,
                'action' => 'admin.user.updated',
                'description' => "User '{$row['username']}' updated by admin",
                'metadata' => ['user_id' => $id],
            ]);

            $fresh = $this->users->findById($id, true) ?? array_merge($row, $values);

            return Api::ok([
                'user' => $this->cleanUser($fresh),
                'birthDateDisplay' => ServiceDate::display($fresh['date_of_birth'] ?? ''),
                'message' => 'ইউজারের তথ্য আপডেট হয়েছে।',
            ], 'ইউজারের তথ্য আপডেট হয়েছে।');
        }

        return Api::ok([
            'user' => $this->cleanUser($row),
            'birthDateDisplay' => ServiceDate::display($row['date_of_birth'] ?? ''),
        ]);
    }

    /**
     * @param array<string, mixed> $row
     * @return array<string, mixed>
     */
    private function cleanUser(array $row): array
    {
        return array_diff_key($row, array_flip(['password_hash', 'remember_token']));
    }
}
