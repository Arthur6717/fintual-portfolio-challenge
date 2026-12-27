# Feature Specification: Portfolio Management Service Baseline

**Feature Branch**: `develop`

**Created**: 2026-12-26

**Status**: Draft

**Input**: User description: "Baseline specification for the whole service: every functional and non-functional requirement in @INITIAL_REQUIREMENTS.md (FR-001 to FR-012 and NFR-001 to NFR-011). Keep each requirement's ID so the spec, plan and tasks trace back to it, and do not restate details already defined there, reference them. Organize user stories by bounded context, in this priority order: P1 Market Data (FR-006, FR-008, FR-009, FR-010, NFR-002, NFR-003, NFR-010); P2 investors, accounts, portfolio view and deposits (FR-001, FR-002, FR-003, FR-012); P3 buy and sell orders (FR-003, FR-004, FR-005); P4 target allocation and rebalance (FR-011, FR-007); P5 startup data seeding (NFR-008). Cross-cutting NFRs (persistence, naming, documentation, testing, observability, configuration, security) apply to every story. Each story must be independently testable"

## How to read this spec

- **Source of truth**: `INITIAL_REQUIREMENTS.md` (project root). Every rule, formula, threshold, default value and edge case cited here as `FR-xxx` / `NFR-xxx` is defined there and is **not** repeated in this document. When this spec and that file disagree, that file wins.
- This spec adds only what the source does not give: the user journeys, their priority, how each one is tested on its own, concrete acceptance examples, measurable success criteria, and the assumptions and open questions found while reading the source.
- Example figures in the scenarios (prices, quantities, balances) are illustrative inputs chosen so the expected result can be checked by hand; the rules that produce the result are the cited requirements.
- How the service is built (contexts, layers, API shape, test layers) is governed by `.claude/CLAUDE.md`, `.claude/rules/` and `.specify/memory/constitution.md`, and is decided in the plan, not here.

## Clarifications

### Session 2026-12-26

- Q: In the rebalance report, should each suggestion's `amount` be the value of the suggested whole-share trade (quantity × current price), or the raw gap between the target value and the current value? → A: The value of the suggested trade: quantity × current price, truncated to 2 decimals (FR-005); 0.00 for HOLD and REVIEW (OQ-1, FR-007 step 6).
- Q: Where should the starting price of each ticker's generated price history come from? → A: From a configurable range (default `market-data.price-history.starting-price: { min: 50.00, max: 500.00 }`), drawn per ticker with the random seed (OQ-2, NFR-002, NFR-009).
- Q: When an IMMEDIATE_OR_CANCEL buy can get enough units from the market but the balance can't pay for all of them, is the whole order rejected or reduced to what the balance pays for? → A: Rejected as a whole. Funds are checked against the fillable quantity (the requested quantity, limited by the units available in the market), never reduced to what the balance can pay (FR-004).
- Q: Should a rebalance reuse each ticker's current price across all its steps? → A: Yes, it obtains each ticker's current price once and uses it in every step (FR-007).
- Q: Is there a minimum for generated closes? → A: Yes, a configurable minimum close (default 1.00); a close that would truncate below it stays at the minimum (NFR-002, NFR-009).
- Q: What happens when a ticker has no price history? → A: It cannot happen, because every catalog ticker gets a generated history at startup. If it ever does, the current price request fails with 422 (FR-006); the FR-007 "treated as Normal" edge case is removed.
- Q: Do trailing zeros count as decimals for received amounts? → A: No. A received amount passes when `stripTrailingZeros().scale() ≤ 2`: 10.500 is accepted and stored as 10.50, 10.555 is rejected. This applies to deposits and to the initial balance (FR-012, FR-001).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Market Data: stock catalog, prices and availability (Priority: P1)

Every other capability needs to know which stocks exist, what they cost now, what they closed at, and how many units are left in the market. Market Data provides that to the rest of the service, for many tickers at once, without knowing who asks or why.

**Requirements covered**: FR-006, FR-008, FR-009, FR-010, NFR-002, NFR-003, NFR-010.

**Why this priority**: buy and sell orders (P3), the rebalance (P4) and the seeding (P5) all depend on prices and available units. Without Market Data nothing else can be valued or traded, so it is the foundation and the first slice to deliver.

**Independent Test**: start the service and exercise the Market Data capabilities directly (current prices, last close prices, unit reservation and release) with no investor, account or portfolio in existence. It delivers a working, shared market simulation that later slices only consume.

**Acceptance Scenarios**:

1. **Given** the service has started, **When** the stock catalog is consulted, **Then** it contains the NASDAQ-100 tickers and does not contain `GOVT` (FR-008).
2. **Given** the service has started, **When** the price history is inspected, **Then** each ticker has about three months of daily closes generated at this start, its first close lies within the configured starting-price range, each close varies from the previous one within the configured daily range and is never below the configured minimum close (1.00 by default), and the history does not change while the service keeps running (NFR-002, FR-008).
3. **Given** tickers `AAPL`, `META` and `MSFT`, **When** their current prices are requested in a single call, **Then** one price is returned for each ticker, each is positive, has 2 decimals truncated (FR-005), and lies within the -90% / +90% variation of that ticker's last close (FR-006).
4. **Given** a multi-ticker current price request, **When** it runs, **Then** the total response time is close to the slowest single lookup and not to the sum of all lookups, and the caller is unaware that lookups ran in parallel (NFR-003).
5. **Given** a large sample of current price requests, **When** the variations are grouped by band, **Then** the observed frequencies match the configured band probabilities (FR-006, NFR-009), and a variation of exactly -20% is counted in the band that the rebalance treats as Severe (FR-006, FR-007).
6. **Given** tickers with history, **When** their last close prices are requested in a single call, **Then** each returns the most recent entry of its history regardless of the day of the week, and a ticker without history is absent from the result (FR-009).
7. **Given** a ticker not yet cached, **When** its history is read twice, **Then** the first read pays the simulated history latency and the second returns without it; current prices are never served from cache (NFR-010, NFR-002).
8. **Given** a full cache (capacity at its configured value), **When** one more ticker is read, **Then** the least recently used ticker is evicted; and **Given** a cached ticker was read just before, **Then** it is not the one evicted (NFR-010).
9. **Given** many concurrent requests for the same uncached ticker, **When** they run, **Then** the history is loaded exactly once and all requests receive it; requests for different uncached tickers load in parallel; and a failed load is not cached, so the next request retries it (NFR-010).
10. **Given** a stock with all its units available, **When** units are reserved and later returned, **Then** the available units decrease and increase by exactly those quantities and never go below 0 nor above the configured maximum (FR-010).
11. **Given** many concurrent reservations of the same stock that together exceed its available units, **When** they run, **Then** the total reserved never exceeds what was available (FR-010, NFR-003).
12. **Given** an invalid Market Data configuration (e.g. band probabilities not adding up to 100, a band above 90%, a negative cache capacity, a minimum close of 0 or less, a starting-price range with min > max or min below the minimum close), **When** the service starts, **Then** startup fails (NFR-009).

---

### User Story 2 - Investors, accounts, portfolio view and deposits (Priority: P2)

A person joins the service as an investor with a name and an initial balance, and immediately gets an account holding that money in `GOVT` and an empty portfolio. They can look at their portfolio at any time and add money to their account through deposits.

**Requirements covered**: FR-001, FR-002, FR-003 (portfolio creation and view), FR-012.

**Why this priority**: an investor with an account and a portfolio is the precondition for every order, allocation and rebalance. Deposits are the only way to add money after creation (FR-002).

**Independent Test**: create an investor, view its portfolio, deposit money and view the portfolio again. No price lookup, order or allocation is needed: the portfolio shows no holdings and a `GOVT` balance equal to the initial balance plus the deposits.

**Acceptance Scenarios**:

1. **Given** no investor named "Ana", **When** an investor is created with name "Ana" and initial balance 1000.00, **Then** the investor, its single account and that account's single portfolio are created, and the three ids are returned (FR-001, FR-002, FR-003).
2. **Given** that investor, **When** its portfolio is viewed, **Then** it shows no holdings and a `GOVT` balance of 1000.00 (FR-003).
3. **Given** an initial balance of 0.00, **When** the investor is created, **Then** creation succeeds with a `GOVT` balance of 0.00; **Given** a negative initial balance or a missing name, **Then** creation is rejected and nothing is created (FR-001).
4. **Given** an account with a balance of 1000.00, **When** 250.50 is deposited, **Then** a deposit record (id, account id, amount, timestamp) is kept, the resulting balance of 1250.50 is returned, and the portfolio view shows a `GOVT` balance of 1250.50 (FR-012).
5. **Given** an account, **When** a deposit of 0, a negative amount, or 10.555 (more than 2 decimals) is attempted, **Then** it is rejected, never truncated, and the balance does not change (FR-012, FR-005).
6. **Given** an unknown account id, **When** a deposit is attempted, **Then** it is rejected as not found; **Given** an unknown portfolio id, **When** it is viewed, **Then** it is reported as not found (FR-012, FR-003).
7. **Given** the same deposit request is sent twice, **When** both are processed, **Then** two deposits are recorded and the balance increases twice (FR-012).
8. **Given** an account with balance 0.00, **When** 100 deposits of 10.00 run concurrently, **Then** the final balance is exactly 1000.00 and 100 deposit records exist (NFR-003).

---

### User Story 3 - Buy and sell orders (Priority: P3)

An investor buys stocks with the money in `GOVT`, choosing whether an order must fill completely or may fill partially, and sells stocks they hold to turn them back into `GOVT` money.

**Requirements covered**: FR-003 (buy and sell), FR-004, FR-005, with FR-006 and FR-010 consumed from Story 1 and accounts from Story 2.

**Why this priority**: trading is the core action an investor takes and the only way a portfolio gains or loses holdings, but it needs Market Data (P1) and an investor with funds (P2) first.

**Independent Test**: with Story 1 and Story 2 in place, create an investor with a known balance, place buy and sell orders while the current price and available units are known, and check the order result, the portfolio view and the stock's available units. No allocation or rebalance is involved.

**Acceptance Scenarios**:

1. **Given** a balance of 1000.00, `AAPL` at a current price of 100.00 and 100 units available, **When** a FILL_OR_KILL buy of 5 `AAPL` is placed, **Then** it is FILLED, the portfolio holds 5 `AAPL`, the `GOVT` balance is 500.00 and `AAPL` has 95 units available (FR-004, FR-010).
2. **Given** only 3 units of `AAPL` available, **When** a FILL_OR_KILL buy of 5 is placed, **Then** it is CANCELLED and the balance, holdings and available units are unchanged (FR-004).
3. **Given** only 3 units of `AAPL` available and enough funds, **When** an IMMEDIATE_OR_CANCEL buy of 5 is placed, **Then** it is PARTIALLY_FILLED for 3, and the balance decreases by the cost of 3 only (FR-004).
4. **Given** 0 units of `AAPL` available, **When** an IMMEDIATE_OR_CANCEL buy is placed, **Then** it is CANCELLED with nothing executed (FR-004).
5. **Given** a balance lower than the cost of the fillable quantity (the requested quantity, limited by the units available), **When** a buy of either type is placed, **Then** it is rejected for insufficient funds and the balance, holdings and available units are unchanged (FR-004).
   - Example: `AAPL` at 100.00, 3 units available, an IMMEDIATE_OR_CANCEL buy of 5. A balance of 300.00 → PARTIALLY_FILLED for 3, since the funds cover the fillable 3. A balance of 250.00 → rejected, not reduced to 2.
6. **Given** a portfolio holding 5 `AAPL` and a current price of 120.00, **When** 2 `AAPL` are sold, **Then** the portfolio holds 3 `AAPL`, the `GOVT` balance increases by 240.00 and `AAPL` gets 2 units back (FR-003, FR-004, FR-010).
7. **Given** a portfolio holding 5 `AAPL`, **When** a sale of 6 `AAPL`, or of a ticker not held, is placed, **Then** it is rejected and nothing changes (FR-003).
8. **Given** an order for `GOVT`, for a ticker outside the catalog, or with a quantity that is 0, negative or fractional, **When** it is placed, **Then** it is rejected and nothing changes (FR-004, FR-005, FR-008).
9. **Given** an order on an unknown portfolio id, **When** it is placed, **Then** it is reported as not found.
10. **Given** a balance of 1000.00 and two concurrent buys that each cost 600.00, **When** they run, **Then** exactly one executes and the balance never goes negative (FR-004, NFR-003).
11. **Given** 100 units of a stock and several investors buying it concurrently for more than 100 units in total, **When** the orders run, **Then** the units sold across all of them never exceed 100, and each investor's balance and holdings match the units they actually received (FR-010, NFR-003).

---

### User Story 4 - Target allocation and rebalance (Priority: P4)

An investor sets the target allocation they want for their portfolio and asks for a rebalance report: a read-only simulation that says what to sell and what to buy to match the target, without touching `GOVT` and without executing anything.

**Requirements covered**: FR-011, FR-007, with FR-006 and FR-009 consumed from Story 1.

**Why this priority**: the rebalance is the central capability the challenge asks for, but it needs a portfolio with holdings (P2, P3) and both price use cases (P1) to produce a meaningful report.

**Independent Test**: with Story 1 and Story 2 in place, give a portfolio known holdings (by buying them, or by the seeding of Story 5) and known current and last close prices, set an allocation, request the rebalance and compare the report with the expected one computed by hand from FR-007. Then confirm that the portfolio view is identical before and after.

**Acceptance Scenarios**:

*Target allocation (FR-011)*

1. **Given** a portfolio, **When** an allocation of 40.00 `META` and 60.00 `AAPL` is set, **Then** it is accepted and replaces any previous allocation as a whole, and the holdings and the `GOVT` balance do not change (FR-011).
2. **Given** a portfolio with an allocation, **When** a new allocation is set whose weights add up to 99.99 or 100.01, contains a weight of 0 or less, a weight with more than 2 decimals, a ticker outside the catalog, `GOVT`, or the same ticker twice, **Then** it is rejected and the previous allocation stays in force (FR-011, FR-007).
3. **Given** a portfolio without an allocation, **When** a rebalance is requested, **Then** it is rejected (FR-011).

*Rebalance (FR-007), with current price equal to last close unless stated*

4. **Given** 10 `AAPL` at 100.00, no `META`, `META` at 50.00 and an allocation of 50.00 `AAPL` / 50.00 `META`, **When** a rebalance is requested, **Then** the report has an invested value of 1000.00 and lists, sells first, `AAPL` SELL 5 with amount 500.00 and `META` BUY 10 with amount 500.00, both at the Normal level.
5. **Given** 11 `AAPL` at 100.00 and 18 `META` at 50.00 (current weights 55% and 45%) and an allocation of 50.00 / 50.00, **When** a rebalance is requested, **Then** the report is empty, because each weight is exactly 5 points from its target (FR-007 step 4).
6. **Given** a portfolio holding a ticker that is not in the allocation, **When** a rebalance is requested, **Then** that ticker is sold entirely, whatever its current weight (FR-007 steps 2 and 4).
7. **Given** a sell suggestion and a drop of 10% vs. last close, **Then** it becomes HOLD; **Given** a buy suggestion and the same drop, **Then** the BUY is kept; **Given** a drop of 15%, **Then** either becomes HOLD; **Given** a drop of 25%, **Then** either becomes REVIEW; HOLD and REVIEW have quantity 0 and amount 0.00 (FR-007 steps 5 and 6).
8. **Given** drops of exactly 7.00%, 13.00% and 20.00%, **Then** they are classified Normal, Moderate and Severe respectively; **Given** a rising price, **Then** the drop is 0% (FR-007 edge cases).
9. **Given** a held ticker absent from the allocation with a Severe or Extreme drop, **Then** it is HOLD or REVIEW instead of a full sale, and the suggestions for the other tickers are the same as if it had been Normal (FR-007 edge cases).
10. **Given** a portfolio with no holdings and any `GOVT` balance, **When** a rebalance is requested, **Then** the report is empty with an invested value of 0.00 (FR-007).
11. **Given** a BUY difference smaller than the current price of one share, **Then** no suggestion is made for that ticker (FR-007 step 3).
12. **Given** any portfolio with an allocation, **When** a rebalance is requested, **Then** its holdings, its `GOVT` balance and the stocks' available units are exactly the same afterwards (FR-007).
13. **Given** price-drop levels or a tolerance band that are invalid (e.g. levels not in ascending order), **When** the service starts, **Then** startup fails (NFR-009).

---

### User Story 5 - Startup data seeding (Priority: P5)

Every time the service starts, it creates a set of simulated investors with balances, holdings and target allocations, so the service can be explored and demonstrated right away without creating data by hand.

**Requirements covered**: NFR-008, with FR-001, FR-002, FR-003, FR-010 and FR-011 reused.

**Why this priority**: it is a convenience on top of the business capabilities. Everything it produces can also be created through Stories 2 to 4, so it comes last.

**Independent Test**: start the service with a fixed random seed and default configuration, then list the seeded investors' portfolios and check their counts, ranges, allocations and the stocks' available units. Restart with the same seed and compare.

**Acceptance Scenarios**:

1. **Given** the default configuration, **When** the service starts, **Then** 10 investors exist, each with one account, one portfolio, a balance, holdings and an allocation within the configured ranges (NFR-008, NFR-009).
2. **Given** a seeded portfolio, **When** its allocation is inspected, **Then** it contains every held ticker plus exactly one ticker not held, with equal weights where the last takes the remainder, adding up to 100.00 (e.g. 33.33 / 33.33 / 33.34) (NFR-008, FR-011).
3. **Given** the seeded holdings, **When** the stocks' available units are inspected, **Then** each stock's units have decreased by exactly the units seeded across all investors, while no price was fetched and no balance was decreased (NFR-008, FR-010).
4. **Given** a fixed random seed, **When** the service starts twice, **Then** the seeded tickers, quantities and balances are identical; **Given** an empty seed, **Then** they may differ between starts (NFR-008, NFR-009).
5. **Given** a seeded investor, **When** they deposit, buy, sell, change their allocation or request a rebalance, **Then** the outcome is the same as for an investor created through the service (Stories 2 to 4).
6. **Given** a seeding configuration that could need more units of a stock than are available, **When** the service starts, **Then** startup fails (NFR-009).

---

### Edge Cases

The edge cases of each requirement are defined in `INITIAL_REQUIREMENTS.md` (most notably FR-007 "Edge cases", FR-006 band limits, FR-012 rejections and NFR-010 cache behavior) and are covered by the scenarios above. Additional boundaries this spec makes explicit:

- An initial balance of exactly 0.00 is valid (FR-001); a deposit of exactly 0.00 is not (FR-012).
- An IMMEDIATE_OR_CANCEL buy with 0 units available ends CANCELLED, not PARTIALLY_FILLED (FR-004).
- Funds check of an IMMEDIATE_OR_CANCEL buy: see US3 scenario 5 (FR-004).
- A sale of the whole position leaves the ticker no longer held; a later sale of it is rejected (FR-003).
- A stock with all its units bought by others can still be sold back by its holders, which makes those units available again (FR-010).
- Two investors cannot both obtain the last unit of a stock; two concurrent buys cannot both spend the same money (NFR-003).
- An allocation replaced while a rebalance is being calculated yields a report based on either the old or the new allocation as a whole, never a mix (FR-011, NFR-003).
- A rebalance where every current price equals its last close produces only Normal levels (FR-007 step 5).
- A cache at capacity + 1 evicts exactly one ticker (NFR-010).
- A generated close that would truncate below the minimum close stays at the minimum (1.00 by default), so a current price never reaches zero even after a -90% variation (NFR-002, FR-006).

## Requirements *(mandatory)*

Each item below binds the requirement of the same ID in `INITIAL_REQUIREMENTS.md`, in full, by reference. The short label only identifies it; the definition stays in the source.

### Functional Requirements

| ID | Label | Story | Notes for this spec |
|---|---|---|---|
| **FR-001** | Investors | US2 | Creation only, via the service or the seeding (NFR-008). |
| **FR-002** | Accounts | US2 | Exactly one per investor; balance changes only as listed in the source. |
| **FR-003** | Portfolios | US2 (creation, view), US3 (buy, sell) | Holdings refer to a stock by ticker only. |
| **FR-004** | Buy orders | US3 | FILL_OR_KILL / IMMEDIATE_OR_CANCEL; funds always verified. |
| **FR-005** | Monetary amounts | US3, applies to all | Truncation of calculated amounts; whole shares only. |
| **FR-006** | Current Price | US1, consumed by US3 and US4 | Multi-ticker; never cached; every catalog ticker has a history, otherwise 422. |
| **FR-007** | Rebalance | US4 | Read-only simulation; `GOVT` never included. |
| **FR-008** | Market Data | US1 | Owns catalog, prices, availability, history; unaware of investors. |
| **FR-009** | Last Close Price | US1, consumed by US4 | Multi-ticker; read through the history cache. |
| **FR-010** | Stock availability | US1, consumed by US3 and US5 | Shared units per stock across all investors. |
| **FR-011** | Target allocation | US4, reused by US5 | Set or replaced as a whole; validated when set. |
| **FR-012** | Deposits | US2 | Received amounts are rejected, never truncated. |

### Non-Functional Requirements

| ID | Label | Applies to | Notes for this spec |
|---|---|---|---|
| **NFR-001** | Persistence | All stories | In memory only; data does not survive a restart (seeding recreates it). |
| **NFR-002** | Price history | US1 | Generated at each start; simulated external latency. |
| **NFR-003** | Parallel price retrieval and thread safety | US1 (parallelism); all stories (thread safety) | Parallelism stays inside Market Data; money and units paths fully thread-safe. |
| **NFR-004** | Naming | All stories | `Stock` = market instrument, `Holding` = position. |
| **NFR-005** | Documentation | All stories | C4 diagrams in Mermaid, kept current with each story. |
| **NFR-006** | Testing | All stories | Unit, end-to-end and architecture tests; ≥ 80% coverage; edge and boundary cases. |
| **NFR-007** | Observability | All stories | Logs only; tracing and metrics out of scope. |
| **NFR-008** | Startup data seeding | US5 | Reuses the creation, availability and allocation rules. |
| **NFR-009** | Configuration | All stories | Every business and simulation value configurable; invalid values fail at startup. |
| **NFR-010** | Price history cache | US1 | LRU, thread-safe, one load per ticker on concurrent misses. |
| **NFR-011** | Security | All stories | No authentication or authorization; ids trusted as given, unknown ids still not found. |

### Open questions

The source did not define the following. Both were answered by the user (see Clarifications) and added to `INITIAL_REQUIREMENTS.md`.

- **OQ-1 (FR-007, step 6)** — *Resolved 2026-12-26, added to FR-007 step 6*: a suggestion's `amount` is its quantity × current price, truncated as in FR-005; HOLD and REVIEW have an amount of 0.00.
- **OQ-2 (NFR-002, NFR-009)** — *Resolved 2026-12-26, added to NFR-002 and NFR-009, together with the minimum close*: each ticker's first close is drawn with the random seed from the configured starting-price range, and no generated close is below the configured minimum close.

### Key Entities

- **Investor** (Investors): a user of the service, with a name. Owns exactly one Account.
- **Account** (Accounts): holds the investor's single balance, all of it in `GOVT`. Owns exactly one Portfolio.
- **Deposit** (Accounts): a record of money added to an Account (FR-012).
- **Portfolio** (Portfolio Management): the investor's Holdings and their Target Allocation.
- **Holding** (Portfolio Management): a ticker and a whole quantity owned in a Portfolio; refers to a Stock only by ticker.
- **Target Allocation** (Portfolio Management): the weight per ticker that a Portfolio aims for (FR-011).
- **Order** (Portfolio Management): a buy (FILL_OR_KILL or IMMEDIATE_OR_CANCEL) or a sell of a ticker and quantity, with its outcome (FILLED, PARTIALLY_FILLED, CANCELLED, or rejected).
- **Rebalance Report** (Portfolio Management): the invested value and the list of suggestions (ticker, action, quantity, amount = quantity × current price, drop %, level), sells first (FR-007, OQ-1). Never stored as a change to the Portfolio.
- **Stock** (Market Data): a NASDAQ-100 instrument in the catalog, identified by its ticker.
- **Price History** (Market Data): a Stock's daily closes for about three months, generated at start from a starting price in the configured range, never below the minimum close (NFR-002).
- **Stock Availability** (Market Data): the units of a Stock still available in the market, shared by all investors (FR-010).
- **`GOVT`**: the debt fund that holds every account's uninvested money; it is not a Stock and never appears in the catalog, in a Holding or in an allocation.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A request for the current prices of up to 10 tickers completes in at most the maximum simulated latency plus 20%, instead of growing with the number of tickers (NFR-003).
- **SC-002**: A rebalance of a portfolio with up to 6 tickers (5 held + 1 target, the seeding maximum) completes within 2.5 s when no history is cached and within 1.5 s when it is, with the default latencies (NFR-002, NFR-003, NFR-010).
- **SC-003**: With 50 or more concurrent requests for the same uncached ticker, the history is loaded exactly once in 100% of runs (NFR-010).
- **SC-004**: In concurrent runs of buys, sells and deposits, the final balances, holdings and available units equal those of some sequential order of the same operations in 100% of runs; no balance and no available unit count is ever negative, and no stock ever has more units bought than its maximum (FR-004, FR-010, NFR-003).
- **SC-005**: 100% of the monetary amounts the service returns have exactly 2 decimals and equal the truncated, never rounded, value of the underlying calculation (FR-005).
- **SC-006**: For every FR-007 edge case and every level threshold, the rebalance report matches the result computed by hand from FR-007, and the portfolio view is identical before and after each rebalance (FR-007).
- **SC-007**: Each invalid configuration listed in NFR-009 makes startup fail in 100% of attempts; a valid configuration starts with 10 seeded investors whose data is identical across restarts with the same seed (NFR-008, NFR-009).
- **SC-008**: Over 10,000 simulated current prices, each variation band's observed frequency is within 2 percentage points of its configured probability, and no price is zero or negative (FR-006).
- **SC-009**: Every FR and NFR in this spec is covered by at least one passing automated test, automated tests cover at least 80% of the code, and every story's acceptance scenarios pass end to end (NFR-006).
- **SC-010**: Every order, deposit and rejection leaves one log entry with its ids and its ticker and quantity or amount, and no log entry contains a full request (NFR-007).

## Assumptions

- **NASDAQ-100 catalog**: a fixed list of the NASDAQ-100 constituents at the time of writing, loaded at start; changes to the index are out of scope (FR-008).
- **History span**: "last three months" means one close per calendar day (weekends and holidays included, as FR-009 states) for the 3 months ending the day before the service starts.
- **Execution price**: a buy or sell executes at the current price obtained for that order (FR-006); the price is not guaranteed to be the same as in any earlier price request or rebalance report.
- **Sells**: a sell has no FILL_OR_KILL / IMMEDIATE_OR_CANCEL type and is not limited by market availability; it is limited only by the quantity held (FR-003, FR-010).
- **Orders as records**: an order's effects are kept in the balance, holdings and available units; a separate order history is not required by the source and is not part of this baseline.
- **Unknown ids**: an unknown investor, account or portfolio id is reported as not found; an unknown ticker in a request is a business rejection (NFR-011, `.claude/rules/api.md`).
- **Single instance**: the service runs as a single instance; consistency across several instances is out of scope (NFR-001).
- **Technology constraints** named inside the referenced NFRs (e.g. NFR-002, NFR-003, NFR-005, NFR-006, NFR-007, NFR-010) are binding as written in the source; this spec stays technology-agnostic and leaves their application to the plan.
