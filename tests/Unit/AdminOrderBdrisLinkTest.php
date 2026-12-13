<?php

declare(strict_types=1);

namespace App\Tests\Unit;

use App\Service\StatusPresenter;
use App\Web\Admin\AdminOrderAction;

use function PHPUnit\Framework\assertFalse;
use function PHPUnit\Framework\assertNull;
use function PHPUnit\Framework\assertSame;
use function PHPUnit\Framework\assertTrue;

/**
 * The order desk's link into the BDRIS lookup.
 *
 * It carries the customer's own answers across so the operator never retypes a
 * 17-digit UBRN, and it must not appear on orders that are not birth services
 * — a NID order has no birth record behind it.
 */
final class AdminOrderBdrisLinkTest extends \Codeception\Test\Unit
{
    public function testABirthOrderCarriesItsAnswersIntoTheLookup(): void
    {
        $link = AdminOrderAction::bdrisLink(
            ['id' => 42],
            ['input' => ['nid_number' => '2000-261147-11272-04', 'date_of_birth' => '2001-10-23']],
            ['slug' => 'birth-certificate-clone'],
        );

        parse_str((string) parse_url((string) $link, PHP_URL_QUERY), $query);

        assertSame('42', $query['order']);
        assertSame('20002611471127204', $query['ubrn'], 'Non-digits are stripped: the portal takes a plain 17-digit number.');
        assertSame('2001-10-23', $query['birthdate']);
    }

    public function testANonBirthServiceGetsNoLink(): void
    {
        assertNull(AdminOrderAction::bdrisLink(['id' => 1], [], ['slug' => 'nid-copy']));
        assertNull(AdminOrderAction::bdrisLink(['id' => 1], [], null));
    }

    public function testAnOrderWithoutAnswersStillLinksWithJustTheOrder(): void
    {
        $link = AdminOrderAction::bdrisLink(
            ['id' => 7],
            ['input' => []],
            ['slug' => 'birth-certificate-clone'],
        );

        parse_str((string) parse_url((string) $link, PHP_URL_QUERY), $query);

        assertSame(['order' => '7'], $query);
    }

    public function testTheReadySummaryNeedsAStartedOrderAFileAndADecision(): void
    {
        $ready = ['status' => StatusPresenter::PROCESSING, 'deliverable_path' => 'order-1/file.pdf'];

        assertTrue(AdminOrderAction::readySummary($ready, true));
        assertFalse(AdminOrderAction::readySummary($ready, false), 'Another admin’s order is not yours to finish.');
        assertFalse(
            AdminOrderAction::readySummary(['status' => StatusPresenter::PENDING, 'deliverable_path' => 'order-1/file.pdf'], true),
            'Nothing has been started yet.',
        );
        assertFalse(
            AdminOrderAction::readySummary(['status' => StatusPresenter::PROCESSING, 'deliverable_path' => null], true),
            'No file means the customer has nothing to receive.',
        );
    }
}
