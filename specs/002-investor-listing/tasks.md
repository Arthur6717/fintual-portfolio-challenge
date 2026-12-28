---

description: "Task list for the Investor Listing (FR-013)"
---

# Tasks: Investor Listing

**Input**: Design documents from `specs/002-investor-listing/`

**Prerequisites**: [plan.md](./plan.md), [spec.md](./spec.md), [research.md](./research.md), [data-model.md](./data-model.md), [contracts/ports.md](./contracts/ports.md), [quickstart.md](./quickstart.md). The HTTP contract is `listInvestors` in [openapi.yaml](../001-portfolio-service-baseline/contracts/openapi.yaml).

**Tests**: REQUIRED. NFR-006 and constitution Principle VI require unit, ArchUnit and e2e tests with at least 80% coverage. Write the tests first and check that they fail before implementing.

**Organization**: the spec has a single user story (US1, P1), so every feature task is in its phase. Setup only checks the starting point, and there is no foundational work.

**Binding rules for every task** (not repeated per task):
- `.claude/CLAUDE.md`, and in `.claude/rules/`: `architecture.md`, `domain.md`, `api.md`, `testing.md`.
- Constitution Principles I–VI.
- Javadoc on every new port, use case and controller cites FR-013, plus the NFR it relies on.
- Constructor injection only. English only.
- Test methods are named `should<Outcome>When<Condition>()`.
- Investor names are never logged (NFR-007).

## Format: `[ID] [P?] [Story] Description`

- **[P]**: can run in parallel (different files, no dependency on an incomplete task)
- **[Story]**: the user story the task belongs to (US1)

## Path Conventions

- Production code: `src/main/java/com/challenge/fintual/<context>/<layer>/...`
- Tests: `src/test/java/com/challenge/fintual/...`, mirroring the production package
- Features: `src/test/resources/features/investors/`
- Field constraints are cited as `data-model.md › Record.field`, the canonical definition.

---

## Phase 1: Setup

**Purpose**: confirm that the branch starts green, so any later failure comes from this feature.

- [X] T001 Run `./mvnw verify` on `team-abc-task002-investors-listing` before any change and record the result (tests, ArchUnit, Cucumber and JaCoCo line coverage) in `specs/002-investor-listing/tasks.md`, under "Notes" at the end of this file.

---

## Phase 2: Foundational

No foundational work. The investors context, its `InMemoryInvestorRepository`, the API versioning, the exception handler, the ArchUnit suite and the Cucumber harness already exist from spec 001.

---

## Phase 3: User Story 1 - List every investor to find their ids (Priority: P1) 🎯 MVP

**Goal**: `GET /api/v1/investors` returns `{ "investors": [...] }` with every seeded and created investor, each with `investorId`, `name`, `accountId` and `portfolioId`. Names are ordered with the FR-013 collation, and equal names by id as text. With no investors the array is empty.

**Independent Test**: start with the default seeding and request the listing: 10 items. Open one listed portfolio id. Then create an investor and check that it is listed in its place ([quickstart.md](./quickstart.md), manual checks 1–4).

### Tests for User Story 1 (write first, they must fail)

- [X] T002 [P] [US1] `src/test/java/com/challenge/fintual/investors/infrastructure/persistence/InMemoryInvestorRepositoryTest.java` (plain JUnit) covers `data-model.md › InvestorRepository.findAll`:
  - empty repository → empty list;
  - every saved investor returned exactly once;
  - the returned list can't be modified, and later saves don't change it;
  - a concurrency case: several threads save new investors while others call `findAll` repeatedly, using an `ExecutorService` and a latch. Every listed investor has all four fields and no id appears twice. A final `findAll` returns every saved investor. The test ends within a timeout (research R4).
- [X] T003 [P] [US1] `src/test/java/com/challenge/fintual/investors/application/usecases/ListInvestorsUseCaseTest.java` (JUnit + Mockito, with `InvestorRepository` mocked) covers:
  - mapping: each `Investor` becomes an `InvestorSummary` with the same four values (`data-model.md › InvestorSummary.investorId`, `.name`, `.accountId`, `.portfolioId`);
  - "Carla", "Ana", "Bruno" → Ana, Bruno, Carla, whatever order the repository returns (spec scenario 4);
  - "Zoe", "Álvaro", "Alberto", "Beatriz" → Alberto, Álvaro, Beatriz, Zoe (scenario 9);
  - "ana" and "Ana" compare equal and are ordered by id (scenario 10);
  - equal names with ids starting `f…`, `8…` and `0…` → `0…`, `8…`, `f…`. `UUID.compareTo` would give `8…`, `f…`, `0…`, so this fails if the tie-break uses it (`data-model.md › Ordering rule`, research R3);
  - no investors → `InvestorList` with an empty list (`data-model.md › InvestorList.investors`, scenario 6);
  - two calls give equal results, and the repository is only read (scenario 7).
- [X] T004 [P] [US1] `src/test/java/com/challenge/fintual/entrypoints/api/investors/InvestorGetControllerTest.java` (`@WebMvcTest(controllers = InvestorGetController.class)`, with `ListInvestorsPort` mocked by `@MockitoBean`, following `InvestorPostControllerTest`). `GET /api/v1/investors` covers:
  - `200` with `application/json`;
  - `$.investors` holds the port's items in the port's order;
  - each item has exactly `investorId`, `name`, `accountId` and `portfolioId` (`data-model.md › InvestorListResponse.investors`, `InvestorListResponse.InvestorSummaryResponse.investorId`, `.name`, `.accountId`, `.portfolioId`; scenario 8);
  - an empty port result → exactly `{"investors":[]}` (SC-004);
  - `?page=2&name=Ana` gives the same body, and the port receives `new ListInvestorsQuery()` (spec, Edge Cases; research R6).
- [X] T005 [P] [US1] `src/test/resources/features/investors/list_investors.feature`, with a feature description citing FR-013 and NFR-008, has these scenarios:
  - (a) `StartupDataSeeder.seededInvestors()` holds 10 investors, and every one of them is listed with the investor, account and portfolio ids it was seeded with. This proves the seeded count without asserting the listing's total (scenario 1, SC-001);
  - (b) investors created as "  Zoe  ", "Álvaro", "Alberto", "úrsula" and "Ursula" (balance "0.00") are each listed once, with the ids their creation returned. "  Zoe  " is listed with the name "Zoe". "Alberto" is before "Álvaro", and "Álvaro" is before "Zoe". The listing, filtered to the names that compare equal to "Ursula" under the FR-013 collation, contains both new investors and is ordered by `investorId` text. The check never relies on the two being adjacent, so investors created by other features can't break it (scenarios 3, 9, 10; Edge Cases, names with surrounding spaces);
  - (c) the whole list follows the FR-013 order (scenario 4, SC-002);
  - (d) every listed portfolio opens with `GET /api/v1/portfolios/{id}` and shows the account id the listing gave for that investor (scenario 2, SC-001);
  - (e) 100 listings in a row are identical (scenario 7, SC-003).

  Never assert an exact total: the e2e application is shared by every scenario (research R7).
- [X] T006 [US1] `src/test/java/com/challenge/fintual/e2e/investors/InvestorListSteps.java`: the step definitions of T005, using `ApiClient`, `KnownInvestors` and `StartupDataSeeder.seededInvestors()`. Reuse the existing creation, portfolio view and status steps from `InvestorSteps`, `PortfolioSteps` and `CommonSteps`.
  - The "whole list is in order" step checks each neighbouring pair with its own `Collator.getInstance(Locale.ROOT)` at `PRIMARY` strength, with equal names broken by `investorId` text (`data-model.md › Ordering rule`).
  - A step checks the listed name of an investor known by the name it was created with (e.g. `"  Zoe  "` is listed as `"Zoe"`).
  - A step filters the listing to the items whose name compares equal to a given name, using the same `Collator.getInstance(Locale.ROOT)` at `PRIMARY` strength. It checks that the filtered list contains the given scenario investors (looked up in `KnownInvestors`) and is ordered by `investorId` text.
  - Depends on T005.

### Implementation for User Story 1

- [X] T007 [P] [US1] Create the inbound records in `src/main/java/com/challenge/fintual/investors/application/ports/in/`:
  - `ListInvestorsQuery.java`: an empty record, like `ListStocksQuery`;
  - `InvestorSummary.java`: every field required with `Objects.requireNonNull` (`data-model.md › InvestorSummary.investorId`, `.name`, `.accountId`, `.portfolioId`);
  - `InvestorList.java`: `investors = List.copyOf(investors)`, like `StockList` (`data-model.md › InvestorList.investors`).

  Add Javadoc `@param`s citing FR-013.
- [X] T008 [US1] `src/main/java/com/challenge/fintual/investors/application/ports/in/ListInvestorsPort.java`: `InvestorList listInvestors(ListInvestorsQuery query)`. Its Javadoc covers FR-013 (seeded and created alike, the order rule, empty when none) and that it is a read that never changes state ([contracts/ports.md](./contracts/ports.md)). Depends on T007.
- [X] T009 [P] [US1] Add `List<Investor> findAll()` to `src/main/java/com/challenge/fintual/investors/application/ports/out/InvestorRepository.java`, with Javadoc for its contract: every investor once, no order, never `null` (`data-model.md › InvestorRepository.findAll`).
- [X] T010 [US1] Implement `findAll()` in `src/main/java/com/challenge/fintual/investors/infrastructure/persistence/InMemoryInvestorRepository.java` as `List.copyOf(investors.values())`. The Javadoc explains why no lock is needed: the iteration is weakly consistent, investors are immutable and saved only once complete, and none is ever removed (research R4; NFR-001, NFR-003). Depends on T009. T002 passes.
- [X] T011 [US1] `src/main/java/com/challenge/fintual/investors/application/usecases/ListInvestorsUseCase.java`, annotated `@UseCase` and implementing `ListInvestorsPort`:
  - reads `findAll()`;
  - builds a new `Collator.getInstance(Locale.ROOT)` with `setStrength(Collator.PRIMARY)` on each call, never in a field;
  - sorts with `Comparator.comparing(Investor::name, collator).thenComparing(investor -> investor.id().toString())`;
  - maps to `InvestorSummary` and returns an `InvestorList`;
  - logs one DEBUG line with the count only.

  The Javadoc cites FR-013, NFR-003 and NFR-007, and explains the per-call collator and the id-text tie-break (research R2, R3, R6). Depends on T008 and T009. T003 passes.
- [X] T012 [P] [US1] `src/main/java/com/challenge/fintual/entrypoints/api/investors/dto/InvestorListResponse.java`:
  - the record `InvestorListResponse(List<InvestorSummaryResponse> investors)` with `static from(InvestorList)`, keeping the order;
  - a nested record `InvestorSummaryResponse(investorId, name, accountId, portfolioId)` with `static from(InvestorSummary)`, like `PortfolioResponse.HoldingResponse` (`data-model.md › InvestorListResponse.InvestorSummaryResponse.investorId`, `.name`, `.accountId`, `.portfolioId`);
  - `@ArraySchema`/`@Schema(requiredMode = REQUIRED)` with examples on every field, matching the `InvestorListResponse` and `InvestorSummaryResponse` schemas in the 001 `openapi.yaml` (`data-model.md › InvestorListResponse.investors`).

  Depends on T007.
- [X] T013 [US1] `src/main/java/com/challenge/fintual/entrypoints/api/investors/InvestorGetController.java`:
  - annotated `@RestController` and `@Tag(name = "Investors")`, with `ListInvestorsPort` injected by constructor;
  - `@GetMapping(path = "/api/{version}/investors", version = "1")`;
  - `@Operation(operationId = "listInvestors", summary = "List every investor with its account and portfolio ids (FR-013)")` and only `@ApiResponse(responseCode = "200")`;
  - returns `InvestorListResponse.from(listInvestors.listInvestors(new ListInvestorsQuery()))`.

  The Javadoc cites FR-013 and says the read never changes state. Depends on T008 and T012. T004 passes.
- [X] T014 [US1] Run `./mvnw test`: T002–T004 pass and `ArchitectureTest` stays green without new rules, which confirms the naming, `ports/in`-only entrypoints and the absence of cycles for the new classes (research R7). Fix the production code, never the rules.
- [X] T015 [US1] Run `./mvnw verify -Dit.test=CucumberIT`: `list_investors.feature` (T005, T006) passes together with every existing feature. Depends on T006, T010, T011 and T013.

**Checkpoint**: US1 is complete and independently testable. The listing works end to end and every spec scenario is covered by a test.

---

## Phase 4: Polish & Cross-Cutting Concerns

**Purpose**: documentation and the final gate (constitution, "Spec-Driven Workflow and Quality Gates"; research R8).

- [X] T016 [P] `README.md`, section "API":
  - in the endpoint table, add `GET /api/v1/investors` (every investor, seeded and created, with its account and portfolio ids, ordered by name, then id; FR-013; 200) right after the `POST /api/v1/investors` row;
  - in the short `curl` session, add a line `curl -s $BASE/investors | jq '.investors[0]'`;
  - in the "Architecture" table, change the `investors` row to "Investor creation and listing (FR-001, FR-013); orchestrates opening the account and creating the portfolio".
- [X] T017 [P] `docs/diagrams/mermaid/c4-3-components-investors.md`:
  - add `InvestorGetController` as a `Component_Ext` (`GET /api/v1/investors (200)`, the list with the three ids);
  - add `ListInvestorsUseCase` inside the boundary (implements `ListInvestorsPort`, sorts by name with the FR-013 collation, then id);
  - add `Rel(ctrlGet, list, "listInvestors(ListInvestorsQuery)", "ListInvestorsPort")` and `Rel(list, repo, "findAll", "InvestorRepository")`;
  - update the intro sentence ("only created" → created and listed) and the repository's description;
  - in `docs/diagrams/mermaid/c4-1-context.md`, change the relation text to "Creates and lists investors, deposits, places orders, sets allocations, reads portfolios and rebalance reports".
- [X] T018 `docs/diagrams/drawio/c4-3-components-investors.drawio`: the same elements and relations as T017, styled and placed like the existing `e_ctrl`/`e_uc`/`r*` cells, with new ids (e.g. `e_ctrl_get`, `e_list_uc`, `r8`, `r9`). Keep the XML valid and the page readable without overlapping cells. Also update the `r0` relation text in `docs/diagrams/drawio/c4-1-context.drawio` to match the Mermaid context diagram. Depends on T017.
- [X] T019 [P] `docs/traceability.md`:
  - add an `FR-013` row: `ListInvestorsUseCaseTest`, `InMemoryInvestorRepositoryTest`, `InvestorGetControllerTest`, and `investors/list_investors.feature`;
  - add `InMemoryInvestorRepositoryTest` to the `NFR-001` row and, for concurrent creations, to the `NFR-003` row;
  - after the existing "Success criteria" table, add a "Spec 002 success criteria" sub-table, with criteria from [`specs/002-investor-listing/spec.md`](../specs/002-investor-listing/spec.md):
    - `002/SC-001`: `list_investors.feature` (a, d);
    - `002/SC-002`: `InMemoryInvestorRepositoryTest`, `list_investors.feature` (a, b, c);
    - `002/SC-003`: `ListInvestorsUseCaseTest`, `list_investors.feature` (e);
    - `002/SC-004`: `ListInvestorsUseCaseTest`, `InvestorGetControllerTest`;
    - `002/SC-005`: manual quickstart check 7.
- [X] T020 Check that the runtime OpenAPI document (`/v3/api-docs`, from `./mvnw spring-boot:run`) matches the contract: operation `listInvestors` under `GET /api/v1/investors`, a `200` body of `InvestorListResponse` with required `investors`, and `InvestorSummaryResponse` items with four required fields, as in `specs/001-portfolio-service-baseline/contracts/openapi.yaml`. Fix the annotations of T012/T013 if they differ, not the contract.
- [X] T021 Final gate: run `./mvnw verify`. It must pass with merged JaCoCo line coverage of at least 80%. Then run the manual checks 1–7 and the empty-list check in `specs/002-investor-listing/quickstart.md`, and record the results under "Notes" in this file. Depends on every task above.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: no dependencies.
- **Foundational (Phase 2)**: empty.
- **US1 (Phase 3)**: depends on Setup only.
- **Polish (Phase 4)**: T016, T017 and T019 can start once T013 exists (the names are fixed). T018 depends on T017. T020 depends on T013. T021 depends on everything.

### User Story Dependency Graph

```text
Setup (T001) ─▶ US1 (P1): tests T002–T006 ─▶ ports/records T007–T009 ─▶ adapter, use case, DTO, controller T010–T013 ─▶ T014, T015 ─▶ Polish T016–T021
```

### Within User Story 1

- Tests first (T002–T006), and they must fail.
- Then the inbound records and port (T007, T008) and the outbound port method (T009).
- Then the adapter (T010), the use case (T011), the DTO (T012) and the controller (T013).
- Then the test runs (T014, T015).

---

## Parallel Examples

```bash
# US1 tests: all different files
T002 InMemoryInvestorRepositoryTest · T003 ListInvestorsUseCaseTest · T004 InvestorGetControllerTest · T005 list_investors.feature

# US1 contracts: different files
T007 ListInvestorsQuery/InvestorSummary/InvestorList · T009 InvestorRepository.findAll

# After T007: DTO in parallel with the port and the adapter
T008 ListInvestorsPort · T010 InMemoryInvestorRepository.findAll (after T009) · T012 InvestorListResponse

# Polish: different files
T016 README · T017 Mermaid diagram · T019 traceability
```

---

## Implementation Strategy

### MVP First (User Story 1)

1. T001: confirm the baseline is green.
2. T002–T006: write the tests and see them fail.
3. T007–T013: implement until the unit and slice tests pass.
4. T014–T015: ArchUnit and e2e green. **STOP and VALIDATE** with quickstart checks 1–4.

US1 is the whole feature, so the MVP is the feature. Phase 4 adds the documentation and the final gate the constitution requires before it is done.

### Incremental Delivery

1. Repository (T002, T009, T010) → the use case can read every investor.
2. Use case (T003, T007, T008, T011) → order rule proven by unit tests.
3. HTTP (T004, T012, T013) → endpoint available, slice tests green.
4. E2E (T005, T006, T015) → seeded and created investors verified against the running application.
5. Docs and gate (T016–T021).

---

## Notes

- [P] tasks touch different files and have no dependency on an incomplete task.
- T001 and T021 record their `./mvnw verify` results here.
- Commits are made by the user (constitution). A reasonable split follows `/commit-changes`: tests, the investors application layer, the infrastructure layer, the entrypoints, then the docs.

### Results (2026-12-27)

- **T001, baseline** (`./mvnw verify` before any change): passed. 557 unit and ArchUnit tests, 1 `FintualApplicationStarterIT`, 51 Cucumber scenarios; merged JaCoCo line coverage 97.91% (1594/1628).
- **T014/T015**: the new unit and slice tests pass (`InMemoryInvestorRepositoryTest` 5, `ListInvestorsUseCaseTest` 7, `InvestorGetControllerTest` 4). `ArchitectureTest` passes with no new rules. `list_investors.feature` (5 scenarios) passes together with every existing feature.
- **T020**: the runtime `/v3/api-docs` matches the contract. `GET /api/v1/investors` has `operationId` `listInvestors`, tag `Investors` and only a `200` response, with a body of `InvestorListResponse` (required `investors`, array of `InvestorSummaryResponse`). `InvestorSummaryResponse` has `investorId`, `name`, `accountId` and `portfolioId`, all required. No annotation changes were needed.
- **T021, final gate** (`./mvnw verify`): passed. 573 unit and ArchUnit tests, 1 `FintualApplicationStarterIT`, 56 Cucumber scenarios; merged JaCoCo line coverage 98.02% (1630/1663).
- **T021, manual quickstart checks** (`./mvnw spring-boot:run`, default configuration):
  1. 10 investors right after startup.
  2. Keys: `["investors"]`, then `["accountId","investorId","name","portfolioId"]`.
  3. The first listed portfolio opens (200), with the account id the listing gave.
  4. After creating "Zoe", "Álvaro", "Alberto" and "ana": 14 names, in the order Alberto, Álvaro, ana, Seeded investor 1, 10, 2–9, Zoe.
  5. Two listings in a row: no difference.
  6. `?page=2&name=Ana`: 14 items, the same as without parameters.
  7. 0.0014 s.
  - Empty list (`--seeding.investors=0`): `{"investors":[]}` with status 200.
