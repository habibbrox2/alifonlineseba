<?php

declare(strict_types=1);

namespace App\Web\Api\Admin;

use App\Auth\Identity;
use App\Repository\AdminWithdrawRepository;
use App\Repository\TransactionRepository;
use App\Repository\UserRepository;
use App\Service\AdminWithdrawService;
use App\Service\Api;
use App\Service\PermissionService;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;

final readonly class AdminLedgerApiAction
{
    private const PER_PAGE = 20;

    public function __construct(
        private TransactionRepository $ledger,
        private UserRepository $users,
        private AdminWithdrawService $withdraws,
        private AdminWithdrawRepository $withdrawRepo,
        private PermissionService $permissions,
    ) {}

    public function __invoke(ServerRequestInterface $request): ResponseInterface
    {
        /** @var Identity $identity */
        $identity = $request->getAttribute('identity');
        if (!$this->permissions->canAccessRoute($identity, 'admin-ledger')) {
            return Api::forbidden();
        }

        if ($request->getMethod() === 'POST') {
            return $this->handlePost((array) $request->getParsedBody(), $identity);
        }

        $params = $request->getQueryParams();
        $page = max(1, (int) ($params['page'] ?? '1'));
        $rawScope = (string) ($params['scope'] ?? 'me');
        $type = (string) ($params['type'] ?? '');
        $q = trim((string) ($params['q'] ?? ''));
        $adminId = (int) $identity->id;

        if ($rawScope === 'all' && !$identity->isSuperAdmin()) {
            return Api::forbidden();
        }

        $wantAll = $rawScope === 'all';
        $fresh = $this->users->findById($adminId);
        $balance = (float) ($fresh['balance'] ?? 0);

        if ($wantAll) {
            $data = $this->ledger->all($page, self::PER_PAGE, $type, $q);

            return Api::ok([
                'rows' => $data['rows'],
                'total' => $data['total'],
                'page' => $page,
                'perPage' => self::PER_PAGE,
                'scope' => 'all',
                'type' => $type,
                'q' => $q,
                'types' => TransactionRepository::TYPES,
                'balance' => $balance,
                'earnings' => $this->ledger->adminEarnings(),
                'methods' => AdminWithdrawRepository::METHODS,
                'methodLabels' => AdminWithdrawService::METHOD_LABELS,
                'minAmount' => $this->withdraws->minAmount(),
            ]);
        }

        $data = $this->ledger->forAdmin($adminId, $page, self::PER_PAGE, $type);
        $hasOpen = $this->withdraws->hasOpenRequest($adminId);
        $withdrawals = $this->withdrawRepo->forAdmin($adminId, 1, 5)['rows'];

        return Api::ok([
            'rows' => $data['rows'],
            'total' => $data['total'],
            'page' => $page,
            'perPage' => self::PER_PAGE,
            'scope' => 'me',
            'type' => $type,
            'types' => TransactionRepository::TYPES,
            'balance' => $balance,
            'totals' => $this->ledger->totalsForAdmin($adminId),
            'withdrawals' => $withdrawals,
            'hasOpenWithdrawal' => $hasOpen,
            'minAmount' => $this->withdraws->minAmount(),
            'methods' => AdminWithdrawRepository::METHODS,
            'methodLabels' => AdminWithdrawService::METHOD_LABELS,
        ]);
    }

    /** @param array<string, mixed> $input */
    private function handlePost(array $input, Identity $identity): ResponseInterface
    {
        [$ok, $message, $errors] = $this->withdraws->request((int) $identity->id, $input);

        if (!$ok) {
            return Api::fail($message, $errors);
        }

        return Api::ok(['message' => $message], $message);
    }
}
