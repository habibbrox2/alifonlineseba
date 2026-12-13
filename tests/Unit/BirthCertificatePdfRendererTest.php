<?php

declare(strict_types=1);

namespace App\Tests\Unit;

use App\Service\BirthCertificatePdfRenderer;
use App\Twig\BarcodeExtension;
use App\Twig\TwigExtension;
use Twig\Environment as TwigEnvironment;
use Twig\Loader\FilesystemLoader;

use function PHPUnit\Framework\assertSame;
use function PHPUnit\Framework\assertStringStartsWith;
use function PHPUnit\Framework\assertTrue;

/**
 * The certificate really reaches mPDF and comes back as a PDF.
 *
 * A template that renders but prints empty boxes looks exactly like a success
 * to every status check in the product, so the assertion is on the produced
 * bytes, not on the render call returning.
 */
final class BirthCertificatePdfRendererTest extends \Codeception\Test\Unit
{
    private BirthCertificatePdfRenderer $renderer;

    protected function _before(): void
    {
        $twig = new TwigEnvironment(
            new FilesystemLoader(codecept_root_dir() . 'resources/views'),
            ['autoescape' => 'html'],
        );
        $twig->addExtension(new TwigExtension());
        $twig->addExtension(new BarcodeExtension());

        $this->renderer = new BirthCertificatePdfRenderer($twig);
    }

    public function testItProducesAPdfWithTheCertificateContent(): void
    {
        $pdf = $this->renderer->render($this->answers());

        assertStringStartsWith('%PDF-', $pdf);
        assertTrue(strlen($pdf) > 3000, 'A certificate with a QR code and a page of text is not ' . strlen($pdf) . ' bytes.');
        assertSame(1, self::pageCount($pdf), 'One page, not one page per line.');
    }

    public function testASparseRecordStillRendersInsteadOfThrowing(): void
    {
        $pdf = $this->renderer->render(['name_bn' => 'ক', 'name_en' => 'Ka']);

        assertStringStartsWith('%PDF-', $pdf, 'Every gap has a default; a missing answer is not an error here.');
    }

    /** Pages in the produced PDF, from its page-tree root. */
    private static function pageCount(string $pdf): int
    {
        return preg_match('#/Type\s*/Pages\b.*?/Count\s+(\d+)#s', $pdf, $m) ? (int) $m[1] : 0;
    }

    /** @return array<string, string> */
    private function answers(): array
    {
        return [
            'name_bn' => 'মোছাঃ সুমাইয়া আক্তার',
            'name_en' => 'Sumaiya Akter',
            'sex' => 'নারী',
            'birth_date' => '2001-10-23',
            'father_name_bn' => 'মোঃ আব্দুল করিম',
            'father_name_en' => 'Abdul Karim',
            'mother_name_bn' => 'মোছাঃ রহিমা বেগম',
            'mother_name_en' => 'Rahima Begum',
            'district_bn' => 'ঢাকা',
            'district_en' => 'Dhaka',
            'permanent_address_bn' => 'মিরপুর, ঢাকা',
            'permanent_address_en' => 'Mirpur, Dhaka',
        ];
    }
}
