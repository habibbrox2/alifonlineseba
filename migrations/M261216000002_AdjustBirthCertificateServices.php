<?php

declare(strict_types=1);

use Yiisoft\Db\Migration\MigrationBuilder;
use Yiisoft\Db\Migration\RevertibleMigrationInterface;

/**
 * Keep only two birth-certificate services:
 * - birth-certificate (renamed from seeded mock birth-certificate-clone)
 * - birth-certificate-copy (manual form-entry)
 *
 * The separate manual clone (birth-certificate-manual-clone) is soft-deleted.
 */
final class M261216000002_AdjustBirthCertificateServices implements RevertibleMigrationInterface
{
    public function up(MigrationBuilder $b): void
    {
        $now = date('Y-m-d H:i:s');

        // Soft-delete the extra manual clone service (if present).
        $b->update(
            '{{%service}}',
            ['deleted_at' => $now, 'status' => 'inactive', 'updated_at' => $now],
            ['slug' => 'birth-certificate-manual-clone'],
        );

        // Rename the seeded mock clone slug to birth-certificate (idempotent).
        $db = $b->getDb();
        $exists = (int) (new \Yiisoft\Db\Query\Query($db))
            ->from('{{%service}}')
            ->where(['slug' => 'birth-certificate'])
            ->count();
        if ($exists === 0) {
            $b->update(
                '{{%service}}',
                ['slug' => 'birth-certificate', 'name' => 'জন্মনিবন্ধন প্রতিলিপি', 'updated_at' => $now],
                ['slug' => 'birth-certificate-clone'],
            );
        } else {
            $b->update(
                '{{%service}}',
                ['name' => 'জন্মনিবন্ধন প্রতিলিপি', 'updated_at' => $now],
                ['slug' => 'birth-certificate'],
            );
        }
    }

    public function down(MigrationBuilder $b): void
    {
        $now = date('Y-m-d H:i:s');

        // Restore previous slug only when the target does not already exist.
        $db = $b->getDb();
        $cloneExists = (int) (new \Yiisoft\Db\Query\Query($db))
            ->from('{{%service}}')
            ->where(['slug' => 'birth-certificate-clone'])
            ->count();
        if ($cloneExists === 0) {
            $b->update(
                '{{%service}}',
                ['slug' => 'birth-certificate-clone', 'updated_at' => $now],
                ['slug' => 'birth-certificate'],
            );
        }

        // Unhide the manual clone row (best-effort).
        $b->update(
            '{{%service}}',
            ['deleted_at' => null, 'status' => 'active', 'updated_at' => $now],
            ['slug' => 'birth-certificate-manual-clone'],
        );
    }
}
