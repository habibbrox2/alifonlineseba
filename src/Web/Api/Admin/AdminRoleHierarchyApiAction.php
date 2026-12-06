<?php

declare(strict_types=1);

namespace App\Web\Api\Admin;

use App\Auth\Identity;
use App\Repository\ActivityLogRepository;
use App\Repository\RoleRankRepository;
use App\Service\Api;
use App\Service\PermissionService;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;

final readonly class AdminRoleHierarchyApiAction
{
    private const ROLE_LABELS = [
        'superadmin' => 'সুপারএডমিন',
        'admin' => 'এডমিন',
        'staff' => 'স্টাফ',
        'user' => 'ইউজার',
    ];

    public function __construct(
        private RoleRankRepository $roleRanks,
        private ActivityLogRepository $logs,
        private PermissionService $permissions,
    ) {}

    public function __invoke(ServerRequestInterface $request): ResponseInterface
    {
        /** @var Identity $identity */
        $identity = $request->getAttribute('identity');
        if (!$identity->isSuperAdmin() && !$this->permissions->canAccessRoute($identity, 'admin-role-hierarchy')) {
            return Api::forbidden();
        }

        if ($request->getMethod() === 'POST') {
            if (!$identity->isSuperAdmin() || !$this->permissions->hasPermission($identity, 'admin-role-hierarchy-update')) {
                return Api::forbidden('আপনার এই অ্যাকশন করার অনুমতি নেই।');
            }
            $input = (array) $request->getParsedBody();
            $do = (string) ($input['do'] ?? '');

            [$ok, $message] = match ($do) {
                'save_ranks' => $this->saveRanks($input, $identity),
                'reset' => $this->resetRanks($identity),
                default => [false, 'অজানা অ্যাকশন।'],
            };

            if (!$ok) {
                return Api::fail($message);
            }

            $ranks = $this->roleRanks->all();
            arsort($ranks);

            return Api::ok([
                'message' => $message,
                'ranks' => $ranks,
                'defaultRanks' => RoleRankRepository::DEFAULT_ROLE_RANK,
                'roleLabels' => self::ROLE_LABELS,
            ], $message);
        }

        $ranks = $this->roleRanks->all();
        arsort($ranks);

        return Api::ok([
            'ranks' => $ranks,
            'defaultRanks' => RoleRankRepository::DEFAULT_ROLE_RANK,
            'roleLabels' => self::ROLE_LABELS,
        ]);
    }

    /**
     * @param array<string, mixed> $input
     * @return array{0: bool, 1: string}
     */
    private function saveRanks(array $input, Identity $identity): array
    {
        $newRanks = [];
        foreach (RoleRankRepository::DEFAULT_ROLE_RANK as $role => $defaultRank) {
            $newRank = (int) ($input[$role] ?? $defaultRank);
            if ($newRank < 0 || $newRank > 1000) {
                return [false, sprintf('%s-এর র‍্যাঙ্ক ০ থেকে ১০০০-এর মধ্যে হতে হবে।', $role)];
            }
            $newRanks[$role] = $newRank;
        }

        if ($newRanks['superadmin'] <= max($newRanks['admin'], $newRanks['staff'], $newRanks['user'])) {
            return [false, 'সুপারএডমিনের র‍্যাঙ্ক সবচেয়ে বেশি হতে হবে।'];
        }
        if ($newRanks['admin'] <= max($newRanks['staff'], $newRanks['user'])) {
            return [false, 'এডমিনের র‍্যাঙ্ক স্টাফ এবং ইউজারের চেয়ে বেশি হতে হবে।'];
        }
        if ($newRanks['staff'] <= $newRanks['user']) {
            return [false, 'স্টাফের র‍্যাঙ্ক ইউজারের চেয়ে বেশি হতে হবে।'];
        }
        if (count(array_unique($newRanks)) !== count($newRanks)) {
            return [false, 'প্রতিটি ভূমিকার র‍্যাঙ্ক অনন্য হতে হবে।'];
        }

        $this->roleRanks->updateMany($newRanks, (int) $identity->id);
        $this->logs->create([
            'user_id' => (int) $identity->id,
            'action' => 'admin.role_hierarchy_updated',
            'description' => 'ভূমিকার র‍্যাঙ্ক আপডেট করা হয়েছে।',
            'metadata' => ['new_ranks' => $newRanks],
        ]);

        return [true, 'ভূমিকার র‍্যাঙ্ক আপডেট করা হয়েছে।'];
    }

    /** @return array{0: bool, 1: string} */
    private function resetRanks(Identity $identity): array
    {
        $this->roleRanks->reset();
        $this->logs->create([
            'user_id' => (int) $identity->id,
            'action' => 'admin.role_hierarchy_reset',
            'description' => 'ভূমিকার র‍্যাঙ্ক ডিফল্ট মানে ফিরিয়ে আনা হয়েছে।',
            'metadata' => [],
        ]);

        return [true, 'ভূমিকার র‍্যাঙ্ক ডিফল্ট মানে ফিরিয়ে আনা হয়েছে।'];
    }
}
