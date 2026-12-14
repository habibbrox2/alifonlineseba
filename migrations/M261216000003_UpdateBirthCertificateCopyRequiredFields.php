<?php

declare(strict_types=1);

use Yiisoft\Db\Migration\MigrationBuilder;
use Yiisoft\Db\Migration\RevertibleMigrationInterface;

/**
 * Make manual birth-certificate-copy form fields match required inputs.
 */
final class M261216000003_UpdateBirthCertificateCopyRequiredFields implements RevertibleMigrationInterface
{
    public function up(MigrationBuilder $b): void
    {
        $now = date('Y-m-d H:i:s');
        $b->update('{{%service}}', [
            'form_fields' => '[{"name":"registration_number","required":true,"label":"জন্ম নিবন্ধন নম্বর"},{"name":"date_of_registration","required":true,"label":"নিবন্ধনের তারিখ"},{"name":"date_of_issuance","required":true,"label":"ইস্যুর তারিখ"},{"name":"birth_date","required":true,"label":"জন্ম তারিখ"},{"name":"name_bn","required":true,"label":"নাম (বাংলা)"},{"name":"name_en","required":true,"label":"Name (English)"},{"name":"sex","required":true,"label":"লিঙ্গ"},{"name":"father_name_bn","required":true,"label":"পিতার নাম (বাংলা)"},{"name":"father_name_en","required":true,"label":"Father (English)"},{"name":"mother_name_bn","required":true,"label":"মাতার নাম (বাংলা)"},{"name":"mother_name_en","required":true,"label":"Mother (English)"},{"name":"district_bn","required":true,"label":"জেলা (বাংলা)"},{"name":"district_en","required":true,"label":"District (English)"},{"name":"permanent_address_bn","required":true,"label":"স্থায়ী ঠিকানা (বাংলা)"},{"name":"permanent_address_en","required":true,"label":"Permanent Address (English)"}]',
            'updated_at' => $now,
        ], ['slug' => 'birth-certificate-copy']);
    }

    public function down(MigrationBuilder $b): void
    {
        // No-op: previous field set is superseded by required-field policy.
    }
}
