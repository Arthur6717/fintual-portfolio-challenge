# 7. Amounts truncated to 2 decimals, never rounded

Date: 2026-12-26

## Status

Accepted

## Context

Money must be exact and reproducible. The requirements ask for `BigDecimal` with 2 decimals and never rounding: extra digits are truncated ([FR-005](../../INITIAL_REQUIREMENTS.md)). Shares are whole units. Received money (deposits, initial balances) must not be silently changed ([FR-012](../../INITIAL_REQUIREMENTS.md)). Multi-step calculations such as weights and target values lose precision if each step is cut to 2 decimals.

## Decision

- All arithmetic on money, percentages and share quantities goes through one helper, `shared.domain.Amounts`; no other class calls `setScale` or rounds.
- Stored and returned amounts have exactly 2 decimals, and extra decimals are truncated with `RoundingMode.DOWN`.
- Divisions keep 10 intermediate decimals, also truncated; only the final amount is cut to 2.
- Rebalance shares: a BUY rounds the quantity down, so it never spends more than the difference; a SELL rounds it up, so it frees enough money ([FR-007](../../INITIAL_REQUIREMENTS.md)).
- **Received amounts are validated, not truncated.** Trailing zeros do not count: `stripTrailingZeros().scale() ≤ 2`. So `10.500` is accepted and stored as `10.50`, while `10.555` is rejected with 400. Weights follow the same rule, checked in the domain.

## Alternatives considered

- **`double`:** inexact for money.
- **`HALF_UP` or `HALF_EVEN` rounding:** common, but the requirements forbid rounding.
- **Truncating received amounts:** it would silently change the money a person sends.

## Consequences

- Results are exact and the same on every run, and each rule is in one place.
- Truncation always favours the system by up to 0.01 per operation; this is the documented rule.
- A cut current price can make the observed drop slightly larger than the simulated variation (up to 0.02 points at typical prices).

## References

- [INITIAL_REQUIREMENTS.md](../../INITIAL_REQUIREMENTS.md): FR-001, FR-005, FR-007, FR-012
- [research.md, R4, R8 and R9](../../specs/001-portfolio-service-baseline/research.md)
- [`Amounts.java`](../../src/main/java/com/challenge/fintual/shared/domain/Amounts.java)
