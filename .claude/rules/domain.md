---
paths:
  - "**/domain/**"
---

# Domain

- Pure Java: no Spring, no infrastructure, no `application` types, and no threads, locks or `synchronized`. Depends only on the JDK and top-level `shared/domain`. Thread safety lives outside the domain: see "Thread safety" in architecture.md.
- Lightweight DDD: entities and domain services, plus other elements only if needed. No aggregates, value objects or domain events.
- Entities are rich: each has a `UUID` id assigned when it is created, and methods that enforce its own invariants (e.g. `portfolio.sell(ticker, quantity)`). Domain services hold only logic that spans several entities, such as the rebalance calculation (FR-007).
- Amounts follow CLAUDE.md (`BigDecimal`, 2 decimals truncated, whole shares). Every amount the domain produces goes through `Amounts.truncate(...)` in top-level `shared/domain`; never call `setScale` or round directly.
- Divisions (weights, drop percentages, value / price) use `Amounts.divide(dividend, divisor)`, never `BigDecimal.divide` without a scale, which throws `ArithmeticException` on results like 100 / 3. It keeps 10 intermediate decimals (`RoundingMode.DOWN`); only the final amount is truncated to 2 with `Amounts.truncate(...)`, so precision is not lost between steps. Share quantities use `Amounts.wholeSharesDown(...)` (BUY) and `Amounts.wholeSharesUp(...)` (SELL) (FR-007, step 3). A zero divisor (e.g. an invested value of 0) is handled by the caller before dividing (FR-007 edge cases); `divide` throws if it receives one.
- Naming: `Stock` / `Holding`, see CLAUDE.md (NFR-004).

## Why the rebalance is a domain service

The challenge asks for "a portfolio rebalance method", but the calculation (FR-007) is a domain service (e.g. `RebalanceCalculator`), not `portfolio.rebalance()`:

- It needs data the `Portfolio` does not own: current and last close prices (Market Data) and the tolerance band and drop levels (configuration). As a `Portfolio` method, all of that would be passed into the entity, or the entity would reach outside its context.
- It is a read-only calculation that never changes the portfolio, so it is not one of the portfolio's invariants. `Portfolio` stays focused on its holdings and the rules that protect them (e.g. never selling more than held).
- It is a pure function of plain values (holdings, allocation, prices, thresholds), easy to unit-test case by case, and other strategies (e.g. Markowitz) can be added later next to it without touching `Portfolio`.

The rebalance inbound port and its use case (e.g. `GetRebalancePort` / `GetRebalanceUseCase`) are the challenge's "rebalance method" as seen from the API.

## Invariants

- An allocation's weights add up to 100%; one that doesn't is rejected when it is defined (FR-007).
- A sale never exceeds the quantity held (FR-003).
- `GOVT` is never part of an allocation or of the rebalance (FR-007).
- A buy never spends more than the account's balance, which is all held in `GOVT` (FR-004).
- An account's balance is never negative, and a deposit amount is always greater than 0 (FR-002, FR-012).
- A portfolio without an allocation cannot be rebalanced (FR-011).
- A stock's available units never go below 0 (FR-010).
- Each deposit is kept as a minimal in-memory record: id, account id, amount and timestamp (FR-012).

## Exceptions

- A broken invariant throws an unchecked exception from the context's `domain/exceptions/` (e.g. `InsufficientHoldingsException`), extending `DomainException` in top-level `shared/domain`.
