<?php

declare(strict_types=1);

namespace App\Web\Api\Admin;

use App\Auth\Identity;
use App\Repository\ServiceOrderRepository;
use App\Repository\UserRepository;
use App\Service\Api;
use App\Service\DeliverableStorage;
use App\Service\PermissionService;
use App\Service\ServiceRequestAdminService;
use App\Service\StatusPresenter;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;
use Yiisoft\Router\CurrentRoute;

final readonly class AdminOrderApiAction
{
    public function __construct(
        private ServiceOrderRepository $orders,
        private UserRepository $users,
        private ServiceRequestAdminService $service,
        private DeliverableStorage $deliverables,
        private PermissionService $permissions,
    ) {}

    public function __invoke(ServerRequestInterface $request, CurrentRoute $route): ResponseInterface
    {
        /** @var Identity $identity */
        $identity = $request->getAttribute('identity');
        if (!$this->permissions->canAccessRoute($identity, 'admin-orders')) {
            return Api::forbidden();
        }

        $id = (int) $route->getArgument('id', '0');
        $row = $id > 0 ? $this->orders->findById($id) : null;
        if ($row === null) {
            return Api::fail('সার্ভিস অর্ডার পাওয়া যায়নি।', [], 404);
        }

        if ($request->getMethod() === 'POST') {
            return $this->handlePost($request, $identity, $id);
        }

        // Opening the order detail claims it for review so concurrent admins see it as taken.
        $this->service->claimOnOpen($id, $identity);
        $fresh = $this->orders->findById($id) ?? $row;

        return Api::ok($this->detailPayload($fresh, $identity));
    }

    private function handlePost(ServerRequestInterface $request, Identity $identity, int $id): ResponseInterface
    {
        $input = (array) $request->getParsedBody();
        $do = (string) ($input['do'] ?? '');
        $note = trim((string) ($input['admin_note'] ?? ''));

        if ($do === 'approve' && !$this->permissions->canAccessRoute($identity, 'admin-order-approve')) {
            return Api::forbidden('আপনার অর্ডার অনুমোদনের অনুমতি নেই।');
        }
        if ($do === 'reject' && !$this->permissions->canAccessRoute($identity, 'admin-order-reject')) {
            return Api::forbidden('আপনার অর্ডার বাতিল করার অনুমতি নেই।');
        }

        [$ok, $message] = match ($do) {
            'approve' => $this->service->approve($id, $identity, $note),
            'reject' => $this->service->refund(
                $id,
                $identity,
                (string) ($input['status'] ?? StatusPresenter::CANCELLED),
                trim((string) ($input['reason'] ?? '')),
                $note,
            ),
            'release' => $this->service->release($id, $identity),
            'status' => $this->service->setStatus($id, (string) ($input['status'] ?? ''), $identity, $note),
            'attach' => $this->attach($request, $identity, $id),
            'detach' => $this->service->detachDeliverable($id, $identity),
            default => [false, 'অজানা অ্যাকশন।'],
        };

        if (!$ok) {
            return Api::fail($message);
        }

        $fresh = $this->orders->findById($id);
        $payload = $fresh !== null ? $this->detailPayload($fresh, $identity) : [];
        $payload['message'] = $message;

        return Api::ok($payload, $message);
    }

    /** @return array{0: bool, 1: string} */
    private function attach(ServerRequestInterface $request, Identity $identity, int $id): array
    {
        $file = $request->getUploadedFiles()['deliverable'] ?? null;
        if ($file === null || $file->getError() === UPLOAD_ERR_NO_FILE) {
            return [false, 'কোনো ফাইল নির্বাচন করা হয়নি।'];
        }

        return $this->service->attachDeliverable($id, $file, $identity);
    }

    /**
     * @param array<string, mixed> $row
     * @return array<string, mixed>
     */
    private function detailPayload(array $row, Identity $identity): array
    {
        $metadata = ServiceOrderRepository::metadata($row);
        $claimedBy = $row['claimed_by'] === null ? null : (int) $row['claimed_by'];
        $approvedBy = $row['approved_by'] === null ? null : (int) $row['approved_by'];
        $customer = $this->users->findById((int) $row['user_id']);
        $claimer = $claimedBy === null ? null : $this->users->findById($claimedBy);
        $approver = $approvedBy === null ? null : $this->users->findById($approvedBy);

        return [
            'order' => $row,
            'user' => $customer === null ? null : array_diff_key(
                $customer,
                array_flip(['password_hash', 'remember_token']),
            ),
            'metadata' => $metadata,
            'resultEntries' => StatusPresenter::resultEntries(
                is_array($metadata['result'] ?? null) ? $metadata['result'] : null,
            ),
            'statuses' => StatusPresenter::REQUEST_STATUSES,
            'canDecide' => $claimedBy === null || $claimedBy === (int) $identity->id,
            'claimerName' => $claimer['username'] ?? null,
            'approverName' => $approver['username'] ?? null,
            'isOpen' => in_array((string) $row['status'], ServiceOrderRepository::OPEN_STATUSES, true),
            'hasFile' => $this->deliverables->absolutePath($row['deliverable_path'] ?? null) !== null,
            'fileName' => $row['deliverable_name'] ?? null,
            'fileSize' => $row['deliverable_size'] !== null
                ? $this->deliverables->humanSize((int) $row['deliverable_size'])
                : null,
        ];
    }
}
