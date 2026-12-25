# Mi Botiquín map - how to walk it

The subject is the repo at `../` (source of truth). The map is a record library of nouns under `objects/` plus verbs under `processes/`, with a change-impact index in `effects/`. Cards cite the source; the source wins any disagreement.

## Loading order

1. This file (universes, collisions, commands).
2. The cluster `CONTEXT.md` for the area, then only the card you need.
3. The cited source file. Never load all of `objects/` at once.

## Universes

- **live** — in force; implement and cite against it. All cards under `objects/` and `processes/` are live unless marked otherwise.
- **leftover** — still present, not on the main path:
  - `GetEmptyCountUseCase`, `GetExpiredCountUseCase`, `GetExpiringSoonCountUseCase` (`domain/usecase/ProductUseCases.kt:73-83`) have no caller; the Home counters filter in memory.
  - `PreferencesManager.KEY_NOTIF_COOLDOWN_DAYS` (`di/PreferencesManager.kt:142`) is unused after the monthly cadence replaced cooldown days.
  - `ScannerViewModel.goManualAfterCimaConcept` (`presentation/ui/screen/scanner/ScannerViewModel.kt:161`) is a no-op.
- **ghost** — filed but not wired:
  - `convert_svg_to_vectordrawable.py` is a one-off icon generator with hardcoded absolute paths; do not treat it as a build step.

## Name collisions (product language ↔ code)

| Product/UI word | Code types |
|---|---|
| "medicamento" / item | `Product` (domain) = `ProductEntity` (Room) = `ProductUiModel` (adds expiry label) = `TransferProduct` / `ProductPayload` (wire) |
| "botiquín" (cabinet) | `Cabinet` (domain), `CabinetEntity` (Room), `cabinetId` in products, preferences; active one in `PreferencesManager.activeCabinetId` |
| "familia" (family) | `Category`; predefined `Category.Medicamentos` or `Category.CustomCategory`; products store the display name in `ProductEntity.category` (`name` is a display-name join, not an FK) |
| expiry | `Product.expiryDate` (epoch millis; 0 when non-perishable) → `Product.expiryStatus` (`ExpiryStatus`) |
| backup / share JSON | `TransferPayload` (one cabinet), `ProductPayload` (one product), `List<TransferPayload>` (full backup) in `CabinetTransferManager` |

Android app name is "Mi Botiquín"; repo/package/applicationId is `mibotiquin` / `com.mibotiquin`.

## Checks

- Links resolve: `python3 -I map/_tools/links.py .` (from repo root)
- Regenerate indexes: `python3 -I map/_tools/index.py map/objects/<cluster>`
- Tests: `./gradlew testDebugUnitTest`; build: `./gradlew assembleDebug`

## External consumers

Only `.github/workflows/release.yml` reads from the repo outside the app (it parses `versionName` from `app/build.gradle.kts`, decodes secrets into `release.jks`/`keystore.properties`). Nothing outside the repo is known to read these paths; re-check with the owner before moving build files.
