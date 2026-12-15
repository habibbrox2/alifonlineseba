<?php

declare(strict_types=1);

namespace App\Web\Services;

use App\Auth\Identity;
use App\Repository\ServiceRepository;
use App\Service\CategoryAccent;
use Nyholm\Psr7\Response;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;
use Yiisoft\Router\CurrentRoute;
use Yiisoft\Yii\View\Renderer\WebViewRenderer;

final readonly class CategoryAction
{
    public function __construct(
        private WebViewRenderer $view,
        private ServiceRepository $services,
        private CategoryAccent $accents,
    ) {}

    public function __invoke(ServerRequestInterface $request, CurrentRoute $route): ResponseInterface
    {
        /** @var Identity $identity */
        $identity = $request->getAttribute('identity');
        $slug = $route->getArgument('slug');
        $categories = $this->withCounts($this->services->allCategories());

        // /services — show all active services
        if ($slug === null) {
            $services = $this->withAccents($this->services->servicesByCategory(), true);
            return $this->view->render('site/services/category.twig', [
                'category' => [
                    'name' => 'সকল সার্ভিস',
                    'description' => 'All Seba এর সকল সার্ভিস একসাথে',
                    'icon' => 'layers',
                ],
                'services' => $services,
                'categories' => $categories,
                'isAll' => true,
                'identity' => $identity,
            ]);
        }

        $category = $this->services->findCategoryBySlug($slug);

        if ($category === null) {
            return new Response(302, ['Location' => '/services']);
        }

        $services = $this->withAccents($this->services->servicesByCategory((int) $category['id']));

        return $this->view->render('site/services/category.twig', [
            'category' => $category,
            'services' => $services,
            'categories' => $categories,
            'isAll' => false,
            'identity' => $identity,
        ]);
    }

    /**
     * Stamp every category with its live service count, so the listing's
     * category chips can show how much sits behind each one — and leave out
     * the categories that would filter down to nothing.
     *
     * @param list<array<string, mixed>> $categories
     * @return list<array<string, mixed>>
     */
    private function withCounts(array $categories): array
    {
        $counts = $this->services->serviceCountsByCategory();

        return array_map(static function (array $cat) use ($counts): array {
            $cat['service_count'] = $counts[(int) $cat['id']] ?? 0;
            return $cat;
        }, $categories);
    }

    /**
     * Stamp every service with its category's accent key, so a card can be
     * tinted per category even on the mixed /services listing. On that
     * listing ($withCategoryMeta) the category name and slug ride along too:
     * the card prints the name as its caption and the live search matches on
     * it. On a single-category page the caption would repeat the page title
     * on every card, so it stays off there.
     *
     * @param list<array<string, mixed>> $services
     * @return list<array<string, mixed>>
     */
    private function withAccents(array $services, bool $withCategoryMeta = false): array
    {
        $byId = [];
        foreach ($this->services->allCategories(false) as $cat) {
            $byId[(int) $cat['id']] = $cat;
        }

        return array_map(function (array $svc) use ($byId, $withCategoryMeta): array {
            $cat = $byId[(int) $svc['category_id']] ?? null;
            $svc['accent'] = $cat !== null
                ? $this->accents->key($cat)
                : CategoryAccent::DEFAULT_ACCENT;
            if ($withCategoryMeta && $cat !== null) {
                $svc['category_name'] = $cat['name'];
                $svc['category_slug'] = $cat['slug'];
            }
            return $svc;
        }, $services);
    }
}
