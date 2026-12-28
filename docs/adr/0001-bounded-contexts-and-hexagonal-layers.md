# 1. Lightweight DDD with hexagonal layers per bounded context

Date: 2026-12-26

## Status

Accepted

## Context

The challenge asks for a `Portfolio` with stocks, a target allocation and a rebalance. Around it the service also needs investors, accounts with a `GOVT` balance, deposits, buy and sell orders, and market data (catalog, prices, history, units available) ([FR-001](../../INITIAL_REQUIREMENTS.md) to [FR-013](../../INITIAL_REQUIREMENTS.md)). Prices and units are shared by every investor, while holdings and balances are per investor. The simulated price services must be replaceable by real ones later without touching the business rules.

## Decision

- The code is one Maven module, packaged by bounded context: `investors`, `accounts`, `portfoliomanagement` and `marketdata`.
- Each context has the layers `domain`, `application` (`ports/in`, `ports/out`, `usecases`) and `infrastructure`. `entrypoints/api` (REST) and `entrypoints/jobs` (startup seeder) reach a context only through its inbound ports.
- The ports live in `application`, not in `domain`. They are the boundary of the application: inbound ports are use cases with their commands and queries, outbound ports are what a use case needs (repositories, locks, prices, other contexts). The domain stays pure Java: entities, value objects and domain services, with no Spring, no I/O and no ports.
- Two deliberate differences from the challenge wording, explained in the README:
  - a portfolio holds `Holding(ticker, quantity)`, not `Stock` objects with prices ([FR-003](../../INITIAL_REQUIREMENTS.md), [NFR-004](../../INITIAL_REQUIREMENTS.md));
  - the rebalance is a pure domain service, `RebalanceCalculator`, not a `Portfolio` method ([FR-007](../../INITIAL_REQUIREMENTS.md)).
- ArchUnit tests enforce the layers, the allowed dependency directions and the naming ([NFR-006](../../INITIAL_REQUIREMENTS.md)).

## Alternatives considered

- **Package by layer** (`controllers`, `services`, `repositories`): simpler at first, but the context boundaries disappear and any class can reach any other.
- **One Maven module per context**: stronger isolation, but more build setup than the challenge needs; ArchUnit gives the same guarantees within one module.
- **Ports in `domain`**: common in some hexagonal variants, but it makes the domain depend on application concerns such as commands and use-case shapes.

## Consequences

- Each context can be read, tested and replaced on its own; the price adapters can become real API clients without changing any use case.
- More types than a flat design: ports, commands, queries and adapters for each operation.
- `Portfolio` cannot answer "what is my value" alone; that needs prices from Market Data through a use case.

## References

- [INITIAL_REQUIREMENTS.md](../../INITIAL_REQUIREMENTS.md): FR-003, FR-007, NFR-004, NFR-006
- [README: Architecture and the two deliberate differences](../../README.md)
- [Constitution, Principles II and III](../../.specify/memory/constitution.md)
- [C4 component diagrams](../diagrams/)
