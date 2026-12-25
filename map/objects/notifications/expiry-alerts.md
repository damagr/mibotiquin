---
type: object
cluster: notifications
universe: live
status: verified
verified: 2026-12-24 @ 1fad896
description: Daily expiry worker, notification builder/actions and immediate recheck
entity: app/src/main/java/com/mibotiquin/notifications/ExpiryCheckWorker.kt
---

# Expiry alerts

`ExpiryCheckWorker` scans all products for SOON/CRITICAL/EXPIRED, decides which deserve a notification, posts one individual notification or one summary, and records per-product state in `PreferencesManager`.

## Why this shape

Two triggers (`ExpiryCheckWorker.kt:13-20`): any worsening of status always notifies and resets silence; otherwise a monthly calendar anchor notifies on/after `notifDayOfMonth` if the last notice was in an earlier month, unless silenced by "Silenciar aviso". The worker is scheduled daily at `notifHour` (`MiBotiquinApplication.kt:54-74`) and the month/day gate is evaluated inside `runCheck` (`ExpiryCheckWorker.kt:58-78`). Empty products are deliberately excluded (only quantity = 0 UI concern).

## Shape

- Single affected product → `ExpiryNotificationHelper.notifyExpiry`; ≥2 → `notifySummary` with names + cabinet (`ExpiryCheckWorker.kt:80-88`, `ExpiryNotificationHelper.kt:38-151`).
- Actions on individual notification: "Eliminar" deletes the product and clears its state; "Silenciar aviso" silences it (`ExpiryNotificationHelper.kt:69-103`, `ProductActionReceiver.kt:14-42`).
- Tapping notification opens `MainActivity` with `EXTRA_OPEN_EXPIRING` → `AppNavHost` navigates to `expiring` (`MainActivity.kt:46-49`, `AppNavHost.kt:189-198`).
- Channel `expiry_alerts` created in `Application.onCreate` (`MiBotiquinApplication.kt:31-34`, `ExpiryNotificationHelper.kt:26-35`).
- Also run immediately after import or local receive (`HomeViewModel.kt:423-429`, `LocalTransfer.kt:81-85`).

Citations: `app/src/main/java/com/mibotiquin/notifications/ExpiryCheckWorker.kt:42`, `app/src/main/java/com/mibotiquin/notifications/ExpiryNotificationHelper.kt:38`, `app/src/main/java/com/mibotiquin/notifications/ProductActionReceiver.kt:12`

## Connected to

- **owns:** notification channel, PendingIntents, per-product `notifState`.
- **owned-by:** scheduled from [app wiring](../platform/app-wiring.md); user-triggered silence/delete in `HomeViewModel.silenceProducts` / `deleteProducts` (`HomeViewModel.kt:544-566`).
- **joins:** [ExpiryStatus](../inventory/expiry-status.md); [device preferences](device-preferences.md); `ExpiringProductsScreen`.
- **looks-like-but-is-not:** `AutoBackupWorker` shares `notifications/` package but does backup export, not alerts.

## If you change this

- **Hits:** [device preferences](device-preferences.md) state format; `ExpiryCheckWorker.runCheck` callers; `MainActivity` intent handling / `AppNavHost`; manifest `POST_NOTIFICATIONS` and broadcast receiver registration if actions change.
- **Does not hit:** Room schema; backup JSON; `ExpiryLogicTest` (test covers status rules only).

## Surfaces

| Surface | Role |
|---|---|
| WorkManager daily | runs `runCheck` |
| Android notification shade | displays actions |
| `ProductActionReceiver` | writes delete/silence |
| `MainActivity` / `AppNavHost` | deep-opens expiring screen |

## Discrepancy to verify

`ProductActionReceiver` is not declared in `app/src/main/AndroidManifest.xml` (no `<receiver>` entry); notification actions use explicit `PendingIntent.getBroadcast` to it (`ExpiryNotificationHelper.kt:69-89`). Verify delivery on device.

## See

- Source: `app/src/main/java/com/mibotiquin/notifications/ExpiryCheckWorker.kt`
