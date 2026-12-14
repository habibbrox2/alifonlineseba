<?php

declare(strict_types=1);

namespace App\Repository;

use Yiisoft\Db\Connection\ConnectionInterface;

/**
 * The BDRIS records this platform has issued certificates from.
 *
 * One row per paid order (UNIQUE `service_order_id`), written once when the
 * certificate is generated. The file itself is the order's deliverable, so
 * nothing here duplicates it: a path column would be a second copy of the
 * truth and would go stale the moment an admin replaced the upload.
 *
 * `payload` is the complete normalised certificate data as JSON. The columns
 * beside it are the ones this product queries by, so a list or a support
 * search never has to decode the blob.
 */
final class BirthCertificateRepository
{
    public function __construct(private readonly ConnectionInterface $db) {}

    /**
     * @param array<string, mixed> $row
     * @return int the record id
     */
    public function create(array $row): int
    {
        $now = date('Y-m-d H:i:s');
        $this->db->createCommand()->insert('{{%birth_certificate}}', [
            'service_order_id' => (int) $row['service_order_id'],
            'user_id' => (int) $row['user_id'],
            'registration_number' => (string) $row['registration_number'],
            'name_bn' => (string) $row['name_bn'],
            'name_en' => (string) $row['name_en'],
            'birth_date' => (string) $row['birth_date'],
            'payload' => json_encode($row['payload'] ?? [], JSON_UNESCAPED_UNICODE),
            'created_at' => $now,
            'updated_at' => $now,
        ])->execute();

        return (int) $this->db->getLastInsertID();
    }

    /**
     * Every certificate this user has issued, newest first, with the order
     * state needed to decide whether the download link is still offered.
     *
     * @return array<int, array<string, mixed>>
     */
    public function forUser(int $userId): array
    {
        return $this->db
            ->createCommand(
                'SELECT bc.*, so.[[reference]], so.[[status]], so.[[deliverable_path]], so.[[deliverable_name]]'
                . ' FROM {{%birth_certificate}} bc'
                . ' JOIN {{%service_order}} so ON so.[[id]] = bc.[[service_order_id]]'
                . ' WHERE bc.[[user_id]] = :user'
                . ' ORDER BY bc.[[id]] DESC',
            )
            ->bindValue(':user', $userId)
            ->queryAll();
    }

    /** One record, only when it belongs to this user. */
    public function findForUser(int $id, int $userId): ?array
    {
        $row = $this->db
            ->createCommand(
                'SELECT * FROM {{%birth_certificate}} WHERE [[id]] = :id AND [[user_id]] = :user LIMIT 1',
            )
            ->bindValues([':id' => $id, ':user' => $userId])
            ->queryOne();

        return $row === false ? null : $row;
    }

    /** The decoded payload of a row, in the same defensive shape as order metadata. */
    public static function payload(array $row): array
    {
        $decoded = json_decode((string) ($row['payload'] ?? ''), true);

        return is_array($decoded) ? $decoded : [];
    }
}
