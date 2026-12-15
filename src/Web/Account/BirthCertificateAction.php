<?php

declare(strict_types=1);

namespace App\Web\Account;

use App\Auth\Identity;
use App\Repository\ServiceRepository;
use App\Service\BdrisClient;
use App\Service\BirthCertificateData;
use App\Service\BirthCertificateService;
use App\Service\ServiceDate;
use Nyholm\Psr7\Response;
use Psr\Http\Message\ResponseInterface;
use Psr\Http\Message\ServerRequestInterface;
use Yiisoft\Session\SessionInterface;
use Yiisoft\Yii\View\Renderer\WebViewRenderer;

/**
 * The customer's certificate flow, in two catalog flavours:
 *
 *  - auto (`/birth-certificate`): the portal's captcha can only be answered
 *    by the person looking at it, so it takes two steps — first the captcha
 *    (and the UBRN + date of birth) are posted, BDRIS is asked, and the
 *    parsed record is kept in the session; then the certificate form is
 *    shown prefilled from that record (the customer types the address, the
 *    one thing BDRIS does not return), and submitting it charges the
 *    service price and issues the PDF.
 *  - manual (`/birth-certificate/manual`): no lookup at all — the customer
 *    types the whole record into the same form, and the submit issues
 *    against the manual catalog entry through the same path.
 *
 * The looked-up record never goes into the database at step 1: an abandoned
 * lookup is not a document, and a half-finished session should leave
 * nothing behind.
 */
final readonly class BirthCertificateAction
{
    /** The session key holding the parsed BDRIS record between the steps. */
    private const SESSION_KEY = 'birth_certificate_lookup';

    /** How long a lookup stays usable before the captcha's session is stale. */
    private const LOOKUP_TTL = 1800;

    /** The catalog entries that price the two flows. */
    private const SERVICE_SLUG = 'birth-certificate';
    private const MANUAL_SERVICE_SLUG = 'birth-certificate-copy';

    public function __construct(
        private WebViewRenderer $view,
        private BdrisClient $bdris,
        private SessionInterface $session,
        private ServiceRepository $services,
        private BirthCertificateService $certificates,
    ) {}

    public function __invoke(ServerRequestInterface $request): ResponseInterface
    {
        /** @var Identity $identity */
        $identity = $request->getAttribute('identity');
        $manual = self::isManual($request);
        $ajax = $request->getHeaderLine('X-Requested-With') === 'XMLHttpRequest';

        if ($request->getMethod() === 'POST') {
            $input = (array) $request->getParsedBody();

            return match ((string) ($input['do'] ?? '')) {
                'lookup' => $manual
                    ? new Response(302, ['Location' => '/birth-certificate/manual'])
                    : $this->lookup($input, $ajax),
                'reset' => $manual
                    ? new Response(302, ['Location' => '/birth-certificate/manual'])
                    : $this->resetLookup($ajax),
                'refresh_captcha' => $manual
                    ? new Response(302, ['Location' => '/birth-certificate/manual'])
                    : $this->refreshCaptcha($ajax),
                'submit' => $this->submit($input, $identity, $request, $manual),
                default => new Response(302, ['Location' => $manual ? '/birth-certificate/manual' : '/birth-certificate']),
            };
        }

        return $this->page(manual: $manual);
    }

    /** The manual flavour is its own route, so the path carries the mode. */
    private static function isManual(ServerRequestInterface $request): bool
    {
        return str_ends_with(rtrim($request->getUri()->getPath(), '/'), '/manual');
    }

    private function lookup(array $input, bool $ajax): ResponseInterface
    {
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
            if ($ajax) {
                return $this->lookupJson(false, $errors);
            }

            $this->session->set('flash_error', implode(' ', $errors));

            return new Response(302, ['Location' => '/birth-certificate']);
        }

        try {
            $record = $this->bdris->fetchBirth($this->sessionId(), $ubrn, $birthDate, $captcha, $token, $captchaDeText);
        } catch (\Throwable $e) {
            if ($ajax) {
                return $this->lookupJson(false, [$e->getMessage()]);
            }

            $this->session->set('flash_error', $e->getMessage());

            return new Response(302, ['Location' => '/birth-certificate']);
        }

        $this->session->set(self::SESSION_KEY, ['record' => $record, 'at' => time()]);

        if ($ajax) {
            return $this->lookupJson(true, [], $record);
        }

        $this->session->set('flash_success', 'BDRIS থেকে জন্ম তথ্য পাওয়া গেছে — ফর্মটি পূরণ করে সনদ তৈরি করুন।');

        return new Response(302, ['Location' => '/birth-certificate']);
    }

    /**
     * The lookup answer for the live (AJAX) form: either the record's
     * prefilled values, or the errors plus a fresh captcha (the portal
     * captcha is single-use, so every failure needs a new one).
     *
     * @param string[] $errors
     * @param array<string, string>|null $record
     */
    private function lookupJson(bool $ok, array $errors, ?array $record = null, bool $reset = false): ResponseInterface
    {
        $payload = ['ok' => $ok, 'errors' => $errors];

        if ($reset) {
            $payload['reset'] = true;
            $payload['values'] = BirthCertificateData::prefill([], []);
        }

        if ($ok && $record !== null) {
            $payload['values'] = BirthCertificateData::prefill($record, []);
        } else {
            try {
                $payload['captcha'] = $this->bdris->initBirthCaptcha($this->sessionId());
            } catch (\Throwable) {
                $payload['captcha'] = null;
            }
        }

        return new Response(
            200,
            ['Content-Type' => 'application/json'],
            json_encode($payload, JSON_UNESCAPED_UNICODE) ?: '{}',
        );
    }

    /**
     * Abandon the looked-up record so a different UBRN can be fetched,
     * without placing (or being forced through) an order first.
     */
    private function resetLookup(bool $ajax): ResponseInterface
    {
        $this->session->remove(self::SESSION_KEY);

        if ($ajax) {
            return $this->lookupJson(false, [], null, true);
        }

        return new Response(302, ['Location' => '/birth-certificate']);
    }

    /**
     * A fresh captcha for the lookup card, fetched over AJAX so refreshing
     * the image never reloads the page (typed UBRN/date stay put). Without
     * JavaScript the same request is a plain post back to the lookup step,
     * which re-renders with a new captcha.
     */
    private function refreshCaptcha(bool $ajax): ResponseInterface
    {
        if (!$ajax) {
            return new Response(302, ['Location' => '/birth-certificate']);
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

    private function submit(array $input, Identity $identity, ServerRequestInterface $request, bool $manual): ResponseInterface
    {
        $base = $manual ? '/birth-certificate/manual' : '/birth-certificate';

        if (!$manual && $this->lookupRecord() === null) {
            $this->session->set('flash_error', 'সেশনের লুকআপের মেয়াদ শেষ — আবার জন্ম তথ্য আনুন।');

            return new Response(302, ['Location' => $base]);
        }

        $values = self::postedValues($input);
        $service = $this->services->findServiceBySlug($manual ? self::MANUAL_SERVICE_SLUG : self::SERVICE_SLUG);
        if ($service === null || (string) ($service['status'] ?? '') !== 'active') {
            $this->session->set('flash_error', 'সার্ভিসটি এখন পাওয়া যাচ্ছে না।');

            return new Response(302, ['Location' => $base]);
        }

        $result = $this->certificates->issue(
            $service,
            $identity,
            $values,
            $_SERVER['REMOTE_ADDR'] ?? '-',
            substr((string) ($_SERVER['HTTP_USER_AGENT'] ?? ''), 0, 512),
        );

        if (!$result->success) {
            // The form comes back with what the customer typed and the
            // reasons beside it.
            return $this->page(
                $result->errors,
                BirthCertificateData::withComposedAddress($values),
                $result->errors !== [] ? 'নিচের ঘরগুলো ঠিক করুন।' : $result->message,
                manual: $manual,
            );
        }

        $this->session->remove(self::SESSION_KEY);
        $this->session->set('flash_success', $result->message);

        return new Response(302, ['Location' => '/birth-certificates']);
    }

    /**
     * Step 1 or step 2 (or the manual form), depending on whether a lookup
     * is waiting.
     *
     * @param array<string, string> $errors field-keyed messages from a failed submit
     * @param array<string, string>|null $posted the values to put back in the form
     */
    private function page(array $errors = [], ?array $posted = null, string $formError = '', bool $manual = false): ResponseInterface
    {
        $lookup = $manual ? null : $this->lookupRecord();
        $service = $this->services->findServiceBySlug($manual ? self::MANUAL_SERVICE_SLUG : self::SERVICE_SLUG);

        $captcha = null;
        $lookupError = '';
        if ($lookup === null && !$manual) {
            try {
                $captcha = $this->bdris->initBirthCaptcha($this->sessionId());
            } catch (\Throwable $e) {
                $lookupError = $e->getMessage();
            }
        }

        // The form markup is always rendered (hidden until a lookup lands
        // in the auto flow) so the live lookup can fill it without a reload;
        // a refresh still re-renders it prefilled from the session record.
        $values = $manual
            ? BirthCertificateData::prefill([], $posted ?? [])
            : ($lookup === null ? BirthCertificateData::prefill([], []) : BirthCertificateData::prefill($lookup, $posted ?? []));
        $groups = [];
        $byName = [];
        foreach (BirthCertificateData::formFields() as $field) {
            $byName[$field->name] = $field;
        }
        foreach (BirthCertificateData::FORM_GROUPS as $label => $names) {
            foreach ($names as $name) {
                $field = $byName[$name] ?? null;
                if ($field === null) {
                    continue;
                }
                $groups[$label][] = [
                    'name' => $field->name,
                    'label' => $field->label,
                    'type' => $field->type,
                    'required' => $field->required,
                    'placeholder' => $field->placeholder,
                    'value' => $values[$field->name] ?? '',
                    'error' => $errors[$field->name] ?? '',
                ];
            }
        }

        return $this->view->render('site/account/birth-certificate.twig', [
            'manual' => $manual,
            'captcha' => $captcha,
            'lookupError' => $lookupError,
            'lookup' => $lookup,
            'groups' => $groups,
            'formError' => $formError,
            'errors' => $errors,
            'service' => $service,
        ]);
    }

    /** The session record, or null once it is older than the TTL. */
    private function lookupRecord(): ?array
    {
        $stored = $this->session->get(self::SESSION_KEY);
        if (!is_array($stored) || !is_array($stored['record'] ?? null)) {
            return null;
        }

        if ((int) ($stored['at'] ?? 0) < time() - self::LOOKUP_TTL) {
            $this->session->remove(self::SESSION_KEY);

            return null;
        }

        return $stored['record'];
    }

    /**
     * The certificate fields as posted, bounded.
     *
     * @return array<string, string>
     */
    private static function postedValues(array $input): array
    {
        $values = [];
        foreach (BirthCertificateData::formFields() as $field) {
            $raw = $input[$field->name] ?? '';
            if (!is_scalar($raw)) {
                continue;
            }
            $values[$field->name] = mb_substr(trim((string) $raw), 0, $field->type === 'textarea' ? 1000 : 200);
        }

        return $values;
    }

    private function sessionId(): string
    {
        return $this->session->getId() ?? 'anonymous';
    }
}
