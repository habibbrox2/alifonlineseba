<?php

declare(strict_types=1);

namespace App\Web\Api\Admin;

use App\Auth\Identity;
use App\Repository\ActivityLogRepository;
use App\Repository\ServiceRepository;
use App\Service\Api;
use App\Service\PermissionService;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;

final readonly class AdminServicesApiAction
{
    public function __construct(
        private ServiceRepository $services,
        private PermissionService $permissions,
        private ActivityLogRepository $logs,
    ) {}

    public function __invoke(ServerRequestInterface $request): ResponseInterface
    {
        /** @var Identity $identity */
        $identity = $request->getAttribute('identity');
        if (!$this->permissions->canAccessRoute($identity, 'admin-services')) {
            return Api::forbidden();
        }

        if ($request->getMethod() === 'POST') {
            return $this->handlePost((array) $request->getParsedBody(), $identity);
        }

        $params = $request->getQueryParams();
        $trashed = match ((string) ($params['trashed'] ?? '')) {
            ServiceRepository::DELETED_ONLY => ServiceRepository::DELETED_ONLY,
            ServiceRepository::DELETED_ALL => ServiceRepository::DELETED_ALL,
            default => ServiceRepository::DELETED_EXCLUDE,
        };

        $filtered = $this->services->adminFiltered([
            'q' => (string) ($params['q'] ?? ''),
            'category' => (string) ($params['category'] ?? ''),
            'status' => (string) ($params['status'] ?? ''),
            'trashed' => $trashed,
        ]);

        return Api::ok([
            'rows' => $filtered['rows'],
            'total' => $filtered['total'],
            'trashedCount' => $this->services->countTrashed(),
            'categories' => $this->services->allCategories(false),
        ]);
    }

    /** @param array<string, mixed> $input */
    private function handlePost(array $input, Identity $identity): ResponseInterface
    {
        $adminId = (int) $identity->id;
        $do = (string) ($input['do'] ?? 'create');

        if ($do === 'create') {
            if (!$this->permissions->canAccessRoute($identity, 'admin-services-create')) {
                return Api::forbidden('আপনার সার্ভিস তৈরি করার অনুমতি নেই।');
            }
            $name = trim((string) ($input['name'] ?? ''));
            if ($name === '') {
                return Api::fail('সার্ভিসের নাম প্রয়োজন।');
            }
            $categoryId = (int) ($input['category_id'] ?? 0);
            if ($categoryId <= 0 || $this->services->findCategoryById($categoryId) === null) {
                return Api::fail('সঠিক ক্যাটাগরি নির্বাচন করুন।');
            }
            $slug = $this->slugify((string) ($input['slug'] ?? '') ?: $name);
            if ($slug === '') {
                $slug = 'service-' . random_int(100, 999);
            }
            if ($this->services->findServiceBySlug($slug, true) !== null) {
                $slug .= '-' . random_int(100, 999);
            }

            $price = max(0.0, (float) ($input['price'] ?? 0));
            $id = $this->services->createService([
                'category_id' => $categoryId,
                'name' => $name,
                'slug' => $slug,
                'icon' => trim((string) ($input['icon'] ?? '')) ?: 'wrench',
                'description' => trim((string) ($input['description'] ?? '')),
                'price' => $price,
                'sort_order' => (int) ($input['sort_order'] ?? 0),
                'status' => ($input['status'] ?? 'active') === 'inactive' ? 'inactive' : 'active',
            ]);
            $this->logs->create([
                'user_id' => $adminId,
                'action' => 'admin.service.created',
                'description' => "Service '{$name}' created",
                'metadata' => ['service_id' => $id, 'slug' => $slug],
            ]);

            return Api::ok(['id' => $id, 'message' => 'সার্ভিস তৈরি হয়েছে।'], 'সার্ভিস তৈরি হয়েছে।');
        }

        if ($do === 'update') {
            if (!$this->permissions->canAccessRoute($identity, 'admin-services-update')) {
                return Api::forbidden('আপনার সার্ভিস সম্পাদনার অনুমতি নেই।');
            }
            $id = (int) ($input['id'] ?? 0);
            $existing = $id > 0 ? $this->services->findServiceById($id, true) : null;
            if ($existing === null) {
                return Api::fail('সার্ভিস পাওয়া যায়নি।', [], 404);
            }
            $name = trim((string) ($input['name'] ?? $existing['name']));
            if ($name === '') {
                return Api::fail('সার্ভিসের নাম প্রয়োজন।');
            }
            $categoryId = (int) ($input['category_id'] ?? $existing['category_id']);
            if ($categoryId <= 0 || $this->services->findCategoryById($categoryId) === null) {
                return Api::fail('সঠিক ক্যাটাগরি নির্বাচন করুন।');
            }
            $values = [
                'category_id' => $categoryId,
                'name' => $name,
                'icon' => trim((string) ($input['icon'] ?? $existing['icon'] ?? '')) ?: 'wrench',
                'description' => (string) ($input['description'] ?? $existing['description'] ?? ''),
                'price' => max(0.0, (float) ($input['price'] ?? $existing['price'] ?? 0)),
                'sort_order' => (int) ($input['sort_order'] ?? $existing['sort_order'] ?? 0),
                'status' => ($input['status'] ?? $existing['status']) === 'inactive' ? 'inactive' : 'active',
            ];
            $this->services->updateService($id, $values);
            $this->logs->create([
                'user_id' => $adminId,
                'action' => 'admin.service.updated',
                'description' => "Service #{$id} updated",
                'metadata' => ['service_id' => $id],
            ]);

            return Api::ok(['message' => 'সার্ভিস আপডেট হয়েছে।'], 'সার্ভিস আপডেট হয়েছে।');
        }

        if ($do === 'toggle') {
            if (!$this->permissions->canAccessRoute($identity, 'admin-services-update')) {
                return Api::forbidden('আপনার সার্ভিস স্ট্যাটাস পরিবর্তনের অনুমতি নেই।');
            }
            $id = (int) ($input['id'] ?? 0);
            $service = $this->services->findServiceById($id);
            if ($service === null) {
                return Api::fail('সার্ভিস পাওয়া যায়নি।', [], 404);
            }
            $this->services->updateService($id, [
                'status' => $service['status'] === 'active' ? 'inactive' : 'active',
            ]);

            return Api::ok(['message' => 'সার্ভিস স্ট্যাটাস পরিবর্তন হয়েছে।'], 'সার্ভিস স্ট্যাটাস পরিবর্তন হয়েছে।');
        }

        if ($do === 'delete') {
            if (!$this->permissions->canAccessRoute($identity, 'admin-services-delete')) {
                return Api::forbidden('আপনার সার্ভিস মুছে ফেলার অনুমতি নেই।');
            }
            $id = (int) ($input['id'] ?? 0);
            if (!$this->services->softDelete($id)) {
                return Api::fail('সার্ভিসটি ট্র্যাশে পাঠানো যায়নি।');
            }
            $this->logs->create([
                'user_id' => $adminId,
                'action' => 'admin.service.deleted',
                'description' => "Service #{$id} moved to trash",
                'metadata' => ['service_id' => $id],
            ]);

            return Api::ok(['message' => 'সার্ভিস ট্র্যাশে পাঠানো হয়েছে।'], 'সার্ভিস ট্র্যাশে পাঠানো হয়েছে।');
        }

        if ($do === 'restore') {
            if (!$this->permissions->canAccessRoute($identity, 'admin-services-update')) {
                return Api::forbidden('আপনার সার্ভিস ফিরিয়ে আনার অনুমতি নেই।');
            }
            $id = (int) ($input['id'] ?? 0);
            if (!$this->services->restore($id)) {
                return Api::fail('ট্র্যাশে থাকা সার্ভিসটি পাওয়া যায়নি।');
            }
            $this->logs->create([
                'user_id' => $adminId,
                'action' => 'admin.service.restored',
                'description' => "Service #{$id} restored",
                'metadata' => ['service_id' => $id],
            ]);

            return Api::ok(['message' => 'সার্ভিস ফিরিয়ে আনা হয়েছে।'], 'সার্ভিস ফিরিয়ে আনা হয়েছে।');
        }

        if ($do === 'restore_all') {
            if (!$this->permissions->canAccessRoute($identity, 'admin-services-update')) {
                return Api::forbidden('আপনার সার্ভিস ফিরিয়ে আনার অনুমতি নেই।');
            }
            $count = $this->services->restoreAll();
            if ($count === 0) {
                return Api::fail('ট্র্যাশে কোনো সার্ভিস নেই।');
            }

            return Api::ok(['message' => "{$count} টি সার্ভিস ফিরিয়ে আনা হয়েছে।"], "{$count} টি সার্ভিস ফিরিয়ে আনা হয়েছে।");
        }

        return Api::fail('অজানা অ্যাকশন।');
    }

    private function slugify(string $value): string
    {
        $value = strtolower(trim($value));
        $value = preg_replace('/[^a-z0-9]+/i', '-', $value) ?? $value;

        return trim($value, '-');
    }
}
