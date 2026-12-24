---
type: object
cluster: inventory
universe: live
status: verified
verified: 2026-12-24 @ 1fad896
description: Room entities, DAOs, mappers, migrations 1-5, exported JSON schemas
entity: app/src/main/java/com/mibotiquin/data/local/database/AppDatabase.kt
---

# Room database

Single Room database `mibotiquin.db` at version 5 with three tables: `products`, `cabinets`, `custom_categories`.

## Why this shape

Schemas are exported to `app/schemas/` and migrations are hand-written; destructive fallback is disabled (`AppDatabase.kt:118-119`), so every schema version bump needs a new `Migration` and test build (`fallbackToDestructiveMigration(false)`). Relationships are logical: `products.cabinetId` and `products.category` are strings, no FK constraints.

## Shape

- Entities: `ProductEntity` (`data/local/entity/ProductEntity.kt:18`), `CabinetEntity` (`CabinetEntity.kt:8`), `CustomCategoryEntity` (`CustomCategoryEntity.kt:7`).
- DAOs: `ProductDao` (findSameEntry by barcode/name, counts, rename category), `CabinetDao`, `CustomCategoryDao` under `data/local/dao/`.
- Migrations: 1→2 cabinets + rebuild products; 2→3 custom_categories; 3→4 drop unique `(barcode,cabinetId)` index; 4→5 add `isNonPerishable` (`AppDatabase.kt:36-110`).
- Mappers convert entity ↔ domain (`data/local/mapper/ProductMapper.kt`, `CategoryMapper.kt`).
- Schema history: `app/schemas/com.mibotiquin.data.local.database.AppDatabase/1.json` … `5.json`.

Citations: `app/src/main/java/com/mibotiquin/data/local/database/AppDatabase.kt:18`, `:36`, `:105`, `app/src/main/java/com/mibotiquin/data/local/entity/ProductEntity.kt:6`

## Connected to

- **owns:** storage for [Product](product.md), [Cabinet](cabinet.md), [Category](category.md).
- **owned-by:** instantiated once in `DiContainer` (`MiBotiquinApplication.kt:90`).
- **joins:** `ProductRepositoryImpl` is the only writer for products/cabinets/categories.
- **looks-like-but-is-not:** `CabinetTransferManager` JSON is the inter-device format, independent of Room schema but mirrors product fields.

## If you change this

- **Hits:** add `Migration(N,N+1)` in `AppDatabase.kt` + `addMigrations(...)`; export `schemas/.../N+1.json`; update entity + domain + mappers; update [backup format](../transfer/backup-format.md) only if the transfer payload changes; `TransferMergeLogicTest` if import behavior changes.
- **Does not hit:** notification cadence or scan parsing.
- **Gap:** no migration tests exist in `app/src/test`.

## Surfaces

| Surface | Role |
|---|---|
| `ProductRepositoryImpl` | reads/writes via DAOs |
| `CabinetTransferManager` | bulk reads/writes through repository |
| tests | JVM tests do not touch Room |

## See

- Source: `app/src/main/java/com/mibotiquin/data/local/database/AppDatabase.kt`
