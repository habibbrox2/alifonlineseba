<?php

declare(strict_types=1);

use Yiisoft\Db\Migration\MigrationBuilder;
use Yiisoft\Db\Migration\RevertibleMigrationInterface;

/**
 * The BDRIS record behind an issued birth certificate.
 *
 * `service_order.metadata` keeps the order's own input (the UBRN and the date
 * of birth), and the generated PDF is the order's deliverable. What is missing
 * there is the *record*: the names, parents, office and dates the portal
 * returned, plus every field the customer filled in on the certificate form.
 * That is what this table holds, so a user can come back later and download
 * the same certificate without calling BDRIS again.
 *
 * `payload` is JSON rather than a column per field, for the reason
 * `service_submission` documents: the field set belongs to the BDRIS form and
 * to the certificate template, both outside this codebase's migrations, and a
 * column-per-field table would need a migration every time either grows. The
 * four columns beside it are the ones actually queried: the order (1:1), the
 * owner, the printed registration number and the name/birth date the list
 * shows.
 *
 * The foreign keys follow `service_submission`: the order cascade is right
 * because a record is unreachable without the order it was issued for, while
 * the user key is left alone because accounts are soft-deleted and their
 * documents must not vanish in a hard-delete cascade.
 */
final class M261213000000_CreateBirthCertificate implements RevertibleMigrationInterface
{
    /** Same reasoning as M240109: never inherit a latin1 database default. */
    private const CHARSET = 'CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci';

    public function up(MigrationBuilder $b): void
    {
        $b->createTable('{{%birth_certificate}}', [
            'id' => 'pk',
            // UNIQUE below, which is what makes this 1:1 with the order.
            'service_order_id' => 'integer NOT NULL',
            'user_id' => 'integer NOT NULL',
            // The record's natural identity, and what a support question is
            // searched by.
            'registration_number' => 'string(32) NOT NULL',
            'name_bn' => 'string(120) NOT NULL',
            'name_en' => 'string(120) NOT NULL',
            'birth_date' => 'date NOT NULL',
            // Every value printed on (or entered for) the certificate, plus
            // the manual address. See the class docblock.
            'payload' => 'json NOT NULL',
            'created_at' => 'datetime NOT NULL',
            'updated_at' => 'datetime NOT NULL',
        ], self::CHARSET);

        // The 1:1 guarantee, and the join the download list does by order id.
        $b->createIndex(
            '{{%birth_certificate}}',
            'uk_birth_certificate_order',
            ['service_order_id'],
            'UNIQUE',
        );
        // "My certificates", newest first.
        $b->createIndex(
            '{{%birth_certificate}}',
            'ix_birth_certificate_user_created',
            ['user_id', 'created_at'],
        );
        // A support lookup by the number printed on the certificate.
        $b->createIndex(
            '{{%birth_certificate}}',
            'ix_birth_certificate_registration',
            ['registration_number'],
        );

        $b->addForeignKey(
            '{{%birth_certificate}}',
            'fk_birth_certificate_order',
            'service_order_id',
            '{{%service_order}}',
            'id',
            'CASCADE',
            'CASCADE',
        );
        $b->addForeignKey(
            '{{%birth_certificate}}',
            'fk_birth_certificate_user',
            'user_id',
            '{{%user}}',
            'id',
        );
    }

    public function down(MigrationBuilder $b): void
    {
        // The order keeps its metadata and deliverable, so dropping this table
        // loses the parsed record but not the paid order or the file.
        $b->dropTable('{{%birth_certificate}}');
    }
}
