<?php

declare(strict_types=1);

namespace App\ServiceProvider;

use App\Service\BirthCertificateData;

/**
 * Birth-registration certificate maker (demo).
 *
 * The customer's own answers are typeset onto a certificate PDF, so there is
 * nothing for an operator to judge and the order generates itself. This is the
 * same shape as {@see MockNidMakeService}: a document assembled from the form,
 * not a question about a third party.
 *
 * No real BDRIS record is read or written here. The government portal lookup
 * is a separate, operator-only tool — it needs a human to read a captcha, and
 * it handles somebody's actual registration record.
 */
final class MockBirthCertificateService implements ServiceProviderInterface
{
    public function key(): string
    {
        return 'mock-birth-certificate';
    }

    public function name(): string
    {
        return 'জন্ম নিবন্ধন সনদ (ডেমো)';
    }

    public function autoGenerate(): bool
    {
        return true;
    }

    public function fields(): array
    {
        return [
            new ServiceField('name_bn', 'নাম (বাংলা)', 'text', true, 'যেমন: মোছাঃ সুমাইয়া আক্তার'),
            new ServiceField('name_en', 'নাম (ইংরেজি)', 'text', true, 'যেমন: Sumaiya Akter'),
            new ServiceField('sex', 'লিঙ্গ', 'text', true, 'পুরুষ / নারী / অন্যান্য'),
            new ServiceField('birth_date', 'জন্ম তারিখ', 'date', true),
            new ServiceField('father_name_bn', 'পিতার নাম (বাংলা)', 'text', true, 'যেমন: মোঃ আব্দুল করিম'),
            new ServiceField('father_name_en', 'পিতার নাম (ইংরেজি)', 'text', true, 'যেমন: Abdul Karim'),
            new ServiceField('mother_name_bn', 'মাতার নাম (বাংলা)', 'text', true, 'যেমন: মোছাঃ রহিমা বেগম'),
            new ServiceField('mother_name_en', 'মাতার নাম (ইংরেজি)', 'text', true, 'যেমন: Rahima Begum'),
            new ServiceField('district_bn', 'জেলা (বাংলা)', 'text', true, 'যেমন: ঢাকা'),
            new ServiceField('district_en', 'জেলা (ইংরেজি)', 'text', true, 'যেমন: Dhaka'),
            new ServiceField('permanent_address_bn', 'স্থায়ী ঠিকানা (বাংলা)', 'textarea', true, '', 'গ্রাম/মহল্লা, ডাকঘর, উপজেলা ও জেলা'),
            new ServiceField('permanent_address_en', 'স্থায়ী ঠিকানা (ইংরেজি)', 'textarea', true, '', 'Village/Area, Post Office, Upazila and District'),
            new ServiceField(
                'registration_number',
                'নিবন্ধন নম্বর (ঐচ্ছিক)',
                'text',
                false,
                '১৭ ডিজিট',
                'খালি রাখলে সনদের তথ্য থেকে একটি ১৭ ডিজিট নম্বর তৈরি হবে।',
            ),
            new ServiceField('date_of_registration', 'নিবন্ধনের তারিখ (ঐচ্ছিক)', 'date', false),
            new ServiceField('date_of_issuance', 'ইস্যুর তারিখ (ঐচ্ছিক)', 'date', false),
        ];
    }

    public function requirements(): array
    {
        return [
            'জন্মগ্রহণকারীর নাম — বাংলা ও ইংরেজি',
            'জন্ম তারিখ ও লিঙ্গ',
            'পিতা-মাতার নাম — বাংলা ও ইংরেজি',
            'জেলা ও স্থায়ী ঠিকানা',
            'ডেমো মোডে সনদটি শুধু আপনার দেওয়া তথ্য থেকে তৈরি হয় — কোনো সরকারি ডাটাবেজে যাচাই হয় না',
        ];
    }

    public function execute(array $input): ServiceResult
    {
        $errors = BirthCertificateData::validate($input);
        if ($errors !== []) {
            return ServiceResult::fail('Validation failed.', $errors);
        }

        $data = BirthCertificateData::normalise($input) + [
            '_demo' => true,
            '_notice' => 'এটি ডেমো সনদ — কোনো সরকারি জন্ম নিবন্ধন রেকর্ড নয়',
        ];

        return ServiceResult::ok($data, 'জন্ম নিবন্ধন সনদ তৈরি হয়েছে (ডেমো)');
    }
}
