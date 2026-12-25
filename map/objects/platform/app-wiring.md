---
type: object
cluster: platform
universe: live
status: verified
verified: 2026-12-24 @ 1fad896
description: Application, manual DiContainer, WorkManager schedule, MainActivity intents, AppNavHost
entity: app/src/main/java/com/mibotiquin/MiBotiquinApplication.kt
---

# App wiring

`MiBotiquinApplication` builds a manual `DiContainer`, creates the notification channel and schedules both periodic workers; `MainActivity` forwards intents into `DiContainer` flows; `AppNavHost` owns routes and global dialogs.

## Why this shape

No Hilt/Koin: a single lazy `DiContainer` (`MiBotiquinApplication.kt:88-162`) constructs DB, repository, transfer managers, Retrofit clients (GitHub + CIMA) and a `ViewModelProvider.Factory` that maps only `HomeViewModel`, `ScannerViewModel`, `LocalTransferViewModel`. `HomeViewModel` is created with the Activity as owner and shared by Home, Settings and Expiring (`AppNavHost.kt:58-64`, `:122-149`).

## Shape

- Startup: channel + `ExpiryCheckWorker` daily at `notifHour` + `AutoBackupWorker` every 7 days (`MiBotiquinApplication.kt:31-74`).
- Incoming intents: `VIEW`/`SEND` JSON → `incomingImportUri`; `EXTRA_OPEN_EXPIRING` → `openExpiringScreen` (`MainActivity.kt:45-73`, manifest filters at `AndroidManifest.xml:36-60`).
- Routes: `setup` (start when `isFirstRun`), `home`, `settings`, `expiring`, `scanner`; `settings` takes an optional `section` (`AppNavHost.kt:37-49`, `:66-173`).
- Scanner returns data to Home via previous back-stack `savedStateHandle` keys `scanned_*` (`AppNavHost.kt:154-167`).
- Entry points: icon shortcuts (`app/src/main/res/xml/shortcuts.xml`) fire `mibotiquin://scan` / `mibotiquin://review`; `MainActivity.handleIntent` turns them, notification taps and incoming files into `DiContainer` flows. Intents are ignored on recreation and when relaunched from Recents.
- Global dialogs/effects: cabinet dialogs, update dialogs, toasts, incoming import, open-expiring, open-scanner (`AppNavHost.kt:175-320`).

Citations: `app/src/main/java/com/mibotiquin/MiBotiquinApplication.kt:27`, `:88`, `app/src/main/java/com/mibotiquin/presentation/navigation/AppNavHost.kt:52`

## Connected to

- **owns:** scheduler, DI graph, navigation.
- **owned-by:** nothing; entry point.
- **joins:** all [inventory](../inventory/CONTEXT.md) through repository, [backup format](../transfer/backup-format.md), [expiry alerts](../notifications/expiry-alerts.md), [device preferences](../notifications/device-preferences.md), [auto-update](auto-update.md), [screens](../ui/screens.md).
- **looks-like-but-is-not:** Compose screens hold no DI; they receive the shared ViewModel or factory.

## If you change this

- **Hits:** adding a ViewModel requires a branch in `DiContainer.viewModelFactory`; adding a route updates `AppNavHost`; changing worker schedule touches [expiry alerts](../notifications/expiry-alerts.md) / `AutoBackupWorker`; intent changes touch `AndroidManifest.xml`.
- **Does not hit:** Room schema, domain models.

## Surfaces

| Surface | Role |
|---|---|
| Android launcher / share / file open | entry via `MainActivity` |
| WorkManager | runs workers |
| `AppNavHost` + screens | UI entry |

## See

- Source: `app/src/main/java/com/mibotiquin/MiBotiquinApplication.kt`
- Source: `app/src/main/java/com/mibotiquin/presentation/navigation/AppNavHost.kt`
