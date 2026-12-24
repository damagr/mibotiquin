---
type: object
cluster: inventory
universe: live
status: verified
verified: 2026-12-24 @ 1fad896
description: Derived urgency state from quantity and month delta
entity: app/src/main/java/com/mibotiquin/domain/model/ExpiryStatus.kt
---

# ExpiryStatus

Computed urgency of a product: `OK`, `SOON`, `CRITICAL`, `EXPIRED`, `EMPTY`.

## Why this shape

Status is never stored; it is derived from `quantity`, `isNonPerishable`, and whole-month delta between now and expiry month (`Product.kt:28-36`). Calendar months, not days: comments in `ExpiryStatus.kt:4-8` still mention day ranges (30/8-30/1-7) and are stale — the code wins.

## Shape

- `quantity <= 0` → EMPTY (checked first, even if non-perishable or expired).
- `isNonPerishable` → OK.
- `monthsUntilExpiry < 0` → EXPIRED; `<= 1` → CRITICAL; `<= 3` → SOON; else OK (`Product.kt:22-36`).
- Covered by `ExpiryLogicTest` (`app/src/test/java/com/mibotiquin/ExpiryLogicTest.kt:39-82`).

Citations: `app/src/main/java/com/mibotiquin/domain/model/ExpiryStatus.kt:3`, `app/src/main/java/com/mibotiquin/domain/model/Product.kt:28`

## Connected to

- **owns:** the five-state label shown by `ProductCard`, `ExpiringProductsScreen`, and notifications.
- **owned-by:** [Product](product.md).
- **joins:** `ExpiryCheckWorker` selects only SOON/CRITICAL/EXPIRED (`ExpiryCheckWorker.kt:47-52`); EMPTY is only a list filter / "Agotados".
- **looks-like-but-is-not:** `UpdateState` is network/update progress, unrelated.

## If you change this

- **Hits:** [expiry alerts](../notifications/expiry-alerts.md) (filter and state-change trigger), `ExpiryLogicTest`, UI colors/labels, README color legend.
- **Does not hit:** DB schema, backup JSON (stores raw `expiryDate`/`quantity`).

## Surfaces

| Surface | Role |
|---|---|
| ProductCard / Home filters | reads status |
| ExpiringProductsScreen | filters SOON/CRITICAL/EXPIRED |
| ExpiryCheckWorker | reads and persists last notified status |

## See

- Source: `app/src/main/java/com/mibotiquin/domain/model/ExpiryStatus.kt`
