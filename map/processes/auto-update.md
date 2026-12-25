---
type: process
status: verified
verified: 2026-12-24 @ 1fad896
description: Check GitHub release, back up active cabinet, download APK, hand to installer
consumes:
  - ../objects/platform/auto-update.md
  - ../objects/platform/app-wiring.md
  - ../objects/notifications/device-preferences.md
  - ../objects/transfer/backup-format.md
produces:
  - ../objects/platform/auto-update.md
---

# Auto-update

From a newer GitHub release to the system package installer, with a backup taken before download.

## Input → Movement → Output

Input is `BuildConfig.VERSION_NAME`, GitHub latest release, active cabinet, and backup folder URI. Movement is silent/manual version check → optional update dialog → backup active cabinet to SAF → download first APK asset to cache → installer intent. Output is the downloaded `update.apk` installed via system dialog, or a specific `UpdateState.Error`.

## Why this shape

Update requires a configured backup folder and active cabinet so data survives the install (`HomeViewModel.kt:599-618`). Missing assets are an explicit error ("build may still be running") instead of silent failure (`:599-606`). Download progress updates are guarded against cancellation (`:607-617`).

## Steps

1. Check: `HomeViewModel.init` auto-checks silently; `checkForUpdate` compares GitHub latest tag to `VERSION_NAME` (`HomeViewModel.kt:113-114`, `:570-592`, `UpdateChecker.kt:27-37`).
2. User accepts `UpdateAvailableDialog` → `startUpdate` (`AppNavHost.kt:234-241`, `HomeViewModel.kt:594-643`).
3. Pre-backup active cabinet: `transferManager.exportCabinetToFolder(activeId, backupFolderUri, ...)` (`HomeViewModel.kt:604-618`).
4. Download first release asset to `cacheDir/update.apk` (`UpdateChecker.kt:39-69`).
5. Ready → `UpdateReadyDialog`; if `canRequestPackageInstalls` is false, open "install unknown apps" settings and retry (`AppNavHost.kt:224-270`).
6. `installApk` shares via FileProvider and launches `ACTION_VIEW` with APK mime (`HomeViewModel.kt:652-660`).

## If you change this

- **Hits:** [Auto-update](../objects/platform/auto-update.md) object card, release workflow tag/asset naming, manifest install permission + `file_paths.xml`, update dialogs in `AppNavHost`, pre-backup format.
- **Does not hit:** Room schema or [backup-and-transfer](backup-and-transfer.md) import rules (only export is used here).

## Surfaces

| Surface | Role |
|---|---|
| Home/Settings | trigger check |
| GitHub API + release asset | source |
| Android installer | destination |
| SAF backup folder | safety copy |

## See

- Objects: [Auto-update](../objects/platform/auto-update.md)
- Source: `app/src/main/java/com/mibotiquin/presentation/ui/screen/home/HomeViewModel.kt:570`
- Workflow: `.github/workflows/release.yml`
