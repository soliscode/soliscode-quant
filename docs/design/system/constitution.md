# Constitution

What SolisCode Quant is, what it is for, and the rules every change keeps. Read it, with [architecture.md](architecture.md), before writing code.

## 1. How to read

Each part of the system documents is marked:
- **Built**: the code does it today.
- **Partly built**: some of it exists; the text says which part.
- **Designed**: intended, not yet in the code. The issue that builds it is named.

When a document and the code disagree, the code says what exists. A change that finds a document wrong fixes the document in the same task, or says why not.

## 2. What the system is

Built. A set of Java libraries, built with Maven, in four modules:

| Module | What |
|--------|------|
| `quant-core` | Small utilities every other module uses: argument checks (`Preconditions`), builders, mutable holders, object proxies |
| `quant-collection` | Collections that complement `java.util`: sorted array lists, series keyed by date, identity sets, typed and bidirectional maps, multimaps, and views (filtered, mapped, reversed, synchronized, unmodifiable, null-refusing) |
| `quant-test` | A JUnit 6 contract-testing library: reusable contracts for `Collection`, `List`, `Iterable`, `Object` and numeric types, implementations that fail on purpose ("breakable"), argument providers and assertions |
| `quant-analytics` | Fixed-income analytics: bonds (US municipals among them) with embedded calls and puts, cash flows, yields and spreads, rate curves with interpolation and extrapolation, lattice and term-structure models, quotes, solvers, schedules, business-day adjustment, holiday calendars and day counts |

It is a library: there is no application, server or command line. It is not released yet. [RELEASES.md](../../../RELEASES.md) has the version scheme.

## 3. Goals

1. **Correct analytics.** A calculation gives the result its published convention defines, to a stated precision, and its tests show it against figures from an independent source.
2. **Collections you can trust.** Every collection keeps the contract of the `java.util` interface it implements, shown by the contract tests in `quant-test`.
3. **A library others can depend on.** A small, documented public API; released versions that don't change; breaking changes recorded in `RELEASES.md`.
4. **Code held to strict gates.** Checkstyle, Javadoc, ErrorProne, NullAway and coverage checks fail the build, not warn (section 7).

## 4. Scope

### 4.1 Built
The four modules in section 2, as imported on 2026-11-03. Every test passes (#2): 5,172 tests on 2026-11-03, after #5.

### 4.2 Designed
Nothing at present.

Built by #3: Java 25, the enforcer, the coverage checks, the version scheme with local releases (`scripts/release/release.sh`), and the git hooks. Built by #4: Checkstyle and Javadoc as gates. Built by #5: ErrorProne and NullAway, with JSpecify nullness.

### 4.3 Not goals
- Pricing for instruments other than those modelled in `quant-analytics` today, until a task asks for it.
- A service, a user interface, or market-data feeds.
- Bit-for-bit agreement with any one vendor's analytics. The reference is the published convention.

## 5. Constraints

- Java 25 and Maven 3.9 or later (Built, #3; the enforcer refuses older).
- Dependencies come from Maven Central only. Nothing depends on a path outside this repository or on another local project.
- A module may depend only on the modules [architecture.md](architecture.md) section 2 allows.

## 6. Quality requirements

- **Conventions cited.** Each day count, business-day convention, holiday rule, compounding and yield formula names its source (an ISDA definition, a SIFMA recommendation, a statute or rule) in its Javadoc or test.
- **Precision stated.** A calculation's tests state their tolerance and why. A comparison of doubles always has one.
- **Solvers bounded.** Every iterative method has a bound on its iterations and a defined outcome when it does not converge.
- **Values immutable.** Instruments, curves, quotes, schedules and results are immutable once built, and safe to share between threads. A type that is not says so in its Javadoc. The process-wide registries in `market.Symbols` ([architecture.md](architecture.md) section 1) are a known exception.
- **Invalid input refused.** A public method refuses invalid arguments with an exception that names the argument, and does not return a wrong answer. `Objects.requireNonNull(x, "x")` names it. `Preconditions` does not yet: its messages say "value: -1 cannot be negative". Until it takes a name, give the check an explicit message.
- **Tests.** Every public behaviour has a test. A bug fix comes with a test that failed before it.

## 7. Static-analysis gates

Gates fail the build like a compile error; "the tests pass" is no substitute. `CLAUDE.md`, "Static-analysis gates", lists them with their state (Built or Designed) and the flags never to use. In short:
- **Checkstyle**, on main and test sources: Built (#4).
- **Javadoc** with `doclint` all, failing on warnings: Built (#4).
- **ErrorProne and NullAway** in every module, with JSpecify nullness: Built (#5).
- **JaCoCo coverage checks**, one minimum per module: Built (#3).
- **Maven enforcer**: Built (#3).

## 8. Anti-patterns

- A suppression, a skipped gate, or a weakened rule to make a build pass.
- A test whose expected value is computed by the code under test.
- A `double` compared with `==`, or with a tolerance chosen to make the test pass.
- A convention implemented from memory, without its source.
- A public mutable field, or a getter that returns a mutable internal array or collection.
- A to-do list in a document: work is tracked as GitLab issues (`CLAUDE.md`, "Tasks").
- Describing what is designed as if it were built.

## 9. Success criteria

| Criterion | State |
|-----------|-------|
| Every test passes | Yes (#2) |
| Every gate in section 7 runs and passes in every module | Yes: the coverage checks and the enforcer (#3), Checkstyle and Javadoc (#4), ErrorProne and NullAway (#5) |
| A first release, `0.1.1`, installed from a tag | Not yet |
