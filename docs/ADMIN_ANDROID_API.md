# Alif Tools Admin Android — API Contract

Base URL: `https://<host>` (from `BuildConfig`/local properties — never hardcoded, never a secret).
Transport: HTTPS only. Auth: `Authorization: Bearer <selector>.<verifier>` (except the login endpoint).

> **CSRF (`src/Web/CsrfMiddleware.php`):** validation is skipped when a request carries an `Authorization: Bearer …` header. A machine client keeps no session cookie (OkHttp sends none), and a cross-site HTML form cannot set custom headers — nor can a cross-origin fetch, since the app sends no CORS headers — so the exemption cannot be reached by the forgeries CSRF exists to stop. Login, holding no token yet, sends a proof-of-origin value (`Bearer android-admin`); `/api/auth/*` never reads the header for its own logic. Cookie-carrying browser requests still require `_csrf`. A request that fails the check is answered `422` by `CsrfFailureHandler`, with the normal `{success, message, data, errors}` envelope on `/api/*` and a Bengali "session expired" page with a reload link for a browser form post — the submitted body is never read or echoed back. Covered by `tests/Functional/ApiCsrfCest.php`.

> **Credential hygiene:** `GET /api/admin/users` and `GET /api/admin/staff` strip `password_hash`/`remember_token` from the `SELECT *` rows before they become JSON (asserted in `AdminApiTest`).

## Envelope (every response — `src/Service/Api.php`)

```json
{ "success": true, "message": "...", "data": { } }
```

```json
{ "success": false, "message": "...", "errors": { }, "data": { } }
```

> **Client quirk:** `Api::fail()` puts `$errors` in **both** `data` and `errors`. Read `errors`.

**Status codes:** 200 ok · 400 business/validation failure · 401 `Api::unauthorized()` (invalid/expired/revoked presented token — no session fallback) · 403 `Api::forbidden()` (role check failed) · 404 unknown route/row · 422 validation failure (empty/wrong body before per-action checks) · 429 login throttle (AuthThrottle, 5 attempts / 300 s, T1.3).

---

## 1. Auth — `POST /api/auth/{action}` (`src/Web/Api/AuthApiAction.php`)

### `POST /api/auth/login`
Request: `{ "identifier": "username or phone", "password": "..." }`
Response 200:
```json
{
  "success": true,
  "data": {
    "token": "<selector>.<verifier>",
    "refresh": "<selector>.<verifier>",
    "expires_at": "datetime",
    "user": { "id": 1, "username": "admin", "phone": "...", "balance": "5000.00", "role": "admin" }
  }
}
```
Errors (string message): unknown identifier · deleted account · wrong password · disabled account. Throttled per identifier (5 attempts / 300 s, `AuthThrottle`). Logs `auth.api_token_issued`.

### `POST /api/auth/refresh`
Header: `Authorization: Bearer <refresh token>` → rotates: the presented refresh token is revoked, a new pair is returned (same shape as login). The refresh token is sent in the Authorization header, not in a JSON body.

### `POST /api/auth/logout`
Request: `Authorization: Bearer <access token>` → revokes the presented token.

**Android handling:** on 401 from any API call → attempt one refresh → retry the original request once → if refresh fails, clear the secure store and return to Login.

---

## 2. Admin API — group `AdminMiddleware` (`config/common/routes.php`)

All require `canAccessAdmin()` (role ∈ admin/staff/superadmin). Individual actions re-check (noted below).

### `GET /api/admin/dashboard` — `AdminDashboardApiAction`
```json
{ "userCount": 0, "categoryCount": 0, "serviceCount": 0,
  "txStats": {}, "openOrders": 0, "recentLogs": [ ...8 rows ],
  "topupStats": {}, "unresolvedCount": 0, "unresolvedAmount": "0.00" }
```
All values are live database aggregates — no client-side computation.

### `GET /api/admin/users` — `AdminUsersApiAction`
Query: `page` (default 1), `q` (searches full_name/username/phone/email), `sort` ∈ `UserRepository::SORTABLE` [id, full_name, username, balance, role, status, last_login_at, created_at], `dir` (asc/desc), `trashed` (0/1).
Response: `{ rows: [...], total, page, perPage: 15, trashedCount }`.

### `POST /api/admin/users` — same action
Body field `do`:
- `create` — `{username: /^[a-zA-Z0-9._-]{3,32}$/, phone: /^01[3-9][0-9]{8}$/, password: ≥8 chars, role: user|staff|admin}` (superadmin is NOT creatable here — CLI only).
- `toggle` — `{id}` — flips status active/disabled.
- `role` — `{ "user_id": <int>, "role": "user"|"staff"|"admin" }` (server reads `user_id`, not `id`).
- `reset` — `{id}` → returns one-time `temporary_password` (14 chars, unambiguous alphabet). Show it once; force the user to copy it.
- `delete` — `{id}` — soft delete; **server forbids** self-delete and deleting role=admin rows.
- `restore` — `{id}` · `restore_all`.

### `GET /api/admin/orders` — `AdminOrdersApiAction`
Query: `page`, `scope` ∈ all|mine|taken, `sort` ∈ `ServiceOrderRepository::SORTABLE`, `dir`, `q`.
Response: `{ rows: [...adminList with claimedBy...], total, page, perPage: 20, openOrders: [...] }`.

### `POST /api/admin/orders` — bulk settle
Body: `{ do: "bulk_status", ids: [int], status }` → `BulkJobService::enqueueSettle` (validated against `StatusPresenter::isRequestStatus`, capped at `ServiceRequestAdminService::BULK_LIMIT`, chunked at `BULK_CHUNK_SIZE`=25). Returns job acceptance; **settle is async** — poll `GET /api/admin/orders` for progress. The job runs with the requester's rebuilt identity; refunds/notifications/audit logs are handled inside the service.

### `GET /api/admin/topups` — `AdminTopupsApiAction`
Query: `page`, `status` ∈ pending|review|approved|rejected, `q` (username/phone/reference/sender/receipt). Unresolved rows (review before pending) float to the top. `perPage: 20`.

### `GET /api/admin/recharges/{id}` — `AdminRechargesApiAction`
Returns the topup row.

### `POST /api/admin/recharges/{id}`
Body: `{ do: "approve" }` → `TopupService::approve` (idempotent via `OPEN_STATUSES` gate; credits ledger first, then stamps the row; dispatches TOPUP_APPROVED; referral bonus side-effects are no-op-safe).
Body: `{ "do": "reject", "note": "<non-empty reason (shown to the user)>" }` → `TopupService::reject` (field is `note`, not `reason`).

### `GET /api/admin/withdraws` — `AdminWithdrawsApiAction` (**superadmin only** — 403 otherwise)
Query: `page`, `status` ∈ pending|review|approved|rejected, `q`.
Response: `{ rows: [...adminList with admin_balance...], total, page, perPage: 20, stats }` — `stats` from `AdminWithdrawRepository::stats()`.

### `POST /api/admin/withdraws/{id}` — **NEW (Phase 3)** — superadmin only
Body:
```json
{ "do": "approve" }
```
```json
{ "do": "reject", "reason": "non-empty reason (shown to the admin)" }
```
Behavior (delegates to `src/Service/AdminWithdrawService.php`):
- `approve` — refuses self-approval (`reviewer->id === admin_id`); idempotent (`reviewed_by IS NULL AND status IN (pending,review)` gate — a second approve is a safe no-op); dispatches `ADMIN_WITHDRAW_APPROVED`; logs `withdraw.approved`. Money was **held at request time** (balance debited on creation), so approval records the payout decision.
- `reject` — requires non-empty `reason`; refunds the admin via `LedgerService::creditAdmin` (TYPE_WITHDRAW_REFUND) **before** stamping the review, so a failed reject cannot lose the refund; dispatches `ADMIN_WITHDRAW_REJECTED`.
Response: `{ success: true, data: { ...fresh withdrawal row via findById... } }`.
Errors: 403 non-superadmin · 400 business refusal (self-approval, already reviewed, missing reason) with message.

### `GET /api/admin/staff` — `AdminStaffApiAction` (permission `admin-staff` read; `user` role gets 403)
Query: `page`, `q`. `perPage: 20`. `password_hash`/`remember_token` stripped. Superadmins listed first (`paginateStaff`).

### `GET /api/admin/settings` — `AdminSettingsApiAction` (**superadmin only**)
Returns `SettingsRepository::all()` — defaults merged with `site_setting` rows. Keys are whitelisted (`SettingsRepository::KEYS`) with types text|url|multiline|number|checkbox, e.g. `site_tagline`, `contact_email`, `topup_min_amount` (10), `topup_max_amount` (100000), `topup_receipt_required` (checkbox), `wallet_bkash/nagad/rocket`, `referral_enabled`, `referrer_bonus_amount`, `order_window_enabled/start/end`, `maintenance_enabled` (checkbox) + `maintenance_message`.

### `POST /api/admin/settings`
Body: whitelisted keys only. Server validates: URL keys via `isSafeUrl` (http/https), email/phone formats, topup min/max > 0, referral bonuses 0–100000, `min ≤ max` thresholds, `maintenance_message` ≤ 300 chars; checkbox keys handled explicitly; unsafe URLs silently dropped. `putMany(body, identity->id)` records `updated_by`.

`maintenance_enabled = 1` closes the public site (see `App\Web\MaintenanceMiddleware`): every non-admin path answers 503 with `maintenance_message` as JSON, while `/admin` and `/api/admin/*` — this endpoint included — stay reachable, so the app can always switch it back off. Unchecking it (or omitting the key, as a form does) reopens the site.

### `GET /api/admin/logs` — `AdminLogsApiAction`
Query: `page`, `perPage` (≤25), `q` (searches action/description/ip_address). Response: `{ rows, total, page, perPage, q }` from `ActivityLogRepository::all()` (newest first).

### `GET /api/admin/notifications` — `AdminNotificationsApiAction`
Query: `page`, `status` ∈ queued|processing|sent|dead. Response: `{ rows, total, page, perPage: 20, stats: QueueRepository::stats() }`.

### `POST /api/admin/notifications/{id}/{action}` — `AdminNotificationsApiAction` (T1.1)
Unified route: `retry` requeues a dead-letter row; `delete` removes it. Unknown `action` → `400` `{ success: false, message: "Unknown notification action." }`.

### `GET /api/admin/role-hierarchy` — `AdminRoleHierarchyApiAction` (permission `admin-role-hierarchy`; superadmin in practice)
Response `{ ranks, defaultRanks }` — `ranks` sorted descending, keys `superadmin|admin|staff|user`, `defaultRanks` = `{superadmin:100, admin:50, staff:25, user:10}` (`RoleRankRepository::DEFAULT_ROLE_RANK`).

### `POST /api/admin/role-hierarchy` — same action (permission `admin-role-hierarchy-update`)
- `do=save_ranks` — `{ superadmin, admin, staff, user }` integers `0..1000`; server applies the `role` default for a missing key; invalid → `400`. Logs `admin.role_hierarchy_updated`.
- `do=reset` — resets all ranks to defaults. Logs `admin.role_hierarchy_reset`.
Both return `{ message }`.

### `GET /api/admin/permissions-matrix` — `AdminPermissionsMatrixApiAction` (permission `admin-permissions-matrix`; superadmin)
Response `{ matrix, ranks, categories }` — `matrix[role][category][action] = bool`, `ranks` sorted descending, `categories` = `PermissionService::getCategories()` (`category key -> Bengali label`).

### `GET/POST /api/admin/categories` — `AdminCategoriesApiAction` (permission `admin-categories`, granular `admin-categories-create|update|delete`)
- `do=create` — `{name, slug?, icon?, description?, accent?, sort_order?}` (slug auto-derived from name).
- `do=update` — `{id, name, icon?, description?, accent?, sort_order?, status?}`; `status` `active|inactive`. Note: `slug` is **not** updated.
- `do=toggle`, `do=delete`.
Category field `accent` defaults `blue`, `icon` `grid`.

---

## 1A. Recharges / Receipts — `AdminRechargesApiAction`

### `GET /api/admin/recharges/{id}/receipt` — `AdminRechargeReceiptApiAction`
Streams the stored receipt bytes (raw bytes, no JSON envelope — deliberate). Auth: `Authorization: Bearer <token>`. `404` when the topup has no `receipt_path` or the file is gone. Headers `Content-Type: receipt_mime`, `X-Content-Type-Options: nosniff`, `Cache-Control: private, no-store`.

### `POST /api/admin/staff` — `AdminStaffApiAction` body `do=reset` (superadmin) → one-time temporary password. Non-staff rows rejected.

### Withdraws claim / release — `AdminWithdrawsApiAction`
`POST /api/admin/withdraws/{id}` `do ∈ {claim, release, approve, reject}`. `claim` holds row against the caller; `release` hands it back; `approve`/`reject` already documented above. Approval of one's own request forbidden.

### Firebase login — `POST /api/auth/firebase` (`FirebaseAuthAction`)
`Authorization: Bearer <Firebase ID token>`. Verifies ID token, reuses user by phone/email, issues the same `{token, refresh, expires_at, user}` envelope as password login. Throttled + logged like password login.

### `POST /api/auth/logout` — header only
`Authorization: Bearer <access token>` revokes the presented token. No body (earlier drafts named a body — it is a header).

---

## 3. Device / FCM API (`ApiAuthMiddleware`: bearer OR session)

### `POST /api/devices` — `DeviceApiAction`
`{ "token" (FCM token, not `device_token`), "platform": "android"|"ios" (default `android`), "device_name", "app_version" }` → idempotent `DeviceRepository::upsert` (a token moving devices re-points the owner). Call from `FirebaseMessagingService.onNewToken` and on login.

### `GET /api/devices` — the user's registered devices.
### `DELETE /api/devices/{id}` — remove a device registration.

Admin-targeted push requires **no new backend**: `NotificationManager` already fans out staff/admin events to each staff-role user's active device tokens; the admin app registers its token under the admin's own user id.

## 4. Update check — `GET /api/app/version` (`AppVersionApiAction`)
Unauthenticated on purpose. Query: `version_code` (default 0), `platform` (default `android`), `channel` (`twa` default | `admin`; unknown → 400 "Unknown release channel.").
Returns the newest published release for the channel: `{ version_code, version_name, min_version_code, release_notes, sha256, published_at, size_bytes, download_url }`, with `download_url` = `/app/apk` (twa) or `/app/apk?channel=<channel>` (admin). `minVersionCode()` returns 0 when nothing is published (an unpublished release must not brick old apps). APK bytes served via `GET /app/apk` (same `channel`).

> **Distribution note:** if the admin APK shares the `app_release` table, publish it as a distinct row and verify `min_version_code` semantics so neither app is forced to update into the other's APK. Recommended: separate distribution channel/endpoint for the admin app (open decision in the architecture doc).

## 5. Web push (not needed by the native admin app, listed for completeness)
`GET /api/push/key` (VAPID public key), `POST /api/push/subscribe|unsubscribe` (OptionalAuthMiddleware) — browser push only.

---

## Android error-handling matrix

| HTTP | Meaning | App behavior |
|---|---|---|
| 200 | success | render `data` |
| 400 | business/validation failure | show `message` (+ `errors` map on fields) |
| 401 | token invalid/expired/revoked | refresh once → retry → else logout to Login |
| 403 | role/permission insufficient (incl. user-action denials) | show "permission required" notice; hide the screen |
| 404 | unknown route/row | error state with retry |
| 422 | validation failure (empty/wrong body before per-action checks) | show `message` + field errors |
| 429 | login throttle (5 attempts / 300 s) | show the message; no bypass |
| no network | — | offline state, no writes queued |
