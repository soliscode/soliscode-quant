# Architecture

The modules, what each holds, and what each may depend on. Read [constitution.md](constitution.md) first for the goals and the rules.

## 1. Overview

Built. Four Maven modules under one parent POM (`com.soliscode:quant`). The libraries start no threads; a caller builds values (instruments, curves, schedules) and calls methods on them.

The libraries hold almost no global state. The exceptions, in `quant-analytics`'s `market` package:
- `Symbols` keeps two process-wide registries (`static final ConcurrentHashMap`), keyed by `Market`: the symbol of each market's discount curve and of its volatility. Each entry is set once: a second `setDiscountCurveSymbol` for the same market throws `UnsupportedOperationException`. They are filled lazily and emptied only by `clearDefaultSymbols`. Two markets with the same key, or two tests, share them.
- `BondMarket` and `CustomBondMarket` number anonymous markets from static `AtomicInteger` counters.

## 2. Modules and their dependencies

Built. The graph as the POMs declare it today:

```mermaid
graph LR
  core[quant-core]
  coll[quant-collection]
  ana[quant-analytics]
  test[quant-test]
  coll --> core
  ana --> core
  ana --> coll
  core -. test scope .-> test
  coll -. test scope .-> test
  ana -. test scope .-> test
```

| Module | Depends on (compile) | Test scope | Outside libraries |
|--------|----------------------|------------|-------------------|
| `quant-test` | nothing in this project | | JUnit 6 (Jupiter API, params and engine, Platform commons) and OpenTest4J (compile scope: it is a test library), JSpecify |
| `quant-core` | nothing in this project | `quant-test`, JUnit, AssertJ | Apache Commons Lang, JSpecify |
| `quant-collection` | `quant-core` | `quant-test`, JUnit, AssertJ | JSpecify |
| `quant-analytics` | `quant-core`, `quant-collection` | `quant-test`, JUnit, AssertJ | Apache Commons Lang and Math, StreamEx, JSpecify |

The rules:
- `quant-core` depends on no other module.
- `quant-test` depends on no other module, so that any module can test with it.
- A main source set never depends on `quant-test`; only test scope may.
- `quant-analytics` is the only module that may hold financial logic.

Versions of the outside libraries are in [dependency-management.md](../reference/dependency-management.md). JSpecify replaced the JetBrains annotations in #5.

Designed, the changes to come:
- **Hipparchus** replaces Apache Commons Math 3 in `quant-analytics`, and Commons Lang and StreamEx go, replaced with the JDK (#30). Public signatures that carry Commons Math types (`DerivativeStructure`, `UnivariateDifferentiableFunction`) change to Hipparchus's.
- **`quant-benchmarks`**, a module of JMH benchmarks that depends on `quant-analytics` and is never deployed or released (#31; [build-and-test.md](../reference/build-and-test.md), "Benchmarks").
- **`module-info.java`** in each module, exporting only its API (the user's decision, #23). It is added as each area is redesigned: `quant-analytics`'s exports are specified by the feature designs F-001 to F-005 (#34–#38). `quant-core`, `quant-collection` and `quant-test` get theirs when a task redesigns them; none is filed yet. Until a module has one, it is on the class path, with every package open to its users.
- **`quant-collection`** is kept, with its bugs fixed (#7, #12–#17, #22), and moves to a project of its own in a later version (the user's decision, #23). The move waits for a task the user files.

## 3. Packages

Built. Every package is under `com.soliscode.quant`.

| Module | Packages |
|--------|----------|
| `quant-core` | `core` (the root package's documentation), `core.builder`, `core.mutable`, `core.proxy`, `core.util` |
| `quant-collection` | `collection`, and under it `array`, `list`, `map`, `proxy`, `series`, `set`, `view` with `view.adapter`, `.filter`, `.locked`, `.mapping`, `.nulls`, `.reversed`, `.sync`, `.unmodifiable` |
| `quant-test` | `test`, and under it `assertions` (`.actions`, `.collection`), `breakable`, `contract` (`.collection`, `.iterable`, `.list`, `.numeric`, `.object`, `.sequenced`, `.support`), `interfaces`, `provider`, `util` |
| `quant-analytics` | the root `com.soliscode.quant`, and `calc`, `cashflows`, `instrument` (`.spec`, `.spec.us`, `.spec.us.municipal`, `.us`, `.us.municipal`), `market` (`.quote`, `.us`), `math` (`.algebra`, `.solver`), `model` (`.curve`, `.curve.interpolate`, `.lattice`, `.termstructure`), `option` (`.style`), `rate`, `schedule`, `time` (`.adjust`, `.calendar`, `.calendar.us`, `.calendar.western`, `.daycount`) |

Packages that are odd today:
- `quant-analytics` has tests in `com.soliscode.quant.math.interpolate` with no main package of that name. The interpolators are in `model.curve.interpolate`.
- `quant-test` has test-only packages with no main package: `test.collection`, `test.numeric`, `test.object`.
- `quant-analytics`'s root package `com.soliscode.quant` is the parent of every other module's packages.

## 4. Threading

Built. The libraries start no threads. Immutable values (constitution section 6) may be shared, except where they reach the global state in section 1. The `collection.view.sync` and `collection.view.locked` views are the only types made for use from several threads, with the synchronized wrappers `collection.view.Views` makes through `Collections.synchronizedCollection` and `synchronizedList`. Since #26, `AbstractCalendar`'s holiday index (`time.calendar.AbstractCalendar.holidayIndex`) is a `ConcurrentHashMap` from a year to that year's observed holiday dates, each year built on first use and in full before it is published (`computeIfAbsent`), so another thread never sees a year half filled. Apart from `market.Symbols`' registries (section 1), no other main code synchronizes, locks or uses a concurrent collection, and none uses `volatile`.

Designed: the trees of F-004 are cached per curve, volatility and time grid, and shared between threads (#37); the portfolio runs of F-005 are parallel, with results identical whatever the thread count (#38). F-005 says whether the library runs them on threads of its own or on an executor the caller gives, and section 1 changes with it.

## 5. Build

Partly built. The root POM holds the build: every version, Java 25, the enforcer, the coverage checks and the `${revision}` version (#3), the Checkstyle and Javadoc gates (#4), and ErrorProne and NullAway (#5); [build-and-test.md](../reference/build-and-test.md) says what runs today and what is to come.

## 6. The design ahead

Designed. The decisions the user made in the design review of 2026-11-03 (#23), which the feature designs F-001 to F-005 build on. Each feature's folder ([features/README.md](../features/README.md)) holds the detail; until its design is approved, what follows is the decision, not the design.

| Area | Decision | Where it is designed |
|------|----------|----------------------|
| Pricing engine | One model interface (`ValuationModel`), a pricing context that holds the scenario, the option convention, solver settings and caches, and one entry point, `analyze(instrument, quote, measures)`, over a sealed set of measures with one meaning each | F-001, #34 |
| Risk | Automatic differentiation for sensitivities to the solved variable (yield, spread, OAS). Bump and revalue, with the tree recalibrated, for curve and volatility measures (effective duration and convexity, key rates, vega), with bumps that are stated and configurable | F-001, #34 |
| Instruments | Built from parts: terms, legs (fixed, floating, principal) and features (embedded options, sinking funds), with one cash-flow generator. Floating-rate notes, amortizing and sinking-fund bonds and interest-rate swaps are added; mortgage-backed securities are out for now | F-002, #35 |
| Currency | USD only, but every cash flow, position and result carries a currency | Cash flows F-002 (#35), results F-001 (#34), positions F-005 (#38) |
| Curve shapes | Knots with a choice of interpolation (monotone convex by default), and Nelson-Siegel-Svensson, behind one curve interface | F-003, #36 |
| Curve fit | Weighted least squares on OAS across every input bond, callables included, priced on the F-004 model, reporting each bond's leftover OAS | F-003, #36 |
| Option models | Hull-White on a trinomial tree (the default) and a corrected BDT tree, both behind one model interface. No Monte Carlo for now | F-004, #37 |
| Volatility | A volatility term structure (short-rate volatility, and mean reversion for Hull-White) now; calibration to swaptions or caps later, through a seam F-004 leaves for it | F-004, #37 |
| Portfolios | Positions and portfolios, one currency per portfolio, and a portfolio that mixes currencies is refused | F-005, #38 |

The library-wide decisions of the same review are recorded where they apply: Hipparchus, `module-info.java` and `quant-collection` in section 2 and in [dependency-management.md](../reference/dependency-management.md); the benchmark gate in [build-and-test.md](../reference/build-and-test.md); the public API rule in [java-conventions.md](../reference/java-conventions.md), "Public API".
