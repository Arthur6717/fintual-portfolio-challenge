---
paths:
  - "src/test/**"
---

# Testing

## Kinds of tests

- **Unit** (Surefire, `./mvnw test`), named `<ClassUnderTest>Test`:
  - Domain: plain JUnit, no Spring.
  - Use cases: JUnit + Mockito, with outbound ports mocked.
  - Controllers: `@WebMvcTest` slice with MockMvc and inbound ports mocked by `@MockitoBean`. Checks URLs and versions, status codes, `ProblemDetail` bodies and JSON.
  - Infrastructure adapters (LRU cache, in-memory repositories): plain JUnit.
- **ArchUnit** (Surefire), in `com.challenge.fintual.architecture`, enforcing architecture.md:
  - no Spring or infrastructure in `domain`;
  - no infrastructure, entrypoints or Spring in `application`;
  - entrypoints depend only on `ports/in`;
  - no imports of another context's `domain`, `usecases`, `ports/out` or `infrastructure`;
  - `@UseCase` classes live in `usecases` and end in `UseCase`; controllers are named `<Resource><Method>Controller`.
  - `CompletableFuture`, `ExecutorService` and `Executors` are used only in `marketdata`'s `infrastructure`. The rule imports only production classes (`ImportOption.DoNotIncludeTests`), because the concurrency tests use `ExecutorService` themselves. A new context that wraps a slow external service is added to this rule on purpose.
  - contexts are free of cycles (`slices().matching("com.challenge.fintual.(*)..").should().beFreeOfCycles()`), with the allowed directions listed in architecture.md.
- **E2E** (Failsafe, `./mvnw verify`): Cucumber + Gherkin against the running app (`@SpringBootTest(webEnvironment = RANDOM_PORT)`), run by `CucumberIT`. Features go in `src/test/resources/features/<context>/`, step definitions in `com.challenge.fintual.e2e.<context>`. `FintualApplicationStarterIT` is the only other full-context test.
- There is no separate integration-test layer: controller slices and e2e cover it.

## Naming and layout

- Test methods are `should<Outcome>When<Condition>()`, e.g. `shouldRejectSaleWhenQuantityExceedsHolding()`.
- Unit tests mirror the package of the class they test.

## Predictable e2e

- The `e2e` profile (`src/test/resources/application-e2e.yaml`) sets `simulation.random-seed` (for the seeder and any other randomness), a test price history JSON with known closes, and short latencies.
- Market Data takes its price variation from its own port (e.g. `PriceVariationSource`). E2E replaces only that port, with fixed variations set in Given steps; the real price adapters, variation bands, cache and latency logic still run.
- The band distribution of FR-006 is covered by a unit test of the generator, with a fixed seed and many samples.

## Mandatory cases

- Every rebalance edge case in FR-007, including the exact thresholds (5 points, 7%, 13%, 20%).
- LRU cache (NFR-010): hit, miss, eviction at capacity + 1, access order refreshed by a read, and a single load per ticker under concurrent misses.
- Money and units under concurrency (NFR-003, FR-010):
  - concurrent orders on the same account never overspend and never sell more than held;
  - concurrent buys of the same ticker from different accounts never reserve more units than available (FILL_OR_KILL all or nothing, IMMEDIATE_OR_CANCEL partial);
  - concurrent balance changes on one account through Accounts never lose an update;
  - concurrent deposits and buys on the same account never lose an update;
  - a successful reservation is always followed by its balance decrease, so no units stay reserved without being paid for;
  - concurrent orders always finish within a timeout, so a deadlock shows up as a failing test.
- Deposits (FR-012): amount 0, negative, more than 2 decimals (400, never truncated) and unknown account (404).
- Rebalancing a portfolio without an allocation is rejected (FR-011).
- An e2e scenario deposits money, buys with it, and checks the result with `GET /api/v1/portfolios/{id}`.
- Invalid configuration fails at startup (NFR-009).

## Coverage

- JaCoCo merges unit and e2e coverage, and `./mvnw verify` fails below 80% line coverage. Only `FintualApplicationStarter` and the `@ConfigurationProperties` records (named `*Properties`, in `infrastructure/config`) are excluded. DTOs are measured, since they hold conversion logic.
