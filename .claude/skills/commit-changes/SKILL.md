---
name: commit-changes
description: Commit every uncommitted change (working tree and staging area) on the current branch, grouped by layer and file type. Never pushes. Run only when the user types /commit-changes; "/commit-changes preview" only shows the proposed commits.
argument-hint: "[preview]"
disable-model-invocation: true
allowed-tools: Bash(git status:*), Bash(git diff:*), Bash(git log:*), Bash(git branch:*), Bash(git rev-parse:*), Bash(git add:*), Bash(git commit:*)
---

# Commit the changes

Arguments: `$ARGUMENTS`

- Empty: create the commits directly, without asking for confirmation.
- `preview`: show the proposed commits (message and files of each) and stop. Do not stage or commit anything.

## 1. Inspect

Run `git branch --show-current`, `git status --short -uall`, `git diff --stat` and `git diff --cached --stat`. Read the diffs you need to write accurate messages; for new files, their names and a quick look are enough.

- Nothing to commit: say so and stop.
- The current branch is not `develop`: say which branch it is, and commit there anyway.
- A file looks like a secret (`.env*`, credentials, keys, tokens): stop and ask before staging it.

## 2. Conversation log reminder

If `docs/llm-conversations/conversation.md` is **not** among the changes, remind the user, before committing, that they may want to run `/save-conversation` first. It is only a reminder: go on with the commits.

## 3. Group the changes

One commit per group, skipping empty groups:

1. Whatever is already staged, when the user staged it on purpose (a partial selection of the changes): keep it as its own commit, first.
2. Build and project files: `pom.xml`, `mvnw*`, `.mvn/`, `Dockerfile`, `docker-compose*`, `.gitignore`, `.dockerignore`.
3. `shared/` and `FintualApplicationStarter.java`.
4. `entrypoints/` (api, jobs).
5. For each bounded context (`investors`, `accounts`, `portfoliomanagement`, `marketdata`), one commit per layer: `domain/`, `application/`, `infrastructure/`.
6. Configuration and resources: `src/main/resources/`.
7. Unit and integration tests under `src/test/java` (outside `architecture/` and `e2e/`).
8. Architecture tests: `src/test/java/**/architecture/`.
9. E2E tests: `src/test/java/**/e2e/` and `src/test/resources/`.
10. Claude configuration: `.claude/` (skills, settings).
11. Spec Kit and specs: `.specify/`, `specs/`, `INITIAL_REQUIREMENTS.md`.
12. Other documentation: `docs/`, `README.md` (the conversation log included).

A deleted file (e.g. a `.gitkeep`) goes in the commit of its folder. A small change that only supports another group (e.g. a test configuration import) may join that group; say so in the summary.

## 4. Write the messages

The commit message is **always in English**, whatever language the user writes in or the changes are about.

Format: `<prefix>: <description>`, lowercase prefix, no brackets, short (about 72 characters at most), saying what changed. Allowed prefixes:

| Prefix | Use |
|---|---|
| `feat` | New features |
| `fix` | Bug fixes |
| `refactor` | Refactor of existing code |
| `perf` | Performance improvements |
| `style` | Formatting only, no behavior change |
| `nit` | Small code review changes, mainly style or syntax |
| `minor` | Small changes |
| `test` | Tests added or updated |
| `docs` | Documentation |
| `build` | Build system and dependencies (`pom.xml`, Maven wrapper, Docker) |
| `ci` | CI configuration |
| `chore` | Maintenance: config, ignore files, package structure, tooling |
| `dist` | Version bumps, submodules |
| `bin` | Scripts associated with the project |

Examples: `fix: closes #9, fix path issue` · `nit: swap var for final` · `docs: added usage section to README.md`.

**Never** add `Co-Authored-By` or any other trailer: the message is the single line above.

## 5. Commit

For each group, in order: `git add -A -- <paths>` (so deletions are included), then `git commit -m "<message>"`. Never use `--amend`, never rewrite commits that are already on the remote, never run `git push`.

## 6. Report

Show `git log --oneline -<n>` with the new commits and confirm `git status --short` is empty (or list what was left out and why). Remind the user that nothing was pushed.
