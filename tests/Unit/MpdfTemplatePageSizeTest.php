<?php

declare(strict_types=1);

namespace App\Tests\Unit;

use function PHPUnit\Framework\assertNotSame;
use function PHPUnit\Framework\assertSame;

/**
 * Guards mPDF templates against named `@page` sizes.
 *
 * mPDF's CSS size converter only understands lengths: `@page { size: A4; }`
 * normalises to a 0×0 page box and the document comes out as one page per
 * line (the NID card was 558 pages and the birth certificate 50 before this
 * was caught). The valid forms are explicit lengths (`size: 210mm 297mm`) or
 * the keywords mPDF handles (`portrait`, `landscape`, `auto`).
 *
 * Only `resources/views/mpdf/` is scanned. The imported BDRIS certificate in
 * `resources/views/pdf/birth/` is kept byte-identical to upstream and its
 * named size is stripped by {@see \App\Service\BirthCertificatePdfRenderer}.
 */
final class MpdfTemplatePageSizeTest extends \Codeception\Test\Unit
{
    public function testNoMpdfTemplateDeclaresANamedPageSize(): void
    {
        $files = glob(codecept_root_dir() . 'resources/views/mpdf/*.twig') ?: [];
        assertNotSame([], $files, 'The mPDF template directory must exist to be checked.');

        foreach ($files as $file) {
            $source = (string) file_get_contents($file);
            assertSame(
                [],
                self::namedPageSizes($source),
                basename($file) . ' declares a named @page size, which mPDF turns into a 0×0 page box.',
            );
        }
    }

    public function testTheScannerRecognisesNamedSizesOnly(): void
    {
        assertSame(['A4'], self::namedPageSizes('@page { size: A4; margin: 15mm; }'));
        assertSame([], self::namedPageSizes('@page { size: 210mm 297mm; }'), 'An explicit length is valid.');
        assertSame([], self::namedPageSizes('@page { margin: 15mm; }'));
        assertSame([], self::namedPageSizes('@page { size: portrait; }'), 'mPDF understands the orientation keywords.');
        assertSame(['letter'], self::namedPageSizes('@page :first { size: letter landscape; }'));
    }

    /**
     * Named paper sizes inside every @page block of a stylesheet or template.
     *
     * @return string[]
     */
    private static function namedPageSizes(string $source): array
    {
        preg_match_all('/@page\b[^{]*\{([^}]*)\}/i', $source, $blocks);

        $found = [];
        foreach ($blocks[1] as $block) {
            if (preg_match_all('/\bsize\s*:\s*(A[0-9]|letter|legal|ledger|tabloid)\b/i', $block, $matches)) {
                $found = array_merge($found, $matches[1]);
            }
        }

        return $found;
    }
}
