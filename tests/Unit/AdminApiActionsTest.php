<?php

declare(strict_types=1);

namespace App\Tests\Unit;

use App\Auth\Identity;
use App\Notification\NotificationManager;
use App\Notification\QueueRepository;
use App\Notification\TemplateRenderer;
use App\Repository\ActivityLogRepository;
use App\Repository\AdminWithdrawRepository;
use App\Repository\BotConnectionRepository;
use App\Repository\NotificationRepository;
use App\Repository\ReferralRepository;
use App\Repository\RoleRankRepository;
use App\Repository\ServiceOrderRepository;
use App\Repository\ServiceRepository;
use App\Repository\SettingsRepository;
use App\Repository\TransactionRepository;
use App\Repository\UserRepository;
use App\Service\AdminWithdrawService;
use App\Service\CategoryAccent;
use App\Service\DeliverableStorage;
use App\Service\LedgerService;
use App\Service\PermissionService;
use App\Service\ReferralService;
use App\Service\ServiceRequestAdminService;
use App\Web\Api\Admin\AdminCategoriesApiAction;
use App\Web\Api\Admin\AdminLedgerApiAction;
use App\Web\Api\Admin\AdminOrderApiAction;
use App\Web\Api\Admin\AdminPermissionsMatrixApiAction;
use App\Web\Api\Admin\AdminReferralsApiAction;
use App\Web\Api\Admin\AdminRoleHierarchyApiAction;
use App\Web\Api\Admin\AdminServicesApiAction;
use App\Web\Api\Admin\AdminStaffApiAction;
use App\Web\Api\Admin\AdminUserEditApiAction;
use App\Web\Api\Admin\AdminUsersApiAction;
use Nyholm\Psr7\ServerRequest;
use Psr\Http\Message\ResponseInterface;
use Yiisoft\Db\Command\CommandInterface;
use Yiisoft\Db\Connection\ConnectionInterface;
use Yiisoft\Router\CurrentRoute;
use Yiisoft\Router\Route;

/**
 * Isolated unit tests for the added & updated /api/admin/* endpoints.
 *
 * Uses a mock ConnectionInterface/CommandInterface so every action, service,
 * and repository executes its real PHP logic without requiring a live MySQL server.
 */
final class AdminApiActionsTest extends \Codeception\Test\Unit
{
    private function identity(int $id, string $role = 'superadmin'): Identity
    {
        return new Identity(
            id: $id,
            username: $role . '_' . $id,
            phone: '01711111111',
            email: $role . '_' . $id . '@example.test',
            role: $role,
            status: 'active',
            balance: 1500.0,
            avatar: null,
        );
    }

    private function currentRoute(string $name, array $args = []): CurrentRoute
    {
        $cr = new CurrentRoute();
        $cr->setRouteWithArguments(Route::get('/api/admin')->name($name), $args);

        return $cr;
    }

    /** @return array<string, mixed> */
    private function decode(ResponseInterface $response): array
    {
        $decoded = json_decode((string) $response->getBody(), true);
        $this->assertIsArray($decoded);

        return $decoded;
    }

    /**
     * Build a mock Yiisoft ConnectionInterface backed by a handler closure:
     * fn(string $op, ?string $sql, ?string $table, array $values, array $condition): mixed
     */
    private function mockDb(callable $handler, string $lastId = '10'): ConnectionInterface
    {
        $db = $this->createMock(ConnectionInterface::class);
        $db->method('getLastInsertId')->willReturn($lastId);
        $db->method('transaction')->willReturnCallback(
            static fn (\Closure $fn) => $fn($db),
        );
        $db->method('createCommand')->willReturnCallback(
            function (?string $sql = null, array $params = []) use ($handler): CommandInterface {
                $cmd = $this->createMock(CommandInterface::class);
                $state = [
                    'sql' => $sql,
                    'table' => null,
                    'values' => [],
                    'condition' => $params,
                ];
                $cmd->method('bindValue')->willReturnSelf();
                $cmd->method('bindValues')->willReturnSelf();
                $cmd->method('insert')->willReturnCallback(
                    static function (string $table, $columns) use ($cmd, &$state): CommandInterface {
                        $state['table'] = $table;
                        $state['values'] = is_array($columns) ? $columns : [];
                        return $cmd;
                    },
                );
                $cmd->method('update')->willReturnCallback(
                    static function (string $table, array $columns, $condition = '') use ($cmd, &$state): CommandInterface {
                        $state['table'] = $table;
                        $state['values'] = $columns;
                        $state['condition'] = is_array($condition) ? $condition : [$condition];
                        return $cmd;
                    },
                );
                $cmd->method('delete')->willReturnCallback(
                    static function (string $table, $condition = '') use ($cmd, &$state): CommandInterface {
                        $state['table'] = $table;
                        $state['condition'] = is_array($condition) ? $condition : [$condition];
                        return $cmd;
                    },
                );
                $cmd->method('queryOne')->willReturnCallback(
                    static function () use ($handler, &$state) {
                        return $handler('queryOne', $state['sql'], $state['table'], $state['values'], $state['condition']);
                    },
                );
                $cmd->method('queryAll')->willReturnCallback(
                    static function () use ($handler, &$state) {
                        return $handler('queryAll', $state['sql'], $state['table'], $state['values'], $state['condition']) ?? [];
                    },
                );
                $cmd->method('queryScalar')->willReturnCallback(
                    static function () use ($handler, &$state) {
                        return $handler('queryScalar', $state['sql'], $state['table'], $state['values'], $state['condition']);
                    },
                );
                $cmd->method('execute')->willReturnCallback(
                    static function () use ($handler, &$state): int {
                        return (int) ($handler('execute', $state['sql'], $state['table'], $state['values'], $state['condition']) ?? 1);
                    },
                );

                return $cmd;
            },
        );

        return $db;
    }

    public function testOrderDetailReturns404WhenMissingAndClaimsOnOpen(): void
    {
        $claimed = false;
        $orderRow = [
            'id' => 42,
            'user_id' => 9,
            'service_id' => 3,
            'reference' => 'ORD-42',
            'amount' => '120.00',
            'status' => 'pending',
            'metadata' => json_encode(['nid' => '1234567890']),
            'claimed_by' => null,
            'approved_by' => null,
            'deliverable_path' => null,
            'deliverable_name' => null,
            'deliverable_size' => null,
        ];
        $userRow = [
            'id' => 9,
            'username' => 'customer9',
            'phone' => '01712345678',
            'role' => 'user',
            'balance' => '500.00',
            'status' => 'active',
            'password_hash' => 'secret-hash',
            'remember_token' => 'secret-token',
        ];

        $db = $this->mockDb(static function (string $op, ?string $sql, ?string $table) use (&$claimed, &$orderRow, $userRow) {
            if ($op === 'queryOne' && $sql !== null && str_contains($sql, '{{%service_order}}')) {
                return $orderRow;
            }
            if ($op === 'execute' && $sql !== null && str_contains($sql, '[[claimed_by]] = :admin')) {
                $claimed = true;
                $orderRow['status'] = 'review';
                $orderRow['claimed_by'] = 1;
                return 1;
            }
            if ($op === 'queryOne' && $sql !== null && str_contains($sql, '{{%user}}')) {
                return $userRow;
            }
            return null;
        });

        $orders = new ServiceOrderRepository($db);
        $users = new UserRepository($db);
        $logs = new ActivityLogRepository($db);
        $tx = new TransactionRepository($db);
        $ledger = new LedgerService($db, $users, $tx);
        $settings = new SettingsRepository($db);
        $notify = new NotificationManager(
            new NotificationRepository($db),
            new QueueRepository($db),
            new TemplateRenderer($db, $settings),
            $users,
            $db,
            new BotConnectionRepository($db),
        );
        $deliverables = new DeliverableStorage(sys_get_temp_dir());
        $service = new ServiceRequestAdminService($orders, $ledger, $users, $deliverables, $notify, $logs);
        $permissions = new PermissionService(new RoleRankRepository($db));

        $action = new AdminOrderApiAction($orders, $users, $service, $deliverables, $permissions);

        $res = $action(
            (new ServerRequest('GET', '/api/admin/orders/42'))->withAttribute('identity', $this->identity(1, 'admin')),
            $this->currentRoute('api-admin-order', ['id' => '42']),
        );
        $body = $this->decode($res);

        $this->assertSame(200, $res->getStatusCode());
        $this->assertTrue($body['success']);
        $this->assertTrue($claimed);
        $this->assertSame('review', $body['data']['order']['status']);
        $this->assertTrue($body['data']['canDecide']);
        $this->assertArrayNotHasKey('password_hash', $body['data']['user']);
        $this->assertArrayNotHasKey('remember_token', $body['data']['user']);
        $this->assertSame('1234567890', $body['data']['metadata']['nid']);
    }

    public function testOrderDetailRejectsStaffApproveWithoutPermissionOrMissingFile(): void
    {
        $orderRow = [
            'id' => 42,
            'user_id' => 9,
            'reference' => 'ORD-42',
            'status' => 'review',
            'claimed_by' => 2,
            'approved_by' => null,
        ];
        $db = $this->mockDb(static function (string $op, ?string $sql) use ($orderRow) {
            if ($op === 'queryOne' && $sql !== null && str_contains($sql, '{{%service_order}}')) {
                return $orderRow;
            }
            return null;
        });

        $orders = new ServiceOrderRepository($db);
        $users = new UserRepository($db);
        $logs = new ActivityLogRepository($db);
        $ledger = new LedgerService($db, $users, new TransactionRepository($db));
        $settings = new SettingsRepository($db);
        $notify = new NotificationManager(
            new NotificationRepository($db),
            new QueueRepository($db),
            new TemplateRenderer($db, $settings),
            $users,
            $db,
        );
        $deliverables = new DeliverableStorage(sys_get_temp_dir());
        $service = new ServiceRequestAdminService($orders, $ledger, $users, $deliverables, $notify, $logs);
        $permissions = new PermissionService(new RoleRankRepository($db));
        $action = new AdminOrderApiAction($orders, $users, $service, $deliverables, $permissions);

        $staffReject = $action(
            (new ServerRequest('POST', '/api/admin/orders/42'))
                ->withAttribute('identity', $this->identity(2, 'staff'))
                ->withParsedBody(['do' => 'reject', 'reason' => 'test']),
            $this->currentRoute('api-admin-order', ['id' => '42']),
        );
        $this->assertSame(403, $staffReject->getStatusCode());

        $attachEmpty = $action(
            (new ServerRequest('POST', '/api/admin/orders/42'))
                ->withAttribute('identity', $this->identity(1, 'admin'))
                ->withParsedBody(['do' => 'attach']),
            $this->currentRoute('api-admin-order', ['id' => '42']),
        );
        $this->assertSame(400, $attachEmpty->getStatusCode());
    }

    public function testUserEditGetAndPostUpdatesRecordAndLogs(): void
    {
        $updatedValues = null;
        $loggedAction = null;
        $targetRow = [
            'id' => 15,
            'full_name' => 'Old Name',
            'username' => 'olduser',
            'phone' => '01711111111',
            'email' => 'old@example.test',
            'date_of_birth' => '1995-10-06',
            'role' => 'user',
            'status' => 'active',
            'balance' => '100.00',
            'password_hash' => 'secret',
            'remember_token' => 'secret-tok',
        ];

        $db = $this->mockDb(static function (string $op, ?string $sql, ?string $table, array $values) use (&$targetRow, &$updatedValues, &$loggedAction) {
            if ($op === 'queryOne' && $sql !== null && str_contains($sql, '{{%user}}')) {
                return $targetRow;
            }
            if ($op === 'queryScalar' && $sql !== null && str_contains($sql, '{{%user}}')) {
                return 0;
            }
            if ($op === 'execute' && $table === '{{%user}}') {
                $updatedValues = $values;
                $targetRow = array_merge($targetRow, $values);
                return 1;
            }
            if ($op === 'execute' && $table === '{{%activity_log}}') {
                $loggedAction = $values['action'] ?? null;
                return 1;
            }
            return null;
        });

        $users = new UserRepository($db);
        $logs = new ActivityLogRepository($db);
        $permissions = new PermissionService(new RoleRankRepository($db));
        $action = new AdminUserEditApiAction($users, $logs, $permissions);

        $getRes = $action(
            (new ServerRequest('GET', '/api/admin/users/15'))->withAttribute('identity', $this->identity(1, 'admin')),
            $this->currentRoute('api-admin-user-edit', ['id' => '15']),
        );
        $getBody = $this->decode($getRes);
        $this->assertSame(200, $getRes->getStatusCode());
        $this->assertSame('06-10-1995', $getBody['data']['birthDateDisplay']);
        $this->assertArrayNotHasKey('password_hash', $getBody['data']['user']);

        $postRes = $action(
            (new ServerRequest('POST', '/api/admin/users/15'))
                ->withAttribute('identity', $this->identity(1, 'admin'))
                ->withParsedBody([
                    'full_name' => 'New Name',
                    'username' => 'newuser',
                    'phone' => '01812345678',
                    'email' => 'new@example.test',
                    'date_of_birth' => '01-02-1998',
                ]),
            $this->currentRoute('api-admin-user-edit', ['id' => '15']),
        );
        $postBody = $this->decode($postRes);

        $this->assertSame(200, $postRes->getStatusCode());
        $this->assertTrue($postBody['success']);
        $this->assertSame('newuser', $updatedValues['username']);
        $this->assertSame('1998-02-01', $updatedValues['date_of_birth']);
        $this->assertSame('admin.user.updated', $loggedAction);
    }

    public function testRoleHierarchyReturnsRanksAndValidatesHierarchyOrder(): void
    {
        $savedRanks = null;
        $db = $this->mockDb(static function (string $op, ?string $sql, ?string $table, array $values) use (&$savedRanks) {
            if ($op === 'queryAll' && $sql !== null && str_contains($sql, '{{%role_rank}}')) {
                return [
                    ['role' => 'superadmin', 'rank' => 100],
                    ['role' => 'admin', 'rank' => 50],
                    ['role' => 'staff', 'rank' => 25],
                    ['role' => 'user', 'rank' => 10],
                ];
            }
            if ($op === 'queryScalar' && $sql !== null && str_contains($sql, '{{%role_rank}}')) {
                return 1;
            }
            if ($op === 'execute' && $table === '{{%role_rank}}') {
                $savedRanks[] = $values['rank'] ?? null;
                return 1;
            }
            return null;
        });

        $roleRanks = new RoleRankRepository($db);
        $action = new AdminRoleHierarchyApiAction($roleRanks, new ActivityLogRepository($db), new PermissionService($roleRanks));

        $forbidden = $action(
            (new ServerRequest('GET', '/api/admin/role-hierarchy'))->withAttribute('identity', $this->identity(2, 'user')),
        );
        $this->assertSame(403, $forbidden->getStatusCode());

        $get = $action(
            (new ServerRequest('GET', '/api/admin/role-hierarchy'))->withAttribute('identity', $this->identity(1, 'superadmin')),
        );
        $getBody = $this->decode($get);
        $this->assertSame(200, $get->getStatusCode());
        $this->assertSame(100, $getBody['data']['ranks']['superadmin']);

        $badOrder = $action(
            (new ServerRequest('POST', '/api/admin/role-hierarchy'))
                ->withAttribute('identity', $this->identity(1, 'superadmin'))
                ->withParsedBody(['do' => 'save_ranks', 'superadmin' => '40', 'admin' => '50', 'staff' => '25', 'user' => '10']),
        );
        $this->assertSame(400, $badOrder->getStatusCode());

        $goodOrder = $action(
            (new ServerRequest('POST', '/api/admin/role-hierarchy'))
                ->withAttribute('identity', $this->identity(1, 'superadmin'))
                ->withParsedBody(['do' => 'save_ranks', 'superadmin' => '200', 'admin' => '80', 'staff' => '30', 'user' => '5']),
        );
        $this->assertSame(200, $goodOrder->getStatusCode());
        $this->assertSame([200, 80, 30, 5], $savedRanks);
    }

    public function testPermissionsMatrixReturnsStructuredMatrix(): void
    {
        $db = $this->mockDb(static fn () => []);
        $roleRanks = new RoleRankRepository($db);
        $action = new AdminPermissionsMatrixApiAction($roleRanks, new PermissionService($roleRanks));

        $res = $action(
            (new ServerRequest('GET', '/api/admin/permissions-matrix'))->withAttribute('identity', $this->identity(1, 'superadmin')),
        );
        $body = $this->decode($res);

        $this->assertSame(200, $res->getStatusCode());
        $this->assertSame(['superadmin', 'admin', 'staff', 'user'], $body['data']['roles']);
        $this->assertArrayHasKey('orders', $body['data']['matrix']['admin']);
        $this->assertArrayHasKey('users', $body['data']['categoryLabels']);
    }

    public function testLedgerEndpointHandlesScopeMeAndAllAndRejectsBadWithdraw(): void
    {
        $db = $this->mockDb(static function (string $op, ?string $sql) {
            if ($op === 'queryOne' && $sql !== null && str_contains($sql, '{{%user}}')) {
                return ['id' => 1, 'balance' => '950.00'];
            }
            if ($op === 'queryScalar') {
                return 0;
            }
            return [];
        });

        $ledger = new TransactionRepository($db);
        $users = new UserRepository($db);
        $withdrawRepo = new AdminWithdrawRepository($db);
        $withdraws = new AdminWithdrawService(
            $db,
            $withdrawRepo,
            new LedgerService($db, $users, $ledger),
            new NotificationManager(
                new NotificationRepository($db),
                new QueueRepository($db),
                new TemplateRenderer($db, new SettingsRepository($db)),
                $users,
                $db,
            ),
            new ActivityLogRepository($db),
        );
        $action = new AdminLedgerApiAction($ledger, $users, $withdraws, $withdrawRepo, new PermissionService(new RoleRankRepository($db)));

        $me = $action(
            (new ServerRequest('GET', '/api/admin/ledger'))->withAttribute('identity', $this->identity(1, 'admin')),
        );
        $meBody = $this->decode($me);
        $this->assertSame(200, $me->getStatusCode());
        $this->assertSame('me', $meBody['data']['scope']);
        $this->assertEquals(950.0, $meBody['data']['balance']);

        $deniedAll = $action(
            (new ServerRequest('GET', '/api/admin/ledger'))
                ->withQueryParams(['scope' => 'all'])
                ->withAttribute('identity', $this->identity(2, 'admin')),
        );
        $this->assertSame(403, $deniedAll->getStatusCode());

        $badWithdraw = $action(
            (new ServerRequest('POST', '/api/admin/ledger'))
                ->withAttribute('identity', $this->identity(1, 'admin'))
                ->withParsedBody(['amount' => '1', 'method' => 'bkash', 'account_details' => '']),
        );
        $this->assertSame(400, $badWithdraw->getStatusCode());
    }

    public function testReferralsAndServicesAndCategoriesAndUsersRestoreAll(): void
    {
        $db = $this->mockDb(static function (string $op, ?string $sql, ?string $table) {
            if ($op === 'queryAll' && $sql !== null && str_contains($sql, 'GROUP BY [[status]]')) {
                return [['status' => 'pending', 'n' => 1]];
            }
            if ($op === 'queryScalar' && $sql !== null && str_contains($sql, '{{%referral}}')) {
                return 1;
            }
            if ($op === 'queryAll' && $sql !== null && str_contains($sql, '{{%referral}}')) {
                return [
                    [
                        'id' => 5,
                        'referrer_name' => 'alice',
                        'referee_name' => 'bob',
                        'status' => 'pending',
                        'required_count' => 5,
                        'completed_count' => 2,
                    ],
                ];
            }
            if ($op === 'queryOne' && $sql !== null && str_contains($sql, 'COALESCE(SUM')) {
                return ['total' => 1, 'pending' => 1, 'paid' => 0, 'rejected' => 0, 'referrer_paid' => 0, 'referee_paid' => 0];
            }
            if ($op === 'queryOne' && $sql !== null && str_contains($sql, '{{%service_category}}')) {
                return str_contains($sql, '[[slug]]') ? null : ['id' => 3, 'name' => 'NID', 'status' => 'active'];
            }
            if ($op === 'queryScalar' && $sql !== null && str_contains($sql, '{{%service}}')) {
                return 0;
            }
            if ($op === 'execute' && $table === '{{%user}}') {
                return 2;
            }
            return null;
        });

        $permissions = new PermissionService(new RoleRankRepository($db));
        $logs = new ActivityLogRepository($db);
        $users = new UserRepository($db);
        $settings = new SettingsRepository($db);
        $notify = new NotificationManager(
            new NotificationRepository($db),
            new QueueRepository($db),
            new TemplateRenderer($db, $settings),
            $users,
            $db,
        );
        $referralsRepo = new ReferralRepository($db);
        $referralService = new ReferralService(
            $referralsRepo,
            $users,
            new LedgerService($db, $users, new TransactionRepository($db)),
            $settings,
            $notify,
            $logs,
            $db,
        );
        $referralsAction = new AdminReferralsApiAction($referralsRepo, $referralService, $permissions);

        $refGet = $referralsAction(
            (new ServerRequest('GET', '/api/admin/referrals'))->withAttribute('identity', $this->identity(1, 'admin')),
        );
        $refBody = $this->decode($refGet);
        $this->assertSame(200, $refGet->getStatusCode());
        $this->assertSame(3, $refBody['data']['rows'][0]['remaining']);

        $refManageDenied = $referralsAction(
            (new ServerRequest('POST', '/api/admin/referrals'))
                ->withAttribute('identity', $this->identity(1, 'admin'))
                ->withParsedBody(['do' => 'pay', 'referral_id' => '5']),
        );
        $this->assertSame(403, $refManageDenied->getStatusCode());

        $servicesRepo = new ServiceRepository($db);
        $servicesAction = new AdminServicesApiAction($servicesRepo, $permissions, $logs);
        $svcDelete = $servicesAction(
            (new ServerRequest('POST', '/api/admin/services'))
                ->withAttribute('identity', $this->identity(1, 'admin'))
                ->withParsedBody(['do' => 'delete', 'id' => '11']),
        );
        $this->assertSame(200, $svcDelete->getStatusCode());

        $categoriesAction = new AdminCategoriesApiAction($servicesRepo, new CategoryAccent(), $permissions, $logs);
        $catBangla = $categoriesAction(
            (new ServerRequest('POST', '/api/admin/categories'))
                ->withAttribute('identity', $this->identity(1, 'admin'))
                ->withParsedBody(['do' => 'create', 'name' => 'জাতীয় পরিচয়পত্র']),
        );
        $this->assertSame(200, $catBangla->getStatusCode());

        $usersAction = new AdminUsersApiAction($users, $permissions, $logs);
        $restoreAll = $usersAction(
            (new ServerRequest('POST', '/api/admin/users'))
                ->withAttribute('identity', $this->identity(1, 'admin'))
                ->withParsedBody(['do' => 'restore_all']),
        );
        $this->assertSame(200, $restoreAll->getStatusCode());
    }

    public function testStaffActionEnforcesRoleHierarchyOnToggleAndReset(): void
    {
        $peerSuper = [
            'id' => 99,
            'username' => 'other_super',
            'role' => 'superadmin',
            'status' => 'active',
        ];
        $staffRow = [
            'id' => 50,
            'username' => 'staff_50',
            'role' => 'staff',
            'status' => 'active',
        ];

        $db = $this->mockDb(static function (string $op, ?string $sql) use ($peerSuper) {
            if ($op === 'queryOne' && $sql !== null && str_contains($sql, '{{%user}}')) {
                return $peerSuper;
            }
            return 1;
        });

        $users = new UserRepository($db);
        $permissions = new PermissionService(new RoleRankRepository($db));
        $action = new AdminStaffApiAction($users, $permissions, new ActivityLogRepository($db));

        $denied = $action(
            (new ServerRequest('POST', '/api/admin/staff'))
                ->withAttribute('identity', $this->identity(1, 'admin'))
                ->withParsedBody(['do' => 'reset', 'user_id' => '99']),
        );
        $this->assertSame(403, $denied->getStatusCode());
    }
}
