<?php

declare(strict_types=1);

use Yiisoft\Db\Migration\MigrationBuilder;
use Yiisoft\Db\Migration\RevertibleMigrationInterface;

/**
 * The nid-make form's pin, photo and signature fields are optional: their
 * help text has always said so ("খালি রাখলেও চলবে", "ছবি না দিলেও অর্ডার
 * চলবে") and the provider's execute() already treats a missing value as
 * "—", but the fields were flagged required, so both the browser and
 * ServiceManager refused a photo-less demo order.
 *
 * The provider defaults now carry required=false. This migration flips the
 * same three flags in any stored `form_fields` config for the service,
 * because fieldsFor() re-flags provider fields from the stored list when
 * one exists — without it a previously saved config would keep the old
 * required=true on deployments that have one. A null config (provider
 * defaults apply) is left alone.
 */
final class M261218000000_MakeNidMakeOptionalFieldsOptional implements RevertibleMigrationInterface
{
    /** @var string[] */
    private const OPTIONAL_FIELDS = ['pin', 'photo', 'signature'];

    public function up(MigrationBuilder $b): void
    {
        $this->setRequired($b, false);
    }

    public function down(MigrationBuilder $b): void
    {
        $this->setRequired($b, true);
    }

    private function setRequired(MigrationBuilder $b, bool $required): void
    {
        $db = $b->getDb();
        $row = $db->createCommand(
            'SELECT [[id]], [[form_fields]] FROM {{%service}} WHERE [[slug]] = :slug LIMIT 1'
        )->bindValue(':slug', 'nid-make')->queryOne();

        if ($row === false) {
            return;
        }

        $raw = $row['form_fields'] ?? null;
        if ($raw === null || $raw === '') {
            return;
        }

        $entries = is_string($raw) ? json_decode($raw, true) : $raw;
        if (!is_array($entries)) {
            return;
        }

        $changed = false;
        foreach ($entries as $index => $entry) {
            if (!is_array($entry) || !in_array((string) ($entry['name'] ?? ''), self::OPTIONAL_FIELDS, true)) {
                continue;
            }
            if (($entry['required'] ?? null) !== $required) {
                $entry['required'] = $required;
                $entries[$index] = $entry;
                $changed = true;
            }
        }

        if (!$changed) {
            return;
        }

        $b->update(
            '{{%service}}',
            [
                'form_fields' => json_encode($entries, JSON_UNESCAPED_UNICODE | JSON_THROW_ON_ERROR),
                'updated_at' => date('Y-m-d H:i:s'),
            ],
            ['id' => (int) $row['id']],
        );
    }
}
