---
type: object
cluster: transfer
universe: live
status: verified
verified: 2026-12-24 @ 1fad896
description: Same-WiFi device transfer over NSD and TCP sockets carrying backup JSON
entity: app/src/main/java/com/mibotiquin/data/transfer/LocalTransfer.kt
---

# LocalTransfer

Direct device-to-device transfer on the same WiFi: NSD advertises `_mibotiquin._tcp.`, receiver opens an ephemeral `ServerSocket`, sender writes the JSON and closes output, receiver replies one ACK line (`OK` or `ERR:...`) (`LocalTransfer.kt:20-28`, `:210-227`).

## Why this shape

No files and no cloud: the receiver imports the same JSON through `transferManager.importJson` and answers with an ACK derived from `ImportResult` (`:104-126`). After a successful receive it triggers `ExpiryCheckWorker.runCheck` immediately (`:80-85`). The listener loop stays open until stopped; `LocalTransferViewModel.onCleared` calls `stopAll` (`LocalTransferViewModel.kt:109-111`).

## Shape

- `DiscoveredDevice(name, host, port)` (`:45`).
- `TransferResult`: Sent, Received, RejectedOlderLocal, Error (`:47-52`).
- Receiver: `startReceiving` / `stopReceiving`; sender: `startDiscovery` / `stopDiscovery` / `sendTo`; `stopAll` (`:60`, `:129`, `:172`, `:200`, `:208`, `:250`).
- Sender side in `LocalTransferViewModel.sendTo` exports active cabinet or full backup first (`LocalTransferViewModel.kt:88-103`).

Citations: `app/src/main/java/com/mibotiquin/data/transfer/LocalTransfer.kt:29`, `:60`, `:210`

## Connected to

- **owns:** [backup-and-transfer](../../processes/backup-and-transfer.md) the WiFi leg.
- **owned-by:** `DiContainer.localTransfer` (`MiBotiquinApplication.kt:96`).
- **joins:** [Backup format](backup-format.md) (`importJson`, `exportJson`, `exportAllJson`); [expiry alerts](../notifications/expiry-alerts.md) post-import check; `LocalTransferViewModel`.
- **looks-like-but-is-not:** share-sheet/file export (SAF, cache files) does not use sockets.

## If you change this

- **Hits:** ACK protocol must match `TransferResult` and `sendTo` parsing; [backup format](backup-format.md) for payload changes; Android manifest network/NSD permissions.
- **Does not hit:** file-based import/export or update APK download.

## Surfaces

| Surface | Role |
|---|---|
| Settings → Compartir y transferir | receive/listen and send via `LocalTransferViewModel` |
| peer device | same app, same WiFi |

## Discrepancy to verify

The class comment says `INTERNET` is already declared (`LocalTransfer.kt:21-22`), but `app/src/main/AndroidManifest.xml:6-9` declares only `CAMERA`, `POST_NOTIFICATIONS`, `REQUEST_INSTALL_PACKAGES` (NSD also needs network permission on normal Android). Confirm on device before relying on this path.

## See

- Source: `app/src/main/java/com/mibotiquin/data/transfer/LocalTransfer.kt`
