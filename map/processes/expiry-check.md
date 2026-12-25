---
type: process
status: verified
verified: 2026-12-24 @ 1fad896
description: Daily worker scans products, applies monthly/worsening rules, notifies, handles actions
consumes:
  - ../objects/inventory/expiry-status.md
  - ../objects/inventory/product.md
  - ../objects/notifications/device-preferences.md
  - ../objects/notifications/expiry-alerts.md
produces:
  - ../objects/notifications/expiry-alerts.md
  - ../objects/notifications/device-preferences.md
---

# Expiry check

Daily WorkManager run that turns product statuses into notifications and records what was already announced.

## Input → Movement → Output

Input is all products (all cabinets), current status, and preferences (`notifDayOfMonth`, `notifHour`, per-product `notifState`). Movement filters SOON/CRITICAL/EXPIRED and decides each product: notify if never, if status worsened, or if a new month reached the anchor day (unless silenced). Output is one individual notification or one summary plus updated `notifState` records.

## Why this shape

Status changes always notify and reset silence, while unchanged products wait for the monthly anchor; "Silenciar aviso" silences until next worsening (`ExpiryCheckWorker.kt:63-100`). The work is also triggered immediately after imports (`HomeViewModel.kt:420-430`, `LocalTransfer.kt:80-85`).

## Steps

1. Scheduling: `Application.onCreate` enqueues daily `ExpiryCheckWorker` with initial delay to next `notifHour:00` (`MiBotiquinApplication.kt:31-74`); changing the hour replaces it (`HomeViewModel.kt:516-521`).
2. Worker loads all products (`getAllProducts().first()`), filters SOON/CRITICAL/EXPIRED, loads cabinet names (`ExpiryCheckWorker.kt:42-57`).
3. Per product, compare stored `NotifState` status/timestamp/silenced against rules (`ExpiryCheckWorker.kt:58-78`).
4. One product → individual notification with Eliminar/Silenciar aviso actions; multiple → summary inbox style (`ExpiryCheckWorker.kt:80-88`, `ExpiryNotificationHelper.kt:38-151`).
5. Persist new state for notified products; silence is preserved only when status is unchanged (`ExpiryCheckWorker.kt:90-100`).
6. Action buttons: Eliminar deletes product/state/notification; Silenciar aviso sets silenced and cancels notification (`ProductActionReceiver.kt:22-37`).

## If you change this

- **Hits:** [Device preferences](../objects/notifications/device-preferences.md) state format, [ExpiryStatus](../objects/inventory/expiry-status.md), notification helper/extras, `MainActivity` + `AppNavHost` open-expiring handling, manifest permissions/receiver.
- **Does not hit:** Room schema or backup format.

## Surfaces

| Surface | Role |
|---|---|
| WorkManager | daily trigger |
| Notification shade + actions | delivery |
| `ExpiringProductsScreen` | opened from notification |

## Discrepancy to verify

`ProductActionReceiver` is not declared in `app/src/main/AndroidManifest.xml` (checked: no `<receiver>` entry). Verify whether notification actions actually deliver on device.

## See

- Objects: [Expiry alerts](../objects/notifications/expiry-alerts.md), [Device preferences](../objects/notifications/device-preferences.md)
- Source: `app/src/main/java/com/mibotiquin/notifications/ExpiryCheckWorker.kt:42`
