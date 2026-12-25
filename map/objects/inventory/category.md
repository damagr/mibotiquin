---
type: object
cluster: inventory
universe: live
status: verified
verified: 2026-12-24 @ 1fad896
description: "Familia": predefined Medicamentos plus user families; products join by display name
entity: app/src/main/java/com/mibotiquin/domain/model/Category.kt
---

# Category

A `Category` ("familia" in the UI) is either the predefined `Medicamentos` (order 0) or a user-created `CustomCategory`.

## Why this shape

Products store the category display name as a string (`ProductEntity.category:22`), not a foreign key, so renaming a family must rewrite product rows and deleting one must re-home them. `CustomCategory` is `Serializable` so Compose `rememberSaveable` can hold it (`Category.kt:13-19`).

## Shape

- `Category.Medicamentos` fixed first (`Category.kt:7-11`); custom categories ordered by `order` from the DB (`ProductRepositoryImpl.kt:64-69`).
- Rename updates `products.category` from old name to new name (`ProductRepositoryImpl.kt:84-100`).
- Delete moves products to "Medicamentos" and merges duplicates by `(barcode, cabinetId, expiryDate)`, summing quantity and keeping lowest id (`ProductRepositoryImpl.kt:111-129`).
- Mapper `parseCategory` returns custom id `""` and order `999` when reading a product (`ProductMapper.kt:33-39`); products only rely on display name.

Citations: `app/src/main/java/com/mibotiquin/domain/model/Category.kt:3`, `app/src/main/java/com/mibotiquin/data/repository/ProductRepositoryImpl.kt:64`, `app/src/main/java/com/mibotiquin/data/local/mapper/ProductMapper.kt:33`

## Connected to

- **owns:** family ordering and membership by name on [Product](product.md) rows.
- **owned-by:** [Room database](room-database.md) table `custom_categories` and `CategoryDao` in `data/local/dao/CustomCategoryDao.kt`.
- **joins:** [backup format](../transfer/backup-format.md) carries category display names and recreates missing families on import (`CabinetTransferManager.kt:184-190`, `:397-400`).
- **looks-like-but-is-not:** `GetProspectoUrlUseCase` takes a CN, not a category.

## If you change this

- **Hits:** product rename/delete merge path, backup import/export category resolution, `AddProductSheet` family chips, `HomeViewModel` category wrappers (`HomeViewModel.kt:464-499`).
- **Does not hit:** cabinet CRUD; expiry rules.

## Surfaces

| Surface | Role |
|---|---|
| Settings / AddProductSheet | create, rename, delete |
| `HomeViewModel.allCategories` | reads ordered list |
| `CabinetTransferManager` | recreates missing families on import |

## See

- Source: `app/src/main/java/com/mibotiquin/domain/model/Category.kt`
