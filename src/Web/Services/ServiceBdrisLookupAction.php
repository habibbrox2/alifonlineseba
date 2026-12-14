<?php

declare(strict_types=1);

namespace App\Web\Services;

use App\Auth\Identity;
use App\Repository\ServiceRepository;
use App\Service\BdrisClient;
use App\Service\BirthCertificateData;
use App\Service\BirthCertificatePdfRenderer;
use App\Service\ServiceDate;
use Nyholm\Psr7\Response;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;
use Yiisoft\Router\CurrentRoute;
use Yiisoft\Session\SessionInterface;
use Yiisoft\Yii\View\Renderer\WebViewRenderer;

final readonly class ServiceBdrisLookupAction
{
    public function __construct(
        private WebViewRenderer $view,
        private ServiceRepository $services,
        private BdrisClient $bdris,
        private BirthCertificatePdfRenderer $certificates,
        private SessionInterface $session,
    ) {
    }

    public function __invoke(ServerRequestInterface $request, CurrentRoute $route): ResponseInterface
    {
        $slug = (string) $route->getArgument('slug', '');
        $service = $this->services->findServiceBySlug($slug);
        if ($service === null || (string) ($service['status'] ?? '') !== 'active') {
            return new Response(302, ['Location' => '/services']);
        }
        if ((string) ($service['slug'] ?? '') !== 'birth-certificate') {
            return new Response(302, ['Location' => '/services/view/' . rawurlencode((string) $service['slug'])]);
        }

        if ($request->getMethod() === 'POST') {
            return $this->handlePost((array) $request->getParsedBody(), $service);
        }

        return $this->renderPage($service);
    }

    private function handlePost(array $input, array $service): ResponseInterface
    {
        $do = (string) ($input['do'] ?? '');
        $slug = (string) $service['slug'];

        if ($do === 'certificate') {
            return $this->certificate($service);
        }
        if ($do === 'clear') {
            $this->session->remove('bdris_user_result');
            $this->session->remove('bdris_user_service_slug');
            return new Response(302, ['Location' => '/services/bdris/' . $slug]);
        }

        $ubrn = preg_replace('/\D/', '', (string) ($input['ubrn'] ?? '')) ?? '';
        $birthDate = ServiceDate::canonical($input['birthdate'] ?? '') ?? '';
        $captcha = trim((string) ($input['captcha'] ?? ''));
        $token = trim((string) ($input['server_token'] ?? ''));
        $captchaDeText = trim((string) ($input['captcha_de_text'] ?? ''));

        $errors = [];
        if (strlen($ubrn) !== 17) {
            $errors[] = '১৭- ডিজিটের জন্ম নিবন্ধন নম্বর (UBRN) দিন।';
        }
        if ($birthDate === '') {
            $errors[] = 'সঠিক জন্মতারিখ দিন।';
        }
        if ($captcha === '') {
            $errors[] = 'ক্যাপচা লিখুন।';
        }
        if ($token === '' || $captchaDeText === '') {
            $errors[] = 'ক্যাপচা লোড হয়নি — আবার চেষ্টা করুন।';
        }

        if ($errors !== []) {
            $this->session->set('flash_error', implode(' ', $errors));
            return new Response(302, ['Location' => '/services/bdris/' . $slug]);
        }

        try {
            $record = $this->bdris->fetchBirth($this->sessionId(), $ubrn, $birthDate, $captcha, $token, $captchaDeText);
        } catch (\Throwable $e) {
            $this->session->set('flash_error', $e->getMessage());
            return new Response(302, ['Location' => '/services/bdris/' . $slug]);
        }

        $this->session->set('bdris_user_result', $record);
        $this->session->set('bdris_user_service_slug', $slug);
        $this->session->set('flash_success', 'জন্ম তথ্য পাওয়া গেছে — সনদ ডাউনলোড করুন।');
        return new Response(302, ['Location' => '/services/bdris/' . $slug]);
    }

    private function certificate(array $service): ResponseInterface
    {
        $record = $this->session->get('bdris_user_result');
        if (!is_array($record) || $this->session->get('bdris_user_service_slug') !== (string) $service['slug']) {
            $this->session->set('flash_error', 'আগে জন্ম তথ্য খুঁজুন।');
            return new Response(302, ['Location' => '/services/bdris/' . (string) $service['slug']]);
        }

        $data = BirthCertificateData::fromBdris($record);
        $filename = 'birth-certificate-' . preg_replace('/[^A-Za-z0-9_-]/', '', (string) ($data['registration_number'] ?? 'record')) . '.pdf';
        $pdf = $this->certificates->render($data);
        return new Response(200, [
            'Content-Type' => 'application/pdf',
            'Content-Disposition' => 'attachment; filename="' . $filename . '"',
            'Content-Length' => (string) strlen($pdf),
        ], $pdf);
    }

    private function renderPage(array $service): ResponseInterface
    {
        $captcha = null;
        $captchaError = null;
        try {
            $captcha = $this->bdris->initBirthCaptcha($this->sessionId());
        } catch (\Throwable $e) {
            $captchaError = $e->getMessage();
        }

        $record = $this->session->get('bdris_user_result');
        if (!is_array($record) || $this->session->get('bdris_user_service_slug') !== (string) $service['slug']) {
            $record = null;
        }

        return $this->view->render('site/services/bdris_lookup.twig', [
            'service' => $service,
            'captcha' => $captcha,
            'captchaError' => $captchaError,
            'record' => $record,
            'flash_success' => $this->session->get('flash_success'),
            'flash_error' => $this->session->get('flash_error'),
        ]);
    }

    private function sessionId(): string
    {
        $id = (string) $this->session->get('bdris_user_sid', '');
        if ($id === '') {
            $id = bin2hex(random_bytes(16));
            $this->session->set('bdris_user_sid', $id);
        }
        return $id;
    }
}
