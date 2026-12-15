<?php

declare(strict_types=1);

namespace App\Service;

/**
 * The data a birth-registration certificate is printed from.
 *
 * Two very different callers produce one: the customer-facing generator,
 * where a person types the details, and the operator's BDRIS lookup, where
 * the government portal returns them in its own field names. Both hand their
 * raw array to {@see normalise()}, so the printed certificate cannot depend
 * on which door the data came through.
 *
 * The class owns three things that must not drift apart between those two
 * paths: the defaults a half-filled certificate falls back to, the words the
 * date is spelled out in, and the registration number generated when nobody
 * supplied one.
 */
final class BirthCertificateData
{
    /** The date shown in the certificate header and the "In Word" row. */
    public const DATE_DISPLAY_FORMAT = 'd/m/Y';

    /** Fields a certificate reads, in template order. */
    public const FIELDS = [
        'registration_number',
        'date_of_registration',
        'date_of_issuance',
        'name_bn',
        'name_en',
        'sex_bn',
        'sex_en',
        'sex',
        'birth_date',
        'birth_date_words_en',
        'father_name_bn',
        'father_name_en',
        'father_nationality_bn',
        'father_nationality_en',
        'mother_name_bn',
        'mother_name_en',
        'mother_nationality_bn',
        'mother_nationality_en',
        'district_office_bn',
        'district_office_en',
        'upazila_office_bn',
        'upazila_office_en',
        'union_office_bn',
        'union_office_en',
        'office_name_bn',
        'office_name_en',
        'country_bn',
        'country_en',
        'district_bn',
        'district_en',
        'permanent_address_bn',
        'permanent_address_en',
        'village_bn',
        'village_en',
        'post_office_bn',
        'post_office_en',
        'ward_number',
        'upazila_bn',
        'upazila_en',
        'verify_key',
        'verify_link',
        'qr_payload',
    ];

    /**
     * The BDRIS verification codes the source form's script carries.
     *
     * Ported verbatim from CashLessUnionSoft's
     * `resources/views/pdf/birth/form.twig` (`qrList`): each entry is the
     * short code printed under the QR and the government verification URL it
     * encodes. The source picked one at random on submit; here the pick is
     * derived from the registration number instead, so a retry prints the
     * same certificate rather than a different verification link.
     *
     * @var list<array{label: string, url: string}>
     */
    public const VERIFY_CODES = [
        ['label' => 'DZIH', 'url' => 'https://bdris.gov.bd/certificate/verify?key=Y2p7chu0b0iI8aWymonnhfkpKoOKE3J5kRsiGb0ZVOe0SqgyoCnMtFT+wx+Ikn/O'],
        ['label' => 'DMIQ', 'url' => 'https://bdris.gov.bd/certificate/verify?key=5gsdKUqk6MwdcGXYQrJJ3oFDeWtXYcK8sjPw9HTPyimw/CAb4Mia41mwDYBdwU/z'],
        ['label' => 'AEMA', 'url' => 'https://bdris.gov.bd/certificate/verify?key=NstWvr0h0rOGf84T/VVLyG/k4N0SH4MULThJN9NKQzrcZXdnNjfrHy3f6R3cKkcP'],
        ['label' => 'DZAT', 'url' => 'https://bdris.gov.bd/certificate/verify?key=OIiMe6rH45iFPmnRzA/2W1gASUxE2CJpSQmjFJm14xfirLj2DembIqZEkwD9Inkp'],
        ['label' => 'IRIA', 'url' => 'https://bdris.gov.bd/certificate/verify?key=znKwFj1Z1NAmN1Pgt4f/wcjTogYsu7aOytY8p2pk3OvTRDJkegjZjefRlv1GgJ+u'],
        ['label' => 'MAQD', 'url' => 'https://bdris.gov.bd/certificate/verify?key=91hH0Ht2UnbtSxzDSQpzO5NLauhPq81Uvy114DcIk53FmqgsBAI7ZlvyLSDM5Iqy'],
        ['label' => 'DDMH', 'url' => 'https://bdris.gov.bd/certificate/verify?key=rPoF+qcBcwODdoTtn8biIPi9cvHSfXnVPEPNNOUd3Ix38bWe0vCYlLP0ysVR+bc8'],
        ['label' => 'DZTT', 'url' => 'https://bdris.gov.bd/certificate/verify?key=PdwV9eHWjSV3eWbxThcEqaogao0TiCsxs8sg5VtP6SNc14xK/Yfajs4954pFaJfU'],
        ['label' => 'ZEZRE', 'url' => 'https://bdris.gov.bd/certificate/verify?key=nsSAh9yO6R/QetKFH899yJSjnKBCXDNhKO7DG3kfG7KZOdCboFC60NpIICbdXCQv'],
        ['label' => 'DDZM', 'url' => 'https://bdris.gov.bd/certificate/verify?key=AhX9zHArrgD3bLqQvjyTHlN7qF5DaXAa6bFj801oZTTZ7Lp4Nyxvq9OLmqlsc491'],
        ['label' => 'ZEEIE', 'url' => 'https://bdris.gov.bd/certificate/verify?key=k9rykUTNm/xM73y6nwCC4oaDZmt2pvletGaR3wJSPfBuvA3vBZyNzpweReR6qJHF'],
        ['label' => 'ADIR', 'url' => 'https://bdris.gov.bd/certificate/verify?key=56foR9QKKt9a+Xdom87ylcEjCLG45AElgQOfZb6bmIqhS4l/Ce1nJ2VmOtHQwqle'],
        ['label' => 'IETH', 'url' => 'https://bdris.gov.bd/certificate/verify?key=6d1CQZNFkSvp46ghw/qwHtIoARVQHfpeqJPZ3lVO1A8HZFHetiiw1fu2GtTXABzb'],
        ['label' => 'IEZZ', 'url' => 'https://bdris.gov.bd/certificate/verify?key=A7LqeoCnIYVv0qVo/pyprhvWeCNwA6aSEkudsKy0QkfLBmABTuekwbzPOf4CKGwf'],
        ['label' => 'ZTAEQ', 'url' => 'https://bdris.gov.bd/certificate/verify?key=hisAFc9pnrNEhdHDJUHQbX2BoEe/JL9It39SLDviZvwCqModq8f1H8etGB3xA3xY'],
        ['label' => 'DQAD', 'url' => 'https://bdris.gov.bd/certificate/verify?key=YFaHOT//CV1uqiybJO+u0pWISRkESmWrg965Ra5IL+Fe5d1y8uB8/DrLH6cAnE0H'],
        ['label' => 'ERRD', 'url' => 'https://bdris.gov.bd/certificate/verify?key=S/m6tkNVXq24lDXol5XRdF6zC/FRDZq327Fk7Ur9UJX94kJHLkB5tA2nX83QsVYF'],
        ['label' => 'MQRH', 'url' => 'https://bdris.gov.bd/certificate/verify?key=t4XrmK6bxfBNak+8YkVut37SDwjtIEmAp9ukukEHjL/E8NlGT/i1vlswjj++de+m'],
        ['label' => 'ZIDIR', 'url' => 'https://bdris.gov.bd/certificate/verify?key=IXJ4ukq9GENXhP1RC83veooWrWFx6870razHrtcxxM1MwA9yP9wOazyzOMF5m4xO'],
    ];

    /**
     * The 64 districts this certificate can name, English and Bangla in
     * index alignment (same district, same position in both lists).
     * Recognition only: a known district pre-fills the country.
     *
     * @var list<string>
     */
    private const BD_DISTRICTS_EN = [
        'Bagerhat', 'Bandarban', 'Barguna', 'Barishal', 'Bhola', 'Bogura', 'Brahmanbaria',
        'Chandpur', 'Chapainawabganj', 'Chattogram', 'Chuadanga', 'Cox\'s Bazar', 'Cumilla',
        'Dhaka', 'Dinajpur', 'Faridpur', 'Feni', 'Gaibandha', 'Gazipur', 'Gopalganj',
        'Habiganj', 'Jamalpur', 'Jashore', 'Jhalokati', 'Jhenaidah', 'Joypurhat',
        'Khagrachari', 'Khulna', 'Kishoreganj', 'Kurigram', 'Kushtia', 'Lakshmipur',
        'Lalmonirhat', 'Madaripur', 'Magura', 'Manikganj', 'Meherpur', 'Moulvibazar',
        'Munshiganj', 'Mymensingh', 'Naogaon', 'Narail', 'Narayanganj', 'Narsingdi',
        'Natore', 'Netrokona', 'Nilphamari', 'Noakhali', 'Pabna', 'Panchagarh',
        'Patuakhali', 'Pirojpur', 'Rajbari', 'Rajshahi', 'Rangamati', 'Rangpur',
        'Satkhira', 'Shariatpur', 'Sherpur', 'Sirajganj', 'Sunamganj', 'Sylhet',
        'Tangail', 'Thakurgaon',
    ];

    /** @var list<string> */
    private const BD_DISTRICTS_BN = [
        'বাগেরহাট', 'বান্দরবান', 'বরগুনা', 'বরিশাল', 'ভোলা', 'বগুড়া', 'ব্রাহ্মণবাড়িয়া',
        'চাঁদপুর', 'চাঁপাইনবাবগঞ্জ', 'চট্টগ্রাম', 'চুয়াডাঙ্গা', 'কক্সবাজার', 'কুমিল্লা',
        'ঢাকা', 'দিনাজপুর', 'ফরিদপুর', 'ফেনী', 'গাইবান্ধা', 'গাজীপুর', 'গোপালগঞ্জ',
        'হবিগঞ্জ', 'জামালপুর', 'যশোর', 'ঝালকাঠি', 'ঝিনাইদহ', 'জয়পুরহাট',
        'খাগড়াছড়ি', 'খুলনা', 'কিশোরগঞ্জ', 'কুড়িগ্রাম', 'কুষ্টিয়া', 'লক্ষ্মীপুর',
        'লালমনিরহাট', 'মাদারীপুর', 'মাগুরা', 'মানিকগঞ্জ', 'মেহেরপুর', 'মৌলভীবাজার',
        'মুন্সীগঞ্জ', 'ময়মনসিংহ', 'নওগাঁ', 'নড়াইল', 'নারায়ণগঞ্জ', 'নরসিংদী',
        'নাটোর', 'নেত্রকোনা', 'নীলফামারী', 'নোয়াখালী', 'পাবনা', 'পঞ্চগড়',
        'পটুয়াখালী', 'পিরোজপুর', 'রাজবাড়ী', 'রাজশাহী', 'রাঙ্গামাটি', 'রংপুর',
        'সাতক্ষীরা', 'শরীয়তপুর', 'শেরপুর', 'সিরাজগঞ্জ', 'সুনামগঞ্জ', 'সিলেট',
        'টাঙ্গাইল', 'ঠাকুরগাঁও',
    ];

    /**
     * Required answers, and the label used in the error.
     *
     * Kept here rather than in the provider because the BDRIS admin form
     * validates the same set before it renders a certificate. The Bangla
     * district is not required input: it is derived from the English one
     * when the certificate is normalised.
     */
    public const REQUIRED = [
        'name_bn' => 'নাম (বাংলা)',
        'name_en' => 'নাম (ইংরেজি)',
        'sex_bn' => 'লিঙ্গ (বাংলা)',
        'birth_date' => 'জন্ম তারিখ',
        'father_name_bn' => 'পিতার নাম (বাংলা)',
        'father_name_en' => 'পিতার নাম (ইংরেজি)',
        'mother_name_bn' => 'মাতার নাম (বাংলা)',
        'mother_name_en' => 'মাতার নাম (ইংরেজি)',
        'district_bn' => 'জেলা (বাংলা)',
        'district_en' => 'জেলা (ইংরেজি)',
        'permanent_address_bn' => 'স্থায়ী ঠিকানা (বাংলা)',
        'permanent_address_en' => 'স্থায়ী ঠিকানা (ইংরেজি)',
    ];

    /**
     * The certificate form, grouped the way the upstream BDRIS form groups it.
     *
     * Every input the source form carries is here, including the Bangla/English
     * pairs that the source only kept as hidden companions of a dropdown: this
     * project has no district/upazila tables to drive those selects, so both
     * spellings are plain text and both reach the printed certificate. The
     * permanent-address lines are not typed inputs: they are composed from
     * the structured parts below (see {@see withComposedAddress()}). Parent
     * nationality is collected in English only; the Bangla spelling is
     * defaulted when the certificate is normalised. Office and birthplace
     * details are likewise collected in English only, while the address
     * parts are collected per language and composed into the two lines.
     *
     * @var array<string, list<string>>
     */
    public const FORM_GROUPS = [
        'নিবন্ধন তথ্য' => ['registration_number', 'date_of_registration', 'date_of_issuance', 'verify_key', 'verify_link'],
        'ব্যক্তিগত তথ্য' => ['name_bn', 'name_en', 'birth_date', 'sex'],
        'পিতা ও মাতার তথ্য' => [
            'father_name_bn', 'father_name_en', 'father_nationality_en',
            'mother_name_bn', 'mother_name_en', 'mother_nationality_en',
        ],
        'জন্মস্থান তথ্য' => ['country_en'],
        'অফিস তথ্য' => [
            'office_name_en', 'union_office_en',
            'upazila_office_en', 'district_office_en',
        ],
        // Bangla and English spellings sit side by side, one pair per row;
        // the ward number closes the section on a row of its own. The
        // district pair lives here (not under birthplace) because these
        // slots are also what the composed address lines print; the
        // birthplace lines read the same values.
        'ঠিকানা' => [
            'village_bn', 'village_en', 'post_office_bn', 'post_office_en',
            'upazila_bn', 'upazila_en', 'district_bn', 'district_en',
            'ward_number',
        ],
    ];

    /**
     * Form schema for the customer certificate page.
     *
     * Labels are the ones the upstream form used; required mirrors
     * {@see REQUIRED} plus the registration number, which BDRIS always returns
     * and which the certificate is identified by.
     *
     * @return list<\App\ServiceProvider\ServiceField>
     */
    public static function formFields(): array
    {
        $definitions = [
            'registration_number' => ['নিবন্ধন নম্বর', 'text', true, '১৭ ডিজিট'],
            'date_of_registration' => ['নিবন্ধনের তারিখ', 'date', false, ''],
            'date_of_issuance' => ['ইস্যুর তারিখ', 'date', false, ''],
            'verify_key' => ['ভেরিফাই কী', 'text', false, 'A1B2C3D4E5F6'],
            'verify_link' => ['ভেরিফাই লিংক', 'text', false, 'https://…'],

            'name_bn' => ['নাম (বাংলা)', 'text', true, 'সুমাইয়া'],
            'name_en' => ['নাম (ইংরেজি)', 'text', true, 'Sumaiya'],
            'birth_date' => ['জন্ম তারিখ', 'date', true, ''],
            'sex' => ['লিঙ্গ', 'text', true, 'পুরুষ / নারী / অন্যান্য'],

            'father_name_bn' => ['পিতার নাম (বাংলা)', 'text', true, 'আব্দুল করিম'],
            'father_name_en' => ['পিতার নাম (ইংরেজি)', 'text', true, 'Abdul Karim'],
            'father_nationality_en' => ['পিতার জাতীয়তা (ইংরেজি)', 'text', false, 'Bangladeshi'],

            'mother_name_bn' => ['মাতার নাম (বাংলা)', 'text', true, 'আমেনা বেগম'],
            'mother_name_en' => ['মাতার নাম (ইংরেজি)', 'text', true, 'Amena Begum'],
            'mother_nationality_en' => ['মাতার জাতীয়তা (ইংরেজি)', 'text', false, 'Bangladeshi'],

            'office_name_en' => ['অফিসের নাম (ইংরেজি)', 'text', false, 'Union Parishad'],
            'union_office_en' => ['ইউনিয়ন অফিস (ইংরেজি)', 'text', false, 'Birulia Union Parishad'],
            'upazila_office_en' => ['উপজেলা অফিস (ইংরেজি)', 'text', false, 'Savar Upazila Parishad'],
            'district_office_en' => ['জেলা অফিস (ইংরেজি)', 'text', false, 'Dhaka District Parishad'],

            'village_bn' => ['গ্রাম (বাংলা)', 'text', true, 'বিরুলিয়া'],
            'village_en' => ['গ্রাম (ইংরেজি)', 'text', true, 'Birulia'],
            'post_office_bn' => ['ডাকঘর (বাংলা)', 'text', true, 'সাভার'],
            'post_office_en' => ['ডাকঘর (ইংরেজি)', 'text', true, 'Savar'],
            'ward_number' => ['ওয়ার্ড নং', 'text', false, '৫'],
            'upazila_bn' => ['উপজেলা (বাংলা)', 'text', true, 'সাভার'],
            'upazila_en' => ['উপজেলা (ইংরেজি)', 'text', true, 'Savar'],
            'country_en' => ['দেশ (ইংরেজি)', 'text', false, 'Bangladesh'],
            'district_bn' => ['জেলা (বাংলা)', 'text', true, 'ঢাকা'],
            'district_en' => ['জেলা (ইংরেজি)', 'text', true, 'Dhaka'],
        ];

        $fields = [];
        foreach ($definitions as $name => [$label, $type, $required, $placeholder]) {
            $fields[] = new \App\ServiceProvider\ServiceField($name, $label, $type, $required, $placeholder);
        }

        return $fields;
    }

    private const DAY_WORDS = [
        1 => 'First', 2 => 'Second', 3 => 'Third', 4 => 'Fourth', 5 => 'Fifth',
        6 => 'Sixth', 7 => 'Seventh', 8 => 'Eighth', 9 => 'Ninth', 10 => 'Tenth',
        11 => 'Eleventh', 12 => 'Twelfth', 13 => 'Thirteenth', 14 => 'Fourteenth',
        15 => 'Fifteenth', 16 => 'Sixteenth', 17 => 'Seventeenth', 18 => 'Eighteenth',
        19 => 'Nineteenth', 20 => 'Twentieth', 21 => 'Twenty First', 22 => 'Twenty Second',
        23 => 'Twenty Third', 24 => 'Twenty Fourth', 25 => 'Twenty Fifth',
        26 => 'Twenty Sixth', 27 => 'Twenty Seventh', 28 => 'Twenty Eighth',
        29 => 'Twenty Ninth', 30 => 'Thirtieth', 31 => 'Thirty First',
    ];

    private const MONTHS = [
        1 => 'January', 2 => 'February', 3 => 'March', 4 => 'April', 5 => 'May',
        6 => 'June', 7 => 'July', 8 => 'August', 9 => 'September', 10 => 'October',
        11 => 'November', 12 => 'December',
    ];

    private const SMALL_WORDS = [
        1 => 'One', 2 => 'Two', 3 => 'Three', 4 => 'Four', 5 => 'Five', 6 => 'Six',
        7 => 'Seven', 8 => 'Eight', 9 => 'Nine', 10 => 'Ten', 11 => 'Eleven',
        12 => 'Twelve', 13 => 'Thirteen', 14 => 'Fourteen', 15 => 'Fifteen',
        16 => 'Sixteen', 17 => 'Seventeen', 18 => 'Eighteen', 19 => 'Nineteen',
    ];

    private const TENS_WORDS = [
        2 => 'Twenty', 3 => 'Thirty', 4 => 'Forty', 5 => 'Fifty',
        6 => 'Sixty', 7 => 'Seventy', 8 => 'Eighty', 9 => 'Ninety',
    ];

    /**
     * Form values: the BDRIS record first, then whatever the customer typed.
     *
     * The two address fields are deliberately blank on the first render even
     * though the parsed location could fill them: the address is the part the
     * customer must enter, and a plausible-looking prefilled address is the
     * easiest way to issue a certificate with somebody else's address on it.
     *
     * @param array<string, string> $record parsed BDRIS fields
     * @param array<string, string> $posted values from a rejected submission
     * @return array<string, string>
     */
    public static function prefill(array $record, array $posted = []): array
    {
        $values = self::fromBdris($record);

        foreach (self::formFields() as $field) {
            $values[$field->name] = trim((string) ($values[$field->name] ?? ''));
        }

        if ($posted === []) {
            $values['permanent_address_bn'] = '';
            $values['permanent_address_en'] = '';

            // No office-name default is invented here: the input stays
            // blank unless the portal's own office line (mapped by
            // fromBdris) already supplied one.
        } else {
            foreach (self::formFields() as $field) {
                $values[$field->name] = trim((string) ($posted[$field->name] ?? ''));
            }
        }

        // One district answer fills every district field (birthplace,
        // office and address districts are the same place typed thrice).
        $values = self::withDistrictFilled($values);

        // The upazila office is the upazila above, until changed.
        if (trim((string) ($values['upazila_office_en'] ?? '')) === ''
            && trim((string) ($values['upazila_en'] ?? '')) !== '') {
            $values['upazila_office_en'] = trim((string) $values['upazila_en']);
        }

        // A recognised Bangladesh district implies the country.
        if (trim((string) ($values['country_en'] ?? '')) === '' && self::isBangladeshDistrict($values)) {
            $values['country_en'] = 'Bangladesh';
        }

        return $values;
    }

    /**
     * Fill the printed address lines from the structured parts.
     *
     * The certificate prints one Bangla and one English line, so the same
     * parts feed both; a person who typed a full line keeps it. This exists
     * because the form asks for the address the way a local office writes it:
     * village, post office, ward, upazila, district.
     *
     * @param array<string, string> $values
     * @return array<string, string>
     */
    public static function withComposedAddress(array $values): array
    {
        $part = static fn (string $key): string => trim((string) ($values[$key] ?? ''));
        $ward = $part('ward_number');

        $bn = array_values(array_filter([
            $part('village_bn'),
            $part('post_office_bn'),
            $ward !== '' ? 'ওয়ার্ড নং ' . $ward : '',
            $part('upazila_bn'),
            $part('district_bn') !== '' ? $part('district_bn') : $part('district_en'),
        ], static fn (string $item): bool => $item !== ''));

        $en = array_values(array_filter([
            $part('village_en'),
            $part('post_office_en'),
            $ward !== '' ? 'Ward No ' . $ward : '',
            $part('upazila_en'),
            $part('district_en'),
        ], static fn (string $item): bool => $item !== ''));

        if ($part('permanent_address_bn') === '' && $bn !== []) {
            $values['permanent_address_bn'] = implode(', ', $bn);
        }
        if ($part('permanent_address_en') === '' && $en !== []) {
            $values['permanent_address_en'] = implode(', ', $en);
        }

        return $values;
    }

    /**
     * Validate the raw answers and return one message per bad field.
     *
     * @return array<string, string>
     */
    public static function validate(array $input): array
    {
        // Derive the sex pair first so either spelling (or the legacy
        // single `sex`) satisfies the Bangla required check; likewise one
        // district answer fills every district slot before it is judged.
        $input = array_merge($input, self::sexPair($input));
        $input = self::withDistrictFilled($input);

        $errors = [];

        foreach (self::REQUIRED as $field => $label) {
            if (self::text($input, $field) === '') {
                $errors[$field] = $label . ' আবশ্যক।';
            }
        }

        foreach (['birth_date', 'date_of_registration', 'date_of_issuance'] as $field) {
            $value = self::text($input, $field);
            if ($value !== '' && !ServiceDate::isValid($value)) {
                $errors[$field] = ServiceDate::errorMessage();
            }
        }

        foreach (['name_bn', 'name_en', 'father_name_bn', 'father_name_en', 'mother_name_bn', 'mother_name_en'] as $field) {
            if (mb_strlen(self::text($input, $field)) > 100) {
                $errors[$field] = 'সর্বোচ্চ ১০০ অক্ষর লেখা যাবে।';
            }
        }

        foreach (['sex_bn', 'sex_en'] as $field) {
            if (mb_strlen(self::text($input, $field)) > 40) {
                $errors[$field] = 'সর্বোচ্চ ৪০ অক্ষর লেখা যাবে।';
            }
        }

        return $errors;
    }

    /**
     * Fill every field the template reads.
     *
     * Idempotent on purpose: the renderer normalises again before printing,
     * and a value that is already complete must come back unchanged. Only
     * empty answers are defaulted, never overwritten.
     *
     * @return array<string, string>
     */
    public static function normalise(array $input): array
    {
        $birthDate = ServiceDate::canonical(self::text($input, 'birth_date')) ?? '';
        $registrationNumber = preg_replace('/\D/', '', self::text($input, 'registration_number')) ?? '';
        if ($registrationNumber === '') {
            $registrationNumber = self::registrationNumber(
                self::text($input, 'name_bn'),
                $birthDate,
                self::text($input, 'father_name_bn'),
            );
        }

        $districtEn = self::text($input, 'district_en') ?: 'Dhaka';
        $districtBn = self::text($input, 'district_bn') ?: $districtEn;
        $upazilaBn = self::text($input, 'upazila_office_bn');
        $upazilaEn = self::text($input, 'upazila_office_en');
        $unionBn = self::text($input, 'union_office_bn');
        $unionEn = self::text($input, 'union_office_en');
        $officeBn = self::text($input, 'office_name_bn')
            ?: ($unionBn !== '' ? $unionBn . ' ইউনিয়ন পরিষদ' : 'ইউনিয়ন পরিষদ');
        $officeEn = self::text($input, 'office_name_en')
            ?: ($unionEn !== '' ? $unionEn . ' Union Parishad' : 'Union Parishad');

        // Sex travels as a Bangla/English pair; whichever spelling arrived
        // (the pair, or the legacy single `sex`) drives the other, so the
        // printed certificate never shows the portal's English word where
        // the Bangla one belongs.
        $sexPair = self::sexPair($input);
        $sexBn = $sexPair['sex_bn'];
        $sexEn = $sexPair['sex_en'];

        $nameEn = self::text($input, 'name_en');
        $values = [
            'registration_number' => $registrationNumber,
            'date_of_registration' => ServiceDate::canonical(self::text($input, 'date_of_registration')) ?? date('Y-m-d'),
            'date_of_issuance' => ServiceDate::canonical(self::text($input, 'date_of_issuance')) ?? date('Y-m-d'),
            'name_bn' => self::text($input, 'name_bn'),
            'name_en' => $nameEn,
            'sex_bn' => $sexBn,
            'sex_en' => $sexEn,
            'sex' => $sexBn,
            'birth_date' => $birthDate,
            'birth_date_words_en' => self::englishDateWords($birthDate),
            'father_name_bn' => self::text($input, 'father_name_bn'),
            'father_name_en' => self::text($input, 'father_name_en'),
            'father_nationality_bn' => self::text($input, 'father_nationality_bn') ?: 'বাংলাদেশী',
            'father_nationality_en' => self::text($input, 'father_nationality_en') ?: 'Bangladeshi',
            'mother_name_bn' => self::text($input, 'mother_name_bn'),
            'mother_name_en' => self::text($input, 'mother_name_en'),
            'mother_nationality_bn' => self::text($input, 'mother_nationality_bn') ?: 'বাংলাদেশী',
            'mother_nationality_en' => self::text($input, 'mother_nationality_en') ?: 'Bangladeshi',
            'district_office_bn' => self::text($input, 'district_office_bn') ?: $districtBn,
            'district_office_en' => self::text($input, 'district_office_en') ?: $districtEn,
            'upazila_office_bn' => $upazilaBn,
            'upazila_office_en' => $upazilaEn,
            'union_office_bn' => $unionBn,
            'union_office_en' => $unionEn,
            'office_name_bn' => $officeBn,
            'office_name_en' => $officeEn,
            'country_bn' => self::text($input, 'country_bn') ?: 'বাংলাদেশ',
            'country_en' => self::text($input, 'country_en') ?: 'Bangladesh',
            'district_bn' => $districtBn,
            'district_en' => $districtEn,
            'permanent_address_bn' => self::text($input, 'permanent_address_bn'),
            'permanent_address_en' => self::text($input, 'permanent_address_en'),
            'village_bn' => self::text($input, 'village_bn'),
            'village_en' => self::text($input, 'village_en'),
            'post_office_bn' => self::text($input, 'post_office_bn'),
            'post_office_en' => self::text($input, 'post_office_en'),
            'ward_number' => self::text($input, 'ward_number'),
            'upazila_bn' => self::text($input, 'upazila_bn'),
            'upazila_en' => self::text($input, 'upazila_en'),
        ];

        // Verify code and link travel together: the code is printed under the
        // QR, the link is what the QR encodes. When neither was supplied, one
        // entry from the ported list is picked by the registration number, so
        // the same certificate always verifies against the same office.
        $verifyKey = self::text($input, 'verify_key');
        $verifyLink = self::text($input, 'verify_link');
        if ($verifyKey === '' && $verifyLink === '') {
            $entry = self::VERIFY_CODES[abs(crc32($registrationNumber)) % count(self::VERIFY_CODES)];
            $verifyKey = $entry['label'];
            $verifyLink = $entry['url'];
        }
        $values['verify_key'] = $verifyKey !== ''
            ? $verifyKey
            : strtoupper(substr(hash('sha256', $registrationNumber . $birthDate), 0, 12));
        $values['verify_link'] = $verifyLink;
        $values['qr_payload'] = self::text($input, 'qr_payload')
            ?: ($verifyLink !== '' ? $verifyLink : 'BDRIS-BIRTH|' . $registrationNumber . '|' . $birthDate . '|' . $nameEn);

        return $values;
    }

    /**
     * Map a parsed BDRIS response onto certificate fields.
     *
     * The portal names things after its own screens; this is the only place
     * that translation happens, so the template never learns about it.
     */
    public static function fromBdris(array $record): array
    {
        $text = static fn (string $key): string => is_scalar($record[$key] ?? null)
            ? trim((string) $record[$key])
            : '';

        $districtEn = $text('district_en');
        // The portal only returns the English district/upazila/union names.
        // Reusing them under the Bangla label keeps the address correct;
        // inventing a Bangla transliteration would be worse than English text.
        $districtBn = $text('district_bn') ?: $districtEn;
        $unionEn = $text('union_en');
        $unionBn = $text('union_bn') ?: $unionEn;
        $upazilaEn = $text('upazila_en');
        // The portal spells sex in English; derive the Bangla twin here
        // (the parser already supplies it — this covers older records).
        $sexBn = $text('sex_bn') !== '' ? $text('sex_bn') : self::sexBn($text('sex_en'));

        $addressEn = implode(', ', array_filter([$unionEn, $upazilaEn, $districtEn, 'Bangladesh']));
        $addressBn = implode(', ', array_filter([$unionBn, $upazilaEn, $districtBn, 'বাংলাদেশ']));

        return [
            'registration_number' => $text('registration_number'),
            'date_of_registration' => $text('registration_date'),
            'date_of_issuance' => $text('issuance_date'),
            'name_bn' => $text('name_bn'),
            'name_en' => $text('name_en'),
            'sex_bn' => $sexBn,
            'sex_en' => $text('sex_en'),
            'sex' => $sexBn !== '' ? $sexBn : $text('sex_en'),
            'birth_date' => $text('birth_date'),
            'father_name_bn' => $text('father_name_bn'),
            'father_name_en' => $text('father_name_en'),
            'mother_name_bn' => $text('mother_name_bn'),
            'mother_name_en' => $text('mother_name_en'),
            'district_bn' => $districtBn,
            'district_en' => $districtEn,
            'upazila_office_bn' => $upazilaEn,
            'upazila_office_en' => $upazilaEn,
            'union_office_bn' => $unionBn,
            'union_office_en' => $unionEn,
            'office_name_en' => $text('registration_office_en') !== '' ? $text('registration_office_en') : $text('registration_office'),
            'upazila' => $upazilaEn,
            'upazila_bn' => $upazilaEn,
            'upazila_en' => $upazilaEn,
            'permanent_address_bn' => $addressBn,
            'permanent_address_en' => $addressEn,
        ];
    }

    /**
     * A date spelled the way the certificate prints it:
     * "Twenty Third of October Two Thousand One".
     */
    public static function englishDateWords(string $isoDate): string
    {
        $canonical = ServiceDate::canonical($isoDate);
        if ($canonical === null) {
            return '';
        }

        [$year, $month, $day] = array_map('intval', explode('-', $canonical));

        return self::DAY_WORDS[$day] . ' of ' . self::MONTHS[$month] . ' ' . self::yearWords($year);
    }

    /**
     * Deterministic 17-digit registration number.
     *
     * Deterministic rather than random because a failed order is retried with
     * the same stored answers: two attempts must print the same certificate,
     * not two different numbers for the same person.
     */
    public static function registrationNumber(string $name, string $birthDate, string $father): string
    {
        $year = $birthDate !== '' ? substr($birthDate, 0, 4) : date('Y');
        $seed = sprintf('%u', crc32($name . '|' . $birthDate . '|' . $father));

        return $year . str_pad($seed, 13, '0', STR_PAD_LEFT);
    }

    private static function yearWords(int $year): string
    {
        if ($year >= 1900 && $year <= 1999) {
            return 'Nineteen Hundred' . self::tailWords($year % 100);
        }
        if ($year >= 2000 && $year <= 2099) {
            return 'Two Thousand' . self::tailWords($year % 100);
        }

        return (string) $year;
    }

    private static function tailWords(int $number): string
    {
        if ($number === 0) {
            return '';
        }

        return ' ' . self::twoDigitWords($number);
    }

    private static function twoDigitWords(int $number): string
    {
        if ($number < 20) {
            return self::SMALL_WORDS[$number] ?? '';
        }

        $tens = intdiv($number, 10);
        $ones = $number % 10;

        return self::TENS_WORDS[$tens] . ($ones > 0 ? ' ' . self::SMALL_WORDS[$ones] : '');
    }

    /**
     * The Bangla/English sex pair as answered, whichever spelling arrived.
     *
     * @param array<string, mixed> $input
     * @return array{sex_bn: string, sex_en: string}
     */
    private static function sexPair(array $input): array
    {
        $sexBn = self::text($input, 'sex_bn');
        $sexEn = self::text($input, 'sex_en');

        if ($sexBn === '' && $sexEn === '') {
            $legacySex = self::text($input, 'sex');
            if (self::sexEn($legacySex) !== '') {
                $sexBn = $legacySex;
            } elseif (self::sexBn($legacySex) !== '') {
                $sexEn = $legacySex;
            } else {
                $sexBn = $legacySex;
            }
        }
        if ($sexBn === '' && $sexEn !== '') {
            $sexBn = self::sexBn($sexEn);
        }
        if ($sexEn === '' && $sexBn !== '') {
            $sexEn = self::sexEn($sexBn);
        }

        return ['sex_bn' => $sexBn, 'sex_en' => $sexEn];
    }

    /**
     * Fill every empty district slot from whichever district answer arrived.
     *
     * @param array<string, mixed> $values
     * @return array<string, mixed>
     */
    private static function withDistrictFilled(array $values): array
    {
        $known = '';
        foreach (['district_bn', 'district_en', 'district_office_en'] as $field) {
            $known = trim((string) ($values[$field] ?? ''));
            if ($known !== '') {
                break;
            }
        }

        if ($known !== '') {
            foreach (['district_bn', 'district_en', 'district_office_en'] as $field) {
                if (trim((string) ($values[$field] ?? '')) === '') {
                    $values[$field] = $known;
                }
            }
        }

        return $values;
    }

    /**
     * Whether any district slot names a known Bangladesh district.
     *
     * @param array<string, mixed> $values
     */
    private static function isBangladeshDistrict(array $values): bool
    {
        $english = array_map('strtolower', self::BD_DISTRICTS_EN);
        // Older/alternate spellings of the same districts.
        $english = array_merge($english, ['barisal', 'bogura', 'chittagong', 'comilla', 'jessore', "cox's bazar", 'coxs bazar']);

        foreach (['district_en', 'district_office_en'] as $field) {
            if (in_array(strtolower(trim((string) ($values[$field] ?? ''))), $english, true)) {
                return true;
            }
        }

        return in_array(trim((string) ($values['district_bn'] ?? '')), self::BD_DISTRICTS_BN, true);
    }

    /** The Bangla spelling of an English sex word, or '' when unknown. */
    private static function sexBn(string $en): string
    {
        return match (strtolower(trim($en))) {
            'male', 'm' => 'পুরুষ',
            'female', 'f' => 'নারী',
            'other' => 'অন্যান্য',
            default => '',
        };
    }

    /** The English spelling of a Bangla sex word, or '' when unknown. */
    private static function sexEn(string $bn): string
    {
        return match (trim($bn)) {
            'পুরুষ' => 'Male',
            'নারী', 'মহিলা' => 'Female',
            'অন্যান্য' => 'Other',
            default => '',
        };
    }

    /** A scalar answer as trimmed text; arrays and null are "not answered". */
    private static function text(array $input, string $key): string
    {
        return is_scalar($input[$key] ?? null) ? trim((string) $input[$key]) : '';
    }
}
