# PHASE 1 — Baseline Audit Report (Read-Only)

**Repository:** `G:\Web\allseba-online` | **Branch:** `main` @ `f9e1567` | **Android Admin:** `android-admin/`

## 1. Repository Baseline
| Item | Status |
|------|--------|
| Current branch | `main` (tracking `origin/main`) |
| HEAD commit | `f9e1567 fix: proguard-rules - add dontwarn for missing Tink/Google API client classes` |
| Working tree | **Dirty** — untracked: `.commandcode/`, `docs/superpowers/`, `keystore_base64.txt` |
| Build tool | Gradle 8.13.2 (Kotlin DSL), AGP 8.13.2, Kotlin 2.0.20 |
| Target JDK | 17 (CI) / 21 (Android Studio JBR) — **local machine default is Java 8** ⚠️ |

---

## 2. Critical Findings (Security / Data Integrity / App Launch)

| # | Finding | File / Evidence | Severity |
|---|---------|----------------|----------|
| **C1** | **Real keystore base64 committed in repo root** — `keystore_base64.txt` (3,684 bytes, PKCS#12/JKS header `MIIKxgIBAzCCCnAGCSqGSIb3DQEBA...`) is **NOT in `.gitignore`**. If pushed, release signing key is exposed. | `keystore_base64.txt`; `.gitignore` lacks entry | 🔴 **Critical** |
| **C2** | **`SessionTimeoutHandler` logic broken** — `while(true)` loop calls `onActivity()` *inside* the `delay(SESSION_TIMEOUT_MILLIS/10)` block, resetting the timer **every ~9 seconds unconditionally**. Actual user activity is never detected; session never expires. | `SessionTimeoutHandler.kt:57-67` | 🔴 **Critical** |
| **C3** | **`QuickActions` composable defined but NEVER RENDERED** — `DashboardScreen.kt` declares `QuickActions()` (L522-646) with 8 navigation buttons, but the `LazyColumn` (L130-200) only shows update card + metric grid. Dashboard has **zero navigation affordances** to feature screens. | `DashboardScreen.kt:130-200, 522-646` | 🔴 **Critical** |

---

## 3. High Findings (Feature Incomplete / Broken Workflow)

| # | Finding | File / Evidence | Severity |
|---|---------|----------------|----------|
| **H1** | **Recharge search silently broken** — `AdminApiService.kt:113` sends `q` param; backend `AdminTopupsApiAction.php` **ignores it** (M1 from backend audit). `RechargesScreen.kt:68` has `showSearch = false`. | Backend + Android mismatch | 🟠 **High** |
| **H2** | **Notifications search disabled** — `NotificationsScreen.kt:71` `showSearch = false`; only status filter. | `NotificationsScreen.kt` | 🟠 **High** |
| **H3** | **Staff screen is read-only** — `StaffScreen.kt` only offers password reset. No create/update/delete/role-change. Backend `AdminStaffApiAction` only exposes `do=reset`. | `StaffScreen.kt`, `AdminStaffApiAction.php` | 🟠 **High** |
| **H4** | **Settings screen renders ALL keys unsafely** — `SettingsScreen.kt:98-105` iterates `state.values` (full map from backend). Dangerous keys (payment gateway secrets, FCM server keys, DB credentials if leaked) editable by any superadmin with no validation/confirmation. | `SettingsScreen.kt`, `AdminSettingsApiAction.php:39-120` | 🟠 **High** |
| **H5** | **SessionTimeoutHandler defined but UNUSED** — Not injected in `MainActivity`, not hooked to any UI event. 15-min idle logout **does not work**. | `SessionTimeoutHandler.kt`, `MainActivity.kt` | 🟠 **High** |
| **H6** | **BiometricHelper exists but UNWIRED** — `BiometricHelper.kt` ready, but `MainActivity` never calls `showPrompt()` on app start or before sensitive ops (approve/reject withdrawals, delete user, bulk settle, settings save). | `MainActivity.kt`, `BiometricHelper.kt` | 🟠 **High** |
| **H7** | **Dashboard update dialog non-dismissible** — `DashboardScreen.kt:175` `onDismissRequest = {}` on required-update dialog. User **cannot dismiss** if they don't want to update. | `DashboardScreen.kt:175` | 🟠 **High** |
| **H8** | **No pull-to-refresh on any list** — `PagedListView` has toolbar refresh button but no `SwipeRefresh` / `pullToRefresh` modifier. | `PagedListView.kt` | 🟠 **High** |

---

## 4. Medium Findings (Usability / Consistency / Maintainability)

| # | Finding | File / Evidence | Severity |
|---|---------|----------------|----------|
| **M1** | **Logs screen has no filter chips** — only search box. No date range, action type, or actor filter. | `LogsScreen.kt` | 🟡 **Medium** |
| **M2** | **Hardcoded Bengali strings everywhere** — No string resources (`strings.xml` only has `app_name`), no localization infrastructure. | All screen files | 🟡 **Medium** |
| **M3** | **Deprecated `Divider` used** — `LoginScreen.kt:316,323` use `Divider` (renamed to `HorizontalDivider`). | `LoginScreen.kt` | 🟡 **Medium** |
| **M4** | **Lint build failed** — `gradlew :app:lintDebug` crashed with truncated error output. Need `--stacktrace`. | CI/local | 🟡 **Medium** |
| **M5** | **Empty state text hardcoded in `PagedListView`** — "খুঁজে পাওয়া যায়নি" (L87) not configurable per screen. | `PagedListView.kt:87` | 🟡 **Medium** |
| **M6** | **`deviceToken` non-null in model but backend omits it** — `ApiModels.kt:182` `deviceToken: String` (non-null) but `DeviceRepository.php` selects no token column (M3 from backend audit). | `ApiModels.kt`, `DeviceRepository.php` | 🟡 **Medium** |
| **M7** | **`DELETE /api/devices/{id}` typed as `ApiResponse<Unit>` but returns `{deactivated: bool}`** — M4 from backend audit. | `AdminApiService.kt:193` | 🟡 **Medium** |

---

## 5. Low Findings (Polish / Technical Debt)

| # | Finding | File / Evidence | Severity |
|---|---------|----------------|----------|
| **L1** | `SessionTimeoutHandler` conservative reset every 9s in loop | `SessionTimeoutHandler.kt:61` | 🔵 **Low** |
| **L2** | `NotificationRetryHandler` stores JSON in DataStore (not type-safe) | `NotificationRetryHandler.kt` | 🔵 **Low** |
| **L3** | No Android resource `strings.xml` for Bengali/English switching | `res/values/strings.xml` | 🔵 **Low** |
| **L4** | `build.gradle.kts` has `versionCode = 1`, `versionName = "1.0.0"` — no monotonic bump evidence | `app/build.gradle.kts` | 🔵 **Low** |
| **L5** | Unit tests: 35 tests pass (4 test classes) but mostly cached | `build/reports/tests/...` | 🔵 **Low** |

---

## 6. Verified Working (Green)

| Area | Status | Evidence |
|------|--------|----------|
| Compile (debug) | ✅ | `gradlew :app:compileDebugKotlin` — BUILD SUCCESSFUL |
| Unit tests (fresh) | ✅ | 35 tests, 0 failures (AuthInterceptor, AuthFlow, ApiParsing, AdminRepository, DashboardViewModel) |
| API contract alignment | ✅ | Backend audit shows **no missing endpoints**; Android request fields match backend (earlier `ids[]`, `note`, `user_id`, header refresh issues already fixed) |
| Auth flow | ✅ | Login, refresh (1 retry), logout (revokes both tokens), Firebase phone sign-in (optional) |
| Token storage | ✅ | `EncryptedSharedPreferences` + Android Keystore (AES256) — **already implemented** (not deferred) |
| Network security | ✅ | `network_security_config.xml` permits only localhost cleartext; production HTTPS enforced |
| FCM integration | ✅ | `AlifAdminFirebaseMessagingService`, token registration, retry queue |
| CI workflow | ✅ | `.github/workflows/android-admin-build.yml` — lint/test/debug/release + keystore decode from secrets |
| ProGuard/R8 | ✅ | Rules present for Retrofit, Gson, Hilt, Firebase, Compose, Tink |

---

## 7. Test Results (Fresh Run with `--rerun-tasks`)

```
com.aliftools.admin.data.api.AuthFlowIntegrationTest:        2 tests ✅
com.aliftools.admin.data.api.AuthInterceptorTest:           4 tests ✅
com.aliftools.admin.data.model.ApiParsingTest:             10 tests ✅
com.aliftools.admin.data.repository.AdminRepositoryTest:    15 tests ✅
com.aliftools.admin.ui.viewmodel.DashboardViewModelTest:     4 tests ✅
──────────────────────────────────────────────────────────
Total: 35 tests, 0 failures, 0 errors, 0 skipped
```

---

## 8. Build & CI Status

| Check | Command | Result |
|-------|---------|--------|
| Debug compile | `gradlew :app:compileDebugKotlin` | ✅ SUCCESS |
| Unit tests (fresh) | `gradlew :app:testDebugUnitTest --rerun-tasks` | ✅ 35 PASS |
| Lint (debug) | `gradlew :app:lintDebug` | ❌ FAILED (truncated error, needs `--stacktrace`) |
| Debug APK assemble | Not yet run | ⏳ Pending |
| Release APK assemble | Not yet run | ⏳ Pending (needs keystore secrets) |

---

## 9. Documentation Drift (from `docs/ADMIN_ANDROID_AUDIT.md`)

The audit doc is **stale** vs current code:
- Claims tokens stored in plain DataStore → **FALSE** (now `EncryptedSharedPreferences`)
- Claims biometric deferred → **PARTLY TRUE** (helper exists but unwired)
- Claims compile errors in `NotificationRetryHandler`/`DashboardScreen` → **FALSE** (current code compiles)
- Claims `Alignment` import missing → **FALSE** (imported correctly in `DashboardScreen.kt:20`)

---

## 10. Summary & Next Gate

**Phase 1 complete.** Ready for **PHASE 2 — Complete Screen, Route & Link Audit** (navigation + interaction trace), followed by **PHASE 3 — Page-by-Page UI Completion** and **PHASE 4 — API/Backend Integration**.

### Approval Required Before Implementation

| Blocker | Must Resolve Before Code Changes |
|---------|----------------------------------|
| **C1** | Remove `keystore_base64.txt` from repo (add to `.gitignore`, purge history if pushed) |
| **C2** | Rewrite `SessionTimeoutHandler` with proper activity detection (or remove if unused) |
| **C3** | Wire `QuickActions` into `DashboardScreen` LazyColumn |

**Recommendation:** Fix C1 immediately (git history rewrite if needed). C2/C3 are code fixes implementable in PHASE 3.