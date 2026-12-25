---
type: object
cluster: platform
universe: live
status: verified
verified: 2026-12-24 @ 1fad896
description: GS1/EAN/CN parsing, CIMA lookup and scanner state machine
entity: app/src/main/java/com/mibotiquin/data/scan/Gs1Parser.kt
---

# Barcode lookup

Turns a scanned or typed package code into a CIMA medicine lookup: `Gs1Parser` reads DataMatrix AIs, `CnExtractor` gets the 6-digit CN from Spanish EAN/GTIN or manual input, `ScannerViewModel` runs the step machine and calls `CimaApi`.

## Why this shape

Spanish packages encode CN deterministically: EAN-13 prefix `847000` → chars 6..12; GTIN prefix `0847000` → chars 7..13 (`Gs1Parser.kt:79-110`). DataMatrix GS1 AIs: 01 GTIN (14 digits), 17 expiry (AAMMDD, day 00 = last day of month), 10 batch until GS (`:30-75`). CIMA REST is free/no key (`CimaApi.kt:7-14`); an unknown CN answers 204 with no body, while network/server failures set `cimaError`; both advance to `CnResult`, which offers manual entry, plus retry on error (`ScannerViewModel.kt:109-143`). Prospecto = docs `tipo == 2`, prefer `urlHtml` (`ScannerViewModel.kt:125-128`, `ProductUseCases.kt:87-98`).

## Shape

- `ScanStep`: ChooseInput, ReadCn, ManualCn, ConsultingCima, CnResult, ReadDataMatrix (`ScannerViewModel.kt:17-24`).
- `BarcodeAnalyzer` detects EAN-13/8, UPC-A/E, DataMatrix, Code-128 via ML Kit (`BarcodeAnalyzer.kt:22-33`); "accept/reject" is decided by the ViewModel stage (`BarcodeAnalyzer.kt:12-17`, `ScannerViewModel.kt:77-97`).
- Without camera permission `ScannerScreen` skips the camera stages: manual CN, then straight to the form (`cameraReady` in `ScannerScreen.kt`).
- Scanner hands `cn`, `name`, `expiry` (`yyyy-MM`), `prospectoUrl` back to Home via savedStateHandle; Home pre-fills `AddProductSheet`.
- `HomeViewModel.openEditProduct` calls `GetProspectoUrlUseCase` with the stored barcode (assumes barcode is the CN) (`HomeViewModel.kt:151-160`).

Citations: `app/src/main/java/com/mibotiquin/data/scan/Gs1Parser.kt:13`, `app/src/main/java/com/mibotiquin/presentation/ui/screen/scanner/ScannerViewModel.kt:26`, `app/src/main/java/com/mibotiquin/data/api/CimaApi.kt:11`

## Connected to

- **owns:** scan parsing and online medicine metadata.
- **owned-by:** `DiContainer.cimaApi` / `viewModelFactory` (`MiBotiquinApplication.kt:118-149`).
- **joins:** [screens](../ui/screens.md) Scanner/Home; `ScanParsingTest`.
- **looks-like-but-is-not:** `HomeViewModel.lookupBarcode` (`HomeViewModel.kt:295-299`) only opens the product sheet, it does not query CIMA.

## If you change this

- **Hits:** `ScanParsingTest` (`app/src/test/java/com/mibotiquin/ScanParsingTest.kt`), `ScannerScreen`, savedStateHandle keys in `AppNavHost` (`:133-146`), `AddProductSheet` prefill.
- **Does not hit:** product save/dedupe in [Product](../inventory/product.md) (repository `addProduct`); notifications.

## Surfaces

| Surface | Role |
|---|---|
| Scanner screen + camera | parse code, show CIMA result |
| CIMA API (cima.aemps.es) | external read |
| Home AddProductSheet | receives scanned fields |

## See

- Source: `app/src/main/java/com/mibotiquin/data/scan/Gs1Parser.kt`
- Source: `app/src/main/java/com/mibotiquin/presentation/ui/screen/scanner/ScannerViewModel.kt`
