<?php

declare(strict_types=1);

use App\Notification\Channel\FcmChannel;
use App\Notification\Channel\TelegramChannel;
use App\Notification\Channel\WhatsAppChannel;
use App\Notification\Channel\WebPushChannel;
use App\Notification\NotificationManager;
use App\Notification\QueueRepository;
use App\Notification\TemplateRenderer;
use App\Repository\AppReleaseRepository;
use App\Repository\BotConnectionRepository;
use App\Repository\DeviceRepository;
use App\Repository\RoleRankRepository;
use App\Service\AppReleaseService;
use App\Service\BdrisClient;
use App\Service\PermissionService;
use App\Service\ScraperApiService;
use App\Twig\PermissionExtension;
use App\Service\EmailSender;
use App\Service\ImageUploadStorage;
use App\Service\PasswordResetService;
use App\Repository\SettingsRepository;
use App\Service\DeliverableStorage;
use App\Service\OrderWindowService;
use App\Service\ReceiptStorage;
use App\Service\TwaAssetLinks;
use Psr\Http\Client\ClientInterface;
use Psr\Http\Message\RequestFactoryInterface;
use Psr\Http\Message\UriFactoryInterface;
use Symfony\Component\HttpClient\Psr18Client;

return [
    // PSR-18 HTTP client (Symfony)
    ClientInterface::class => static fn (): ClientInterface => new Psr18Client(),
    // PSR-17 factories (RequestFactoryInterface, UriFactoryInterface) are defined in config/web/di/psr17.php for web context

    // ScraperAPI service for web scraping
    ScraperApiService::class => static fn (
        ClientInterface $client,
        RequestFactoryInterface $requestFactory,
        UriFactoryInterface $uriFactory,
    ): ScraperApiService => new ScraperApiService(
        $client,
        $requestFactory,
        $uriFactory,
        $_ENV['SCRAPERAPI_KEY'] ?? '',
    ),

    // BDRIS keeps its captcha session in cookies, and the storage directory
    // lives under runtime/, outside the web root, so the container cannot
    // infer it. The client itself uses cURL; no PSR-18 plumbing is involved.
    BdrisClient::class => static fn (): BdrisClient => new BdrisClient(BdrisClient::storageDir()),

    // `ReceiptStorage` takes a filesystem path, which the container cannot infer,
    // so it is built through its own factory rather than autowired.
    ReceiptStorage::class => static fn (): ReceiptStorage => ReceiptStorage::fromProjectRoot(),

    // Same reason: the deliverable directory lives outside the web root, so the
    // container cannot infer the path.
    DeliverableStorage::class => static fn (): DeliverableStorage => DeliverableStorage::fromProjectRoot(),

    // Same reason for ordinary user-supplied images: `web/image-uploads/` sits
    // outside the document root, so the container cannot infer the path.
    ImageUploadStorage::class => static fn (): ImageUploadStorage => ImageUploadStorage::fromProjectRoot(),

    // And the same again for self-hosted APKs: `web/releases/` sits outside
    // the document root, so the container cannot infer the path. The
    // repository autowires.
    AppReleaseRepository::class => AppReleaseRepository::class,
    AppReleaseService::class => static fn (AppReleaseRepository $r): AppReleaseService => AppReleaseService::fromProjectRoot($r),

    // The TWA association document is two environment values — the canonical
    // origin and the app's signing certificates — so there is nothing for the
    // container to infer. Built from the environment, exactly as
    // AppReleaseService reads its own configuration.
    TwaAssetLinks::class => static fn (): TwaAssetLinks => TwaAssetLinks::fromEnv(),

    // The order window is three rows in `site_setting`, so there is no
    // constructor argument the container could infer. The repository autowires;
    // the service reads the rows itself.
    OrderWindowService::class => static fn (SettingsRepository $s): OrderWindowService => OrderWindowService::fromSettings($s),

    // Notification stack: repositories autowire; channels are plain classes.
    QueueRepository::class => QueueRepository::class,
    DeviceRepository::class => DeviceRepository::class,
    BotConnectionRepository::class => BotConnectionRepository::class,
    RoleRankRepository::class => RoleRankRepository::class,
    PermissionService::class => static fn (RoleRankRepository $r): PermissionService => new PermissionService($r),
    PermissionExtension::class => static fn (PermissionService $p): PermissionExtension => new PermissionExtension($p),
    TemplateRenderer::class => TemplateRenderer::class,
    NotificationManager::class => NotificationManager::class,
    FcmChannel::class => FcmChannel::class,
    TelegramChannel::class => TelegramChannel::class,
    // WhatsApp reaches the accounts that live on a phone number and never
    // install anything. Meta Cloud API only — see the channel's docblock for
    // why the unofficial libraries are ruled out.
    WhatsAppChannel::class => WhatsAppChannel::class,
    // Web Push reaches the browsers that never install the app — including
    // every admin, who works from a browser rather than from the APK. It is a
    // plain class with two repository dependencies, so the container would
    // autowire it; it is listed for the same reason as the two above, so the
    // set of notification channels is one readable list.
    WebPushChannel::class => WebPushChannel::class,

    // Password recovery. Listed rather than left to autowiring for the same
    // reason as the channels above: the reset flow's dependencies are the
    // three delivery drivers plus the throttle, and having them named here is
    // what makes "which channels can a reset go out on" answerable by reading
    // one file.
    EmailSender::class => EmailSender::class,
    PasswordResetService::class => PasswordResetService::class,
];
