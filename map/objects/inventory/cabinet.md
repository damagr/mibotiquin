---
type: object
cluster: inventory
universe: live
status: verified
verified: 2026-12-24 @ 1fad896
description: Named container of products ("botiquín"); names unique and used to merge imports
entity: app/src/main/java/com/mibotiquin/domain/model/Cabinet.kt
---

# Cabinet

A `Cabinet` ("botiquín" in the UI) is a named set of products: home, work, moto. One is active at a time, stored in preferences.

## Why this shape

Cabinet name is the merge key for imports and the label users pick, so names must be unique (`ProductRepositoryImpl.kt:38-43`, `CabinetDao.kt:22-24`). `cabinetId` is a logical foreign key, not a Room FK; deleting a cabinet deletes its products explicitly (`ProductRepositoryImpl.kt:52-55`).

## Shape

- `docs/cabinet` fields: `id` (UUID), `name`, `createdAt`, `updatedAt` (`CabinetEntity.kt:7-13`).
- `LEGACY_CABINET_ID = "legacy"`, name "Mi botiquín" is created by migration 1→2 (`AppDatabase.kt:33-34`).
- Active cabinet id lives in `PreferencesManager.activeCabinetId` (`di/PreferencesManager.kt:12-16`), restored in `HomeViewModel.init` (`HomeViewModel.kt:100-115`).

Citations: `app/src/main/java/com/mibotiquin/domain/model/Cabinet.kt:3`, `app/src/main/java/com/mibotiquin/data/repository/ProductRepositoryImpl.kt:52`, `app/src/main/java/com/mibotiquin/data/transfer/CabinetTransferManager.kt:367`

## Connected to

- **owns:** [Product](product.md) rows via `cabinetId`.
- **owned-by:** [Room database](room-database.md) table `cabinets`.
- **joins:** active id in [device preferences](../notifications/device-preferences.md); import merge by name in `CabinetTransferManager.applyPayload` (`CabinetTransferManager.kt:367-395`).
- **looks-like-but-is-not:** `TransferPayload.cabinetId` is not trusted as PK on import when a different cabinet owns that id.

## If you change this

- **Hits:** export/import merge in [backup format](../transfer/backup-format.md) and `TransferMergeLogicTest`; `HomeViewModel` cabinet CRUD (`HomeViewModel.kt:293-336`); `CabinetDialogs`.
- **Does not hit:** [Category](category.md) rename logic; expiry computation.

## Surfaces

| Surface | Role |
|---|---|
| Setup / Home / Settings | create, select, delete via `HomeViewModel` |
| `CabinetTransferManager` | export/import by name |
| `PreferencesManager` | stores active id |

## See

- Source: `app/src/main/java/com/mibotiquin/domain/model/Cabinet.kt`
