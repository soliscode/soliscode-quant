# Architecture

The modules, what each holds, and what each may depend on. Read [constitution.md](constitution.md) first for the goals and the rules.

## 1. Overview

Built (#40). One Maven module, `quant-analytics`, under the root POM `com.soliscode:soliscode-quant`, whose parent is the shared `com.soliscode:soliscode-parent`. It is built on two other SolisCode projects, each with its own repository and releases: soliscode-common (`common-core`, `common-collection`) and soliscode-test. Until #40 this project held them as the modules `quant-core`, `quant-collection` and `quant-test` (the user's decision of 2026-11-05, #6). The library starts no threads; a caller builds values (instruments, curves, schedules) and calls methods on them.

The library holds almost no global state. The exceptions, in the `market` package:
- `Symbols` keeps two process-wide registries (`static final ConcurrentHashMap`), keyed by `Market`: the symbol of each market's discount curve and of its volatility. Each entry is set once: a second `setDiscountCurveSymbol` for the same market throws `UnsupportedOperationException`. They are filled lazily and emptied only by `clearDefaultSymbols`. Two markets with the same key, or two tests, share them.
- `BondMarket` and `CustomBondMarket` number anonymous markets from static `AtomicInteger` counters.

## 2. Modules and their dependencies

Built (#40). The graph as the POMs declare it today:

```mermaid
graph LR
  parent[soliscode-parent 0.1.8]
  root[soliscode-quant]
  ana[quant-analytics]
  core[common-core 0.1.3]
  coll[common-collection 0.1.3]
  test[soliscode-test 0.1.3]
  parent -. parent POM .-> root
  root -. parent POM .-> ana
  coll --> core
  ana --> core
  ana --> coll
  ana -. test scope .-> test
```

| Module or library | Where | Depends on (compile) | Test scope | Outside libraries |
|-------------------|-------|----------------------|------------|-------------------|
| `quant-analytics` | this project | `common-core`, `common-collection` | soliscode-test, JUnit, AssertJ | Hipparchus (`hipparchus-core`; Apache Commons Math 3, Commons Lang and StreamEx until #30), JSpecify |
| `common-core` | soliscode-common, released in `~/.m2` | nothing in the SolisCode libraries | | JSpecify (Apache Commons Lang until its 0.1.3) |
| `common-collection` | soliscode-common, released in `~/.m2` | `common-core` | | JSpecify |
| `soliscode-test` | soliscode-test, released in `~/.m2` | nothing in the SolisCode libraries | | JUnit 6 at compile scope (it is a test library), JSpecify |

The rules:
- `quant-analytics` depends on the SolisCode libraries only at their released versions in `~/.m2`, never on a snapshot or a path outside this repository (constitution section 5). The versions are root-POM properties ([dependency-management.md](../reference/dependency-management.md)).
- A main source set never depends on soliscode-test; only test scope may.
- `quant-analytics` is the only module that may hold financial logic. A change it needs in soliscode-common, soliscode-test or soliscode-parent is made in that project (a task there, a release), and then this project moves to the release.

Versions of the outside libraries are in [dependency-management.md](../reference/dependency-management.md). JSpecify replaced the JetBrains annotations in #5.

Built (#30): **Hipparchus** replaced Apache Commons Math 3 in `quant-analytics`, and Commons Lang and StreamEx went from it, replaced with the JDK. The public signatures that carried Commons Math types (`DerivativeStructure`, `UnivariateDifferentiableFunction`) carry Hipparchus's.

Designed, the changes to come:
- **`quant-benchmarks`**, a module of JMH benchmarks that depends on `quant-analytics` and is never deployed or released (#31; [build-and-test.md](../reference/build-and-test.md), "Benchmarks").
- **`module-info.java`** in `quant-analytics`, exporting only its API (the user's decision, #23). Its exports are specified by the feature designs F-001 to F-005 (#34–#38): F-001 sets the first list of exported packages, without `calc`, `math`, `math.algebra` or the engine's internal package, enforced by a test until `module-info.java` can be written: common-core, common-collection and Hipparchus have no module names yet (the user's decisions D-1, D-5 and D-7, #34; [F-001 design](../features/001-pricing-engine/design.md) section 13). The others narrow it. Until then, it is on the class path, with every package open to its users.

## 3. Packages

Built. Every package of `quant-analytics` is under `com.soliscode.quant`: the root `com.soliscode.quant`, and `calc`, `cashflows`, `instrument` (`.spec`, `.spec.us`, `.spec.us.municipal`, `.us`, `.us.municipal`), `market` (`.quote`, `.us`), `math` (`.algebra`, `.solver`), `model` (`.curve`, `.curve.interpolate`, `.lattice`, `.termstructure`), `option` (`.style`), `rate`, `schedule`, `time` (`.adjust`, `.calendar`, `.calendar.africa`, `.calendar.americas`, `.calendar.asiapacific`, `.calendar.europe`, `.calendar.us`, `.calendar.western`, `.daycount`, `.series`). Built (#64): `time.calendar.europe`, the calendars of the European financial centres. Built (#65): `time.calendar.asiapacific`, those of Asia-Pacific. Built (#66): `time.calendar.americas`, those of Toronto, Montreal, Mexico City, São Paulo and Brazil, and `time.calendar.africa`, Johannesburg's; the NYSE's is in `time.calendar.us`.

Built (#33): `time.series` holds the library's own immutable time series, `DoubleDateSeries` (sorted epoch days and a `double[]`) and `DateSeries<T>` (the same days and an object array), which the rate and factor paths and the term structures in `model` hold. They are in this module, not in common-collection (the user's decision, #33): common-collection's `Series` is mutable and its lookups allocate, and `quant-analytics` no longer uses it. It still uses common-collection's `TypedHashMap` and `TypedKey` (the scenarios and `market.Symbol`), `Views`, `ArrayOps`, `MappedListCursor` and `Compare` ([dependency-management.md](../reference/dependency-management.md)). The curves in `model.curve` hold their points as `double[]` arrays and are immutable.

Each bond market in `market` holds its price, yield and accrued-interest convention as a `MarketConvention`, an immutable value of parameters (the discount time, the coupon period's length, the short-first-period rule, the month-end day count, the final-period compounding, the accrual, the date a cash flow is discounted to, the days of notice after trade, the interest-at-maturity basis and accrual compounding, the zero-coupon convention and the yield solver), which its bonds take when they are built (F-006, #43). The calculations in `calc` take those parameters and do not know which market or kind of bond they serve. `calc.convention`, the second calculation engine #29 built, was removed by #43.

The libraries it uses are in their own packages: soliscode-common's in `com.soliscode.common.core.*` and `com.soliscode.common.collection.*` (`com.soliscode.quant.core.*` and `.collection.*` until #40), soliscode-test's in `com.soliscode.test.*`.

Designed (F-001, #34): the engine's packages `pricing`, `pricing.model` and `pricing.internal`; `CurveBootstrapCalculations` moves from `calc` to `model.curve`, and the solvers to `math` (Built, #69: `NewtonRaphsonWithBisectionSolver`, `BrentRootSolver` and `RootSolvers` are in `math`; `math.solver` keeps `SolverConfig`, `SolverMethod` and `SolverException`). `calc`, `math`, `math.algebra` and `pricing.internal` are not exported; the jar declares the `Automatic-Module-Name` `com.soliscode.quant`, and a test enforces the exported list until `module-info.java` can (the user's decisions D-1, D-5 and D-7, #34; [F-001 design](../features/001-pricing-engine/design.md) section 13).

Packages that are odd today:
- `quant-analytics` has tests in `com.soliscode.quant.math.interpolate` with no main package of that name. The interpolators are in `model.curve.interpolate`.

## 4. Threading

Built. The library starts no threads. Immutable values (constitution section 6) may be shared, except where they reach the global state in section 1. Since #26, `AbstractCalendar`'s holiday index (`time.calendar.AbstractCalendar.holidayIndex`) is a `ConcurrentHashMap` from a year to that year's observed holiday dates, each year built on first use and in full before it is published (`computeIfAbsent`), so another thread never sees a year half filled. Apart from `market.Symbols`' registries (section 1), no other main code synchronizes, locks or uses a concurrent collection, and none uses `volatile`. `common-collection`'s synchronized and locked views are made for use from several threads; `quant-analytics` uses neither (its one use of `Views` is `reverseList`).

Designed (F-001, #34): the pricing engine's `PricingCache` is thread-safe and bounded, built in full before it publishes a value, and the engine's one mutable type; results do not depend on it ([F-001 design](../features/001-pricing-engine/design.md) section 14). Designed: the trees of F-004 are cached per curve, volatility and time grid, and shared between threads (#37); the portfolio runs of F-005 are parallel, with results identical whatever the thread count (#38). F-005 says whether the library runs them on threads of its own or on an executor the caller gives, and section 1 changes with it.

## 5. Build

Built (#40). soliscode-parent holds the build: every third-party version, Java 25, the enforcer, the licence gate, Checkstyle, ErrorProne and NullAway, Javadoc, the coverage checks and the flatten plugin. The root POM adds only this project's own: its `revision`, its module, and the versions of the SolisCode libraries it uses. [build-and-test.md](../reference/build-and-test.md) says what runs today and what is to come.

## 6. The design ahead

Designed. The decisions the user made in the design review of 2026-11-03 (#23), which the feature designs F-001 to F-005 build on. Each feature's folder ([features/README.md](../features/README.md)) holds the detail; until its design is approved, what follows is the decision, not the design.

| Area | Decision | Where it is designed |
|------|----------|----------------------|
| Pricing engine | Designed in [features/001-pricing-engine](../features/001-pricing-engine/design.md) (#34). One model interface (`ValuationModel`), a pricing context that holds the scenario, the option convention, solver settings and caches, and one entry point, `analyze(instrument, quote, measures)`, over a sealed set of measures with one meaning each | F-001, #34 |
| Risk | Automatic differentiation for sensitivities to the solved variable (yield, spread, OAS). Bump and revalue, with the tree recalibrated, for curve and volatility measures (effective duration and convexity, key rates, vega), with bumps that are stated and configurable | F-001, #34 |
| Instruments | Built from parts: terms, legs (fixed, floating, principal) and features (embedded options, sinking funds), with one cash-flow generator. Floating-rate notes, amortizing and sinking-fund bonds and interest-rate swaps are added; mortgage-backed securities are out for now | F-002, #35 |
| Currency | Every major market's currency, not only USD (the user's decision, 2026-11-16, #61, in place of #23's USD only), and every cash flow, position and result carries a currency | Cash flows F-002 (#35), results F-001 (#34), positions F-005 (#38) |
| Curve shapes | Knots with a choice of interpolation (monotone convex by default), and Nelson-Siegel-Svensson, behind one curve interface | F-003, #36 |
| Curve fit | Weighted least squares on OAS across every input bond, callables included, priced on the F-004 model, reporting each bond's leftover OAS | F-003, #36 |
| Option models | Hull-White on a trinomial tree (the default) and a corrected BDT tree, both behind one model interface. No Monte Carlo for now. F-007 (#24, Built) corrected the BDT lattice and its OAS walk first, which F-004 builds on or replaces | F-004, #37; F-007, #24 |
| Volatility | A volatility term structure (short-rate volatility, and mean reversion for Hull-White) now; calibration to swaptions or caps later, through a seam F-004 leaves for it | F-004, #37 |
| Portfolios | Positions and portfolios, one currency per portfolio, and a portfolio that mixes currencies is refused | F-005, #38 |

The library-wide decisions of the same review are recorded where they apply: Hipparchus and `module-info.java` in section 2 and in [dependency-management.md](../reference/dependency-management.md) (the decision to move `quant-collection` to a project of its own was carried out by #40, section 1); the benchmark gate in [build-and-test.md](../reference/build-and-test.md); the public API rule in [java-conventions.md](../reference/java-conventions.md), "Public API".
