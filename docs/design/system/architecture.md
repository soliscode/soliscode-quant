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
| `quant-test` | nothing in this project | | JUnit 6 (Jupiter API, params and engine, Platform commons) and OpenTest4J (compile scope: it is a test library), JetBrains annotations |
| `quant-core` | nothing in this project | `quant-test`, JUnit, AssertJ | Apache Commons Lang, JetBrains annotations |
| `quant-collection` | `quant-core` | `quant-test`, JUnit, AssertJ | JetBrains annotations |
| `quant-analytics` | `quant-core`, `quant-collection` | `quant-test`, JUnit, AssertJ | Apache Commons Lang and Math, StreamEx, JetBrains annotations |

The rules:
- `quant-core` depends on no other module.
- `quant-test` depends on no other module, so that any module can test with it.
- A main source set never depends on `quant-test`; only test scope may.
- `quant-analytics` is the only module that may hold financial logic.

Versions of the outside libraries are in [dependency-management.md](../reference/dependency-management.md). The JetBrains annotations are to be replaced by JSpecify (#5).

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

Built. The libraries start no threads. Immutable values (constitution section 6) may be shared, except where they reach the global state in section 1. The `collection.view.sync` and `collection.view.locked` views are the only types made for use from several threads, with the synchronized wrappers `collection.view.Views` makes through `Collections.synchronizedCollection` and `synchronizedList`. No other main code synchronizes, locks or uses `volatile`.

## 5. Build

Partly built. The root POM holds the build: every version, Java 25, the enforcer, the coverage checks and the `${revision}` version (#3), and the Checkstyle and Javadoc gates (#4). ErrorProne and NullAway (#5) are Designed; [build-and-test.md](../reference/build-and-test.md) says what runs today and what is to come.
