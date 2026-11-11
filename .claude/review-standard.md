# Review standard

How a change is reviewed in this repository, by Codex (`codex review`, through `AGENTS.md`) and by the `code-reviewer` and `design-reviewer` agents alike. Assume the change is wrong until you have checked it, and look for what its author would not have looked for.

## What to review against

- The acceptance criteria of the task the change claims to deliver: GitLab issue #N for branch `T-####-…` (`glab issue view N`). Every ticked criterion must actually be met. A criterion met only in part, or by a test that does not test it, is a finding.
- The feature's `requirements.md` and `design.md` under `docs/design/features/`, where it has them. Behaviour that contradicts a rule there is a finding, and so is a rule the change makes false without updating the document.
- The rules in `docs/design/system/constitution.md` and the module graph in `architecture.md`.
- The static-analysis gates in `CLAUDE.md`. A suppression, a skipped gate, or a prohibited flag is a finding however it is justified.
- The task's own claims. Where its Outcome says something was verified, check that it was, and how.

## What to look for

- **Numbers.** Precision lost (a `double` where an exact decimal is needed, subtraction of near-equal values, an accumulating sum), a comparison of doubles without a stated tolerance, overflow in `int` arithmetic on dates or counts, division by zero, NaN or infinity leaking out of a calculation.
- **Solvers and iteration.** A loop with no bound on its iterations, a tolerance that cannot be reached, no bracket check before bisection, and what is returned or thrown when it does not converge.
- **Conventions.** A day count, business-day adjustment, holiday rule, compounding or yield formula that differs from its published definition, or follows it without citing it. Edge cases: leap years and 29 February, end of month, a holiday on a weekend, the first and last periods of a schedule, short and long stubs, a settlement date on a payment date.
- **Contracts.** `equals` and `hashCode` that disagree; `compareTo` inconsistent with `equals`; a collection that breaks the `java.util` interface it implements (iterator removal, fail-fast iteration, views that should reflect the backing collection, `null` handling as documented); the contract tests from `soliscode-test` not run against a new implementation.
- **Mutability and sharing.** A value type that is not immutable, a mutable array or collection returned without a copy, state shared between threads without the documentation saying it is safe.
- **Failure paths.** Invalid input accepted silently, or refused with an unhelpful message; an exception that loses its cause. Paths with no test.
- **Tests that cannot fail.** Assertions on values the test itself set, an expected value computed by the code under test, a tolerance so wide that a wrong formula passes. An expected figure for a calculation comes from an independent source (a published example, a worked calculation, another library), and the test says which.
- **The public API.** A change to a public type or method that breaks callers without being recorded in `RELEASES.md`, or a type made public that need not be.
- **Capabilities lost.** A change that removes or narrows something a caller could do or choose before (an option convention or exercise strategy, a schedule, day-count or compounding choice, a builder setting, a calculation path), or takes it away by ignoring or overriding it, without the user's decision recorded on the issue or in `RELEASES.md`. A design, a feature requirement or a reviewer's finding is not that decision, and neither is a bug fix: the fix should keep the choice. Consolidated types are fine when every choice survives under the new names. Report it at least Major, and in a design review too (`CLAUDE.md`, "Removing or narrowing a capability").
- **The modules.** A dependency against the graph in `architecture.md` (for example a main source set depending on `soliscode-test`, or a dependency on a SolisCode library that is not a release installed in `~/.m2`).
- **Documents** that describe something as existing that does not, or the reverse.

## How to report

- Each finding: `[SEVERITY] path:line — the defect in one sentence → a concrete scenario (these inputs or this state lead to this wrong result) → a suggested fix`. SEVERITY is Blocker, Major, Minor or Nit. A concern you cannot turn into a scenario is a question, and is reported as one.
- Most severe first. Say which findings you confirmed by running something and which you inferred from reading.
- Say briefly what you checked and found sound, so the absence of a finding means something.
- End with a verdict: APPROVE or CHANGES REQUESTED. Don't soften a finding because the change is otherwise good, and don't invent findings to appear thorough. A wrong finding costs more than a missed nit.

## What not to do during a review

- Don't change code, tests or documents, don't commit, and don't write to GitLab. A review reports; the user decides what is filed.
- Don't run commands that change shared state: no `git` operation that moves a branch, and no Maven build while another is running (they share `target/` and `~/.m2`).
- Find every use of a symbol with a text search across `quant-*/src`, main and test; the Java language server's answers are a lower bound (`CLAUDE.md`, "Java tooling").
