<?php

declare(strict_types=1);

use Yiisoft\Db\Migration\MigrationBuilder;
use Yiisoft\Db\Migration\RevertibleMigrationInterface;

/**
 * The two customer birth-certificate services, both priced at 5:
 * slug `birth-certificate` is the BDRIS-lookup flow (auto), slug
 * `birth-certificate-copy` is the direct manual-entry flow. The seeded
 * generator/clone catalog entries are retired (soft-deleted) where they
 * exist, so exactly these two remain.
 */
final class M261217000000_RenameBirthAutoManualServices implements RevertibleMigrationInterface
{
    public function up(MigrationBuilder $b): void
    {
        $now = date('Y-m-d H:i:s');

        $b->update(
            '{{%service}}',
            ['name' => 'জন্ম নিবন্ধন সনদ (অটো)', 'price' => 5.00, 'updated_at' => $now],
            ['slug' => 'birth-certificate'],
        );
        // The manual entry issues through the same certificate service as
        // the auto one, so it needs a mock provider and no stored
        // form_fields (submit() would otherwise validate against them
        // instead of the provider defaults the issue path sends).
        $b->update(
            '{{%service}}',
            ['name' => 'জন্ম নিবন্ধন সনদ (ম্যানুয়াল)', 'price' => 5.00, 'service_type' => 'mock', 'form_fields' => null, 'updated_at' => $now],
            ['slug' => 'birth-certificate-copy'],
        );
        $b->update(
            '{{%service}}',
            ['deleted_at' => $now],
            ['slug' => ['birth-certificate-make', 'birth-certificate-clone']],
        );
    }

    public function down(MigrationBuilder $b): void
    {
        $now = date('Y-m-d H:i:s');

        $b->update(
            '{{%service}}',
            ['name' => 'জন্মনিবন্ধন প্রতিলিপি', 'price' => 15.00, 'updated_at' => $now],
            ['slug' => 'birth-certificate'],
        );
        $b->update(
            '{{%service}}',
            [
                'name' => 'জন্ম নিবন্ধন সনদ কপি',
                'price' => 0.00,
                'service_type' => 'manual',
                'form_fields' => json_encode([
                    ['name' => 'registration_number', 'required' => true, 'label' => 'জন্ম নিবন্ধন নম্বর'],
                    ['name' => 'date_of_registration', 'required' => true, 'label' => 'নিবন্ধনের তারিখ'],
                    ['name' => 'date_of_issuance', 'required' => true, 'label' => 'ইস্যুর তারিখ'],
                    ['name' => 'birth_date', 'required' => true, 'label' => 'জন্ম তারিখ'],
                    ['name' => 'name_bn', 'required' => true, 'label' => 'নাম (বাংলা)'],
                    ['name' => 'name_en', 'required' => true, 'label' => 'Name (English)'],
                    ['name' => 'sex', 'required' => true, 'label' => 'লিঙ্গ'],
                    ['name' => 'father_name_bn', 'required' => true, 'label' => 'পিতার নাম (বাংলা)'],
                    ['name' => 'father_name_en', 'required' => true, 'label' => 'Father (English)'],
                    ['name' => 'mother_name_bn', 'required' => true, 'label' => 'মাতার নাম (বাংলা)'],
                    ['name' => 'mother_name_en', 'required' => true, 'label' => 'Mother (English)'],
                    ['name' => 'district_bn', 'required' => true, 'label' => 'জেলা (বাংলা)'],
                    ['name' => 'district_en', 'required' => true, 'label' => 'District (English)'],
                    ['name' => 'permanent_address_bn', 'required' => true, 'label' => 'স্থায়ী ঠিকানা (বাংলা)'],
                    ['name' => 'permanent_address_en', 'required' => true, 'label' => 'Permanent Address (English)'],
                ], JSON_THROW_ON_ERROR),
                'updated_at' => $now,
            ],
            ['slug' => 'birth-certificate-copy'],
        );
        $b->update(
            '{{%service}}',
            ['deleted_at' => null],
            ['slug' => ['birth-certificate-make', 'birth-certificate-clone']],
        );
    }
}
