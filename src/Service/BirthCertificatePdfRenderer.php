<?php

declare(strict_types=1);

namespace App\Service;

use Com\Tecnick\Barcode\Barcode;
use Mpdf\Mpdf;
use RuntimeException;
use Twig\Environment as TwigEnvironment;

/**
 * Renders a birth-registration certificate to PDF bytes.
 *
 * The template is the upstream BDRIS certificate
 * (`resources/views/pdf/birth/birth_certificate.twig`), kept byte-for-byte as
 * it was imported. This class is the adapter around it: it supplies the
 * variables the template expects (`data`, `qr`, `barcode`, `url`,
 * `header_title`) and the `bn` digit filter it calls, instead of editing the
 * template to fit this project.
 *
 * Same contract as {@see NidMakePdfRenderer}: take the stored, field-keyed
 * answers, fill every gap so the template can print each variable without
 * defending itself, and fail loudly rather than hand back a broken file.
 */
final class BirthCertificatePdfRenderer implements ServiceDocumentRenderer
{
    public function __construct(
        private readonly TwigEnvironment $twig,
    ) {}

    /**
     * @param array<string, mixed> $values field-keyed certificate answers
     * @param array<string, mixed> $extra template extras (reference, timestamps)
     *
     * @throws RuntimeException when the template or mPDF cannot produce a document
     */
    public function render(array $values, array $extra = []): string
    {
        $data = BirthCertificateData::normalise($values);

        $parameters = array_replace([
            'data' => $data,
            'qr' => self::svgDataUri(QrEncoder::encode(self::qrPayload($data))->toSvg(2, 4)),
            'barcode' => self::svgDataUri(self::barcode((string) ($data['registration_number'] ?? ''))),
            // The template builds `<url>/assets/images/union_logo.png`. A
            // filesystem base rather than the site origin: mPDF opens the file
            // directly, which also works from a console run with no server
            // behind it. The logo sits beside the template it belongs to.
            'url' => __DIR__ . '/../../resources/views/pdf/birth',
            'header_title' => 'জন্ম নিবন্ধন সনদ',
        ], $extra);

        try {
            $html = $this->twig->render('pdf/birth/birth_certificate.twig', $parameters);
            $mpdf = $this->mpdf();
            $mpdf->WriteHTML(self::withoutNamedPageSize($html));

            return (string) $mpdf->Output('', 'S');
        } catch (RuntimeException $e) {
            throw $e;
        } catch (\Throwable $e) {
            throw new RuntimeException('জন্ম নিবন্ধন সনদ তৈরি করা যায়নি: ' . $e->getMessage(), 0, $e);
        }
    }

    /**
     * Drop named `@page` sizes (e.g. `size: A4`) that mPDF cannot understand.
     *
     * mPDF's CSS size converter only accepts lengths: `size: A4` normalises to
     * a 0×0 page box, and the certificate then comes out as dozens of pages
     * with one line each. The imported template is kept verbatim, so the
     * declaration is removed here instead of in the source file; mPDF is
     * already A4 unless told otherwise.
     */
    private static function withoutNamedPageSize(string $html): string
    {
        return (string) preg_replace_callback(
            '/(@page\b[^{]*\{)([^}]*)\}/i',
            static function (array $match): string {
                $body = preg_replace(
                    '/\bsize\s*:\s*(?:A[0-9]|letter|legal|ledger|tabloid)\b\s*;?/i',
                    '',
                    $match[2],
                ) ?? $match[2];

                return $match[1] . $body . '}';
            },
            $html,
        );
    }

    /** @param array<string, string> $data */
    private static function qrPayload(array $data): string
    {
        $payload = trim((string) ($data['qr_payload'] ?? ''));
        if ($payload !== '') {
            return $payload;
        }

        return 'BDRIS-BIRTH|' . ($data['registration_number'] ?? '') . '|' . ($data['birth_date'] ?? '');
    }

    /** An SVG string as the `src` an <img> can carry inside mPDF. */
    private static function svgDataUri(string $svg): string
    {
        return $svg === '' ? '' : 'data:image/svg+xml;base64,' . base64_encode($svg);
    }

    private static function barcode(string $code): string
    {
        if ($code === '') {
            return '';
        }

        try {
            return (new Barcode())
                ->getBarcodeObj('C128', $code, -1, -8, 'black')
                ->getInlineSvgCode();
        } catch (\Throwable) {
            // A missing barcode is cosmetic; the certificate number is printed
            // as text right above it.
            return '';
        }
    }

    /**
     * mPDF configured with the Bengali fonts.
     *
     * Registered from `resources/fonts/` so the .ttf files are part of the
     * repository rather than a vendor directory that an upgrade can move.
     */
    private function mpdf(): Mpdf
    {
        $fonts = dirname(__DIR__, 2) . '/resources/fonts';
        $temp = dirname(__DIR__, 2) . '/runtime/mpdf';

        if (!is_dir($temp)) {
            @mkdir($temp, 0o750, true);
        }

        return new Mpdf([
            'fontDir' => $fonts,
            'fontdata' => [
                'solaimanlipi' => ['R' => 'SolaimanLipi.ttf'],
                'nikosh' => ['R' => 'Nikosh.ttf'],
            ],
            'tempDir' => $temp,
            'mode' => 'utf-8',
        ]);
    }
}
