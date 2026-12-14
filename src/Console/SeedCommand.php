<?php

declare(strict_types=1);

namespace App\Console;

use App\Repository\ServiceRepository;
use App\Repository\UserRepository;
use Symfony\Component\Console\Attribute\AsCommand;
use Symfony\Component\Console\Command\Command;
use Symfony\Component\Console\Input\InputInterface;
use Symfony\Component\Console\Output\OutputInterface;
use Symfony\Component\Console\Style\SymfonyStyle;
use Yiisoft\Db\Connection\ConnectionInterface;

#[AsCommand('app:seed', 'Seeds sample categories, services and users.')]
final class SeedCommand extends Command
{
    /**
     * Categories from the first placeholder seed pass, superseded by the
     * 11-category taxonomy above. They are deactivated rather than deleted so
     * services and transactions that still point at them keep their FKs.
     *
     * A named list, not "whatever is not in the taxonomy": a category an admin
     * added by hand must never be retired by a re-run of the seed.
     *
     * @var list<string>
     */
    private const LEGACY_CATEGORY_SLUGS = [
        'nid-services',
        'voter-services',
        'tax-tin',
        'certificate-services',
        'digital-services',
    ];

    /**
     * Variants per slug: options the order page shows as a selector with
     * per-variant prices ("original vs smart card copy" parity).
     *
     * @var array<string, array<int, array{label: string, price: float}>>
     */
    private const SEED_VARIANTS = [
        'official-server-copy' => [
            ['label' => 'αªàαª░αª┐αª£αª┐αª¿αª╛αª▓ αªòαª¬αª┐ (PDF)', 'price' => 45],
            ['label' => 'αª╕αºìαª«αª╛αª░αºìαªƒ αªòαª╛αª░αºìαªí αªòαª¬αª┐ (Hi-Res)', 'price' => 60],
        ],
        'signature-smartcard-pdf' => [
            ['label' => 'αª╕αª┐αªùαª¿αºçαªÜαª╛αª░ αªòαª¬αª┐', 'price' => 280],
            ['label' => 'αª╕αºìαª«αª╛αª░αºìαªƒ αªòαª╛αª░αºìαªí PDF (αª½αºìαª░αª¿αºìαªƒ-αª¼αºìαª»αª╛αªò)', 'price' => 350],
        ],
        'nid-copy' => [
            ['label' => 'αª╕αª╛αªºαª╛αª░αªú αªòαª¬αª┐', 'price' => 280],
            ['label' => 'αªòαª╛αª▓αª╛αª░ αª╣αª╛αªç-αª░αºçαª£αºüαª▓αª┐αªëαª╢αª¿ αªòαª¬αª┐', 'price' => 340],
        ],
        'teletalk-payment' => [
            ['label' => 'αªåαª¼αºçαªªαª¿ αª½αª┐ αº│αººαºªαºª', 'price' => 100],
            ['label' => 'αªåαª¼αºçαªªαª¿ αª½αª┐ αº│αº¿αºªαºª', 'price' => 200],
            ['label' => 'αªåαª¼αºçαªªαª¿ αª½αª┐ αº│αº⌐αºªαºª', 'price' => 300],
            ['label' => 'αªåαª¼αºçαªªαª¿ αª½αª┐ αº│αº¬αºªαºª', 'price' => 400],
            ['label' => 'αªåαª¼αºçαªªαª¿ αª½αª┐ αº│αº½αºªαºª', 'price' => 500],
        ],
    ];

    /**
     * Ordering rules shared by the file/font services: they take no personal
     * data, so what the operator needs from the customer is only *which* file.
     */
    private const RULES_DIGITAL_FILE = "αªòαºïαª¿ αª½αª╛αªçαª▓ αª¼αª╛ αª½αª¿αºìαªƒ αª¬αºìαª»αª╛αªò αªªαª░αªòαª╛αª░ αªñαª╛ αªàαª░αºìαªíαª╛αª░ αª½αª░αª«αºç αª▓αª┐αªûαºüαª¿ ΓÇö αªíαºçαª▓αª┐αª¡αª╛αª░αª┐ αª╣αª¼αºç αªàαª░αºìαªíαª╛αª░αºçαª░ αª½αª▓αª╛αª½αª▓αºç αª╕αªéαª»αºüαªòαºìαªñ αª½αª╛αªçαª▓αºçαÑñ\nαªàαª░αºìαªíαª╛αª░ αªªαºçαªôαª»αª╝αª╛αª░ αª¬αª░ αª½αª╛αªçαª▓ αª¬αª╛αªáαª╛αª¿αºïαª░ αªåαªùαºç αªàαª¬αª╛αª░αºçαªƒαª░ αª«αºïαª¼αª╛αªçαª▓αºç αª»αºïαªùαª╛αª»αºïαªù αªòαª░αªñαºç αª¬αª╛αª░αºçαª¿αÑñ\nαªíαºçαª«αºï αª╕αª╛αª░αºìαª¡αª┐αª╕: αªòαºïαª¿αºï αª¼αª╛αª╕αºìαªñαª¼ αª½αª╛αªçαª▓ αª¼αª╛ αª¬αºçαª«αºçαª¿αºìαªƒ αª¼αª┐αª¿αª┐αª«αª»αª╝ αª╣αª»αª╝ αª¿αª╛αÑñ";

    /** The converter is free, so its rules have to say so before the customer orders. */
    private const RULES_CONVERTER = "αª░αºéαª¬αª╛αª¿αºìαªñαª░αºçαª░ αªªαª┐αªò αª▓αª┐αªûαºüαª¿ ΓÇö Sutonny ΓåÆ Unicode αªàαªÑαª¼αª╛ Unicode ΓåÆ Sutonny; αª¿αª╛ αªªαª┐αª▓αºç Sutonny ΓåÆ Unicode αªºαª░αª╛ αª╣αª»αª╝αÑñ\nαª»αºç αª▓αºçαªûαª╛ αªªαª░αªòαª╛αª░ αª╕αºçαªƒαª┐ αª¬αºüαª░αºïαªƒαª╛αªç αªÅαªòαª¼αª╛αª░αºç αªªαª┐αª¿ ΓÇö αªÅαªòαªƒαª┐ αªàαª░αºìαªíαª╛αª░αºç αªÅαªòαªƒαª┐ αª▓αºçαªûαª╛αÑñ\nαªÅαªç αª╕αºçαª¼αª╛ αª╕αª«αºìαª¬αºéαª░αºìαªú αª½αºìαª░αª┐ ΓÇö αª¼αºìαª»αª╛αª▓αºçαª¿αºìαª╕ αªÑαºçαªòαºç αªòαºïαª¿αºï αªƒαª╛αªòαª╛ αªòαª╛αªƒαª╛ αª╣αª»αª╝ αª¿αª╛αÑñ\nαªíαºçαª«αºï αª╕αª╛αª░αºìαª¡αª┐αª╕: αª░αºéαª¬αª╛αª¿αºìαªñαª░ αªàαª¬αª╛αª░αºçαªƒαª░ αª╕αª«αºìαª¬αª¿αºìαª¿ αªòαª░αª¼αºçαª¿ αªÅαª¼αªé αª½αª▓αª╛αª½αª▓ αªíαºçαª«αºï αª╣αª┐αª╕αºçαª¼αºç αªíαºçαª▓αª┐αª¡αª╛αª░αª┐ αª╣αª¼αºçαÑñ";

    /**
     * Trade licence and certificate orders carry the same identity facts, so
     * one rule block serves all four local-government services.
     */
    private const RULES_LOCAL_GOV = "αªåαª¼αºçαªªαª¿αªòαª╛αª░αºÇαª░ αª¬αºéαª░αºìαªú αª¿αª╛αª«, αª╕αªáαª┐αªò αªÅαª¿αªåαªçαªíαª┐/αª£αª¿αºìαª«αª¿αª┐αª¼αª¿αºìαªºαª¿ αª¿αª«αºìαª¼αª░ αªô αªÜαª▓αª«αª╛αª¿ αª«αºïαª¼αª╛αªçαª▓ αª¿αª«αºìαª¼αª░ αªªαª┐αª¿ ΓÇö αª¡αºüαª▓ αªñαªÑαºìαª»αºçαª░ αª£αª¿αºìαª» αªƒαª╛αªòαª╛ αª½αºçαª░αªñαª»αºïαªùαºìαª» αª¿αª»αª╝αÑñ\nαª¬αºìαª░αªñαª┐αª╖αºìαªáαª╛αª¿αºçαª░ αª¿αª╛αª« αªô αª¼αºìαª»αª¼αª╕αª╛αª░ αªºαª░αª¿, αªàαªÑαª¼αª╛ αª╕αª¿αªªαºçαª░ αª¬αºìαª░αª»αª╝αºïαª£αª¿αºçαª░ αª¼αª┐αª╖αª»αª╝ αªåαª¼αºçαªªαª¿αºçαª░ αª¼αª┐αª╕αºìαªñαª╛αª░αª┐αªñ αªÿαª░αºç αª▓αª┐αªûαºüαª¿αÑñ\nαª¬αºìαª░αª»αª╝αºïαª£αª¿αºÇαª»αª╝ αªòαª╛αªùαª£αª¬αªñαºìαª░ αªô αªàαª½αª┐αª╕αª┐ αª½αª┐, αª»αªªαª┐ αªÑαª╛αªòαºç, αªàαª░αºìαªíαª╛αª░ αªªαºçαªôαª»αª╝αª╛αª░ αª¬αª░ αªàαª¬αª╛αª░αºçαªƒαª░ αª£αª╛αª¿αª╛αª¼αºçαª¿αÑñ\nαªíαºçαª«αºï αª╕αª╛αª░αºìαª¡αª┐αª╕: αªòαºïαª¿αºï αª¬αºìαª░αªòαºâαªñ αªåαª¼αºçαªªαª¿ αª£αª«αª╛ αª╣αª»αª╝ αª¿αª╛αÑñ";

    /**
     * Ordering rules per slug, rendered as the rules card on the order page.
     *
     * @var array<string, string>
     */
    private const SEED_RULES = [
        'official-server-copy' => "αª╕αªáαª┐αªò αººαº¡ αªíαª┐αª£αª┐αªƒαºçαª░ NID αª¿αª«αºìαª¼αª░ αªªαª┐αª¿ ΓÇö αª¡αºüαª▓ αª¿αª«αºìαª¼αª░αºçαª░ αª£αª¿αºìαª» αªƒαª╛αªòαª╛ αª½αºçαª░αªñαª»αºïαªùαºìαª» αª¿αª»αª╝αÑñ\nαªÅαªòαªƒαª┐ αªàαª░αºìαªíαª╛αª░αºç αªÅαªòαª£αª¿αºçαª░ αªñαªÑαºìαª» αª¬αºìαª░αªªαª╛αª¿ αªòαª░αºüαª¿αÑñ\nαªíαºçαª«αºï αª╕αª╛αª░αºìαª¡αª┐αª╕: αª½αª▓αª╛αª½αª▓ αª╕αª«αºìαª¬αºéαª░αºìαªú αªòαª╛αª▓αºìαª¬αª¿αª┐αªò αªÅαª¼αªé αªòαª»αª╝αºçαªò αª╕αºçαªòαºçαª¿αºìαªíαºç αªíαºçαª▓αª┐αª¡αª╛αª░αª┐ αª╣αª»αª╝αÑñ",
        'nid-copy' => "αª¡αºïαªƒαª╛αª░ αª¿αª«αºìαª¼αª░, αª½αª░αºìαª« αª¿αª«αºìαª¼αª░, αª╕αºìαª▓αª┐αª¬ αª¼αª╛ NID ΓÇö αª»αºçαªòαºïαª¿αºï αªÅαªòαªƒαª┐ αªªαª┐αª▓αºçαªç αªÜαª▓αª¼αºçαÑñ\nαª╕αºìαª«αª╛αª░αºìαªƒ αªòαª╛αª░αºìαªí αªçαª╕αºìαª»αºü αª╣αªôαª»αª╝αª╛αª░ αª¬αª░αºçαªç αªòαª¬αª┐ αª¬αª╛αªôαª»αª╝αª╛ αª»αª╛αª¼αºçαÑñ",
        'teletalk-payment' => "αªàαª░αºìαªíαª╛αª░ αªªαºçαªôαª»αª╝αª╛αª░ αª╕αª«αª»αª╝ αªåαª¼αºçαªªαª¿αºçαª░ αªòαª¿αª½αª╛αª░αºìαª«αºçαª╢αª¿ αª╕αºìαª▓αª┐αª¬αºçαª░ αªƒαºçαª▓αª┐αªƒαªò User ID αªô αª╕αªáαª┐αªò αª«αºïαª¼αª╛αªçαª▓ αª¿αª«αºìαª¼αª░ αªªαª┐αª¿ ΓÇö αª¡αºüαª▓ αªñαªÑαºìαª»αºçαª░ αª£αª¿αºìαª» αªƒαª╛αªòαª╛ αª½αºçαª░αªñαª»αºïαªùαºìαª» αª¿αª»αª╝αÑñ\nαªåαª«αª╛αªªαºçαª░ αªƒαºçαª▓αª┐αªƒαªò αª¬αºìαª░αª┐αª¬αºçαªçαªí αª╕αª┐αª« αªÑαºçαªòαºç αººαª« αªÅαª╕αªÅαª«αªÅαª╕: DLS <User ID> ΓåÆ αººαº¼αº¿αº¿αº¿, αªÅαª░αª¬αª░ αº¿αª»αª╝ αªÅαª╕αªÅαª«αªÅαª╕: DLS YES <PIN> ΓåÆ αººαº¼αº¿αº¿αº¿αÑñ\nαª¬αºçαª«αºçαª¿αºìαªƒαºçαª░ αª¿αª┐αª░αºìαªºαª╛αª░αª┐αªñ αª╕αª«αª»αª╝αª╕αºÇαª«αª╛αª░ αª«αªºαºìαª»αºç αªàαª░αºìαªíαª╛αª░ αª╕αª«αºìαª¬αª¿αºìαª¿ αªòαª░αªñαºç αª╣αª¼αºç; αª╕αª«αª»αª╝ αª╢αºçαª╖ αª╣αªôαª»αª╝αª╛αª░ αªåαªùαºçαªç αªªαª┐αª¿αÑñ\nαª╕αª½αª▓ αª¬αºçαª«αºçαª¿αºìαªƒαºçαª░ αª¬αª░ αªåαª¼αºçαªªαª¿αªòαª╛αª░αºÇαª░ User ID αªô αª¬αª╛αª╕αªôαª»αª╝αª╛αª░αºìαªí αªíαºçαª▓αª┐αª¡αª╛αª░αª┐ αª╣αª¼αºç, αª»αª╛ αªªαª┐αª»αª╝αºç αªàαºìαª»αª╛αªíαª«αª┐αªƒ αªòαª╛αª░αºìαªí / Applicant's Copy αªíαª╛αªëαª¿αª▓αºïαªí αªòαª░αª╛ αª»αª╛αª¼αºçαÑñ\nαªíαºçαª«αºï αª╕αª╛αª░αºìαª¡αª┐αª╕: αªòαºïαª¿αºï αª¬αºìαª░αªòαºâαªñ αªÅαª╕αªÅαª«αªÅαª╕ αª¼αª╛ αª¬αºçαª«αºçαª¿αºìαªƒ αª¬αª╛αªáαª╛αª¿αºï αª╣αª»αª╝ αª¿αª╛αÑñ",

        // αªíαª┐αª£αª┐αªƒαª╛αª▓ αª½αª╛αªçαª▓ αªô αªƒαºüαª▓αª╕
        'sample-illustrator-file' => self::RULES_DIGITAL_FILE,
        'sample-word-file' => self::RULES_DIGITAL_FILE,
        'necessary-fonts' => self::RULES_DIGITAL_FILE,
        'bangla-text-converter' => self::RULES_CONVERTER,

        // αª╕αºìαªÑαª╛αª¿αºÇαª»αª╝ αª╕αª░αªòαª╛αª░αª┐ αª╕αºçαª¼αª╛
        'pourashava-trade-license' => self::RULES_LOCAL_GOV,
        'union-trade-license' => self::RULES_LOCAL_GOV,
        'pourashava-certificate' => self::RULES_LOCAL_GOV,
        'union-certificate' => self::RULES_LOCAL_GOV,
    ];

    public function __construct(
        private readonly ConnectionInterface $db,
        private readonly UserRepository $users,
        private readonly ServiceRepository $services,
    ) {
        parent::__construct();
    }

    protected function execute(InputInterface $input, OutputInterface $output): int
    {
        $io = new SymfonyStyle($input, $output);

        $usersExist = (int) $this->db->createCommand('SELECT COUNT(*) FROM {{%user}}')->queryScalar() > 0;

        // ---- Users -----------------------------------------------------------
        if (!$usersExist) {
            $this->users->create([
                'username' => 'admin',
                // Seeded with a real name so the roster, the dashboard greeting
                // and every order this demo account touches show a name rather
                // than the login handle.
                'full_name' => 'αªàαºìαª»αª╛αªíαª«αª┐αª¿ αªàαºìαª»αª╛αªòαª╛αªëαª¿αºìαªƒ',
                'phone' => '01700000000',
                'email' => 'admin@demo.local',
                'password_hash' => password_hash('Admin1234!', PASSWORD_DEFAULT),
                'role' => 'superadmin',
                'balance' => 5000,
            ]);
            $this->users->create([
                'username' => 'demo',
                'full_name' => 'αªíαºçαª«αºï αªëαªªαºìαªªαª┐αª¿',
                'phone' => '01712345678',
                'email' => 'demo@demo.local',
                'password_hash' => password_hash('Demo1234!', PASSWORD_DEFAULT),
                'role' => 'user',
                'balance' => 250,
            ]);
        }

        // ---- Catalog: idempotent by slug -------------------------------------
        // Re-running the seed refreshes categories/services to the current
        // seed catalog without touching user rows (their transactions FK to
        // services, so only services that no transaction references are
        // replaced; the rest are inserted when missing).
        $existingSlugs = [];
        foreach ($this->db->createCommand('SELECT [[slug]] FROM {{%service}}')->queryAll() as $row) {
            $existingSlugs[(string) $row['slug']] = true;
        }
        $existingCategorySlugs = [];
        foreach ($this->db->createCommand('SELECT [[slug]] FROM {{%service_category}}')->queryAll() as $row) {
            $existingCategorySlugs[(string) $row['slug']] = true;
        }

        // ---- Categories ΓÇö the seed taxonomy. The reference site lists the
        // page-two services (files/tools and local-government work) as loose
        // services with no chip of their own; each group becomes one chip here
        // so those eight services have somewhere to live. --------------------
        $categories = [
            ['NID αªô αª¡αºïαªƒαª╛αª░', 'nid-voter', 'credit-card', 'αªÅαª¿αªåαªçαªíαª┐, αª¡αºïαªƒαª╛αª░ αªô αª╕αª╛αª░αºìαª¡αª╛αª░ αªòαª¬αª┐ αª╕αºçαª¼αª╛', 1],
            ['αªƒαª┐αª¿ αª╕αª╛αª░αºìαªƒαª┐αª½αª┐αªòαºçαªƒ', 'tin-certificate', 'receipt', 'TIN αªñαºêαª░αª┐, αªëαªñαºìαªñαºïαª▓αª¿ αªô αª░αª┐αªƒαª╛αª░αºìαªú', 2],
            ['αª▓αºïαªòαºçαª╢αª¿ αªô αªƒαºìαª░αºìαª»αª╛αªòαª┐αªé', 'location-tracking', 'map-pin', 'αª½αºïαª¿ αªô IMEI αª▓αºïαªòαºçαª╢αª¿ αªƒαºìαª░αºìαª»αª╛αªòαª┐αªé', 3],
            ['αª¼αª╛αª»αª╝αºïαª«αºçαªƒαºìαª░αª┐αªò αªô αª╕αª┐αª«', 'biometric-sim', 'fingerprint', 'αª╕αª┐αª« αª¼αª╛αª»αª╝αºïαª«αºçαªƒαºìαª░αª┐αªò αªô αª¿αª┐αª¼αª¿αºìαªºαª¿ αªñαªÑαºìαª»', 4],
            ['αª«αºïαª¼αª╛αªçαª▓ αª¼αºìαª»αª╛αªéαªòαª┐αªé', 'mobile-banking', 'wallet', 'MFS αªÅαªòαª╛αªëαª¿αºìαªƒ αªñαªÑαºìαª» αªô KYC', 5],
            ['αªòαª▓ αª▓αª┐αª╕αºìαªƒ (CDR)', 'call-list-cdr', 'phone-call', 'αªòαª▓ αªô αªÅαª╕αªÅαª«αªÅαª╕ αª░αºçαªòαª░αºìαªí', 6],
            ['αª£αª¿αºìαª« αª¿αª┐αª¼αª¿αºìαªºαª¿', 'birth-registration', 'file-check', 'αª£αª¿αºìαª«αª¿αª┐αª¼αª¿αºìαªºαª¿ αª╕αª¿αªª αª╕αºçαª¼αª╛', 7],
            ['αª¬αª╛αª╕αª¬αºïαª░αºìαªƒ αªô BMET', 'passport-bmet', 'plane', 'αª¬αª╛αª╕αª¬αºïαª░αºìαªƒ αªô αª¼αª┐αªÅαª«αªçαªƒαª┐ αª╕αºçαª¼αª╛', 8],
            ['αªÜαª╛αªòαª░αª┐ αªô αªåαª¼αºçαªªαª¿', 'job-application', 'briefcase', 'αª╕αª░αªòαª╛αª░αª┐ αªÜαª╛αªòαª░αª┐αª░ αªåαª¼αºçαªªαª¿ αªô αª½αª┐ αª¬αºçαª«αºçαª¿αºìαªƒ', 9],
            ['αªíαª┐αª£αª┐αªƒαª╛αª▓ αª½αª╛αªçαª▓ αªô αªƒαºüαª▓αª╕', 'digital-files', 'folder-down', 'αª¿αª«αºüαª¿αª╛ αª½αª╛αªçαª▓, αª½αª¿αºìαªƒ αªô αª¼αª╛αªéαª▓αª╛ αª▓αºçαªûαª╛αª░ αªƒαºüαª▓αª╕', 10],
            ['αª╕αºìαªÑαª╛αª¿αºÇαª»αª╝ αª╕αª░αªòαª╛αª░αª┐ αª╕αºçαª¼αª╛', 'local-government', 'landmark', 'αª¬αºîαª░αª╕αª¡αª╛ αªô αªçαªëαª¿αª┐αª»αª╝αª¿αºçαª░ αªƒαºìαª░αºçαªí αª▓αª╛αªçαª╕αºçαª¿αºìαª╕ αªô αª╕αª¿αªªαª¬αªñαºìαª░', 11],
        ];
        $catIds = [];
        foreach ($categories as [$name, $slug, $icon, $desc, $sort]) {
            if (isset($existingCategorySlugs[$slug])) {
                $catIds[$slug] = (int) $this->db
                    ->createCommand('SELECT [[id]] FROM {{%service_category}} WHERE [[slug]] = :s')
                    ->bindValue(':s', $slug)
                    ->queryScalar();
                continue;
            }
            $catIds[$slug] = $this->services->createCategory([
                'name' => $name,
                'slug' => $slug,
                'icon' => $icon,
                'description' => $desc,
                'sort_order' => $sort,
            ]);
        }

        // ---- Services ΓÇö the reference site's catalog (all mock) ----------------
        $created = 0;
        $services = [
            // NID αªô αª¡αºïαªƒαª╛αª░
            ['nid-voter', 'αªÅαª¿αªåαªçαªíαª┐ αª«αºçαªçαªò', 'nid-make', 40, 'file-badge', 'αªçαª¿αª╕αºìαªƒαºìαª»αª╛αª¿αºìαªƒ αªíαºçαª▓αª┐αª¡αª╛αª░αª┐', 'αª¿αª╛αª«, αªáαª┐αªòαª╛αª¿αª╛, αª░αªòαºìαªñαºçαª░ αªùαºìαª░αºüαª¬ αªô αª¢αª¼αª┐αª╕αª╣ αª╕αª«αºìαª¬αºéαª░αºìαªú αªÅαª¿αªåαªçαªíαª┐ αªòαª╛αª░αºìαªí αª½αª░αºìαª« αªñαºêαª░αª┐ αªòαª░αºüαª¿αÑñ'],
            ['nid-voter', 'αªçαª¿αª╕αºìαªƒαºìαª»αª╛αª¿αºìαªƒ NID αª╕αª╛αª░αºìαª¡αª╛αª░ αªòαª¬αª┐', 'instant-nid-server-copy', 25, 'zap', 'αªçαª¿αª╕αºìαªƒαºìαª»αª╛αª¿αºìαªƒ αªíαºçαª▓αª┐αª¡αª╛αª░αª┐', 'NID αªô αª£αª¿αºìαª«αªñαª╛αª░αª┐αªû αªªαª┐αª»αª╝αºç αªàαª½αª┐αª╕αª┐αª»αª╝αª╛αª▓ QR αªòαºïαªí αªô αª╕αª╛αªºαª╛αª░αªú αª╕αª╛αª░αºìαª¡αª╛αª░ αªòαª¬αª┐ αªíαª╛αªëαª¿αª▓αºïαªíαÑñ'],
            ['nid-voter', 'NID αªòαª¬αª┐', 'nid-copy', 280, 'file-text', 'PDF αªòαª¬αª┐', 'αª¡αºïαªƒαª╛αª░ αª¿αª«αºìαª¼αª░, αª½αª░αºìαª« αª¿αª«αºìαª¼αª░, αª╕αºìαª▓αª┐αª¬ αª¼αª╛ αªÅαª¿αªåαªçαªíαª┐ αª¿αª«αºìαª¼αª░ αªªαª┐αª»αª╝αºç αª╕αª░αª╛αª╕αª░αª┐ αª╕αª╛αª░αºìαª¡αª╛αª░ αªÑαºçαªòαºç αª½αºüαª▓ NID αªòαª¬αª┐ αªàαª░αºìαªíαª╛αª░ αªòαª░αºüαª¿αÑñ'],
            ['nid-voter', 'αª╕αª┐αªùαª¿αºçαªÜαª╛αª░ αªòαª¬αª┐ αªô αª╕αºìαª«αª╛αª░αºìαªƒ αªòαª╛αª░αºìαªí PDF', 'signature-smartcard-pdf', 280, 'file-image', 'αª╕αºìαª«αª╛αª░αºìαªƒ PDF', 'αªàαª½αª┐αª╕αª┐αª»αª╝αª╛αª▓ αª╕αª╛αªçαª¿ αªòαª¬αª┐ αªô αª╕αºìαª«αª╛αª░αºìαªƒ αªòαª╛αª░αºìαªíαºçαª░ αª½αºìαª░αª¿αºìαªƒ-αª¼αºìαª»αª╛αªò αª╣αª╛αªç αª░αºçαª£αºüαª▓αºçαª╢αª¿ αªòαª╛αª▓αª╛αª░ αªòαª¬αª┐αÑñ'],
            ['nid-voter', 'Official Server Copy (αººαº¡ αªíαª┐αª£αª┐αªƒ αª¬αª┐αª¿αª╕αª╣)', 'official-server-copy', 45, 'file-badge', 'αªçαª¿αª╕αºìαªƒαºìαª»αª╛αª¿αºìαªƒ αªíαºçαª▓αª┐αª¡αª╛αª░αª┐', 'TotthoHub Tools αªÅαª░ αª«αª╛αªºαºìαª»αª«αºç αªàαª½αª┐αª╕αª┐αª»αª╝αª╛αª▓ αª╕αª╛αª░αºìαª¡αª╛αª░ αªòαª¬αª┐ αªíαª╛αªëαª¿αª▓αºïαªí αª╕αºçαª¼αª╛αÑñ'],
            ['nid-voter', 'αª¿αª╛αª« αªô αªáαª┐αªòαª╛αª¿αª╛ αªªαª┐αª»αª╝αºç αª¡αºïαªƒαª╛αª░ αª╕αª╛αª░αºìαªÜ', 'voter-search-by-name', 2.5, 'search', 'αªàαªƒαºïαª«αºçαªƒαª┐αªò', 'αª£αºçαª▓αª╛, αªëαª¬αª£αºçαª▓αª╛ αªô αª¿αª╛αª« αªªαª┐αª»αª╝αºç αª¿αª┐αªûαºüαªüαªñ αª¡αºïαªƒαª╛αª░ αª¼αª┐αª¼αª░αªú αªô αªÅαª¿αªåαªçαªíαª┐ αª¿αª«αºìαª¼αª░ αª¼αºçαª░ αªòαª░αºüαª¿αÑñ'],
            ['nid-voter', 'αªÅαª¿αªåαªçαªíαª┐ αª¬αª╛αª╕αªôαª»αª╝αª╛αª░αºìαªí αª╕αºçαªƒ (Face Scan αª¢αª╛αªíαª╝αª╛)', 'nid-password-set', 90, 'key-round', 'Face-less', 'αª▓αªò αª╣αªôαª»αª╝αª╛ αªàαºìαª»αª╛αªòαª╛αªëαª¿αºìαªƒ αª░αª┐αªòαª¡αª╛αª░αª┐ αªô αª½αºçαª╕ αª╕αºìαªòαºìαª»αª╛αª¿ αª¢αª╛αªíαª╝αª╛ αª¬αª╛αª╕αªôαª»αª╝αª╛αª░αºìαªí αªòαª¿αª½αª┐αªùαª╛αª░αºçαª╢αª¿αÑñ'],
            ['nid-voter', 'αªÅαª¿αªåαªçαªíαª┐ αª╕αªéαª╢αºïαªºαª¿ αªô αª╣αª╛αª░αª╛αª¿αºï αªòαª╛αª░αºìαªí αªëαªñαºìαªñαºïαª▓αª¿', 'nid-correction-reissue', 300, 'file-pen', 'αª╕αªéαª╢αºïαªºαª¿', 'αª╕αªòαª▓ αªòαºìαª»αª╛αªƒαª╛αªùαª░αºÇαª░ αª¿αª╛αª«, αª¼αª»αª╝αª╕ αª╕αªéαª╢αºïαªºαª¿ αªô αª╣αª╛αª░αª╛αª¿αºï αªòαª╛αª░αºìαªí αª░αª┐-αªçαª╕αºìαª»αºü αªåαª¼αºçαªªαª¿αÑñ'],
            ['nid-voter', 'αª½αºïαª¿ αª¿αª«αºìαª¼αª░ / αª£αª¿αºìαª« αª¿αª┐αª¼αª¿αºìαªºαª¿ αªªαª┐αª»αª╝αºç NID', 'nid-by-phone-birth', 50, 'phone-forwarded', 'αªòαºìαª░αª╕ αª«αºìαª»αª╛αªÜ', 'αª«αºïαª¼αª╛αªçαª▓ αª¿αª«αºìαª¼αª░ αªàαªÑαª¼αª╛ αª£αª¿αºìαª« αª¿αª┐αª¼αª¿αºìαªºαª¿ αªªαª┐αª»αª╝αºç αª¼αºìαª»αªòαºìαªñαª┐αª░ αª╕αª«αºìαª¬αºéαª░αºìαªú NID αªòαª╛αª░αºìαªí αªàαª¿αºüαª╕αª¿αºìαªºαª╛αª¿αÑñ'],

            // αªƒαª┐αª¿ αª╕αª╛αª░αºìαªƒαª┐αª½αª┐αªòαºçαªƒ
            ['tin-certificate', 'αªƒαª┐αª¿ αª╕αª╛αª░αºìαªƒαª┐αª½αª┐αªòαºçαªƒ (αª¿αªñαºüαª¿ / αªëαªñαºìαªñαºïαª▓αª¿ / αª░αª┐αªƒαª╛αª░αºìαªú)', 'tin-certificate-full', 120, 'receipt', 'TIN αª╕αºçαª¼αª╛', 'αª¿αªñαºüαª¿ TIN αªñαºêαª░αª┐, αººαº¿ αªíαª┐αª£αª┐αªƒαºçαª░ TIN αª¿αª«αºìαª¼αª░ αªªαª┐αª»αª╝αºç αªëαªñαºìαªñαºïαª▓αª¿ αªô αª£αª┐αª░αºï αª░αª┐αªƒαª╛αª░αºìαªú αªªαª╛αªûαª┐αª▓αÑñ'],

            // αª▓αºïαªòαºçαª╢αª¿ αªô αªƒαºìαª░αºìαª»αª╛αªòαª┐αªé
            ['location-tracking', 'αª½αºïαª¿ αª¿αª╛αª«αºìαª¼αª╛αª░ αªªαª┐αª»αª╝αºç αª▓αª╛αªçαª¡ αª▓αºïαªòαºçαª╢αª¿', 'live-location-by-phone', 280, 'map-pin', 'αª▓αª╛αªçαª¡ αª«αºìαª»αª╛αª¬', 'αª«αºïαª¼αª╛αªçαª▓ αª¿αª«αºìαª¼αª░αºçαª░ αªƒαª╛αªôαª»αª╝αª╛αª░ αª╕αª┐αªùαª¿αºìαª»αª╛αª▓ αªô αªùαºüαªùαª▓ αª«αºìαª»αª╛αª¬ αª▓αª╛αªçαª¡ αªàαª¼αª╕αºìαªÑαª╛αª¿ αªƒαºìαª░αºìαª»αª╛αªòαª┐αªéαÑñ'],
            ['location-tracking', 'IMEI To Location & B-Party IMEI', 'imei-to-location', 700, 'smartphone', 'EIR αªíαª╛αªƒαª╛', 'αººαº½ αªíαª┐αª£αª┐αªƒαºçαª░ IMEI αªªαª┐αª»αª╝αºç αª▓αºïαªòαºçαª╢αª¿ αªô αªòαª▓αºçαª░ αªàαª¬αª░ αª¬αºìαª░αª╛αª¿αºìαªñαºçαª░ αª¼αª┐-αª¬αª╛αª░αºìαªƒαª┐ IMEI αª¼αºçαª░ αªòαª░αºüαª¿αÑñ'],

            // αª¼αª╛αª»αª╝αºïαª«αºçαªƒαºìαª░αª┐αªò αªô αª╕αª┐αª«
            ['biometric-sim', 'αª╕αª┐αª«αºçαª░ αª¼αª╛αª»αª╝αºïαª«αºçαªƒαºìαª░αª┐αªò αªñαªÑαºìαª» (αª╕αªòαª▓ αªàαª¬αª╛αª░αºçαªƒαª░)', 'sim-biometric-info', 140, 'fingerprint', 'αª╕αªòαª▓ αª╕αª┐αª«', 'αª£αª┐αª¬αª┐, αª¼αª╛αªéαª▓αª╛αª▓αª┐αªéαªò, αª░αª¼αª┐, αªÅαª»αª╝αª╛αª░αªƒαºçαª▓ αªô αªƒαºçαª▓αª┐αªƒαªòαºçαª░ αª¿αª┐αª¼αª¿αºìαªºαª┐αªñ αª¼αºìαª»αªòαºìαªñαª┐αª░ αª¼αª╛αª»αª╝αºïαª«αºçαªƒαºìαª░αª┐αªò αªíαª╛αªƒαª╛αÑñ'],
            ['biometric-sim', 'NID αªªαª┐αª»αª╝αºç αª╕αªòαª▓ αª«αºïαª¼αª╛αªçαª▓ αª╕αª┐αª«αºçαª░ αªñαª╛αª▓αª┐αªòαª╛', 'sim-list-by-nid', 380, 'sim-card', 'All SIM', 'αªÅαªòαªƒαª┐ αªÅαª¿αªåαªçαªíαª┐ αªòαª╛αª░αºìαªí αªªαª┐αª»αª╝αºç αªòαªñαªƒαª┐ αª╕αª┐αª« αª╕αªòαºìαª░αª┐αª»αª╝ αª░αª»αª╝αºçαª¢αºç αªñαª╛αª░ αª¬αºéαª░αºìαªúαª╛αªÖαºìαªù αªñαª╛αª▓αª┐αªòαª╛αÑñ'],

            // αª«αºïαª¼αª╛αªçαª▓ αª¼αºìαª»αª╛αªéαªòαª┐αªé
            ['mobile-banking', 'αª¼αª┐αªòαª╛αª╢ / αª¿αªùαªª / αª░αªòαºçαªƒ αªÅαªòαª╛αªëαª¿αºìαªƒ αªñαªÑαºìαª»', 'mfs-account-info', 780, 'wallet', 'MFS KYC', 'αª»αºçαªòαºïαª¿αºï αª¼αª┐αªòαª╛αª╢, αª¿αªùαªª αª¼αª╛ αª░αªòαºçαªƒ αªÅαªòαª╛αªëαª¿αºìαªƒαºçαª░ αª«αª╛αª▓αª┐αªòαª╛αª¿αª╛, αªÅαª¿αªåαªçαªíαª┐ αªô αª«αª┐αª¿αª┐ αª╕αºìαªƒαºçαªƒαª«αºçαª¿αºìαªƒαÑñ'],

            // αªòαª▓ αª▓αª┐αª╕αºìαªƒ (CDR)
            ['call-list-cdr', 'αªòαª▓ αªô αªÅαª╕αªÅαª«αªÅαª╕ αª▓αª┐αª╕αºìαªƒ (αº⌐ αªô αº¼ αª«αª╛αª╕)', 'call-sms-list-cdr', 1300, 'phone-call', 'CDR PDF', 'αº⌐ αªÑαºçαªòαºç αº¼ αª«αª╛αª╕αºçαª░ αªçαª¿αªòαª╛αª«αª┐αªé-αªåαªëαªƒαªùαºïαª»αª╝αª┐αªé αªòαª▓ αªô αª«αºçαª╕αºçαª£ αª░αºçαªòαª░αºìαªí (CDR PDF)αÑñ'],

            // αª£αª¿αºìαª« αª¿αª┐αª¼αª¿αºìαªºαª¿
            ['birth-registration', 'αª£αª¿αºìαª« αª¿αª┐αª¼αª¿αºìαªºαª¿ αª╕αª¿αªª αªñαºêαª░αª┐', 'birth-certificate-make', 20, 'file-check', 'αªàαªƒαºïαª«αºçαªƒαª┐αªò PDF', 'αª¿αª╛αª«, αª£αª¿αºìαª«αªñαª╛αª░αª┐αªû αªô αª¬αª┐αªñαª╛-αª«αª╛αªñαª╛αª░ αªñαªÑαºìαª» αªªαª┐αª»αª╝αºç αª¼αª╛αªéαª▓αª╛/αªçαªéαª░αºçαª£αª┐ αª£αª¿αºìαª« αª¿αª┐αª¼αª¿αºìαªºαª¿ αª╕αª¿αªª αªñαºêαª░αª┐ αªòαª░αºüαª¿αÑñ'],
            ['birth-registration', 'αª£αª¿αºìαª«αª¿αª┐αª¼αª¿αºìαªºαª¿ αªòαºìαª▓αºïαª¿ αªòαª¬αª┐', 'birth-certificate-clone', 15, 'file-check', 'αªàαªƒαºïαª«αºçαªƒαª┐αªò', 'αººαº¡ αªíαª┐αª£αª┐αªƒ αª¿αª«αºìαª¼αª░ αªô αª£αª¿αºìαª«αªñαª╛αª░αª┐αªû αªªαª┐αª»αª╝αºç αªçαª¿αª╕αºìαªƒαºìαª»αª╛αª¿αºìαªƒ αª£αª¿αºìαª«αª¿αª┐αª¼αª¿αºìαªºαª¿ αª╕αª¿αªª αª╕αª╛αª░αºìαªÜ αªô αª¬αºìαª░αª┐αª¿αºìαªƒαÑñ'],

            // αª¬αª╛αª╕αª¬αºïαª░αºìαªƒ αªô BMET
            ['passport-bmet', 'MRP αª¬αª╛αª╕αª¬αºïαª░αºìαªƒ αªô αªç-αª¬αª╛αª╕αª¬αºïαª░αºìαªƒ SB Copy', 'mrp-epassport-sb-copy', 1000, 'plane', 'SB Copy', 'MRP αªô αªç-αª¬αª╛αª╕αª¬αºïαª░αºìαªƒαºçαª░ αªàαª½αª┐αª╕αª┐αª»αª╝αª╛αª▓ SB αªòαª¬αª┐ αªÅαª¼αªé NID To αª¬αª╛αª╕αª¬αºïαª░αºìαªƒ αªçαª¿αª½αª░αª«αºçαª╢αª¿αÑñ'],
            ['passport-bmet', 'BMET αª╕αª╛αª░αºìαª¡αª┐αª╕ (αªàαª¿αºüαª«αºïαªªαª¿, αª╕αªéαª╢αºïαªºαª¿ αªô αªåαª¬αªíαºçαªƒ)', 'bmet-service', 250, 'plane-takeoff', 'BMET 2026', 'αº¡αº«% αª¬αºçαª¿αºìαªíαª┐αªé αªàαª¿αºüαª«αºïαªªαª¿, BMET αª╕αªéαª╢αºïαªºαª¿ αªô αª¬αºüαª░αª╛αªñαª¿ αª░αºçαªòαª░αºìαªí αº¿αºªαº¿αº¼ αª╕αª╛αª▓αºç αªåαª¬αªíαºçαªƒαÑñ'],

            // αªÜαª╛αªòαª░αª┐ αªô αªåαª¼αºçαªªαª¿
            ['job-application', 'αªƒαºçαª▓αª┐αªƒαªò αª¬αºçαª«αºçαª¿αºìαªƒ', 'teletalk-payment', 100, 'send', 'αªƒαºçαª▓αª┐αªƒαªò SMS', 'αªåαª¬αª¿αª┐ αª»αªªαª┐ αª╕αª░αªòαª╛αª░αª┐ αªòαºïαª¿ αªÜαª╛αªòαª░αª┐αª░ αªåαª¼αºçαªªαª¿ αªòαª░αªñαºç αªÜαª╛αª¿ αªñαª╛αª╣αª▓αºç αªåαª¼αºçαªªαª¿ αª½αª┐ αª¬αºçαª«αºçαª¿αºìαªƒ αªòαª░αª╛αª░ αª£αª¿αºìαª» αªƒαºçαª▓αª┐αªƒαªò αª╕αª┐αª« αªªαª░αªòαª╛αª░ αª¿αºçαªçαÑñ αªÅαªç αª╕αºçαª¼αª╛αª░ αª«αª╛αªºαºìαª»αª«αºç αªåαª¬αª¿αª╛αª░ αª╕αª░αªòαª╛αª░αª┐ αªÜαª╛αªòαª░αª┐αª░ αªåαª¼αºçαªªαª¿ αª½αª┐ αª¬αºçαª«αºçαª¿αºìαªƒ αªòαª░αªñαºç αª¬αª╛αª░αª¼αºçαª¿αÑñ'],

            // αªíαª┐αª£αª┐αªƒαª╛αª▓ αª½αª╛αªçαª▓ αªô αªƒαºüαª▓αª╕
            ['digital-files', 'αª¿αª«αºüαª¿αª╛ αªçαª▓αª╛αª╕αºìαªƒαºìαª░αºçαªƒαª░ αª½αª╛αªçαª▓', 'sample-illustrator-file', 6, 'file-image', 'αª½αª╛αªçαª▓ αªíαª╛αªëαª¿αª▓αºïαªí', 'αªÅαªç αª╕αºçαª¼αª╛αª░ αª«αª╛αªºαºìαª»αª«αºç αªåαª¬αª¿αª┐ αª¼αª┐αª¡αª┐αª¿αºìαª¿ αªºαª░αªúαºçαª░ Adobe Illustrator αª½αª╛αªçαª▓αºçαª░ αª¿αª«αºüαª¿αª╛ αªòαºìαª░αª»αª╝ αªòαª░αªñαºç αª¬αª╛αª░αª¼αºçαª¿αÑñ'],
            ['digital-files', 'αª¿αª«αºüαª¿αª╛ αªôαª»αª╝αª╛αª░αºìαªí αª½αª╛αªçαª▓', 'sample-word-file', 6, 'file-text', 'αª½αª╛αªçαª▓ αªíαª╛αªëαª¿αª▓αºïαªí', 'αªÅαªç αª╕αºçαª¼αª╛αª░ αª«αª╛αªºαºìαª»αª«αºç αªåαª¬αª¿αª┐ αª¼αª┐αª¡αª┐αª¿αºìαª¿ αªºαª░αªúαºçαª░ MS Word αª½αª╛αªçαª▓αºçαª░ αª¿αª«αºüαª¿αª╛ αªòαºìαª░αª»αª╝ αªòαª░αªñαºç αª¬αª╛αª░αª¼αºçαª¿αÑñ'],
            ['digital-files', 'αª¬αºìαª░αª»αª╝αºïαª£αª¿αºÇαª»αª╝ αª½αª¿αºìαªƒ αªíαª╛αªëαª¿αª▓αºïαªí', 'necessary-fonts', 6, 'type', 'αª½αª¿αºìαªƒ αª¬αºìαª»αª╛αªò', 'αªÅαªç αª╕αºçαª¼αª╛αª░ αª«αª╛αªºαºìαª»αª«αºç αªåαª¬αª¿αª┐ αª¼αª╛αªéαª▓αª╛, αªçαªéαª░αºçαª£αª┐ αªô αªåαª░αª¼αª┐ αªÅαªç αªñαª┐αª¿ αª¡αª╛αª╖αª╛αª░ αª¬αºìαª░αª»αª╝αºïαª£αª¿αºÇαª»αª╝ αª½αª¿αºìαªƒ αªíαª╛αªëαª¿αª▓αºïαªí αªòαª░αªñαºç αª¬αª╛αª░αª¼αºçαª¿αÑñ'],
            ['digital-files', 'αª¼αª╛αªéαª▓αª╛ αª▓αºçαªûαª╛ αªòαª¿αª¡αª╛αª░αºìαªƒαª╛αª░', 'bangla-text-converter', 0, 'languages', 'αª½αºìαª░αª┐ αªƒαºüαª▓', 'αªåαª¬αª¿αª╛αª░ αª¼αª┐αª£αª»αª╝ αª¼αª╛αªéαª▓αª╛ (SutonnyMJ) αª▓αºçαªûαª╛αªòαºç αªçαªëαª¿αª┐αªòαºïαªí (Nikosh) αª▓αºçαªûαª╛αª»αª╝ αªàαªÑαª¼αª╛ αªçαªëαª¿αª┐αªòαºïαªí (Nikosh) αª▓αºçαªûαª╛αªòαºç αª¼αª┐αª£αª»αª╝ αª¼αª╛αªéαª▓αª╛ (SutonnyMJ) αª▓αºçαªûαª╛αª»αª╝ αª░αºüαª¬αª╛αª¿αºìαªñαª░ αªòαª░αºüαª¿ αªÅαªòαªªαª« αª½αºìαª░αª┐αÑñ'],

            // αª╕αºìαªÑαª╛αª¿αºÇαª»αª╝ αª╕αª░αªòαª╛αª░αª┐ αª╕αºçαª¼αª╛
            ['local-government', 'αª¬αºîαª░αª╕αª¡αª╛ αªƒαºìαª░αºçαªí αª▓αª╛αªçαª╕αºçαª¿αºìαª╕', 'pourashava-trade-license', 200, 'building-2', 'αªƒαºìαª░αºçαªí αª▓αª╛αªçαª╕αºçαª¿αºìαª╕', 'αª¬αºîαª░αª╕αª¡αª╛αª»αª╝ αª¼αºìαª»αª¼αª╕αª╛αª░ αªƒαºìαª░αºçαªí αª▓αª╛αªçαª╕αºçαª¿αºìαª╕αºçαª░ αª¿αªñαºüαª¿ αªåαª¼αºçαªªαª¿, αª¿αª¼αª╛αª»αª╝αª¿ αªô αª╕αªéαª╢αºïαªºαª¿αºçαª░ αªòαª╛αª£ αªÅαªç αª╕αºçαª¼αª╛αª░ αª«αª╛αªºαºìαª»αª«αºç αªòαª░αªñαºç αª¬αª╛αª░αª¼αºçαª¿αÑñ'],
            ['local-government', 'αªçαªëαª¿αª┐αª»αª╝αª¿ αªƒαºìαª░αºçαªí αª▓αª╛αªçαª╕αºçαª¿αºìαª╕', 'union-trade-license', 150, 'store', 'αªƒαºìαª░αºçαªí αª▓αª╛αªçαª╕αºçαª¿αºìαª╕', 'αªçαªëαª¿αª┐αª»αª╝αª¿ αª¬αª░αª┐αª╖αªªαºçαª░ αª«αª╛αªºαºìαª»αª«αºç αªƒαºìαª░αºçαªí αª▓αª╛αªçαª╕αºçαª¿αºìαª╕αºçαª░ αªåαª¼αºçαªªαª¿, αª¿αª¼αª╛αª»αª╝αª¿ αªô αª╕αªéαª╢αºïαªºαª¿αºçαª░ αªòαª╛αª£ αª╕αª«αºìαª¬αª¿αºìαª¿ αªòαª░αªñαºç αª¬αª╛αª░αª¼αºçαª¿αÑñ'],
            ['local-government', 'αª¬αºîαª░αª╕αª¡αª╛ αª╕αª¿αªª', 'pourashava-certificate', 100, 'scroll-text', 'αª╕αª¿αªªαª¬αªñαºìαª░', 'αª¬αºîαª░αª╕αª¡αª╛αª░ αª»αºçαªòαºïαª¿ αª╕αª¿αªªαª¬αªñαºìαª░ αª¼αª╛ αª¬αºìαª░αªñαºìαª»αª»αª╝αª¿ αª¬αºçαªñαºç αªÜαª╛αªçαª▓αºç αªÅαªç αª╕αºçαª¼αª╛αª░ αª«αª╛αªºαºìαª»αª«αºç αªåαª¼αºçαªªαª¿ αªòαª░αªñαºç αª╣αª¼αºçαÑñ'],
            ['local-government', 'αªçαªëαª¿αª┐αª»αª╝αª¿ αª╕αª¿αªª', 'union-certificate', 80, 'stamp', 'αª╕αª¿αªªαª¬αªñαºìαª░', 'αªçαªëαª¿αª┐αª»αª╝αª¿ αª¬αª░αª┐αª╖αªªαºçαª░ αª»αºçαªòαºïαª¿ αª╕αª¿αªªαª¬αªñαºìαª░ αª¼αª╛ αª¬αºìαª░αªñαºìαª»αª»αª╝αª¿ αª¬αºçαªñαºç αªÜαª╛αªçαª▓αºç αªÅαªç αª╕αºçαª¼αª╛αª░ αª«αª╛αªºαºìαª»αª«αºç αªåαª¼αºçαªªαª¿ αªòαª░αªñαºç αª╣αª¼αºçαÑñ'],
        ];
        foreach ($services as $i => [$cat, $name, $slug, $price, $icon, $badge, $desc]) {
            if (isset($existingSlugs[$slug])) {
                continue; // already seeded ΓÇö leave its transactions attached
            }
            $this->services->createService([
                'category_id' => $catIds[$cat],
                'name' => $name,
                'slug' => $slug,
                'description' => $desc,
                'icon' => $icon,
                'badge' => $badge,
                'service_type' => 'mock',
                'price' => $price,
                'variants' => self::SEED_VARIANTS[$slug] ?? null,
                'rules' => self::SEED_RULES[$slug] ?? null,
                'sort_order' => $i + 1,
            ]);
            $created++;
        }

        // ---- Manual birth certificate copy service -------------------------
        // This is a manual form-entry service (no provider). Kept separate from
        // the mock catalog above because it carries form_fields configuration.
        $copySlug = 'birth-certificate-copy';
        if (!isset($existingServiceSlugs[$copySlug]) && isset($catIds['birth-registration'])) {
            $this->services->createService([
                'category_id' => $catIds['birth-registration'],
                'name' => 'জন্ম নিবন্ধন সনদ কপি',
                'slug' => $copySlug,
                'description' => 'জন্ম নিবন্ধন সনদের কপি তৈরি করুন। সব তথ্য ম্যানুয়ালি দিয়ে PDF ডাউনলোড করুন।',
                'icon' => 'copy',
                'badge' => null,
                'service_type' => 'manual',
                'form_fields' => [
                    ['name' => 'registration_number', 'required' => true, 'label' => 'জন্ম নিবন্ধন নম্বর'],
                    ['name' => 'birth_date', 'required' => true, 'label' => 'জন্ম তারিখ'],
                    ['name' => 'name_bn', 'required' => true, 'label' => 'নাম (বাংলা)'],
                    ['name' => 'name_en', 'required' => true, 'label' => 'Name (English)'],
                    ['name' => 'father_name_bn', 'required' => true, 'label' => 'পিতার নাম (বাংলা)'],
                    ['name' => 'father_name_en', 'required' => true, 'label' => 'Father (English)'],
                    ['name' => 'mother_name_bn', 'required' => true, 'label' => 'মাতার নাম (বাংলা)'],
                    ['name' => 'mother_name_en', 'required' => true, 'label' => 'Mother (English)'],
                    ['name' => 'district_bn', 'required' => true, 'label' => 'জেলা (বাংলা)'],
                    ['name' => 'district_en', 'required' => true, 'label' => 'District (English)'],
                    ['name' => 'permanent_address_bn', 'required' => true, 'label' => 'স্থায়ী ঠিকানা (বাংলা)'],
                    ['name' => 'permanent_address_en', 'required' => true, 'label' => 'Permanent Address (English)'],
                ],
                'price' => 0.00,
                'status' => 'active',
                'sort_order' => 100,
            ]);
            $created++;
        }

        // ---- Manual birth certificate clone service ------------------------
        // Separate slug from seeded mock 'birth-certificate-clone' (NID-based).
        $manualCloneSlug = 'birth-certificate-manual-clone';
        if (!isset($existingServiceSlugs[$manualCloneSlug]) && isset($catIds['birth-registration'])) {
            $this->services->createService([
                'category_id' => $catIds['birth-registration'],
                'name' => 'জন্ম নিবন্ধন সনদ ক্লোন (ম্যানুয়াল)',
                'slug' => $manualCloneSlug,
                'description' => 'জন্ম নিবন্ধন সনদের ক্লোন/ডুপ্লিকেট তৈরি করুন। সব তথ্য ম্যানুয়ালি দিয়ে PDF ডাউনলোড করুন।',
                'icon' => 'refresh-cw',
                'badge' => null,
                'service_type' => 'manual',
                'form_fields' => [
                    ['name' => 'registration_number', 'required' => true, 'label' => 'জন্ম নিবন্ধন নম্বর'],
                    ['name' => 'birth_date', 'required' => true, 'label' => 'জন্ম তারিখ'],
                    ['name' => 'name_bn', 'required' => true, 'label' => 'নাম (বাংলা)'],
                    ['name' => 'name_en', 'required' => true, 'label' => 'Name (English)'],
                    ['name' => 'father_name_bn', 'required' => true, 'label' => 'পিতার নাম (বাংলা)'],
                    ['name' => 'father_name_en', 'required' => true, 'label' => 'Father (English)'],
                    ['name' => 'mother_name_bn', 'required' => true, 'label' => 'মাতার নাম (বাংলা)'],
                    ['name' => 'mother_name_en', 'required' => true, 'label' => 'Mother (English)'],
                    ['name' => 'district_bn', 'required' => true, 'label' => 'জেলা (বাংলা)'],
                    ['name' => 'district_en', 'required' => true, 'label' => 'District (English)'],
                    ['name' => 'permanent_address_bn', 'required' => true, 'label' => 'স্থায়ী ঠিকানা (বাংলা)'],
                    ['name' => 'permanent_address_en', 'required' => true, 'label' => 'Permanent Address (English)'],
                ],
                'price' => 0.00,
                'status' => 'active',
                'sort_order' => 101,
            ]);
            $created++;
        }

        // ---- Retire superseded slugs ---------------------------------------
        // The first seed pass used a smaller placeholder catalog; those slugs
        // are not part of the reference taxonomy. Disable the services and
        // categories (rows stay, so FK/transaction history survives) instead
        // of deleting them.
        // ---- Backfill variants/rules for pre-existing services ---------------
        // Services seeded before those columns existed get the same data
        // as a fresh install; rows that already define variants are untouched.
        foreach (self::SEED_VARIANTS as $slug => $variants) {
            $service = $this->services->findServiceBySlug($slug);
            if ($service !== null && self::variantsEmpty($service['variants'] ?? null)) {
                $this->services->updateVariantsAndRules(
                    (int) $service['id'],
                    $variants,
                    self::SEED_RULES[$slug] ?? null,
                );
            }
        }

        // ---- Manual birth certificate clone service ------------------------
        // Separate slug from seeded mock 'birth-certificate-clone' (NID-based).
        $manualCloneSlug = 'birth-certificate-manual-clone';
        if (!isset($existingServiceSlugs[$manualCloneSlug]) && isset($catIds['birth-registration'])) {
            $this->services->createService([
                'category_id' => $catIds['birth-registration'],
                'name' => 'জন্ম নিবন্ধন সনদ ক্লোন (ম্যানুয়াল)',
                'slug' => $manualCloneSlug,
                'description' => 'জন্ম নিবন্ধন সনদের ক্লোন/ডুপ্লিকেট তৈরি করুন। সব তথ্য ম্যানুয়ালি দিয়ে PDF ডাউনলোড করুন।',
                'icon' => 'refresh-cw',
                'badge' => null,
                'service_type' => 'manual',
                'form_fields' => [
                    ['name' => 'registration_number', 'required' => true, 'label' => 'জন্ম নিবন্ধন নম্বর'],
                    ['name' => 'birth_date', 'required' => true, 'label' => 'জন্ম তারিখ'],
                    ['name' => 'name_bn', 'required' => true, 'label' => 'নাম (বাংলা)'],
                    ['name' => 'name_en', 'required' => true, 'label' => 'Name (English)'],
                    ['name' => 'father_name_bn', 'required' => true, 'label' => 'পিতার নাম (বাংলা)'],
                    ['name' => 'father_name_en', 'required' => true, 'label' => 'Father (English)'],
                    ['name' => 'mother_name_bn', 'required' => true, 'label' => 'মাতার নাম (বাংলা)'],
                    ['name' => 'mother_name_en', 'required' => true, 'label' => 'Mother (English)'],
                    ['name' => 'district_bn', 'required' => true, 'label' => 'জেলা (বাংলা)'],
                    ['name' => 'district_en', 'required' => true, 'label' => 'District (English)'],
                    ['name' => 'permanent_address_bn', 'required' => true, 'label' => 'স্থায়ী ঠিকানা (বাংলা)'],
                    ['name' => 'permanent_address_en', 'required' => true, 'label' => 'Permanent Address (English)'],
                ],
                'price' => 0.00,
                'status' => 'active',
                'sort_order' => 101,
            ]);
            $created++;
        }

        // ---- Retire superseded slugs ---------------------------------------
        foreach (self::LEGACY_CATEGORY_SLUGS as $slug) {
            if (isset($existingCategorySlugs[$slug])) {
                $this->services->updateCategory((int) $this->db
                    ->createCommand('SELECT [[id]] FROM {{%service_category}} WHERE [[slug]] = :s')
                    ->bindValue(':s', $slug)
                    ->queryScalar(), ['status' => 'inactive']);
            }
        }

        $legacyServices = ['tin-certificate', 'nid-copy', 'instant-nid-server-copy', 'voter-search', 'demo-digital-pack'];
        foreach ($legacyServices as $slug) {
            $service = $this->services->findServiceBySlug($slug);
            if ($service !== null) {
                $this->services->updateService((int) $service['id'], ['status' => 'inactive']);
            }
        }

        $io->success(sprintf(
            'Users: %s. Catalog: %d services present, %d newly added, %d categories.',
            $usersExist ? 'kept' : 'seeded (admin/Admin1234! superadmin, demo/Demo1234! customer)',
            count($existingSlugs) + $created,
            $created,
            count($catIds),
        ));
        return Command::SUCCESS;
    }

    /** NULL / empty string / "[]" ΓÇö i.e. nothing user-defined is stored yet. */
    private static function variantsEmpty(mixed $raw): bool
    {
        if ($raw === null || $raw === '') {
            return true;
        }
        $decoded = is_string($raw) ? json_decode($raw, true) : $raw;
        return !is_array($decoded) || $decoded === [];
    }
}
