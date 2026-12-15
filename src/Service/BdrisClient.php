<?php

declare(strict_types=1);

namespace App\Service;

use DOMDocument;
use DOMXPath;
use RuntimeException;

/**
 * Client for the government birth- and death-registration verification
 * portal (everify.bdris.gov.bd).
 *
 * The portal guards its search with a captcha, so this cannot run unattended:
 * {@see initBirthCaptcha()} and {@see initDeathCaptcha()} fetch the page, its
 * hidden token and the captcha image, a person reads the image, and
 * {@see fetchBirth()} / {@see fetchDeath()} post the answer back with the
 * same session cookies. That is why the only caller is the operator tool
 * under /admin, never a customer-facing provider.
 *
 * The portal has no API and no documentation; the two endpoints and the table
 * layout parsed here are what its own pages use. Everything is therefore
 * defensive: a changed page yields "could not parse", never a half-filled
 * certificate.
 *
 * cURL is the primary transport — the cookie jar is the whole mechanism.
 * Hosts without ext-curl (some shared hosting) fall back to PHP streams
 * driving the same jar, so the lookup keeps working there. Cookies are
 * kept per PHP session in a file under `runtime/`, outside the web root.
 */
final class BdrisClient
{
    public const BASE_URL = 'https://everify.bdris.gov.bd';

    private const USER_AGENT = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/142.0.0.0 Safari/537.36';

    private const CONNECT_TIMEOUT = 10;

    private const TIMEOUT = 30;

    public function __construct(
        private readonly string $storageDir,
    ) {}

    public static function storageDir(): string
    {
        return dirname(__DIR__, 2) . '/runtime/bdris';
    }

    /**
     * Load the birth verification page and return what the form needs.
     *
     * @return array{token: string, captcha_de_text: string, captcha_data_uri: string}
     *
     * @throws RuntimeException when the portal cannot be read
     */
    public function initBirthCaptcha(string $sessionId): array
    {
        return $this->initCaptcha($sessionId, '/UBRNVerification', 'জন্ম নিবন্ধন');
    }

    /**
     * Load the death verification page and return what the form needs.
     *
     * @return array{token: string, captcha_de_text: string, captcha_data_uri: string}
     *
     * @throws RuntimeException when the portal cannot be read
     */
    public function initDeathCaptcha(string $sessionId): array
    {
        return $this->initCaptcha($sessionId, '/UDRNVerification', 'মৃত্যু নিবন্ধন');
    }

    /**
     * @return array{token: string, captcha_de_text: string, captcha_data_uri: string}
     */
    private function initCaptcha(string $sessionId, string $path, string $label): array
    {
        $cookie = $this->cookieFile($sessionId);
        $html = $this->httpGet(self::BASE_URL . $path, $cookie);
        if ($html === '') {
            throw new RuntimeException($label . ' যাচাই পেজ খোলা যায়নি।');
        }

        $xp = self::xpath($html);
        $token = trim((string) $xp->evaluate("string(//input[@name='__RequestVerificationToken']/@value)"));
        $captchaDeText = trim((string) $xp->evaluate("string(//input[@name='CaptchaDeText']/@value)"));

        if ($token === '' || $captchaDeText === '') {
            throw new RuntimeException('BDRIS পেজ থেকে টোকেন বা ক্যাপচা পাওয়া যায়নি — সাইটটি হয়তো বদলেছে।');
        }

        $image = $this->httpGet(
            self::BASE_URL . '/DefaultCaptcha/Generate?t=' . rawurlencode($captchaDeText),
            $cookie,
            self::BASE_URL . $path,
        );
        if ($image === '') {
            throw new RuntimeException('ক্যাপচা ছবি আনা যায়নি।');
        }

        return [
            'token' => $token,
            'captcha_de_text' => $captchaDeText,
            'captcha_data_uri' => 'data:image/png;base64,' . base64_encode($image),
        ];
    }

    /**
     * Post the UBRN, date of birth and captcha answer, and parse the record.
     *
     * @param string $birthDate `Y-m-d`
     * @return array<string, string> parsed certificate fields
     *
     * @throws RuntimeException when the portal rejects the captcha or the
     *                          response cannot be parsed
     */
    public function fetchBirth(
        string $sessionId,
        string $ubrn,
        string $birthDate,
        string $captcha,
        string $token,
        string $captchaDeText,
    ): array {
        $html = $this->httpPostMultipart(
            self::BASE_URL . '/UBRNVerification/Search',
            [
                '__RequestVerificationToken' => $token,
                'UBRN' => $ubrn,
                'BirthDate' => $birthDate,
                'CaptchaDeText' => $captchaDeText,
                'CaptchaInputText' => $captcha,
            ],
            $this->cookieFile($sessionId),
            self::BASE_URL . '/UBRNVerification',
        );

        $parsed = self::parseBirthHtml($html);
        if (($parsed['registration_number'] ?? '') === '') {
            throw new RuntimeException(self::failureMessage($html));
        }

        return $parsed;
    }

    /**
     * Post the UDRN, date of death and captcha answer, and parse the record.
     *
     * The death form reuses the birth form's field names (UBRN/BirthDate) on
     * its own endpoint; that is the portal's doing, not a typo here.
     *
     * @param string $deathDate `Y-m-d`
     * @return array<string, string> parsed death fields
     *
     * @throws RuntimeException when the portal rejects the captcha or the
     *                          response cannot be parsed
     */
    public function fetchDeath(
        string $sessionId,
        string $udrn,
        string $deathDate,
        string $captcha,
        string $token,
        string $captchaDeText,
    ): array {
        $html = $this->httpPostForm(
            self::BASE_URL . '/UDRNVerification/Search',
            [
                '__RequestVerificationToken' => $token,
                'UBRN' => $udrn,
                'BirthDate' => $deathDate,
                'CaptchaDeText' => $captchaDeText,
                'CaptchaInputText' => $captcha,
            ],
            $this->cookieFile($sessionId),
            self::BASE_URL . '/UDRNVerification',
        );

        $parsed = self::parseDeathHtml($html);
        if (($parsed['registration_number'] ?? '') === '') {
            throw new RuntimeException(self::deathFailureMessage($html));
        }

        return $parsed;
    }

    /**
     * The portal's own validation messages.
     *
     * The search page renders them into `.text-danger` spans, and they are the
     * only way to tell "the captcha was wrong" from "no such record" without
     * guessing. Public so the parser can be tested against a saved failure
     * page without touching the network.
     *
     * @return string[]
     */
    public static function validationMessages(string $html): array
    {
        if (trim($html) === '') {
            return [];
        }

        $xp = self::xpath($html);
        $found = [];
        foreach ($xp->query('//*[contains(@class,"text-danger")]') ?: [] as $node) {
            $text = trim((string) preg_replace('/\s+/', ' ', $node->textContent));
            if ($text !== '') {
                $found[] = $text;
            }
        }

        return array_values(array_unique($found));
    }

    /**
     * A Bengali reason for a lookup that produced no record.
     *
     * The portal always echoes a date-format message next to a captcha failure
     * (its own regex is applied to a non-ISO rendering server-side), so the
     * captcha is checked first: it is the one the user can act on.
     */
    private static function failureMessage(string $html): string
    {
        $messages = strtolower(implode(' ', self::validationMessages($html)));

        if (str_contains($messages, 'captcha')) {
            return 'ক্যাপচা সঠিক নয় বা মেয়াদোত্তীর্ণ হয়েছে — নতুন ক্যাপচা দিয়ে আবার চেষ্টা করুন।';
        }
        if (str_contains($messages, 'birthdate') || str_contains($messages, 'yyyy-mm-dd')) {
            return 'জন্মতারিখের ফরম্যাট সঠিক নয় (YYYY-MM-DD) — নম্বর ও জন্মতারিখ মিলিয়ে আবার চেষ্টা করুন।';
        }

        return 'জন্ম তথ্য পাওয়া যায়নি — নম্বর ও জন্মতারিখ মিলিয়ে আবার চেষ্টা করুন।';
    }

    /** A Bengali reason for a death lookup that produced no record. */
    private static function deathFailureMessage(string $html): string
    {
        $messages = strtolower(implode(' ', self::validationMessages($html)));

        if (str_contains($messages, 'captcha')) {
            return 'ক্যাপচা সঠিক নয় বা মেয়াদোত্তীর্ণ হয়েছে — নতুন ক্যাপচা দিয়ে আবার চেষ্টা করুন।';
        }

        return 'মৃত্যু তথ্য পাওয়া যায়নি — নম্বর ও মৃত্যুর তারিখ মিলিয়ে আবার চেষ্টা করুন।';
    }

    /**
     * Pull the certificate fields out of the portal's result page.
     *
     * The page is a set of plain tables. The first table carries the
     * registration/issuance dates, the birth number, the date of birth and
     * the sex; the second carries names and places as Bangla/English pairs.
     * Everything is optional except the registration number, which is what
     * tells a real result apart from the search form being echoed back.
     *
     * @return array<string, string>
     */
    public static function parseBirthHtml(string $html): array
    {
        if (trim($html) === '') {
            return [];
        }

        $xp = self::xpath($html);
        $fields = [];

        $tables = $xp->query('//table[contains(@class,"table")]');
        if ($tables === false) {
            return [];
        }

        if ($tables->length >= 1) {
            $rows = [];
            foreach ($tables->item(0)->getElementsByTagName('tr') as $tr) {
                $row = [];
                foreach ($tr->getElementsByTagName('td') as $td) {
                    $row[] = trim((string) preg_replace('/\s+/', ' ', $td->textContent));
                }
                $rows[] = $row;
            }

            if (isset($rows[2])) {
                $fields['registration_date'] = self::isoDate($rows[2][0] ?? '');
                $fields['registration_office'] = trim((string) ($rows[2][1] ?? ''));
                $fields['registration_office_en'] = $fields['registration_office'];
                $fields['issuance_date'] = self::isoDate($rows[2][2] ?? '');
            }

            if (isset($rows[4])) {
                $fields['birth_date'] = self::isoDate($rows[4][0] ?? '');
                $fields['registration_number'] = preg_replace('/\D/', '', (string) ($rows[4][1] ?? '')) ?? '';
                $fields['sex_en'] = trim((string) ($rows[4][2] ?? ''));
                $fields['sex_bn'] = match (strtolower($fields['sex_en'])) {
                    'male' => 'পুরুষ',
                    'female' => 'নারী',
                    'other' => 'অন্যান্য',
                    default => '',
                };
            }
        }

        if ($tables->length >= 2) {
            foreach ($tables->item(1)->getElementsByTagName('tr') as $tr) {
                $tds = $tr->getElementsByTagName('td');
                if ($tds->length < 4) {
                    continue;
                }

                $label = strtolower(trim((string) $tds->item(2)->textContent));
                $label = str_replace(["'", '’'], '', $label);
                $valueEn = trim((string) $tds->item(3)->textContent);
                $valueBn = trim((string) $tds->item(1)->textContent);

                switch ($label) {
                    case 'registered person name':
                        $fields['name_en'] = $valueEn;
                        $fields['name_bn'] = $valueBn;
                        break;
                    case 'place of birth':
                        $fields['place_of_birth_en'] = $valueEn;
                        $fields['place_of_birth_bn'] = $valueBn;
                        break;
                    case 'father name':
                    case 'fathers name':
                        $fields['father_name_en'] = $valueEn;
                        $fields['father_name_bn'] = $valueBn;
                        break;
                    case 'mother name':
                    case 'mothers name':
                        $fields['mother_name_en'] = $valueEn;
                        $fields['mother_name_bn'] = $valueBn;
                        break;
                }
            }
        }

        $location = $xp->query('//p[contains(.,"Location of the Register office")]');
        if ($location !== false && $location->length > 0) {
            if (preg_match('/:\s*(.+?)\./', $location->item(0)->textContent, $m)) {
                $place = trim($m[1]);
                $fields['office_location_en'] = $place . '.';

                $parts = array_map('trim', explode(',', $place));
                if (count($parts) >= 3) {
                    $fields['district_en'] = (string) array_pop($parts);
                    $fields['upazila_en'] = (string) array_pop($parts);
                    $fields['union_en'] = implode(', ', $parts);
                }
            }
        }

        return $fields;
    }

    /**
     * Pull the death fields out of the portal's result page.
     *
     * Unlike the birth result, the death page wraps everything in a
     * `boxshadow` table: a header span carries the number and the date of
     * death in bold, and the details table hangs inside it. An English value
     * the portal leaves blank falls back to the Bangla one.
     *
     * @return array<string, string>
     */
    public static function parseDeathHtml(string $html): array
    {
        if (trim($html) === '') {
            return [];
        }

        $xp = self::xpath($html);

        $info = $xp->query('//table[contains(@class,"boxshadow")]//span[contains(text(),"Death registration number")]');
        if ($info === false || $info->length === 0) {
            return [];
        }

        $fields = [];
        $spanHtml = $info->item(0)->ownerDocument?->saveHTML($info->item(0)) ?? '';

        if (preg_match('/<b>(\d+)<\/b>/', $spanHtml, $m)) {
            $fields['registration_number'] = preg_replace('/\D/', '', $m[1]) ?? '';
        }
        if (preg_match('/Date of Death is\s*<b>([^<]+)<\/b>/i', $spanHtml, $m)) {
            $fields['death_date'] = self::isoDate(trim($m[1]));
        }

        $rows = $xp->query('//table[contains(@class,"boxshadow")]//table[contains(@class,"table")]//tr');
        if ($rows !== false) {
            foreach ($rows as $tr) {
                $tds = $tr->getElementsByTagName('td');
                if ($tds->length !== 4 || $tds->item(0)?->getAttribute('colspan')) {
                    continue;
                }

                $label = strtolower(trim((string) $tds->item(2)->textContent));
                $label = str_replace(["'", '’'], '', $label);
                $valueBn = trim((string) $tds->item(1)->textContent);
                $valueEn = trim((string) $tds->item(3)->textContent);
                if ($valueEn === '') {
                    $valueEn = $valueBn;
                }

                switch ($label) {
                    case 'name of dead person':
                        $fields['name_en'] = $valueEn;
                        $fields['name_bn'] = $valueBn;
                        break;
                    case 'place of death':
                        $fields['place_of_death_en'] = $valueEn;
                        $fields['place_of_death_bn'] = $valueBn;
                        break;
                    case 'father name':
                        $fields['father_name_en'] = $valueEn;
                        $fields['father_name_bn'] = $valueBn;
                        break;
                    case 'mother name':
                        $fields['mother_name_en'] = $valueEn;
                        $fields['mother_name_bn'] = $valueBn;
                        break;
                }
            }
        }

        return $fields;
    }

    /**
     * GET a page, keeping cookies in the session's jar.
     *
     * cURL is the primary transport; when ext-curl is unavailable the same
     * jar is driven through PHP streams instead.
     */
    private function httpGet(string $url, string $cookieFile, ?string $referer = null): string
    {
        if (!$this->curlAvailable()) {
            return $this->streamRequest('GET', $url, $cookieFile, $referer);
        }

        $handle = $this->handle($url, $cookieFile, $referer);
        curl_setopt($handle, CURLOPT_HTTPGET, true);
        $body = curl_exec($handle);
        $this->assertResult($handle, $body);
        @chmod($cookieFile, 0o600);

        return (string) $body;
    }

    /**
     * POST a form-encoded body with the same cookie jar.
     *
     * @param array<string, string> $fields
     */
    private function httpPostForm(string $url, array $fields, string $cookieFile, ?string $referer = null): string
    {
        $body = http_build_query($fields);

        if (!$this->curlAvailable()) {
            return $this->streamRequest('POST', $url, $cookieFile, $referer, [
                'Content-Type: application/x-www-form-urlencoded',
                'Content-Length: ' . strlen($body),
            ], $body);
        }

        $handle = $this->handle($url, $cookieFile, $referer);
        curl_setopt($handle, CURLOPT_POST, true);
        curl_setopt($handle, CURLOPT_POSTFIELDS, $body);
        $response = curl_exec($handle);
        $this->assertResult($handle, $response);
        @chmod($cookieFile, 0o600);

        return (string) $response;
    }

    /**
     * POST a multipart/form-data body with the same cookie jar.
     *
     * The portal's own birth search form posts multipart, and that is the
     * shape its endpoint answers reliably, so the body is built by hand
     * exactly like the browser's.
     *
     * @param array<string, string> $fields
     */
    private function httpPostMultipart(string $url, array $fields, string $cookieFile, ?string $referer = null): string
    {
        $boundary = '----WebKitFormBoundary' . bin2hex(random_bytes(8));
        $eol = "\r\n";
        $body = '';
        foreach ($fields as $name => $value) {
            $body .= "--{$boundary}{$eol}Content-Disposition: form-data; name=\"{$name}\"{$eol}{$eol}{$value}{$eol}";
        }
        $body .= "--{$boundary}--{$eol}";

        $headers = [
            'Content-Type: multipart/form-data; boundary=' . $boundary,
            'Content-Length: ' . strlen($body),
        ];

        if (!$this->curlAvailable()) {
            return $this->streamRequest('POST', $url, $cookieFile, $referer, $headers, $body);
        }

        $handle = $this->handle($url, $cookieFile, $referer, $headers);
        curl_setopt($handle, CURLOPT_POST, true);
        curl_setopt($handle, CURLOPT_POSTFIELDS, $body);
        $response = curl_exec($handle);
        $this->assertResult($handle, $response);
        @chmod($cookieFile, 0o600);

        return (string) $response;
    }

    /** @return \CurlHandle */
    private function handle(string $url, string $cookieFile, ?string $referer, array $extraHeaders = [])
    {
        if (!function_exists('curl_init')) {
            throw new RuntimeException('সার্ভারে HTTP সংযোগের মাধ্যম নেই — BDRIS সংযোগ সম্ভব নয়।');
        }

        $dir = dirname($cookieFile);
        if (!is_dir($dir)) {
            @mkdir($dir, 0o750, true);
        }

        $handle = curl_init($url);
        curl_setopt_array($handle, [
            CURLOPT_RETURNTRANSFER => true,
            CURLOPT_FOLLOWLOCATION => true,
            CURLOPT_MAXREDIRS => 3,
            CURLOPT_CONNECTTIMEOUT => self::CONNECT_TIMEOUT,
            CURLOPT_TIMEOUT => self::TIMEOUT,
            CURLOPT_COOKIEJAR => $cookieFile,
            CURLOPT_COOKIEFILE => $cookieFile,
            CURLOPT_SSL_VERIFYPEER => true,
            CURLOPT_SSL_VERIFYHOST => 2,
            CURLOPT_HTTPHEADER => array_merge([
                'Origin: ' . self::BASE_URL,
                'Referer: ' . ($referer ?? self::BASE_URL . '/'),
                'User-Agent: ' . self::USER_AGENT,
            ], $extraHeaders),
        ]);

        return $handle;
    }

    private function assertResult($handle, string|bool $body): void
    {
        $status = (int) curl_getinfo($handle, CURLINFO_HTTP_CODE);
        $error = curl_error($handle);
        curl_close($handle);

        if ($body === false || $status >= 400) {
            throw new RuntimeException(sprintf(
                'BDRIS সার্ভারে সংযোগ ব্যর্থ (HTTP %d%s)।',
                $status,
                $error !== '' ? ' — ' . $error : '',
            ));
        }
    }

    private function curlAvailable(): bool
    {
        return function_exists('curl_init');
    }

    /**
     * The same request over PHP streams, for hosts without ext-curl.
     *
     * The jar stays in Netscape format so both transports share it: cookies
     * are sent from the jar and every Set-Cookie response writes back.
     *
     * @param string[] $headers
     */
    private function streamRequest(string $method, string $url, string $cookieFile, ?string $referer, array $headers = [], ?string $body = null): string
    {
        $host = (string) (parse_url($url, PHP_URL_HOST) ?? '');
        $cookie = $this->cookieHeader($cookieFile, $host);
        if ($cookie !== '') {
            $headers[] = 'Cookie: ' . $cookie;
        }

        $context = stream_context_create([
            'http' => [
                'method' => $method,
                'header' => implode("\r\n", array_merge([
                    'Origin: ' . self::BASE_URL,
                    'Referer: ' . ($referer ?? self::BASE_URL . '/'),
                    'User-Agent: ' . self::USER_AGENT,
                ], $headers)),
                'content' => $body ?? '',
                'follow_location' => 1,
                'max_redirects' => 3,
                'timeout' => self::TIMEOUT,
                'ignore_errors' => true,
                'protocol_version' => 1.1,
            ],
            'ssl' => [
                'verify_peer' => true,
                'verify_peer_name' => true,
                'SNI_enabled' => true,
            ],
        ]);

        $response = @file_get_contents($url, false, $context);
        $streamError = (string) (error_get_last()['message'] ?? '');
        $responseHeaders = $http_response_header ?? [];
        $status = 0;
        foreach ($responseHeaders as $line) {
            if (preg_match('#^HTTP/\S+ (\d{3})#', $line, $m) === 1) {
                $status = (int) $m[1];
            }
        }
        $this->storeCookies($cookieFile, $responseHeaders, $host);
        @chmod($cookieFile, 0o600);

        if ($response === false || $status >= 400) {
            throw new RuntimeException(sprintf(
                'BDRIS সার্ভারে সংযোগ ব্যর্থ (HTTP %d%s)।',
                $status,
                $streamError !== '' ? ' — ' . $streamError : '',
            ));
        }

        return (string) $response;
    }

    /** @return list<array{domain: string, path: string, secure: bool, expires: int, name: string, value: string}> */
    private function readCookieJar(string $cookieFile): array
    {
        if (!is_file($cookieFile)) {
            return [];
        }

        $cookies = [];
        foreach (file($cookieFile, FILE_IGNORE_NEW_LINES) ?: [] as $line) {
            if (str_starts_with($line, '#HttpOnly_')) {
                $line = substr($line, strlen('#HttpOnly_'));
            } elseif (str_starts_with($line, '#')) {
                continue;
            }

            $parts = explode("\t", $line);
            if (count($parts) < 7) {
                continue;
            }

            $cookies[] = [
                'domain' => $parts[0],
                'path' => $parts[2],
                'secure' => $parts[3] === 'TRUE',
                'expires' => (int) $parts[4],
                'name' => $parts[5],
                'value' => implode("\t", array_slice($parts, 6)),
            ];
        }

        return $cookies;
    }

    private function cookieHeader(string $cookieFile, string $host): string
    {
        $pairs = [];
        foreach ($this->readCookieJar($cookieFile) as $cookie) {
            $domain = ltrim($cookie['domain'], '.');
            if ($domain !== '' && $host !== $domain && !str_ends_with($host, '.' . $domain)) {
                continue;
            }
            if ($cookie['expires'] > 0 && $cookie['expires'] < time()) {
                continue;
            }
            $pairs[] = $cookie['name'] . '=' . $cookie['value'];
        }

        return implode('; ', $pairs);
    }

    /** @param string[] $responseHeaders */
    private function storeCookies(string $cookieFile, array $responseHeaders, string $host): void
    {
        $dir = dirname($cookieFile);
        if (!is_dir($dir)) {
            @mkdir($dir, 0o750, true);
        }

        $cookies = $this->readCookieJar($cookieFile);
        $seen = false;

        foreach ($responseHeaders as $line) {
            if (stripos($line, 'Set-Cookie:') !== 0) {
                continue;
            }

            $segments = array_map('trim', explode(';', trim(substr($line, strlen('Set-Cookie:')))));
            $first = (string) array_shift($segments);
            $eq = strpos($first, '=');
            if ($eq === false) {
                continue;
            }

            $name = trim(substr($first, 0, $eq));
            $value = trim(substr($first, $eq + 1));
            $domain = $host;
            $path = '/';
            $expires = 0;
            $secure = false;

            foreach ($segments as $attr) {
                $attrEq = strpos($attr, '=');
                $attrName = strtolower(trim($attrEq === false ? $attr : substr($attr, 0, $attrEq)));
                $attrValue = $attrEq === false ? '' : trim(substr($attr, $attrEq + 1));

                if ($attrName === 'domain' && $attrValue !== '') {
                    $domain = $attrValue;
                } elseif ($attrName === 'path' && $attrValue !== '') {
                    $path = $attrValue;
                } elseif ($attrName === 'max-age' && is_numeric($attrValue)) {
                    $expires = time() + (int) $attrValue;
                } elseif ($attrName === 'expires' && ($ts = strtotime($attrValue)) !== false) {
                    $expires = $ts;
                } elseif ($attrName === 'secure') {
                    $secure = true;
                }
            }

            $cookies = array_values(array_filter(
                $cookies,
                static fn (array $c): bool => !(
                    $c['name'] === $name
                    && $c['path'] === $path
                    && ltrim($c['domain'], '.') === ltrim($domain, '.')
                ),
            ));
            $cookies[] = [
                'domain' => $domain,
                'path' => $path,
                'secure' => $secure,
                'expires' => $expires,
                'name' => $name,
                'value' => $value,
            ];
            $seen = true;
        }

        if (!$seen && !is_file($cookieFile)) {
            return;
        }

        $lines = ['# Netscape HTTP Cookie File'];
        foreach ($cookies as $c) {
            $lines[] = implode("\t", [
                $c['domain'],
                'FALSE',
                $c['path'],
                $c['secure'] ? 'TRUE' : 'FALSE',
                (string) $c['expires'],
                $c['name'],
                $c['value'],
            ]);
        }
        file_put_contents($cookieFile, implode("\n", $lines) . "\n");
    }

    private function cookieFile(string $sessionId): string
    {
        return rtrim($this->storageDir, '/\\') . DIRECTORY_SEPARATOR . hash('sha256', $sessionId) . '.txt';
    }

    private static function xpath(string $html): DOMXPath
    {
        $doc = new DOMDocument();
        $previous = libxml_use_internal_errors(true);
        $doc->loadHTML('<?xml encoding="utf-8" ?>' . $html);
        libxml_clear_errors();
        libxml_use_internal_errors($previous);

        return new DOMXPath($doc);
    }

    /** A date the portal prints in any of its shapes, as `Y-m-d`. */
    private static function isoDate(string $value): string
    {
        $value = trim($value);
        if ($value === '') {
            return '';
        }

        // The portal prints day-first dates ("02/01/2020" is 2 January in
        // Bangladesh). strtotime() reads that slash form as American
        // month-first, so the unambiguous shapes are tried explicitly first.
        foreach (['d/m/Y', 'd-m-Y', 'Y-m-d'] as $format) {
            $date = \DateTimeImmutable::createFromFormat('!' . $format, $value);
            if ($date !== false && $date->format($format) === $value) {
                return $date->format('Y-m-d');
            }
        }

        $timestamp = strtotime($value);

        return $timestamp === false ? '' : date('Y-m-d', $timestamp);
    }
}
