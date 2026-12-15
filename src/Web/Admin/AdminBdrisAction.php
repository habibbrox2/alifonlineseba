<?php

declare(strict_types=1);

namespace App\Web\Admin;

use App\Auth\Identity;
use App\Repository\ActivityLogRepository;
use App\Repository\ServiceOrderRepository;
use App\Service\BdrisClient;
use App\Service\BirthCertificateData;
use App\Service\BirthCertificatePdfRenderer;
use App\Service\PermissionService;
use App\Service\ServiceDate;
use App\Service\ServiceRequestAdminService;
use App\Service\StatusPresenter;
use Nyholm\Psr7\Response;
use Nyholm\Psr7\UploadedFile;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;
use Psr\Http\Message\UploadedFileInterface;
use Yiisoft\Session\SessionInterface;
use Yiisoft\Yii\View\Renderer\WebViewRenderer;

/**
 * GET|POST /admin/bdris — the operator's birth-registration lookup.
 *
 * The BDRIS portal's search is captcha-guarded, so this cannot be a customer
 * provider that runs on its own: the operator opens the page, reads the
 * captcha, and submits the 17-digit UBRN with the date of birth. On success
 * the parsed record is kept in the session and can be turned into a
 * certificate PDF from the same page.
 *
 * The session cookie jar is what ties the captcha request to the search
 * request; see {@see BdrisClient}. The parsed record is deliberately not
 * written to the database: it is somebody's real registration data and this
 * tool is a way to print it, not a second registry.
 *
 * Passing `?order=<id>` (the order desk links here for a birth order) turns
 * the generated certificate into the order's deliverable instead of a bare
 * download. The record itself still lives only in the session.
 */
final readonly class AdminBdrisAction
{
    public function __construct(
        private WebViewRenderer $view,
        private BdrisClient $bdris,
        private BirthCertificatePdfRenderer $certificates,
        private PermissionService $permissions,
        private ActivityLogRepository $logs,
        private ServiceOrderRepository $orders,
        private ServiceRequestAdminService $orderService,
        private SessionInterface $session,
    ) {}

    public function __invoke(ServerRequestInterface $request): ResponseInterface
    {
        /** @var Identity $identity */
        $identity = $request->getAttribute('identity');

        if (!$this->permissions->hasPermission($identity, 'admin-bdris')) {
            $this->session->set('flash_error', 'আপনার এই পেজে প্রবেশের অনুমতি নেই।');

            return new Response(302, ['Location' => '/admin']);
        }

        if ($request->getMethod() === 'POST') {
            $ajax = $request->getHeaderLine('X-Requested-With') === 'XMLHttpRequest';

            return $this->handlePost((array) $request->getParsedBody(), $identity, $ajax);
        }

        return $this->renderPage($request);
    }

    private function handlePost(array $input, Identity $identity, bool $ajax): ResponseInterface
    {
        $do = (string) ($input['do'] ?? '');
        $orderId = (int) ($input['order_id'] ?? 0);
        $back = $orderId > 0 ? '/admin/bdris?order=' . $orderId : '/admin/bdris';

        if ($do === 'attach_certificate') {
            return $this->attachCertificate($orderId, $identity);
        }

        if ($do === 'certificate') {
            return $this->certificate((string) ($input['inline'] ?? '') === '1');
        }

        if ($do === 'clear') {
            $this->session->remove('bdris_result');

            return new Response(302, ['Location' => $back]);
        }

        if ($do === 'demo') {
            return $this->loadDemo($orderId, $identity);
        }

        if ($do === 'refresh_captcha') {
            return $this->refreshCaptcha($ajax, $back);
        }

        // Anything else is a lookup attempt. A captcha is single-use, so the
        // page is always returned to a fresh one afterwards.
        $ubrn = preg_replace('/\D/', '', (string) ($input['ubrn'] ?? '')) ?? '';
        $birthDate = ServiceDate::canonical($input['birthdate'] ?? '') ?? '';
        $captcha = trim((string) ($input['captcha'] ?? ''));
        $token = trim((string) ($input['server_token'] ?? ''));
        $captchaDeText = trim((string) ($input['captcha_de_text'] ?? ''));

        $errors = [];
        if (strlen($ubrn) !== 17) {
            $errors[] = '১৭ ডিজিটের জন্ম নিবন্ধন নম্বর (UBRN) দিন।';
        }
        if ($birthDate === '') {
            $errors[] = 'সঠিক জন্মতারিখ দিন।';
        }
        if ($captcha === '') {
            $errors[] = 'ক্যাপচা লিখুন।';
        }
        if ($token === '' || $captchaDeText === '') {
            $errors[] = 'ক্যাপচা মেয়াদোত্তীর্ণ হয়েছে — আবার চেষ্টা করুন।';
        }

        if ($errors !== []) {
            $this->session->set('flash_error', implode(' ', $errors));

            return new Response(302, ['Location' => $back]);
        }

        try {
            $record = $this->bdris->fetchBirth($this->sessionId(), $ubrn, $birthDate, $captcha, $token, $captchaDeText);
        } catch (\Throwable $e) {
            $this->session->set('flash_error', $e->getMessage());

            return new Response(302, ['Location' => $back]);
        }

        $this->session->set('bdris_result', $record);
        $this->logs->create([
            'user_id' => $identity->id,
            'action' => 'bdris.lookup',
            'description' => 'BDRIS birth record looked up',
            'ip_address' => $_SERVER['REMOTE_ADDR'] ?? null,
            'user_agent' => substr((string) ($_SERVER['HTTP_USER_AGENT'] ?? ''), 0, 512),
            // No name, no UBRN, no address: the log says that a lookup
            // happened, not whose record it was.
        ]);

        // The lookup is the operator starting the job, so the order says so:
        // `processing` tells the customer their certificate is being prepared
        // and puts the row in the state where the finished file can be
        // approved. It moves no money by itself — approval still does that.
        $statusNote = '';
        if ($orderId > 0) {
            [$statusOk, $statusMessage] = $this->orderService->setStatus(
                $orderId,
                StatusPresenter::PROCESSING,
                $identity,
                'BDRIS lookup completed',
            );
            $statusNote = $statusOk ? ' ' . $statusMessage : '';
        }

        $this->session->set('flash_success', 'জন্ম তথ্য পাওয়া গেছে — সনদ ডাউনলোড বা অর্ডারে যুক্ত করতে পারবেন।' . $statusNote);

        return new Response(302, ['Location' => $back]);
    }

    /**
     * Attach the certificate for the session's record to an order.
     *
     * The record is re-read from the session rather than taken from hidden
     * form fields: a posted certificate body would be editable by whoever
     * holds the session, and a registrar's document should not be assembled
     * from values the browser chose.
     *
     * The actual write goes through {@see ServiceRequestAdminService::attachDeliverable()}
     * so this path gets the same storage validation, customer notification and
     * activity log as a file uploaded on the order desk.
     */
    private function attachCertificate(int $orderId, Identity $identity): ResponseInterface
    {
        if ($orderId <= 0 || $this->orders->findById($orderId) === null) {
            $this->session->set('flash_error', 'অর্ডারটি পাওয়া যায়নি — অর্ডার ডেস্ক থেকে আবার খুলুন।');

            return new Response(302, ['Location' => '/admin/orders']);
        }

        $desk = '/admin/orders/' . $orderId;
        $record = $this->session->get('bdris_result');
        if (!is_array($record)) {
            $this->session->set('flash_error', 'আগে জন্ম তথ্য খুঁজে বের করুন।');

            return new Response(302, ['Location' => '/admin/bdris?order=' . $orderId]);
        }

        [$pdf, $error] = $this->certificateFor($record);
        if ($pdf === null) {
            $this->session->set('flash_error', (string) $error);

            return new Response(302, ['Location' => '/admin/bdris?order=' . $orderId]);
        }

        $number = preg_replace('/[^0-9A-Za-z_-]/', '', (string) $record['registration_number']) ?: 'record';

        [$ok, $message] = $this->orderService->attachDeliverable(
            $orderId,
            self::pdfUpload($pdf, 'birth-certificate-' . $number . '.pdf'),
            $identity,
        );

        $this->session->set($ok ? 'flash_success' : 'flash_error', $message);

        return new Response(302, ['Location' => $ok ? $desk : '/admin/bdris?order=' . $orderId]);
    }

    /**
     * Stream the certificate for the record already in the session.
     *
     * $inline is the difference between the "preview" and "download" buttons:
     * both return the same bytes, only the disposition differs.
     */
    private function certificate(bool $inline = false): ResponseInterface
    {
        $record = $this->session->get('bdris_result');
        if (!is_array($record)) {
            $this->session->set('flash_error', 'আগে জন্ম তথ্য খুঁজে বের করুন।');

            return new Response(302, ['Location' => '/admin/bdris']);
        }

        $values = BirthCertificateData::fromBdris($record);
        [$pdf, $error] = $this->certificateFor($record);
        if ($pdf === null) {
            $this->session->set('flash_error', (string) $error);

            return new Response(302, ['Location' => '/admin/bdris']);
        }

        $number = preg_replace('/[^0-9A-Za-z_-]/', '', (string) $values['registration_number']) ?: 'record';

        return new Response(
            200,
            [
                'Content-Type' => 'application/pdf',
                'Content-Disposition' => ($inline ? 'inline' : 'attachment') . '; filename="birth-certificate-' . $number . '.pdf"',
                'Content-Length' => (string) strlen($pdf),
            ],
            $pdf,
        );
    }

    /**
     * The certificate PDF for a stored record, or the reason it cannot be made.
     *
     * @return array{0: ?string, 1: ?string} [PDF bytes, error message]
     */
    private function certificateFor(array $record): array
    {
        $values = BirthCertificateData::fromBdris($record);
        $errors = BirthCertificateData::validate($values);
        if ($errors !== []) {
            return [null, implode(' ', $errors)];
        }

        return [$this->certificates->render($values), null];
    }

    /**
     * Load a clearly fictional record instead of calling BDRIS.
     *
     * The point is QA: the captcha is a human step, so without this the order
     * → lookup → certificate → approve path could only be exercised by a
     * person solving one. The record is marked `_demo`, every value is
     * invented, and the certificate prints the notice.
     *
     * Disabled in production. Attaching a demo certificate to a real order and
     * approving it would pay an operator for work that was never done, and no
     * amount of "the admin probably meant it" makes that acceptable.
     */
    private function loadDemo(int $orderId, Identity $identity): ResponseInterface
    {
        if (\App\Env::isProd()) {
            $this->session->set('flash_error', 'ডেমো মোড এই পরিবেশে বন্ধ আছে।');

            return new Response(302, ['Location' => '/admin/bdris']);
        }

        $this->session->set('bdris_result', self::demoRecord());
        $this->logs->create([
            'user_id' => $identity->id,
            'action' => 'bdris.demo',
            'description' => 'Demo birth-certificate record loaded (no BDRIS request)',
            'ip_address' => $_SERVER['REMOTE_ADDR'] ?? null,
            'user_agent' => substr((string) ($_SERVER['HTTP_USER_AGENT'] ?? ''), 0, 512),
        ]);

        $statusNote = '';
        if ($orderId > 0) {
            [$statusOk, $statusMessage] = $this->orderService->setStatus(
                $orderId,
                StatusPresenter::PROCESSING,
                $identity,
                'Demo BDRIS record loaded',
            );
            $statusNote = $statusOk ? ' ' . $statusMessage : '';
        }

        $this->session->set('flash_success', 'ডেমো জন্ম তথ্য লোড হয়েছে — কোনো BDRIS অনুরোধ হয়নি।' . $statusNote);

        return new Response(302, ['Location' => $orderId > 0 ? '/admin/bdris?order=' . $orderId : '/admin/bdris']);
    }

    /**
     * The demo record, shaped exactly like a parsed BDRIS result.
     *
     * Every value is invented and the registration number is deliberately
     * impossible-looking; nothing here may resolve to a real person.
     *
     * @return array<string, string>
     */
    public static function demoRecord(): array
    {
        return [
            '_demo' => '1',
            'registration_number' => '20019999999999999',
            'registration_date' => '2010-02-01',
            'issuance_date' => '2010-02-05',
            'registration_office' => 'Demo Union Parishad',
            'name_bn' => 'ডেমো শিশু',
            'name_en' => 'Demo Child',
            'birth_date' => '2010-01-15',
            'sex_en' => 'Female',
            'father_name_bn' => 'ডেমো পিতা',
            'father_name_en' => 'Demo Father',
            'mother_name_bn' => 'ডেমো মাতা',
            'mother_name_en' => 'Demo Mother',
            'place_of_birth_bn' => 'ঢাকা',
            'place_of_birth_en' => 'Dhaka',
            'office_location_en' => 'Demo Union, Savar, Dhaka.',
            'union_en' => 'Demo Union',
            'upazila_en' => 'Savar',
            'district_en' => 'Dhaka',
        ];
    }

    /**
     * A fresh captcha for the lookup form, fetched over AJAX so refreshing
     * the image never reloads the page (typed UBRN/date stay put, and an
     * order context keeps its `order_id`). Without JavaScript the same
     * request is a plain post back to this page, which re-renders with a
     * new captcha — the old reload link's behaviour.
     */
    private function refreshCaptcha(bool $ajax, string $back): ResponseInterface
    {
        if (!$ajax) {
            return new Response(302, ['Location' => $back]);
        }

        try {
            $payload = [
                'ok' => true,
                'errors' => [],
                'captcha' => $this->bdris->initBirthCaptcha($this->sessionId()),
            ];
        } catch (\Throwable $e) {
            $payload = ['ok' => false, 'errors' => [$e->getMessage()], 'captcha' => null];
        }

        return new Response(
            200,
            ['Content-Type' => 'application/json'],
            json_encode($payload, JSON_UNESCAPED_UNICODE) ?: '{}',
        );
    }

    private function renderPage(ServerRequestInterface $request): ResponseInterface
    {
        $result = $this->session->get('bdris_result');
        $result = is_array($result) ? $result : null;

        $query = $request->getQueryParams();
        $orderId = (int) ($query['order'] ?? 0);
        $order = $orderId > 0 ? $this->orders->findById($orderId) : null;

        $captcha = null;
        $error = null;
        if ($result === null) {
            try {
                $captcha = $this->bdris->initBirthCaptcha($this->sessionId());
            } catch (\Throwable $e) {
                $error = $e->getMessage();
            }
        }

        return $this->view->render('site/admin/bdris.twig', [
            'captcha' => $captcha,
            'error' => $error,
            'result' => $result,
            'order' => $order,
            'query' => $query,
            // QA aid only. In production the button is not drawn and the POST
            // refuses anyway (see loadDemo()).
            'demoMode' => !\App\Env::isProd(),
            'identity' => $request->getAttribute('identity'),
        ]);
    }

    /**
     * The rendered PDF as an upload, which is what `DeliverableStorage` accepts.
     *
     * The same trick as {@see \App\Service\ServiceManager::settleAutoOrders()}:
     * reusing the storage's sniffing and size checks is worth more than a
     * second entry point that would duplicate them. `moveTo()` falls back to a
     * stream copy for a file that never came through an HTTP POST.
     */
    private static function pdfUpload(string $bytes, string $name): UploadedFileInterface
    {
        $stream = fopen('php://temp', 'r+b');
        fwrite($stream, $bytes);
        rewind($stream);

        return new UploadedFile($stream, strlen($bytes), UPLOAD_ERR_OK, $name, 'application/pdf');
    }

    private function sessionId(): string
    {
        return $this->session->getId() ?? 'anonymous';
    }
}
