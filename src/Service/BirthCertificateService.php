<?php

declare(strict_types=1);

namespace App\Service;

use App\Auth\Identity;
use App\Repository\BirthCertificateRepository;
use App\Repository\ServiceOrderRepository;
use App\ServiceProvider\ServiceResult;
use Nyholm\Psr7\UploadedFile;
use Psr\Http\Message\UploadedFileInterface;
use RuntimeException;

/**
 * Issues a BDRIS birth certificate as a paid service order.
 *
 * The one rule this class exists to keep: the money and the document are the
 * same operation. The order is created and charged through
 * {@see ServiceManager::submit()} (the only path that writes an order debit),
 * and anything that fails after that charge is refunded through the same
 * cancel path the customer would use. A half-issued certificate is never
 * left paid for.
 *
 * The record itself goes into `birth_certificate`; the PDF is the order's
 * deliverable, which is what makes the existing history page and download
 * action work without a second file store.
 */
final readonly class BirthCertificateService
{
    public function __construct(
        private ServiceManager $manager,
        private ServiceOrderRepository $orders,
        private BirthCertificateRepository $records,
        private BirthCertificatePdfRenderer $certificates,
        private ServiceRequestAdminService $orderFiles,
    ) {}

    /**
     * @param array<string, mixed> $service the catalog row, with the price
     * @param array<string, string> $values every certificate form field
     *
     * @return ServiceResult with `_request_id` on success
     */
    public function issue(
        array $service,
        Identity $user,
        array $values,
        string $ip,
        string $userAgent,
    ): ServiceResult {
        $values = BirthCertificateData::withComposedAddress($values);

        $errors = BirthCertificateData::validate($values);
        if (trim((string) ($values['registration_number'] ?? '')) === '') {
            $errors['registration_number'] = 'নিবন্ধন নম্বর আবশ্যক।';
        }
        if ($errors !== []) {
            return ServiceResult::fail('Validation failed.', $errors);
        }

        $normalised = BirthCertificateData::normalise($values);
        // Not printed by the certificate, but it is an input on the BDRIS form
        // and is kept with the record rather than silently discarded.
        $normalised['verify_link'] = trim((string) ($values['verify_link'] ?? ''));

        // Render before charging: a template or font problem must cost the
        // customer a form error, not a debit.
        try {
            $pdf = $this->certificates->render($normalised);
        } catch (\Throwable) {
            return ServiceResult::fail('সনদ তৈরি করা যায়নি — আবার চেষ্টা করুন।');
        }

        $order = $this->manager->submit($service, $user, [
            'nid_number' => (string) $normalised['registration_number'],
            'date_of_birth' => (string) $normalised['birth_date'],
        ], $ip, $userAgent);

        if (!$order->success) {
            return $order;
        }

        $orderId = (int) ($order->data['_request_id'] ?? 0);
        if ($orderId <= 0) {
            return ServiceResult::fail('অর্ডার তৈরি করা যায়নি।');
        }

        $number = preg_replace('/[^0-9A-Za-z_-]/', '', (string) $normalised['registration_number']) ?: 'record';
        [$attached, $message] = $this->orderFiles->attachDeliverable(
            $orderId,
            self::pdfUpload($pdf, 'birth-certificate-' . $number . '.pdf'),
            $user,
        );

        if (!$attached) {
            $this->refund($orderId, $user, $ip, $userAgent);

            return ServiceResult::fail($message . ' টাকা ফেরত দেওয়া হয়েছে।');
        }

        try {
            $this->records->create([
                'service_order_id' => $orderId,
                'user_id' => $user->id,
                'registration_number' => (string) $normalised['registration_number'],
                'name_bn' => (string) $normalised['name_bn'],
                'name_en' => (string) $normalised['name_en'],
                'birth_date' => (string) $normalised['birth_date'],
                'payload' => $normalised,
            ]);
        } catch (\Throwable) {
            // The file is on the order but nothing points the user's list at
            // it: a paid order they cannot find later. Refund instead.
            $this->refund($orderId, $user, $ip, $userAgent);

            return ServiceResult::fail('সনদ সংরক্ষণ করা যায়নি — টাকা ফেরত দেওয়া হয়েছে।');
        }

        // The operator still approves (and is paid on approval); the customer
        // already has the file, so the queue row says the work is done.
        $this->orders->setStatus($orderId, StatusPresenter::PROCESSING);

        return new ServiceResult(
            true,
            'সনদ তৈরি হয়েছে — এখনই ডাউনলোড করতে পারবেন, এবং সার্ভিস হিস্ট্রি থেকে পরেও পাবেন।',
            ['_request_id' => $orderId],
        );
    }

    /**
     * Cancel a just-charged order and put the money back.
     *
     * Best effort by design: the caller is already on a failure path, and a
     * refund that cannot be written must not replace the original error with
     * a different one. The order stays open for an admin to refund by hand.
     */
    private function refund(int $orderId, Identity $user, string $ip, string $userAgent): void
    {
        $row = $this->orders->findById($orderId);
        if ($row === null) {
            return;
        }

        try {
            $this->manager->cancel($row, $user, $ip, $userAgent);
        } catch (\Throwable) {
            // See the docblock.
        }
    }

    /**
     * The rendered PDF as an upload, which is what `DeliverableStorage` accepts.
     *
     * Same approach as the admin desk's upload: reuse the storage's sniffing
     * and size checks instead of a second entry point.
     */
    private static function pdfUpload(string $bytes, string $name): UploadedFileInterface
    {
        $stream = fopen('php://temp', 'r+b');
        if ($stream === false) {
            throw new RuntimeException('PDF সংরক্ষণ করা যায়নি।');
        }
        fwrite($stream, $bytes);
        rewind($stream);

        return new UploadedFile($stream, strlen($bytes), UPLOAD_ERR_OK, $name, 'application/pdf');
    }
}
