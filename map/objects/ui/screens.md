---
type: object
cluster: ui
universe: live
status: verified
verified: 2026-12-24 @ 1fad896
description: Compose screens and the Activity-scoped HomeViewModel orchestrating most actions
entity: app/src/main/java/com/mibotiquin/presentation/ui/screen/home/HomeViewModel.kt
---

# Screens & shared ViewModel

Five screens (`SetupScreen`, `HomeScreen`, `ScannerScreen`, `ExpiringProductsScreen`, `SettingsScreen`) plus components (`ProductCard`, `ExpiryTile`, `PillChip`, `AddProductSheet`, `SearchBar`, `CabinetDialogs`, `UpdateDialogs`, and the shared pieces in `CommonUi.kt`) and theme. One Activity-scoped `HomeViewModel` (703 lines) serves Home, Settings and Expiring; `LocalTransferViewModel` serves device transfer; `ScannerViewModel` serves scanning.

## Why this shape

Sharing one `HomeViewModel` keeps active cabinet, product sheet, update state and dialogs consistent across routes (`AppNavHost.kt:58-64`, `:122-149`). `HomeViewModel` is the action hub: cabinet CRUD, product add/edit/quantity/delete, search/filter/sort, share/import/export, families, alert settings, update flow (`HomeViewModel.kt:318-588`, `:592-685`). ViewModels call domain use cases/repository directly; there is no separate presentation layer.

## Shape

- State via `MutableStateFlow`/`StateFlow`; product list filtered/sorted in `HomeViewModel` with accent-insensitive search (`HomeViewModel.kt:688-703`).
- `HomeViewModel` dependencies are the long constructor (`HomeViewModel.kt:41-58`); adding a use case means editing the constructor and `DiContainer` factory.
- Home: review banner counts `expiringProducts` of all cabinets minus `silencedIds`; status and family chips are mutually exclusive (`setFilter` / `setFamilyFilter`); lists use `urgencyOrder` (expired first, empty last), covered by `UrgencyOrderTest`.
- `silencedIds` follows `PreferencesManager.notifStateChanges`, so silencing from the notification refreshes an open app.
- `CommonUi.kt` holds the shared look (`ScreenHeader`, `StepPage`, `Group`/`GroupRow`, `NoteCard`, `PrimaryButton`/`SecondaryButton`, `StepperPill`, `ChoiceGrid`, `ReminderPicker`, `NameDialog`, `ConfirmDeleteDialog`): a new screen uses these instead of raw Material components.
- `SettingsSection` are destinations inside Settings; `settings?section=NAME` opens one directly and Back then leaves Settings (used by "Gestionar botiquines" and the missing-backup-folder dialog).
- Setup writes through `HomeViewModel`, not prefs, and ends by creating the first cabinet or restoring a backup.
- Expiry month is never defaulted: `AddProductSheet` and `MonthYearPickerDialog` require choosing it. "Reponer" on an empty product goes through `HomeViewModel.restock`.
- System bars are visible; each screen applies its own insets (`statusBarsPadding`, `navigationBarsPadding`).
- Setup start logic: `isFirstRun` → `setup` route; completing writes `isFirstRun=false` (`AppNavHost.kt:56`, `:68-82`).
- Theme: `presentation/ui/theme/` Color/Theme/Typography/Shapes; brand strings in `res/values/strings.xml`.

Citations: `app/src/main/java/com/mibotiquin/presentation/ui/screen/home/HomeViewModel.kt:41`, `app/src/main/java/com/mibotiquin/presentation/navigation/AppNavHost.kt:52`, `app/src/main/java/com/mibotiquin/presentation/ui/screen/settings/SettingsScreen.kt:1`

## Connected to

- **owns:** user-facing state, dialogs, toasts, share sheet launches.
- **owned-by:** [app wiring](../platform/app-wiring.md) creates and routes ViewModels.
- **joins:** [inventory](../inventory/CONTEXT.md) use cases; [backup format](../transfer/backup-format.md) via Home/Settings; [expiry alerts](../notifications/expiry-alerts.md) silence/delete/open; [auto-update](../platform/auto-update.md) dialogs; [barcode lookup](../platform/barcode-lookup.md) scanner handoff.
- **looks-like-but-is-not:** domain logic; screens do not touch DAOs.

## If you change this

- **Hits:** `AppNavHost` savedStateHandle keys and route wiring; `DiContainer.viewModelFactory`; shared `HomeViewModel` affects Home, Settings and Expiring at once; `SettingsScreen.kt` (591 lines) holds every `SettingsSection`.
- **Does not hit:** Room schema or repository rules unless the action calls them.

## Surfaces

| Surface | Role |
|---|---|
| user | Compose UI |
| ViewModels | collect flows, invoke use cases |
| `FileProvider` share sheet | cache files from transfer manager |

## See

- Source: `app/src/main/java/com/mibotiquin/presentation/ui/screen/home/HomeViewModel.kt`
- Source: `app/src/main/java/com/mibotiquin/presentation/navigation/AppNavHost.kt`
