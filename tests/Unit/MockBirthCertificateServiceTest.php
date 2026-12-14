<?php

declare(strict_types=1);

namespace App\Tests\Unit;

use App\ServiceProvider\MockBirthCertificateService;
use App\ServiceProvider\ServiceField;

use function PHPUnit\Framework\assertCount;
use function PHPUnit\Framework\assertFalse;
use function PHPUnit\Framework\assertMatchesRegularExpression;
use function PHPUnit\Framework\assertSame;
use function PHPUnit\Framework\assertTrue;

/**
 * The birth certificate generator: a document assembled from the customer's
 * own answers, so it generates itself and never queues for an operator.
 */
final class MockBirthCertificateServiceTest extends \Codeception\Test\Unit
{
    private MockBirthCertificateService $provider;

    protected function _before(): void
    {
        $this->provider = new MockBirthCertificateService();
    }

    public function testKeyAndNameIdentifyTheProvider(): void
    {
        assertSame('mock-birth-certificate', $this->provider->key());
        assertSame('জন্ম নিবন্ধন সনদ (ডেমো)', $this->provider->name());
    }

    public function testItBuildsItsOwnOutput(): void
    {
        assertTrue($this->provider->autoGenerate());
    }

    public function testFieldsCoverTheCertificateWithoutDuplicates(): void
    {
        $fields = $this->provider->fields();
        $names = array_map(static fn (ServiceField $field): string => $field->name, $fields);

        assertCount(count($names), array_flip($names), 'A duplicate field name would post one answer twice.');
        assertTrue(in_array('name_bn', $names, true));
        assertTrue(in_array('birth_date', $names, true));
        assertTrue(in_array('registration_number', $names, true));

        foreach ($fields as $field) {
            assertTrue(ServiceField::isValidName($field->name), $field->name);
        }

        $byName = [];
        foreach ($fields as $field) {
            $byName[$field->name] = $field;
        }
        assertTrue($byName['birth_date']->type === 'date');
        assertTrue($byName['registration_number']->required);
        assertTrue($byName['date_of_issuance']->required);
    }

    public function testAValidSubmissionReturnsThePrintableValues(): void
    {
        $result = $this->provider->execute($this->answers());

        assertTrue($result->success);
        assertSame([], $result->errors);
        assertTrue((bool) ($result->data['_demo'] ?? false));
        assertSame('মোছাঃ সুমাইয়া আক্তার', $result->data['name_bn']);
        assertSame('Twenty Third of October Two Thousand One', $result->data['birth_date_words_en']);
        assertMatchesRegularExpression('/^\d{17}$/', (string) $result->data['registration_number']);
    }

    public function testAnImpossibleBirthDateIsRefused(): void
    {
        $result = $this->provider->execute(['birth_date' => '31-02-2020'] + $this->answers());

        assertFalse($result->success);
        assertSame(['birth_date'], array_keys($result->errors));
    }

    public function testMissingRequiredAnswersAreRefused(): void
    {
        $result = $this->provider->execute(['name_bn' => 'ক']);

        assertFalse($result->success);
        assertTrue(isset($result->errors['name_en']));
        assertTrue(isset($result->errors['birth_date']));
    }

    /** @return array<string, string> */
    private function answers(): array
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
            'mother_name_bn' => 'মোছাঃ রহিমা বেগম',
            'mother_name_en' => 'Rahima Begum',
            'district_bn' => 'ঢাকা',
            'district_en' => 'Dhaka',
            'permanent_address_bn' => 'মিরপুর, ঢাকা',
            'permanent_address_en' => 'Mirpur, Dhaka',
        ];
    }
}
