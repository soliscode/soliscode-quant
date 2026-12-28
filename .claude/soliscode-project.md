---
github-repo: soliscode/soliscode-quant
---
# soliscode-quant: the project file for the soliscode plugin

The values and the parts of the shared skills and reviewers that are this project's own (soliscode-parent's docs/design/reference/claude-plugin.md, "The project file"). Added in #86, from what this project's own copies of the skills, the reviewers and the review standard said of it.

## Project

SolisCode Quant, a Java library for fixed-income analytics (`quant-analytics`), built on the SolisCode libraries soliscode-common and soliscode-test.

## Labels

- `module::quant-analytics`: the module a task touches. A task for `common-core`, `common-collection` or `soliscode-test` belongs in soliscode/soliscode-common or soliscode/soliscode-test, not here. `area::build` for the build and its gates, `area::ai-dev` for the agent instructions, skills and reviewers. These are the project's own.
- `fix` (a bug) and `quality` may be used too, and the status labels `workflow::planned`, `workflow::in-progress` and `workflow::blocked`.
- `quant::F-NNN`: the feature a task designs or builds, one label per row of the table in `docs/design/features/README.md`, which lists them (the user's decision, #23). These are the project's own, `quant::F-001` to `quant::F-008` today (pricing engine; instruments built from parts; curves and the zero-OAS fit; option models; portfolio analytics; market yield conventions; the OAS rate lattice; holiday calendars), and the README's table wins where this list falls behind it. `quant::F-008` did not come over from GitLab: it is made again on the user's word. A new feature's label is made in this repository (`docs/design/features/README.md`, "Labels").
- GitHub has no group labels: each label is this repository's own (#89). `gitlab-placeholder` marks an issue that only keeps the numbers aligned with GitLab's, from the move; put it on nothing else, and don't use GitHub's default labels (`bug`, `enhancement` and the rest). Put no label on an issue unless it is listed above, and don't create, rename or delete one without the user's ask, a new feature's apart.

## Other projects

soliscode-parent is the GitHub repository `soliscode/soliscode-parent`, soliscode-common `soliscode/soliscode-common`, soliscode-test `soliscode/soliscode-test`. A blocker there is written fully qualified (`**Blocked by:** soliscode/soliscode-parent#M`) and linked as a *blocked by* dependency on that issue (`soliscode:github-task`). Issues kept their GitLab numbers when the projects moved, so a reference to one means the issue it did.

## Decisions that are the user's

`CLAUDE.md`, "Tasks", has them in full:
- a new compile-scope dependency;
- a change to public API that breaks callers once 0.1.1 is released (before 0.1.1, public API may break where the task or its feature design calls for it, each break recorded in `RELEASES.md`), and a change of accessor style at any time (#23);
- removing or narrowing a capability, before 0.1.1 too: anything a caller could do or choose before (an option convention or exercise strategy, a schedule, day-count or compounding choice, a builder setting, a calculation path) that a change takes away, ignores or overrides. A design, a feature requirement or a reviewer's finding is not that decision;
- a version of 1.0 or later: every release is an alpha, `0.MINOR.N`, until the user says otherwise (#89), and so is a deploy to Maven Central, which nothing here makes yet;
- a gate rule that doesn't fit the code, and anything on `CLAUDE.md`'s approval list.

## Design

Read `docs/design/system/constitution.md` and `architecture.md` before writing code, `docs/design/reference/java-conventions.md`, `build-and-test.md` for a change to the build or the tests, and the feature's folder, `docs/design/features/NNN-*/`, if the task has one. Where the docs and the code disagree, the code says what exists; fix the doc in the task, or say why not. A task's design is written under `docs/design/` (a feature's `requirements.md` and `design.md`, or the system and reference documents), or on the issue for a small task.

## Implement

- For a bug, reproduce it first with a failing test, and keep the test.
- A market or calculation convention (a day count, a holiday rule, a yield formula) is checked against its published source, and cited in the code or its test. A test's expected figures come from an independent source, never from the code under test, and a comparison of doubles states its tolerance.
- Keep the docs that describe what changed in step, marking what is built and what is only designed.
- What a user of the library sees differently goes under `## Unreleased` in `RELEASES.md`.

## Review focus

**Read first:** `CLAUDE.md` (the gates, the modules, the design constraints and the conventions), the feature docs under `docs/design/features/` for what the change touches, and for a design `docs/design/system/constitution.md` and `architecture.md`.

**Also review against:** the feature's `requirements.md` and `design.md` under `docs/design/features/`, where it has them. Behaviour that contradicts a rule there is a finding, and so is a rule the change makes false without updating the document. For a calculation, work an example by hand or from the published source and compare it with what the code and its test say.

**What to look for:**
- **Numbers.** Precision lost (a `double` where an exact decimal is needed, subtraction of near-equal values, an accumulating sum), a comparison of doubles without a stated tolerance, overflow in `int` arithmetic on dates or counts, division by zero, NaN or infinity leaking out of a calculation.
- **Solvers and iteration.** A loop with no bound on its iterations, a tolerance that cannot be reached, no bracket check before bisection, and what is returned or thrown when it does not converge.
- **Conventions.** A day count, business-day adjustment, holiday rule, compounding or yield formula that differs from its published definition, or follows it without citing it. Edge cases: leap years and 29 February, end of month, a holiday on a weekend, the first and last periods of a schedule, short and long stubs, a settlement date on a payment date.
- **Contracts.** `equals` and `hashCode` that disagree; `compareTo` inconsistent with `equals`; a collection that breaks the `java.util` interface it implements (iterator removal, fail-fast iteration, views that should reflect the backing collection, `null` handling as documented); the contract tests from `soliscode-test` not run against a new implementation.
- **Mutability and sharing.** A value type that is not immutable, a mutable array or collection returned without a copy, state shared between threads without the documentation saying it is safe.
- **Failure and edge cases.** Invalid input accepted silently, or refused with an unhelpful message; an exception that loses its cause; empty and single-element inputs (a schedule of one period, a curve of one point), the boundaries of dates and ranges, and what the caller sees for each. Paths with no test.
- **Tests that cannot fail**, besides the standard's: a tolerance so wide that a wrong formula passes, or an expected figure for a calculation that does not say which independent source (a published example, a worked calculation, another library) it comes from.
- **The public API.** A change to a public type or method that breaks callers without being recorded in `RELEASES.md`, or a type made public that need not be.
- **Capabilities lost.** A change that removes or narrows something a caller could do or choose before, or takes it away by ignoring or overriding it, without the user's decision recorded on the issue or in `RELEASES.md` ("Decisions that are the user's" above). A bug fix should keep the choice; consolidated types are fine when every choice survives under the new names. Report it at least Major, and in a design review too.
- **The modules.** A dependency against the graph in `architecture.md` (for example a main source set depending on `soliscode-test`, or a dependency on a SolisCode library that is not a release on Maven Central); public API placed in the wrong package.
- **A design**: each part marked Built, Partly built or Designed, and a structural claim ("nothing else calls it", "every calendar") checked with the command that proves it; precision, tolerances and convergence stated where they matter, and the expected figures a test will use, with where they come from.

**Finding uses:** every use of a symbol is found with a text search across `quant-*/src`, main and test (`grep -rn '<Name>' quant-*/src`); the Java language server's answers are a lower bound (`CLAUDE.md`, "Java tooling").

**Commands a reviewer may run** (read-only): `git diff`, `git log`, `grep`, `gh issue view`, and a single targeted Maven test (`mvn -B -pl quant-analytics -Dtest=Class test`) to confirm a finding, only if no other build is running (`pgrep -f maven` shows none). No Maven build in a design review, and never `mvn install`.
