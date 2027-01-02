# Constitution

What SolisCode Quant is, what it is for, and the rules every change keeps. Read it, with [architecture.md](architecture.md), before writing code.

## 1. How to read

Each part of the system documents is marked:
- **Built**: the code does it today.
- **Partly built**: some of it exists; the text says which part.
- **Designed**: intended, not yet in the code. The issue that builds it is named. For a feature (F-NNN), the issue named is its design task, which proposes the tasks that build it.

A rule or decision that no code builds (how public API may change, for example) names the task that recorded it.

When a document and the code disagree, the code says what exists. A change that finds a document wrong fixes the document in the same task, or says why not.

## 2. What the system is

Built (#40). A Java library, built with Maven, in one module:

| Module | What |
|--------|------|
| `quant-analytics` | Fixed-income analytics: bonds (US municipals among them) with embedded calls and puts, cash flows, yields and spreads, rate curves with interpolation and extrapolation, lattice and term-structure models, quotes, solvers, schedules, business-day adjustment, holiday calendars and day counts |

It is built on the other SolisCode libraries, each a project of its own: soliscode-common (`common-core`: argument checks, builders, mutable holders, object proxies; `common-collection`: sorted array lists, series keyed by date, typed maps, views) and, for its tests, soliscode-test (JUnit 6 contracts, breakable implementations, providers and assertions), with the shared build of soliscode-parent. Until #40 this project held those libraries as its modules `quant-core`, `quant-collection` and `quant-test` (the user's decision of 2026-11-05, #6; [architecture.md](architecture.md) section 1).

It is a library: there is no application, server or command line. It is an alpha (the user's decision, #89): its releases are `0.MINOR.N`, installed in the local Maven repository, any of them may change the public API, and none is 1.0 until the user decides the library is ready. [RELEASES.md](../../../RELEASES.md) has the version scheme.

## 3. Goals

The user set these goals in the design review of 2026-11-03 (#23). Each has a "strong means" criterion: a test or a measurement that shows the goal met. Section 9 gives each criterion's state; goal 3's is met (#100). The features that serve them are in section 4.2.

1. **Flexible, powerful calculation models for instrument analytics.**
   Strong means: one entry point, `analyze(instrument, quote, measures)`, answers every measure of F-001's `Measure` set for each instrument in scope (a bullet, a callable, a floating-rate note, an amortizing or sinking-fund bond, a swap) under each model behind the one model interface (discounting, Hull-White, BDT): with a value, or with the typed not-applicable error F-001 defines for that measure, instrument and model (vega under discounting, for example), never anything else. A model is changed without changing the instrument. Tested by analysing each of those instruments under each model through that call, and by a zero-volatility tree matching discounting to a stated tolerance. F-001 (#34), F-004 (#37).
2. **Efficient, optimised calculations.**
   Strong means: each benchmark meets the target its feature states, and the benchmark gate (#31, superseded by soliscode/soliscode-parent#21) keeps it there, failing a run slower than the baseline for its machine type by more than the stated margin. The benchmarks are: `yieldFromPrice` on a 30-year semiannual bullet; OAS from price on a 30-year callable, the tree's build and its walk measured apart; the curve fit; and a 1,000-bond portfolio on 1, 4 and 8 threads. The targets: F-001's primitive `double` path allocates nothing, and nor does a curve lookup (#33), each measured with `-prof gc` by a benchmark that F-001 adds to #31's set; the curve fit costs no more than F-003 states (#36); and the portfolio scales on 1, 4 and 8 threads as F-005 states (#38). A baseline alone meets nothing: it guards a target once met. F-001 (#34), #31.
3. **A framework for building models of more instrument types.**
   Strong means: the floating-rate note, the amortizing and sinking-fund bond and the interest-rate swap are each built using only the public extension points: each, and the worked example of a "how to add an instrument" guide, uses only the API the engine exports, shown by a check that fails when one of them reaches an engine package that is not exported. `module-info.java` alone is no such check, since code in the same module sees every package. The check is a test, `InstrumentsUseExportedApiTest`, that reads the compiled classes with the JDK's class-file API and fails on a reference to a package that is not exported, which needs no new module or library ([F-002 design](../features/002-instrument-composition/design.md) section 14; Built, #100). The worked example, a range accrual note, runs as a test (`AddingAnInstrumentTest`). F-002 (#35).
4. **Models that analyse instruments in portfolios in a uniform way.**
   Strong means: a portfolio's additive measures (PV, accrued, DV01, key-rate DV01, the cash-flow ladder) equal the sum of its positions', and its weighted measures (yield, duration, spread) their market-value-weighted average, to a stated tolerance, for bonds with and without options; a portfolio that mixes currencies is refused; and a portfolio's results are identical, bit for bit, whatever the number of threads, because positions are combined in portfolio order (F-005 gives the mechanism). F-005 (#38).
5. **Higher-level analytics, such as yield curves.**
   Strong means: a Treasury curve fitted by the library is within a stated tolerance of the Federal Reserve's published fitted curve (Gürkaynak, Sack and Wright) or Treasury's par yield curve; a SOFR curve reprices its inputs to a stated tolerance; key-rate durations sum to effective duration to a stated tolerance (the sum is exact only for a linear response, which a callable's is not); and the zero-OAS fit reports each input bond's leftover OAS. F-003 (#36).

## 4. Scope

### 4.1 Built
The module in section 2. Every test passes (#2): 9,672 tests on 2026-11-08, after #40. The project was imported on 2026-11-03 with four modules; #40 moved three of them to soliscode-common and soliscode-test.

Built by #3: Java 25, the enforcer, the coverage checks, the version scheme with local releases (`scripts/release/release.sh`), and the git hooks. Built by #4: Checkstyle and Javadoc as gates. Built by #5: ErrorProne and NullAway, with JSpecify nullness. Since #40 the gates and the versions are soliscode-parent's, which also adds a licence gate.

### 4.2 Designed
The features, each designed in its task (the folders and labels in [features/README.md](../features/README.md)):

| Feature | What | Goals | Task | State |
|---------|------|-------|------|-------|
| F-001 | The pricing engine: one model interface, a pricing context, one entry point, the measures, the risk policy ([features/001-pricing-engine](../features/001-pricing-engine/requirements.md)) | 1, 2, 3, 4 | #34 | Partly built (#69, #70) |
| F-002 | Instruments built from parts: terms, legs, features, one cash-flow generator, and the catalogue of each market's bonds and swaps ([features/002-instrument-composition](../features/002-instrument-composition/requirements.md)) | 3, 4 | #35 | Partly built: two fixes to the code it builds on (#91), what the engine and the markets gain for it (#92), the terms and the cash-flow generator for fixed, zero-coupon and interest-at-maturity legs (#93), the one bond class made from them, with the types of the US markets (#94), floating-rate notes (#95), amortizing and sinking-fund bonds (#96), perpetual and fixed-to-float bonds (#97), inflation-linked bonds (#98), interest-rate swaps (#99), and the check of goal 3 with the guide to adding an instrument (#100) |
| F-003 | Curves and the zero-OAS fit | 1, 2, 5 | #36 | Designed |
| F-004 | Option models: Hull-White trinomial and a corrected BDT | 1, 2 | #37 | Designed |
| F-005 | Portfolio analytics | 4 | #38 | Designed |
| F-006 | Market yield conventions: each US market's convention as the parameters of the one price↔yield calculation, bill yields, the lower of call and maturity | Section 6 | #43 (first built in #29) | Built (#43) |
| F-007 | The OAS rate lattice: a BDT tree calibrated by state prices, rooted at settlement, and the OAS walk with the present value's exercise rules | 1, section 6 | #24 | Built (#24) |
| F-008 | The holiday calendars of the major financial centres, and the years each covers | Section 4.2, section 6 | #62 | Built (#63 to #66, #101) |

The instruments added to the scope (the user's decision, #23): floating-rate notes, amortizing and sinking-fund bonds, and interest-rate swaps, each built on F-002's parts (#35), and with them inflation-linked, perpetual and fixed-to-float bonds. One bond made from terms has taken the place of the earlier bond classes (Built, #94; the user's decision, 2026-12-28, #35). F-003's curve instruments (deposits, FRAs, futures, OIS and swaps) are in scope as inputs to a curve (#36).

Built in a task of its own: price↔yield to each market's convention (F-006, #43, section 6; #29 built an earlier version, a second calculation engine, which #43 replaced). Built in a task of its own: Hipparchus in place of Commons Math 3 (#30). Designed in a task of its own: the benchmark module and gate (#31, superseded by soliscode/soliscode-parent#21; a quant task follows its release, soliscode/soliscode-parent#24).

The markets (the user's decision, 2026-11-16, #61, which lifts the USD-only rule of #23): instruments in every major market and currency are in scope, not only the US and USD. Every cash flow, position and result carries its currency ([architecture.md](architecture.md) section 6). Built in #61: the day counts those markets use. Built: the holiday calendars of the major financial centres (F-008, #62): the years covered and the shared rules (#63), the calendars of Europe (#64), of Asia-Pacific (#65), of the Americas and Africa (#66), and of Europe's other bond markets and of Israel (#101).

### 4.3 Not goals
- Instruments other than bonds (with or without embedded options, fixed or floating, bullet, amortizing or with a sinking fund), interest-rate swaps, and F-003's curve instruments as curve inputs, until a task asks for them.
- For now (the user's decision, #23): mortgage-backed securities, and Monte Carlo models.
- A service, a user interface, or market-data feeds.
- Bit-for-bit agreement with any one vendor's analytics. The reference is the published convention.

## 5. Constraints

- Java 25 and Maven 3.9 or later (Built, #3; the enforcer refuses older).
- Third-party dependencies come from Maven Central only. Nothing depends on a path outside this repository, or on another local project but the released SolisCode libraries: `com.soliscode` artifacts of soliscode-parent (with soliscode-build-tools), soliscode-common and soliscode-test, at a released version from Maven Central (since #89; installed in `~/.m2` until then), never a snapshot (#40). A change this project needs in one of them is made there, in a task of that project, and released; then this project moves to the release.
- A module may depend only on what [architecture.md](architecture.md) section 2 allows.

## 6. Quality requirements

The user's two requirements (#23). The first is built (F-006, #43); the second is not met today, and the tasks named build it.

- **Price↔yield follows market convention.** Price from yield and yield from price match each market's convention, tested against the worked examples its source publishes, each example cited; where a source publishes none (MSRB Rule G-33, and SSCM's formulas as G-33 states them), against its formula worked step by step in the test, outside the code, with no market data in the tests (the user's decisions, #29). Excel's functions are not a source, and the figures of #29's tests are not authoritative (the user's decision D-9, #43):
  - US Treasury notes and bonds: the secondary market's street convention, of J. Mayle, *Standard Securities Calculation Methods: Fixed Income Securities Formulas for Price, Yield and Accrued Interest* (SSCM), Volume 1, 3rd edition, Securities Industry Association (now SIFMA), 1993: its periodic formula as MSRB Rule G-33(b) states it, and its rules for odd coupon periods as the user gave them (#43), the book not being to hand; actual days, by 31 CFR Part 356, Appendix B. The auction formulas of Appendix B Section II are not carried (the user's decision D-10, #43);
  - US Treasury bills: the Treasury's formulas, 31 CFR Part 356, Appendix B, for the bank-discount rate and the investment rate (bond-equivalent yield), including bills of more than 182 days; the money-market yield on the actual/360 simple-interest basis Appendix B Section I.C names;
  - US corporates and agencies: SSCM, with the 30/360 of FINRA Rule 11620(b) (with TBMA SF E.1's end-of-February rule for end-of-month bonds); yield to call and to worst come from the bond's options and option convention, not from the market's convention;
  - US municipals: the formulas of MSRB Rule G-33, with price and yield to the lower of the call and maturity dates as MSRB Rule G-15(a) requires.

  Each market's convention is a value of parameters (`market.MarketConvention`), which the library's one cash-flow calculation, and the zero-coupon calculation, take; no calculation knows what kind of bond or market it has. A bond type or market added later supports its own market's convention through those parameters, tested against that market's source. Built: F-006 ([features/006-market-yield-conventions](../features/006-market-yield-conventions/requirements.md)), #43, on the day counts and schedules of #26 and #27; #29 built an earlier version with a second calculation engine, which #43 removed.
- **Bonds with embedded options get every analytic.** Every measure works for a bond with embedded options, curve building included: the curve is fitted by weighted least squares on OAS across all its input bonds, callables among them, and each bond's leftover OAS is reported. The analytics named for a method (`presentValueFromOAS` and its siblings) pass a bond's options, and the OAS prices them on the rate lattice (F-007, Built, #24), and the generic entry points (`presentValue` and the quote analytics) take that path for a bond with options whose exercise depends on rates (#52, #59). Designed: F-001 (#34), whose engine replaces those methods with one entry point and keeps a facade on the bond ([features/001-pricing-engine](../features/001-pricing-engine/requirements.md), D-1, D-8), F-003 (#36), F-004 (#37).

The rules every change keeps:

- **Conventions cited.** Each day count, business-day convention, holiday rule, compounding and yield formula names its source (an ISDA definition, a SIFMA recommendation, a statute or rule) in its Javadoc or test.
- **Precision stated.** A calculation's tests state their tolerance and why. A comparison of doubles always has one.
- **Solvers bounded.** Every iterative method has a bound on its iterations and a defined outcome when it does not converge.
- **Values immutable.** Instruments, curves, quotes, schedules and results are immutable once built, and safe to share between threads. A type that is not says so in its Javadoc. The process-wide registries in `market.Symbols` ([architecture.md](architecture.md) section 1) are a known exception.
- **Invalid input refused.** A public method refuses invalid arguments with an exception that names the argument, and does not return a wrong answer. `Objects.requireNonNull(x, "x")` names it. So does `Preconditions` since common-core 1.0.0 (#89), whose checks take the name after the value: `Preconditions.notNegative(n, "n")` says "n must be 0 or more: -1".
- **Analytics shown against an independent source.** A calculation gives the result its published convention defines, to a stated precision, and its tests show it against figures from an independent source.
- **Collection contracts kept.** Every collection keeps the contract of the `java.util` interface it implements, shown by the contract tests of soliscode-test.
- **Public API recorded.** Before the first release, 0.1.1, public API may be broken freely by a task or feature design that calls for the break (the user's decision, #23); after it, a break is the user's decision. Removing or narrowing a capability, a choice a caller had, is the user's decision before 0.1.1 too (the user's decision, 2026-11-09, #44). Either way each break is recorded in `RELEASES.md` ([java-conventions.md](../reference/java-conventions.md), "Public API").
- **Tests.** Every public behaviour has a test. A bug fix comes with a test that failed before it.

## 7. Static-analysis gates

Gates fail the build like a compile error; "the tests pass" is no substitute. `CLAUDE.md`, "Static-analysis gates", lists them with their state (Built or Designed) and the flags never to use. Since #40 every gate is soliscode-parent's, inherited ([build-and-test.md](../reference/build-and-test.md), "Gates"). In short:
- **Checkstyle**, on main and test sources: Built (#4).
- **Javadoc** with `doclint` all, failing on warnings: Built (#4).
- **ErrorProne and NullAway** in every module, with JSpecify nullness: Built (#5).
- **JaCoCo coverage checks**, one minimum per module: Built (#3).
- **Maven enforcer**: Built (#3).
- **Licences**: every dependency names an OSI-approved licence: Built (soliscode/soliscode-parent#3; here #40).

## 8. Anti-patterns

- A suppression, a skipped gate, or a weakened rule to make a build pass.
- A test whose expected value is computed by the code under test.
- A `double` compared with `==`, or with a tolerance chosen to make the test pass.
- A convention implemented from memory, without its source.
- A public mutable field, or a getter that returns a mutable internal array or collection.
- A to-do list in a document: work is tracked as GitHub issues (`CLAUDE.md`, "Tasks").
- Describing what is designed as if it were built.

## 9. Success criteria

| Criterion | State |
|-----------|-------|
| Every test passes | Yes (#2) |
| Every gate in section 7 runs and passes in every module | Yes: the coverage checks and the enforcer (#3), Checkstyle and Javadoc (#4), ErrorProne and NullAway (#5), all soliscode-parent's since #40, with its licence gate |
| A first release, `0.1.1`, installed from a tag | Yes: 0.1.1 and 0.1.2, 2026-11-22 |
| Goal 1: one entry point answers every measure, with a value or the typed not-applicable error, for each instrument in scope under each model; a zero-volatility tree matches discounting | Not yet: designed in F-001 (#34) and F-004 (#37) |
| Goal 2: every benchmark meets its feature's target (no allocation on the primitive path or a curve lookup, F-003's fit cost, F-005's scaling), and the benchmark gate passes | Not yet: the gate is #31 (superseded by soliscode/soliscode-parent#21), the targets F-001 (#34), #33, F-003 (#36) and F-005 (#38). A curve lookup allocates nothing by test since #33 (`DiscreteCurveTest`); the `-prof gc` benchmark is still to come |
| Goal 3: the FRN, the amortizing and sinking-fund bond, the swap and a worked example use only the engine's exported API, shown by a check that can fail, the example running as a test | Yes (#100): `InstrumentsUseExportedApiTest`, with cases that it must report, and `AddingAnInstrumentTest`, the range accrual note of the [guide](../../user-guide/how-to/adding-an-instrument.md) (F-002 design, sections 14 and 15) |
| Goal 4: portfolio figures equal the sum or weighted average of the positions', mixed currencies refused, results identical whatever the thread count | Not yet: designed in F-005 (#38) |
| Goal 5: a fitted Treasury curve within tolerance of a published curve, a SOFR curve that reprices its inputs and key-rate durations that sum to effective duration, each to a stated tolerance, leftover OAS reported | Not yet: designed in F-003 (#36) |
| Section 6: price↔yield matches each market's published worked examples | Built: F-006, #43 (Appendix B's worked examples to the places printed; each other rule against its formula worked step by step) |
| Section 6: every analytic works for bonds with embedded options | Not yet: the OAS through the lattice is built (F-007, #24), and `Bond`'s generic analytics take it for a bond with options whose exercise depends on rates (#52, #59); then F-001, F-003 and F-004 |
