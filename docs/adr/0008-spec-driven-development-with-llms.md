# 8. Spec-driven development with Spec Kit and a shared LLM log

Date: 2026-12-26

## Status

Accepted

## Context

The challenge allows LLMs but asks to share the conversations, and to document the thinking behind the solution. Code generated straight from loose prompts drifts from the requirements, and the reasoning gets lost in chat history.

## Decision

- [INITIAL_REQUIREMENTS.md](../../INITIAL_REQUIREMENTS.md) is the single source of truth. Behavior that is not there is not implemented until it is added (constitution Principle I).
- Each feature follows the Spec Kit flow: `/speckit-specify` → `/speckit-clarify` → `/speckit-plan` → `/speckit-tasks` → `/speckit-analyze` → `/speckit-implement`. Its artifacts live in `specs/NNN-feature/`.
- The constitution (`.specify/memory/constitution.md`), `CLAUDE.md` and `.claude/rules/` fix the architecture, API, domain and testing rules that every plan is checked against. Claude is denied edits to `CLAUDE.md` and `.claude/rules/`; the user changes them by hand.
- Specs, plans, tasks and Javadoc cite FR/NFR ids; `docs/traceability.md` maps each requirement to its code and tests.
- The LLM conversations are saved to `docs/llm-conversations/conversation.md` only through the `/save-conversation` skill, which leaves out personal data and secrets.
- A feature is done when its tasks are complete, `./mvnw verify` passes and the diagrams and README reflect it.

## Alternatives considered

- **Prompting for code directly:** faster at first, but untraceable and harder to review.
- **Sharing raw chat exports:** they would include personal data and be hard to read.

## Consequences

- Every behavior can be traced from requirement to spec, code and test, and reviewers can follow both the reasoning and the LLM conversations.
- More documents to keep in sync; `/speckit-analyze` and `DocumentationTest` catch part of the drift.
- Changing a rule starts with the requirements, not with the code.

## References

- [Constitution](../../.specify/memory/constitution.md)
- [Specs](../../specs/)
- [Traceability](../traceability.md)
- [LLM conversations](../llm-conversations/conversation.md)
