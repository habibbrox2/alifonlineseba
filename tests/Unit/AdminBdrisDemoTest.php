<?php

declare(strict_types=1);

namespace App\Tests\Unit;

use App\Service\BirthCertificateData;
use App\Web\Admin\AdminBdrisAction;

use function PHPUnit\Framework\assertSame;
use function PHPUnit\Framework\assertStringContainsString;

/**
 * The QA record behind "ডেমো ডাটা দিয়ে টেস্ট করুন".
 *
 * Two things matter: it has to be printable through the same mapping as a real
 * BDRIS result (otherwise it tests nothing), and it has to be unmistakably
 * fictional (otherwise a demo certificate could be mistaken for a record).
 */
final class AdminBdrisDemoTest extends \Codeception\Test\Unit
{
    public function testTheDemoRecordIsMarkedAndPrintable(): void
    {
        $record = AdminBdrisAction::demoRecord();

        assertSame('1', $record['_demo'], 'The flag is what stamps the certificate as a demo.');
        assertSame('20019999999999999', $record['registration_number']);

        $values = BirthCertificateData::fromBdris($record);
        assertSame([], BirthCertificateData::validate($values), 'A demo that cannot reach a certificate tests nothing.');
    }

    public function testTheDemoRecordNamesNobodyReal(): void
    {
        $record = AdminBdrisAction::demoRecord();

        assertStringContainsString('Demo', $record['name_en']);
        assertStringContainsString('ডেমো', $record['name_bn']);
        assertStringContainsString('Demo', $record['father_name_en']);
        assertStringContainsString('Demo', $record['mother_name_en']);
    }
}
