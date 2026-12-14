<?php

declare(strict_types=1);

namespace App\Web\Account;

use App\Auth\Identity;
use App\Repository\BirthCertificateRepository;
use App\Service\StatusPresenter;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;
use Yiisoft\Yii\View\Renderer\WebViewRenderer;

/**
 * GET /birth-certificates — the certificates this user has issued, each with
 * a link to the stored PDF.
 *
 * The file is served by the existing `/service-requests/{id}/file` action,
 * which already re-checks ownership; this page only links to it. That is why
 * the row carries the order id rather than a path.
 */
final readonly class BirthCertificatesAction
{
    public function __construct(
        private WebViewRenderer $view,
        private BirthCertificateRepository $records,
    ) {}

    public function __invoke(ServerRequestInterface $request): ResponseInterface
    {
        /** @var Identity $identity */
        $identity = $request->getAttribute('identity');

        $rows = $this->records->forUser($identity->id);
        foreach ($rows as $i => $row) {
            $rows[$i]['status_label'] = StatusPresenter::label((string) ($row['status'] ?? ''));
            $rows[$i]['has_file'] = (string) ($row['deliverable_path'] ?? '') !== '';
        }

        return $this->view->render('site/account/birth-certificates.twig', [
            'rows' => $rows,
            'identity' => $identity,
        ]);
    }
}
