# Implementation Plan: Investor Listing

**Branch**: `team-abc-task002-investors-listing` (spec dir `002-investor-listing`) | **Date**: 2026-12-27 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `specs/002-investor-listing/spec.md`, plus the structure set in the `/speckit-plan` input. That input asks for the 001 conventions:
- `ListInvestorsQuery` + `ListInvestorsPort` in `investors/application/ports/in`;
- `ListInvestorsUseCase` with `@UseCase`;
- `findAll` on `InvestorRepository`;
- a separate `InvestorGetController` with its own response DTO;
- after the first plan, the user chose the wrapper object `{ "investors": [...] }` over a bare array (R1);
- updates to `contracts/openapi.yaml`, the README endpoint table and the investors C4 component diagram (Mermaid and draw.io).

## Summary

Add `GET /api/v1/investors` (FR-013). It returns every investor, seeded or created through the API, as `{ "investors": [...] }`, each item with `investorId`, `name`, `accountId` and `portfolioId`. Names are ordered with a language-neutral collation that ignores letter case and accents, and equal names by id as text. With no investors the `investors` array is empty.

The work stays inside the `investors` context, which already stores all four fields:
- the repository gains `findAll`;
- a new read use case sorts the result;
- a new GET controller maps it to a DTO.

No other context, no money and no lock is involved. Key choices (see [research.md](./research.md)):
- a wrapper object, so pagination or a total can be added later without a new API version (R1);
- ordering in the use case (R2);
- a new `Collator` per call, with ids compared as text, not with `UUID.compareTo` (R3);
- a weakly consistent copy of the `ConcurrentHashMap` values (R4).

## Technical Context

**Language/Version**: Java 25

**Primary Dependencies**: Spring Boot 4.2.1 (Web MVC), springdoc-openapi 3.3.1. The collation is `java.text.Collator` from the JDK. No new dependency.

**Storage**: in memory (NFR-001). Reads the existing `InMemoryInvestorRepository` (`ConcurrentHashMap`). No new state.

**Testing**: JUnit Jupiter + Mockito (unit), `@WebMvcTest` slice, the existing ArchUnit suite, and Cucumber e2e (`e2e` profile), as in spec 001. `./mvnw verify` with merged JaCoCo line coverage of at least 80%.

**Target Platform**: JVM 25 on Linux (Docker) or macOS.

**Project Type**: web service (REST API), single Maven module.

**Performance Goals**: SC-005, the default listing in under 1 s. It makes no price lookup and no simulated latency; sorting about 10 items is O(n log n).

**Constraints**:
- Read-only.
- Safe during concurrent creations: every item is complete (NFR-003, R4).
- Names never logged (NFR-007).
- Public, like every endpoint (NFR-011, with the FR-013 note).

**Scale/Scope**: 10 seeded investors plus those created on demand. No pagination (FR-013).

No `NEEDS CLARIFICATION` remains: the spec's two open points were resolved by the user (FR-013-A, FR-013-B), and the technical choices are settled in R1–R8.

## Constitution Check

*GATE: must pass before Phase 0 research; re-checked after Phase 1 design.*

| Principle | Pre-research | Post-design | Evidence |
|---|---|---|---|
| **I. Requirements traceability** | PASS | PASS | FR-013 and the NFR-011 note are in `INITIAL_REQUIREMENTS.md`, and the two clarifications were added there before planning. Every artifact cites FR-013. The new port, use case and controller cite it in their Javadoc. |
| **II. Bounded contexts and hexagonal architecture** | PASS | PASS | Only `investors` and `entrypoints/api/investors` change. New inbound port `ListInvestorsPort`; the existing outbound port `InvestorRepository` gains `findAll`. No new call between contexts and no new dependency direction ([contracts/ports.md](./contracts/ports.md)). The current ArchUnit rules already cover the new classes (R7). |
| **III. Pure domain and exact money** | PASS | PASS | The domain does not change (R2). No money or percentages. Uses the investor, account and portfolio terms. |
| **IV. Thread safety (non-negotiable)** | PASS | PASS | No balance, holding or unit changes. The listing takes no lock. `findAll` copies a weakly consistent view in which each investor appears complete and once (R4). Each call has its own collator, so nothing is shared (R3). A concurrent repository test checks this with a timeout (R7). |
| **V. Configuration over hardcoding** | PASS | PASS | No business threshold or simulation value is added. The collation is fixed by FR-013, not tuned. |
| **VI. Verified by tests** | PASS | PASS | Unit (repository, use case), slice (controller), ArchUnit (existing) and e2e (`list_investors.feature`), including the ordering, duplicate-name, case/accent, id-text and empty cases (R7). `./mvnw verify` ≥ 80% is the gate ([quickstart.md](./quickstart.md)). |
| Technical and documentation constraints | PASS | PASS | No new dependency. The API follows `api.md`: path versioning, a `<Resource><Method>Controller`, a `Query` for the GET, a DTO with `from(...)`, and `@Operation`/`@Schema`. The service contract is updated (R8). The investors C4 diagram (Mermaid and draw.io) and the README are planned. English only. Nothing out of scope is added (no authentication, no pagination). |
| Protected files | PASS | PASS | No `CLAUDE.md` or `.claude/rules/` file is created or changed by this plan. The user had already added the endpoint to `api.md`. The agent-context update script is not run. |

**Gate result**: PASS. No violation, so Complexity Tracking is empty.

## Project Structure

### Documentation (this feature)

```text
specs/002-investor-listing/
├── spec.md
├── plan.md              # this file
├── research.md          # Phase 0
├── data-model.md        # Phase 1
├── quickstart.md        # Phase 1
├── contracts/
│   └── ports.md         # new inbound port; the HTTP contract is in the 001 openapi.yaml (R8)
├── checklists/requirements.md
└── tasks.md             # Phase 2 (/speckit-tasks, not created here)

specs/001-portfolio-service-baseline/contracts/openapi.yaml   # updated in Phase 1: GET /api/v1/investors
```

### Source Code (repository root)

Only the files this feature adds or changes. Everything else stays as spec 001 built it.

```text
src/main/java/com/challenge/fintual/
├── investors/
│   ├── application/
│   │   ├── ports/in/      ListInvestorsPort, ListInvestorsQuery, InvestorList, InvestorSummary   # new
│   │   ├── ports/out/     InvestorRepository                         # + findAll()
│   │   └── usecases/      ListInvestorsUseCase                       # new, @UseCase
│   └── infrastructure/
│       └── persistence/   InMemoryInvestorRepository                 # + findAll()
└── entrypoints/api/investors/
    ├── InvestorGetController.java                                    # new
    └── dto/InvestorListResponse.java                                 # new; nested InvestorSummaryResponse

src/test/java/com/challenge/fintual/
├── investors/
│   ├── application/usecases/ListInvestorsUseCaseTest.java            # new
│   └── infrastructure/persistence/InMemoryInvestorRepositoryTest.java # new (incl. concurrency)
├── entrypoints/api/investors/InvestorGetControllerTest.java          # new
└── e2e/investors/InvestorListSteps.java                              # new
src/test/resources/features/investors/list_investors.feature          # new

README.md                                             # endpoint table row + curl session line
docs/diagrams/mermaid/c4-3-components-investors.md    # InvestorGetController, ListInvestorsUseCase, findAll
docs/diagrams/drawio/c4-3-components-investors.drawio # same content as the Mermaid version
docs/traceability.md                                  # FR-013 row; NFR-001 row gets InMemoryInvestorRepositoryTest
```

**Structure Decision**: the existing single module, packaged by bounded context. The listing is a read of the `investors` context, which owns every field it returns, so no ACL adapter or other context is touched. The controller sits beside `InvestorPostController`, split by HTTP method as `api.md` requires.

## Delivery Phases (input for `/speckit-tasks`)

| Phase | Scope | Exit check |
|---|---|---|
| 1. Repository | `InvestorRepository.findAll()`, `InMemoryInvestorRepository.findAll()`, `InMemoryInvestorRepositoryTest` (empty, all, concurrent saves and listings with a timeout) | `./mvnw test -Dtest=InMemoryInvestorRepositoryTest` green |
| 2. Use case | `ListInvestorsQuery`, `InvestorSummary`, `InvestorList`, `ListInvestorsPort`, `ListInvestorsUseCase` (per-call collator, id-text tie-break, DEBUG count); `ListInvestorsUseCaseTest` (mapping, name order, case/accents, `0…`/`8…`/`f…` ids, empty) | use case test green; ArchUnit green |
| 3. Controller | `InvestorListResponse` (with nested `InvestorSummaryResponse`), `InvestorGetController` (`@Operation listInvestors`, `200`); `InvestorGetControllerTest` (order kept, `{ "investors": [] }`, ignored query parameters) | slice test green; Swagger UI lists the operation |
| 4. E2E | `list_investors.feature` + `InvestorListSteps`: seeded and created investors listed with their ids, whole list in FR-013 order, a listed portfolio opens | `./mvnw verify` green |
| 5. Docs | README table and `curl` line, investors C4 component diagram (Mermaid + draw.io), `docs/traceability.md` | docs match the code; `./mvnw verify` ≥ 80% |

## Points for the user (not blocking)

- **R8**: the HTTP contract was updated in place in the spec 001 `openapi.yaml`, which the README already links to as the service contract. Spec 002 keeps no copy of it.
- **Seeding data**: in the e2e and default runs the seeded names come from the seeder. The e2e checks the order of the whole list with the FR-013 rule, not a hand-written list, so it does not depend on those names.

## Complexity Tracking

No constitution violations; nothing to justify.
