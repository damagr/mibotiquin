# Mi Botiquín

Android/Kotlin app (Compose, Room, WorkManager) for a household medicine cabinet; offline first, Spanish UI. Version lives in `app/build.gradle.kts` (`versionName`, `versionCode`).

## Where things live

| Path | What it holds |
|---|---|
| `app/src/main/java/com/mibotiquin/` | source (product); domain, data, presentation, notifications |
| `app/src/main/res/` | Compose resources, strings, drawables, XML |
| `app/src/test/java/com/mibotiquin/` | JVM unit tests (expiry rules, scan parsing, transfer merge) |
| `app/schemas/` | Room exported schemas, one JSON per DB version |
| `map/` | system map for agents: object cards, process cards, change-impact index |
| `.github/workflows/release.yml` | build + GitHub Release on version bump / tag |
| `README.md` | user-facing manual (Spanish), not developer docs |

## Route by task

| If | Go to |
|---|---|
| understand the codebase or a business rule | [map/AGENTS.md](map/AGENTS.md) |
| about to change something, want what it hits | [map/effects/CONTEXT.md](map/effects/CONTEXT.md) |
| add/fix a feature | the owning card in `map/objects/` first, then source |
| change DB schema | [map/objects/inventory/room-database.md](map/objects/inventory/room-database.md) |
| change backup/share format | [map/objects/transfer/backup-format.md](map/objects/transfer/backup-format.md) |
| release | [map/processes/release.md](map/processes/release.md) |

## Commands

- Unit tests: `./gradlew testDebugUnitTest`
- Debug build: `./gradlew assembleDebug`
- Check map links: `python3 -I map/_tools/links.py .`
- Regenerate card indexes: `python3 -I map/_tools/index.py map/objects/<cluster>` (never edit `_index.md` by hand)

## Rules

- The source tree is the source of truth; map cards cite it and never replace it.
- Keep map cards current in the same change as the code they describe.
