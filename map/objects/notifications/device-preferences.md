---
type: object
cluster: notifications
universe: live
status: verified
verified: 2026-12-24 @ 1fad896
description: SharedPreferences mibotiquin_prefs: active cabinet, camera, backup folder, alert schedule/state
entity: app/src/main/java/com/mibotiquin/di/PreferencesManager.kt
---

# Device preferences

`PreferencesManager` wraps one `SharedPreferences` file `mibotiquin_prefs` holding device-local state that is not in Room: active cabinet id, camera toggle, first-run flag, SAF backup folder URI/name, alert day/hour and per-product alert state.

## Why this shape

Active cabinet and UI/notification settings are single values or keyed strings, not relational rows; keeping them out of Room avoids schema migrations for settings. SAF folder permission is persisted and re-validated on grant (`PreferencesManager.kt:120-134`). Per-product alert state is packed as `status|timestamp|silenced` under `notif_state_<productId>` (`:67-89`), which ties preference keys to product ids.

## Shape

- `activeCabinetId`, `useCamera`, `isFirstRun`, `backupFolderUri`, `backupFolderDisplayName` (`:12-49`).
- `notifDayOfMonth` clamped 1..28, `notifHour` clamped 0..23 (`:51-65`).
- `NotifState(status, timestamp, silenced)` get/set/clear by product id (`:67-89`).
- Leftover key `KEY_NOTIF_COOLDOWN_DAYS` (`:113`) has no readers.

Citations: `app/src/main/java/com/mibotiquin/di/PreferencesManager.kt:13`, `:78`, `:94`

## Connected to

- **owns:** device-level settings.
- **owned-by:** `DiContainer.preferences` (`MiBotiquinApplication.kt:91`).
- **joins:** [Cabinet](../inventory/cabinet.md) active selection; [Expiry alerts](expiry-alerts.md) cadence and state; [Backup format](../transfer/backup-format.md) auto-backup/update-backup target folder.
- **looks-like-but-is-not:** room tables (this data is never exported in backups).

## If you change this

- **Hits:** `Application.scheduleExpiryChecks` reads `notifHour`; `ExpiryCheckWorker` reads day/state; `HomeViewModel` mirrors several values into StateFlows; `SetupScreen` writes `isFirstRun`/`useCamera`; `AutoBackupWorker` and update flow read `backupFolderUri`.
- **Does not hit:** Room schema, backup format.

## Surfaces

| Surface | Role |
|---|---|
| Setup / Settings / Home | read/write settings |
| `ExpiryCheckWorker` | reads schedule, reads/writes notif state |
| `AutoBackupWorker` | reads backup folder |
| `DiContainer` | single instance |

## See

- Source: `app/src/main/java/com/mibotiquin/di/PreferencesManager.kt`
