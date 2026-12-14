<?php

declare(strict_types=1);

use Yiisoft\Db\Migration\MigrationBuilder;
use Yiisoft\Db\Migration\RevertibleMigrationInterface;

/**
 * Add birth certificate service types (copy and clone).
 *
 * These services allow users to create birth certificate copies or clones
 * with manually entered data. They are stored as regular service entries
 * in the service table with service_type 'birth_certificate_copy' and
 * 'birth_certificate_clone'.
 *
 * The actual form handling and PDF generation is done by the existing
 * BirthCertificatePdfRenderer and ServiceManager infrastructure.
 */
final class M20261215000000_AddBirthCertificateServices implements RevertibleMigrationInterface
{
    public function up(MigrationBuilder $b): void
    {
        $now = date('Y-m-d H:i:s');

        // Insert birth certificate copy service
        $b->createCommand()->insert('{{%service}}', [
            'category_id' => 1,
            'name' => 'জন্ম নিবন্ধন সনদ কপি',
            'slug' => 'birth-certificate-copy',
            'description' => 'জন্ম নিবন্ধন সনদের কপি তৈরি করতে হবে, সকল তথ্য ম্যানুয়ালি ইনপুট করা হয়',
            'icon' => 'copy',
            'badge' => null,
            'service_type' => 'birth_certificate_copy',
            'form_fields' => json_encode([
                ['name' => 'registration_number', 'required' => true, 'label' => 'জন্ম নিবন্ধন নম্বর'],
                ['name' => 'birth_date', 'required' => true, 'label' => 'জন্ম তারিখ'],
                ['name' => 'name_bn', 'required' => true, 'label' => 'নাম (বাংলা)'],
                ['name' => 'name_en', 'required' => true, 'label' => 'Name (English)'],
                ['name' => 'father_name_bn', 'required' => true, 'label' => 'পিতার নাম (বাংলা)'],
                ['name' => 'father_name_en', 'required' => true, 'label' => 'Father (English)'],
                ['name' => 'mother_name_bn', 'required' => true, 'label' => 'মাতার নাম (বাংলা)'],
                ['name' => 'mother_name_en', 'required' => true, 'label' => 'Mother (English)'],
                ['name' => 'district_bn', 'required' => true, 'label' => 'জেলা (বাংলা)'],
                ['name' => 'district_en', 'required' => true, 'label' => 'District (English)'],
                ['name' => 'permanent_address_bn', 'required' => true, 'label' => 'স্থায়ী ঠিকানা (বাংলা)'],
                ['name' => 'permanent_address_en', 'required' => true, 'label' => 'Permanent Address (English)'],
                ['name' => 'price', 'required' => false],
                ['name' => 'sort_order', 'required' => false],
                ['name' => 'status', 'required' => true],
            ], JSON_THROW_ON_ERROR),
            'price' => 0.00,
            'status' => 'active',
            'sort_order' => 100,
            'created_at' => $now,
            'updated_at' => $now,
        ])->execute();

        // Insert birth certificate clone service
        $b->createCommand()->insert('{{%service}}', [
            'category_id' => 1,
            'name' => 'জন্ম নিবন্ধন সনদ ক্লোন',
            'slug' => 'birth-certificate-clone',
            'description' => 'জন্ম নিবন্ধন সনদের cloning duplicate তৈরি করতে হবে, সকল তথ্য ম্যানুয়ালি ইনপুট করা হয়',
            'icon' => 'refresh-cw',
            'badge' => null,
            'service_type' => 'birth_certificate_clone',
            'form_fields' => json_encode([
                ['name' => 'registration_number', 'required' => true, 'label' => 'জন্ম নিবন্ধন নম্বর'],
                ['name' => 'birth_date', 'required' => true, 'label' => 'জন্ম তারিখ'],
                ['name' => 'name_bn', 'required' => true, 'label' => 'নাম (বাংলা)'],
                ['name' => 'name_en', 'required' => true, 'label' => 'Name (English)'],
                ['name' => 'father_name_bn', 'required' => true, 'label' => 'পিতার নাম (বাংলা)'],
                ['name' => 'father_name_en', 'required' => true, 'label' => 'Father (English)'],
                ['name' => 'mother_name_bn', 'required' => true, 'label' => 'মাতার নাম (বাংলা)'],
                ['name' => 'mother_name_en', 'required' => true, 'label' => 'Mother (English)'],
                ['name' => 'district_bn', 'required' => true, 'label' => 'জেলা (বাংলা)'],
                ['name' => 'district_en', 'required' => true, 'label' => 'District (English)'],
                ['name' => 'permanent_address_bn', 'required' => true, 'label' => 'স্থায়ী ঠিকানা (বাংলা)'],
                ['name' => 'permanent_address_en', 'required' => true, 'label' => 'Permanent Address (English)'],
                ['name' => 'price', 'required' => false],
                ['name' => 'sort_order', 'required' => false],
                ['name' => 'status', 'required' => true],
            ], JSON_THROW_ON_ERROR),
            'price' => 0.00,
            'status' => 'active',
            'sort_order' => 101,
            'created_at' => $now,
            'updated_at' => $now,
        ])->execute();
    }

    public function down(MigrationBuilder $b): void
    {
        // Delete services by slug (soft delete)
        $b->createCommand()->update('{{%service}}', ['deleted_at' => date('Y-m-d H:i:s')], ['slug' => 'birth-certificate-copy'])->execute();
        $b->createCommand()->update('{{%service}}', ['deleted_at' => date('Y-m-d H:i:s')], ['slug' => 'birth-certificate-clone'])->execute();
    }
}