# processes - movements that repeat

One job: the real end-to-end flows an editor can break.

- [Add product](add-product.md) — scan/lookup → form → dedupe/save.
- [Expiry check](expiry-check.md) — daily worker → decide → notify → action.
- [Backup and transfer](backup-and-transfer.md) — export → move → import/merge → recheck.
- [Auto-update](auto-update.md) — check GitHub → backup → download → install.
- [Release](release.md) — bump version → workflow tags/builds/publishes GitHub Release.

Each card names `consumes` / `produces` object cards, so `_tools/links.py` checks the graph.
