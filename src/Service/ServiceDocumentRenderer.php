<?php

declare(strict_types=1);

namespace App\Service;

/**
 * A renderer that turns an order's stored answers into the bytes of its
 * deliverable.
 *
 * One implementation per document family, because the NID card and the birth
 * certificate share a lifecycle but nothing else: different templates,
 * different fonts, different inputs. {@see ServiceManager::settleAutoOrders()}
 * dispatches on the provider key and needs only this much common ground.
 */
interface ServiceDocumentRenderer
{
    /**
     * @param array<string, mixed> $values field-keyed answers
     * @param array<string, mixed> $extra template extras
     *
     * @throws \RuntimeException when the document cannot be produced
     */
    public function render(array $values, array $extra = []): string;
}
