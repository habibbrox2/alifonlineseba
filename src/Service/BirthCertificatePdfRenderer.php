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

            // The template's English cells lead with Helvetica, which has
            // no Bengali glyphs: a Bangla sex value prints as boxes there.
            // SolaimanLipi carries both scripts, so it goes first (the
            // upstream helper forces the same order globally).
            $html = str_replace(
                '</head>',
                '<style>.english-text { font-family: \'SolaimanLipi\', \'Helvetica\', sans-serif; }</style></head>',
                $html,
            );

            $mpdf = $this->mpdf();

            // The certificate was designed to print over the union's own
            // background seal, set the way the upstream helper sets it: a
            // CSS body background stretched to the page (resize 6) rather
            // than tiled. The path is passed with forward slashes because
            // mPDF treats a backslash as an escape inside the CSS url().
            // The placement only lands centred with the upstream 10mm
            // margins (see mpdf()); with mPDF's larger defaults the seal
            // ends up mostly off-page.
            $background = str_replace('\\', '/', __DIR__ . '/../../resources/views/pdf/birth/assets/images/birth-bg.png');
            if (is_readable($background)) {
                $mpdf->SetDefaultBodyCSS('background', "url('" . $background . "')");
                $mpdf->SetDefaultBodyCSS('background-repeat', 'no-repeat');
                $mpdf->SetDefaultBodyCSS('background-position', 'center center');
                $mpdf->SetDefaultBodyCSS('background-image-resize', 6);
            }

            $mpdf->AddPage();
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
     * mPDF configured the way the upstream certificate helper configured it.
     *
     * Two things here are load-bearing for Bengali and are easy to lose in a
     * port:
     *
     * - `useOTL => 0xFF` turns on OpenType layout for the font. Without it the
     *   conjuncts and vowel signs are emitted as their separate code points,
     *   which is what makes a certificate look almost right but read wrong.
     * - `autoScriptToLang` + `autoLangToFont` let mPDF detect the Bengali
     *   script and pick the registered font for it, instead of trusting every
     *   CSS `font-family` in the imported template to spell the name exactly.
     *
     * `default_font` matters for the same reason: the template leaves several
     * cells without a family, and the default has to be one that can draw them.
     * Font subsetting is off as upstream had it: the embedded full font keeps
     * the PDF's text extractable, which is the difference between a certificate
     * a portal can read and a picture of one.
     */
    private function mpdf(): Mpdf
    {
        $root = dirname(__DIR__, 2);
        // The fonts that came with the imported certificate live beside it;
        // the project-wide Bengali fonts stay the fallback for anything the
        // upstream set does not define.
        $birthFonts = $root . '/resources/views/pdf/birth/assets/fonts';
        $sharedFonts = $root . '/resources/fonts';
        $temp = $root . '/runtime/mpdf';

        if (!is_dir($temp)) {
            @mkdir($temp, 0o750, true);
        }

        $mpdf = new Mpdf([
            'fontDir' => [$birthFonts, $sharedFonts],
            'fontdata' => [
                // Bold is a real file, not the synthetic weight mPDF would
                // otherwise smear onto the regular one: the certificate title
                // is `<b>` and the source shipped SolaimanLipi-Bold for it.
                'solaimanlipi' => ['R' => 'SolaimanLipi.ttf', 'B' => 'SolaimanLipi-Bold.ttf', 'useOTL' => 0xFF],
                'nikosh' => ['R' => 'Nikosh.ttf', 'useOTL' => 0xFF],
                'helvetica' => ['R' => 'Helvetica.ttf', 'useOTL' => 0xFF],
                'dejavuserif' => ['R' => 'DejaVuSerif.ttf', 'useOTL' => 0xFF],
            ],
            'default_font' => 'solaimanlipi',
            'enableFontSubsetting' => false,
            'dpi' => 96,
            'tempDir' => $temp,
            'mode' => 'utf-8',
            // The upstream helper's 10mm margins. Load-bearing for the
            // background seal: resize-6 placement is margin-relative and
            // lands off-page under mPDF's larger defaults.
            'margin_left' => 10,
            'margin_right' => 10,
            'margin_top' => 10,
            'margin_bottom' => 10,
        ]);

        $mpdf->autoScriptToLang = true;
        $mpdf->autoLangToFont = true;
        $mpdf->useSubstitutions = true;

        return $mpdf;
    }
}
