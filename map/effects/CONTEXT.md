# Effects - if you are changing X, open these cards

Read the named card before editing; it carries the first-order Hits / Does not hit. If this index and a card disagree, the card wins.

| Changing | Open first | Usually also moves |
|---|---|---|
| Product/ProductEntity fields or indexes | [Product](../objects/inventory/product.md), [Room database](../objects/inventory/room-database.md) | new migration + `app/schemas/` N+1, mappers, [backup format](../objects/transfer/backup-format.md), `TransferMergeLogicTest`, `ExpiryLogicTest` |
| Expiry thresholds / `ExpiryStatus` | [ExpiryStatus](../objects/inventory/expiry-status.md) | `ExpiryLogicTest`, [expiry alerts](../objects/notifications/expiry-alerts.md) filter, UI colors, README legend |
| Cabinet name/id/delete behavior | [Cabinet](../objects/inventory/cabinet.md) | [backup-and-transfer](../processes/backup-and-transfer.md) merge by name, `TransferMergeLogicTest`, active-cabinet state in [preferences](../objects/notifications/device-preferences.md) |
| Category ("familia") rename/delete | [Category](../objects/inventory/category.md) | product rows rewritten by display name, backup export/import category resolution, `AddProductSheet` chips |
| Backup/share JSON payload or merge rule | [Backup format](../objects/transfer/backup-format.md) | all export/import methods, `TransferMergeLogicTest`, [LocalTransfer](../objects/transfer/local-transfer.md), `AutoBackupWorker`, update pre-backup |
| LocalTransfer protocol / NSD | [LocalTransfer](../objects/transfer/local-transfer.md) | ACK strings in `sendTo`/`importAndMap`, manifest network permissions, `LocalTransferViewModel` |
| Notification schedule, text or actions | [Expiry alerts](../objects/notifications/expiry-alerts.md), [Device preferences](../objects/notifications/device-preferences.md) | `MiBotiquinApplication.scheduleExpiryChecks`, `ExpiryCheckWorker`, `ExpiryNotificationHelper`, `ProductActionReceiver`, `MainActivity` intents, manifest permissions/receiver |
| Adding a screen, ViewModel or route | [App wiring](../objects/platform/app-wiring.md), [Screens & shared ViewModel](../objects/ui/screens.md) | `DiContainer.viewModelFactory`, `AppNavHost` routes/savedStateHandle keys, `HomeViewModel` constructor if new use case |
| Scan/CN parsing or CIMA lookup | [Barcode lookup](../objects/platform/barcode-lookup.md) | `ScanParsingTest`, `ScannerViewModel`, `ScannerScreen`, savedStateHandle keys in `AppNavHost` |
| Update check, download or install | [Auto-update](../objects/platform/auto-update.md) | release workflow, `GitHubApi` repo, `UpdateDialogs`, `AppNavHost` install permission flow, manifest + `file_paths.xml` |
| Version bump / release process | [Release](../processes/release.md) | `app/build.gradle.kts` version fields, `.github/workflows/release.yml`, [auto-update](../objects/platform/auto-update.md) tag compare |
| Active cabinet / camera / backup folder / alert state | [Device preferences](../objects/notifications/device-preferences.md) | `HomeViewModel` mirrored StateFlows, `SetupScreen`, workers, `DiContainer` |

## Outside the tree

No outside consumers are known besides GitHub Actions (in-repo) and GitHub Releases. Do not move `app/build.gradle.kts`, `app/src/main/`, or `app/schemas/` without checking the owner and CI.
