# CLAUDE.md

This file provides guidance to Claude Code when working with code in this repository.

## Context

Solution to a coding challenge: A **portfolio management module** for a personal investments app. The challenge statement says that a `Portfolio` holds a collection of stocks (each with a "current price" functionality/method that receives the last available price) plus a target allocation (e.g. 40% META, 60% AAPL), and exposes a **rebalance** method that says which stocks to sell and which to buy to match the allocation. No UI: the module is exposed as a REST API, following and assuming an on-demand model per user, though it is designed to be extensible in a future for bulk/batch execution across N users simultaneously (the design is built around the core business logic to make this possible). The challenge requires documenting the reasoning (Javadoc/comments) and sharing LLM conversations. The initial design notes and the complete conversation logs live in `docs/llm-conversations/conversation.md` in .md format. Do not update this log after each prompt: it is updated only when the user runs `/save-conversation` at the end of a session.

The design deliberately differs from that wording in two points (explain both in the README and Javadoc):

- **The portfolio holds `Holding`s that refer to a stock only by its ticker, not `Stock` objects with prices.** Prices, units available and history belong to Market Data and are shared by every investor; copying them into each portfolio would duplicate that data, let it go stale and couple `portfoliomanagement` to Market Data's model. The challenge's "current price method that receives the last available price" is the Current Price use case (FR-006): it takes the last close (FR-009) and returns the current price, for a batch of tickers.
- **The rebalance is a domain service, not a `Portfolio` method.** See `.claude/rules/domain.md` for why.

For this case, the reference will be limited to the tickers included in the NASDAQ 100, as well as a debt fund for accounts with a positive balance not invested in stocks (simulated fund: 'GOVT').

The source of truth for requirements is `INITIAL_REQUIREMENTS.md` (project root) (functional and non-functional requirements, identified as FR-xxx / NFR-xxx). Reference those IDs in Javadoc when implementing them.

## Main Commands and Stack

Java 25, Spring Boot 4.2 (Web MVC -› REST API exposition), springdoc-openapi (OpenAPI 3 docs + Swagger UI), Maven, JUnit Jupiter + Mockito (unit), ArchUnit (architecture tests), Cucumber + Gherkin (e2e), JaCoCo (coverage ≥ 80%), SLF4J (logs), DDD (Lightweight), Hexagonal Architecture, Docker, Persistence in Memory.

```bash
-- With Docker
docker build -t fintual-portfolio-srv .
docker run --rm --name fintual-portfolio-srv -p 8080:8080 fintual-portfolio-srv

-- Without Docker
./mvnw spring-boot:run  # run the app
./mvnw test             # unit + ArchUnit tests
./mvnw verify           # everything: unit, ArchUnit, e2e (Cucumber) and the 80% JaCoCo check
./mvnw test -Dtest=ClassName#method   # a single unit test
./mvnw verify -Dit.test=ClassName     # a single *IT test (unit tests still run first)
```

## Architecture

Package by **bounded context** (DDD ‹‹Domain Driven Design››) inside a single Maven module, hexagonal layering within each context. Base package: `com.challenge.fintual`.

- Bounded contexts (top-level packages):
  - `investors/`: investor creation (FR-001).
  - `accounts/`: one investment account per investor (strictly), its single balance held in `GOVT`, and deposits (FR-002, FR-004, FR-012).
  - `portfoliomanagement/`: portfolios, holdings, buy/sell orders, target allocations and rebalancing (FR-003, FR-004, FR-007, FR-011).
  - `marketdata/`: stock catalog, current prices, last closing prices, units available per stock and daily closing price history with its LRU cache (FR-006, FR-008, FR-009, FR-010, NFR-010).

Future contexts (bcs) should be added at the same top level than `portfoliomanagement` (bc ‹‹bounded-context››) packages.

Layering, ports, naming and dependency rules: see `.claude/rules/architecture.md`.

- Concurrency: This service must be safe for use in multithreaded environments, completely avoiding race conditions and data races.

### Custom stereotypes and component scanning

`@UseCase` is a plain annotation (not meta-annotated with `@Component`). `FintualApplicationStarter` registers those classes through `@ComponentScan(includeFilters = ...)`. When adding a new stereotype annotation:

1. Add it to the `includeFilters` of that `@ComponentScan`.
2. Add it to `CUSTOM_STEREOTYPES` list so the startup `CommandLineRunner` logs its beans (a debug aid).

That `@ComponentScan` stays: it is what registers the `@UseCase` classes. But declaring it directly on the starter replaces the one meta-present in `@SpringBootApplication`, including its default exclude filters, so it must re-declare them as `excludeFilters`: `@Filter(type = CUSTOM, classes = TypeExcludeFilter.class)` and `@Filter(type = CUSTOM, classes = AutoConfigurationExcludeFilter.class)`. Without `TypeExcludeFilter`, `@WebMvcTest` slices load every use case and its dependencies.

## Design decisions

- Ubiquitous language (NFR-004): `Stock` is the market instrument (Market Data); an investor's position in a portfolio is a `Holding`. Use these names in code, API, tests and docs.
- (Business Assumptions) Shares are always considered as whole units, never as fractions.
- **Use `BigDecimal` for money and percentages**, never `double`. Stored and returned amounts have two decimals; intermediate calculations follow `.claude/rules/domain.md`.
- Decimal amounts are never rounded: extra decimals are truncated (`RoundingMode.DOWN`, FR-005).
- Business rule thresholds and simulation parameters are never hardcoded; they come from `application.yaml` (NFR-009).
- Domain model rules: see `.claude/rules/domain.md`.
- **On-demand per-portfolio operation is the core.** A daily job or notifications are optional future extensions that reuse the same use cases.
- Documentation (NFR-005): C4 diagrams in Mermaid, in `docs/diagrams/`.
- Logging (NFR-007): SLF4J. Log each order, each deposit and each rejection at INFO with its ids and its ticker and quantity or amount; never log full requests.
- Spring Boot: Dependency Injection must be performed via constructor, avoiding the use of `@Autowired`.
- The code, Javadoc, and comments must remain in English to ensure consistency across the project.
