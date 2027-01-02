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
  parent[soliscode-parent 1.1.0]
  root[soliscode-quant]
  ana[quant-analytics]
  core[common-core 1.0.0]
  coll[common-collection 1.0.0]
  test[soliscode-test 1.0.0]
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
| `common-core` | soliscode-common, on Maven Central | nothing in the SolisCode libraries | | JSpecify (Apache Commons Lang until its 0.1.3) |
| `common-collection` | soliscode-common, on Maven Central | `common-core` | | JSpecify |
| `soliscode-test` | soliscode-test, on Maven Central | `soliscode-performance-api` (soliscode-parent's) | | JUnit 6 and HdrHistogram at compile scope (it is a test library), JSpecify |

The rules:
- `quant-analytics` depends on the SolisCode libraries only at their released versions, from Maven Central (since #89), never on a snapshot or a path outside this repository (constitution section 5). The versions are root-POM properties ([dependency-management.md](../reference/dependency-management.md)).
- A main source set never depends on soliscode-test; only test scope may.
- `quant-analytics` is the only module that may hold financial logic. A change it needs in soliscode-common, soliscode-test or soliscode-parent is made in that project (a task there, a release), and then this project moves to the release.

Versions of the outside libraries are in [dependency-management.md](../reference/dependency-management.md). JSpecify replaced the JetBrains annotations in #5.

Built (#30): **Hipparchus** replaced Apache Commons Math 3 in `quant-analytics`, and Commons Lang and StreamEx went from it, replaced with the JDK. The public signatures that carried Commons Math types (`DerivativeStructure`, `UnivariateDifferentiableFunction`) carry Hipparchus's; since #75, none in an exported package (F-001 R-34).

Designed, the changes to come:
- **`quant-benchmarks`**, a module of JMH benchmarks that depends on `quant-analytics` and is never deployed or released (#31; [build-and-test.md](../reference/build-and-test.md), "Benchmarks").
- **`module-info.java`** in `quant-analytics`, exporting only its API (the user's decision, #23). Its exports are specified by the feature designs F-001 to F-005 (#34–#38): F-001 sets the first list of exported packages, without `calc`, `math` or `math.algebra` (the engine's internals are package-private in `pricing`, the user's decision on #71), enforced by a test until `module-info.java` can be written: Hipparchus has no module name yet, and nor had common-core and common-collection, which are explicit modules since their 1.0.0 (#89) (the user's decisions D-1, D-5 and D-7, #34; [F-001 design](../features/001-pricing-engine/design.md) section 13). The others narrow it. Until then, it is on the class path, or on the module path as the automatic module `com.soliscode.quant` (since #75), with every package exported and open to its users.

Built (#75): the exported list. The jar declares the `Automatic-Module-Name` `com.soliscode.quant`, and `ExportedApiTest` holds the exported packages (every package but `calc`, `math` and `math.algebra`) and those not exported. It fails when a package is in neither list, and when a public or protected signature in an exported package names a Hipparchus type or a type of a package that is not exported ([F-001 design](../features/001-pricing-engine/design.md) section 23). `module-info.java` is still Designed.

## 3. Packages

Built. Every package of `quant-analytics` is under `com.soliscode.quant`: the root `com.soliscode.quant`, and `calc`, `cashflows`, `instrument`, `market` (`.catalog`, `.quote`, `.us`), `math` (`.algebra`, `.solver`), `model` (`.curve`, `.curve.interpolate`, `.lattice`, `.termstructure`), `option`, `pricing` (#70), `rate`, `schedule`, `terms` (#93; `.catalog`, #94), `time` (`.adjust`, `.calendar`, `.calendar.africa`, `.calendar.americas`, `.calendar.asiapacific`, `.calendar.catalog`, `.calendar.europe`, `.calendar.middleeast`, `.calendar.orthodox`, `.calendar.us`, `.calendar.western`, `.daycount`, `.series`). Built (#64): `time.calendar.europe`, the calendars of the European financial centres. Built (#65): `time.calendar.asiapacific`, those of Asia-Pacific. Built (#66): `time.calendar.americas`, those of Toronto, Montreal, Mexico City, São Paulo and Brazil, and `time.calendar.africa`, Johannesburg's; the NYSE's is in `time.calendar.us`. Built (#101): `time.calendar.orthodox`, Orthodox Easter and its holidays, and `time.calendar.middleeast`, Tel Aviv's calendar. Built (#78): `market.catalog`, which holds `Markets`; `option.style` is merged into `option`.

Built (#77): the calendar packages are layered, with no cycle among them, which soliscode-parent's `noPackageCycles` rule asks for (since 0.1.9; #76). Each layer depends only on the layers above it:
1. `time`: `Dates`, `Frequency` and `Times`, which depend on no other package here.
2. `time.calendar`: the `Calendar` interface and the types every calendar is built from (`AbstractCalendar`, `Holiday`, `Holidays`, `YearRange`, `YearNotCoveredException`), the calendars made of no region's rules (`WeekendsOnlyCalendar`, `NoHolidaysCalendar`, `JointCalendar`), `DateAdjustment`, the interface `Calendar`'s `moveForward` and `moveBackward` take, and `NoDateAdjustment`, the adjustment that leaves a date as it is.
3. `time.adjust`: the date adjustments, `DateAdjustments` and the three classes that move a date, each an implementation of `time.calendar.DateAdjustment`.
4. `time.calendar.western`: the rules several regions share (`WesternHolidays`); and `time.calendar.orthodox`, `OrthodoxHolidays` (#101).
5. The regions' packages, `time.calendar.africa`, `.americas`, `.asiapacific`, `.europe`, `.middleeast` (#101) and `.us`, which use `time.calendar`, `.western`, `.orthodox` and `time`.
6. `time.calendar.catalog`: `Calendars`, the named calendars (every regional calendar, `WEEKENDS_ONLY`, `NONE`, `DEFAULT`) and `join`. It depends on every region, and nothing in layers 1 to 5 depends on it. `time.daycount` depends on it (`DayCounts.BUS_252` is `Bus252DayCount(Calendars.BRAZIL)`), so neither it nor a region may use `time.daycount`.

Before #77, `Calendars` was in `time.calendar`, so `time.calendar` and each region depended on each other, and `DateAdjustment` was in `time.adjust`, whose classes take a `Calendar`, so the two packages did too. Three types move, one constructor becomes public and one constant is added, each recorded in `RELEASES.md`; nothing else changes for a caller:
- **`Calendars`** moves to `time.calendar.catalog`, with its constants and `join` as they are: the same objects, built by the same constructors. The new package has a `@NullMarked` `package-info.java` with its Javadoc. `join` makes a `JointCalendar` through its constructor, which becomes public, since it is now called from another package; it throws `IllegalArgumentException` as it does today, for no calendar or calendars with no year in common, and `NullPointerException` for a null list or a null calendar in it; its Javadoc says so, and a test makes each through the constructor. `JointCalendar`'s Javadoc names both ways to make one. Every calendar is still reachable by its constant or its own class.
- **`DateAdjustment`** and **`NoDateAdjustment`** move to `time.calendar`, with their methods as they are. `NoDateAdjustment`'s constructor stays package-private, and its one instance becomes a public constant, `NoDateAdjustment.INSTANCE`. `DateAdjustments.NONE` is that constant, and `Calendar.moveForward(date, period)` passes it to the three-argument overload where it passed `DateAdjustments.NONE`, so that overload, and a caller's `Calendar` overriding it, receives the same object as today: `adjuster == DateAdjustments.NONE` still holds there. `DateAdjustments`, `FollowingBusinessDay`, `PrecedingBusinessDay` and `NearestBusinessDay` stay in `time.adjust`. The two-argument overload's `@return` says the date is not adjusted. Every `moveForward` and `moveBackward` overload, each `DateAdjustments` constant, and each adjustment's `adjust(date, calendar)`, stays; a test checks that `DateAdjustments.NONE` is `NoDateAdjustment.INSTANCE` and that an override of the three-argument overload receives it from the two-argument one.

Why these two moves. `DateAdjustment`'s place is forced: `adjust(LocalDate, Calendar)` and `Calendar.moveForward(..., DateAdjustment)` must share a package, or an overload goes, which loses a capability; moving the interface and `NoDateAdjustment`, whose one instance `Calendar` passes, moves two types, where merging `time.adjust` into `time.calendar` moves six. `Calendars` is the smallest move for the other edge: moving the base types out instead would move `Calendar` with them (`AbstractCalendar` implements it) and some six types that callers and calendar writers use, and `time.Calendars` would cycle through `time.calendar.us`, which uses `time.Dates`. `catalog` is a subpackage, not a sibling `time.calendars`, so that every calendar package stays under `time.calendar`, and its name says what it holds, without one package name being the plural of another.

A Javadoc link from a layer to a later one makes no edge in the compiled classes, which are what the rule reads. A Markdown `///` link names the type in full, with no import, since Checkstyle's unused-import check does not count a `///` link as a use of an import; a classic `{@link}` may keep its import, which the check counts (#78). They are `JointCalendar`'s and `FederalReserveCalendar`'s links to `Calendars`, `DateAdjustment`'s `@see DateAdjustments`, `NoDateAdjustment`'s links to `DateAdjustments`, `Calendar`'s code samples naming `DateAdjustments` (whose import goes), and `time.adjust`'s `package-info.java`, whose link to `DateAdjustment` names its new package. Tests are not checked by the rule; a moved type's test moves with it (`NoDateAdjustmentTest` to `time.calendar`), and the rest stay in their packages. The documents updated: this section's package list (`.calendar.catalog`), F-008's design section 1 (a note on where the two types are since #77), and the two `package-info.java` files. The check, until #78 breaks the other cycle (measured on #77's branch: the calendar packages are in no cycle, and the one left is #78's): `noPackageCycles` reports none of these packages, and `jdeps -verbose:class` on `target/classes`, with the cycle script on #76's comment, agrees.

Built (#78): the analytics-core packages are layered too, so that no package of the module is in a cycle. Measured on #77's branch (`c645155`, the comment of 2026-11-22 on #78), 15 packages form one strongly connected set, and `noPackageCycles` reported 71 cycles among them: `calc`, `cashflows`, `instrument`, `instrument.spec`, `instrument.spec.us.municipal`, `market`, `market.quote`, `market.us`, `model`, `model.curve`, `model.lattice`, `model.termstructure`, `option`, `option.style` and `rate`. Since the changes below, each layer depends only on the layers above it, and on packages outside the set (`time` and its subpackages, `schedule`, `math`, `math.algebra`, `math.solver` and `model.curve.interpolate`). None of those depends on a layer.
1. `rate`: the interest rates, their bases and compounding, and the new `BenchmarkRates`.
2. `model.curve`: the curves.
3. `model`: the scenario, its factors and paths, and `Symbol`, which moves here from `market`.
4. `model.lattice`: the rate lattice.
5. `cashflows`: the coupons, the payments and the cash-flow schedules.
6. `option`:
   - the embedded options and `WithOptionsBuilder`;
   - their exercise styles, from `option.style`, which goes;
   - the option conventions, from `market`;
   - the new `OptionHostBuilder`.
7. `market`:
   - the markets and bond markets, and their conventions (`MarketConvention`, `PriceConvention`, `YieldBasisRule`, `ZeroCouponConvention`);
   - `Symbols`, the registries of section 1.
8. `market.us`: the four US bond markets, `USMarketConventions` and `MsrbRounding`.
9. `market.catalog`: `Markets`, which moves here from `market`, and `SwapMarkets` (Built, #99).
10. `market.quote`: the quotes, and the new `Quotable`.
11. `calc`: the calculations, without the curve bootstrap.
    - Built (#70): `pricing`, the pricing engine (F-001), sits between `calc` and `instrument`. It uses `calc` and the layers above it, and `instrument` uses it (`Instrument` extends `pricing.Priceable`). The compiled walk that `calc`'s methods and the engine share is in `calc` itself (`CompiledCashflows`, `CompiledYield`), since `calc` may not use `pricing`.
    - Built (#93): `terms`, the terms of an instrument, its legs and the cash-flow generator (F-002), sits between `pricing` and `instrument`. It uses `pricing` and the layers above it, but never names `calc` or `math`, and nor does `instrument`: `InstrumentsUseExportedApiTest` checks both (Built, #100; F-002 design section 14). `instrument` uses it (#94).
    - Built (#94): `terms.catalog`, the named types of bond and of swap (#99), sits between `terms` and `instrument`. It uses `terms` and `market.catalog`, and `Bond.builder(BondType)` and `Swap.builder(SwapType)` use it.
12. `instrument`: the bond, `Bond`, the interest-rate swap, `Swap` (Built, #99), and what every instrument has. Built (#94): one class made from terms, in place of the bond classes and specs. Before #94, layers 12 to 14 were `instrument` with five specs moved to it from `instrument.spec`, then `instrument.us.municipal` and `instrument.spec.us.municipal`, then `instrument.spec`; the last three are gone.
13. `model.termstructure`: the term structures, and the curve bootstrap, `CurveBootstrapCalculations` and `CurveBootstrapException`, which move here from `calc`.

The edges that close the set, grouped into nine knots as the comment on #78 groups them, and what breaks each one:
1. **`rate` and `model`.** `FloatingRate.getAnnualRate(RatePath, LocalDate)` and `toAverageFixedRate(RatePath, LocalDate, LocalDate)` take a `RatePath`, while the rate paths use `FixedRate` and `InterestRateBasis`.
   - Both methods take a new interface in `rate` instead: `BenchmarkRates`, a benchmark's rate at each date, with the one method they call, `Double getAtDate(LocalDate)`.
   - `RatePath` extends `BenchmarkRates`, so every call with a rate path compiles as before and gives the same rate. That method is `FactorPath<Double>`'s, so a rate path has nothing new to implement, a caller's own included.
   - Why not move a type: `InterestRate` is sealed to `FixedRate` and `FloatingRate`, which are in its package, so `FloatingRate` cannot leave `rate`. Nor can the rate paths come into it: `ContinuousRatePath` uses `model.curve.Curve`, and `model.curve` uses `rate`.
2. **`Symbol`.** `Scenario`, `CustomScenario`, `MissingFactorException` and every cash flow use `market.Symbol`, while `market` uses `model`'s factor paths.
   - `Symbol` moves to `model` as it is: it extends common-collection's `TypedKey` and uses nothing in `market`.
   - `cashflows` used `market` only for `Symbol`, so that edge goes too.
   - `Symbols` stays in `market`, since its registries are keyed by `Market`.
3. **`market` and `market.us`.** `Markets` names the four US markets, and the US markets extend `AbstractMarket`.
   - `Markets` moves to `market.catalog`, with its constants and its two methods as they are: the same objects, built by the same public constructors.
   - Nothing in `market` or `market.us` uses `Markets` but in Javadoc, which names it in full.
   - Why: this is the move #77 made for `Calendars`. Moving the US markets into `market` instead would move six types, and put one region's markets in the base package.
4. **`market`, `option` and `option.style`.** `OptionConvention` and its kin, in `market`, take the embedded options; the options use them, and `BondMarket`, `Symbol` and `Markets`; and `option` and `option.style` each use the other.
   - `OptionConvention`, `OptionConventions` and `CustomOptionConvention` move to `option`. Each is about embedded options: their methods take an `EmbeddedOption` and give an `ExerciseStrategy`.
   - A bond market's default option convention stays: `BondMarket.getDefaultOptionConvention()` and the builders' `setDefaultOptionConvention`. So `market` depends on `option`, and `option` must not depend on `market`.
   - `option.style`'s five types move to `option`, and `option.style` goes: `OptionStyle`, `AbstractOptionStyle`, `AmericanOptionStyle`, `BermudanOptionStyle` and `EuropeanOptionStyle`. A style is part of an option: `EmbeddedOption` holds one, and its builder makes the style's builder. A style's methods take the option (`getEvaluationsForModel(EmbeddedOption, …)` gives `EmbeddedOptionEval`s), so the two cannot be layered without changing `OptionStyle`'s methods.
   - Beyond those types, `option` used `market` only to read a bond market's default call notice days, through `EmbeddedOption.Builder.getMarket()` and the style builders' `Markets.DEFAULT_BOND_MARKET`. Knot 5 gives it them another way.
5. **`option` and `instrument`.** A bond holds its embedded options, and the options' builders are bound to the bond's: `EmbeddedOption.Builder<P extends Bond.Builder<P, ?>, …>` and its subclasses, and `WithOptionsBuilder<B extends Bond.Builder<B, I>, I extends Bond>`.
   - A new interface in `option`, `OptionHostBuilder`, says what an option's builder reads from the builder of the instrument it is embedded in:
     - `Optional<LocalDate> getMaturityDate()` and `Optional<Double> getOriginalNotional()`, which `Bond.Builder` declares already;
     - `int getDefaultCallNoticeDays()`: the call notice days of the host's market, or of the default bond market when none is set. Its Javadoc says the value is not negative; a style built on a host that gives a negative one is refused, as today, with `AbstractOptionStyle`'s `IllegalArgumentException` naming `noticeDays`.
   - `Bond.Builder` extends it. `getDefaultCallNoticeDays()` is a default method there, `getMarket().orElse(Markets.DEFAULT_BOND_MARKET).getDefaultCallNoticeDays()`, which is what the style builders compute today.
   - The option builders' `P` is bound to `OptionHostBuilder`, where it was bound to `Bond.Builder`.
   - `WithOptionsBuilder` becomes `WithOptionsBuilder<B extends OptionHostBuilder>`; no method used its `I`.
   - `EmbeddedOption.Builder.getMarket()` is replaced by `getDefaultCallNoticeDays()`, which asks the parent. The style builders call it only when no notice days are set, as they read the market's notice days today.
   - What a caller can do stays:
     - each bond builder's `addFullCallOption()`, `addPartialCallOption()` and `addPutOption()` returns a builder whose `P` is that bond builder, so `getAdder().getParent().getMarket()` gives the market as `getMarket()` did;
     - a caller's own option builder may bind its `P` to `Bond.Builder` to read any other setting of the bond's;
     - a caller's own style builder, whose parent is an option builder, may bind its `P` to `EmbeddedOption.Builder<? extends Bond.Builder<?, ?>, ?, ?>` and read the market through the two parents, `getAdder().getParent().getAdder().getParent().getMarket()`. This is the one public method removed outright, by the user's decision (#78, 2026-11-22). The reason: `market` uses `option` for the default option convention, so `option` cannot name `BondMarket`;
     - a bond's `getOptions()`, and every method of the options and styles, are unchanged.
   - Why not merge `option` into `instrument`: `market` would still use the options (the default option convention), and `instrument` uses `market`, so the merge would leave a cycle unless the bond markets came into `instrument` too.
6. **`instrument` and `calc`.** The bonds use the calculations, by 26 edges. The one edge back is the curve bootstrap's use of `Bond`, in `CurveBootstrapCalculations` and its `Input` record.
   - `CurveBootstrapCalculations` and `CurveBootstrapException` move to `model.termstructure`, beside `YieldTermStructure`, the bootstrap's one caller in main code.
   - They leave `calc` as F-001 asks, so that the bootstrap stays a public choice once `calc` is not exported.
   - They do not go to `model.curve`, where F-001 put them. The bootstrap uses `Bond`, quotes and markets, and `model.curve` is layer 2, below all of them, so that move would make a new cycle.
   - `settlingOn` stays package-private, and its test, `CurveBootstrapCalcTest`, moves with it.
7. **`instrument` and `market.quote`.** The bonds use every quote, while `PriceQuote.builder(Instrument<?>)`, `YieldQuote.builder(Instrument<?>)` and `ZSpreadQuote.builder(Instrument<?>)` use `Instrument`.
   - The three builders read only the instrument's market. They take a new interface in `market.quote` instead: `Quotable`, with `Market getMarket()`.
   - `Instrument` extends `Quotable`, and its `M getMarket()` overrides that method, so every call with an instrument compiles as before.
8. **`instrument`, `instrument.spec` and `instrument.spec.us.municipal`.** (Gone since #94, which removed the specs and the municipal classes.) `FixedCouponBond.Builder` holds a `FixedCouponBondSpec`, and the specs build the bonds, so the bonds and the specs make one knot. `BondSpecs` names the municipal spec, which extends `FixedCouponBondSpec`.
   - The five base specs (`InstrumentSpec`, `BondSpec`, `CouponBondSpec`, `FixedCouponBondSpec` and `DefaultFixedCouponBondSpec`) move to `instrument`.
   - `BondSpecs` stays in `instrument.spec`, a layer above the municipal spec it names.
   - `FixedCouponBond` uses `DefaultFixedCouponBondSpec.getInstance()` where it used `BondSpecs.DEFAULT_FIXED_COUPON_BOND`. They are the same object.
   - `MunicipalFixedCouponBondSpec` stays in `instrument.spec.us.municipal`.
   - Why: the base specs must share a package with the bonds they build. `BondSpecs` must be above the municipal spec, and staying keeps it where callers find it.
9. **`model.termstructure` → `calc`, `instrument`, `market` and `market.quote`.** These were back edges only because `calc`'s bootstrap used the term structures. Once knot 6 moves the bootstrap, `model.termstructure` is the last layer, and nothing below it uses it. Since #74 it also uses `pricing`: the bootstrap prices each term through the pricing engine (F-001 design section 22.4a), which the layering allows.

Every capability is kept. Every option convention and exercise strategy, market, quote, curve, scenario and calculation path a caller can use today is still there. The bootstrap is still public, and so are the specs and the named specs. The only methods that change:
- `FloatingRate`'s two methods and the three quote builders each take a supertype of what they took;
- the option builders accept any `OptionHostBuilder` as parent, a bond's builder among them;
- `EmbeddedOption.Builder.getMarket()` gives way to `getDefaultCallNoticeDays()`, and the market is still read through the parent, as knot 5 says.

`RELEASES.md` records each move and each changed signature:
- **Moved:**
  - `Symbol`, to `model`;
  - `Markets`, to `market.catalog`;
  - `OptionConvention`, `OptionConventions` and `CustomOptionConvention`, to `option`;
  - the five style types, to `option`, the package `option.style` going;
  - the five base specs, to `instrument`;
  - `CurveBootstrapCalculations` and `CurveBootstrapException`, to `model.termstructure`.
- **Changed signatures:** the `FloatingRate` methods and the quote builders, which still accept what they did (a recompile is needed); the option builders' bound; `WithOptionsBuilder`'s type parameters; `EmbeddedOption.Builder.getMarket()`.
- **New:** `BenchmarkRates`, `Quotable`, `OptionHostBuilder`, `Bond.Builder.getDefaultCallNoticeDays()`, `EmbeddedOption.Builder.getDefaultCallNoticeDays()` and the package `market.catalog`.
- **New supertypes**, which a caller's own implementation inherits: `RatePath` extends `BenchmarkRates`, `Instrument` extends `Quotable`, and `Bond.Builder` extends `OptionHostBuilder`, with its default `getDefaultCallNoticeDays()`.

How it fits the features:
- **F-001 (#34).** The package `pricing` goes between `calc` and `instrument`. The design's `pricing.model` and `pricing.internal` are merged into it, the internals package-private, since `ValuationRequest` carries `PricingTerms` and `PricingContext` holds a `ValuationModel`, which would make a cycle (the user's decision on #71; F-001 design section 19.1).
  - `instrument` uses `pricing`, for the bond's facade (F-001 section 10).
  - The engine takes its own `Priceable` and `CashflowInstrument`, never a bond type. So it uses layers 1 to 11 only, never `instrument`, the specs or `model.termstructure`.
  - Its export list (F-001 section 13) is every package but `calc`, `math` and `math.algebra`. So `market.catalog` is exported, and `option.style` is no longer a package to list.
  - The bootstrap is public in `model.termstructure`, which is exported, as F-001 wanted it in `model.curve`.
- **F-002 (#35).** Partly built: two fixes to existing code (#91) and what the engine and the markets gain (#92: `YieldView` and `YieldFlows` in `pricing`, `SettlementChange`, `Rounding` and `SettlementRounding` in `market`, `DayPeriodCompounding` in `rate`), none of which changes a package or a layer; the package `terms` (#93); and the bond made from terms, with `terms.catalog`'s US types, in place of the bond classes and specs (#94); and floating-rate notes (#95: the floating coupons and the discount margin in `terms`, `CurveShiftable` and `ForwardRatePath` in `model`, `CompoundedRates` in `rate`), amortizing and sinking-fund bonds (#96: the repayment patterns and two quotations in `terms`, the delivery option and the extra payment in `option`), perpetual and fixed-to-float bonds (#97: `PerpetualTail` in `pricing`, `WeekendsBeyondCoverage` in `time.calendar`), inflation-linked bonds (#98: the index references and three quotations in `terms`, `PublishedIndexPath` and `DailyIndexPath` in `model`), and interest-rate swaps (#99: `Swap` in `instrument`, `SwapTerms` in `terms`, the types in `terms.catalog`, `SwapMarket` in `market`), which change no package or layer, and the calendars of Europe and Israel (#101, section 3) ([F-002 design](../features/002-instrument-composition/design.md) section 1.1). Two packages are added between `pricing` and `instrument`: `terms`, which holds the terms, the legs and the one cash-flow generator, and `terms.catalog`, which holds the named types of bond and swap. `terms` uses `pricing` for the type that says how a quote is made, and `instrument` uses both. Its options go in `option`, built through `OptionHostBuilder`. `instrument.spec`, `instrument.us` and their subpackages went with the bond classes. The layers are those above.

The details:
- **New packages.** `market.catalog` gets a `@NullMarked` `package-info.java` with its Javadoc. `option.style`'s `package-info.java` goes, and `option`'s Javadoc takes in the styles.
- **New types.** The new interfaces use `///` comments and carry the copyright header.
- **Javadoc.** A Javadoc-only import makes no edge in the class files, which are what the rule reads. Such links stay where they are today: `CashflowSchedule`'s and `ListCashflowSchedule`'s to `calc`, `RateCurve`'s to `model.termstructure`, and `ZeroRateCurve`'s to `calc` and `instrument`.
- **Tests.** The tests of a moved type move with it:
  - the four in `option.style`;
  - `CustomOptionConventionTest`, `OptionConventionBuilderTest` and `OptionConventionLookupTest`, to `option`;
  - `CurveBootstrapCalcTest`, to `model.termstructure`;
  - `BondSpecTest`, to `instrument`. `BondSpecsTest` stays.
- **New tests.** Their expected figures are a spread added to a fixing, and a market's stated notice days, never the code's own result:
  - a `FloatingRate` floating on a `BenchmarkRates` lambda gives the fixing plus its spread, as it does on a `RatePath` with the same fixings;
  - a quote's builder takes the market of a `Quotable` that is not an instrument;
  - an option built into a host that is not a bond takes the host's maturity, notional and notice days;
  - a bond's builder gives its market's call notice days, or the default bond market's when it has no market (the styles' own tests build options into a bond with a market);
  - a style built into a host whose `getDefaultCallNoticeDays()` is negative is refused with `IllegalArgumentException` naming `noticeDays`.
- **Documents updated:**
  - this section's package list;
  - section 3's line on common-collection's `TypedKey`, which names `market.Symbol`;
  - F-001's design: section 2 (where its packages go, the bootstrap, and its table's reason for `math`), section 12.3's reason for `math` (both said `model.curve` reaches the solvers; it is `model.termstructure`'s bootstrap), section 11's and section 16's rows on the bootstrap, and the paragraph on F-001 below;
  - `java-conventions.md`'s list of exceptions (`calc.CurveBootstrapException`);
  - `build-and-test.md`'s list of F-006's tests (`market.OptionConventionLookupTest` and `option.style.OptionStyleNoticeAfterTradeTest`).
- **The check:**
  - `noPackageCycles` reports no cycle, on parent 0.1.13 (#76), 0.1.14 (#79), 0.1.17 (#85), 0.1.19 (#87) and 1.1.0 (#89);
  - `jdeps -verbose:class` on `target/classes`, with the cycle script, finds no strongly connected set of two packages or more.

  A simulation of these moves on the jdeps class graph of `c645155` finds no such set, and gives the layers above.

Built (#33): `time.series` holds the library's own immutable time series, `DoubleDateSeries` (sorted epoch days and a `double[]`) and `DateSeries<T>` (the same days and an object array), which the rate and factor paths and the term structures in `model` hold. They are in this module, not in common-collection (the user's decision, #33): common-collection's `Series` is mutable and its lookups allocate, and `quant-analytics` no longer uses it. It still uses common-collection's `TypedHashMap` and `TypedKey` (the scenarios and `model.Symbol`, in `market` until #78), `Views`, `ArrayOps`, `MappedListCursor` and `Compare` ([dependency-management.md](../reference/dependency-management.md)). The curves in `model.curve` hold their points as `double[]` arrays and are immutable.

Each bond market in `market` holds its price, yield and accrued-interest convention as a `MarketConvention`, an immutable value of parameters (the discount time, the coupon period's length, the short-first-period rule, the month-end day count, the final-period compounding, its day count and when it starts, the accrual, the date a cash flow is discounted to, the days of notice after trade, the interest-at-maturity basis and accrual compounding, the zero-coupon convention and the yield solver), which its bonds take when they are built (F-006, #43). The calculations in `calc` take those parameters and do not know which market or kind of bond they serve. `calc.convention`, the second calculation engine #29 built, was removed by #43.

The libraries it uses are in their own packages: soliscode-common's in `com.soliscode.common.core.*` and `com.soliscode.common.collection.*` (`com.soliscode.quant.core.*` and `.collection.*` until #40), soliscode-test's in `com.soliscode.test.*`.

Designed (F-001, #34): the engine's package `pricing` (Built, #70 and #71; the design's `pricing.model` and `pricing.internal` merged into it by the user's decision on #71); `CurveBootstrapCalculations` and `CurveBootstrapException` move from `calc` to `model.termstructure` (Built, #78; F-001 first put them in `model.curve`), and the solvers to `math` (Built, #69: `NewtonRaphsonWithBisectionSolver`, `BrentRootSolver` and `RootSolvers` are in `math`; `math.solver` keeps `SolverConfig`, `SolverMethod` and `SolverException`). `calc`, `math` and `math.algebra` are not exported; the jar declares the `Automatic-Module-Name` `com.soliscode.quant`, and a test enforces the exported list until `module-info.java` can (the user's decisions D-1, D-5 and D-7, #34; [F-001 design](../features/001-pricing-engine/design.md) section 13). Built (#75): the list, the module name and the test (section 2); `module-info.java` is still Designed.

Packages that are odd today:
- `quant-analytics` has tests in `com.soliscode.quant.math.interpolate` with no main package of that name. The interpolators are in `model.curve.interpolate`.

## 4. Threading

Built. The library starts no threads. Immutable values (constitution section 6) may be shared, except where they reach the global state in section 1. Since #26, `AbstractCalendar`'s holiday index (`time.calendar.AbstractCalendar.holidayIndex`) is a `ConcurrentHashMap` from a year to that year's observed holiday dates, each year built on first use and in full before it is published (`computeIfAbsent`), so another thread never sees a year half filled. Apart from `market.Symbols`' registries (section 1) and the pricing engine's cache and primitive path (below), no other main code synchronizes, locks or uses a concurrent collection, and none uses `volatile`. `common-collection`'s synchronized and locked views are made for use from several threads; `quant-analytics` uses neither (its one use of `Views` is `reverseList`).

Built (#71; F-001, #34): the pricing engine's `PricingCache` is thread-safe and bounded (a `ConcurrentHashMap` with a `ConcurrentLinkedQueue` for its insertion order, whose publication, eviction and `clear()` hold one lock; a value is computed outside it), computes a value in full before it publishes it, and is the engine's one mutable type; results do not depend on it ([F-001 design](../features/001-pricing-engine/design.md) sections 14 and 19.7). The primitive path's per-thread scratch (`PreparedInstrument`, a `ThreadLocal`, and the `volatile` curve discounting it makes once, #70) never decides a result. Built (#72): a calibrated `RateLattice` is cached in `PricingCache` and shared between threads; it is built in full in its constructor, before the cache publishes it, and is immutable (F-001 design section 20.3). Designed: the trees of F-004 are cached per curve, volatility and time grid, and shared between threads (#37); the portfolio runs of F-005 are parallel, with results identical whatever the thread count (#38). F-005 says whether the library runs them on threads of its own or on an executor the caller gives, and section 1 changes with it.

## 5. Build

Built (#40). soliscode-parent holds the build: every third-party version, Java 25, the enforcer, the licence gate, Checkstyle, ErrorProne and NullAway, Javadoc, the coverage checks and the flatten plugin. The root POM adds only this project's own: its `revision`, its module, and the versions of the SolisCode libraries it uses. [build-and-test.md](../reference/build-and-test.md) says what runs today and what is to come.

## 6. The design ahead

Designed. The decisions the user made in the design review of 2026-11-03 (#23), which the feature designs F-001 to F-005 build on. Each feature's folder ([features/README.md](../features/README.md)) holds the detail; until its design is approved, what follows is the decision, not the design.

| Area | Decision | Where it is designed |
|------|----------|----------------------|
| Pricing engine | Designed in [features/001-pricing-engine](../features/001-pricing-engine/design.md) (#34). One model interface (`ValuationModel`), a pricing context that holds the scenario, the option convention, solver settings and caches, and one entry point, `analyze(instrument, quote, measures)`, over a sealed set of measures with one meaning each | F-001, #34 |
| Risk | Automatic differentiation for sensitivities to the solved variable (yield, spread, OAS). Bump and revalue, with the tree recalibrated, for curve and volatility measures (effective duration and convexity, key rates, vega), with bumps that are stated and configurable | F-001, #34 |
| Instruments | Built from parts: terms, legs (fixed, floating, principal) and features (embedded options, sinking funds), with one cash-flow generator. Floating-rate notes, amortizing and sinking-fund bonds, inflation-linked and perpetual bonds and interest-rate swaps are added; one bond class made from terms replaces the earlier ones (the user's decision, 2026-12-28, #35); mortgage-backed securities are out for now | F-002, #35 (Partly built: the terms and the generator for fixed, zero-coupon and interest-at-maturity legs, #93; the one bond class and the US types, #94; floating-rate notes, #95; amortizing and sinking-fund bonds, #96; perpetual and fixed-to-float bonds, #97; inflation-linked bonds, #98; interest-rate swaps, #99; the check that they use only the exported API, #100) |
| Currency | Every major market's currency, not only USD (the user's decision, 2026-11-16, #61, in place of #23's USD only), and every cash flow, position and result carries a currency | Cash flows F-002 (#35), results F-001 (#34), positions F-005 (#38) |
| Curve shapes | Knots with a choice of interpolation (monotone convex by default), and Nelson-Siegel-Svensson, behind one curve interface | F-003, #36 |
| Curve fit | Weighted least squares on OAS across every input bond, callables included, priced on the F-004 model, reporting each bond's leftover OAS | F-003, #36 |
| Option models | Hull-White on a trinomial tree (the default) and a corrected BDT tree, both behind one model interface. No Monte Carlo for now. F-007 (#24, Built) corrected the BDT lattice and its OAS walk first, which F-004 builds on or replaces | F-004, #37; F-007, #24 |
| Volatility | A volatility term structure (short-rate volatility, and mean reversion for Hull-White) now; calibration to swaptions or caps later, through a seam F-004 leaves for it | F-004, #37 |
| Portfolios | Positions and portfolios, one currency per portfolio, and a portfolio that mixes currencies is refused | F-005, #38 |

The library-wide decisions of the same review are recorded where they apply: Hipparchus and `module-info.java` in section 2 and in [dependency-management.md](../reference/dependency-management.md) (the decision to move `quant-collection` to a project of its own was carried out by #40, section 1); the benchmark gate in [build-and-test.md](../reference/build-and-test.md); the public API rule in [java-conventions.md](../reference/java-conventions.md), "Public API".
