---
type: object
cluster: inventory
universe: live
status: verified
verified: 2026-12-24 @ 1fad896
description: Item in a cabinet; expiry derives ExpiryStatus from month delta
entity: app/src/main/java/com/mibotiquin/domain/model/Product.kt
---

# Product

A `Product` is one row the user tracks in a cabinet: barcode (blank for manual items), name, family, quantity, expiry date, cabinet id.

## Why this shape

Products are scoped per cabinet and identified by a physical box: same barcode (or name when barcode is blank) + cabinet + expiry + family + non-perishable merges quantity instead of creating a row (`ProductRepositoryImpl.kt:152-194`). Expiry is stored as epoch millis of the month (0 when non-perishable) and status is computed on read, not stored (`Product.kt:13-36`).

## Shape

- `expiryStatus`: quantity ≤ 0 → EMPTY; non-perishable → OK; month delta < 0 → EXPIRED, ≤ 1 → CRITICAL, ≤ 3 → SOON, else OK (`Product.kt:28-36`).
- `ProductUiModel` adds display labels (`formattedExpiryMonth`, `formattedMonthsUntilExpiry`) (`Product.kt:39-57`).
- `AddProductResult` reports whether a save merged into an existing row (`Product.kt:60-64`).

Citations: `app/src/main/java/com/mibotiquin/domain/model/Product.kt:7`, `app/src/main/java/com/mibotiquin/data/local/entity/ProductEntity.kt:18`, `app/src/main/java/com/mibotiquin/data/repository/ProductRepositoryImpl.kt:152`

## Connected to

- **owns:** quantity/expiry fields edited via `HomeViewModel` (`presentation/ui/screen/home/HomeViewModel.kt:240-281`).
- **owned-by:** [Cabinet](cabinet.md) via `cabinetId`; [Category](category.md) via display name string.
- **joins:** `ProductEntity`/`ProductMapper` in [Room database](room-database.md); `TransferProduct`/`ProductPayload` in [backup format](../transfer/backup-format.md).
- **looks-like-but-is-not:** `ProductPayload` (wire format for one shared product) is a separate type with no id/cabinet/timestamps.

## If you change this

- **Hits:** [ExpiryStatus](expiry-status.md) and `ExpiryLogicTest` if status rules change; [Room database](room-database.md) + `app/schemas/` if fields change; [backup format](../transfer/backup-format.md) if transfer fields change; add-product flow.
- **Does not hit:** cabinet uniqueness, notification cadence (reads the computed status only).

## Surfaces

| Surface | Role |
|---|---|
| Home / AddProductSheet / ProductCard | read, write via `HomeViewModel` |
| `ExpiryCheckWorker` | reads all products for alerts |
| `CabinetTransferManager` | serializes/deserializes |

## See

- Source: `app/src/main/java/com/mibotiquin/domain/model/Product.kt`
