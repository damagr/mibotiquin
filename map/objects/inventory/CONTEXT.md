# inventory - what is stored and what it means

One job: the domain model and Room persistence that every other area reads.

- [Product](product.md) — item in a cabinet: barcode, category display name, quantity, expiry.
- [Cabinet](cabinet.md) — a named container of products ("botiquín"); names are unique.
- [Category](category.md) — "familia": predefined Medicamentos plus user-created families; joined to products by display name.
- [ExpiryStatus](expiry-status.md) — OK/SOON/CRITICAL/EXPIRED/EMPTY derived from quantity and month delta.
- [Room database](room-database.md) — entities, DAOs, mappers, migrations 1→5, exported schemas.

Read the card, then the cited source under `app/src/main/java/com/mibotiquin/domain/` and `data/local/`.
