---
type: process
status: verified
verified: 2026-12-24 @ 1fad896
description: Scan or enter a product, look up CIMA, save with dedupe/merge
consumes:
  - ../objects/platform/barcode-lookup.md
  - ../objects/inventory/product.md
  - ../objects/inventory/category.md
  - ../objects/inventory/cabinet.md
  - ../objects/ui/screens.md
produces:
  - ../objects/inventory/product.md
---

# Add product

From a scanned/typed package code or manual entry to a saved or merged product row in the active cabinet.

## Input → Movement → Output

Input is a barcode/CN (camera or manual) or the manual form fields. Movement is scanner CIMA lookup → `AddProductSheet` → `HomeViewModel.addProduct` → `ProductRepositoryImpl.addProduct`, which sums quantity into an existing matching row instead of inserting a duplicate. Output is the product row shown in Home, plus a "merged" toast when it summed.

## Why this shape

The same physical box is identified by barcode (or name when blank) + cabinet + expiry + family + non-perishable; dedupe is in the repository, not a unique DB index, so multiple boxes with different expiry/family remain separate rows (`ProductEntity.kt:9-11`, `ProductRepositoryImpl.kt:152-194`). Scanner lookup failure still lets the user continue manually (`ScannerViewModel.kt:135-141`).

## Steps

1. Scanner reads EAN/GTIN/DataMatrix or manual CN; parses GS1 and CN (`ScannerViewModel.kt:77-143`, `Gs1Parser.kt:23-110`).
2. Scanner returns CN/name/expiry/prospecto to Home via previous back stack `savedStateHandle` (`AppNavHost.kt:133-146`).
3. User confirms in `AddProductSheet`; `HomeViewModel.addProduct` builds `Product` with the active cabinet id (`HomeViewModel.kt:262-291`).
4. Repository looks up same entry by barcode or name; if found and new, adds quantity; if editing into another row, merges and deletes the edited row (`ProductRepositoryImpl.kt:152-194`).
5. "Guardar y añadir otro" keeps the sheet open but clears barcode, prospecto and scanned expiry, so the next product cannot merge into the previous one (`currentBarcode` in `AddProductSheet.kt`).
6. On merge, Home shows `Ya tenías este producto...` toast (`HomeViewModel.kt:282-285`).

## If you change this

- **Hits:** [Product](../objects/inventory/product.md) fields/dedupe key, [Room database](../objects/inventory/room-database.md) indexes, `AddProductSheet`, [barcode lookup](../objects/platform/barcode-lookup.md).
- **Does not hit:** expiry notifications (add does not trigger a check), [backup format](../objects/transfer/backup-format.md) unless fields change.

## Surfaces

| Surface | Role |
|---|---|
| ScannerScreen / AddProductSheet | input |
| HomeViewModel | orchestration |
| ProductRepositoryImpl | merge + persist |

## See

- Objects: [Product](../objects/inventory/product.md), [Screens](../objects/ui/screens.md)
- Source: `app/src/main/java/com/mibotiquin/data/repository/ProductRepositoryImpl.kt:152`
