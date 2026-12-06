<?php

declare(strict_types=1);

namespace App\Web\Api\Admin;

use App\Auth\Identity;
use App\Repository\ActivityLogRepository;
use App\Repository\ServiceRepository;
use App\Service\Api;
use App\Service\CategoryAccent;
use App\Service\PermissionService;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;

final readonly class AdminCategoriesApiAction
{
    public function __construct(
        private ServiceRepository $services,
        private CategoryAccent $accents,
        private PermissionService $permissions,
        private ActivityLogRepository $logs,
    ) {}

    public function __invoke(ServerRequestInterface $request): ResponseInterface
    {
        /** @var Identity $identity */
        $identity = $request->getAttribute('identity');
        if (!$this->permissions->canAccessRoute($identity, 'admin-categories')) {
            return Api::forbidden();
        }

        if ($request->getMethod() === 'POST') {
            return $this->handlePost((array) $request->getParsedBody(), $identity);
        }

        return Api::ok([
            'rows' => $this->services->allCategories(false),
        ]);
    }

    /** @param array<string, mixed> $input */
    private function handlePost(array $input, Identity $identity): ResponseInterface
    {
        $adminId = (int) $identity->id;
        $do = (string) ($input['do'] ?? 'create');

        if ($do === 'create') {
            if (!$this->permissions->canAccessRoute($identity, 'admin-categories-create')) {
                return Api::forbidden('আপনার ক্যাটাগরি তৈরি করার অনুমতি নেই।');
            }
            $name = trim((string) ($input['name'] ?? ''));
            if ($name === '') {
                return Api::fail('ক্যাটাগরির নাম প্রয়োজন।');
            }
            $slug = $this->slugify((string) ($input['slug'] ?? '') ?: $name);
            if ($slug === '') {
                $slug = 'category-' . random_int(100, 999);
            }
            if ($this->services->findCategoryBySlug($slug) !== null) {
                $slug .= '-' . random_int(100, 999);
            }
            $accent = (string) ($input['accent'] ?? 'auto');
            if ($accent !== 'auto' && !$this->accents->isValid($accent)) {
                $accent = 'auto';
            }

            $id = $this->services->createCategory([
                'name' => $name,
                'slug' => $slug,
                'icon' => trim((string) ($input['icon'] ?? '')) ?: 'grid',
                'description' => trim((string) ($input['description'] ?? '')),
                'accent' => $accent,
                'sort_order' => (int) ($input['sort_order'] ?? 0),
            ]);
            $this->logs->create([
                'user_id' => $adminId,
                'action' => 'admin.category.created',
                'description' => "Category '{$name}' created",
                'metadata' => ['category_id' => $id, 'slug' => $slug],
            ]);

            return Api::ok(['id' => $id, 'message' => 'ক্যাটাগরি তৈরি হয়েছে।'], 'ক্যাটাগরি তৈরি হয়েছে।');
        }

        if ($do === 'update') {
            if (!$this->permissions->canAccessRoute($identity, 'admin-categories-update')) {
                return Api::forbidden('আপনার ক্যাটাগরি আপডেটের অনুমতি নেই।');
            }
            $id = (int) ($input['id'] ?? 0);
            $existing = $id > 0 ? $this->services->findCategoryById($id) : null;
            if ($existing === null) {
                return Api::fail('ক্যাটাগরি পাওয়া যায়নি।', [], 404);
            }
            $name = trim((string) ($input['name'] ?? $existing['name']));
            if ($name === '') {
                return Api::fail('ক্যাটাগরির নাম প্রয়োজন।');
            }
            $accent = (string) ($input['accent'] ?? $existing['accent'] ?? 'auto');
            if ($accent !== 'auto' && !$this->accents->isValid($accent)) {
                $accent = 'auto';
            }

            $this->services->updateCategory($id, [
                'name' => $name,
                'icon' => trim((string) ($input['icon'] ?? $existing['icon'] ?? '')) ?: 'grid',
                'description' => (string) ($input['description'] ?? $existing['description'] ?? ''),
                'accent' => $accent,
                'sort_order' => (int) ($input['sort_order'] ?? $existing['sort_order'] ?? 0),
                'status' => ($input['status'] ?? $existing['status']) === 'inactive' ? 'inactive' : 'active',
            ]);
            $this->logs->create([
                'user_id' => $adminId,
                'action' => 'admin.category.updated',
                'description' => "Category #{$id} updated",
                'metadata' => ['category_id' => $id],
            ]);

            return Api::ok(['message' => 'ক্যাটাগরি আপডেট হয়েছে।'], 'ক্যাটাগরি আপডেট হয়েছে।');
        }

        if ($do === 'toggle') {
            if (!$this->permissions->canAccessRoute($identity, 'admin-categories-update')) {
                return Api::forbidden('আপনার ক্যাটাগরি স্ট্যাটাস পরিবর্তনের অনুমতি নেই।');
            }
            $id = (int) ($input['id'] ?? 0);
            $cat = $this->services->findCategoryById($id);
            if ($cat === null) {
                return Api::fail('ক্যাটাগরি পাওয়া যায়নি।', [], 404);
            }
            $this->services->updateCategory($id, [
                'status' => $cat['status'] === 'active' ? 'inactive' : 'active',
            ]);

            return Api::ok(['message' => 'ক্যাটাগরি স্ট্যাটাস পরিবর্তন হয়েছে।'], 'ক্যাটাগরি স্ট্যাটাস পরিবর্তন হয়েছে।');
        }

        if ($do === 'delete') {
            if (!$this->permissions->canAccessRoute($identity, 'admin-categories-delete')) {
                return Api::forbidden('আপনার ক্যাটাগরি মুছে ফেলার অনুমতি নেই।');
            }
            $id = (int) ($input['id'] ?? 0);
            $category = $id > 0 ? $this->services->findCategoryById($id) : null;
            if ($category === null) {
                return Api::fail('ক্যাটাগরি পাওয়া যায়নি।', [], 404);
            }
            $this->services->deleteCategory($id);
            $this->logs->create([
                'user_id' => $adminId,
                'action' => 'admin.category.deleted',
                'description' => "Category '{$category['name']}' deleted",
                'metadata' => ['category_id' => $id],
            ]);

            return Api::ok(['message' => 'ক্যাটাগরি মুছে ফেলা হয়েছে।'], 'ক্যাটাগরি মুছে ফেলা হয়েছে।');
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
