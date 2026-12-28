# Contract: Configuration (`application.yaml`)

**Feature**: [spec.md](../spec.md) | **Plan**: [plan.md](../plan.md) | **Source**: NFR-009

Defaults are those of NFR-009 in `INITIAL_REQUIREMENTS.md`; they are not repeated here. This contract states where each prefix is bound and the startup validation rules (any violation fails startup; research R10).

| Prefix | Bound by (record) | Package | Validation at startup |
|---|---|---|---|
| `portfolio.rebalance` | `PortfolioProperties` | `portfoliomanagement.infrastructure.config` | `tolerance-band` ≥ 0 and ≤ 100; `0 ≤ moderate < severe < extreme ≤ 100`; all with ≤ 2 decimals |
| `market-data.availability` | `MarketDataProperties` | `marketdata.infrastructure.config` | `max-units-per-stock` > 0 |
| `market-data.current-price.latency-ms` | `MarketDataProperties` | same | `0 ≤ min ≤ max` |
| `market-data.current-price.variation-bands` | `MarketDataProperties` | same | non-empty; `max` strictly ascending, each > 0, last ≤ 90.00; each `probability` > 0; probabilities add up to 100 |
| `market-data.price-history.latency-ms` | `MarketDataProperties` | same | `0 ≤ min ≤ max` |
| `market-data.price-history.daily-variation-percent` | `MarketDataProperties` | same | `min ≤ max`; `min > -100` |
| `market-data.price-history.starting-price` | `MarketDataProperties` | same | `min ≤ max`; `min ≥ min-close` |
| `market-data.price-history.min-close` | `MarketDataProperties` | same | > 0 |
| `market-data.price-history.cache.capacity` | `MarketDataProperties` | same | > 0 |
| `market-data.price-history.file` *(technical, research R2)* | `MarketDataProperties` | same | a Spring resource location (`file:` or `classpath:`); empty = a new temp file; when `generate: false` it must exist and parse |
| `market-data.price-history.generate` *(technical, research R2)* | `MarketDataProperties` | same | default `true`; `false` only in the `e2e` profile |
| `simulation.random-seed` | `SimulationProperties` | `shared.infrastructure.config` | empty or a long |
| `seeding` | `SeedingProperties` | `entrypoints.jobs.config` | `investors` ≥ 0; `initial-balance`: `0 ≤ min ≤ max`, ≤ 2 decimals; `holdings-per-investor`: `1 ≤ min ≤ max`, and `max + 1 ≤` catalog size; `units-per-holding`: `1 ≤ min ≤ max` |
| `seeding` × `market-data.availability` | `StartupDataSeeder` (before creating anything) | `entrypoints.jobs` | `investors × units-per-holding.max ≤ max-units-per-stock` (worst case: every investor holds the same stock) |
| `spring.mvc.apiversion.*` | Spring Boot | — | `use.path-segment: 1`, `supported: 1` (research R1) |

## `e2e` profile (`src/test/resources/application-e2e.yaml`)

- `simulation.random-seed`: fixed (e.g. `42`).
- Latencies: `{ min: 0, max: 5 }` for both current price and price history.
- `market-data.price-history.generate: false` and `file: classpath:marketdata/price-history-e2e.json`, a test JSON with known closes for every catalog ticker.
- `PriceVariationSource` replaced by a test bean whose variations are set in Given steps (`testing.md`).
