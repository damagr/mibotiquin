---
type: object
cluster: platform
universe: live
status: verified
verified: 2026-12-24 @ 1fad896
description: GitHub latest-release check, APK download, pre-backup and install flow
entity: app/src/main/java/com/mibotiquin/data/update/UpdateChecker.kt
---

# Auto-update

`UpdateChecker` asks GitHub for `damagr/mibotiquin`'s latest release, compares semver against `BuildConfig.VERSION_NAME`, and downloads the first asset to `cacheDir/update.apk`. `HomeViewModel` drives the `UpdateState` machine and backs up the active cabinet before downloading.

## Why this shape

The app is distributed as a GitHub Release APK, so self-update reads `GitHubApi.getLatestRelease()` (`GitHubApi.kt:7-21`) and parses dotted versions (`UpdateChecker.kt:71-83`). Download requires a configured SAF backup folder and active cabinet; active cabinet is backed up with `exportCabinetToFolder` before download (`HomeViewModel.kt:573-621`). Installation goes through FileProvider + `ACTION_VIEW` and may require "install unknown apps" permission opened from the update dialog (`HomeViewModel.kt:631-639`, `AppNavHost.kt:224-270`).

## Shape

- `UpdateState`: Checking, UpToDate, Available, Preparing, Downloading(progress), ReadyToInstall(file), Error (`ui/UpdateState.kt:6-14`).
- Auto-check runs silently on `HomeViewModel.init`; manual check from Settings (`HomeViewModel.kt:113-114`, `:549-571`).
- `StartUpdate` errors: no active cabinet, no backup folder, backup failed, no APK asset (`HomeViewModel.kt:578-606`).
- `UpdateDialogs.kt` renders Available/Preparing/Downloading/Ready/Error; install-permission launcher lives in `AppNavHost.kt:225-232`.
- Release side: `app/build.gradle.kts` `versionName` bump → `.github/workflows/release.yml` creates tag + release with APK asset.

Citations: `app/src/main/java/com/mibotiquin/data/update/UpdateChecker.kt:13`, `app/src/main/java/com/mibotiquin/presentation/ui/screen/home/HomeViewModel.kt:549`, `app/build.gradle.kts:31`

## Connected to

- **owns:** remote version check and APK file lifecycle.
- **owned-by:** `DiContainer.updateChecker` (`MiBotiquinApplication.kt:104-116`).
- **joins:** [device preferences](../notifications/device-preferences.md) backup folder; [Backup format](../transfer/backup-format.md) pre-update export; [release](../../processes/release.md).
- **looks-like-but-is-not:** `AutoBackupWorker` (weekly full backup) and `ExpiryCheckWorker` are independent workers.

## If you change this

- **Hits:** release workflow / tag naming (`vX.Y.Z`); `GitHubApi` owner/repo; manifest `REQUEST_INSTALL_PACKAGES` and `file_paths.xml`; `UpdateDialogs` + `AppNavHost` dialogs; `UpdateChecker` download URL/asset ordering.
- **Does not hit:** Room schema, normal backup/import paths.

## Surfaces

| Surface | Role |
|---|---|
| HomeViewModel / AppNavHost | state machine and dialogs |
| GitHub Releases API + asset CDN | external read |
| Android package installer | consumes downloaded APK |

## See

- Source: `app/src/main/java/com/mibotiquin/data/update/UpdateChecker.kt`
- Source: `.github/workflows/release.yml`
