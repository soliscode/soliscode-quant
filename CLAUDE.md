# CLAUDE.md

SolisCode Quant: a Java library, built with Maven, for fixed-income analytics (`quant-analytics`). It is a library, with no application or server. It builds on the other SolisCode libraries, each a project of its own and released into `~/.m2`: soliscode-common (`common-core`, `common-collection`), soliscode-test (JUnit 6 contracts, for the tests) and soliscode-parent (the shared parent POM, which holds the build and its gates). Until #40 this project held them as its modules `quant-core`, `quant-collection` and `quant-test`. It was imported on 2026-11-03 from an older, unversioned copy (commits `ef0ded7`, `7e499bf`), and is developed here with Claude Code, with Codex reviewing. [`AGENTS.md`](AGENTS.md) points Codex at this file.

The build's enforcer, coverage checks, version scheme and git hooks are built (#3), and so are the Checkstyle and Javadoc gates (#4) and ErrorProne and NullAway (#5); since #40 the gates are soliscode-parent's, with its licence gate, and since #76 (parent 0.1.13) its architecture rules, method complexity and length limits, per-method coverage and copyright header. Every test passes (#2). Each release's Javadoc, from 0.1.2, is published to GitLab Pages, `https://soliscode.gitlab.io/soliscode-quant/latest/`, members only (Built, #80; `build-and-test.md`, "The published Javadoc"). **Don't describe a gate or anything else as existing without checking the code**: each document marks its parts Built, Partly built or Designed, and this file does the same.

## Where things are

| Path | What |
|------|------|
| [`docs/design/system/constitution.md`](docs/design/system/constitution.md) | What the project is, its goals, scope, quality requirements, gates and anti-patterns. **Read before writing code**, with `architecture.md`. |
| [`docs/design/system/architecture.md`](docs/design/system/architecture.md) | The modules, what each may depend on (section 2), the packages, threading |
| [`docs/design/reference/`](docs/design/reference/) | `java-conventions.md` (public API, naming, `final`, numbers, nullness, Javadoc, imports, tests), `build-and-test.md` (commands, the gates, benchmarks, releases, what the build lacks), `dependency-management.md` |
| [`docs/design/features/`](docs/design/features/) | One folder per feature, `NNN-<name>/` with `requirements.md` and `design.md`. Five are planned, F-001 to F-005, each designed by its task (#34–#38); F-001's folder is written (#34), the others' not yet. The README lists them and gives the format and the `quant::F-NNN` labels. **Read the feature's folder before designing or implementing it.** |
| [`RELEASES.md`](RELEASES.md) | The version scheme, and each release's entry; `## Unreleased` collects what tasks change for users |
| `quant-analytics/` | The one module |
| `src/site/` | The Maven site |
| `scripts/publish-javadoc.sh`, `.gitlab-ci.yml` | Publishing a release's Javadoc to GitLab Pages (Built, #80): the parent's, copied unchanged from the tag `docs/.doc-templates-version` names |
| `LICENSE.txt` | The Apache 2.0 licence |

When the docs and the code disagree, the code says what exists; fix the doc in the task that finds it, or say why not.

## Claude Code setup

- **Skills** (`.claude/skills/`):
  - `proceed`: a task from start to ready-to-merge.
  - `commit-and-merge`.
  - `gitlab-task`: the task workflow in full.
  - `gates`.
  - `codex-review`.
  - `release`: only on the user's `/release`. It pushes `main` and publishes the Javadoc (`scripts/publish-javadoc.sh 0.1.N`).
- **Agents** (`.claude/agents/`): `design-reviewer` and `code-reviewer`. Both are read-only, run on Opus at high effort, and review to [`.claude/review-standard.md`](.claude/review-standard.md), the standard Codex reviews to as well.
- **Reviews** (the `codex-review` skill). Every task's design is reviewed before its code, and every branch before "commit and merge".
  - The stand-in agent goes first, and runs again until it approves.
  - Codex then reviews the approved version once. It reviews again only if its findings lead to changes in behaviour, which the stand-in checks first.
  - If Codex is at its limit, the stand-in's approval is enough to merge.
  - To spend fewer tokens: the first round gets a tight brief, later rounds resume the same reviewer on what changed since, and a documentation-only fix waits for the next round.
  - Run the stand-ins at effort high, not max: max-effort rounds use the usage limits too fast.
- **Hooks** (`.claude/hooks/`, set in `.claude/settings.json`): edits under `target/` and `generated-sources/` are refused, and so are shell commands that would print or change `~/.m2/settings.xml`.
- **Settings:** `.claude/settings.json` holds only the schema, the hooks and `deny` rules. Personal allows go in `.claude/settings.local.json`. It is git-ignored, with `.claude/scheduled_tasks.lock`, `.claude/worktrees/` and `.mcp.json`.
- **Never** print or change `~/.m2/settings.xml`: it holds credentials, and Maven reads it without being told to. Never commit `.claude/settings.local.json` or `.mcp.json`.

## Tasks (GitLab issues)

Tasks are issues in [`soliscode/soliscode-quant`](https://gitlab.com/soliscode/soliscode-quant/-/issues) (project ID `88456548`). GitLab is reached with `glab` only, not an MCP server, and a task lands on `main` as one squash commit.
- **Numbering.** Issue #N is task `T-N`, padded to four digits (#7 is T-0007). Call tasks by issue number (#7) when talking to the user; the T-tag goes in titles, branch names and commit messages.
- **Status.** Status is a `workflow::planned`, `workflow::in-progress` or `workflow::blocked` label on an open issue; done is closed. The `gitlab-task` skill has the procedure and the labels.

The rules:
- **Commit only when the user asks.** "Proceed with #N" means the `proceed` skill: do the task and stop before committing. "Commit and merge" means the `commit-and-merge` skill.
- **One branch per task**, `T-####-<kebab-slug>` off `main`, made before the first edit, design-only tasks included, never reused. Its child tasks (GitLab Tasks under its issue) are done on it too. Only `main` is pushed (`git push origin main`).
- **Ship the whole acceptance list.** Don't split a filed task, defer listed work to a follow-up, call it out of scope, or close with a box unticked. If it looks too large for one session, say so before starting, say what makes it large, and ask. Don't quote effort estimates. A regression the work exposes is fixed in the task.
- **The task's title and opening paragraph say what it is.** If a later section seems to say otherwise, ask.
- **A blocked task** (`workflow::blocked`) is not started without the user's word. Say what blocks it.
- **Decisions that are the user's go to the user**, with a recommended option first. That includes a new compile-scope dependency, a change to public API that breaks callers once 0.1.1 is released, and a gate rule that doesn't fit the code. Before 0.1.1, public API may break freely where the task or its feature design calls for it, each break recorded in `RELEASES.md`, except a change of accessor style, which stays the user's (the user's decision, #23; `java-conventions.md`, "Public API").
- **Removing or narrowing a capability is the user's decision**, before 0.1.1 too, like a breaking API change: anything a caller could do or choose before (an option convention or exercise strategy, a schedule, day-count or compounding choice, a builder setting, a calculation path) that the change takes away, ignores or overrides. A task's design, a feature requirement or a reviewer's finding is not enough. Fix the bug and keep the choice; if they can't both stay, put it to the user with a recommendation, and record the decision on the issue and in `RELEASES.md`. Consolidating types is fine when every choice survives under the new names.
- **GitLab work items are the only work tracker.** A task is an issue. A step of a task worth tracking on its own (a review round, a decision, a measurement to redo) is a child task under it, never a list in a document. Work on a task may file child tasks under it for its own steps without asking; a new task waits for the user's ask.

## Context

Recommend clearing the context (`/clear`, or a new session) in one line of the closing report; never clear it yourself. The points:
- after a task merges and its issue is closed, before the next task starts (the issue, this file, the skills and the docs carry what the next task needs);
- after a release;
- before a task in an unrelated area, even mid-session;
- when the session has been compacted and a new task is about to start;
- never in the middle of a task: its review rounds, its test runs and its merge belong to one context.

## Build and test

All commands run from the repository root. Detail and pitfalls are in [`build-and-test.md`](docs/design/reference/build-and-test.md); the `gates` skill says which to run. **Never run two Maven builds at once**: they share `target/` and `~/.m2`.

Built (#3): Java 25, from the JDK on the `PATH` (no toolchains, no `--enable-preview`); Maven 3.9 or later. The enforcer refuses anything older. Built (#40, #76, #79, #85): the build needs `com.soliscode:soliscode-parent:0.1.17` (with `soliscode-build-tools` and `soliscode-architecture`), `common-core` and `common-collection` 0.1.3 and `soliscode-test` 0.1.3 in `~/.m2` (#58), each installed by a release of its own project, with the parent POMs they name (`build-and-test.md`, "Prerequisites").

```bash
mvn -B -Djacoco.check.skip=true -DskipTests install   # the install gate: enforcer, licences, Checkstyle, compile, Javadoc, ErrorProne and NullAway
scripts/verify.sh                                     # the full verify from clean (every test, the coverage checks), recorded for release.sh
mvn -B verify                                         # the same build, unrecorded
mvn -B install                                        # build, test and install quant-analytics
mvn -B -pl quant-analytics -Dtest='Class#method' test
scripts/install-git-hooks.sh                          # once per clone: the pre-commit and pre-push hooks
scripts/publish-javadoc.sh --check 0.1.N              # is the Javadoc publish ready (GitLab settings, runner); changes nothing
```

Every test passes (#2). A failure is the branch's to fix or report. `-Dmaven.test.failure.ignore=true` is for looking at every module's result only, never for a gate. Built (#4): Checkstyle alone with `mvn -B -pl quant-analytics checkstyle:check@soliscode-checkstyle`, and Javadoc in the verify, which the install gate reaches too.

The git hooks (`scripts/git-hooks/`) compile the modules a commit changes, and refuse a push to `main` of a commit that skipped them (`--no-verify`). They start Maven, so don't commit while a background build runs.

Measure performance with `-Djacoco.skip=true`: the coverage agent slows the tests.

## Static-analysis gates

Checkstyle, Javadoc, ErrorProne, NullAway, the licence gate, the architecture rules and the coverage checks are **gates, not advisories**: a finding fails the task like a compile error, and "the tests pass" is no substitute. Since #40 every gate is soliscode-parent's, inherited: this project configures none of them (`build-and-test.md`, "Gates"), and a change to one is a task in soliscode-parent.

| Gate | State |
|------|-------|
| Checkstyle (soliscode-build-tools' `soliscode/checkstyle.xml`, severity error, main and test sources, at `validate`; test methods plain camelCase, soliscode/soliscode-parent#2; `CyclomaticComplexity` at most 15, `NPathComplexity` at most 500, `MethodLength` at most 200 lines, parent 0.1.9; `[CopyrightHeader]`, parent 0.1.13) | Built, #4; the parent's since #40; the complexity, length and header rules since #76 |
| Javadoc (`doclint` all, `failOnWarnings`, classic and Markdown `///` comments, main sources, at `verify`) | Built, #4; the parent's since #40 |
| ErrorProne and NullAway (the parent's `error-prone` profile, each module's `.errorprone`, main sources, at `compile`; NullAway at ERROR, ErrorProne's warnings fatal through `failOnWarning`; `InvalidBlockTag` off by the user's decision), JSpecify `@NullMarked` packages | Built, #5; the parent's since #40 |
| JaCoCo `check` per module (`jacoco.minimum.coverage`, line coverage, and each method's missed complexity at most 3, parent 0.1.9, at `verify`), Maven enforcer (Java 25, Maven 3.9, dependency convergence, no duplicate classes, at `validate`) | Built, #3; the parent's since #40; the per-method rule since #76 |
| Architecture: the parent's eight ArchUnit rules (`soliscode-architecture`), among them `noPackageCycles`, on main classes, Surefire's `soliscode-architecture` execution at `prepare-package` (so `mvn test` does not run them, and `-DskipTests` skips them) | Built, parent 0.1.9; here #76, with #77 and #78, which broke the package cycles |
| Licences (every dependency names an OSI-approved licence, at `validate`) | Built, soliscode/soliscode-parent#3; here #40 |

As each is built, the task that builds it marks it Built in every place that names its issue as Designed: `grep -rn '#<N>' CLAUDE.md AGENTS.md RELEASES.md docs .claude` lists them. Before calling Java work done, run every gate that is built and confirm zero new findings. ErrorProne findings print with an `errorprone.info` link and no `[WARNING]` prefix: count them with `grep -c 'errorprone.info' <log>`.

Never use the following without the user's approval in the current session (approval on another task doesn't carry over):
- `-Dcheckstyle.skip=true`, `-Dmaven.javadoc.skip=true`, `-Denforcer.skip=true`
- deactivating a gate's profile: `-P '!checkstyle-main'`, `'!checkstyle-test'`, `'!error-prone'`, `'!coverage'`, `'!license-main'` or `'!license-test'` (the gate guard cannot catch these)
- an ErrorProne option that turns a check off or demotes it (`-XepAllErrorsAsWarnings`, `-Xep:<Check>:WARN|OFF`)
- `-Dmaven.test.skip=true`; `-DskipTests`, `-Dmaven.test.skip.exec=true` or `-Djacoco.skip=true` in a full verify (`-DskipTests` is fine for the install gate)
- `-DforkCount=0`, a command-line `-DargLine`, `-Denforcer.rules`, `-Denforcer.skipRules` or `-Drules`
- in a POM here: a gate plugin's version, dependency or setting, a property that narrows a gate, an execution with a gate's id, any configuration of the guard's own executions (`soliscode-guard*`), a plugin that writes under `target/license/`, a `<build><directory>` outside `target/`, or a `system`-scope dependency
- `-Dmaven.test.failure.ignore=true` in a gate
- `-Djacoco.haltOnFailure=false`
- a `<SuppressionSingleFilter>` for one file
- `@SuppressWarnings("NullAway"|"checkstyle:...")` on main code (on tests only where the rule truly doesn't apply)
- an ErrorProne `@SuppressWarnings` on main code, except as `java-conventions.md` ("Nullness") allows: on code that is correct on purpose, one method, one check, with its reason

No POM here has a property to demote the checks; don't add one (the parent's gate guard refuses a POM that changes a gate). The parent's `jacoco.check.skip` skips the coverage check for the install gate, which runs no tests; the full verify never passes it.

If a gate fires on code you didn't touch, pre-existing or not: stop and tell the user the gate, file and count, and offer:
- (a) fix in line;
- (b) a filed clean-up task, the default recommendation;
- (c) a narrow time-boxed suppression, which must come with a filed task to remove it.

## Java tooling

The `LSP` tool, if a Java language server is installed, is reliable for one file: use `documentSymbol` to skim a file's structure, and `hover` and `goToDefinition`. Its cross-file answers (`findReferences`, `workspaceSymbol`, `incomingCalls`) are a lower bound, because a language server that has not imported the Maven build finds only what it has happened to open.

**Before renaming or removing a non-private symbol, find its uses with a text search across every module's `src`, main and test** (`grep -rn '<Name>' quant-*/src`), and use `findReferences` only to add to them. Compile with Maven to find what broke.

## Modules

One module, under the root POM `com.soliscode:soliscode-quant` (parent `com.soliscode:soliscode-parent`); the dependency graph and the packages are in `architecture.md`.

| Module | What | Depends on |
|--------|------|------------|
| `quant-analytics` | Bonds and embedded options, cash flows, yields, curves, lattice and term-structure models, quotes, solvers, schedules, calendars, day counts | `com.soliscode:common-core` and `common-collection` (soliscode-common; packages `com.soliscode.common.*`); `com.soliscode:soliscode-test` at test scope |

A task for `common-core`, `common-collection` or soliscode-test is filed in [soliscode/soliscode-common](https://gitlab.com/soliscode/soliscode-common/-/issues) or [soliscode/soliscode-test](https://gitlab.com/soliscode/soliscode-test/-/issues), on the user's ask, and reaches this project through a release there and a version change here.

## Design constraints

- **Calculations are parameterized, not specialized.** Given a bond's cash flows, option schedule and market convention, a calculation does not know what kind of bond it is or which convention it has: each part of the convention is a parameter of the one calculation. Never weaken the design to pass a test.
- **A module depends only on what `architecture.md` section 2 allows.** No main source set depends on soliscode-test.
- **Nothing depends on a path or project outside this repository** but the released SolisCode libraries: `com.soliscode` artifacts of soliscode-parent, soliscode-common and soliscode-test, at a released version in `~/.m2`, never a snapshot. Third-party dependencies come from Maven Central. Their versions are soliscode-parent's, except one that only this project among the parent's children uses, which is a property in the root POM's `dependencyManagement` (Hipparchus; the user's decision, #30; `dependency-management.md`).
- **A financial convention cites its source** (an ISDA definition, a SIFMA recommendation, a statute), in the Javadoc of the type that implements it or in its test.
- **Expected figures in tests come from an independent source**, never from the code under test. A comparison of doubles states its tolerance.
- **Iterative methods are bounded** and define what happens when they don't converge.
- **Values are immutable**: instruments, curves, quotes, schedules and results. A mutable type says so. The process-wide registries in `market.Symbols` are the known exception (`architecture.md` section 1).
- **Invalid arguments are refused** with an exception naming the argument, never answered wrongly. `Preconditions` does not name the argument yet, so give such a check an explicit message.
- **Collections keep the `java.util` contract** they implement, shown by soliscode-test's contracts.

## Conventions

- **Checkstyle** (Built, #4, the parent's rules since #40; they are in `java-conventions.md`):
  - `final` parameters;
  - lines of at most 120 characters;
  - no star imports;
  - import order `java`, `javax`, `jakarta`, `net`, `org`, `com`, others, then static;
  - declaration order;
  - no hidden fields (constructor parameters that would hide one end in `Arg`);
  - no `System.out`/`System.err`;
  - no `Thread.sleep` in tests;
  - test methods in plain camelCase, the sentence in `@DisplayName`.

  There is no formatter configuration: match the surrounding code.
- **Nullness:** JSpecify (Built, #5). Every main package is `@NullMarked`; mark what may be null `@Nullable` (`org.jspecify.annotations.Nullable`, a type annotation: `Map.@Nullable Entry`, `String @Nullable []`). There is no `@NotNull`; the rules are in `java-conventions.md`, "Nullness".
- **Javadoc:** every public and protected type, method and field (the Javadoc gate, #4). Write it in the style of the file you are in, Markdown `///` or classic `/** */`; a new file uses `///`.
- **Licence:** Apache 2.0 (`LICENSE.txt`). Every Java file, main and test, begins with the copyright header that Checkstyle's `[CopyrightHeader]` asks for (Built, #76), and a new file does too:

  ```java
  /*
   * Copyright 2025 Evan Bergstrom
   * SPDX-License-Identifier: Apache-2.0
   */
  ```
- **Mermaid:** no semicolons in diagrams (node text, edge labels, `Note over`); Mermaid reads `;` as a statement end.
- **Commits:** stage explicitly (no `git add -A`, `git commit -a` or bare `git stash`), and end the message with the `Co-Authored-By:` trailer.
- **Public API changes** that a user of the libraries would see go under `## Unreleased` in `RELEASES.md`, in the task that makes them.
