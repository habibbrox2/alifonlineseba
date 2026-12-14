<?php

declare(strict_types=1);

namespace App\Tests\Unit;

use App\Service\BirthCertificateData;

use function PHPUnit\Framework\assertArrayHasKey;
use function PHPUnit\Framework\assertMatchesRegularExpression;
use function PHPUnit\Framework\assertSame;
use function PHPUnit\Framework\assertTrue;

/**
 * The rules a certificate is printed from: the words a date is spelled in, the
 * defaults that keep a half-filled form printable, and the deterministic
 * registration number a retry must reproduce.
 */
final class BirthCertificateDataTest extends \Codeception\Test\Unit
{
    /** @var array<string, string> */
        /** @var array<string, string> */
    private const COMPLETE = [
        'registration_number' => '20012611471127204',
        'date_of_registration' => '2001-10-24',
        'date_of_issuance' => '2001-11-01',
        'name_bn' => 'সুমাইয়া আক্তার আঁখি',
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

    public function testACompleteFormNeedsNoDefaultsToBeReadable(): void
    {
        $normalised = BirthCertificateData::normalise(self::COMPLETE);

        foreach (BirthCertificateData::FIELDS as $field) {
            assertArrayHasKey($field, $normalised, $field . ' must exist for the template.');
        }
        assertSame('Sumaiya Akter', $normalised['name_en']);
        assertSame('Bangladeshi', $normalised['father_nationality_en']);
        assertSame('বাংলাদেশ', $normalised['country_bn']);
        assertSame('ইউনিয়ন পরিষদ', $normalised['office_name_bn']);
    }

    public function testTheRegistrationNumberIsSeventeenDigitsAndDeterministic(): void
    {
        $first = BirthCertificateData::normalise(self::COMPLETE)['registration_number'];
        $second = BirthCertificateData::normalise(self::COMPLETE)['registration_number'];

        assertMatchesRegularExpression('/^\d{17}$/', $first);
        assertSame($first, $second, 'A retry replays the same answers and must print the same number.');
    }

    public function testASuppliedRegistrationNumberIsKept(): void
    {
        $normalised = BirthCertificateData::normalise(self::COMPLETE + ['registration_number' => '20012611471127204']);

        assertSame('20012611471127204', $normalised['registration_number']);
    }

    public function testTheDateIsSpelledOutForTheInWordRow(): void
    {
        assertSame('Twenty Third of October Two Thousand One', BirthCertificateData::englishDateWords('2001-10-23'));
        assertSame('First of January Nineteen Hundred Ninety Nine', BirthCertificateData::englishDateWords('1999-01-01'));
        assertSame('Thirty First of December Two Thousand', BirthCertificateData::englishDateWords('2000-12-31'));
        assertSame('', BirthCertificateData::englishDateWords('not-a-date'));
    }

    public function testRequiredAnswersAreReportedByField(): void
    {
        $errors = BirthCertificateData::validate(['name_bn' => 'ক', 'birth_date' => '31-02-2020']);

        assertSame('নাম (ইংরেজি) আবশ্যক।', $errors['name_en']);
        assertTrue(isset($errors['birth_date']), 'An impossible date is an error, not an empty answer.');
    }

    public function testACompleteFormHasNoErrors(): void
    {
        assertSame([], BirthCertificateData::validate(self::COMPLETE));
    }

    public function testABdrisRecordIsMappedOntoTheSameKeys(): void
    {
        $mapped = BirthCertificateData::fromBdris([
            'registration_number' => '20012611471127204',
            'registration_date' => '2001-10-24',
            'issuance_date' => '2001-11-01',
            'name_bn' => 'সুমাইয়া',
            'name_en' => 'Sumaiya',
            'sex_en' => 'Female',
            'birth_date' => '2001-10-23',
            'father_name_bn' => 'আব্দুল করিম',
            'father_name_en' => 'Abdul Karim',
            'mother_name_bn' => 'রহিমা',
            'mother_name_en' => 'Rahima',
            'district_en' => 'Dhaka',
            'upazila_en' => 'Savar',
            'union_en' => 'Birulia',
        ]);

        assertSame('20012611471127204', $mapped['registration_number']);
        assertSame('2001-10-23', $mapped['birth_date']);
        assertSame('Dhaka', $mapped['district_en']);
        assertSame('Birulia, Savar, Dhaka, Bangladesh', $mapped['permanent_address_en']);

        $normalised = BirthCertificateData::normalise($mapped);
        assertSame('Twenty Third of October Two Thousand One', $normalised['birth_date_words_en']);
    }
}
