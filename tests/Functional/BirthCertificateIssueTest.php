<?php

declare(strict_types=1);

namespace App\Tests\Functional;

use App\Auth\Identity;
use App\Repository\ActivityLogRepository;
use App\Repository\BirthCertificateRepository;
use App\Repository\NotificationRepository;
use App\Repository\ServiceOrderRepository;
use App\Repository\ServiceRepository;
use App\Repository\SettingsRepository;
use App\Repository\UserRepository;
use App\Service\BirthCertificatePdfRenderer;
use App\Service\BirthCertificateService;
use App\Service\DeliverableStorage;
use App\Service\OrderWindowService;
use App\Service\ServiceManager;
use App\Service\ServiceRequestAdminService;
use App\Service\StatusPresenter;
use App\Tests\Support\TestGraph;
use Codeception\Test\Unit;
use Twig\Environment as TwigEnvironment;
use Yiisoft\Db\Connection\ConnectionInterface;
use Yiisoft\Di\Container;
use Yiisoft\Di\ContainerConfig;

use function PHPUnit\Framework\assertCount;
use function PHPUnit\Framework\assertFalse;
use function PHPUnit\Framework\assertNotNull;
use function PHPUnit\Framework\assertSame;
use function PHPUnit\Framework\assertStringStartsWith;
use function PHPUnit\Framework\assertTrue;

/**
 * Issuing a birth certificate: one charge, one stored record, one PDF.
 *
 * The interesting failure is not "it throws" but "it charged and then lost the
 * document", so the assertions are on the money, the record and the file
 * together. A rejected form is checked just as carefully from the other side:
 * no order, no debit.
 */
final class BirthCertificateIssueTest extends Unit
{
    private ConnectionInterface $db;
    private ServiceRepository $services;
    private ServiceOrderRepository $orders;
    private UserRepository $users;
    private DeliverableStorage $deliverables;
    private BirthCertificateRepository $records;
    private BirthCertificateService $certificates;

    /** @var int[] */
    private array $serviceIds = [];
    /** @var int[] */
    private array $userIds = [];
    private string $deliverablePath = '';
    private int $categoryId = 0;
    private int $userId = 0;

    protected function _before(): void
    {
        $container = new Container(ContainerConfig::create()->withDefinitions(
            array_merge(
                require codecept_root_dir() . 'config/common/di/db.php',
                require codecept_root_dir() . 'config/common/di/twig.php',
            ),
        ));
        $this->db = $container->get(ConnectionInterface::class);

        $this->services = new ServiceRepository($this->db);
        $this->orders = new ServiceOrderRepository($this->db);
        $this->users = new UserRepository($this->db);
        $this->records = new BirthCertificateRepository($this->db);

        $suffix = bin2hex(random_bytes(6));
        $this->deliverablePath = sys_get_temp_dir() . '/birth-issue-out-' . $suffix;
        mkdir($this->deliverablePath, 0o750, true);
        $this->deliverables = new DeliverableStorage($this->deliverablePath);

        $twig = $container->get(TwigEnvironment::class);
        $renderer = new BirthCertificatePdfRenderer($twig);

        $ledger = TestGraph::ledger($this->db, $this->users);
        $notify = TestGraph::notify($this->db, $this->users, new SettingsRepository($this->db));
        $logs = new ActivityLogRepository($this->db);

        $manager = new ServiceManager(
            $this->services,
            $this->orders,
            $ledger,
            $this->users,
            $logs,
            new NotificationRepository($this->db),
            $notify,
            OrderWindowService::alwaysOpen(),
            deliverables: $this->deliverables,
            birthCertificates: $renderer,
        );

        $this->certificates = new BirthCertificateService(
            $manager,
            $this->orders,
            $this->records,
            $renderer,
            new ServiceRequestAdminService(
                $this->orders,
                $ledger,
                $this->users,
                $this->deliverables,
                $notify,
                $logs,
            ),
        );

        $this->categoryId = (int) $this->db
            ->createCommand('SELECT [[id]] FROM {{%service_category}} ORDER BY [[id]] ASC LIMIT 1')
            ->queryScalar();

        $this->userId = $this->users->create([
            'username' => 'birthissue_' . bin2hex(random_bytes(4)),
            'phone' => '8' . bin2hex(random_bytes(5)),
            'email' => 'birthissue_' . bin2hex(random_bytes(4)) . '@example.test',
            'password_hash' => password_hash('Str0ng!pass', PASSWORD_DEFAULT),
            'status' => 'active',
            'role' => 'user',
            'balance' => 100,
        ]);
        $this->userIds[] = $this->userId;

        // The first search is free by default; this test is about the charge, so
        // it starts with that freebie already spent.
        $this->db->createCommand()
            ->update('{{%user}}', ['free_searches' => 0], ['id' => $this->userId])
            ->execute();
    }

    protected function _after(): void
    {
        foreach ($this->serviceIds as $id) {
            TestGraph::purgeServiceOrders($this->db, $id);
            $this->db->createCommand()->delete('{{%service}}', ['id' => $id])->execute();
        }
        foreach ($this->userIds as $id) {
            $this->db->createCommand(
                'DELETE t FROM {{%transaction}} t'
                . ' JOIN {{%service_order}} o ON o.[[id]] = t.[[service_order_id]]'
                . ' WHERE o.[[user_id]] = :id',
            )->bindValue(':id', $id)->execute();
            $this->db->createCommand(
                'DELETE FROM {{%notification_delivery}} WHERE [[queue_id]] IN'
                . ' (SELECT [[id]] FROM {{%notification_queue}} WHERE [[user_id]] = :id)',
            )->bindValue(':id', $id)->execute();
            $this->db->createCommand()->delete('{{%notification_queue}}', ['user_id' => $id])->execute();
            TestGraph::purgeUser($this->db, $id);
            $this->db->createCommand()->delete('{{%notification}}', ['user_id' => $id])->execute();
            $this->db->createCommand()->delete('{{%user}}', ['id' => $id])->execute();
        }

        $this->rmTree($this->deliverablePath);
        $this->db->close();
    }

    public function testIssuingChargesOnceAndKeepsTheRecordAndThePdf(): void
    {
        $service = $this->makeService();

        $result = $this->certificates->issue(
            $service,
            $this->identity(),
            $this->values(),
            '127.0.0.1',
            'phpunit',
        );

        assertTrue($result->success, $result->message . ' ' . json_encode($result->errors, JSON_UNESCAPED_UNICODE));
        $orderId = (int) $result->data['_request_id'];

        $row = $this->orders->findById($orderId);
        assertNotNull($row);
        assertSame(StatusPresenter::PROCESSING, (string) $row['status'], 'The work is done; only approval is left.');
        assertNotNull($row['deliverable_path'], 'The PDF has to be the order deliverable or the user cannot download it.');
        assertSame('application/pdf', (string) $row['deliverable_mime']);

        $absolute = $this->deliverables->absolutePath($row['deliverable_path']);
        assertNotNull($absolute);
        assertStringStartsWith('%PDF-', (string) file_get_contents($absolute));

        assertSame(85.0, (float) $this->users->findById($this->userId)['balance'], 'One charge of the catalog price.');

        $records = $this->records->forUser($this->userId);
        assertCount(1, $records);
        assertSame('20012611471127204', $records[0]['registration_number']);
        $payload = BirthCertificateRepository::payload($records[0]);
        assertSame('মিরপুর, ঢাকা', $payload['permanent_address_bn']);
        assertSame('Mirpur, Dhaka', $payload['permanent_address_en']);
    }

    public function testARejectedFormChargesNothing(): void
    {
        $service = $this->makeService();
        $ordersBefore = (int) $this->db->createCommand('SELECT COUNT(*) FROM {{%service_order}}')->queryScalar();

        $values = $this->values();
        // withComposedAddress refills the address from the structured
        // parts, so they must be blank too for the field to stay missing.
        $values['permanent_address_bn'] = '';
        $values['district_bn'] = '';
        $values['district_en'] = '';

        $result = $this->certificates->issue($service, $this->identity(), $values, '127.0.0.1', 'phpunit');

        assertFalse($result->success);
        assertTrue(isset($result->errors['permanent_address_bn']), 'The missing field is named.');
        assertSame(100.0, (float) $this->users->findById($this->userId)['balance'], 'A rejected form must not debit.');
        assertSame(
            $ordersBefore,
            (int) $this->db->createCommand('SELECT COUNT(*) FROM {{%service_order}}')->queryScalar(),
            'And must not leave an order behind.',
        );
    }

    private function makeService(): array
    {
        $id = $this->services->createService([
            'category_id' => $this->categoryId,
            'name' => 'Birth Certificate Issue Probe ' . bin2hex(random_bytes(3)),
            'slug' => 'birth-certificate-clone-probe-' . bin2hex(random_bytes(4)),
            'description' => 'Disposable birth certificate fixture',
            'service_type' => 'mock',
            'price' => 15,
            'sort_order' => 998,
        ]);
        $this->serviceIds[] = $id;

        return (array) $this->services->findServiceById($id);
    }

    private function identity(): Identity
    {
        return Identity::fromRow((array) $this->users->findById($this->userId));
    }

    /** @return array<string, string> */
    private function values(): array
    {
        return [
            'registration_number' => '20012611471127204',
            'date_of_registration' => '2001-10-24',
            'date_of_issuance' => '2001-11-01',
            'name_bn' => 'মোছাঃ সুমাইয়া আক্তার',
            'name_en' => 'Sumaiya Akter',
            'sex' => 'নারী',
            'birth_date' => '2001-10-23',
            'father_name_bn' => 'মোঃ আব্দুল করিম',
            'father_name_en' => 'Abdul Karim',
            'father_nationality_bn' => 'বাংলাদেশী',
            'father_nationality_en' => 'Bangladeshi',
            'mother_name_bn' => 'মোছাঃ রহিমা বেগম',
            'mother_name_en' => 'Rahima Begum',
            'mother_nationality_bn' => 'বাংলাদেশী',
            'mother_nationality_en' => 'Bangladeshi',
            'office_name_bn' => 'ইউনিয়ন পরিষদ',
            'office_name_en' => 'Union Parishad',
            'union_office_bn' => 'বিরুলিয়া',
            'union_office_en' => 'Birulia',
            'upazila_office_bn' => 'সাভার',
            'upazila_office_en' => 'Savar',
            'district_office_bn' => 'ঢাকা',
            'district_office_en' => 'Dhaka',
            'permanent_address_bn' => 'মিরপুর, ঢাকা',
            'permanent_address_en' => 'Mirpur, Dhaka',
            'country_bn' => 'বাংলাদেশ',
            'country_en' => 'Bangladesh',
            'district_bn' => 'ঢাকা',
            'district_en' => 'Dhaka',
            'verify_key' => 'DEMOKEY1234',
            'verify_link' => '',
        ];
    }

    private function rmTree(string $path): void
    {
        if (!is_dir($path)) {
            return;
        }
        foreach (scandir($path) ?: [] as $entry) {
            if ($entry === '.' || $entry === '..') {
                continue;
            }
            $child = $path . '/' . $entry;
            is_dir($child) ? $this->rmTree($child) : @unlink($child);
        }
        @rmdir($path);
    }
}
