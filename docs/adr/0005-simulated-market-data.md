# 5. Simulated market data, with the history regenerated at startup

Date: 2026-12-26

## Status

Accepted

## Context

The challenge assumes each stock has a "current price" method that receives the last available price. There is no real market feed. The requirements ask for a NASDAQ-100 catalog, a daily close history for the last 3 months stored in a JSON file treated as an external service with 100 to 1000 ms per read, and a current price API with the same latency, called in parallel for many tickers ([FR-006](../../INITIAL_REQUIREMENTS.md), [FR-008](../../INITIAL_REQUIREMENTS.md), [FR-009](../../INITIAL_REQUIREMENTS.md), [NFR-002](../../INITIAL_REQUIREMENTS.md), [NFR-003](../../INITIAL_REQUIREMENTS.md), [NFR-010](../../INITIAL_REQUIREMENTS.md)).

## Decision

- **Fixed catalog:** the tickers come from `marketdata/nasdaq-100.txt` and never change at runtime.
- **History regenerated on every start:** `PriceHistoryGenerator` writes one JSON file with one close per calendar day, weekends included, for the 3 months ending the day before startup. Each ticker starts at a random price in the configured `starting-price` range (default 50 to 500). Each day varies from the previous one by -7% to +7%, truncated, never below the configured minimum close (default 1.00). The `e2e` profile reads a fixed file instead.
- **Only the last close is used:** the current price is the last close plus a simulated market variation ([FR-006](../../INITIAL_REQUIREMENTS.md)), and the rebalance compares the current price with the last close ([ADR 0006](./0006-rebalance-price-drop-levels.md)). The rest of the history exists to honour NFR-002.
- **Latency and parallelism stay inside Market Data:** one task per ticker on a virtual-thread executor. For a current price, the history read and the simulated API call are combined, so a cold ticker costs about the larger of the two latencies, not their sum. Consumers see a synchronous call.
- **LRU cache** in front of the history file: one lock, one shared load per ticker, failed loads not cached ([NFR-010](../../INITIAL_REQUIREMENTS.md)).
- With `simulation.random-seed` set, the history and the seeded data repeat across restarts ([NFR-009](../../INITIAL_REQUIREMENTS.md)).

## Alternatives considered

- **A real market API:** outside the challenge, and it would make tests depend on the network.
- **A fixed history file in the repository:** repeatable, but NFR-002 asks for prices generated on each start.
- **A fixed thread pool or parallel streams:** a pool caps parallelism, and parallel streams starve the common pool with blocking sleeps.

## Consequences

- Every catalog ticker always has a history and a current price, so the "no price history" case cannot occur in the running service.
- Prices are not real and change on every restart, unless a seed is set.
- Replacing the simulation with a real feed only touches Market Data's outbound adapters.

## References

- [INITIAL_REQUIREMENTS.md](../../INITIAL_REQUIREMENTS.md): FR-006, FR-008, FR-009, NFR-002, NFR-003, NFR-009, NFR-010
- [research.md, R2 to R6 and R14](../../specs/001-portfolio-service-baseline/research.md)
- [Dynamic diagram: rebalance](../diagrams/mermaid/dynamic-rebalance.md)
