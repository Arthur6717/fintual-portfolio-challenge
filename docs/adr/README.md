# Architecture Decision Records

Short records of the cross-cutting decisions behind the Portfolio Management Service, in [Michael Nygard's format](https://cognitect.com/blog/2011/11/15/documenting-architecture-decisions): context, decision, status and consequences, plus the alternatives that were discarded.

Each record summarizes one decision and links to the requirement ids in [INITIAL_REQUIREMENTS.md](../../INITIAL_REQUIREMENTS.md) and to the matching section of each feature's `research.md`, where the details live. A new record is added, never rewritten: a changed decision gets a new record that supersedes the old one.

| # | Decision | Status | Date |
|---|---|---|---|
| [0001](./0001-bounded-contexts-and-hexagonal-layers.md) | Lightweight DDD with hexagonal layers per bounded context | Accepted | 2026-12-26 |
| [0002](./0002-anti-corruption-adapters-between-contexts.md) | Anti-corruption adapters between bounded contexts | Accepted | 2026-12-26 |
| [0003](./0003-locking-for-money-and-units.md) | Per-account lock and atomic changes per context | Accepted | 2026-12-26 |
| [0004](./0004-in-memory-persistence.md) | In-memory persistence | Accepted | 2026-12-26 |
| [0005](./0005-simulated-market-data.md) | Simulated market data, with the history regenerated at startup | Accepted | 2026-12-26 |
| [0006](./0006-rebalance-price-drop-levels.md) | Price-drop levels filter the rebalance suggestions | Accepted | 2026-12-26 |
| [0007](./0007-amounts-truncated-never-rounded.md) | Amounts truncated to 2 decimals, never rounded | Accepted | 2026-12-26 |
| [0008](./0008-spec-driven-development-with-llms.md) | Spec-driven development with Spec Kit and a shared LLM log | Accepted | 2026-12-26 |
| [0009](./0009-api-versioning-by-path.md) | API versioning by path segment | Accepted | 2026-12-26 |
