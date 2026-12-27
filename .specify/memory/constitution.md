<!--
Sync Impact Report
- Version change: (unversioned template) → 1.0.0
- Modified principles: none (first adoption; all template placeholders replaced)
- Added principles:
  I. Requirements Traceability
  II. Bounded Contexts and Hexagonal Architecture
  III. Pure Domain and Exact Money
  IV. Thread Safety for Money and Units (NON-NEGOTIABLE)
  V. Configuration over Hardcoding
  VI. Verified by Tests
- Added sections: Technical and Documentation Constraints; Spec-Driven Workflow and Quality Gates;
  Governance
- Removed sections: none
- Templates: not modified by this command (.specify/templates/* read the constitution at runtime)
- Deferred TODOs: none
- Note: remove this report before committing the amended constitution.
-->

# Fintual Portfolio Management Service Constitution

This constitution governs how features are specified, planned and built in this repository. It does
not restate requirements or conventions: it binds the documents that already hold them.

- **What to build**: `INITIAL_REQUIREMENTS.md`, identified as FR-xxx / NFR-xxx.
- **How to build it**: `.claude/CLAUDE.md` and `.claude/rules/` (`architecture.md`, `domain.md`,
  `api.md`, `testing.md`).

Every rule in those files is binding through the principles below.

## Core Principles

### I. Requirements Traceability

- Every spec, plan and task MUST cite the FR/NFR IDs it implements, by reference, without copying
  their text.
- Behavior not covered by `INITIAL_REQUIREMENTS.md` MUST NOT be implemented until the user adds it
  there. A spec that needs it records it as an open question.
- Javadoc of each implemented use case, domain service and rule MUST reference its FR/NFR IDs.
- The two deliberate deviations from the challenge wording (holdings by ticker; rebalance as a
  domain service), described in `.claude/CLAUDE.md`, MUST be explained in the README and Javadoc.

Rationale: a single source of truth keeps specs, code and reviewers aligned and makes gaps visible.

### II. Bounded Contexts and Hexagonal Architecture

- Code MUST follow the bounded contexts, layering, ports, naming, cross-context and dependency
  rules in `.claude/CLAUDE.md` (Architecture) and `.claude/rules/architecture.md`.
- Every plan MUST state which contexts, inbound ports and outbound ports a feature touches, and
  MUST NOT introduce a dependency direction that `architecture.md` does not allow.
- These rules MUST be enforced by ArchUnit tests, as listed in `.claude/rules/testing.md`.

Rationale: strict boundaries keep the on-demand core reusable by future batch jobs and let
simulated adapters be replaced by real services without touching use cases.

### III. Pure Domain and Exact Money

- Domain code MUST follow `.claude/rules/domain.md`: pure Java, rich entities, domain services only
  for logic that spans entities, invariants enforced by `DomainException` subclasses.
- Money and percentages MUST use `BigDecimal` through the shared amount helpers, truncated and
  never rounded (FR-005); share quantities are whole units.
- The ubiquitous language (`Stock` vs. `Holding`, NFR-004) MUST be used in code, API, tests and docs.

Rationale: financial results must be exact and reproducible, and a pure domain is testable case by
case.

### IV. Thread Safety for Money and Units (NON-NEGOTIABLE)

- Every path that changes balances, holdings or available units MUST be free of race conditions
  and data races, following "Thread safety" and "Parallel execution" in
  `.claude/rules/architecture.md` (lock scope, lock order, atomic operations per context).
- Parallelism MUST stay inside the context that wraps a slow external service (today only
  `marketdata`); consumers stay sequential (NFR-003).
- Every such path MUST have the concurrency tests listed in `.claude/rules/testing.md`.

Rationale: concurrent money handling is the highest-risk area of the service (NFR-003); a lost
update or overspend is a correctness failure, not a performance issue.

### V. Configuration over Hardcoding

- Business thresholds and simulation parameters MUST come from `application.yaml`, bound to
  validated configuration records, and reach use cases only through settings ports (NFR-009,
  `.claude/rules/architecture.md`).
- Invalid configuration MUST fail at startup.

Rationale: the rebalance and the market simulation are tuned by configuration, not by code changes.

### VI. Verified by Tests

- Every feature MUST ship with the unit, ArchUnit and e2e tests defined in
  `.claude/rules/testing.md`, including its mandatory and boundary cases (NFR-006).
- `./mvnw verify` MUST pass, with JaCoCo line coverage of at least 80%, before a feature is
  considered done.

Rationale: tests are the evidence that requirements and principles hold; coverage alone is not
the goal, the listed edge cases are.

## Technical and Documentation Constraints

- Stack, commands, Spring conventions (constructor injection, `@UseCase` scanning) and logging
  rules are those in `.claude/CLAUDE.md`. A new dependency or technology MUST be justified in the
  plan.
- The REST API MUST follow `.claude/rules/api.md` (versioning, resources, controllers, DTOs, status
  codes, `ProblemDetail` errors, OpenAPI docs).
- Architecture documentation MUST be C4 diagrams in Mermaid under `docs/diagrams/` (NFR-005), and
  MUST be updated when a feature changes a context, container or cross-context call.
- Code, Javadoc and comments MUST be in English.
- Out of scope, and MUST NOT be added without a requirement change: authentication and
  authorization (NFR-011), tracing and metrics (NFR-007), persistence other than in memory (NFR-001).

## Spec-Driven Workflow and Quality Gates

- Features follow the Spec Kit flow: `/speckit-specify` → `/speckit-clarify` (when the spec has
  ambiguities) → `/speckit-plan` → `/speckit-tasks` → `/speckit-analyze` → `/speckit-implement`.
- Each plan's Constitution Check MUST evaluate Principles I to VI and record any justified
  exception in its Complexity Tracking section. An unjustified violation blocks the plan.
- `/speckit-analyze` MUST report no constitution violation before `/speckit-implement` runs.
- A feature is done when its tasks are complete, `./mvnw verify` passes and the C4 diagrams and
  README reflect it.
- The LLM conversation log (`docs/llm-conversations/conversation.md`) is updated only through
  `/save-conversation`, never as part of a feature.
- Commits and pushes are made by the user, on `develop` or a feature branch, never directly on
  `master`.

## Governance

- **Precedence**: `INITIAL_REQUIREMENTS.md` decides what the service does; `.claude/CLAUDE.md` and
  `.claude/rules/` decide how it is built; this constitution decides the process and gates that
  enforce both. If this constitution contradicts a referenced file, the referenced file wins and
  this constitution MUST be amended.
- **Protected files**: `CLAUDE.md` files and everything in `.claude/rules/` are maintained by the
  user only. Spec Kit commands, agents and scripts MUST NOT create, modify or regenerate them,
  including through agent-context update scripts. Needed changes are proposed to the user instead.
- **Amendments**: made through `/speckit-constitution`, reviewed by the user and committed with a
  version bump:
  - MAJOR: a principle removed or redefined incompatibly;
  - MINOR: a principle or section added or materially expanded;
  - PATCH: clarifications and wording.
- **Compliance**: every plan, task list and implementation review checks these principles; a
  deviation MUST be justified in the plan or fixed before merge.

**Version**: 1.0.0 | **Ratified**: 2026-12-26 | **Last Amended**: 2026-12-26
