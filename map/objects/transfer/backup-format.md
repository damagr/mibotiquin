---
type: object
cluster: transfer
universe: live
status: verified
verified: 2026-12-24 @ 1fad896
description: JSON payloads for cabinet/product/backup and the updatedAt merge rule
entity: app/src/main/java/com/mibotiquin/data/transfer/CabinetTransferManager.kt
---

# Backup format & merge

`CabinetTransferManager` serializes with Gson into three shapes: one cabinet (`TransferPayload`), one product (`ProductPayload`), or a full backup (JSON array of `TransferPayload`).

## Why this shape

Merge is by cabinet **name** and `updatedAt` (max product `updatedAt`), whole-cabinet replacement, no field merging (`CabinetTransferManager.kt:367-380`). The `cabinetId` in a payload is preserved only if it does not collide with a different local name (`:386-394`). Families are resolved by display name and recreated if missing (`:184-190`, `:397-400`). The product payload is distinguished by the `mibotiquinProduct` boolean, and the import entrypoint guesses the format from the first non-space character (`[` = backup, `{` = single payload) (`:122-161`).

## Shape

- `TransferProduct`: barcode, name, category (display name), quantity, expiryDate, isNonPerishable (`:23-30`).
- `TransferPayload`: cabinetId, name, updatedAt, products (`:32-37`).
- `ProductPayload`: `mibotiquinProduct: true` + product fields (`:40-48`).
- `ImportResult`: Success, MultiSuccess, RejectedOlderLocal, SameData, ProductAdded, Error (`:50-60`).
- Export paths: URI (`exportAllTo`, `exportCabinet`), string (`exportJson`, `exportAllJson`), SAF folder (`exportAllToFolder`, `exportCabinetToFolder`), cache share file (`exportCabinetToShareFile`, `exportAllToShareFile`), single product (`exportProductJson`).

Citations: `app/src/main/java/com/mibotiquin/data/transfer/CabinetTransferManager.kt:23`, `:32`, `:40`, `:122`, `:367`

## Connected to

- **owns:** [backup-and-transfer](../../processes/backup-and-transfer.md) payload shape; feeds `LocalTransfer` and file share/import.
- **owned-by:** `DiContainer.transferManager` (`MiBotiquinApplication.kt:95`).
- **joins:** [Product](../inventory/product.md) fields; [Category](../inventory/category.md) recreation; [expiry alerts](../notifications/expiry-alerts.md) immediate recheck after a successful import (`HomeViewModel.kt:420-451`, `LocalTransfer.kt:80-85`).
- **looks-like-but-is-not:** Room schema (no id/timestamps in `TransferProduct`; expiryDate is raw millis).

## If you change this

- **Hits:** add/migrate fields in both payload + all export/import methods + `TransferMergeLogicTest`; Gson has no version field, so old/new app compatibility is field-default based.
- **Does not hit:** [Room database](../inventory/room-database.md) migrations unless local entities change too; notification content.
- **Leftover:** `importCabinet(uri)` parses only a single `TransferPayload`, but callers use `importAny` (`CabinetTransferManager.kt:352-365`).

## Surfaces

| Surface | Role |
|---|---|
| Settings / Home share sheet | export, import, share one product |
| `LocalTransfer` | sends JSON string, imports via `importJson` |
| `AutoBackupWorker` | weekly `exportAllToFolder` as `mibotiquin_auto_backup.json` |
| `HomeViewModel` update prep | pre-update `exportCabinetToFolder` (active cabinet only) |

## See

- Source: `app/src/main/java/com/mibotiquin/data/transfer/CabinetTransferManager.kt`
- Tests: `app/src/test/java/com/mibotiquin/TransferMergeLogicTest.kt`
