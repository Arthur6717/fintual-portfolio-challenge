# 6. Price-drop levels filter the rebalance suggestions

Date: 2026-12-26

## Status

Accepted

## Context

A plain rebalance sells what is overweight and buys what is underweight. When a stock has just fallen sharply, that can mean selling at the bottom, or buying blindly into a crash. The rebalance is a read-only simulation that only suggests ([FR-007](../../INITIAL_REQUIREMENTS.md)), so it should flag those cases instead of hiding them.

## Decision

- For each suggestion, the drop is `(last close − current price) / last close`, as a percentage truncated to 2 decimals; a rise counts as 0. Both prices are fetched once per rebalance, so every step uses the same price.
- The drop sets a level that only filters a suggestion, never creates or enlarges one. Thresholds are "greater than" and configurable; defaults:
  - **Normal**, up to 7%: the suggestion is kept.
  - **Moderate**, more than 7% and up to 13%: a BUY is kept, a SELL becomes HOLD.
  - **Severe**, more than 13% and up to 20%: becomes HOLD.
  - **Extreme**, more than 20%: becomes REVIEW, a manual review with no automatic suggestion.
- A tolerance band (default ±5 percentage points) skips tickers already close to their target weight.
- HOLD and REVIEW have a quantity of 0 and an amount of 0.00. They do not change the suggestions for other tickers. The report lists sells first.

## Alternatives considered

- **No filter:** simpler, but it can suggest selling a stock right after a crash.
- **Comparing against an average of the history:** more signal, but more rules than the requirements define.
- **Hardcoded thresholds:** they would need a code change to tune.

## Consequences

- The report explains each decision: action, quantity, amount, drop and level.
- After a HOLD, the other suggestions are not recomputed, so the portfolio may stay slightly off target until the next rebalance.
- The levels are tested at exactly 7, 13 and 20, and the band at exactly 5 points.

## References

- [INITIAL_REQUIREMENTS.md](../../INITIAL_REQUIREMENTS.md): FR-007, NFR-009
- [research.md, R4 and R8](../../specs/001-portfolio-service-baseline/research.md)
