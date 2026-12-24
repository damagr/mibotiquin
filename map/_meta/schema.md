# Schema - closed node types

Two node types. Frontmatter is parsed by `_tools/index.py` and `_tools/links.py` (line-oriented, not full YAML).

## object (`objects/<cluster>/<slug>.md`)

| field | values |
|---|---|
| `type` | `object` |
| `cluster` | `inventory` · `transfer` · `notifications` · `platform` · `ui` |
| `universe` | `live` · `leftover` · `ghost` |
| `status` | `stub` · `verified` · `stale` |
| `entity` | owning source path (code) |
| `description` | one line for the generated index |
| `verified` | `<date> @ <commit>` — only when status is `verified` |

## process (`processes/<slug>.md`)

| field | values |
|---|---|
| `type` | `process` |
| `status` | `stub` · `verified` · `stale` |
| `description` | one line for the generated index |
| `consumes` | relative `.md` links to object cards read |
| `produces` | relative `.md` links to object cards written or ended at |
| `verified` | `<date> @ <commit>` |

## Card rules

- Cite source as `` `path:line` ``. A claim without a citation is not verified.
- `If you change this` is first-order only: Hits / Does not hit (name the tempting wrong card).
- Never copy code or behavior into a card when a link to source owns it.
- Cards live only under `map/`; never scatter them into `app/src/`.
