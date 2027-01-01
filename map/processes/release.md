---
type: process
status: verified
verified: 2026-12-24 @ 1fad896
description: Version bump or v* tag triggers GitHub Actions to tag, build release APK and publish release
consumes:
  - ../objects/platform/auto-update.md
produces: []
---

# Release

A version bump in `app/build.gradle.kts` (pushed to master) or a pushed `v*` tag becomes a signed release APK on GitHub Releases, which the in-app updater reads.

## Input → Movement → Output

Input is a commit whose `versionName` changed (or a `v*` tag) plus repository secrets. Movement is `.github/workflows/release.yml`: detect version, create tag `v<versionName>`, decode keystore, generate wrapper, `assembleRelease`, create GitHub Release with the APK and last commit body, prune older release assets. Output is the release (asset + tag) consumed by [auto-update](auto-update.md).

## Why this shape

Version is single-sourced from `app/build.gradle.kts` (`app/build.gradle.kts:30-31`), so the workflow greps it and skips if unchanged or tag already exists (`release.yml:19-38`). Keystore is injected from secrets (local `keystore.properties`/`release.jks` are gitignored but also present in the working tree — do not commit them).

## Steps

1. Workflow triggers on push to `master` or of `v*` tags (`release.yml:3-6`).
2. Detect version: compare `versionName` to `HEAD~1`, skip if same or tag exists (`release.yml:19-39`).
3. Create and push tag `v<versionName>` when triggered by a branch push (`release.yml:41-47`).
4. Decode keystore, write `keystore.properties`, regenerate Gradle wrapper, run `./gradlew assembleRelease` (`release.yml:49-77`).
5. Create GitHub Release with `app/build/outputs/apk/release/*.apk` and last commit message as notes (`release.yml:79-87`).
6. Prune APK assets from all releases except the latest (`release.yml:89-104`).
7. App side: `UpdateChecker` reads `repos/damagr/mibotiquin/releases/latest` and compares `tag_name` to `VERSION_NAME` (`GitHubApi.kt:8-9`, `UpdateChecker.kt:27-33`).

## If you change this

- **Hits:** [Auto-update](../objects/platform/auto-update.md) (version compare, asset URL), signing config in `app/build.gradle.kts`, `GitHubApi` repo coordinates.
- **Does not hit:** [Expiry alerts](../objects/notifications/expiry-alerts.md), Room schema.

## Surfaces

| Surface | Role |
|---|---|
| GitHub Actions | builds and publishes |
| GitHub Releases | hosts APK + notes |
| in-app `UpdateChecker` | consumes latest release |

## See

- Source: `.github/workflows/release.yml`
- Source: `app/build.gradle.kts:30`
