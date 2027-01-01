# CLAUDE.md

SolisCode Quant: a Java library, built with Maven, for fixed-income analytics (`quant-analytics`). It is an **alpha**: its releases are numbered `0.2.N`, users are told that any of them may change the public API (a break is still the user's decision: "Tasks"), and nothing is released as 1.0 until the user says so (the user's decision, #89). It is a library, with no application or server. It builds on the other SolisCode libraries, each a project of its own, released to Maven Central: soliscode-common (`common-core`, `common-collection`), soliscode-test (JUnit 6 contracts, for the tests) and soliscode-parent (the shared parent POM, which holds the build and its gates). Until #40 this project held them as its modules `quant-core`, `quant-collection` and `quant-test`. It was imported on 2026-11-03 from an older, unversioned copy (commits `ef0ded7`, `7e499bf`), and is developed here with Claude Code, with Codex reviewing. [`AGENTS.md`](AGENTS.md) points Codex at this file.

The build's enforcer, coverage checks, version scheme and git hooks are built (#3), and so are the Checkstyle and Javadoc gates (#4) and ErrorProne and NullAway (#5); since #40 the gates are soliscode-parent's, with its licence gate, and since #76 (parent 0.1.13) its architecture rules, method complexity and length limits, per-method coverage and copyright header, and since #87 (parent 0.1.19) the enforcer's dependency-version and banned-artifact rules, NullAway's JSpecify mode and the shipped-licence check; since #89 the parent is 1.1.0, from Maven Central, with the same gates. Every test passes (#2). A release's Javadoc is published to GitHub Pages, `https://soliscode.github.io/soliscode-quant/latest/` (Partly built, #89: no version is on the site yet; `build-and-test.md`, "The published Javadoc"). **Don't describe a gate or anything else as existing without checking the code**: each document marks its parts Built, Partly built or Designed, and this file does the same.

## Where things are

| Path | What |
|------|------|
| [`docs/design/system/constitution.md`](docs/design/system/constitution.md) | What the project is, its goals, scope, quality requirements, gates and anti-patterns. **Read before writing code**, with `architecture.md`. |
| [`docs/design/system/architecture.md`](docs/design/system/architecture.md) | The modules, what each may depend on (section 2), the packages, threading |
| [`docs/design/reference/`](docs/design/reference/) | `java-conventions.md` (public API, naming, `final`, numbers, nullness, Javadoc, imports, tests), `build-and-test.md` (commands, the gates, benchmarks, releases, what the build lacks), `dependency-management.md` |
| [`docs/design/features/`](docs/design/features/) | One folder per feature, `NNN-<name>/` with `requirements.md` and `design.md`. Eight so far: F-001 to F-005, each designed by its task (#34–#38), of which F-001's folder (#34, Partly built) and F-002's (#35, Partly built) are written; and F-006 (#43), F-007 (#24) and F-008 (#62), written and Built. The README lists them and gives the format and the `quant::F-NNN` labels. **Read the feature's folder before designing or implementing it.** |
| [`RELEASES.md`](RELEASES.md) | The version scheme, and each release's entry; `## Unreleased` collects what tasks change for users |
| `quant-analytics/` | The one module |
| `src/site/` | The Maven site |
| `scripts/publish-javadoc.sh`, `scripts/pages-site.sh`, `.github/workflows/pages.yml` | Publishing a release's Javadoc to GitHub Pages (the files Built, #89; no version is on the site yet): the parent's, copied unchanged from the tag `docs/.doc-templates-version` names |
| `LICENSE.txt` | The Apache 2.0 licence |

When the docs and the code disagree, the code says what exists; fix the doc in the task that finds it, or say why not.

## Claude Code setup

The task workflow, the reviewers, the hooks and the shared rules come from the soliscode plugin (pinned in `.claude/settings.json`). Its session hook adds the rules (`rules.md`: tasks, branches, reviews, context, commits, the Maven settings file) to the context, with the path and GitHub values of `.claude/soliscode-project.md`. Where this file departs from a shared rule, this file wins. If no `soliscode:` skill is available, or the shared rules are not in the context, stop and tell the user to install the plugin before doing anything else.

Built (#86; the project had its own copies of the skills, reviewers, hooks and review standard until then):
- **The plugin**, `soliscode@soliscode-1.1.0`, pinned to the parent's release: the marketplace `soliscode-1.1.0` (`https://github.com/soliscode/soliscode-parent.git`, `ref` `v1.1.0`) in `.claude/settings.json`. It gives:
  - the skills `soliscode:proceed` (a task from start to ready-to-merge), `soliscode:commit-and-merge`, `soliscode:github-task` (the task workflow in full), `soliscode:codex-review` (the design and code reviews: the stand-in until it approves, then Codex once) and `soliscode:docs` (the guides and the Javadoc publishing, from the parent's documentation templates);
  - the reviewers `soliscode:design-reviewer` and `soliscode:code-reviewer`, read-only, on Opus at high effort, to the plugin's `review-standard.md` and the project file's "Review focus", the standard Codex reviews to as well;
  - the hooks: edits under `target/` and `generated-sources/` and to `.flattened-pom.xml` are refused, and so are shell commands that name `~/.m2/settings.xml`, print the effective settings or refer to the `.m2` directory outside `repository/` (rephrase a command it refuses for another reason, or use the Edit tool); the approval hook asks before a command that uses what the approval list below names; the session hook checks the pin.
- **Moving the pin.** The parent's release is in five places, changed in one commit: the `<parent>` in `pom.xml`, the marketplace's name, its `ref` and the enabled plugin in `.claude/settings.json`, and the marketplace path in `AGENTS.md`. Then each person runs, once, from the root, and restarts Claude Code: `claude plugin marketplace add https://github.com/soliscode/soliscode-parent.git#v1.1.N` and `claude plugin install soliscode@soliscode-1.1.N --scope project`.
- **This project's own**, in `.claude/`: the skills `gates` and `release` (only on the user's `/release`; it pushes `main` and the release's tag and publishes the Javadoc, `scripts/publish-javadoc.sh 0.2.N`), and `soliscode-project.md` (the GitHub repository, `soliscode/soliscode-quant`; the labels; the other projects; the decisions that are the user's; the design to read; how a change is implemented; the review focus).
- **Settings:** `.claude/settings.json` holds the schema, the plugin's marketplace and enablement, and `deny` rules on the Maven settings file. Personal allows go in `.claude/settings.local.json`. It is git-ignored, with `.claude/scheduled_tasks.lock`, `.claude/worktrees/` and `.mcp.json`.

## Tasks

Tasks are GitHub issues in [`soliscode/soliscode-quant`](https://github.com/soliscode/soliscode-quant/issues), the only work tracker (they were GitLab's until 2026-12, and kept their numbers); the shared rules say how tasks are numbered, branched, worked and closed, and `soliscode:github-task` has the procedure. This project's own:
- **Decisions that are the user's go to the user**, with a recommended option first. That includes a new compile-scope dependency, a change to public API that breaks callers once 0.1.1 is released, and a gate rule that doesn't fit the code. Before 0.1.1, public API may break freely where the task or its feature design calls for it, each break recorded in `RELEASES.md`, except a change of accessor style, which stays the user's (the user's decision, #23; `java-conventions.md`, "Public API").
- **Removing or narrowing a capability is the user's decision**, before 0.1.1 too, like a breaking API change: anything a caller could do or choose before (an option convention or exercise strategy, a schedule, day-count or compounding choice, a builder setting, a calculation path) that the change takes away, ignores or overrides. A task's design, a feature requirement or a reviewer's finding is not enough. Fix the bug and keep the choice; if they can't both stay, put it to the user with a recommendation, and record the decision on the issue and in `RELEASES.md`. Consolidating types is fine when every choice survives under the new names.

## Build and test

All commands run from the repository root. Detail and pitfalls are in [`build-and-test.md`](docs/design/reference/build-and-test.md); the `gates` skill says which to run. **Never run two Maven builds at once**: they share `target/` and `~/.m2`.

Built (#3): Java 25, from the JDK on the `PATH` (no toolchains, no `--enable-preview`); Maven 3.9 or later. The enforcer refuses anything older. Built (#40, #89): the build uses `com.soliscode:soliscode-parent:1.1.0` (with `soliscode-build-tools` and `soliscode-architecture`), `common-core` and `common-collection` 1.0.0 and `soliscode-test` 1.0.0, which Maven downloads from Maven Central (`build-and-test.md`, "Prerequisites").

```bash
mvn -B -Djacoco.check.skip=true -DskipTests install   # the install gate: enforcer, licences, Checkstyle, compile, Javadoc, ErrorProne and NullAway
scripts/verify.sh                                     # the full verify from clean (every test, the coverage checks), recorded for release.sh
mvn -B verify                                         # the same build, unrecorded
mvn -B install                                        # build, test and install quant-analytics
mvn -B -pl quant-analytics -Dtest='Class#method' test
scripts/install-git-hooks.sh                          # once per clone: the pre-commit and pre-push hooks
scripts/publish-javadoc.sh --check 0.2.N              # is the Javadoc publish ready (the repository's Pages settings); changes nothing
scripts/tests/test-release.sh                         # the tests of scripts/release/release.sh, after a change to it (no Maven)
```

Every test passes (#2). A failure is the branch's to fix or report. `-Dmaven.test.failure.ignore=true` is for looking at every module's result only, never for a gate. Built (#4): Checkstyle alone with `mvn -B -pl quant-analytics checkstyle:check@soliscode-checkstyle`, and Javadoc in the verify, which the install gate reaches too.

The git hooks (`scripts/git-hooks/`) compile the modules a commit changes, and refuse a push to `main` of a commit that skipped them (`--no-verify`). They start Maven, so don't commit while a background build runs.

Measure performance with `-Djacoco.skip=true`: the coverage agent slows the tests.

## Static-analysis gates

Checkstyle, Javadoc, ErrorProne, NullAway, the licence gate, the architecture rules and the coverage checks are **gates, not advisories**: a finding fails the task like a compile error, and "the tests pass" is no substitute. Since #40 every gate is soliscode-parent's, inherited: this project configures none of them (`build-and-test.md`, "Gates"), and a change to one is a task in soliscode-parent.

| Gate | State |
|------|-------|
| Checkstyle (soliscode-build-tools' `soliscode/checkstyle.xml`, severity error, main and test sources, at `validate`; test methods plain camelCase, soliscode/soliscode-parent#2; `CyclomaticComplexity` at most 15, `NPathComplexity` at most 500, `MethodLength` at most 200 lines, parent 0.1.9; `[CopyrightHeader]`, parent 0.1.13) | Built, #4; the parent's since #40; the complexity, length and header rules since #76 |
| Javadoc (`doclint` all, `failOnWarnings`, classic and Markdown `///` comments, main sources, at `verify`; on the class path for a module without `module-info.java`, even with an `Automatic-Module-Name`, parent 0.1.18) | Built, #4; the parent's since #40; the class-path mode since #87 |
| ErrorProne and NullAway (the parent's `error-prone` profile, each module's `.errorprone`, main sources, at `compile`; NullAway at ERROR, in JSpecify mode (generic type arguments and array contents, parent 0.1.19), ErrorProne's warnings fatal through `failOnWarning`; `InvalidBlockTag` off by the user's decision), JSpecify `@NullMarked` packages | Built, #5; the parent's since #40; JSpecify mode since #87 |
| JaCoCo `check` per module (`jacoco.minimum.coverage`, line coverage, and each method's missed complexity at most 3, parent 0.1.9, at `verify`), Maven enforcer (Java 25, Maven 3.9, dependency convergence, no duplicate classes, and since parent 0.1.19 upper-bound versions, no dynamic version and the banned artifacts, at `validate`) | Built, #3; the parent's since #40; the per-method rule since #76; the dependency rules since #87 |
| Architecture: the parent's eight ArchUnit rules (`soliscode-architecture`), among them `noPackageCycles`, on main classes, Surefire's `soliscode-architecture` execution at `prepare-package` (so `mvn test` does not run them, and `-DskipTests` skips them) | Built, parent 0.1.9; here #76, with #77 and #78, which broke the package cycles |
| Licences (every dependency names an OSI-approved licence, at `validate`; and no strong copyleft in the `compile`, `runtime` and `system` scopes, `soliscode-license-shipped`, parent 0.1.19) | Built, soliscode/soliscode-parent#3; here #40; the shipped check since #87 |

As each is built, the task that builds it marks it Built in every place that names its issue as Designed: `grep -rn '#<N>' CLAUDE.md AGENTS.md RELEASES.md docs .claude` lists them. Before calling Java work done, run every gate that is built and confirm zero new findings. ErrorProne findings print with an `errorprone.info` link and no `[WARNING]` prefix: count them with `grep -c 'errorprone.info' <log>`.

Never use the following without the user's approval in the current session (approval on another task doesn't carry over):
- `-Dcheckstyle.skip=true`, `-Dmaven.javadoc.skip=true`, `-Denforcer.skip=true`
- deactivating a gate's profile: `-P '!checkstyle-main'`, `'!checkstyle-test'`, `'!error-prone'`, `'!coverage'`, `'!license-main'` or `'!license-test'` (the gate guard cannot catch these)
- an ErrorProne option that turns a check off or demotes it (`-XepAllErrorsAsWarnings`, `-Xep:<Check>:WARN|OFF`)
- `-Dmaven.test.skip=true`; `-DskipTests`, `-Dmaven.test.skip.exec=true` or `-Djacoco.skip=true` in a full verify (`-DskipTests` is fine for the install gate)
- `-DforkCount=0`, a command-line `-DargLine`, `-Denforcer.rules`, `-Denforcer.skipRules` or `-Drules`
- `-DskipITs` in a merge's or a release's verify, or `-P '!soliscode-integration-test'` (parent 0.1.19)
- in a POM here: a gate plugin's version, dependency or setting, a property that narrows a gate, an execution with a gate's id, any configuration of the guard's own executions (`soliscode-guard*`), a plugin that writes under `target/license/`, a `<build><directory>` outside `target/`, a `system`-scope dependency, or a `dependencyManagement` entry that gives a dependency another brings a `provided` or `test` scope (parent 0.1.19)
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
| `quant-analytics` | Bonds and embedded options, interest-rate swaps, cash flows, yields, curves, lattice and term-structure models, quotes, solvers, schedules, calendars, day counts | `com.soliscode:common-core` and `common-collection` (soliscode-common; packages `com.soliscode.common.*`); `com.soliscode:soliscode-test` at test scope |

A task for `common-core`, `common-collection` or soliscode-test is filed in [soliscode/soliscode-common](https://github.com/soliscode/soliscode-common/issues) or [soliscode/soliscode-test](https://github.com/soliscode/soliscode-test/issues), on the user's ask, and reaches this project through a release there and a version change here.

## Design constraints

- **Calculations are parameterized, not specialized.** Given a bond's cash flows, option schedule and market convention, a calculation does not know what kind of bond it is or which convention it has: each part of the convention is a parameter of the one calculation. Never weaken the design to pass a test.
- **A module depends only on what `architecture.md` section 2 allows.** No main source set depends on soliscode-test.
- **Nothing depends on a path or project outside this repository** but the released SolisCode libraries: `com.soliscode` artifacts of soliscode-parent, soliscode-common and soliscode-test, at a released version from Maven Central, never a snapshot. Third-party dependencies come from Maven Central too. Their versions are soliscode-parent's, except one that only this project among the parent's children uses, which is a property in the root POM's `dependencyManagement` (Hipparchus; the user's decision, #30; `dependency-management.md`).
- **A financial convention cites its source** (an ISDA definition, a SIFMA recommendation, a statute), in the Javadoc of the type that implements it or in its test.
- **Expected figures in tests come from an independent source**, never from the code under test. A comparison of doubles states its tolerance.
- **Iterative methods are bounded** and define what happens when they don't converge.
- **Values are immutable**: instruments, curves, quotes, schedules and results. A mutable type says so. The process-wide registries in `market.Symbols` are the known exception (`architecture.md` section 1).
- **Invalid arguments are refused** with an exception naming the argument, never answered wrongly. `Preconditions`' checks take the argument's name after its value: `Preconditions.notNull(marketArg, "market")` (common-core 1.0.0, #89).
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
