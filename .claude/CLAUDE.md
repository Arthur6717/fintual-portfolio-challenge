# CLAUDE.md

This file provides guidance to Claude Code when working with code in this repository.

## Context

Solution to a coding challenge: A **portfolio management module** for a personal investments app. A `Portfolio` holds a collection of stocks (each with a "current price" functionality/method that receives the last available price) plus a target allocation (e.g. 40% META, 60% AAPL), and exposes a **rebalance** method that says which stocks to sell and which to buy to match the allocation. No UI: the module is exposed as a REST API, following and assuming an on-demand model per user, though it is designed to be extensible in a future for bulk/batch execution across N users simultaneously (the design is built around the core business logic to make this possible). The challenge requires documenting the reasoning (Javadoc/comments) and sharing LLM conversations. The initial design notes and the complete conversation logs live in `docs/llm-conversations/conversation.md` in .md format (it must be kept up to date at all times).

For this case, the reference will be limited to the tickers included in the NASDAQ 100, as well as a debt fund for accounts with a positive balance not invested in stocks (simulated fund: 'GOVT').

## Main Commands and Stack

Java 25, Spring Boot 4.2 (Web MVC -› Rest API exposition), Maven, JUnit (+ArchUnit), Mockito & Cucumber (e2e testing), Gherkins, DDD (Lightweight), Hexagonal Architecture, Docker, Persistence in Memory.

```bash
-- With Docker
docker build -t fintual-portfolio-srv .
docker run --rm -p 8080:8080 fintual-portfolio-srv

-- Without Docker
./mvnw spring-boot:run  # run the app
./mvnw test             # run all the tests
```

## Architecture

Package by **bounded context** (DDD ‹‹Domain Driven Design››) inside a single Maven module, hexagonal layering within each context. Base package: `com.challenge.fintual`.

- `portfoliomanagement/`: the only bounded context so far; owns portfolios, allocations and rebalancing.
  - `domain`: pure model and rules (it's unaware of threads (concurrency). No dependencies on `application`, `infrastructure` or Spring.
  - `application`: use cases, annotated with `@UseCase` annotation. May depend on `domain` only.
  - `infrastructure`: outbound adapters (persistence, external providers (e.g. price/market services), event publishing, skd integrations).
- `entrypoints/`: inbound adapters, kept at top level by own preference. `api` holds REST controllers and `jobs` holds scheduled/batch executions. Entry points call `@UseCase` classes only (injection via constructor), never domain internals or infrastructure directly as a strict rule.
  - `shared/`: cross-cutting pieces; `shared/domain/annotations` holds custom stereotypes such as `@UseCase`. it can be shared across multiple contexts (bcs ‹‹bounded contexts››), should there be more than one.

Future contexts (bcs) should be added at the same top level than `portfoliomanagement` (bc ‹‹bounded-context››) packages.

- Concurrency: This service must be safe for use in multithreaded environments, completely avoiding race conditions and data races.

### Custom stereotypes and component scanning

`@UseCase` is a plain annotation (not meta-annotated with `@Component`). `FintualApplicationStarter` registers those classes through `@ComponentScan(includeFilters = ...)`. When adding a new stereotype annotation:

1. Add it to the `includeFilters` of that `@ComponentScan`.
2. Add it to `CUSTOM_STEREOTYPES` list so the startup `CommandLineRunner` logs its beans (a debug aid).

Declaring `@ComponentScan` directly on the starter replaces the one meta-present in `@SpringBootApplication`, including its default exclude filters.

## Design decisions

- (Business Assumptions) Shares are always considered as whole units, never as fractions.
- **Use `BigDecimal` for money and percentages**, never `double`. Decimals are limited to two places after the decimal point.
- Decimal amounts are never rounded; they are always exact.
- **Lightweight DDD at code level:** To keep things simple, I do not want you to include DDD in its entirety (i.e., Aggregate Roots, Value Objects, and Domain Events). However, it should include Domain Entities and Bounded Contexts (as well as other elements, if necessary).
- **The rebalance recommendation is a query (GET):** computing which orders to place must never mutate the portfolio. Applying them is a separate command (`GET` preview vs `POST` apply).
- **Prices come through an output port** (price provider interface) so in-memory prices (simulated) can later be swapped for an external market-data API.
- **On-demand per-portfolio operation is the core.** A daily job or notifications are optional future extensions that reuse the same use cases.
- Spring Boot: Dependency Injection must be performed via constructor, avoiding the use of `@Autowired`.
- The code, Javadoc, and comments must remain in English to ensure consistency across the project.