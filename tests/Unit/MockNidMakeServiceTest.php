<?php

declare(strict_types=1);

namespace App\Tests\Unit;

use App\ServiceProvider\MockNidMakeService;
use Codeception\Test\Unit;

use function PHPUnit\Framework\assertFalse;
use function PHPUnit\Framework\assertSame;
use function PHPUnit\Framework\assertTrue;

/**
 * The pin, photo and signature help texts promise the order runs without
 * them ("খালি রাখলেও চলবে", "ছবি না দিলেও অর্ডার চলবে"), and execute()
 * already substitutes "—" for a missing value. The fields therefore must
 * not be flagged required: the browser (required attribute) and
 * ServiceManager (presence check) both enforce that flag, and either one
 * alone would veto the photo-less order the help text allows.
 */
final class MockNidMakeServiceTest extends Unit
{
    public function testPinPhotoAndSignatureAreOptionalFields(): void
    {
        $byName = [];
        foreach ((new MockNidMakeService())->fields() as $field) {
            $byName[$field->name] = $field;
        }

        assertFalse($byName['pin']->required);
        assertFalse($byName['photo']->required);
        assertFalse($byName['signature']->required);
        // The rest of the form stays required as before.
        assertTrue($byName['nid_number']->required);
        assertTrue($byName['name_bangla']->required);
    }

    public function testExecuteSucceedsWithoutPinPhotoOrSignature(): void
    {
        $result = (new MockNidMakeService())->execute([
            'nid_number' => '1234567890',
            'date_of_birth' => '1990-01-01',
            'issue_date' => '2026-01-01',
        ]);

        assertTrue($result->success);
        assertSame('—', $result->data['pin'] ?? null);
        assertSame('—', $result->data['photo'] ?? null);
        assertSame('—', $result->data['signature'] ?? null);
    }

    public function testExecuteStillValidatesAPresentPin(): void
    {
        $result = (new MockNidMakeService())->execute([
            'nid_number' => '1234567890',
            'pin' => '123',
            'date_of_birth' => '1990-01-01',
            'issue_date' => '2026-01-01',
        ]);

        assertFalse($result->success);
        assertSame('PIN must be exactly 17 digits.', $result->errors['pin'] ?? null);
    }
}
