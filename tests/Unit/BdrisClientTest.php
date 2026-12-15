<?php

declare(strict_types=1);

namespace App\Tests\Unit;

use App\Service\BdrisClient;

use function PHPUnit\Framework\assertSame;

/**
 * Parsing the BDRIS result page.
 *
 * The portal has no API and no documentation, so this parser is the fragile
 * part of the integration: a page change must come back as "nothing found",
 * never as a certificate half-filled with the wrong row.
 */
final class BdrisClientTest extends \Codeception\Test\Unit
{
    public function testTheResultTableIsParsedIntoCertificateFields(): void
    {
        $fields = BdrisClient::parseBirthHtml(self::fixture());

        assertSame('20012611471127204', $fields['registration_number']);
        assertSame('2001-10-23', $fields['birth_date']);
        assertSame('Female', $fields['sex_en']);
        assertSame('নারী', $fields['sex_bn']);
        assertSame('Savar', $fields['registration_office_en']);
        assertSame('2020-01-01', $fields['registration_date']);
        assertSame('2020-01-02', $fields['issuance_date']);
        assertSame('Sumaiya Akter', $fields['name_en']);
        assertSame('সুমাইয়া আক্তার', $fields['name_bn']);
        assertSame('Abdul Karim', $fields['father_name_en']);
        assertSame('Rahima Begum', $fields['mother_name_en']);
        assertSame('Dhaka', $fields['district_en']);
        assertSame('Savar', $fields['upazila_en']);
        assertSame('Birulia', $fields['union_en']);
    }

    public function testASearchFormEchoedBackYieldsNoRegistrationNumber(): void
    {
        $fields = BdrisClient::parseBirthHtml('<html><body><form>CaptchaInputText</form></body></html>');

        assertSame('', $fields['registration_number'] ?? '', 'No record means no number, not a guessed one.');
    }

    public function testEmptyMarkupIsHandled(): void
    {
        assertSame([], BdrisClient::parseBirthHtml(''));
        assertSame([], BdrisClient::parseDeathHtml(''));
    }

    public function testTheDeathResultIsParsedIntoFields(): void
    {
        $fields = BdrisClient::parseDeathHtml(self::deathFixture());

        assertSame('19902611471127205', $fields['registration_number']);
        assertSame('2020-03-15', $fields['death_date']);
        assertSame('Sumaiya Akter', $fields['name_en']);
        assertSame('সুমাইয়া আক্তার', $fields['name_bn']);
        assertSame('Dhaka', $fields['place_of_death_en']);
        assertSame('ঢাকা', $fields['place_of_death_bn']);
        // The portal left the father's English name blank: the Bangla one stands in.
        assertSame('আব্দুল করিম', $fields['father_name_en']);
        assertSame('আব্দুল করিম', $fields['father_name_bn']);
        assertSame('Rahima Begum', $fields['mother_name_en']);
    }

    public function testADeathSearchFormEchoedBackYieldsNoRegistrationNumber(): void
    {
        $fields = BdrisClient::parseDeathHtml('<html><body><form>CaptchaInputText</form></body></html>');

        assertSame('', $fields['registration_number'] ?? '', 'No record means no number, not a guessed one.');
    }

    private static function fixture(): string
    {
        return <<<'HTML'
            <html><body>
            <table class="table">
                <tr><td colspan="3">Birth Registration Information</td></tr>
                <tr><td>Header</td><td>Header</td><td>Header</td></tr>
                <tr><td>01/01/2020</td><td>Savar</td><td>02/01/2020</td></tr>
                <tr><td>Label</td><td>Label</td><td>Label</td></tr>
                <tr><td>23 Oct 2001</td><td>20012611471127204</td><td>Female</td></tr>
            </table>
            <table class="table">
                <tr><td>1</td><td>সুমাইয়া আক্তার</td><td>Registered Person Name</td><td>Sumaiya Akter</td></tr>
                <tr><td>2</td><td>ঢাকা</td><td>Place of Birth</td><td>Dhaka</td></tr>
                <tr><td>3</td><td>আব্দুল করিম</td><td>Father Name</td><td>Abdul Karim</td></tr>
                <tr><td>4</td><td>রহিমা বেগম</td><td>Mother Name</td><td>Rahima Begum</td></tr>
            </table>
            <p>Location of the Register office: Birulia, Savar, Dhaka.</p>
            </body></html>
            HTML;
    }

    private static function deathFixture(): string
    {
        return <<<'HTML'
            <html><body>
            <table class="boxshadow">
                <tr><td>
                    <span>Death registration number: <b>19902611471127205</b><br>
                    Date of Death is <b>15/03/2020</b></span>
                </td></tr>
                <tr><td>
                    <table class="table">
                        <tr><td>1</td><td>সুমাইয়া আক্তার</td><td>Name of Dead Person</td><td>Sumaiya Akter</td></tr>
                        <tr><td>2</td><td>ঢাকা</td><td>Place of Death</td><td>Dhaka</td></tr>
                        <tr><td>3</td><td>আব্দুল করিম</td><td>Father Name</td><td></td></tr>
                        <tr><td>4</td><td>রহিমা বেগম</td><td>Mother Name</td><td>Rahima Begum</td></tr>
                    </table>
                </td></tr>
            </table>
            </body></html>
            HTML;
    }
}
