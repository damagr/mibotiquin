# platform - app wiring and external services

One job: how the app starts, looks up medicines online, and updates itself.

- [App wiring](app-wiring.md) — `MiBotiquinApplication`, manual DI container, WorkManager scheduling, `MainActivity` intents, `AppNavHost`.
- [Barcode lookup](barcode-lookup.md) — GS1/CN parsing, CIMA API lookup, scanner state machine, prospecto URL.
- [Auto-update](auto-update.md) — GitHub release check, APK download/install, pre-update backup.
