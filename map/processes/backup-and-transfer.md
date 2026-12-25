---
type: process
status: verified
verified: 2026-12-24 @ 1fad896
description: Export cabinets to JSON (file/SAF/share/socket), import with updatedAt merge, recheck expiry
consumes:
  - ../objects/transfer/backup-format.md
  - ../objects/transfer/local-transfer.md
  - ../objects/inventory/cabinet.md
  - ../objects/inventory/product.md
  - ../objects/inventory/category.md
  - ../objects/notifications/device-preferences.md
produces:
  - ../objects/transfer/backup-format.md
  - ../objects/inventory/cabinet.md
  - ../objects/inventory/product.md
---

# Backup and transfer

Moving a cabinet, a full backup, or one product out of the app and into another device or the same device later, then merging by last update.

## Input → Movement → Output

Input is local cabinets/products (or incoming JSON from a file, share intent, or WiFi peer). Movement is serialization to `TransferPayload`/`ProductPayload`/array, then import that resolves cabinet by name and compares `updatedAt`. Output is the transmitted file/JSON/ACK and the recipient's merged Room state plus an immediate expiry check.

## Why this shape

Whole-cabinet last-write-wins keeps merging deterministic without per-product conflict UI; equal timestamps mean identical data; older local rejects; newer remote replaces (`CabinetTransferManager.kt:367-381`). Families are recreated by display name before products are inserted (`:397-417`), and a colliding cabinet id with a different name gets a fresh UUID (`:386-394`).

## Steps

1. Export: Home/Settings calls `exportJson`, `exportAllJson`, `exportCabinetToShareFile`, `exportAllToShareFile`, or SAF `exportAllToFolder`/`exportCabinetToFolder` (`CabinetTransferManager.kt:207-348`, `HomeViewModel.kt:348-418`).
2. Incoming file via `ACTION_VIEW`/`ACTION_SEND` → `MainActivity.handleIntent` → `incomingImportUri` → `HomeViewModel.importCabinet` → `transferManager.importAny` (`MainActivity.kt:51-60`, `AppNavHost.kt:211-218`, `HomeViewModel.kt:420-452`).
3. Or direct transfer: `LocalTransfer.startReceiving`/`sendTo` sends JSON over socket; receiver calls `importJson` and replies ACK (`LocalTransfer.kt:60-126`, `:208-225`; UI in `LocalTransferViewModel.kt`).
4. `importJson` detects `[` (backup array) vs `{` (product or cabinet payload), applies merge, returns `ImportResult` (`CabinetTransferManager.kt:122-161`).
5. On Success/MultiSuccess/ProductAdded, callers run `ExpiryCheckWorker.runCheck` immediately (`HomeViewModel.kt:423-429`, `LocalTransfer.kt:81-85`).
6. Weekly `AutoBackupWorker` overwrites `mibotiquin_auto_backup.json` in the chosen SAF folder (`AutoBackupWorker.kt:18-31`).

## If you change this

- **Hits:** [Backup format](../objects/transfer/backup-format.md), `TransferMergeLogicTest`, both file and socket import paths, `AutoBackupWorker`, update pre-backup.
- **Does not hit:** Room schema/migrations unless local model fields change; notification rules.

## Surfaces

| Surface | Role |
|---|---|
| Settings / Home / share sheet | export, import |
| `LocalTransfer` + peer device | direct transfer |
| `AutoBackupWorker` | weekly export |
| Android intents | receive shared `.json` |

## See

- Objects: [Backup format](../objects/transfer/backup-format.md), [LocalTransfer](../objects/transfer/local-transfer.md)
- Source: `app/src/main/java/com/mibotiquin/data/transfer/CabinetTransferManager.kt:122`
