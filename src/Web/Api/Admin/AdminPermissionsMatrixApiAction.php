<?php

declare(strict_types=1);

namespace App\Web\Api\Admin;

use App\Auth\Identity;
use App\Repository\RoleRankRepository;
use App\Service\Api;
use App\Service\PermissionService;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;

final readonly class AdminPermissionsMatrixApiAction
{
    private const ROLE_LABELS = [
        'superadmin' => 'সুপারএডমিন',
        'admin' => 'এডমিন',
        'staff' => 'স্টাফ',
        'user' => 'ব্যবহারকারী',
    ];

    public function __construct(
        private RoleRankRepository $roleRanks,
        private PermissionService $permissions,
    ) {}

    public function __invoke(ServerRequestInterface $request): ResponseInterface
    {
        /** @var Identity $identity */
        $identity = $request->getAttribute('identity');
        if (!$identity->isSuperAdmin() && !$this->permissions->canAccessRoute($identity, 'admin-permissions-matrix')) {
            return Api::forbidden();
        }

        $roleRanks = $this->roleRanks->all();
        $roles = array_keys($roleRanks);
        usort($roles, static fn (string $a, string $b): int => ($roleRanks[$b] ?? 0) <=> ($roleRanks[$a] ?? 0));

        $categories = PermissionService::getCategories();
        $actionLabels = [];
        foreach (array_keys($categories) as $category) {
            foreach (PermissionService::getActions($category) as $action => $label) {
                $actionLabels[$action] = $label;
            }
        }

        $matrix = [];
        foreach ($roles as $role) {
            $matrix[$role] = $this->permissions->getRolePermissions($role);
        }

        return Api::ok([
            'roles' => $roles,
            'roleRanks' => $roleRanks,
            'roleLabels' => self::ROLE_LABELS,
            'categoryLabels' => $categories,
            'actionLabels' => $actionLabels,
            'matrix' => $matrix,
        ]);
    }
}
