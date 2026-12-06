<?php

declare(strict_types=1);

namespace App\Web\Api\Admin;

use App\Auth\Identity;
use App\Repository\ReferralRepository;
use App\Service\Api;
use App\Service\PermissionService;
use App\Service\ReferralService;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;

final readonly class AdminReferralsApiAction
{
    private const PER_PAGE = 20;

    public function __construct(
        private ReferralRepository $referrals,
        private ReferralService $service,
        private PermissionService $permissions,
    ) {}

    public function __invoke(ServerRequestInterface $request): ResponseInterface
    {
        /** @var Identity $identity */
        $identity = $request->getAttribute('identity');
        if (!$this->permissions->canAccessRoute($identity, 'admin-referrals')) {
            return Api::forbidden();
        }

        if ($request->getMethod() === 'POST') {
            return $this->handlePost((array) $request->getParsedBody(), $identity);
        }

        $params = $request->getQueryParams();
        $page = max(1, (int) ($params['page'] ?? '1'));
        $status = (string) ($params['status'] ?? '');
        if ($status !== '' && !in_array($status, ReferralRepository::STATUSES, true)) {
            $status = '';
        }
        $query = trim((string) ($params['q'] ?? ''));
        $sort = (string) ($params['sort'] ?? 'created_at');
        $dir = strtolower((string) ($params['dir'] ?? 'desc')) === 'asc' ? 'asc' : 'desc';

        $data = $this->referrals->adminList($page, self::PER_PAGE, $status, $query, $sort, $dir);

        foreach ($data['rows'] as $index => $row) {
            $required = max(1, (int) ($row['required_count'] ?? 1));
            $completed = max(0, (int) ($row['completed_count'] ?? 0));
            $data['rows'][$index]['required_count'] = $required;
            $data['rows'][$index]['completed_count'] = $completed;
            $data['rows'][$index]['remaining'] = max(0, $required - $completed);
        }

        return Api::ok([
            'rows' => $data['rows'],
            'total' => $data['total'],
            'page' => $page,
            'perPage' => self::PER_PAGE,
            'status' => $status,
            'q' => $query,
            'stats' => $this->referrals->stats(),
            'statusCounts' => $this->referrals->statusCounts(),
            'statuses' => ReferralRepository::STATUSES,
            'enabled' => $this->service->isEnabled(),
            'referrerBonus' => $this->service->referrerBonus(),
            'refereeBonus' => $this->service->refereeBonus(),
            'requiredRecharges' => $this->service->requiredRecharges(),
            'minRecharge' => $this->service->minQualifyingRecharge(),
        ]);
    }

    /** @param array<string, mixed> $input */
    private function handlePost(array $input, Identity $identity): ResponseInterface
    {
        if (!$this->permissions->canAccessRoute($identity, 'admin-referrals-manage')) {
            return Api::forbidden('আপনার রেফারেল পরিচালনা করার অনুমতি নেই।');
        }

        $referralId = (int) ($input['referral_id'] ?? 0);
        if ($referralId <= 0) {
            return Api::fail('রেফারেল আইডি প্রয়োজন।');
        }

        [$ok, $message] = match ((string) ($input['do'] ?? '')) {
            'pay' => $this->service->payManually(
                $referralId,
                (int) $identity->id,
                trim((string) ($input['admin_note'] ?? '')),
            ),
            'reject' => $this->service->reject(
                $referralId,
                (int) $identity->id,
                trim((string) ($input['reason'] ?? '')),
            ),
            'reset' => $this->service->reset($referralId, (int) $identity->id),
            default => [false, 'অজানা অ্যাকশন।'],
        };

        return $ok ? Api::ok(['message' => $message], $message) : Api::fail($message);
    }
}
