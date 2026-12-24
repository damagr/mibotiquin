# notifications - scheduled checks and on-device preferences

One job: the WorkManager jobs and SharedPreferences state that run outside the UI.

- [Expiry alerts](expiry-alerts.md) — daily worker, monthly cadence, individual/summary notifications, action receiver.
- [Device preferences](device-preferences.md) — SharedPreferences: active cabinet, camera flag, backup folder URI, alert schedule and per-product alert state.

The weekly auto-backup worker writes through [backup format](../transfer/backup-format.md).
