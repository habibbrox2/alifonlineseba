<?php

declare(strict_types=1);

use Yiisoft\Db\Migration\MigrationBuilder;
use Yiisoft\Db\Migration\RevertibleMigrationInterface;

/**
 * Add birth certificate copy service (manual entry).
 *
 * This service allows users to create a birth certificate copy with
 * manually entered data. It is stored as a regular service entry with
 * service_type 'manual' (no provider; required fields are configured
 * in form_fields).
 *
 * Note: the existing 'birth-certificate-clone' slug is a seeded mock
 * service (NID-based clone) and is intentionally not modified here.
 *
 * The actual form handling and PDF generation is done by the existing
 * BirthCertificatePdfRenderer and ServiceManager infrastructure.
 */
final class M261216000000_AddBirthCertificateServices implements RevertibleMigrationInterface
{
    public function up(MigrationBuilder $b): void
    {
        $now = date('Y-m-d H:i:s');

        $categoryId = (int) (new \Yiisoft\Db\Query\Query($b->getDb()))
            ->select('id')
            ->from('{{%service_category}}')
            ->where(['slug' => 'birth-registration'])
            ->limit(1)
            ->scalar();

        if ($categoryId <= 0) {
            $categoryId = (int) (new \Yiisoft\Db\Query\Query($b->getDb()))
                ->select('id')
                ->from('{{%service_category}}')
                ->orderBy(['id' => SORT_ASC])
                ->limit(1)
                ->scalar();
        }

        // Fresh DB before seed: categories do not exist yet; seed creates this service.
        if ($categoryId <= 0) {
            return;
        }

        // Insert birth certificate copy service (manual data entry).
        $b->upsert('{{%service}}', [
            'category_id' => $categoryId,
            'name' => 'জন্ম নিবন্ধন সনদ কপি',
            'slug' => 'birth-certificate-copy',
            'description' => 'জন্ম নিবন্ধন সনদের কপি তৈরি করুন। সব তথ্য ম্যানুয়ালি দিয়ে PDF ডাউনলোড করুন।',
            'icon' => 'copy',
            'badge' => null,
            'service_type' => 'manual',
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
            ], JSON_THROW_ON_ERROR),
            'price' => 0.00,
            'status' => 'active',
            'sort_order' => 100,
            'created_at' => $now,
            'updated_at' => $now,
        ]);
    }

    public function down(MigrationBuilder $b): void
    {
        // Soft delete only the row this migration owns.
        $b->update('{{%service}}', ['deleted_at' => date('Y-m-d H:i:s')], ['slug' => 'birth-certificate-copy']);
    }
}
