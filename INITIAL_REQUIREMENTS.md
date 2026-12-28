# Initial Requirements: Portfolio Management Service

## Functional Requirements

### FR-001: Investors
- The system must provide an **Investors** domain (investors are the users of the app).
- Investors can only be **created**. Deleting or deactivating investors is out of scope.
- An investor is created with a name and an initial balance (≥ 0, with at most 2 decimals as in FR-012), through the API or by the startup data seeding (NFR-008). Creating an investor also creates its account (FR-002), holding that balance, and the account's portfolio (FR-003). The response returns the three ids.

### FR-002: Accounts
- The system must provide an **Accounts** domain.
- Creating an investor must automatically create **one investment account** for them (exactly one account per investor).
- Closing accounts is out of scope.
- This domain manages the account funds that belong to the investor.
- The account balance increases through the initial balance (FR-001), deposits (FR-012) and sells (FR-004), and only decreases through buys. There are no withdrawals.

### FR-003: Portfolios
- The system must provide a **Portfolio** domain.
- Creating an account must automatically assign a **portfolio** to it (exactly one portfolio per account).
- A portfolio holds **stock positions** (holdings): the quantity of each stock the investor owns. Positions belong to the Portfolio domain, since portfolio rules (e.g. not selling more than owned) apply to them.
- A portfolio refers to a stock only by its **ticker**. Stock data such as prices is owned by the Market Data domain (see FR-008).
- The API must expose an endpoint to **buy** a requested quantity of stocks into a portfolio, limited by the money available in the account (Non-Functional Requirement).
- The API must expose an endpoint to **sell** stocks from a portfolio (Non-Functional Requirement).
- A portfolio can be viewed: it returns its holdings (ticker and quantity) and the account's `GOVT` balance.

### FR-004: Buy orders
- When an investor buys stocks, available account funds must be rigorously verified; otherwise, the transaction is rejected.
- Two buy order types must be supported:
  - **FILL_OR_KILL (FOK):** If the number of shares of a ticker available in the market is less than the desired purchase quantity, the transaction is canceled.
  - **IMMEDIATE_OR_CANCEL (IOC):** If the number of shares of a ticker available in the market is less than the desired purchase quantity, the transaction is executed only for the maximum number of shares available.
    Funds are checked against this fillable quantity (the requested quantity limited by the units available); if the balance cannot cover it, the whole order is rejected, never reduced to what the balance can pay.
- An account has a single balance: all money not invested in stocks, held in a debt fund named **`GOVT`**.
- The `GOVT` balance is **always available** for buying stocks. A buy decreases it by the amount spent; a sell increases it by the proceeds (quantity × current price, truncated as in FR-005).
- `GOVT` earning a return (interest or price changes) is out of scope.

### FR-005: Monetary amounts
- All monetary amounts must use `BigDecimal` strictly, with **2 decimal places**, and must **never be rounded**: when an operation produces more decimals, the extra digits are **truncated** (`RoundingMode.DOWN`) ‹‹(Non-Functional Requirement)››.
- Stock quantities are always **whole units**; fractional shares are not supported.

### FR-006: Current Price use case
- This use case belongs to the **Market Data** domain (FR-008).
- A **Current Price** use case must return the current price of each stock. It is primarily used:
  - when a purchase is made, and
  - when simulating which stocks should be bought or sold (see FR-007).
- It must support requesting the current prices of **several tickers in a single call**, returning all of them together.
- The current price is calculated at the time of each request by applying a random variation to the stock's last closing price (FR-009). The variation ranges from **-90% to +90%** and follows weighted bands (configurable, NFR-009):

  | Variation vs. last close | Probability |
  |---|---|
  | from -90% to below -20% | 10% |
  | from -20% to below -13% | 5% |
  | from -13% to below -7% | 10% |
  | from -7% to 0% | 25% |
  | above 0% to +7% | 25% |
  | above +7% to +13% | 10% |
  | above +13% to +20% | 5% |
  | above +20% to +90% | 10% |

  - About 80% of variations fall within ±20%, and 20% outside that range (10% down, 10% up)
  - A band is chosen by its probability, then a value is picked uniformly within it
  - Band limits match the price-drop levels of the rebalance (FR-007): a variation of exactly -20% is Severe, not Extreme. The 90% maximum guarantees the price never reaches zero or goes negative.
- Every catalog ticker always has a price history generated at startup (NFR-002), so its current price can always be derived from its last close. If a ticker somehow has no history, the current price request fails and is rejected (422, `PriceUnavailableException`).

### FR-007: Rebalance use case
- This use case belongs to the **Portfolio** domain: it works on the portfolio's holdings and target allocation, and obtains prices only through the Current Price (FR-006) and Last Close Price (FR-009) use cases.
- A **rebalance** use case must be exposed through an endpoint.
- It returns a **report** of which stocks should be bought and which should be sold so that the portfolio matches its target allocation (e.g. 40% META, 60% AAPL).
- The rebalance is a **read-only simulation**: it only suggests and reports, and must **never** buy or sell stocks.
- **Strict rule:** the `GOVT` debt fund (uninvested available money) must **never** be included in the allocation or in the rebalance calculation.
- The target allocation weights must add up to **100%**; an allocation that does not is rejected when it is defined (FR-011), not during the rebalance.

#### Calculation
Current prices change on every request (FR-006), so a rebalance obtains each ticker's current price once and uses that same price in every step below (invested value, differences, share quantities and drop).

1. **Invested value** = ∑ (quantity × current price) of every stock held, excluding `GOVT`.
2. For every ticker that is held **or** present in the allocation:
   - **Target value** = invested value × target weight. A ticker held but absent from the allocation has a weight of 0, so it is sold entirely.
   - **Difference** = target value − current value. Positive means **BUY**, negative means **SELL**, zero means no action.
3. The difference is converted into a whole number of shares at the current price:
   - **BUY** quantities are rounded **down**, so a suggestion never spends more than the difference.
   - **SELL** quantities are rounded **up**, so sales free enough money for the suggested purchases.
   - Suggestions with a quantity of 0 are omitted.
4. **Tolerance band:** no suggestion is made for a ticker whose current weight (current value / invested value) is within **±5 percentage points** of its target weight. It does not apply to tickers absent from the allocation.
5. **Price-drop levels:** for each remaining suggestion, the drop is `(last close − current price) / last close`, as a percentage truncated to 2 decimals. A rising price counts as 0%. The level only filters the suggestion from steps 2–4; it never creates, changes or enlarges one:

   | Drop vs. last close | Level | Effect on the suggestion |
   |---|---|---|
   | ≤ 7% | Normal | Kept as calculated |
   | > 7% and ≤ 13% | Moderate | BUY is kept; SELL becomes **HOLD** |
   | > 13% and ≤ 20% | Severe | Becomes **HOLD** |
   | > 20% | Extreme | Becomes **REVIEW** (manual review, no automatic suggestion) |

6. The report lists each ticker with a suggestion (ticker, action `BUY`/`SELL`/`HOLD`/`REVIEW`, quantity, amount, drop % and level), **sells first**, together with the invested value used for the calculation. The amount is the quantity × current price, truncated as in FR-005. `HOLD` and `REVIEW` have a quantity of 0 and an amount of 0.00.

- The band and the level thresholds above are defaults; their values come from configuration (NFR-009).

#### Edge cases
- Portfolio already balanced: empty report.
- Ticker in the allocation but not held: only BUY.
- Ticker held but not in the allocation: SELL of the whole position.
- Empty portfolio (invested value of 0): empty report, since `GOVT` is never counted.
- BUY difference smaller than the price of one share: no suggestion for that ticker.
- Drop of exactly 7.00%, 13.00% or 20.00%: falls in the lower level (thresholds are "greater than").
- Ticker without closing price history: cannot happen, since every catalog ticker has a generated history (FR-006, NFR-002).
- Ticker absent from the allocation with a Severe or Extreme drop: HOLD or REVIEW instead of selling the whole position.
- A HOLD or REVIEW suggestion does not change the suggestions of the other tickers.
- Current weight exactly 5 points away from the target: within the band, no suggestion.

### FR-008: Market Data
- The system must provide a **Market Data** domain, separate from Portfolio, that owns the **stock catalog** (available tickers), the **current prices**, the **units available in the market** for each stock (FR-010) and the **daily closing price history (last three months; in this case, only NASDAQ-100 tickers are considered)**.
- Stocks exist independently of any portfolio: their prices change whether or not an investor holds them.
- Market Data must know how many units each executed order takes from or returns to the market: a buy deducts the purchased quantity and a sell adds the sold quantity back (FR-010). It receives only the ticker and quantity of each order, not who placed it, so it still has no knowledge of investors, portfolios or allocations.
- Other domains consume prices only through the **Current Price** (FR-006) and **Last Close Price** (FR-009) use cases.

### FR-009: Last Close Price use case
- This use case belongs to the **Market Data** domain (FR-008) and is separate from Current Price (FR-006) because they return different data: the rebalance (FR-007) needs both, while buy orders only need the current price. Both read the last closing price through the same price history cache (NFR-010), so the history latency is only paid on a cache miss.
- It returns each ticker's **last closing price**: the most recent entry of the price history, regardless of the current day of the week (weekends and holidays are not excluded in this case). If a ticker has no history, none is returned for it.
- It must support requesting **several tickers in a single call**, and reads go through the price history cache (NFR-010), which loads and stores a ticker's history on a cache miss.
- It is used by the rebalance use case (FR-007) for the price-drop levels.

### FR-010: Stock availability
- Each NASDAQ-100 stock has a fixed maximum of **100 units** available for purchase in the market, shared by all investors.
- An executed buy order deducts the purchased quantity from the stock's available units; an executed sell order adds the sold quantity back.
- Stocks assigned by the startup data seeding (NFR-008) also come out of these units.
- These are the shares "available in the market" that FILL_OR_KILL and IMMEDIATE_OR_CANCEL orders check (FR-004).

### FR-011: Target allocation
- Each portfolio has one target allocation: a weight per ticker (e.g. 40% META, 60% AAPL), set or replaced as a whole.
- Weights are percentages with 2 decimals, each greater than 0, adding up to exactly 100%. Every ticker must exist in the stock catalog (FR-008), and `GOVT` is never allowed (FR-007). An allocation that breaks any of these rules is rejected.
- Setting the allocation never buys or sells anything; it only changes what the rebalance (FR-007) compares against.
- Rebalancing a portfolio that has no allocation yet is rejected.

### FR-012: Deposits
- An investor can deposit money into their account. The amount must be greater than 0 and have at most 2 decimals. An amount with more decimals is rejected, never truncated: FR-005 truncation applies to amounts the system calculates, not to money it receives. Trailing zeros do not count as decimals (`stripTrailingZeros().scale() ≤ 2`): 10.500 is accepted and stored as 10.50, while 10.555 is rejected. The same rule applies to an investor's initial balance (FR-001).
- A deposit increases the `GOVT` balance, which is available for buys right away.
- Each deposit is kept as a record (id, account id, amount, timestamp). A deposit to an unknown account is rejected.
- There are no withdrawals: the balance only decreases through buys (FR-002).
- Idempotency is out of scope: a retried request creates a second deposit.

### FR-013: Investor listing
- The API lists every investor, both the ones created through the API (FR-001) and the ones seeded at startup (NFR-008), so their ids can be used in the other endpoints.
- Each item returns the investor id, name, account id and portfolio id. No balances, holdings or prices: the balance and holdings come from the portfolio view (FR-003), and prices are not exposed by this endpoint.
- The list is ordered by investor name, then by id. With no investors it is empty (200, never 404).
- Names are compared ignoring letter case and accents, with a language-neutral collation (`java.text.Collator` for `Locale.ROOT`, `PRIMARY` strength): "Álvaro" sorts next to "Alberto", and "ana" next to "Ana". Names that compare equal are ordered by id, compared as the canonical lowercase text the API returns (not `UUID.compareTo`, which compares the ids as signed numbers).
- Pagination and filters are out of scope (the startup data is small).


## Non-Functional Requirements

### NFR-001: Persistence
- All data is persisted **in memory** only.

### NFR-002: Price history
- Applies to the daily closing price history defined in FR-008 (last 3 months, NASDAQ-100).
- The chosen data structures must be efficient, with lookups **preferably O(1)**.
- The history is stored in a JSON file, treated as an **external service**: each read simulates a latency of **100 to 1000 ms**, and reads go through the LRU cache of NFR-010.
- The file's closing prices are dynamic: they are generated randomly every time the application starts, each daily close varying from the previous one by a random **-7% to +7%**, up or down. The history does not change while the application runs.
- Each ticker's first close is drawn, with the random seed (NFR-009), from a configurable **starting-price range** (default 50.00 to 500.00); the daily variations are applied from it.
- Every generated close is truncated as in FR-005 and is at least a configurable **minimum close** (default **1.00**): a close that would truncate below it stays at the minimum.

### NFR-003: Parallel price retrieval
- The current price lookup simulates an external API call that takes between **100 and 1000 ms** per request (we can use `Thread.sleep(t)` or similar functionalities to simulate that time).
- When an investor holds N stocks, the N current price requests must run **in parallel** (using `CompletableFuture` or a similar mechanism ‹‹evaluate the most optimal alternative for the given case››).
- Parallel execution is handled **inside the Market Data service**, behind the multi-ticker requests of FR-006 and FR-009. Consumers such as Rebalance (FR-007) and buy orders (FR-004) are unaware of it.
- All these domains, the existence of threads (concurrency) is relatively "unknown". However, they must be thread-safe.
- When handling money, concurrency is a critical concern; therefore, any services that deal with money must be entirely thread-safe.

### NFR-004: Naming
- In the code, shares are always referred to and named as **"Stocks"**.
- `Stock` refers to the market instrument (Market Data). An investor's position in a portfolio is named `Holding`.

### NFR-005: Documentation
- The service must be documented with **Mermaid** diagrams following the **C4 model**, inside the `/docs` directory.

### NFR-006: Testing
- The service must include **unit**, **end-to-end** and **ArchUnit** tests.
- Code coverage must be **at least 80%**, and tests must cover edge and boundary cases.

### NFR-007: Instrumentation/Observability
- This service does not include tracing and metrics via OpenTelemetry or similar tools (out of scope).
- Logs should be included with SLF4j

### NFR-008: Startup data seeding
- A dedicated module/service must create **simulated investors and accounts** every time the application starts.
- It must create **10 investors** (configurable, NFR-009), each with an available balance, stocks assigned by default and a target allocation (FR-011).
- The stocks are assigned directly, without buy orders: no prices are fetched and the balance is not decreased, but their units are reserved in Market Data, so they still come out of the available units (FR-010).
- Each seeded allocation uses the investor's held tickers plus one ticker it does not hold, with equal weights where the last one takes the remainder (e.g. 33.33, 33.33, 33.34). Tickers, quantities and balances are all chosen with the same random seed (NFR-009).

### NFR-009: Configuration
- Every fixed value that modifies business rules or simulations must be defined in `src/main/resources/application.yaml`, never hardcoded: the tolerance band and price-drop levels (FR-007), the current price variation bands (FR-006), the units available per stock (FR-010), the daily variation range, the starting-price range and the minimum close of the price history (NFR-002), the simulated latencies (NFR-002, NFR-003), the cache capacity (NFR-010), the random seed and the startup data (NFR-008).
- Defaults:

  ```yaml
  portfolio:
    rebalance:
      tolerance-band: 5.00          # percentage points
      price-drop-levels:            # % drop vs. last close ("greater than")
        moderate: 7.00
        severe: 13.00
        extreme: 20.00
  market-data:
    availability:
      max-units-per-stock: 100      # units per NASDAQ-100 stock, shared by all investors
    current-price:
      latency-ms: { min: 100, max: 1000 }
      variation-bands:              # |% variation| vs. last close; direction is random (50% up, 50% down)
        - { max: 7.00,  probability: 50 }
        - { max: 13.00, probability: 20 }
        - { max: 20.00, probability: 10 }
        - { max: 90.00, probability: 20 }
    price-history:
      latency-ms: { min: 100, max: 1000 }
      daily-variation-percent: { min: -7.00, max: 7.00 }  # % between consecutive closes, up or down
      starting-price: { min: 50.00, max: 500.00 }        # first close of each ticker, drawn with the random seed
      min-close: 1.00                                    # no generated close is below this
      cache:
        capacity: 50                # tickers (about half of the NASDAQ-100)
  simulation:
    random-seed:                    # empty = new randomness on every start; a number (e.g. 42) makes runs repeatable
  seeding:
    investors: 10
    initial-balance: { min: 10000.00, max: 100000.00 }
    holdings-per-investor: { min: 2, max: 5 }
    units-per-holding: { min: 1, max: 5 }
  ```

- Invalid values (e.g. levels not in ascending order, negative capacity, variation band probabilities not adding up to 100, a band above 90%, a minimum close of 0 or less, a starting-price range with min > max or min below the minimum close, or seeding that could need more units of a stock than are available) must fail at startup.

### NFR-010: Price history cache
- Reads from the price history (NFR-002) must go through an in-memory **LRU cache** built only with the JDK (no external libraries): a `LinkedHashMap` with **access order** enabled (`accessOrder = true`) that overrides **`removeEldestEntry`** to evict the least recently used entry once the capacity is exceeded.
- The cache key is the **ticker** and the value is its 3-month closing price history. Capacity defaults to **50** tickers (NFR-009).
- Only the price history is cached; **current prices are never cached**, since they change on every request.
- The cache must be **thread-safe** (NFR-003). Since `LinkedHashMap` is not thread-safe and, with access order, **even `get` modifies its internal order**, every operation (reads included) must be guarded by a single **exclusive lock** (`synchronized` or a `ReentrantLock`). A read-write lock is not valid here, because reads are also writes.
- A cache miss must load the history **once** per ticker, even when several threads request it at the same time. The lock guards only the map operations: the slow load runs outside it, through a per-ticker future of that history kept in the map, so misses for different tickers load in parallel and misses for the same ticker share one load. If a load fails, its future is removed from the map so the next request retries it; a failed load is never cached.
- Tests must cover: hit, miss, eviction at capacity + 1, access order refreshed by a read, and concurrent access.

### NFR-011: Security
- **Authentication** (verifying who the caller is) and **authorization** (verifying what the caller may access, e.g. only their own portfolio) are **out of scope**.
- All endpoints are therefore public, and identifiers received in requests (investor, account, portfolio) are trusted as given.
- This includes the investor listing (FR-013): any caller sees every investor's name and ids. With authorization in scope, it would be restricted or removed.
