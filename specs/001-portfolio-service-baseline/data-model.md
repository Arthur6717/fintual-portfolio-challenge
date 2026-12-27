# Data Model: Portfolio Management Service Baseline

**Feature**: [spec.md](./spec.md) | **Plan**: [plan.md](./plan.md) | **Research**: [research.md](./research.md)

Lightweight DDD (`domain.md`): entities with a `UUID` id assigned at creation and methods that enforce their own invariants, plus domain services for logic that spans entities. All money and percentages are `BigDecimal` handled through `shared/domain/Amounts` (FR-005); quantities are whole `int`/`long` units. Storage is in memory (NFR-001); repositories return and store copies (research R7).

Notation: **PK** = identity; **ref** = id of an entity in another context (never an object reference); *invariant* = enforced by the entity and broken with a `DomainException` subclass.

---

## Top-level `shared/domain`

| Element | Kind | Purpose |
|---|---|---|
| `Amounts` | helper | `truncate(x)` (2 dec, DOWN), `divide(a, b)` (10 dec, DOWN; throws on zero divisor), `wholeSharesDown(x)`, `wholeSharesUp(x)`, `normalize(x)` (scale 2 for a value already checked to have ≤ 2 decimals; never rounds), `hasAtMostTwoDecimals(x)` |
| `DomainException` | abstract unchecked | base of every broken invariant → 422 |
| `NotFoundException` | unchecked (not a `DomainException`) | unknown path id → 404 |
| `@UseCase` | annotation | already exists |
| `Tickers.GOVT` | constant | the debt fund's name, never a Stock |

---

## Investors (`investors`) — FR-001

### Investor
| Field | Type | Rules |
|---|---|---|
| `id` | UUID | **PK** |
| `name` | String | required, not blank after trim |
| `accountId` | UUID | **ref** Account, set at creation |
| `portfolioId` | UUID | **ref** Portfolio, set at creation |

- Lifecycle: created only (no update, delete or deactivate).
- Creation order (orchestrated by `CreateInvestorUseCase`): open account (Accounts) → create portfolio (Portfolio Management) → save investor. Returns the three ids.
- Exceptions: `InvalidInvestorException` (blank name).

---

## Accounts (`accounts`) — FR-002, FR-004 (balance), FR-012

### Account
| Field | Type | Rules |
|---|---|---|
| `id` | UUID | **PK** |
| `investorId` | UUID | **ref** Investor; exactly one account per investor (*invariant*, checked on open) |
| `balance` | BigDecimal (2 dec) | the `GOVT` balance; *invariant* ≥ 0 |

Methods (each returns the new balance):
- `increase(amount)` — amount > 0; used by deposits and sell proceeds.
- `decrease(amount)` — amount > 0; *invariant* `amount ≤ balance`, else `InsufficientFundsException`.
- Opening: `initialBalance ≥ 0` with at most 2 decimals, trailing zeros not counted (FR-012), else `InvalidAmountException`; stored as `Amounts.normalize(initialBalance)`.

### Deposit
| Field | Type | Rules |
|---|---|---|
| `id` | UUID | **PK** |
| `accountId` | UUID | **ref** Account; must exist (else `AccountNotFoundException` → 404) |
| `amount` | BigDecimal (2 dec) | > 0, at most 2 decimals, trailing zeros not counted (FR-012); never truncated (else `InvalidAmountException`); stored normalized to 2 decimals |
| `timestamp` | Instant | from the injected `Clock` |

- Immutable record of money received; a retry creates another deposit (no idempotency).

Exceptions: `InsufficientFundsException`, `InvalidAmountException`, `AccountAlreadyExistsException` (second account for one investor), `AccountNotFoundException` (`NotFoundException`).

---

## Portfolio Management (`portfoliomanagement`) — FR-003, FR-004, FR-007, FR-011

### Portfolio
| Field | Type | Rules |
|---|---|---|
| `id` | UUID | **PK** |
| `accountId` | UUID | **ref** Account; exactly one portfolio per account |
| `holdings` | Map<ticker, Holding> | no entry with quantity 0 |
| `targetAllocation` | TargetAllocation (nullable) | none until first set |

Methods:
- `addStocks(ticker, quantity)` — quantity > 0; creates or increases the Holding.
- `removeStocks(ticker, quantity)` — quantity > 0; *invariant* ticker held and `quantity ≤ held`, else `InsufficientHoldingsException`; removes the Holding when it reaches 0.
- `replaceAllocation(allocation)` — replaces as a whole.
- `requireAllocation()` — `AllocationNotDefinedException` when none (FR-011, rebalance).
- `copy()` — deep copy for the repositories (research R7).

### Holding
| Field | Type | Rules |
|---|---|---|
| `id` | UUID | **PK** |
| `ticker` | String | a catalog ticker; never `GOVT` |
| `quantity` | long | > 0 |

State: *(absent)* → created by a buy or seeding → quantity grows/shrinks → removed at 0.

### TargetAllocation
| Field | Type | Rules |
|---|---|---|
| `id` | UUID | **PK** |
| `weights` | Map<ticker, BigDecimal> (insertion ordered) | non-empty; each weight > 0 with at most 2 decimals; sum = 100.00 exactly; no `GOVT`; no duplicate ticker |

- Constructed from a list of (ticker, weight) so duplicates are detectable; violations throw `InvalidAllocationException`.
- Catalog existence is checked by the use case through Market Data (`FindStocksPort`), else `UnknownStockException`.

### Order (not persisted)
| Field | Type | Rules |
|---|---|---|
| `id` | UUID | **PK**, for logs and the response |
| `portfolioId` | UUID | **ref** |
| `side` | `BUY` \| `SELL` | |
| `type` | `FILL_OR_KILL` \| `IMMEDIATE_OR_CANCEL` | BUY only; absent for SELL |
| `ticker` | String | catalog ticker, not `GOVT` |
| `requestedQuantity` | long | > 0 |
| `executedQuantity` | long | 0 ≤ executed ≤ requested |
| `price` | BigDecimal (2 dec) | current price used for execution |
| `amount` | BigDecimal (2 dec) | `truncate(executed × price)` |
| `status` | `FILLED` \| `PARTIALLY_FILLED` \| `CANCELLED` | |

State (BUY), decided once under the account lock (research R7):

```text
requested ──fillable = 0──────────────▶ CANCELLED (nothing changes)
     │
     └─fillable > 0 ─ funds < fillable×price ─▶ rejected: InsufficientFundsException (422, nothing changes)
                    └ funds ok ─ reserve ─┬─ reserved = 0 ───────▶ CANCELLED
                                          ├─ reserved = requested ▶ FILLED
                                          └─ 0 < reserved < req. ─▶ PARTIALLY_FILLED (IMMEDIATE_OR_CANCEL only)
```

SELL: `removeStocks` rejects (422) or succeeds → always `FILLED` for the full quantity (sells are not limited by market availability; spec assumption).

### RebalanceReport (output of the domain service, never stored)
| Field | Type |
|---|---|
| `portfolioId` | UUID |
| `investedValue` | BigDecimal (2 dec) |
| `suggestions` | List<RebalanceSuggestion>, ordered SELL, BUY, HOLD, REVIEW, then ticker |

`RebalanceSuggestion`: `ticker`, `action` (`BUY`/`SELL`/`HOLD`/`REVIEW`), `quantity` (0 for HOLD/REVIEW), `amount` (`truncate(quantity × price)`; 0.00 for HOLD/REVIEW), `dropPercent` (2 dec, ≥ 0), `level` (`NORMAL`/`MODERATE`/`SEVERE`/`EXTREME`).

### Domain service: RebalanceCalculator (FR-007)
- Input (plain values): holdings (ticker → quantity), allocation weights, current prices (ticker → price), last closes (ticker → price; one per ticker, a precondition per FR-006), thresholds (tolerance band, moderate, severe, extreme).
- Output: `RebalanceReport`. Pure, no side effects. Algorithm in research R8.

Exceptions: `InsufficientHoldingsException`, `InvalidAllocationException`, `AllocationNotDefinedException`, `UnknownStockException`, `InvalidOrderException` (quantity ≤ 0), `InsufficientUnitsException` (seeding reservation failed), `PortfolioNotFoundException` (`NotFoundException`).

---

## Market Data (`marketdata`) — FR-006, FR-008, FR-009, FR-010, NFR-002, NFR-010

### Stock
| Field | Type | Rules |
|---|---|---|
| `id` | UUID | **PK** |
| `ticker` | String | unique; a NASDAQ-100 constituent; never `GOVT` |

- The catalog is loaded once at startup from a classpath resource (`marketdata/nasdaq-100.txt`) and never changes while running.

### StockAvailability
| Field | Type | Rules |
|---|---|---|
| `id` | UUID | **PK** |
| `ticker` | String | one per Stock |
| `maxUnits` | long | from `max-units-per-stock` |
| `availableUnits` | long | *invariant* `0 ≤ available ≤ maxUnits` |

Methods:
- `reserveAllOrNothing(quantity)` → `quantity` if `available ≥ quantity`, else 0 (FILL_OR_KILL).
- `reserveUpTo(quantity)` → `min(quantity, available)` (IMMEDIATE_OR_CANCEL).
- `release(quantity)` — *invariant* result ≤ `maxUnits`, else `IllegalStateException` (cannot happen: only reserved units are returned).

State: starts at `maxUnits`; seeding and buys reserve; sells release. Changed only inside `InMemoryStockAvailabilityRepository.update(...)` (atomic per ticker).

### PriceHistory
| Field | Type | Rules |
|---|---|---|
| `id` | UUID | **PK** |
| `ticker` | String | |
| `closes` | immutable List<DailyClose>, ascending by date | may be empty (no history) |

- `lastClose()` → `Optional<BigDecimal>`: the last element, O(1) (FR-009).
- `DailyClose`: `date` (LocalDate), `close` (BigDecimal, 2 dec, ≥ `min-close` when generated).
- Generated once at startup (research R3); immutable while running (NFR-002).

### VariationBand (configuration-derived)
| Field | Type | Rules |
|---|---|---|
| `maxPercent` | BigDecimal | strictly ascending across bands; last ≤ 90.00 |
| `probability` | int | > 0; all bands add up to 100 |

- Domain function `CurrentPrice.apply(lastClose, variationPercent)` → `truncate(lastClose × (100 + v) / 100)` (FR-006).

### Cached history (infrastructure, not domain)
- `LruPriceHistoryCache`: `LinkedHashMap<String, CompletableFuture<PriceHistory>>` with access order, capacity from `cache.capacity`, one `ReentrantLock` (NFR-010, research R6).

Exceptions: `UnknownStockException` (ticker not in catalog), `PriceUnavailableException` (FR-006, research R14).

---

## Relationships

```text
Investor 1 ──── 1 Account 1 ──── 1 Portfolio 1 ──── 0..* Holding
                   │                  └──── 0..1 TargetAllocation
                   └── 0..* Deposit
Holding.ticker ─ ─ ─ (by ticker only) ─ ─ ─▶ Stock 1 ── 1 StockAvailability
                                             Stock 1 ── 1 PriceHistory
```

Cross-context links are ids or tickers only (`architecture.md`, "Between contexts").
