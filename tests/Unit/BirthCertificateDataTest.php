<?php

declare(strict_types=1);

namespace App\Tests\Unit;

use App\Service\BirthCertificateData;

use function PHPUnit\Framework\assertArrayHasKey;
use function PHPUnit\Framework\assertMatchesRegularExpression;
use function PHPUnit\Framework\assertNotNull;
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
    private const COMPLETE = [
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

    public function testVerifyCodeAndLinkAreFilledAsAMatchingPair(): void
    {
        $values = BirthCertificateData::normalise(self::COMPLETE);

        $entry = null;
        foreach (BirthCertificateData::VERIFY_CODES as $candidate) {
            if ($candidate['label'] === $values['verify_key']) {
                $entry = $candidate;
            }
        }

        assertNotNull($entry, 'The printed key must be one of the ported codes.');
        assertSame($entry['url'], $values['verify_link']);
        assertSame($values['verify_link'], $values['qr_payload'], 'The QR encodes the verify link.');
    }

    public function testTheVerifyCodeIsStableAcrossRuns(): void
    {
        assertSame(
            BirthCertificateData::normalise(self::COMPLETE)['verify_key'],
            BirthCertificateData::normalise(self::COMPLETE)['verify_key'],
            'A retry must print the same verification code.',
        );
    }

    public function testASuppliedVerifyPairIsKept(): void
    {
        $values = BirthCertificateData::normalise(self::COMPLETE + [
            'verify_key' => 'CUSTOM',
            'verify_link' => 'https://example.test/verify?key=x',
        ]);

        assertSame('CUSTOM', $values['verify_key']);
        assertSame('https://example.test/verify?key=x', $values['verify_link']);
        assertSame('https://example.test/verify?key=x', $values['qr_payload']);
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
            'registration_office_en' => 'ROWAIL UNION PARISHAD',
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
        assertSame('Female', $mapped['sex_en']);
        assertSame('নারী', $mapped['sex'], 'The single printed value is the Bangla spelling.');
        assertSame('ROWAIL UNION PARISHAD', $mapped['office_name_en'], 'The portal office line is kept verbatim.');

        $normalised = BirthCertificateData::normalise($mapped);
        assertSame('Twenty Third of October Two Thousand One', $normalised['birth_date_words_en']);
        assertSame('নারী', $normalised['sex_bn'], 'The portal word is mapped to Bangla for the printed certificate.');
        assertSame('নারী', $normalised['sex']);
    }

    public function testSexSpellingsDriveEachOther(): void
    {
        $fromEnglish = BirthCertificateData::normalise(['sex_en' => 'Male']);
        assertSame('পুরুষ', $fromEnglish['sex_bn']);
        assertSame('পুরুষ', $fromEnglish['sex']);

        $fromBangla = BirthCertificateData::normalise(['sex_bn' => 'নারী']);
        assertSame('Female', $fromBangla['sex_en']);

        $legacy = BirthCertificateData::normalise(['sex' => 'Female']);
        assertSame('নারী', $legacy['sex_bn']);
        assertSame('Female', $legacy['sex_en']);
    }

    public function testTheAddressIsComposedFromItsParts(): void
    {
        $values = BirthCertificateData::withComposedAddress([
            'village_bn' => 'মিরপুর',
            'post_office_bn' => 'মিরপুর',
            'ward_number' => '10',
            'upazila_bn' => 'মিরপুর',
            'village_en' => 'Mirpur',
            'post_office_en' => 'Mirpur',
            'upazila_en' => 'Mirpur',
            'district_en' => 'Dhaka',
            'permanent_address_bn' => '',
            'permanent_address_en' => '',
        ]);

        assertSame('মিরপুর, মিরপুর, ওয়ার্ড নং 10, মিরপুর, Dhaka', $values['permanent_address_bn']);
        assertSame('Mirpur, Mirpur, Ward No 10, Mirpur, Dhaka', $values['permanent_address_en']);
    }

    public function testATypedAddressIsNotOverwritten(): void
    {
        $values = BirthCertificateData::withComposedAddress([
            'village_bn' => 'মিরপুর',
            'district_en' => 'Dhaka',
            'permanent_address_bn' => 'আমার নিজের লেখা ঠিকানা',
            'permanent_address_en' => 'My own address',
        ]);

        assertSame('আমার নিজের লেখা ঠিকানা', $values['permanent_address_bn']);
        assertSame('My own address', $values['permanent_address_en']);
    }

    /**
     * Every input the upstream BDRIS form carries, copied from
     * resources/views/pdf/birth/form.twig. The lookup fields are step 1 and
     * csrf/id are the framework's, so they are not part of the certificate
     * form. The source form's permanent-address textareas are deliberately
     * not inputs here: the printed lines are composed from the structured
     * village/post-office/upazila/district parts instead of being typed.
     * Parent nationality is likewise collected in English only. Office and
     * birthplace Bangla spellings are likewise not collected; the
     * certificate defaults or reuses them at normalise time. Sex is one
     * dropdown value; the Bangla/English pair is derived from it.
     *
     * @var string[]
     */
    private const SOURCE_FORM_FIELDS = [
        'registration_number', 'date_of_registration', 'date_of_issuance',
        'name_bn', 'name_en', 'birth_date', 'sex',
        'father_name_bn', 'father_name_en', 'father_nationality_en',
        'mother_name_bn', 'mother_name_en', 'mother_nationality_en',
        'district_office_en', 'upazila_office_en',
        'union_office_en', 'office_name_en',
        'country_en', 'district_en', 'district_bn',
        'verify_key', 'verify_link',
    ];

    public function testTheFormCarriesEveryFieldOfTheUpstreamBdrisForm(): void
    {
        $names = array_map(static fn ($field): string => $field->name, BirthCertificateData::formFields());

        assertSame(
            [],
            array_values(array_diff(self::SOURCE_FORM_FIELDS, $names)),
            'A field the BDRIS form collects but ours drops can never reach the certificate.',
        );
    }

    public function testTheGroupsCoverEachFieldExactlyOnce(): void
    {
        $names = array_map(static fn ($field): string => $field->name, BirthCertificateData::formFields());
        $grouped = array_merge(...array_values(BirthCertificateData::FORM_GROUPS));

        assertSame(count($grouped), count(array_unique($grouped)), 'A field in two groups renders twice.');
        sort($names);
        sort($grouped);
        assertSame($names, $grouped, 'A field with no group is never shown.');
    }

    public function testPrefillLeavesTheAddressForTheCustomer(): void
    {
        $values = BirthCertificateData::prefill([
            'registration_number' => '20012611471127204',
            'name_bn' => 'সুমাইয়া',
            'name_en' => 'Sumaiya',
            'birth_date' => '2001-10-23',
            'district_en' => 'Dhaka',
            'union_en' => 'Birulia',
            'registration_office_en' => 'Birulia Union Parishad',
            'office_location_en' => 'Birulia, Savar, Dhaka.',
        ]);

        assertSame('20012611471127204', $values['registration_number']);
        assertSame('Dhaka', $values['district_en']);
        assertSame('', $values['permanent_address_bn'], 'The printed address is composed from the parts, so it starts blank.');
        assertSame('', $values['permanent_address_en']);
        assertSame('Birulia Union Parishad', $values['office_name_en'], 'The issuing office comes from the record.');
    }

    public function testPrefillKeepsWhatWasPostedAfterARejectedSubmit(): void
    {
        $values = BirthCertificateData::prefill(
            ['registration_number' => '20012611471127204', 'name_bn' => 'পুরনো নাম', 'name_en' => 'Old'],
            ['name_bn' => 'নতুন নাম', 'village_bn' => 'মিরপুর'],
        );

        assertSame('নতুন নাম', $values['name_bn']);
        assertSame('মিরপুর', $values['village_bn']);
    }

    public function testPrefillFillsEveryDistrictFieldFromOneAnswer(): void
    {
        $fromRecord = BirthCertificateData::prefill([
            'registration_number' => '20012611471127204',
            'district_en' => 'Dhaka',
        ]);

        assertSame('Dhaka', $fromRecord['district_en']);
        assertSame('Dhaka', $fromRecord['district_office_en']);
        assertSame('Dhaka', $fromRecord['district_bn']);

        $fromPosted = BirthCertificateData::prefill([], ['district_office_en' => 'Savar']);

        assertSame('Savar', $fromPosted['district_en']);
        assertSame('Savar', $fromPosted['district_office_en']);
        assertSame('Savar', $fromPosted['district_bn']);
    }

    public function testPrefillFillsCountryFromARecognisedDistrict(): void
    {
        $fromDistrict = BirthCertificateData::prefill([], [
            'district_en' => 'Dhaka',
        ]);
        assertSame('Bangladesh', $fromDistrict['country_en']);

        $fromBangla = BirthCertificateData::prefill([], [
            'district_bn' => 'ঢাকা',
        ]);
        assertSame('Bangladesh', $fromBangla['country_en']);

        $unknown = BirthCertificateData::prefill([], [
            'district_en' => 'Springfield',
        ]);
        assertSame('', $unknown['country_en']);

        $kept = BirthCertificateData::prefill([], [
            'district_en' => 'Dhaka',
            'country_en' => 'India',
        ]);
        assertSame('India', $kept['country_en'], 'A typed country is never overwritten.');
    }

    public function testPrefillKeepsThePortalOfficeNameAndFillsTheUpazilaOffice(): void
    {
        $fromRecord = BirthCertificateData::prefill([
            'registration_number' => '20012611471127204',
            'registration_office_en' => 'ZONE - 10, DHAKA SOUTH CITY CORPORATION',
            'union_en' => 'Birulia',
            'upazila_en' => 'Savar',
            'district_en' => 'Dhaka',
        ]);

        assertSame(
            'ZONE - 10, DHAKA SOUTH CITY CORPORATION',
            $fromRecord['office_name_en'],
            'The portal office line wins over the derived Union Parishad name.',
        );
        assertSame('Savar', $fromRecord['upazila_office_en']);

        $fromPosted = BirthCertificateData::prefill([], ['upazila_en' => 'Savar']);

        assertSame('Savar', $fromPosted['upazila_office_en']);
    }
}
