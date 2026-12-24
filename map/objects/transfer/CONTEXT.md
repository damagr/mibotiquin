# transfer - backup, share and device-to-device JSON

One job: how cabinets and products leave and enter the device.

- [Backup format & merge](backup-format.md) — JSON shapes, format detection, last-write-wins merge by cabinet name.
- [LocalTransfer](local-transfer.md) — same-WiFi NSD + socket transport that reuses the JSON import.

Flow is described in [backup-and-transfer](../../processes/backup-and-transfer.md). Wire types live in `CabinetTransferManager.kt`.
