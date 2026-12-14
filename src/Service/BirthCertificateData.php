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
        'verify_key',
        'qr_payload',
    ];

    /**
     * Required answers, and the label used in the error.
     *
     * Kept here rather than in the provider because the BDRIS admin form
     * validates the same set before it renders a certificate.
     */
    public const REQUIRED = [
        'registration_number' => 'নিবন্ধন নম্বর',
        'date_of_registration' => 'নিবন্ধনের তারিখ',
        'date_of_issuance' => 'ইস্যুর তারিখ',
        'name_bn' => 'নাম (বাংলা)',
        'name_en' => 'নাম (ইংরেজি)',
        'sex' => 'লিঙ্গ',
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
     * Validate the raw answers and return one message per bad field.
     *
     * @return array<string, string>
     */
    public static function validate(array $input): array
    {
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

        if (mb_strlen(self::text($input, 'sex')) > 40) {
            $errors['sex'] = 'সর্বোচ্চ ৪০ অক্ষর লেখা যাবে।';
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

        $districtBn = self::text($input, 'district_bn') ?: 'ঢাকা';
        $districtEn = self::text($input, 'district_en') ?: 'Dhaka';
        $upazilaBn = self::text($input, 'upazila_office_bn');
        $upazilaEn = self::text($input, 'upazila_office_en');
        $unionBn = self::text($input, 'union_office_bn');
        $unionEn = self::text($input, 'union_office_en');
        $officeBn = self::text($input, 'office_name_bn')
            ?: ($unionBn !== '' ? $unionBn . ' ইউনিয়ন পরিষদ' : 'ইউনিয়ন পরিষদ');
        $officeEn = self::text($input, 'office_name_en')
            ?: ($unionEn !== '' ? $unionEn . ' Union Parishad' : 'Union Parishad');

        $nameEn = self::text($input, 'name_en');
        $values = [
            'registration_number' => $registrationNumber,
            'date_of_registration' => ServiceDate::canonical(self::text($input, 'date_of_registration')) ?? date('Y-m-d'),
            'date_of_issuance' => ServiceDate::canonical(self::text($input, 'date_of_issuance')) ?? date('Y-m-d'),
            'name_bn' => self::text($input, 'name_bn'),
            'name_en' => $nameEn,
            'sex' => self::text($input, 'sex'),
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
        ];

        $values['verify_key'] = self::text($input, 'verify_key')
            ?: strtoupper(substr(hash('sha256', $registrationNumber . $birthDate), 0, 12));
        $values['qr_payload'] = self::text($input, 'qr_payload')
            ?: 'BDRIS-BIRTH|' . $registrationNumber . '|' . $birthDate . '|' . $nameEn;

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

        $addressEn = implode(', ', array_filter([$unionEn, $upazilaEn, $districtEn, 'Bangladesh']));
        $addressBn = implode(', ', array_filter([$unionBn, $upazilaEn, $districtBn, 'বাংলাদেশ']));

        return [
            'registration_number' => $text('registration_number'),
            'date_of_registration' => $text('registration_date'),
            'date_of_issuance' => $text('issuance_date'),
            'name_bn' => $text('name_bn'),
            'name_en' => $text('name_en'),
            'sex' => $text('sex_en'),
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

    /** A scalar answer as trimmed text; arrays and null are "not answered". */
    private static function text(array $input, string $key): string
    {
        return is_scalar($input[$key] ?? null) ? trim((string) $input[$key]) : '';
    }
}
