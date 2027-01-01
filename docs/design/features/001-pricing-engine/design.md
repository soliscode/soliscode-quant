# F-001: The pricing engine, design

How the code will meet [requirements.md](requirements.md). Label `quant::F-001`. Every part is Designed (#34) unless marked Built. The implementation tasks that #34 proposes build it, and each one marks here what it builds. Built (#69): section 12, but for the parts of 12.3 and 12.4 it names as #70's and #71's. Built (#70): section 5's compile and evaluation steps and section 14's compiled cash flows and primitive path, as section 14.1 says, with a first cut of section 3's context, section 4's engine and R-03's terms (the user's decision on #70, 2026-11-22). Built (#71): sections 3 to 7, 9 and 15, but for the lattice model (#72) and the bumps (#73), as section 19 says, which is what exists where it and an earlier section differ, with the user's four decisions on #71 (2026-11-23). Built (#72): the lattice model, the OAS family and the lives on it, R-16's rule, section 9's lattice column and the default model, as section 20 says, which is what exists where it and an earlier section differ. Built (#73): section 8, the bumps of section 3, the bump measures of section 7 and their cells of section 9, `ModelValuation`'s recalibration of section 6, and `ZeroRateCurve.shifted`, as section 21 says, which is what exists where it and an earlier section differ. Built (#74): sections 10 and 11, section 16's breaks but the exported packages and the `Automatic-Module-Name` (#75's), section 18's test against the removed methods and goal 1's sweep, and `forInstrument` of section 3, as section 22 says, which is what exists where it and an earlier section differ. Built (#75): section 13 but `module-info.java`, which waits for its dependencies' module names (D-7), section 16's exported packages and `Automatic-Module-Name`, and section 18's exports test, as section 23 says, which is what exists where it and section 13 differ. Since #94 (F-002 design section 12) one class, `Bond`, replaces the bond classes and specs named here (`FixedCouponBond`, `ZeroCouponBond`, `InterestAtMaturityBond`, `AbstractBond`, `FixedRateBond`, `FloatingRateBond`, the municipal ones and the specs). What is said of them holds for a `Bond` of those terms, and F-002's section 12 says where each choice is.

## 1. The code as it stands

- **`Bond`** (`instrument`) declares 28 calculation methods. They are:
  - the present value, price, yield, yield to worst, z-spread and OAS, each from one or more quote types;
  - an `*Analysis*` variant of most;
  - overloads with a `SolverConfig` or a yield basis.

  `AbstractBond` implements them, with nine `switch (quote)` blocks over the five sealed quote types (#32). It chooses the lattice or the curve by `hasRateDependentOptions()` (F-007 R-21, R-22).
- **`calc`** holds 58 public static methods (`CashflowYieldCalculations`, `CashflowZSpreadCalculations`, `CashflowOASCalculations`, `CashflowYieldToWorstCalculations`, `DiscountBondYieldCalculations`, `CashflowPresentValueCalculations`, `CashflowCalculations`, `BondCalculations`, `CurveBootstrapCalculations`). Each takes the cash flows, dates, bases, options, option convention, price convention, scenario and solver configuration as positional parameters.
- **The analysis types.** `BondAnalysis` has three implementations: `YieldAnalysis`, `ZSpreadAnalysis` and `OASAnalysis`. Each exposes:
  - a `getDuration()` and a `getConvexity()`, which are the raw first and second derivatives of the present value in the solved variable;
  - `getPresentValueDerivatives()`, a Hipparchus `DerivativeStructure`.

  No modified, effective, key-rate or vega measure exists, and no DV01.
- **Derivatives** come from `math.algebra`'s `Algebra<N>`, which runs the same present-value code over `Double` and over `DerivativeStructure`. The `Double` algebra boxes each value.
- **The solver.** `math.solver.NewtonRaphsonWithBisectionSolver` extends Hipparchus's `AbstractUnivariateDifferentiableSolver`. `SolverConfig` gives its accuracy, its most evaluations and its bounds (#8, #9). A failure threw Hipparchus's `MathIllegalArgumentException` or `MathIllegalStateException` (#30) until #69.
- **The lattice.** A bond's OAS builds a `RateLattice` per call unless the scenario holds one (F-007 R-10). `AbstractBond` notes that the lattice is not reused between the price and the analysis.
- **Zero-coupon bonds** price through `DiscountBondYieldCalculations`, with their quasi-coupon period dates and the market's zero-coupon convention (F-006 D-2), and a closed form for one payment left (F-006 design section 10.4).
- **`FixedRateBond` and `FloatingRateBond`** add 15 and 14 default methods. They take a `ZeroRateCurve` or an index `RatePath` directly, or no scenario at all, and call `Bond`'s methods. Some return `YieldAnalysis` or `ZSpreadAnalysis`.
- **Other solves.** `RateLattice`'s calibration and `CurveBootstrapCalculations` use the same Newton solver. `SimpleFractionCompounding.impliedRate` threw Hipparchus's `MathIllegalStateException` until #69.
- **Markets.** No market has a currency. A quote's market picks the curve and volatility symbols; nothing checks it against the instrument's.

## 2. Packages and types

```mermaid
graph LR
  pricing[pricing: PricingEngine, PricingContext, Measure, Analysis, Priceable]
  model[pricing.model: ValuationModel, DiscountingModel, LatticeModel]
  internal[pricing.internal: quote conversion, the call]
  calc[calc, not exported]
  instrument[instrument: Bond facade]
  solver[math.solver: SolverConfig, SolverMethod, SolverException]
  instrument --> pricing
  pricing --> model
  pricing --> internal
  model --> internal
  internal --> calc
  pricing --> calc
  internal --> solver
  internal --> math[math, not exported]
  model --> lattice[model.lattice]
  lattice --> math
```

| Package | Exported | Types |
|---------|----------|-------|
| `com.soliscode.quant.pricing` (new) | yes | `PricingEngine`, `PreparedInstrument`, `PricingContext` and its `Builder`, `Priceable`, `PricingTerms` and its `Builder`, `TimeMeasure` (sealed: `CouponPeriods(periodDates)`, or `DiscountBond(periodDates, zeroCouponConvention)`, each with the period dates that bound its final periods, possibly empty; `PricingTerms`' builder refuses one whose period dates are not strictly increasing, or a `DiscountBond` whose convention is not the market convention's, as R-03 says), `CashflowInstrument`, `Measure<T>` (sealed), `Measures`, `YieldKind` (`CONVENTION`, `TO_WORST`), `KeyRateDv01s`, `Analysis`, `MeasureNote`, `MeasureResult<T>` (sealed: `Value<T>`, `Error`), `MeasureErrorKind`, `MeasureException`, `Bumps`, `PricingCache` |
| `com.soliscode.quant.pricing.model` (new; merged into `pricing` by the user's decision on #71, section 19.1) | yes | `ValuationModel`, `ModelValuation`, `ValuationRequest`, `SpreadKind`, `ModelSensitivity`, `ModelLives`, `DiscountingModel`, `LatticeModel`, `CurveShift` (sealed: `Parallel`, `KeyRate`). Built (#73): `CurveShift` is in `model.curve`, which `ZeroRateCurve.shifted` needs (section 21.1) |
| `com.soliscode.quant.pricing.internal` (new; not made: the internals are package-private in `pricing`, section 19.1) | no | `QuoteToPrice`, `AnalysisRun`, `IdentityKey`, the bounded cache's implementation. Built (#70): `CompiledCashflows` is not here but in `calc` (section 14.1), since `calc`'s own methods run on it and `calc` is below the engine's packages (architecture.md section 3). `IdentityKey` and the compile step's key are package-private in `pricing` until #71 makes this package |
| `com.soliscode.quant.calc` | no (D-1) | The calculations as they are, public in a package that is not exported. `CurveBootstrapCalculations` and `CurveBootstrapException` move to `model.termstructure`, so the bootstrap stays a public choice (F-003 redesigns it). Built (#78): the two are in `model.termstructure`, not `model.curve` as this design first said, since the bootstrap uses bonds, quotes and markets, which `model.curve` is below (architecture.md section 3, knot 6) |
| `com.soliscode.quant.math.solver` | yes | `SolverConfig` (with a method, section 12), `SolverMethod`, `SolverException`. The Newton solver class and the Brent wrapper move to `math` (D-5), which is not exported, so that `model.lattice` and `model.termstructure` (the curve bootstrap, #78) reach them without depending on the engine. Built (#69): these types, and in `math` `NewtonRaphsonWithBisectionSolver`, `BrentRootSolver`, `RootSolvers` (which picks the method) and `DifferentiableFunction`. Built (#75): `math` is not exported |

Built (#78): the packages are layered (architecture.md section 3), and the engine's packages are to fit them. `pricing`, `pricing.model` and `pricing.internal` go between `calc` and `instrument`: `instrument` uses `pricing` for the facade, and the engine, which takes `Priceable` and `CashflowInstrument` and never a bond type, uses neither `instrument`, the specs nor `model.termstructure`.

Every new package has a `package-info.java` and is `@NullMarked`. New files use `///` comments and carry the licence header. The new types follow the library's accessors: JavaBean getters (`getCurrency()`), as `java-conventions.md`, "Naming", asks of new code. The measures are records with no components but those R-10 names.

## 3. The pricing context (R-06, R-07, R-09)

`PricingContext.builder(scenario)` makes a context. Each setting and its default:

| Setting | Type | Default |
|---------|------|---------|
| scenario | `Scenario` | required |
| model | `ValuationModel` | `LatticeModel.bdt()` (F-007's lattice, with R-16's rule for instruments with no rate-dependent option). F-004 may change the default to Hull-White, recorded there |
| option convention | `@Nullable OptionConvention` | null: each instrument's `PricingTerms.getDefaultOptionConvention()` |
| discount curve symbol, volatility symbol | `@Nullable Symbol<…>` | null: R-09's order, the quote's own, then the quote's market's |
| yield solver, yield-to-worst solver, z-spread solver, model-spread solver | `@Nullable SolverConfig` | null: the defaults of section 12.4 |
| bumps | `Bumps` | `Bumps.DEFAULT` (section 8) |
| cache | `PricingCache` | `PricingCache.none()` |

- `PricingContext` is final, immutable and safe to share (R-41).
- `toBuilder()` copies it.
- `withScenario(Scenario)` returns a copy with another scenario. A portfolio uses it, and so does a bump (section 8).
- `PricingContext.forInstrument(Priceable, Scenario)` gives the facade's context (section 10).

Built (#70), a first cut that `PricingEngine.prepare` needs (the user's decision on #70): `PricingContext.builder(scenario)` with the yield and z-spread solvers (`setYieldSolverConfig`, `setZSpreadSolverConfig`, each `@Nullable`), `getScenario()`, `getYieldSolverConfig()` and `getZSpreadSolverConfig()` (each an `Optional`), `toBuilder()` and `withScenario`. The model, the option convention, the symbols, the other two solvers, the bumps, the cache and `forInstrument` are #71's. Built (#71): all of them but the bumps (#73's) and `forInstrument` (#74's, as its task lists it), section 19.4. Built (#73): the bumps (section 21.2). Built (#74): `forInstrument` (section 22.1).

## 4. The entry point (R-01, R-02, R-31)

```java
public final class PricingEngine {
    public static PricingEngine of(PricingContext context);
    public PricingContext getContext();
    public Analysis analyze(Priceable instrument, Quote quote, Set<? extends Measure<?>> measures);
    public Analysis analyze(Priceable instrument, Quote quote, Measure<?>... measures);
    public PreparedInstrument prepare(Priceable instrument, LocalDate tradeDate, LocalDate settleDate);
}

public final class PreparedInstrument {          // the primitive path, section 14; immutable
    public double priceFromYield(double yield);
    public double yieldFromPrice(double price);
    public double priceFromZSpread(double spread);
    public double zSpreadFromPrice(double price);
}
```

The refusals, each at the start of the call:
- a null instrument, quote or measure set, or a null element in the set, is refused with `NullPointerException` naming it;
- an empty set is refused with `IllegalArgumentException("measures must not be empty")`.

A quote from another market than the instrument's is not refused, as today: its market is a source of the symbols (R-09). The primitive methods refuse a price or yield that is not finite with `IllegalArgumentException` naming it.

Built (#70): `of`, `getContext` and `prepare`, with `PreparedInstrument` (section 14.1). Built (#71): `analyze`, both overloads, with these refusals (section 19.6).

## 5. One call (R-02, R-32, R-36, R-39)

`AnalysisRun` (internal) carries one call through these steps. Each step runs once, and only if a measure asked for needs it:

1. **Terms.** The call reads `instrument.getPricingTerms()`, the trade and settlement dates of the quote, the option convention (the context's, or the terms' default) and the curve and volatility symbols (R-09).
2. **Compile** (R-36). It gets the `CompiledCashflows` from the cache, under the key below, or compiles them. The compile step is the date work of F-006's one calculation:
   - the cash flows that the buyer receives (`CashflowSchedule.remaining`);
   - their dates discounted to, by the terms' discount-to function (by default the market convention's `DiscountTo`, R-03), so a `CashflowInstrument`'s own function is used;
   - their times on the yield basis, measured as the terms' `TimeMeasure` says: in coupon periods from the period dates, with the final-period basis where settlement lies in that redemption's final period (F-006 D-4, D-11); or, for `DiscountBond`, by the zero-coupon convention over its period dates, as `DiscountBondYieldCalculations` measures them today with a zero's `getPeriodDates()`;
   - their amounts on the notional outstanding (F-007 R-12);
   - for a bond with options, the same for each redemption stream that the convention's walk can choose (F-006 design section 2).

   The evaluation step is the sum of each amount times the basis's discount factor at its time (`Compounding.discountFactor`, primitive). The `double` evaluation and the `DerivativeStructure` evaluation read the same arrays. This is not a second calculation: `CashflowYieldCalculations`, `CashflowPresentValueCalculations` and `DiscountBondYieldCalculations` are refactored into the compile and evaluation steps, and their tests (F-006 design section 7) run unchanged against them. The lesson of #29 and #43 is that two engines drift apart. The closed-form yield for one payment left, with its bound check (F-006 design section 10.4), is kept as the evaluation's inverse where the compiled form has one payment and no option in the walk.

   The compile step's key is every input it reads (R-36): the form compiled (the yield's or the z-spread's), the instrument, the trade and settlement dates, the option convention, the yield basis for the yield's form or the curve's identity for the z-spread's, and the scenario where the terms say their cash flows depend on it or the terms have options, which the walk asks under the scenario it was compiled with (section 14.1). A yield asked for on another basis compiles its own times.

   Built (#70): the compile and evaluation steps, with the three classes refactored onto them, as section 14.1 says. Built (#71): the call that runs them for `analyze` (section 19.6).
3. **Price** (R-02). `QuoteToPrice` converts the quote once, with one `switch (quote)`, the only one in the library:
   - a `PriceQuote` gives its value;
   - a `YieldQuote` gives the price from F-006's calculation on its basis, or else the instrument's;
   - a `SpreadQuote` gives the benchmark's yield plus its spread (`asYieldQuote`), then the same;
   - a `ZSpreadQuote` gives the discounting model's value at its spread;
   - an `OASQuote` gives the context's model's value at its spread, with R-16's rule. Under `DiscountingModel`, for an instrument with a rate-dependent option, the conversion is `NOT_APPLICABLE`, so every measure is.

   If the conversion fails, the error (section 15) becomes every measure's result, and the call returns.
4. **Present value.** PV = `PriceConvention.presentValueFromPrice(price, accrued)`.
5. **Solves**, each once, in this order:
   - the yield, once per basis asked for (for `YIELD`, `REDEMPTION_*`, `MODIFIED_*` and `DV01`);
   - the yield to worst, once per basis asked for (for `YIELD_TO_WORST`, `WORST_DATE`, `WORST_PRICE` and the `YieldKind.TO_WORST` risk measures);
   - the z-spread (for `Z_SPREAD`, `Z_SPREAD_REDEMPTION_DATE` and `Z_SPREAD_*`);
   - the model's spread (for `OAS`, `OAS_*`, the effective measures, `KEY_RATE_DV01`, `VEGA` and the lives).

   A variable that the quote carries is taken from it, not solved (R-02). Each solve uses the context's `SolverConfig` for its variable (section 12).
6. **Derivatives** (R-39). If a measure needs dPV/dx or d²PV/dx², the run evaluates the present value once as a `DerivativeStructure` of order 2 at the solved value. It does this for the yield, the z-spread or the model's spread, whichever such a measure needs.
7. **Bumps** (section 8), in a fixed order: the parallel ±Δ, the effective-DV01 ±δ, then each key rate in tenor order, then the volatility.
8. **Results.** Each measure becomes a `MeasureResult`. An error in a step becomes the result of every measure that needs the step, and only those.

The measures are computed in this order, whatever the order they were asked in (R-32). The steps are pure functions of their inputs, and the cache holds only values those functions produce, so a result never depends on a cache hit, the thread or the order of earlier calls (R-40, R-41).

## 6. The models (R-05, R-08)

```java
public interface ValuationModel {
    String getName();
    SpreadKind getSpreadKind();                  // Z_SPREAD (on zero rates) or OAS (on short rates)
    boolean valuesRateDependentOptions();
    boolean hasVolatility();
    ModelValuation prepare(ValuationRequest request);
}

public interface ModelValuation {               // one model, calibrated, for one instrument at one settlement
    double presentValue(double spread);                    // primitive, no allocation
    ModelSensitivity sensitivity(double spread);           // value, d/ds, d²/ds², by automatic differentiation
    ModelLives lives(double spread);                       // average and maximum life
    ModelValuation withCurveShift(CurveShift shift);       // recalibrated to the shifted curve
    ModelValuation withVolatilityShift(double shift);      // recalibrated; UnsupportedOperationException without one
}
```

- **`ValuationRequest`** carries everything public that a model needs, so that a model of a caller's own can be written against exported types only:
  - the `PricingTerms`;
  - the trade and settlement dates;
  - the option convention;
  - the scenario;
  - the `ZeroRateCurve`;
  - the volatility (`Optional<FactorPath<Double>>`);
  - the held lattice (`Optional<RateLattice>`);
  - the cache.
- **The cash flows a model reads.** The library's models also read the request's compiled cash flows through an internal accessor. A model of a caller's own reads the `PricingTerms`' cash flows.
- **`ModelSensitivity`** and **`ModelLives`** are small final values.
- **`DiscountingModel`** (`DiscountingModel.INSTANCE`):
  - its spread kind is `Z_SPREAD`;
  - it values with `CashflowZSpreadCalculations`' present value on the curve, with the options applied by the convention at settlement (F-006 design section 2);
  - `valuesRateDependentOptions()` and `hasVolatility()` are false.
- **`LatticeModel`** (`LatticeModel.bdt()`, and `LatticeModel.bdt(LatticeModel.Scope)`). At zero volatility with `Scope.ALL`, it gives the discounting model's value under F-007 R-16's conditions: no options, or European, Bermudan or certain ones, on the lattices the library builds; American options differ by F-007 R-15.
  - its spread kind is `OAS`, and it has a volatility;
  - it values with F-007's `RateLattice` and its OAS walk, rooted at settlement (F-007 R-10), or on the held lattice (F-007 R-11);
  - `Scope.RATE_DEPENDENT_OPTIONS` (the default) values an instrument with no option whose exercise depends on rates on the curve, through the discounting model (F-007 R-22, R-23);
  - `Scope.ALL` values every instrument on the lattice, as the methods named for OAS do today (F-007 R-24).
- **The cache.** The calibrated lattice is cached by (curve identity, volatility identity, level dates, rate basis). Built (#72): `LatticeModel`, its scopes and its cache, as section 20 says.
- **F-004** adds Hull-White and the corrected BDT as further `ValuationModel`s. Their factories are F-004's to name.

## 7. The measures (R-10 to R-24)

`Measures` holds the constants and the factories with a basis. Each measure is a record implementing the sealed `Measure<T>`. A measure's basis and its `YieldKind` are components of its record, so two measures are equal only with the same kind and basis: `modifiedDuration(TO_WORST, b)` is not `modifiedDuration(CONVENTION, b)`, and `Analysis` looks each up by that equality.

| Measure | T | Definition | From | Needs the model |
|---------|---|------------|------|------------------|
| `PRICE` | Double | the price convention's price | the quote | no |
| `PRICE_TO_WORST` | Double | the price of a yield quote taken as a yield to worst, the inverse of `YIELD_TO_WORST`; from any other quote the price (section 22.11, #74) | the quote and the to-worst walks | no |
| `PRESENT_VALUE` | Double | price plus the accrued interest the convention adds; from a yield, spread, z-spread or OAS quote, the value at the quoted variable, with no accrued interest (section 22.11); in money where the terms have a yield view ([F-002 design](../002-instrument-composition/design.md) section 5) | the price, or the quote | no |
| `ACCRUED` | Double | accrued interest at settlement (F-006) | the terms | no |
| `YIELD`, `yield(basis)` | Double | F-006's yield to the convention's redemption | the yield solve | no |
| `REDEMPTION_DATE`, `redemptionDate(basis)` | LocalDate | the date the yield prices to | the yield solve | no |
| `REDEMPTION_PRICE`, `redemptionPrice(basis)` | Double | what is paid there, per 100 | the yield solve | no |
| `YIELD_TO_WORST`, `yieldToWorst(basis)` | Double | the lowest yield over the redemptions allowed (SSCM; MSRB G-15(a)) | the yield-to-worst solve | no |
| `WORST_DATE`, `worstDate(basis)` | LocalDate | its date; on a tie the later (F-006 D-5) | the yield-to-worst solve | no |
| `WORST_PRICE`, `worstPrice(basis)` | Double | what that same redemption pays, per 100 | the yield-to-worst solve | no |
| `Z_SPREAD` | Double | the spread over the curve's zero rates | the z-spread solve | no |
| `Z_SPREAD_REDEMPTION_DATE` | LocalDate | the date the curve's walk redeems to at the z-spread | the z-spread solve | no |
| `OAS` | Double | the model's spread, R-16's rule | the model-spread solve | yes |
| `MODIFIED_DURATION`, `modifiedDuration(basis)` | Double | −(1/PV)·dPV/dy | AD at the yield | no |
| `MODIFIED_CONVEXITY`, `modifiedConvexity(basis)` | Double | (1/PV)·d²PV/dy² | AD at the yield | no |
| `DV01`, `dv01(basis)` | Double | −dPV/dy × 0.0001 | AD at the yield | no |
| `Z_SPREAD_DURATION`, `Z_SPREAD_CONVEXITY` | Double | −(1/PV)·dPV/ds, (1/PV)·d²PV/ds² | AD at the z-spread | no |
| `OAS_DURATION`, `OAS_CONVEXITY` | Double | the same at the OAS | AD at the model's spread | yes |
| `EFFECTIVE_DURATION` | Double | (V₋ − V₊)/(2·V₀·Δ) | bumps, spread held | yes |
| `EFFECTIVE_CONVEXITY` | Double | (V₊ + V₋ − 2·V₀)/(V₀·Δ²) | bumps, spread held | yes |
| `EFFECTIVE_DV01` | Double | (V₋ − V₊)/2 at ±δ | bumps, spread held | yes |
| `KEY_RATE_DV01` | KeyRateDv01s | (V₋ − V₊)/2 per key rate at ±δ | bumps, spread held | yes |
| `VEGA` | Double | (V(σ+Δσ) − V(σ−Δσ))/2 | bumps, spread held | yes, with a volatility |
| `AVERAGE_LIFE`, `MAXIMUM_LIFE` | Double | the model's lives (R-24) | the model at its spread | yes |

- **V₀ in the bump measures.** V₀ is the model's value at the held spread on the unshifted curve, not the present value from the price: the difference is the solve's residual, which a convexity's 1/Δ² would multiply. V₊ and V₋ are the model's values at that spread on the shifted curve.
- **The yield-to-worst risk measures** (R-17). `modifiedDuration(YieldKind.TO_WORST, basis)` and its siblings take their derivatives on the yield-to-worst solve: at the yield to worst, on the selected worst redemption's walk, with the context's yield-to-worst `SolverConfig`.
- **The yield basis of the risk measures.** The yield-based risk measures use the same basis as their `YIELD`. `modifiedDuration(basis)` solves the yield on that basis first.
- **`KeyRateDv01s`** is a final value holding a copy of the tenors (`double[]`) and the DV01s. `getTenors()` and `getDv01s()` return copies, `getDv01(int)` returns one entry, and `sum()` returns their total.

## 8. Bump and revalue (R-19 to R-23, R-25)

- **`Bumps`** is a final value made by a builder:
  - `parallelShift`: 0.0025;
  - `dv01Shift`: 0.0001;
  - `keyTenors`: 0.25, 0.5, 1, 2, 3, 5, 7, 10, 20 and 30 years;
  - `volatilityShift`: 0.01.

  The builder refuses what R-25 refuses, naming the setting.
- **`CurveShift`** is a sealed value. `shiftAt(double years)` gives the shift to the zero rate at a time in years on the curve's day count from the curve's date:
  - `Parallel(size)`: `size` everywhere;
  - `KeyRate(tenors, index, size)`: Ho's triangle, which is `size` at `tenors[index]`, falls linearly to zero at the adjacent tenors, and is flat at `size` before the first tenor (for index 0) and after the last (for the last index). So the triangles of every index sum to `Parallel(size)` at every time.
- **The shifted curve.** `ZeroRateCurve.shifted(CurveShift)` returns a new curve whose zero rate at t is r(t) + shift(t), in the curve's own basis. It is an overlay on the lookup, not a change to the knots, so the shift is exact whatever the interpolation. F-003 keeps this method on its curve interface.
- **Recalibration.** `ModelValuation.withCurveShift` recalibrates:
  - the discounting model discounts on the shifted curve;
  - the lattice model builds a new lattice on the shifted curve with the same level dates and volatility. For a held lattice, it builds on the held lattice's curve shifted, with its dates, volatility and basis (`RateLattice.getRateCurve`, `getVolatility`, `getRateBasis`).
- **The volatility shift.** `withVolatilityShift(Δσ)` rebuilds with every volatility of the path shifted by Δσ. Where σ − Δσ would be negative at any level date, which F-007 R-08a refuses, vega takes the forward difference V(σ + Δσ) − V(σ), and `Analysis.getNotes(VEGA)` holds `FORWARD_DIFFERENCE` (D-9).
- **Floating cash flows** (R-24a). For terms whose cash flows depend on the scenario, the curve shifts move the factors they read with the curve, where each is a `CurveShiftable` such as `ForwardRatePath`, and the cash flows are compiled again ([F-002 design](../002-instrument-composition/design.md) section 8.1; Built, #95). Where one is not, a `ConstantRatePath` say, the curve-bump measures are `NOT_APPLICABLE`, decided before any step (section 15).
- **The spread is held** at the value step 5 solved, or at the quote's.
- **Key-rate DV01 and effective DV01.** The DV01s of the key rates sum to `EFFECTIVE_DV01` exactly, to rounding, for any instrument whose value is linear across ±δ. For an option-free bond the second-order terms cancel in the central differences, and the third-order terms leave R-21's bound, (δ³/3)·Σ |CF|·M, with M the largest |g‴| over the bump's interval, g at the zero rate plus the held spread, with settlement on the curve's date and g‴ from the curve basis's closed form. At δ = 1bp, under continuous compounding, the bound is about 3e-7 per 100 for a 30-year 5% bond and 2.3e-8 for a 10-year one; the differences measured in review were about 3e-8 and 7e-10. Codex's reviews found two earlier forms exceeded: a t³ form, which holds only for continuous compounding (7.5e-11 against 1.35e-11 for one payment at a year, annual compounding), and a g‴(0) form, which misses the higher-order terms (a payment at 1.5 years at −99%). The Lagrange bound, with M taken over the whole interval, covers both. A callable's sum differs by more, through the cross terms and the exercise kinks; its test holds the Fabozzi callable to R-21's 1% tolerance for that fixture. With settlement after the curve's date no bound is stated (R-21).

## 9. Bonds with embedded options (R-29)

Built (#71): the `DiscountingModel` columns. Built (#72): the `LatticeModel` column but for the effective measures, key-rate DV01 and vega, which are #73's (section 20). Built (#73): those (section 21).

| Measure | `DiscountingModel`, no rate-dependent option | `DiscountingModel`, a rate-dependent option | `LatticeModel` |
|---------|-----------------------------------------------|-----------------------------------------------|----------------|
| price, PV, accrued | value | value | value |
| yield, redemption, yield risk (R-14, R-17) | to the convention's redemption | to the convention's redemption | to the convention's redemption |
| yield to worst, worst date | value | value | value |
| z-spread and its durations | options by the convention | options by the convention | options by the convention |
| OAS and its durations | the z-spread's (R-16) | `NOT_APPLICABLE` | the lattice's, or the curve's under `Scope.RATE_DEPENDENT_OPTIONS` (F-007 R-22) |
| effective measures, key-rate DV01 | on the curve, options by the convention | `NOT_APPLICABLE` | on the lattice, recalibrated |
| vega | `NOT_APPLICABLE` (no volatility) | `NOT_APPLICABLE` | on the lattice; under `Scope.RATE_DEPENDENT_OPTIONS`, an instrument with no rate-dependent option has vega 0 exactly, since its value does not depend on the volatility |
| average and maximum life | the z-spread's (F-006 section 6) | the z-spread's | the lattice's (F-007 R-18), or F-007 R-23's on the curve |
| any measure, from an `OASQuote` | the z-spread's quote (F-007 R-22) | `NOT_APPLICABLE` | the lattice's; under `Scope.RATE_DEPENDENT_OPTIONS`, for an instrument with no rate-dependent option, the z-spread's quote (R-16, D-8) |

The yield measures exercise the options by the convention at settlement, as F-006 does. That is the market's convention for a yield, and it holds under every model. For terms whose cash flows read a factor that does not move with the curve, the effective measures and key-rate DV01 are `NOT_APPLICABLE` under every model (R-24a).

## 10. The bond's facade (D-1, R-33)

Built (#74), as section 22.2 says: `accruedInterest` and `notional` stay the bond's own, and a quote of the variable asked for gives its own value.

`PricingContext.forInstrument(instrument, scenario)` builds the context the engine uses for a bond, which follows the bond's market:
- the model is `LatticeModel.bdt()`;
- the option convention is the market's default;
- the yield and yield-to-worst solvers take the market convention's settings (`MarketConvention.getYieldSolverConfig`), with their method left to section 12.4's default where the market's config sets none;
- the symbols are not overridden: R-09 resolves them from the quote, then the quote's market, then the bond's market, as the bond's methods do today;
- the cache is `PricingCache.none()`.

`Bond` keeps these as default methods of the interface, so `AbstractBond` holds none of the analytics:

```java
double presentValue(LocalDate tradeDate, Scenario scenario);   // the model's value at a zero OASQuote on the market's symbols
double presentValueFromQuote(Quote quote, Scenario scenario);
double priceFromQuote(Quote quote, Scenario scenario);
double yieldFromQuote(Quote quote, Scenario scenario);
double yieldToWorstFromQuote(Quote quote, Scenario scenario);
double zSpreadFromQuote(Quote quote, Scenario scenario);
double oasFromQuote(Quote quote, Scenario scenario);
double accruedInterest(LocalDate settleDate, Scenario scenario);
double notional(LocalDate settleDate, Scenario scenario);
Analysis analyze(Quote quote, Set<? extends Measure<?>> measures, Scenario scenario);
```

- **The OAS** follows D-8's one rule. For a bond with no rate-dependent option quoted by price, yield or benchmark spread (`SpreadQuote`), `oasFromQuote` returns the z-spread, where today it solves on the lattice. From a `ZSpreadQuote` it returns the quoted spread, as today. `RELEASES.md` records the change.
- **`FixedRateBond` and `FloatingRateBond`** (D-10). Their default methods that return a `double` stay. Each builds a scenario holding the curve or rate path it is given, under the bond's market's symbol (`Scenario.builder().addFactor(...)`), and calls the facade. A method given no curve or path builds an empty scenario, as today. Those that return `YieldAnalysis` or `ZSpreadAnalysis` become `analyze(…, Set<? extends Measure<?>> measures)` overloads with the same leading parameters. Section 11 lists each.
- **Errors.** A scalar facade method returns `getDouble`, so it throws `MeasureException` where the engine reports an error. The exception's cause is the original `MissingFactorException`, `SolverException`, `LatticeCalibrationException` or `IllegalArgumentException`.
- **The bond's own conventions.** `getOptionConvention()` stays and returns the market's default (R-07). `PricingTerms` for a bond is built from its accessors.
- **`Instrument.presentValue` and `presentValueFromQuote`** stay, with the same delegation.

## 11. What goes, and where each choice survives (R-33)

Built (#74), as sections 22.3, 22.4 and 22.4a say.

| Today | Becomes |
|-------|---------|
| `presentValueFromPrice`, `presentValueFromYield`, `presentValueFromZSpread`, `presentValueFromOAS` | `presentValueFromQuote` with that quote type |
| `priceFromYield`, `priceFromZSpread`, `priceFromOAS`, `priceFromYieldToWorst` | `priceFromQuote`. The price from a yield to worst: `analyze` with `Measures.PRICE_TO_WORST` and a `YieldQuote` (section 22.11, since #74's review; it was `PRICE` under `OptionConventions.ONLY_OPTIMAL_CALLS`, which agrees for the library's options). That walk is the lowest price over the in-whole calls and maturity, the redemptions of `priceFromYieldToWorst` (`CashflowYieldToWorstCalculations`, ONLY_OPTIMAL_CALLS; checked in review round 1), and section 18's test against today's method shows it |
| The methods named for OAS, which value every bond on the lattice (F-007 R-24): `presentValueFromOAS`, `priceFromOAS`, `priceAnalysisFromOAS`, `oasFromPrice`, `oasAnalysisFromPrice` | a context with `LatticeModel.bdt(Scope.ALL)`. The facade's OAS follows D-8's one rule |
| `priceAnalysisFrom*`, `yieldAnalysisFrom*`, `yieldToWorstAnalysisFromPrice`, `zSpreadAnalysisFrom*`, `oasAnalysisFrom*` | `analyze`, with the measures that the analysis type's getters gave (below) |
| `yieldFromPrice(quote, scenario, SolverConfig)` and the others with a `SolverConfig` | the context's solver for that variable |
| `yieldFromPrice(quote, basis, scenario)`, `yieldToWorstFromPrice(quote, basis, scenario)` | `Measures.yield(basis)`, `Measures.yieldToWorst(basis)` |
| `Bond.withOptionConvention`, the builders' `setOptionConvention` | the context's option convention (R-07) |
| `Bond.hasRateDependentOptions()` | `hasRateDependentOptions(OptionConvention)` |
| `BondAnalysis.getPrice`, `getPresentValue`, `getAccruedInterest`, `cleanPrice`, `dirtyPrice`, `getRateOrSpread`, `getSettleDate` | `PRICE`, `PRESENT_VALUE`, `ACCRUED`, the price and PV again, the solved measure, `Analysis.getSettleDate` |
| `getDuration`, `getConvexity`, `getPresentValueDerivatives` (raw dPV/dx, d²PV/dx²) | `MODIFIED_*`, `Z_SPREAD_*` or `OAS_*`; the raw values are −PV × duration and PV × convexity |
| `YieldAnalysis.getPriceToDate`, `getRedemptionPrice` | `REDEMPTION_DATE` and `REDEMPTION_PRICE`; from `yieldToWorstAnalysisFromPrice`, `WORST_DATE` and `WORST_PRICE`, the worst redemption's own date and price |
| `ZSpreadAnalysis.getPriceToDate` | `Z_SPREAD_REDEMPTION_DATE` |
| `yieldToWorstAnalysisFromPrice`'s `getDuration`, `getConvexity` and derivatives, at the worst redemption, with its `SolverConfig` overload | `modifiedDuration(YieldKind.TO_WORST, basis)`, `modifiedConvexity(YieldKind.TO_WORST, basis)` and `dv01(YieldKind.TO_WORST, basis)`, taken on the yield-to-worst solve and its selected redemption, with the context's yield-to-worst `SolverConfig` (R-17) |
| `getZeroCurve`, `getVolatility` | `Analysis.getCurve()`, `getVolatility()`: the curve and volatility the analysis used, as `Optional`s |
| `getAverageLife`, `OASAnalysis.getMaxLife` | `AVERAGE_LIFE`, `MAXIMUM_LIFE` |
| `calc`'s public static methods | `PricingEngine` on a `CashflowInstrument` (R-04), with the context's settings. Their `Function<Cashflow, LocalDate> discountTo` is `CashflowInstrument`'s discount-to function |
| `BondAnalysis.cleanPrice()` under a dirty price convention | `PRESENT_VALUE` less `ACCRUED` |
| `ZSpreadAnalysis.getTradeDate`, `OASAnalysis.getTradeDate` | `Analysis.getTradeDate` |
| `FixedRateBond`'s `presentValueFromQuote(quote)`, `presentValueFromPrice`, `presentValueFromYield`, `presentValueFromZSpread`, `priceFromQuote(quote)`, `priceFromYield`, `priceFromZSpread`, `yieldFromQuote(quote)`, `yieldFromPrice`, `zSpreadFromPrice`, `accruedInterest(settleDate)` | kept, each calling the facade with a scenario built from the curve it is given, or an empty one (D-10) |
| `FixedRateBond.priceFromYieldAnalysis`, `priceFromZSpreadAnalysis`, `yieldFromPriceAnalysis`, `zSpreadFromPriceAnalysis` | `analyzeFromYield(tradeDate, yield, measures)`, `analyzeFromZSpread(tradeDate, zSpread, zeroCurve, measures)`, `analyzeFromPrice(tradeDate, price, measures)`, `analyzeFromPrice(tradeDate, price, zeroCurve, measures)` (D-10) |
| `FloatingRateBond`'s `presentValueFrom…`, `priceFrom…`, `yieldFrom…` and `zSpreadFromPrice` given a `RatePath` | kept, each calling the facade with a scenario holding the rate path under the bond's index symbol, and the curve where given (D-10) |
| `FloatingRateBond.priceAnalysisFromYield`, `priceAnalysisFromZSpread`, `yieldAnalysisFromPrice`, `zSpreadAnalysisFromPrice` | `analyzeFromYield`, `analyzeFromZSpread` and `analyzeFromPrice`, with the `RatePath` last before the measures (D-10) |
| A quote whose market is not the bond's | still accepted: its market gives the symbols (R-09) |
| `CurveBootstrapCalculations` in `calc` | the same class in `model.termstructure`. Built (#78); this design first said `model.curve` |
| `NewtonRaphsonWithBisectionSolver`, `math`, `math.algebra` | not exported (D-5) |
| Hipparchus `MathIllegalArgumentException` / `MathIllegalStateException` from a solve | `SolverException`. Built (#69) |

Section 16 lists these for `RELEASES.md`.

## 12. Solvers (R-26 to R-28a)

Built (#69), but for what 12.3 and 12.4 mark as #70's and #71's (the user's decision on #69, 2026-11-19: those parts need the compiled cash flows and the pricing context, which #70 and #71 build). Every solve the library makes today goes through `math.RootSolvers`: `calc`'s yield, yield to worst, z-spread and OAS, `RateLattice`'s calibration, the curve bootstrap and `SimpleFractionCompounding.impliedRate`.

### 12.1 `SolverConfig`

`SolverConfig` keeps what it has:
- `getAccuracy()`, the accuracy on the variable;
- `getMaxEvals()`;
- `getMinValue()` and `getMaxValue()`, the bounds, which are the bracket, as today.

It gains:
- `getFunctionAccuracy()`, the accuracy on the residual, in the units of the function solved: per 100 of present value for a price↔yield or spread solve, and a discount factor for a lattice level. A constructor without it gives `Double.POSITIVE_INFINITY`, which is no residual test. Every config the library defines sets one (section 12.4).
- `getMethod()`, an `Optional<SolverMethod>`. Empty means the variable's default (section 12.4).

It stays free of Hipparchus types. F-006 D-8 ("the yield solver is not otherwise changed") gains a line saying that F-001 adds the residual stop and the method. Built (#69), with `withFunctionAccuracy`, which the curve bootstrap uses for a residual that scales with each input's present value. A function accuracy that is not positive is refused.

### 12.2 The bracket and the stop

- **The bracket.** Each solve brackets its root between the bounds, as the solver does today: if f(min) and f(max) have the same sign, it throws `SolverException(NO_BRACKET)`. It does not widen the bracket.
- **The stop.** The solve converges when the root is located within the accuracy of xₙ (|xₙ − xₙ₋₁| ≤ accuracy, or f(xₙ) = 0, or a sign-change bracket no wider than the accuracy holds xₙ; R-27) and |f(xₙ)| ≤ function accuracy, both at once.
- **The other failures.** A NaN anywhere, or an infinite value inside the bracket, throws `NOT_FINITE`. An infinite value at a bound still gives its sign, as today (`requireNotNaN`), so a solve over the bounds ±`Double.MAX_VALUE` still brackets. Running out of evaluations throws `MAX_EVALUATIONS`.

### 12.3 The methods

Both live in `math`, which is not exported (D-5), so that `model.lattice` and `model.termstructure` (the curve bootstrap, #78) reach them without depending on the engine.

- **`NEWTON_BISECTION`.** `rtsafe` (Press et al., section 9.4), on primitives:
  - It takes the Newton step when it lands inside the bracket and shrinks |f| by at least half, and bisects otherwise.
  - It updates the bracket with the value just computed (#8's fix kept).
  - The derivative comes from the compiled cash flows' derivative evaluation, in the same pass as the value, so the primitive path allocates nothing. Each cash flow's derivative is the basis's `Compounding.discountFactorDerivative(rate, years, frequency)`, a new default method of the open interface `rate.Compounding`. Its default throws `UnsupportedOperationException`, and every `Compounding` in `rate` overrides it with its closed form.
    - Built (#69): the solver on primitives, over a `DifferentiableFunction` that gives the value and the derivative in one call, with the stop of 12.2; and `discountFactorDerivative` with its five closed forms. A zero-length step, which a bisection between two adjacent doubles gives, is not a location test. Once the bracket is no wider than the accuracy, its other end, evaluated before it shrank, is accepted if its residual is within the function accuracy, in both methods (Codex's review): without that, bounds of two adjacent doubles whose upper end meets both tests ran out of evaluations. Today's solves give the solver their `DerivativeStructure` evaluation through `DifferentiableFunction.lessTarget`, the curve bootstrap its central difference, and `impliedRate` a closed-form derivative of its residual: the difference of the factor's and the target's logarithms, finite where the factor overflows, while they differ by more than 1e-3, and the factor's relative residual (cf − C)/C within that, where two rounded logarithms could be equal away from the root (Codex's reviews: 10,000 over 2,000 years overflows at the bracket's midpoint, and 2^100 over two years has equal logarithms a whole unit from the root). Ends that already meet both tests are accepted before any other point is evaluated, in both methods (Codex's review). `impliedRate`'s residual accuracy is 1e-12, or a few times the factor's change over a rounding of 1 + y/M where that is wider, near y = −M, where the nearest doubles cannot meet 1e-12 (Codex's review: a factor of 1e-12 over two years). The Brent wrapper goes on by its own bisection when `BrentSolver` asks for a point outside the bounds, which its midpoint can give by overflowing on the widest bounds (Codex's review).
    - Built by #70 (the user's decision on #69): the derivative from the compiled cash flows, with `discountFactorDerivative`, which needs them. Built (#70): the yield's and the z-spread's solves, in `calc` and on the primitive path, take it from the compiled evaluation in the same pass as the value (section 14.1). The yield to worst's function, the lowest of several prices, and the OAS's keep their `DerivativeStructure` derivative.
  - For a caller's own `Compounding` without the method, the solve uses `BRENT`, and the result's notes hold `SOLVER_FALLBACK`. Built by #70 and #71, with the evaluation that needs the method and the notes (the user's decision on #69). Today's solves take their derivative from `DerivativeStructure`, which any `Compounding` gives. Built (#70): for the yield and the z-spread, the engine's primitive path falls back to `BRENT`, whatever method the `SolverConfig` names, since it uses no automatic differentiation (R-37); the note is #71's, with `Analysis`. `calc`'s methods keep Newton, its derivative from the compiled form's `DerivativeStructure`, as before #70 (the user's decision on #70, 2026-11-22), and fall back to nothing. Built (#71): the note, on `analyze`'s yield, yield to worst, z-spread and model spread (section 19.6).
- **`BRENT`.** Hipparchus's `BrentSolver`, wrapped:
  - The wrapper records each point it evaluates, and keeps the tightest pair with a sign change, since `BrentSolver` returns only a root.
  - It maps the solver's exceptions to `SolverException`.
  - It applies R-27's stop itself, to the points it recorded, with one predicate for its return and for its bisection fallback. A point x is accepted when both of these hold:
    - the location test: f(x) = 0 exactly, or a recorded sign-change pair that holds x is no wider than the accuracy. *Built reading (#69):* the last step is not a location test for `BRENT`. When its interpolation stalls, `BrentSolver` steps by its own tolerance, so two points within the accuracy of each other can lie far from the root: under an infinite function accuracy, `OASLatticeBulletTest.widestSolverBounds` was answered −5e-6 for an OAS of −0.01. R-27's stop is an "only when", so a test stricter than its three ways of location keeps to it. The wrapper gives `BrentSolver` half the accuracy, so its own stop leaves a pair no wider than the accuracy;
    - the residual test: |f(x)| is within the function accuracy, which is no test when that accuracy is infinite (a `SolverConfig` made without one).
  - A small residual alone is never enough: near a flat root it can hold far from the root, which is what the two-part stop refuses. A narrow bracket that does not hold x within the accuracy is no proof either. So an exact root reached on a long step is kept (Codex's review: f(x) = x − 0.3, reached from 1 with two evaluations left), and a near-zero residual far from the root is not.
  - Built (#69): it stops `BrentSolver` at the first point accepted.
  - Otherwise it goes on by bisection within the recorded pair. Each bisection halves the pair, so the location test is met once the pair is no wider than the accuracy. It uses the evaluations left of the one budget, `getMaxEvals()`, and throws `MAX_EVALUATIONS` when they run out.

### 12.4 The defaults

Today's accuracies, evaluations and bounds (`BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG` and `DEFAULT_SPREAD_SOLVER_CONFIG`, `RateLattice.CALIBRATION_SOLVER_CONFIG`) are kept. They gain a method and a residual:

| Variable | Method | Accuracy | Function accuracy | Most evaluations | Bounds |
|----------|--------|----------|-------------------|------------------|--------|
| yield | `NEWTON_BISECTION` | 1e-5 | 1e-6 per 100 | 20 | [−0.10, 0.20] |
| yield to worst | `NEWTON_BISECTION` | 1e-5 | 1e-6 per 100 | 20 | [−0.10, 0.20] |
| z-spread | `NEWTON_BISECTION` | 1e-5 | 1e-6 per 100 | 20 | [−0.10, 0.20] |
| OAS on a lattice | `BRENT` | 1e-5 | 1e-6 per 100 | 100 | [−0.10, 0.20], within F-007 R-13a's domain |
| OAS on the curve (R-16) | the z-spread's | | | | |
| a lattice level | `NEWTON_BISECTION` | 1e-12 | 1e-12 on the discount factor | 100 | the bracket the calibration finds (F-007 R-07) |
| the curve bootstrap | `NEWTON_BISECTION` | its `KNOT_ACCURACY` | its `REPRICING_TOLERANCE`, 1e-10 × max(\|PV\|, 1), on the input's present value | its `KNOT_MAX_EVALS` | its bounds |
| the US markets' yield (`USMarketConventions.YIELD_SOLVER_CONFIG`) | empty: the variable's default | 1e-12 | 1e-8 per 100 | 200 | [−0.5, 1.0] |

- **Why these residuals.** A residual of 1e-6 per 100 is a hundredth of a cent per 100. A 30-year bond's dP/dy is near 1,500, so the residual holds the yield to about 1e-9, which Newton reaches within the 20 evaluations. Section 18's solver tests show a 30-year bullet and the Fabozzi callable converge within them.
- **The OAS's 100 evaluations.** `BRENT` needs more than Newton.
- **The yield to worst** uses `NEWTON_BISECTION` like the yield. Under `ONLY_OPTIMAL_CALLS` the two are the same function (F-006 design section 12), so they give the same value.
- **A market's settings.** A market's `getYieldSolverConfig()` sets the yield's and the yield to worst's settings for its instruments' facade context, and their method only if it sets one. The facade context is #71's and #74's.

Built (#69): the table's methods, residuals, evaluations and bounds, in `BondCalculations` (with `DEFAULT_OAS_SOLVER_CONFIG` new, which the bond's OAS methods take in place of the spread's), `RateLattice.CALIBRATION_SOLVER_CONFIG`, `CurveBootstrapCalculations` and `USMarketConventions.YIELD_SOLVER_CONFIG`. A caller's `SolverConfig` without a method takes the variable's: `NEWTON_BISECTION` for the yield, the yield to worst and the z-spread, `BRENT` for the OAS on a lattice. The context that sets one per variable is #71's.

## 13. The exported API (R-34, R-35, D-7)

- **The module name.** `quant-analytics`'s jar manifest declares `Automatic-Module-Name: com.soliscode.quant`, through the jar plugin's `archive` configuration in `quant-analytics/pom.xml`. That is not a gate setting.
- **What is exported.** The exported packages are every package of the module except:
  - `calc`, `math` and `math.algebra`;
  - `pricing.internal`.

  The new `pricing` and `pricing.model` are exported. Built (#71): there is no `pricing.model` or `pricing.internal` (section 19.1), so the list is every package but `calc`, `math` and `math.algebra`. The list is a constant in the exports test, and `architecture.md` section 3 names the packages that are not exported. As an automatic module, the jar still opens every package on the module path. The list is the API contract that the test enforces until `module-info.java` can (D-7).
- **The exports test** (R-35). It walks each exported package's public types by reflection, from the class files on the test class path. It checks every public and protected member's signature, type parameters and supertypes included, and fails on a type from `org.hipparchus` or from a package of this module that is not exported. It lists every offender, not only the first. A second test fails when a main package exists that is in neither the exported list nor the not-exported list, so a new package must be placed.
- **What the test finds today, and the fix.**
  - `ZeroRateCurve.discountFactor(…, DerivativeStructure …)` moves to `math` as a static helper (D-5). Built (#75): to `calc`, as `CashflowZSpreadCalculations.discountFactor(curve, …)`, since `math` may not use `model.curve` (section 23.2).
  - Javadoc in exported packages that links to `calc` or `math.algebra` (`rate.Compounding`, `CashflowSchedule`, `ZeroRateCurve`) is rewritten to name the engine's types.
  - Any other offender the test finds is the implementing task's to fix the same way, or to put to the user if fixing it would remove a choice.
- **`module-info.java`** follows, as its own task, once Hipparchus declares a module name (#67). common-core and common-collection are explicit modules since their 1.0.0 (#89).

## 14. Performance (R-36 to R-41)

- **`CompiledCashflows`** (immutable; Built (#70) in `calc`, with slots, an order array and a `Discounting`, as section 14.1 says, in place of the layout below) holds:
  - `double[] times`, `double[] amounts`, `double[] notionals`;
  - per redemption stream, its offsets into those arrays;
  - the final-period bases as indices into a small array of `Compounding`s.

  Its key is every input of the compile step (section 5): the form, the instrument's identity, the trade and settlement dates, the option convention, the yield basis or the curve's identity by the form, and, where the terms' cash flows depend on the scenario or the terms have options, the scenario's identity (section 14.1). A yield's key holds the scenario's identity too where the terms have a yield view (F-002 design section 5, #92).
- **`PreparedInstrument`** (R-37) holds the compiled cash flows, the terms, the dates, and the context's solver settings for the yield and the z-spread, and the discount curve where the z-spread methods are used. `prepare` does all the lookups and allocation, once.
  - Its methods evaluate the arrays with `double` arithmetic only: no boxing, no `Algebra<Double>`, no iterator over a `List`, no capturing lambda, and no key built per call.
  - `yieldFromPrice` is the yield's configured method. Under the default `NEWTON_BISECTION`, it evaluates the value and the derivative together in one loop.
  - `analyze`'s yield uses the same evaluation and solve, so the two agree bit for bit.
- **The allocation test** (R-38). For a 30-year semiannual bullet in the US Treasury market:
  1. prepare the instrument once;
  2. warm the path with 10,000 calls;
  3. read `ThreadMXBean.getCurrentThreadAllocatedBytes()`;
  4. make 10,000 calls of each method;
  5. assert that fewer than 1,024 bytes were allocated.

  The test is skipped (`assumeTrue`) where the JVM does not measure a thread's allocation, as in `DoubleDateSeriesTest`. The JMH benchmark comes in the task filed once soliscode/soliscode-parent#24 is released.
- **`PricingCache`** (R-40) is a final class in `pricing`. Its public API names no internal type:
  - `PricingCache.none()` and `PricingCache.bounded(int maxEntries)`, which refuses `maxEntries < 1`;
  - `size()`, `getMaxEntries()` and `clear()`;
  - `<V> V get(Object key, Class<V> type, Supplier<? extends V> compute)`, the one memo method. The engine's internal key types are its keys.

  The implementation:
  - `get` looks the key up; on a miss it computes the value in full outside the map, then publishes it with `putIfAbsent` and returns whichever value won. No `computeIfAbsent` is nested on one map, which would throw `IllegalStateException("Recursive update")` when a lattice entry needs a compiled-cash-flow entry. Another thread never sees half a value.
  - Once full, it evicts the oldest entry, in insertion order, through a `ConcurrentLinkedQueue`.
  - The cache is the engine's one mutable type, and its Javadoc says so. Architecture section 4 gains it.
- **Identity keys.** The instruments, curves and volatilities are immutable (constitution section 6), so their identity stands for their value. Two equal curves built apart miss the cache; they do not give a wrong value. Dates, conventions, bases and the model's parameters are compared by value.
- **Threads** (R-41). The engine, context, models and measures hold no mutable state but the cache's. `Analysis` copies what it holds.

### 14.1 The compile and evaluation steps, as #70 builds them

Built (#70).

**Where they live.** `CompiledCashflows`, with its `Discounting` and its solve's `Scratch`, and `CompiledYield`, the yield on it with the closed form and the refusal, are public types of `calc`, which is not exported (D-1; until #75 the list is not enforced). `calc`'s own present value, yield and z-spread methods run on them, so they cannot be in an engine package: `calc` is layer 11 and the engine's packages are above it (architecture.md section 3). The engine reaches them from `pricing`.

**The compile step.** It reads every date and amount of the walk of F-006 design section 2 once, and keeps them in arrays:
- **The slots.** Each date that something is discounted to: each remaining cash flow's date discounted to (the discount-to function's), and each exercise date in the walk. A `Discounting` gives the discount factor from settlement to a slot.
- **The cash flows the buyer receives** (`CashflowSchedule.remaining`), in the schedule's order. For each: its slot, its amount on the notional outstanding before it (F-007 R-12, #50) and, for a principal payment, the notional it redeems and its years from settlement to its payment date on the life's day count. A floating amount is read here, from the scenario.
- **The order of the walk.** The walk adds, at each exercise date from the last back, the cash flows not yet added that are scheduled on or after it, from the last index down, then the rest. Which cash flows those are depends on dates alone, never on an exercise decision, so the compile step records the order once: one array of indices, and the index where each exercise date's additions start.
- **Each exercise date**, from the last back: the option and its strategy, whether it is certain, the notional left there, its slot, whether its stream is discounted with the final-period basis, the interest at redemption (`interestAtRedemption`) and its years on the life's day count. One whose notional left is zero is marked to be skipped, as the walk skips it. The cash flow an exercise pays (`getCashflowOnExercise`) is read in the evaluation, where the option is exercised, as today: an option not exercised is not asked for it.
- **The maturity stream**: whether it is discounted with the final-period basis, and its redemption's date and price. Where nothing remains, the result the walk gives then (F-006: a present value of zero, with the settlement date, where an option remains).

`calc` takes plain inputs, never a `pricing` type: the period dates (empty or not), and for a discount bond its redemption's three dates and its notional. `pricing` maps a `TimeMeasure` onto them. The final period of a stream is read as the walk reads it today: from the coupons' accrual periods where the period dates are empty (a coupon schedule, `TimeMeasure.CouponPeriods` with none), and from the period dates otherwise, the period with c<sub>j−1</sub> < u ≤ c<sub>j</sub> for the stream's redemption date u. A discount bond (`TimeMeasure.DiscountBond`) compiles from its redemption's three dates (scheduled, paid and discounted to), its notional, the schedule's original notional, as `ZeroCouponBond` gives `DiscountBondYieldCalculations` its `getOriginalNotional()`, and the amount the redemption pays on it, `getCashAmount(scenario, notional)`: the notional at par, as `DiscountBondYieldCalculations` takes it, and a premium where a caller's terms redeem at one (Codex's code review). The discount front end keeps that walk's own rules where they differ from the coupon walk's:
- its exercise dates are those after settlement and not after the scheduled maturity, where the coupon walk's are not after the last remaining payment date;
- its amounts are on the notional given, and its options read the scenario given: the empty one from `DiscountBondYieldCalculations`, which takes none, and the context's on the primitive path, so that a caller's option that reads a factor finds it (Codex's code review);
- a full exercise reports the exercise's cash as its redemption price, where the coupon walk reports cash ÷ notional left × original notional, which differs in the last place;
- settlement on or after maturity gives a value of zero with the settlement date as the redemption date, option or none;
- no exercise is skipped for want of notional, where the coupon walk skips one whose notional left is not positive. With a notional of zero, a share of nothing redeemed is zero, not 0/0, so the walk forms no NaN of its own; whatever the option's cash flow on no notional is, the value is what it was (the stand-in's code review).

The two front ends fill the same arrays; there is one evaluation. The z-spread always compiles through the schedule front end, whatever the time measure, as `AbstractBond`'s z-spread methods value a zero today through `CashflowZSpreadCalculations` on its schedule.

**What is read eagerly.** The compile step reads at once what the walk it replaces read only when it needed it: a year fraction on a basis a stream may never use, a curve's rate and years at each slot, an exercise's life years before it is exercised. A caller's day count or curve may refuse some of those (a calendar day count outside its years, a curve that does not reach a date). So each such value is read once and, where refused, marked and asked again where the walk uses it, so that the refusal is thrown only where the walk replaced would have thrown it; the slot of an exercise skipped for want of notional is not read at all (Codex's code reviews). Nothing is refused for the library's day counts and curves over their ranges, so this changes no value and no cost.

**The evaluation step.** One walk over the arrays, for a `Discounting` and a value x of its variable (a yield or a spread). It adds each cash flow as its amount times the slot's discount factor on the stream's basis, and decides each exercise on the `double` value as the walk does today (`isExercised`, a certain redemption always), in the same order and with the same arithmetic as the walk it replaces, so a present value is bit for bit what it was. It has three forms over the same arrays, in the same order and with the same arithmetic: one loop, and, for a walk with no exercise date and nothing to record, a second loop that keeps its state in locals, so that it allocates nothing (R-38):
- the value alone, on primitives;
- the value and its first derivative in x in the same pass, on primitives, for Newton: each discount factor's derivative is the discounting's (below);
- an analysis, which also records the redemption the value is to, the average life, and a weight for each slot on each stream: once its decisions are made the walk is linear in the discount factors (an addition adds amount × D on the stream current at that point, which a full exercise switches to the exercise's; a full exercise replaces the value with payment × D, a partial one scales it by the share not redeemed and adds payment × D), so the value is Σ w<sub>j,b</sub>·D<sub>j,b</sub> over each slot j and stream b, the bond's or the final-period one. The analysis's `DerivativeStructure` has that sum's derivatives, with each D<sub>j,b</sub> the discounting's `DerivativeStructure` at the caller's x as given, of its order and parameters, so `calc`'s public methods that take a `DerivativeStructure` yield or spread keep any order; its value is set to the `double` walk's. So a `YieldAnalysis` or `ZSpreadAnalysis` has the price that `priceFromYield` or `priceFromZSpread` gives, bit for bit, where it took it from the `DerivativeStructure` walk until #70.

**`Discounting`.** A sealed interface, with the four implementations the compiled form makes: the three below, and a constant one for the closed form. The factor from settlement to a slot, on the bond's stream or the final-period one, at x; its derivative in x; and its `DerivativeStructure` form. Three:
- **A yield** on a basis and its final-period basis (the basis itself where it has none). It holds each slot's years on each basis's day count from settlement, a year fraction the day count refuses (a calendar day count outside its years) marked and asked again where the walk uses it, so that a basis the walk never uses for a slot cannot fail it (Codex's code review); a factor is `Compounding.discountFactor(x, years, frequency)`, which is what `InterestRateBasis.discountFactor(x, settlement, date)` computes. Its derivative is `Compounding.discountFactorDerivative`.
- **A spread over a `ZeroRateCurve`**, both streams alike, as the z-spread discounts today. It holds each slot's zero rate and years from the curve's date, and settlement's, so a factor is the curve basis's `discountFactor(r + x, t)`, times its `compoundFactor(rₛ + x, curve date, settlement)` where settlement is not the curve's date: `ZeroRateCurve.discountFactor(settle, date, x)`'s arithmetic, the dated overload included where a caller's `InterestRateBasis` overrides it (Codex's code review), read from the class as the derivative is; otherwise the factor over the years computed once, which is what the dated overload computes. The years of each slot are read from `getDayCount()` once; a subclass that overrides `getDayCount()` alone, against the day count it was built with, contradicts itself, and its factors follow `getDayCount()` (the stand-in's code review, accepted). For such a basis, with settlement after the curve's date, the discounting has no derivative it knows, and the solve takes `BRENT` (Codex's code review). Its derivative is the product rule's, the settlement factor's being −D′/D² of the discount factor at settlement, the compound factor being its reciprocal.
- **Two functions of two dates**, the bond's and the final-period one, for the methods that take a `BiFunction` (`presentValueToMaturity`, the package's walk). They have no derivative; their `DerivativeStructure` form is not used.

A discounting whose compounding has no closed-form derivative, a caller's own `Compounding` that does not override `discountFactorDerivative`, says so: the discounting reads from the compounding's class whether it overrides the method, without evaluating it, since a caller's `Compounding` may refuse some rates (Codex's review: one defined for positive rates only, which a probe at zero would make fail on a price alone). A class can override the method and still have none, a caller's `Compounding` that delegates every call to one without it, say: a Newton solve that meets `UnsupportedOperationException` from the derivative solves again by `BRENT` (the stand-in's round 3). Only the derivative's refusal is caught, marked as its own where a discounting calls `Compounding.discountFactorDerivative`, and nowhere else (a curve's derivative also takes the discount factor to settlement, whose refusal is the value's: Codex's review); one from the value path, a caller's option or compounding refusing a rate, propagates, since `BRENT` might never visit that rate and so return a root the walk could not value (Codex's review). Its solves on the primitive path then take `BRENT` whatever method the `SolverConfig` names; `calc`'s take Newton with the derivative from the compiled form's `DerivativeStructure`, as before #70 (section 12.3; the user's decision on #70, 2026-11-22).

**The solves.** The yield and the z-spread solve f(x) = PV(x) − PV on the compiled form, its value and derivative from the evaluation's second form. `CompiledCashflows.solve` takes the configuration's method, by default the variable's (section 12.4), or one the caller resolved, and calls the Newton solver or the Brent wrapper itself, so `calc`'s methods and the primitive path are one solve. The closed-form yield of one payment left (F-006 design section 10.4) is read from the compiled form, with its bound check as today: every kept cash flow on one slot, no exercise date in (settlement, that date], and the basis read from the walk itself, valued with a factor of one on one stream and zero on the other (a constant `Discounting`). The yield to worst's function, the lowest of several prices, each from the compiled form, keeps its `DerivativeStructure` solve, and so does the OAS on a lattice, which is F-007's walk, not this one.

**The terms (R-03), a first cut.** `Priceable` gives `getMarket()` and `getPricingTerms()`. `PricingTerms` is a final value made by a builder from a `CashflowSchedule`, a `MarketConvention` and a `PriceConvention`, with:
- the embedded options (by default none), the default option convention (by default `OptionConventions.ALL_NEVER`) and the yield basis (an `Optional`; by default none);
- the discount-to function (by default the market convention's `DiscountTo`: `Cashflow::getScheduledDate`, `Cashflow::getDate`, or since #92 the first but for the redemption, by `DiscountTo.dateFor`);
- the time measure (by default `CouponPeriods` with no period dates);
- the accrued interest and the notional at a date, each a `DateAmount` (`double at(LocalDate, Scenario)`), by default the schedule's accrued interest and remaining notional, as `calc` computes them;
- whether the cash flows depend on the scenario, by default whether any is uncertain (`Cashflow.isUncertain`).

`TimeMeasure` is a sealed interface with two final classes, `CouponPeriods` and `DiscountBond`, made by `TimeMeasure.couponPeriods(periodDates)` and `TimeMeasure.discountBond(periodDates, zeroCouponConvention)`, with JavaBean getters. R-03's refusals are the builder's: period dates not strictly increasing, or a `DiscountBond` whose convention is not the market convention's (`getZeroCouponConvention()`), each an `IllegalArgumentException` naming `timeMeasure`. A `DiscountBond` measure also needs a schedule whose one cash flow is a principal payment, which the discount-bond calculation values; any other schedule is refused the same way.

`AbstractBond` implements `Priceable`: its terms are its cash flows, options, option convention (`getOptionConvention()`, the terms' default, which the context's convention overrides since #71; its removal from the bond is #74's), yield basis, price convention, market convention, discount-to function and accrued interest (its own `accruedInterest`, so that a subclass's convention is kept: Codex's code review; for the library's bonds it is what `calc` computes), with `CouponPeriods` and no period dates. `ZeroCouponBond`'s time measure is `DiscountBond` with its period dates and its market's zero-coupon convention. `Instrument` does not extend `Priceable` in #70: adding an abstract method to the open interface `Instrument` breaks a caller's own instrument, which since 0.1.1 is the user's decision (CLAUDE.md, "Tasks"); R-03's `Instrument extends Priceable` is left to #71, which puts it to the user. Every bond of the library is a `Priceable` through `AbstractBond`. Each terms' currency is #71's, with D-6.

**`PreparedInstrument`.** `prepare(instrument, tradeDate, settleDate)` reads the terms and compiles each form once, under the context's scenario and the terms' default option convention:
- the yield's compiled form, with the terms' discount-to function and time measure, and its yield discounting. Terms with no yield basis have none, and the two yield methods throw `IllegalStateException`;
- the z-spread's, with payment dates, as the z-spread discounts today, and a discounting on the curve the instrument's market names (`getDiscountCurveSymbol()`, R-09) in the scenario, both made at the first z-spread call, so that a curve the yield does not need, one that does not reach maturity say, or an index level that only the money cash flows need (#98), fails no call but the z-spread's (Codex's code review). The z-spread's form measures its life on Actual/365 Fixed, which refuses no date, since the primitive path reports no life; #71's analysis, which reports one, compiles on the curve's day count. Where the scenario has no such curve, the two z-spread methods throw its `MissingFactorException`, and the yield methods still work. A curve's discounting with no slot asks the curve nothing, as the walk it replaces did not;
- the accrued interest at settlement, and the price convention;
- the solvers: the context's for each variable, else section 12.4's default (`BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG`, `DEFAULT_SPREAD_SOLVER_CONFIG`), as section 3 says; a market's settings reach it only through a context that sets them, as `forInstrument` will (#71, #74). A closed-form yield is bounded where the context gives the yield's configuration, as a bond's methods bound it where a configuration is given. The method of each is resolved once, here.

`prepare` refuses a null instrument or date with `NullPointerException` naming it. The methods refuse a value that is not finite with `IllegalArgumentException` naming it, and refuse a yield or a z-spread where no cash flow remains, as `calc` does (#54). Without the scenario's curve, each z-spread call throws a new `MissingFactorException` from the lookup. Under a context that sets the market's yield configuration, they give the values that the bond's methods give today, bit for bit, since they run the same compiled evaluation and solve.

**No allocation.** The four methods read the arrays with `double` arithmetic. A solve needs a function of x less its target, and an array for Newton's derivative, which `NewtonRaphsonWithBisectionSolver` made per solve. It gains an overload that takes that array. `SolverConfig.getMethod()` makes an `Optional` per call, so the primitive path resolves the method once in `prepare` and calls the solver of that method directly. One static `ThreadLocal` holds a small mutable solve object per thread (one, not one per instrument, so that a pool's threads do not keep an entry per instrument), so after a thread's first call a bullet's yield methods allocate nothing under the default method, Newton with bisection, which R-38's test measures (the z-spread's run the same walk and solve, and are not measured) (a `BRENT` solve, chosen or fallen back to, allocates its function and the wrapper's state), and the instrument stays safe to share: the state is scratch, read and written within one solve on one thread, cleared when it ends, and never decides a result. The walk runs a caller's code (an option's exercise test, a caller's `Compounding`), which could start another solve on the same thread; a solve that finds the thread's scratch in use takes a new one. A bond with options still allocates the cash flow of each exercise taken (`getCashflowOnExercise`, read lazily as today); R-38 is a bullet's.

**The compile step's key.** `CompileKey`, package-private in `pricing`, which #71's cache uses (section 19.7): the form (the yield's, with the terms' discount-to function and the yield basis's day count, or the z-spread's, with payment dates and the curve's day count), the instrument's identity, the trade and settlement dates, the option convention, the yield basis for the yield's form or the curve's identity for the z-spread's, and the scenario's identity (`IdentityKey`, section 14) where the terms' cash flows depend on the scenario or the terms have options, since the compiled walk asks the options for their exercise and its cash flow under the scenario it was compiled with (Codex's review: a fixed schedule with an option of a caller's own that reads a factor). So an option-free fixed-rate bond's yield key is the same under any scenario (its z-spread key changes with the scenario's curve), a floating one's, or one with options, is not, and the two forms never share one.

**Tests** (with section 18's allocation test):
- every test of `calc` and `instrument`, F-006's among them, runs unchanged;
- the compiled walk against the walks it replaces, bit for bit in every field of the analysis (value, redemption date and price, average life), for a bullet, a callable under each convention, an amortizer with a partial call, a zero with a call and a floating coupon. Both walks it replaces, the coupon one and the discount bond's, are kept in the test, copied from `main` before #70, so that the comparison is to the code as it was;
- the analysis at a `DerivativeStructure` of order 3, against the order-2 one and a central difference;
- the first derivative of the second form, and the analysis's first and second, against central differences (section 17's tolerances);
- `PreparedInstrument` against the bond's methods, bit for bit: a US Treasury 30-year bullet, a callable, a callable zero and an option-free one (`DiscountBond`), a bullet settled in its final period, and a bond with a floating coupon under two scenarios; and the round trip of each pair;
- the closed form of one payment left, for the option-free zero and the bullet in its final period: returned outside the default bounds under a bare context, refused (`NO_BRACKET`) under one that sets the yield's settings;
- each refusal: R-03's three of a time measure, a value that is not finite, no cash flow left, no curve for the z-spread with the yield still working;
- a `Compounding` of the test's own without `discountFactorDerivative`, which counts its `DerivativeStructure` calls: `calc`'s solve differentiates, the primitive path's does not (`BRENT`), whatever method the configuration names, each to the root Newton finds within the accuracy;
- `CompileKey`: equal under two scenarios for fixed cash flows, unequal for floating ones and for fixed ones with an option;
- a `Compounding` of the test's own that refuses a rate of zero, which prices a bond at 5% and solves its yield;
- a `Compounding` that delegates every method to one without `discountFactorDerivative`, whose yield is solved by `BRENT`; and one whose `discountFactor` throws `UnsupportedOperationException` at some times, which propagates from the solve, the z-spread's among them with settlement after the curve's date, where only the derivative's arithmetic calls it.

**What it changes for a caller** (`RELEASES.md`): the new types of `pricing` (`Priceable`, `PricingTerms` with `DateAmount`, `TimeMeasure`, `PricingContext`, `PricingEngine`, `PreparedInstrument`); `AbstractBond` implements `Priceable`; the public `calc.CompiledCashflows`, its `Discounting` and `Scratch`, and `calc.CompiledYield` (public until #75 stops exporting `calc`); the Newton solver's overload that takes the derivative array; a solved yield or z-spread can move within the solver's accuracy, its Newton derivative now coming from the closed form where it came from `DerivativeStructure`; on the primitive path a caller's own `Compounding` without `discountFactorDerivative` is solved with `BRENT` even where the configuration names `NEWTON_BISECTION`, while `calc`'s methods keep Newton through `DerivativeStructure`; and an analysis's price and derivatives are the compiled walk's, so they can differ from before #70 in their last place. Nothing is removed.


## 15. Errors (R-31)

The run catches exactly these, from the step where they arise, and turns each into an `Error` for every measure that needs that step:

| Thrown | `MeasureErrorKind` |
|--------|--------------------|
| `MissingFactorException` | `MISSING_DATA` |
| `SolverException`, from any solve (R-28a), `SimpleFractionCompounding.impliedRate`'s included, which throws it in place of Hipparchus's exception | `NOT_CONVERGED` |
| `LatticeCalibrationException` | `CALIBRATION_FAILED` |
| `IllegalArgumentException` from a calculation of `calc` or a model (F-007 R-11 and R-13a, #54, F-006's refusals) | `INVALID_INPUT` |

`NOT_APPLICABLE` is decided before any step, from the terms and the model (and, as section 19.6 adds, from the quote, step 2, and at a present value of zero, step 9), except the one section 21.4 adds, at a bump the model's valuation cannot make:
- a yield measure for terms with no yield basis;
- the OAS family under a model that cannot value the instrument's rate-dependent options (section 9);
- vega under a model with no volatility;
- the curve-bump measures for terms whose cash flows read a factor that does not move with the curve (R-24a).

A refusal at the entry point (section 4) is thrown, not reported. Any other exception propagates: it is a fault.

`MeasureException` is unchecked, has a `serialVersionUID`, and carries the measure and the `Error`.

## 16. Results and public API that change (RELEASES.md)

The breaks, which each implementing task records in `RELEASES.md` as it makes them:
- **The methods that go.** `Bond`'s calculation methods other than R-33's, and the analysis types `BondAnalysis`, `YieldAnalysis`, `ZSpreadAnalysis` and `OASAnalysis` (section 11).
- **Packages no longer exported:** `calc` (D-1), and `math` and `math.algebra` with the Newton solver class (D-5). Built (#75), with `ZeroRateCurve`'s `DerivativeStructure` overload of `discountFactor` (section 23.2). `CurveBootstrapCalculations` and `CurveBootstrapException` move to `model.termstructure` (#78).
- **The option convention** goes from the bond: `withOptionConvention`, the builders' `setOptionConvention`, and `hasRateDependentOptions()` without its argument (R-07).
- **Currency.** `Market.getCurrency()`, a `java.util.Currency`, is added, and a custom market's builder refuses to build without a currency (D-6). The predefined markets: USD for the four US bond markets. The default markets, `DEFAULT_MARKET` and `DEFAULT_BOND_MARKET`, also take USD, the one currency #23 allowed.
- **Durations are normalized.** A duration is now −(1/PV)·dPV/dx where it was dPV/dx, and a convexity (1/PV)·d²PV/dx² where it was d²PV/dx² (R-17, R-18).
- **The solver's failures** are `SolverException`, not Hipparchus's exceptions (R-28). Its stop also needs the residual within the function accuracy, so a result can move by up to the old accuracy. Built (#69).
- **An OAS on a lattice** solves with `BRENT` by default, so its value moves within the solver's accuracy. Built (#69).
- **The facade's exceptions.** A scalar facade method throws `MeasureException`, with the original exception as its cause, where today it throws `MissingFactorException`, `IllegalArgumentException`, `LatticeCalibrationException` or Hipparchus's exceptions. A caller that catches those types catches `MeasureException` and reads its `Error`'s kind.
- **The model the facade uses** is the context's, by default BDT as today.
- **The OAS of a bond with no rate-dependent option**, quoted by price, yield or benchmark spread (`SpreadQuote`), is its z-spread (D-8), where today it is a lattice OAS. From a `ZSpreadQuote` it is the quoted spread, unchanged. A lattice OAS for any bond is `LatticeModel.bdt(Scope.ALL)`.
- **`Market.getCurrency()`** is a new abstract method of the open interfaces `Market` and `BondMarket`, so a caller's own implementation of either must add it (D-6). `CustomBondMarket`'s three public constructors take the currency as a new last parameter (#71, section 19.2).
- **The sealed `Measure` set** grows in #73 (new records and `ValueMeasure.Kind` constants), which breaks a caller's exhaustive `switch` over it; #73 records that.
- **`Compounding.discountFactorDerivative`** is a new default method of the open interface `rate.Compounding`. A caller's own `Compounding` keeps working without it, falling back to `BRENT` (section 12.3). Built (#69): the method. Built (#70): the `BRENT` fallback for the yield and the z-spread on the primitive path, whatever method the configuration names; `calc`'s methods keep Newton through `DerivativeStructure` (the user's decision on #70); the note is #71's.
- **`LatticeCalibrationException`'s cause** is a `SolverException` where it was Hipparchus's exception (R-28a). So is the exception of the curve bootstrap and of `SimpleFractionCompounding.impliedRate`. Built (#69).
- **`FixedRateBond` and `FloatingRateBond`**: their methods returning an analysis type become `analyzeFrom…` methods (D-10, section 11).
- **The jar** declares `Automatic-Module-Name: com.soliscode.quant` (D-7). Built (#75).

## 17. Tolerances

| Comparison | Tolerance | Why |
|------------|-----------|-----|
| A measure against today's method, through the facade | 1e-12 relative, or the solver's accuracy for a solved variable | the same calculation; a solve can stop at another point within its accuracy |
| AD durations against a central difference at h = 1e-6 | 1e-6 relative | truncation O(h²·t²) and rounding about ε·PV/h are each under 1e-9 relative for maturities to 30 years |
| AD convexities against a central second difference at h = 1e-4 | 1e-5 relative | truncation h²·t²/12 is under 1e-6 relative at 30 years, and rounding 4ε·PV/h² over PV·C is under 1e-9. At h = 1e-6 rounding would dominate (the reviewer measured 2e-4) |
| Key-rate DV01s summed against `EFFECTIVE_DV01`, option-free under `DiscountingModel` | (δ³/3)·Σ \|CF\|·M + 1e-12 per 100, M the largest \|g‴\| over [−δ, δ], computed in the test from the bond's cash flows and the curve basis's closed-form third derivative, with settlement on the curve's date; the test runs it under continuous and annual compounding | R-21's third-order bound |
| The Fabozzi callable under `LatticeModel`, settlement on the curve's date | 1% of `EFFECTIVE_DV01` | a tolerance for that fixture only (R-21); the measured difference is recorded |
| Lattice at zero volatility against discounting | 1e-10 per 100 | F-007 R-16 |
| Bit-identity with and without the cache, and across threads | exact (`Double.compare == 0`) | R-40, R-41 |

## 18. Tests, and where their figures come from

- **Yield-based risk** (R-17). A test reproduces Tuckman and Serrat's worked DV01, duration and convexity for a coupon bond (chapter 4) to the places printed. The implementing task cites the page and copies the example's inputs into the test. Where the edition to hand prints no example with the needed inputs, the formula is worked by hand in the test, step by step, from an F-006 price.
- **Effective duration and convexity** (R-19). The test uses F-007's Fabozzi callable: four annual levels, 10% volatility, callable at 100 at the end of years 1 to 3 (F-007 requirements, "Sources").
  - The test shifts the zero curve by ±Δ.
  - It calibrates each four-level tree by hand in the test, from F-007's state-price formulas (Hull; Jamshidian), solving each level's one unknown by its closed form or a bisection written in the test, independently of `RateLattice`.
  - It values the callable on each tree by backward induction in the test, at the OAS held.
  - From those V₀, V₊ and V₋ it works the effective duration and convexity, and asserts the engine's duration to 1e-10 relative and its convexity to the larger of 1e-6 relative and 1e-8 absolute, since a callable's convexity can be near zero. The two trees agree to about 1e-12 per 100. Divided by 2·V₀·Δ that is under 1e-10 in the duration, and divided by V₀·Δ² (about 6e-4) it is near 6e-9 in the convexity, so the convexity's tolerance leaves room for the calibrations' accuracy.
  - The CFA reading's printed effective duration shifts the par curve, not the zero rates, so it is not this measure. It is not used as a check.
- **Key rates** (R-21). The triangles sum to the parallel shift at every tenor and between tenors, exactly. For an option-free bullet of 10 and of 30 years, the DV01s sum to `EFFECTIVE_DV01` within R-21's bound, which the test computes from the bond's cash flows. For the Fabozzi callable, the sum is within 1% of `EFFECTIVE_DV01`, and the difference measured is recorded in the test's comment.
- **Vega** (R-23).
  - Vega is zero exactly for an option-free bond under `LatticeModel`.
  - It is negative for a callable bond and positive for a putable one, by sign alone. The issuer's call gains value as volatility rises, so the callable loses it, and the holder's put gains it.
  - The forward-difference rule applies where σ < Δσ.
- **Each measure against the code it replaces** (R-33). For every bond test fixture of `instrument` and `calc`, zero-coupon bonds and `FixedRateBond`'s and `FloatingRateBond`'s conveniences among them, the facade's value equals the removed method's, before its removal, in the same task.
  - Section 17's tolerances apply, and R-18's normalization is undone by hand.
  - D-8's OAS change is exempt: for a bond with no rate-dependent option quoted by price, yield or `SpreadQuote`, the test asserts the z-spread instead, and that `Scope.ALL` gives today's lattice OAS. From a `ZSpreadQuote`, the test asserts today's value, the quoted spread.
  - A quote from another market than the bond's, with a scenario that holds only the quote's market's curve, gives today's z-spread (R-09).
  - A `CashflowInstrument` with a discount-to function of its own that moves a coupon's date gives the price that `calc`'s overload gives with that function today, and a price unlike the market default's.
  - For a premium callable whose convention prices to maturity and whose worst redemption is a call at 102, `WORST_PRICE` is 102 and `REDEMPTION_PRICE` 100.
- **Goal 1's sweep** (R-29). It runs a bullet and a callable (and F-002's instruments, added by F-002) under `DiscountingModel` and `LatticeModel`, with every measure. It asserts a value, or the error of section 9's table, for each cell, and fails on any other exception.
- **The quote becomes a price once** (R-02). A counting `ValuationModel` in the test asserts one `prepare` and one solve per variable per call.
- **Errors** (R-31). There is a test for each kind:
  - a missing curve gives `MISSING_DATA`, for the measures that need the curve only;
  - a price outside the bounds gives `NOT_CONVERGED`, carrying `SolverException`'s reason;
  - an uncalibratable level gives `CALIBRATION_FAILED`;
  - settlement after the last cash flow gives `INVALID_INPUT`;
  - each refusal of section 4 is thrown.
- **The solver** (R-27, R-28, R-28a). Built (#69), and by #71 the yield to worst's risk measures (`CallerInstrumentsTest.toWorstRisk`); the Brent cases are `BrentRootSolverTest` and `ConvergenceTest`, the 30-year bullet `SolverDefaultsTest`, and the Fabozzi callable's OAS `OptionPathBondTest`, under `DEFAULT_OAS_SOLVER_CONFIG`:
  - a 30-year bullet's yield and the Fabozzi callable's OAS converge within section 12.4's defaults;
  - a lattice level that cannot be calibrated keeps a `SolverException` as the cause of its `LatticeCalibrationException`;
  - a function with no root in the bounds gives `NO_BRACKET`;
  - one too few evaluations gives `MAX_EVALUATIONS`;
  - a NaN gives `NOT_FINITE`;
  - a root met on the step but not the residual is not accepted.
  - under `BRENT`, a point whose last step is longer than the accuracy, with a nonzero residual within tolerance and no recorded sign-change pair within the accuracy holding it, is not accepted (a bracket 1.8 times the accuracy, with a last step of 1.8 times it). With an infinite function accuracy the location test still applies, and an exact zero on a long step is accepted (f(x) = x − 0.18, accuracy 0.1, evaluated at 0 then 0.18).
  - the yield to worst's risk measures have values, taken at the worst redemption, for a callable given a yield-to-worst `SolverConfig` whose bounds hold the root and a yield `SolverConfig` whose bounds do not. The callable's worst redemption differs from its convention's, so the test also checks the walk chosen. The measures equal `yieldToWorstAnalysisFromPrice`'s with that config, after its raw dPV/dy and d²PV/dy² are converted by R-17's formulas (−(1/PV)·dPV/dy, (1/PV)·d²PV/dy², −dPV/dy × 0.0001).
  - under `BRENT`, an exact root reached on a long step is accepted, and a point with a residual within tolerance but a long last step and no tight bracket, on a function flat near its root, is refused and bisected further.
- **Determinism, the cache and threads** (R-32, R-40, R-41). The same analysis is run:
  - with `none()`, a cold `bounded` cache and a warm one;
  - with a warm cache for a callable under two option conventions and on two trade dates with a call's notice between them, each compared with no cache, so that a key missing an input fails;
  - with its measures in shuffled orders;
  - on 8 threads at once.

  Each is compared bit for bit.
- **Exports** (R-35): section 13's test. Built (#75): `ExportedApiTest` (section 23.1).
- **A caller's instrument and raw cash flows** (R-03, R-04). A test-only `Priceable`, and a `CashflowInstrument` built from a bond's schedule, each give the bond's measures exactly. The bonds tested are a coupon bond and a zero; the zero's `CashflowInstrument` takes a `DiscountBond` time measure with the zero's period dates. Each of R-03's refusals of a `TimeMeasure` is tested.
- **Floating cash flows** (R-24a). A floating-rate bond's curve-bump measures are `NOT_APPLICABLE` on a `ConstantRatePath`, and its other measures have values. On a `ForwardRatePath` they have values too (F-002 design section 8.1; Built, #95).
- **Zero volatility** (R-08). Under `LatticeModel.bdt(Scope.ALL)` at zero volatility, an option-free bond and a European callable match `DiscountingModel` within 1e-10 per 100.
- **Allocation** (R-38): section 14's test.

No test holds market data copied from a vendor (the user's decision, #29).

## 19. The engine, as #71 builds it

Built (#71). This section is what #71 builds of sections 2 to 7, 9, 12.3, 14 and 15, with the user's four decisions of 2026-11-23 (on #71). Where it and an earlier section differ, this one says what exists.

### 19.1 The user's decisions

1. **`Instrument extends Priceable`** (R-03). `Priceable.getCurrency()` is a default method, the market's currency, so a caller's own `Instrument` adds only `getPricingTerms()`. Since 0.1.1 that breaks such a caller, which is why it was the user's.
2. **One package.** Section 2 put the models in `pricing.model` and the internals in `pricing.internal`. That makes a package cycle, which soliscode-parent's `noPackageCycles` rule refuses: `ValuationRequest` carries `PricingTerms` and the cache, which are in `pricing`, and `PricingContext`, in `pricing`, holds a `ValuationModel`. So every type of the engine is in `pricing`, the models among them, and what section 2 called internal (`AnalysisRun`, `QuoteToPrice`, `CompileKey`, `IdentityKey`, the bounded cache's map) is package-private there. There is no `pricing.model` and no `pricing.internal`; section 13's export list becomes every package but `calc`, `math` and `math.algebra`, and F-004's models go in `pricing` too.
3. **#73 adds the bump measures.** `EFFECTIVE_DURATION`, `EFFECTIVE_CONVEXITY`, `EFFECTIVE_DV01`, `KEY_RATE_DV01` and `VEGA`, with `KeyRateDv01s`, `Bumps`, `CurveShift`, the context's bumps, `MeasureNote.FORWARD_DIFFERENCE`, and `ModelValuation.withCurveShift` and `withVolatilityShift`, are not in #71's types. #73 adds them, so nothing answers a measure that is not built.
4. **The default model is `DiscountingModel` until #72** (done: section 20.5), which builds `LatticeModel` and makes `LatticeModel.bdt()` the default (section 3), recording the change in `RELEASES.md`. Until then, under the default, a measure of the OAS family for an instrument with a rate-dependent option is `NOT_APPLICABLE` (section 9).

### 19.2 Currency (D-6, R-30)

- `Market.getCurrency()`, a `java.util.Currency`, is a new abstract method of `Market` (and so of `BondMarket`).
- The predefined markets give `USD`: `DefaultMarket` (so `DEFAULT_MARKET` and, through `DefaultBondMarket`, `DEFAULT_BOND_MARKET`), and the four US bond markets.
- `CustomBondMarket` holds one. Its three public constructors take it as a new last parameter, refused if null with `NullPointerException` naming `currency`. Its builder and `BondMarket.Builder` gain `setCurrency(Currency)`; `build()` refuses a builder with none with `IncompleteBuilderException`, as it refuses a missing name. A builder copied from a market (`Builder(BondMarket)`) takes the market's currency. `CustomBondMarket`'s `equals` and `hashCode` include it.
- `Priceable.getCurrency()` is a default method returning `getMarket().getCurrency()`. A bond's currency is its market's until F-002 puts one on its leg (Designed, #35).

### 19.3 The terms and the instruments (R-03, R-04)

- `PricingTerms` gains `hasRateDependentOptions(OptionConvention)`: whether an option of the terms that is not defeased, and that the convention considers, has an exercise that depends on rates under the convention's strategy for it. It is `Bond.hasRateDependentOptions()`'s test, over the terms' options and a convention given.
- `Instrument<M extends Market>` extends `Priceable` (19.1). Its `M getMarket()` overrides both `Quotable`'s and `Priceable`'s. `AbstractBond` already implements `getPricingTerms()` (#70).
- `CashflowInstrument` is a public final class, made by `CashflowInstrument.builder(CashflowSchedule, BondMarket, InterestRateBasis yieldBasis, PriceConvention)`, whose builder sets the embedded options (by default none), the discount-to function (by default the market convention's) and the time measure (by default `CouponPeriods` with no period dates). Its terms take the market's convention and its default option convention (`BondMarket.getDefaultOptionConvention()`), so the context's convention overrides it as it does a bond's. `build()` builds the terms once, so the builder's refusals of a time measure are R-03's. It is immutable: it copies the options.

### 19.4 The context (R-06, R-07, R-09, R-26)

`PricingContext.builder(scenario)` has, with section 3's defaults but for the model (19.1) and the bumps (#73): `setModel(ValuationModel)` (default `DiscountingModel.INSTANCE`), `setOptionConvention`, `setDiscountCurveSymbol`, `setVolatilitySymbol` (each `@Nullable`, null for none), the four solvers (`setYieldSolverConfig`, `setYieldToWorstSolverConfig`, `setZSpreadSolverConfig`, `setModelSpreadSolverConfig`, each `@Nullable`) and `setCache(PricingCache)` (default `PricingCache.none()`). The getters return the model and the cache, and an `Optional` of each nullable setting. `toBuilder()` and `withScenario` copy every setting. `forInstrument` is #74's.

- **The option convention.** A call uses the context's, else the terms' default (R-07). `PricingEngine.prepare` does the same, so that the primitive path and `analyze` value the same walk (R-37). Before #71 it used the terms' default; the context had no convention, so nothing changes for a context that sets none.
- **The curve and volatility symbols** (R-09). For `analyze`: the quote's own (a `ZSpreadQuote`'s curve, an `OASQuote`'s curve and volatility), else the context's, else the quote's market's. For `prepare`, which takes no quote: the context's, else the instrument's market's. Before #71 `prepare` took the market's.
- **The solvers' defaults** (section 12.4): the yield's and the yield to worst's `DEFAULT_YIELD_SOLVER_CONFIG`; the z-spread's `DEFAULT_SPREAD_SOLVER_CONFIG`; the model spread's, under a model whose spread kind is `Z_SPREAD`, the context's z-spread config, else `DEFAULT_SPREAD_SOLVER_CONFIG` (R-26, "an OAS on the curve: the z-spread's"), and `DEFAULT_OAS_SOLVER_CONFIG` under one whose kind is `OAS`. A config without a method takes `NEWTON_BISECTION`, but the model spread's under an `OAS` model, which takes `BRENT`. A closed-form yield is bounded where the context gives the yield's (or the yield to worst's) config, as `prepare` bounds it (section 14.1).

### 19.5 The models (R-05, R-08)

- **`ValuationModel`**: `getName()`, `getSpreadKind()` (`SpreadKind.Z_SPREAD` or `OAS`), `valuesRateDependentOptions()`, `hasVolatility()`, `prepare(ValuationRequest)`.
- **`ModelValuation`**: `presentValue(double spread)`, `sensitivity(double spread)` (a `ModelSensitivity`: the value and the first and second derivatives in the spread), `lives(double spread)` (a `ModelLives`: the average and maximum life, in years). Two methods more than section 6 lists, so that the model's spread solves by Newton on primitives as the z-spread does: `hasDerivative()`, by default `false`, and `presentValue(double spread, double[] derivative)`, which puts dPV/ds in `derivative[0]` and by default throws `UnsupportedOperationException`. A model of a caller's own needs neither; without them its spread solves by `BRENT` (19.6, step 8). `withCurveShift` and `withVolatilityShift` are #73's (19.1).
- **`ValuationRequest`** is a final value the engine makes (its constructor is package-private): the terms, the trade and settlement dates, the option convention, the scenario, the curve, the volatility (`Optional<FactorPath<Double>>`), the lattice the scenario holds under the curve's lattice symbol (`Optional<RateLattice>`; `Symbol.of(curve symbol's key, RateLattice.class)`, as `Market.getDiscountLatticeSymbol` derives it), and the cache. The library's models read, through a package-private accessor, the z-spread's compiled cash flows the run made (19.6), so the discounting model compiles nothing again (R-36).
- **`ModelSensitivity`** and **`ModelLives`** are final values with JavaBean getters.
- **`DiscountingModel.INSTANCE`**: name `"Discounting"`, spread kind `Z_SPREAD`, neither rate-dependent options nor a volatility. Its valuation is the z-spread's compiled walk on the request's curve: `presentValue(s)` and `presentValue(s, derivative)` are the compiled form's two evaluations, `hasDerivative()` the curve discounting's, `sensitivity(s)` the `DerivativeStructure` analysis of order 2 at s, and `lives(s)` the analysis at s: its average life, and its maximum life, the years on the curve's day count from settlement to the date it redeems to, and 0 where that is not after settlement, as `AbstractBond.optionFreeOASAnalysis` measures it today (F-007 R-23).

### 19.6 One call (section 5)

`AnalysisRun`, package-private, carries one call. Each step is computed once, when the first measure that needs it asks, and memoized with its value or its error; the measures are taken in the fixed order of section 7's table, and measures of one row on several bases in the order asked. Since every step is a pure function of its inputs, no order changes a value (R-32). The curve is resolved in a step of its own, and the z-spread's walk compiled on it in another, made only when a z-spread measure, a z-spread quote or the discounting model asks: a caller's model that projects floating coupons itself is then not refused by the scenario on the walk's account (Codex's code review). The `ValuationRequest`'s accessor to the walk compiles it on first use. The discounting model refuses a walk with nothing left for the model's spread as the z-spread does; a caller's model reports its own failure.

1. **Terms**: the terms, the quote's trade and settlement dates, the option convention (19.4), and the accrued interest at settlement (`PricingTerms.accruedInterest`), which a floating coupon reads from the scenario. It is read when a measure first needs it, and a dirty price never does (section 22.11).
2. **Not applicable**, before any step: a yield measure whose basis (the measure's, else the terms') does not exist; a measure of the OAS family (`OAS`, `OAS_DURATION`, `OAS_CONVEXITY`) under a model that does not value rate-dependent options, for terms that have one under the convention (`hasRateDependentOptions`). An `OASQuote` for such terms under such a model makes every measure not applicable (step 3, which checks it before it reads the accrued interest, so a scenario missing a factor cannot make it another error; Codex's code review; a quote whose value is not finite is refused first, as `INVALID_INPUT`, since it is invalid under any model), and so does a `YieldQuote` or `SpreadQuote` with no basis of its own for terms with none (R-31). `AVERAGE_LIFE` and `MAXIMUM_LIFE` are not made not applicable by the OAS rule: under such a model, for such terms, they are the z-spread walk's (R-24, R-29, section 9), its average life and its years on the curve's day count to the date it redeems to, as `DiscountingModel.lives` measures them.
3. **Price** (`QuoteToPrice`, the one `switch (quote)`), after refusing a quote whose value is not finite, and refusing a conversion, from any quote type, whose present value or price is not (a finite yield far below −100% whose factor underflows, a clean price whose accrued interest overflows or is a caller's NaN), each `INVALID_INPUT` for every measure, as the primitive path refuses a value that is not finite (Codex's code reviews): a `PriceQuote`'s value; a `YieldQuote`'s price from the yield's compiled form on its basis, else the terms'; a `SpreadQuote`'s through `asYieldQuote(scenario)`, then the same; a `ZSpreadQuote`'s from the z-spread's compiled form on the quote's curve; an `OASQuote`'s from the model's valuation at its spread, on its curve and volatility. A price from a present value is `PriceConvention.priceFromPresentValue(pv, accrued)`. If the conversion fails, its error is every measure's result but those step 2 decided.
4. **Present value**: where the conversion valued a present value first (a yield, a z-spread or an OAS quote), that value, and the price is `priceFromPresentValue` of it; for a `PriceQuote`, `presentValueFromPrice(price, accrued)`. So the present value is the one the bond's `presentValueFromQuote` gives today, not a round trip through the price.
5. **The yield**, per basis: the yield's compiled form (the terms' discount-to function and time measure, life on the basis's day count), as `prepare` compiles it, and the solve `PreparedInstrument.yieldFromPrice` makes, with the context's yield config, so the two agree bit for bit (R-37). A `YieldQuote` gives its value without a solve where its basis (its own, else the terms') equals the measure's (R-02). `REDEMPTION_DATE` and `REDEMPTION_PRICE` are the compiled form's analysis at the yield. The risk measures (step 9) take the compiled form's `DerivativeStructure` analysis of order 2 at the yield.
6. **The yield to worst**, per basis. Where more than one redemption remains, the call refuses a walk with no cash flow left as the yield's does (`CompiledYield.requireRemaining`, made public). Its redemptions are `CashflowYieldToWorstCalculations`' (F-006 design section 12.2: each in-whole call that is not certain, forced, with the certain options; and maturity with the certain options alone), made public in `calc` as `redemptionsToWorst`. Each redemption is compiled as the yield is (step 5), with its options and convention. With maturity the only redemption, the yield to worst is that walk's yield, solved as step 5 solves, with the yield to worst's config. Otherwise it solves f(y) = min over the redemptions of PV(y) − PV, with the config's method (by default `NEWTON_BISECTION`), from `BondCalculations.INITIAL_YIELD_GUESS`; Newton's derivative is the closed-form derivative of the redemption lowest at y, the later on a tie, from the compiled form's second evaluation. Where a redemption's discounting has no closed-form derivative, or one is refused during the solve (`NoDerivativeException`), it solves by `BRENT` and notes `SOLVER_FALLBACK`. `calc`'s yield to worst takes it from `DerivativeStructure` (section 14.1), so the two agree within the solver's accuracy, not bit for bit. `WORST_DATE` and `WORST_PRICE` are the analysis of the redemption lowest at the yield to worst, the later on a tie (F-006 D-5). The `TO_WORST` risk measures take that redemption's `DerivativeStructure` analysis.
7. **The z-spread**, on the curve of 19.4: the z-spread's compiled form (payment dates, life on the curve's day count; section 14.1) and its curve discounting, and the solve `PreparedInstrument.zSpreadFromPrice` makes, with the context's z-spread config. A `ZSpreadQuote` gives its value (R-02); so does an `OASQuote` under `DiscountingModel`, for terms with no rate-dependent option under the convention (`hasRateDependentOptions`), which takes it as its `asZSpreadQuote()` (section 9's last row, D-8). `Z_SPREAD_REDEMPTION_DATE` is the analysis at the z-spread; `Z_SPREAD_DURATION` and `Z_SPREAD_CONVEXITY` take its `DerivativeStructure` analysis of order 2.
8. **The model's spread**: the model's valuation, prepared once from the request (19.5) with the z-spread's compiled form, solved for PV with the model-spread config (19.4) from `INITIAL_YIELD_GUESS`: by Newton with bisection where the method is Newton and the valuation has a derivative, otherwise by `BRENT`. A `CompiledCashflows.NoDerivativeException` from the derivative (a compounding that delegates to one without it, section 14.1), made public in `calc` for this, falls back to `BRENT` as the z-spread's solve does; any other exception from a caller's valuation propagates. An `OASQuote` valued on the model gives its value (R-02). Under `DiscountingModel`, for terms with no rate-dependent option under the convention, a `ZSpreadQuote`'s OAS is its quoted value (D-8, R-16, R-33): that model's value is the curve walk's, so the two spreads are one. The shortcut is the library's models' only: a caller's model whose spread kind is `Z_SPREAD` need not value on the plain curve (a liquidity adjustment, say; Codex's design review), so its spread is solved from the price. #72 adds `LatticeModel` under `Scope.RATE_DEPENDENT_OPTIONS`, which values such terms through the discounting model. `OAS_DURATION` and `OAS_CONVEXITY` are from `sensitivity(spread)`, `AVERAGE_LIFE` and `MAXIMUM_LIFE` from `lives(spread)`. Under `DiscountingModel`, with the model-spread config unset, the valuation and the solve are the z-spread's: the model spread's default config there is the context's z-spread config, else `DEFAULT_SPREAD_SOLVER_CONFIG` (R-26, "an OAS on the curve: the z-spread's"). So `OAS` equals `Z_SPREAD` bit for bit for every quote type, and `OAS_DURATION` `Z_SPREAD_DURATION`, as R-16 and section 9 say. A valuation with no derivative under a Newton config solves by `BRENT` and notes `SOLVER_FALLBACK`.
9. **Results.** With PV the present value of step 4 (from the price, accrued interest included; Tuckman and Serrat's P), and dPV/dx, d²PV/dx² the derivatives at the solved x: a duration is −(1/PV)·dPV/dx, a convexity (1/PV)·d²PV/dx², and `DV01` −dPV/dy × 0.0001. So a raw derivative is −PV × duration (section 11). A measure whose value is a number that is not finite is `INVALID_INPUT` (a caller's accrued interest of NaN under a dirty price, which the conversion does not read; Codex's code review). Where PV is zero (terms whose payments offset, say), a duration or convexity has no meaning, and is `NOT_APPLICABLE`; `DV01` and the other measures keep their values (Codex's design review). The guard is applied last, once the measure's solve and derivatives have succeeded, so a step that fails first gives its own error (a missing curve's `MISSING_DATA`, say). Amounts are in the units of the terms' cash flows, as the bond's methods give them today: per 100 of notional for a bond of the library's default original notional, 100. The engine does not rescale them, so that its values are the bond's (R-33); a schedule on another notional gives its price and `DV01` on that notional, and its durations and convexities, which are ratios, unchanged.

The solves by Newton with bisection fall back to `BRENT` where the discounting has no closed-form derivative (section 12.3); each measure that takes its value from such a solve has the note `SOLVER_FALLBACK`. `CompiledCashflows.Scratch` records whether the last solve on it fell back. The run gives each solve a new scratch, so the flag read when the solve returns is that solve's; a closed-form yield touches no scratch and so has no note.

### 19.7 The cache (R-40, section 14)

`PricingCache` is as section 14 says: `none()`, `bounded(maxEntries)`, `size()`, `getMaxEntries()` (0 for `none()`), `clear()` and `get(key, type, compute)`, with insertion-order eviction. A value is computed outside any lock; its publication with the eviction it causes (evicting first, so that the map never holds more than the bound, even for a moment), and `clear()`, hold one lock, so that the map and its insertion order agree when `clear()` races a publication (Codex's code review); a lookup that hits takes no lock. Within a call, each yield form is compiled once per basis whatever the cache (R-36: reused across the measures of a call), and the z-spread's once, in its step. The run caches the yield's compiled form (`CompiledYield`) under its `CompileKey` (form `YIELD`, with the basis as a `BasisKey`: by value for the library's own bases (of the class `InterestRateBasis`, with a final-period basis of that class or none), by identity for a caller's subclass, since `InterestRateBasis.equals` compares the fields a basis was built with while the walk reads its overridable accessors, which a subclass may answer as it likes, two of its instances equal by `equals` among them; the per-call memos and the quoted-yield shortcut compare bases the same way; Codex's code review). The measures compare their bases by `equals` alone, as records do, so two measures on bases equal by `equals` are one measure; `Measures` says that a caller's subclass that overrides an accessor must override `equals` too (the stand-in's code review), and the z-spread's (`CompiledCashflows`) under its (form `Z_SPREAD`, with the curve's identity). The yield to worst's redemptions are compiled per call and not cached: their forced options are made per call, so no key could name them by identity. `prepare` uses no cache: it compiles once, and its z-spread form's life day count differs from the run's (section 14.1). A calibrated lattice's entry is #72's.

### 19.8 The result and its errors (R-30, R-31, section 15)

- **`Analysis`**: `getCurrency()`, `getTradeDate()`, `getSettleDate()`, `getModelName()`, `getCurve()` and `getVolatility()` (each an `Optional`, set where a step used one), `getMeasures()`, `result(measure)`, `get(measure)`, `getDouble(measure)` and `getNotes(measure)`. A measure not asked for is refused with `IllegalArgumentException` naming it.
- **`Measure<T>`** is a sealed interface with `getValueType()` (so that `get` returns a `T` without an unchecked cast) and `getName()` (its constant's name, with its own basis), and six records: `ValueMeasure` (a kind: `PRICE`, `PRESENT_VALUE`, `ACCRUED`, `Z_SPREAD`, `OAS`, `Z_SPREAD_DURATION`, `Z_SPREAD_CONVEXITY`, `OAS_DURATION`, `OAS_CONVEXITY`, `AVERAGE_LIFE`, `MAXIMUM_LIFE`), `DateMeasure` (`Z_SPREAD_REDEMPTION_DATE`), `YieldMeasure`, `RedemptionDateMeasure`, `RedemptionPriceMeasure` (each a `YieldKind` and a `@Nullable` basis: `YIELD`/`REDEMPTION_DATE`/`REDEMPTION_PRICE` under `CONVENTION`, and `YIELD_TO_WORST`/`WORST_DATE`/`WORST_PRICE` under `TO_WORST`), and `YieldRiskMeasure` (a risk kind, `MODIFIED_DURATION`, `MODIFIED_CONVEXITY` or `DV01`, a `YieldKind` and a basis). `Measures` holds the constants and the factories (`yield(basis)`, `yieldToWorst(basis)`, `redemptionDate(basis)`, `redemptionPrice(basis)`, `worstDate(basis)`, `worstPrice(basis)`, `modifiedDuration(basis)`, `modifiedDuration(kind, basis)` and the same for `modifiedConvexity` and `dv01`), each refusing a null.
- **`MeasureResult<T>`** is sealed: `Value<T>` and `Failure<T>` (the kind, the message, an `Optional` cause), generic so that it is a `MeasureResult<T>` for any `T`. R-30 and section 2 name it `Error`; ErrorProne's `AvoidCommonTypeNames`, a gate, refuses a type that shadows `java.lang.Error`, so it is `Failure`. Where R-30, R-31 and section 15 say `Error`, read `MeasureResult.Failure`.
- **`MeasureErrorKind`**: section 15's five. **`MeasureNote`**: `SOLVER_FALLBACK` (#73 adds `FORWARD_DIFFERENCE`). **`MeasureException`**: unchecked, `serialVersionUID`, the measure and the failure, the error's cause its cause; the two fields are `transient`, since neither is serializable, so a deserialized exception keeps its message and cause only, and its getters say so.
- **The errors.** Section 15's mapping, caught in the step that throws, and in a measure's last part made after its steps (an analysis, derivatives, a model's `sensitivity` or `lives`), which then fails that measure alone (the stand-in's code review): `MissingFactorException` → `MISSING_DATA`, `SolverException` → `NOT_CONVERGED`, `LatticeCalibrationException` → `CALIBRATION_FAILED` (no model of #71's throws it; #72's lattice does), `IllegalArgumentException` → `INVALID_INPUT`. Anything else propagates. The message names the measure.
- **The entry's refusals** (section 4) are thrown.

### 19.9 Tests

- **Yield-based risk** (R-17). Tuckman and Serrat's chapter 4 is not to hand, so the test works the formulas by hand, step by step, from F-006's price: a semiannual bond settled on a coupon date and one settled between them (SSCM's fractional exponent), its price, dP/dy and d²P/dy² summed in the test from the cash flows, and `MODIFIED_DURATION`, `MODIFIED_CONVEXITY` and `DV01` asserted to 1e-12 relative; and each against a central difference of the engine's own price from yield (section 17's tolerances). The `TO_WORST` measures for a premium callable whose worst redemption is a call: `YIELD_TO_WORST` equals `calc`'s `yieldToWorstFromPrice` within the solver's accuracy, `WORST_DATE` and `WORST_PRICE` exactly, and the risk measures equal `calc`'s `priceFromYieldToWorstAnalysis` at the engine's own yield to worst, its raw derivatives converted by R-17's formulas with the quote's present value (step 4's PV, as step 9 divides by), to 1e-12 relative (since the two yields differ within the accuracy, comparing at calc's own would not hold 1e-12); with a yield-to-worst config whose bounds hold the root and a yield config whose do not (section 18).
- **Against the bond's methods** (the bond's facade is #74's; these hold the engine to today's values), under a context that sets the market's yield config for the yield and the yield to worst (`MarketConvention.getYieldSolverConfig`), as the bond's methods use it: price, present value, accrued, yield, redemption date and price, yield to worst, worst date and price, z-spread and its redemption date, for a bullet, a callable, a zero and a floating-rate bond, within section 17's tolerances, `YIELD` and `Z_SPREAD` from a `PriceQuote`, and `PRICE` from a `YieldQuote` and a `ZSpreadQuote`, bit for bit against `PreparedInstrument` (R-37's four comparisons, with accrued interest) (from a yield or spread quote, the engine's present value is not the round trip through the price that `yieldFromPrice(price)` takes). For an option-free bond, the OAS from a `ZSpreadQuote` is the quoted spread, and the z-spread from an `OASQuote` under `DiscountingModel` the quoted spread (D-8, section 9).
- **The quote becomes a price once** (R-02): a counting `ValuationModel` asserts one `prepare` and one solve per call, and from an `OASQuote` one `prepare` and no solve.
- **Errors** (R-31): a missing curve gives `MISSING_DATA` to the measures that need it and values to the rest; a price outside the bounds `NOT_CONVERGED` with the `SolverException` as cause; settlement after the last cash flow `INVALID_INPUT`; a yield measure for terms with no basis, and the OAS family for a callable under `DiscountingModel`, `NOT_APPLICABLE`; each refusal of section 4 thrown; `get` of an error throws `MeasureException`. `CALIBRATION_FAILED` is #72's to test, with its lattice.
- **Determinism, the cache and threads** (R-32, R-40, R-41): section 18's, but for the lattice: `none()`, a cold and a warm bounded cache, a callable under two conventions and two trade dates with a call's notice between them, shuffled measures, and 8 threads, each bit for bit. And the cache's own tests: the bound, eviction order, `clear`, a value computed once, and a failing computation that stores nothing.
- **A caller's instrument and raw cash flows** (R-03, R-04): a test-only `Priceable`, and a `CashflowInstrument` from a bond's schedule, give the bond's measures exactly, for a coupon bond and a zero (with a `DiscountBond` time measure); a `CashflowInstrument` with a discount-to function of its own gives `calc`'s price with that function.
- **Currency**: each predefined market's, the builders' refusal, the copy from a market, and `Analysis.getCurrency()`.
- **`SOLVER_FALLBACK`**: a `Compounding` without `discountFactorDerivative` gives the note on `YIELD` and `YIELD_TO_WORST` (a callable) and not on `PRICE`; a caller's `ModelValuation` without a derivative under a Newton config gives it on `OAS`.
- **The lives under `DiscountingModel`** for a callable: the z-spread walk's, not `NOT_APPLICABLE`.
- **A yield quote with no basis** for terms with none: every measure `NOT_APPLICABLE`.
- **A present value of zero**: the durations and convexities `NOT_APPLICABLE`, `DV01` a value.
- **A caller's model whose spread kind is `Z_SPREAD`** that values off the plain curve: its OAS from a `ZSpreadQuote` is solved, and reprices the quote's present value.

## 20. The lattice model, as #72 builds it

Built (#72). This section is what #72 builds of sections 3, 6, 7 and 9: `LatticeModel`, the OAS family and the lives on it, R-16's rule, section 9's lattice column, and the default model. Where it and an earlier section differ, this one says what exists. The bumps and vega stay #73's (19.1).

### 20.1 The model (R-08)

- **`LatticeModel`** is a final class in `pricing`. `LatticeModel.bdt()` returns the model with `Scope.RATE_DEPENDENT_OPTIONS`, and `LatticeModel.bdt(Scope)` the model with either scope, refusing a null with `NullPointerException` naming `scope`. Each scope has one instance, so two models are equal only with the same scope. `getScope()` returns it.
- Its name is `"BDT"`, or `"BDT (all)"` with `Scope.ALL`, so that an `Analysis` says which valued it. Its spread kind is `OAS`; `valuesRateDependentOptions()` and `hasVolatility()` are true.
- **`LatticeModel.Scope`** is a public enum: `RATE_DEPENDENT_OPTIONS`, which values on the curve an instrument with no option whose exercise depends on rates under the convention (F-007 R-22, R-23; D-8), and `ALL`, which values every instrument on the lattice (F-007 R-24).
- BDT has no parameter of its own beyond the curve and the volatility: the branch probabilities are 1/2 (F-007 R-03, R-04; `RateLattice`'s public constructor). F-004's corrected BDT and Hull-White are its own models.

### 20.2 On the curve (R-16, F-007 R-22)

Under `Scope.RATE_DEPENDENT_OPTIONS`, for terms with no rate-dependent option under the convention (`PricingTerms.hasRateDependentOptions`), the model's valuation is `DiscountingModel`'s: `prepare` returns `DiscountingModel.INSTANCE.prepare(request)`. The run decides this with one package-private test, *on the curve*: the model is `DiscountingModel.INSTANCE`, or a `LatticeModel` with `Scope.RATE_DEPENDENT_OPTIONS`, and the terms have no rate-dependent option. 19.6 keeps the shortcuts to the library's models; a caller's model is always solved. On the curve, steps 7 and 8 of 19.6 treat the model as they treat `DiscountingModel` for such terms, so that the OAS is the z-spread for every quote type (R-16, D-8):
- the model spread's default config is the z-spread's (R-26, "an OAS on the curve: the z-spread's"), its default method `NEWTON_BISECTION`, and its start `BondCalculations.INITIAL_YIELD_GUESS`, as the z-spread's solve starts (`CompiledCashflows.solve`), so `OAS` equals `Z_SPREAD` bit for bit, and `OAS_DURATION`, `OAS_CONVEXITY` equal `Z_SPREAD_DURATION`, `Z_SPREAD_CONVEXITY`, where the context sets no model-spread config or the same one as the z-spread's. A model-spread config the context sets is honoured first (R-26, 19.4), so with other settings the two solve apart and can differ within their accuracies, or one fail where the other succeeds (a bracket that does not hold the root, say);
- a `ZSpreadQuote`'s OAS is its quoted value, and an `OASQuote` is taken as its `asZSpreadQuote()` (section 9's last row);
- the lives are the z-spread walk's, as `DiscountingModel.lives` measures them (F-007 R-23);
- the run requires neither a volatility nor a lattice of the scenario for it, since the value depends on neither. So a scenario without a volatility gives the OAS family's values, from any quote, where today's bond methods need one from a price, yield or spread quote (they build a lattice, `AbstractBond.oasFromPrice`) and need none from a `ZSpreadQuote` or an `OASQuote` (`optionFreeOASAnalysis`). This extends what can be valued; it removes nothing.

The test is applied wherever the run keys on `DiscountingModel.INSTANCE` today (the quote shortcuts, the model spread's config, method and start, the requirement of cash flows remaining). Off the curve, 19.4's defaults by spread kind hold: a `Z_SPREAD`-kind model takes the z-spread's config and `NEWTON_BISECTION`; an `OAS`-kind model `DEFAULT_OAS_SOLVER_CONFIG` and `BRENT`; the start is 20.4's.

### 20.3 On the lattice (F-007 R-10, R-11)

- **The lattice symbol.** For a `LatticeModel`, where the resolved curve's symbol (R-09) is the quote's market's discount curve symbol, the lattice symbol is the market's `getDiscountLatticeSymbol()`, which a caller's market may override; for any other curve it is `Symbol.of(curve symbol's key, RateLattice.class)`, as `AbstractBond.getLatticeFromScenario` chooses it. `ValuationRequest.getLattice()` holds the scenario's lattice under it. For a caller's model the request's lattice stays #71's, under the key (19.5), so that a model that reads it today is given the same factor (Codex's design review).
- **The lattice.** The one the request holds (F-007 R-11), else one built as `CashflowOASCalculations.lattice` builds it: rooted at settlement, with a level on each scheduled date of the cash flows the buyer receives and on each exercise date in the walk, calibrated to the request's curve and volatility (F-007 R-10).
- **The scenario's factors.** For a `LatticeModel` on the lattice, with a held lattice, the valuation's curve and volatility are the lattice's (`RateLattice.getRateCurve`, `getVolatility`), as the bond's methods use it today: the scenario need hold neither for the model's measures, and a held lattice is used whatever the volatility symbol (the user's decision, #57). The run looks for the lattice before it reads the curve or the volatility, and requires each only where it holds none. The request's curve (`ValuationRequest.getCurve()`) is the resolved curve where the scenario holds it, else the held lattice's. A caller's model is prepared as under #71, whatever the scenario holds: the resolved curve and, where it has a volatility, the scenario's under the volatility symbol, each required, and the lattice under the curve's key (Codex's design review).
- **What `Analysis` reports.** `getCurve()` is the resolved curve of R-09 where a step read it, as #71's run reports it; where only the held lattice was used, the lattice's curve. So where a held lattice was built on another curve than the scenario holds, the z-spread is on the scenario's and the OAS on the lattice's, as today's bond methods value them, and `getCurve()` reports the scenario's. `getVolatility()` is the volatility the valuation used: the held lattice's, else the scenario's under the volatility symbol; for a `LatticeModel` on the curve (20.2), the scenario's under that symbol where it holds one, else empty, as `optionFreeOASAnalysis` reports it today (F-007 R-23). `DiscountingModel`, which has no volatility, reports none, as under #71.
- **The cache** (R-40). A built lattice is cached under a package-private `LatticeKey`: the curve's and the volatility's identity, the level dates, and the rate basis (`BasisKey` of the curve's basis), which with the curve's day count are what `RateLattice`'s public constructor reads. BDT has no other parameter (20.1). A held lattice is not cached: the scenario holds it. A `RateLattice` is built in full in its constructor, before the cache publishes it through its concurrent map, and is immutable, so a cached lattice is safe to share between threads; architecture.md section 4 says so.
- **The walk.** `CashflowOASCalculations`' private walk is made public in `calc` (not exported once #75 lands, D-1) as `CashflowOASCalculations.walk(cashflows, tradeDate, settleDate, lattice, options, convention, scenario)`, returning a `LatticeWalk` prepared once and valued at any OAS: `presentValue(double)`, `presentValue(DerivativeStructure)`, `lives(double)` (the average and maximum life, F-007 R-18) and `allowedOAS(double bound)`. Its refusals are today's (F-007 R-11's reach, R-13a's domain, each an `IllegalArgumentException`, so `INVALID_INPUT`), and a level that cannot be calibrated throws `LatticeCalibrationException` (`CALIBRATION_FAILED`). The walk reads the terms' cash flows, options and scenario, and discounts each flow to its payment date as F-007 design section 5 does, as the engine's z-spread walk does; a discount-to function or time measure of the terms' own, which the terms give for a yield, is not read by it, as `calc`'s OAS methods read none.
- **The valuation**, one per call: `presentValue(s)` is the walk's `double` value; `hasDerivative()` is true and `presentValue(s, derivative)` the walk at a `DerivativeStructure` of order 1, so a caller who sets `NEWTON_BISECTION` for the model's spread gets Newton, as `calc`'s OAS methods give it today; `sensitivity(s)` the walk at order 2; `lives(s)` the walk's.

### 20.4 The OAS's domain (F-007 R-13a; the user's decision, #24)

Today's lattice solve keeps to the OAS at which every node's rate is in the rate basis's domain, and refuses a price that needs one outside it with an `IllegalArgumentException` saying so (`CashflowOASCalculations.oasFromPresentValue`). The engine keeps both:
- **`ModelValuation.getAllowedSpread(double bound)`**, a new default method, returns the spread nearest a bound, between it and 0, at which the valuation is defined; by default the bound itself. The lattice valuation's is the walk's `allowedOAS`. As in `calc` today, where the config's bounds do not hold 0, a narrowed bound can lie outside them, toward 0. It is public, not package-private, so that a caller's own model with a bounded domain keeps to it as the library's does; every model of the library, F-004's too, is in `pricing` (19.1) and could do without it.
- **The solve.** Step 8 solves within [`getAllowedSpread(min)`, `getAllowedSpread(max)`] of the config's bounds. Where it finds no bracket and a bound was narrowed, the refusal is today's (a price above the value at a raised lower bound, or below it at a lowered upper one, each in size for a negative notional), an `IllegalArgumentException`, so `INVALID_INPUT`; otherwise the `SolverException`, `NOT_CONVERGED`. On the curve only a perpetual's lower bound is narrowed, and the upper one is the config's, since a caller who bounds the OAS as the z-spread is to have the z-spread's answer. No price is out of reach of a raised lower bound there, as the value has no limit at it, so what the solver throws is what is thrown (#98).
- **The start.** For a `LatticeModel` on the lattice, 0, today's `INITIAL_OAS_GUESS`, clamped into the bounds, so that the engine's lattice OAS is the one `calc`'s solve reaches from the same function, bounds and start. For every other model, on the curve (20.2) and a caller's of either kind, `INITIAL_YIELD_GUESS`, as 19.6 says, so that a caller's model converges as it did under #71 (Codex's design review).

### 20.5 The default model (section 3, 19.1)

`PricingContext.builder` defaults the model to `LatticeModel.bdt()`. What changes for a context that sets none:
- **The OAS family** (`OAS`, `OAS_DURATION`, `OAS_CONVEXITY`) of an instrument with a rate-dependent option has values on the lattice, where it was `NOT_APPLICABLE`, and so does every measure from an `OASQuote` for one, which prices on the lattice.
- **The lives** of such an instrument are the lattice's (F-007 R-18), where they were the z-spread walk's: their values change.
- Each of these needs the scenario's volatility, or a held lattice, else `MISSING_DATA`, where the lives had values without one.
- For an instrument with no rate-dependent option, every value is unchanged, bit for bit, since the model values it on the curve with the z-spread's config and start (20.2). `Analysis.getModelName()` changes from `"Discounting"` to `"BDT"`, and `getVolatility()` reports the scenario's volatility where it holds one (20.3).

### 20.6 What `RELEASES.md` records

The default model and what it changes (20.5); the new `LatticeModel` and `LatticeModel.Scope`; the new default method `ModelValuation.getAllowedSpread`; the lattice symbol taken from the market for the lattice model (20.3); and, in `calc`, `CashflowOASCalculations.walk` and `LatticeWalk`, public until #75 stops exporting `calc`.

### 20.7 Tests

- **Zero volatility** (R-08, F-007 R-16). Under `LatticeModel.bdt(Scope.ALL)` with a volatility of 0, an option-free bond and a European callable give `DiscountingModel`'s `PRESENT_VALUE` from the same `OASQuote` of 0 (a `ZSpreadQuote` of 0 under `DiscountingModel`), within 1e-10 per 100.
- **Against the bond's methods** (section 18): under `bdt(Scope.ALL)`, for a bullet and a callable, from a `PriceQuote`: `OAS` equals `oasFromPrice` within the solver's accuracy (the two present values are the same price's, with the accrued interest each computes); `OAS_DURATION` and `OAS_CONVEXITY` equal `priceAnalysisFromOAS`'s raw derivatives at the engine's own OAS, converted by R-18's formulas with step 4's PV, to 1e-12 relative, as 19.9 compares the yield to worst's risk; and `AVERAGE_LIFE` and `MAXIMUM_LIFE` that analysis's lives, to 1e-12. From an `OASQuote`, `PRICE` and `PRESENT_VALUE` equal `priceFromOAS` and `presentValueFromOAS` to 1e-12 relative. Under `bdt()`, the callable's are the same, and a bullet's `OAS` equals its `Z_SPREAD` bit for bit from a price, is the quoted value from a `ZSpreadQuote`, and from an `OASQuote` its `Z_SPREAD` is the quoted value (D-8).
- **Section 9's lattice column** (R-29): a bullet and a callable under `bdt()` and `bdt(Scope.ALL)`, with every measure built, each a value or section 9's error; a bullet under `bdt()` with no volatility in the scenario has its OAS family's values from a `PriceQuote` and an `OASQuote`.
- **A held lattice** (F-007 R-11), for the callable under `bdt()` and a bullet under `bdt(Scope.ALL)`: used for the OAS, with no volatility and no curve in the scenario but the lattice under the market's lattice symbol, giving `calc`'s OAS on that lattice; a caller's market that overrides `getDiscountLatticeSymbol` has its lattice used; one that does not start at settlement gives `INVALID_INPUT`.
- **Errors** (R-31): an uncalibratable level gives `CALIBRATION_FAILED` to the OAS family and the lives, and values to the measures that need no lattice; from a `PriceQuote`, a missing volatility gives `MISSING_DATA` to those alone, and from an `OASQuote` to every measure; an `OASQuote` outside the domain gives `INVALID_INPUT` (today's `OASLatticeRefusalTest` case), and so does a `PriceQuote` whose OAS lies beyond a narrowed bound, so that the solve's `NO_BRACKET` becomes today's refusal and not `NOT_CONVERGED`: the failure's cause is the `IllegalArgumentException`, whose message names the narrowed bound and whose cause is the `SolverException` with reason `NO_BRACKET`, which a direct domain refusal at the configured bound would not have (Codex's design review).
- **Determinism and the cache** (R-32, R-40, R-41): section 18's tests, run under `DiscountingModel` and under `bdt(Scope.ALL)` for the callable, bit for bit with and without a cache, cold and warm, under two conventions, two trade dates, a second volatility path and a second curve, and on 8 threads; the cache holds the lattice once for two calls.
- **#71's tests** that are about `DiscountingModel` (the OAS family's `NOT_APPLICABLE` for a callable and its lives on the z-spread walk, the model's name) set it in their context, since the default is no longer it.
- **Solver settings on the curve** (R-26): for a bullet under `bdt()`, a model-spread config whose bounds do not hold the root gives `OAS` `NOT_CONVERGED` while `Z_SPREAD` has its value, so the override is honoured.
- **A caller's model** sees the lattice under the curve's key, as under #71, where the market overrides its lattice symbol; with a volatility and a held lattice but no volatility in the scenario, it gets `MISSING_DATA`, as under #71; and its `OAS`-kind solve starts at `INITIAL_YIELD_GUESS`.
- **The default model**: a context that sets none has `LatticeModel.bdt()`.

## 21. Bump and revalue, as #73 builds it

Built (#73). This section is what #73 builds of sections 3, 5 to 9 and 15: the bumps, the curve shifts, the recalibration under both models and the bump measures, `EFFECTIVE_DURATION`, `EFFECTIVE_CONVEXITY`, `EFFECTIVE_DV01`, `KEY_RATE_DV01` and `VEGA` (R-19 to R-21, R-23, R-24a, R-25). Where it and an earlier section differ, this one says what exists.

### 21.1 The curve shifts (section 8)

- **`CurveShift`** is in `com.soliscode.quant.model.curve`, not `pricing`: `ZeroRateCurve.shifted(CurveShift)` takes it, and `model.curve` is below `pricing` (architecture.md section 3), so the type goes where the curve can see it. It is a sealed interface with `double shiftAt(double years)`, the shift to the zero rate at a time in years on the curve's day count from the curve's base date, and two implementations:
  - `CurveShift.Parallel`, a record of its `size`: `size` at every time;
  - `CurveShift.KeyRate`, a final class (it holds an array, which a record would compare by identity) of a copy of the tenors, an index and a size, with `getTenors()` (a copy), `getIndex()`, `getSize()`, `equals`, `hashCode` and `toString`: Ho's triangle (Ho, "Key Rate Durations: Measures of Interest Rate Risks", *Journal of Fixed Income* 2(2), 1992, pp. 29–44), which is `size` at `tenors[index]`, falls linearly to 0 at the adjacent tenors, and is flat at `size` at and before the first tenor for index 0, and at and after the last for the last index. Between tenors T_k ≤ t < T_(k+1), with w = (t − T_k)/(T_(k+1) − T_k), the triangle of index k is `size`·(1 − w) and that of k + 1 `size`·w, so the triangles of every index add to `size` at every time, to the rounding of 1 − w, of the two products and of their sum: within 4 ulps of `size` (`4 * Math.ulp(size)`), not bit for bit as section 18 put it. With one key tenor the triangle is `size` everywhere, so its shift is the parallel one exactly.
  - `CurveShift.parallel(size)` and `CurveShift.keyRate(tenors, index, size)` make them. Each refuses a size that is not finite, and `keyRate` tenors that are empty, not positive and finite, or not strictly increasing, and an index outside them, with an `IllegalArgumentException` naming the argument, or `NullPointerException` for null tenors.
- **`ZeroRateCurve.shifted(CurveShift)`** returns a private subclass of `ZeroRateCurve`, with this curve's basis and base date, that holds this curve and the shift. Its `getAtYear(y)` is this curve's `getAtYear(y)` plus `shiftAt(y)`, and its `getAtDate(d)` this curve's `getAtDate(d)` plus `shiftAt` of the years from the base date to d on the curve's day count. So the shift is added to the rates this curve gives, by its own lookups: a caller's subclass that overrides `getAtYear` or `getAtDate` (as `CompiledCashflowsTest` does, and `CurveDiscounting` honours) is shifted as it values, not as its raw points would (the stand-in's design review). Every lookup of the shifted curve (`getAtYear`, `getAtDate`, and through them the discount factors, both overloads, and the forward rates, all of which `ZeroRateCurve` computes from the two lookups) sees r(t) + shift(t) exactly, whatever the interpolation. A subclass's override of a method other than the two lookups (`forwardRate(double, double)`, say) is not carried over: the shifted curve computes it from its shifted lookups.
- **Its points.** The shifted curve's `getRates()`, which only `withBasis` and `constantForwardCurve` read, is a package-private `ShiftedCurve`, a `Curve` whose `getY(x)` is this curve's raw `Curve` plus `shiftAt(x)`. So the two derived curves are made from the shifted backing points, the base's raw points plus the shift, as for any curve they are made from its raw points and not from a subclass's overridden lookups: for a base whose lookups override its points, they lose the override, shifted or not (Codex's design review). `constantForwardCurve` reuses the overlay as it is, so keeps the shift exactly on those points. `withBasis` reads its points: `ShiftedCurve`'s `getKnotXValues()` are the base's knots and those of the shift's tenors that lie within them (none for a parallel shift), so that no point needs the base to extrapolate, which a base with `ExtrapolationMethods.NONE` refuses (the stand-in's design review); its `builder()` is the base's builder, cleared, with a point at each of those knots at its shifted value, and the base's interpolation and extrapolation. So `withBasis` keeps the shift at its knots, as it keeps any curve's: exact at the knots, and between them exact for linear interpolation, where the sum of two piecewise linear functions is piecewise linear on the union of their knots; beyond the base's knots the base's extrapolation applies, as for any curve. `withLastKnot` is that builder's curve's, so between knots it is the materialized curve, not the overlay; no code calls it on a shifted curve.

### 21.2 The bumps (sections 3 and 8, R-25)

- **`Bumps`** is a final value in `pricing`, made by `Bumps.builder()` (and `toBuilder()`), with `getParallelShift()` (0.0025), `getDv01Shift()` (0.0001), `getKeyTenors()` (a copy: 0.25, 0.5, 1, 2, 3, 5, 7, 10, 20, 30) and `getVolatilityShift()` (0.01). `Bumps.DEFAULT` holds the defaults. The builder's setters refuse a shift that is not positive and finite, and key tenors that are null, empty, not positive and finite, or not strictly increasing, each with an `IllegalArgumentException` naming the setting (`NullPointerException` for null tenors), at the setter, so that `build()` cannot fail. `equals` and `hashCode` compare every setting.
- **The context.** `PricingContext.Builder.setBumps(Bumps)` (refusing null with `NullPointerException` naming `bumps`) and `PricingContext.getBumps()`, by default `Bumps.DEFAULT`; `toBuilder()` and `withScenario` copy it.

### 21.3 The measures (sections 7 and 19.8)

- `Measure.ValueMeasure.ValueKind` gains `EFFECTIVE_DURATION`, `EFFECTIVE_CONVEXITY`, `EFFECTIVE_DV01` and `VEGA`, each a `Double`, and `Measures` gains the four constants.
- **`KEY_RATE_DV01`** is a `Measure<KeyRateDv01s>`, so it needs a seventh record of `Measure`: `Measure.KeyRateMeasure`, of a `KeyRateKind` whose one value is `KEY_RATE_DV01`, as `DateMeasure` is of its one `DateKind`. `Measures.KEY_RATE_DV01` is it.
- **`KeyRateDv01s`** is a final value in `pricing`, with no public constructor (the engine makes it, so it needs no refusals): a copy of the tenors and of the DV01s, `getTenors()` and `getDv01s()` returning copies, `getDv01(int)` one entry, `size()`, `sum()` their total, added in tenor order, and `equals`, `hashCode` (by the arrays' contents) and `toString`.
- **`MeasureNote.FORWARD_DIFFERENCE`**: vega is the forward difference (21.5).
- **Units.** The differences are not scaled by the shift: `EFFECTIVE_DV01` and `KEY_RATE_DV01` are per δ as set (1bp by default) and `VEGA` per Δσ as set (a point of volatility by default), as R-20, R-21 and R-23 define them. The measures' and `Bumps`' Javadoc says so (the stand-in's design review).
- **The order** (section 7's table): after `OAS_DURATION`, `OAS_CONVEXITY`, the effective measures, then `KEY_RATE_DV01`, then `VEGA`, then the lives.

### 21.4 Recalibration (section 8)

`ModelValuation` gains three default methods, so that a caller's model written against #71's interface still compiles, and has no bump measures until it overrides them:
- **`withCurveShift(CurveShift shift)`**: the valuation recalibrated to the curve shifted. By default it throws `UnsupportedOperationException`.
- **`withVolatilityShift(double shift)`**: the valuation recalibrated with every volatility of its path shifted by `shift`. By default it throws `UnsupportedOperationException`.
- **`allowsVolatilityShift(double shift)`**: whether every volatility the valuation reads, shifted by `shift`, is at least 0, the domain F-007 R-08a allows. By default `true`.

The run turns an `UnsupportedOperationException` from either `with` method, and only from those calls, into `NOT_APPLICABLE` for the measures that need it: the valuation cannot be bumped. This `NOT_APPLICABLE` is not decided before the steps, as section 15's are, but at the bump, which comes after the model's preparation and its spread (step 8): so where either fails first, its error is the bump measures' (the stand-in's design review). A model's other exceptions from a bump map as section 15 says, and fail the measures that need that bump: a level of a recalibrated lattice that cannot be calibrated is `CALIBRATION_FAILED`, and a held spread outside a shifted lattice's domain, which its walk refuses, `INVALID_INPUT`. A failure of one key rate's bump fails `KEY_RATE_DV01` as a whole.

- **`DiscountingModel`'s valuation**: `withCurveShift` is the same compiled walk discounted on `curve.shifted(shift)` (`CompiledCashflows.curveDiscounting`), with nothing compiled again, since the walk's dates and its life day count are the curve's, which the shift keeps (R-36). It has no volatility, so `withVolatilityShift` keeps the default.
- **`LatticeModel` on the curve** (section 20.2): `prepare` wraps the discounting valuation in one whose `withCurveShift` wraps the discounting valuation's, and whose `withVolatilityShift` returns itself, since the value depends on no volatility: vega is then 0 exactly (section 9), and the scenario need hold no volatility for it.
- **`LatticeModel` on the lattice**: the valuation holds its lattice, the one the request held or the one built for it, and the walk's inputs (the terms' cash flows and options, the dates, the convention and the scenario). `withCurveShift` builds `new RateLattice(lattice.getLevelDates(), lattice.getRateCurve().shifted(shift), lattice.getVolatility())`, and `withVolatilityShift` the same on the lattice's curve with its volatility shifted (a package-private `FactorPath` whose value at a date is the path's plus the shift, constant where the path is), and each walks the instrument on it as `prepare` does. So a built lattice and a held one are recalibrated alike: on the lattice's curve, dates, volatility and basis (the basis is the curve's, which the shift keeps). `allowsVolatilityShift` reads the lattice's volatility at each of its level dates, as `RateLattice` reads it. A bumped lattice is not cached: its curve or volatility is new to each call, so no identity key would find it again.
  - A held lattice of a subclass of `RateLattice` (whose protected constructor takes other branch probabilities) cannot be rebuilt by the public constructor without changing its model, so the valuation's `with` methods throw `UnsupportedOperationException`, and the bump measures are `NOT_APPLICABLE`, rather than a value on another lattice than the one held.

### 21.5 One call (sections 5 and 19.6)

- **Not applicable**, before any step (section 15):
  - the effective measures, `KEY_RATE_DV01` and `VEGA`, under a model that does not value rate-dependent options, for terms that have one (section 9's middle column), as the OAS family is;
  - the effective measures and `KEY_RATE_DV01` for terms whose cash flows depend on the scenario (`PricingTerms.isScenarioDependent()`, R-24a), whatever the model, but where every factor they read is a `CurveShiftable` (since #95; F-002 design section 8.1), for a model that has `prepareShifted`;
  - `VEGA` under a model with no volatility (`hasVolatility()`).
- **The held spread** is the model's spread of step 8, solved or the quote's (R-02), and each bump measure carries its `SOLVER_FALLBACK` note where that solve fell back. V₀ is the valuation's `presentValue` at it (section 7), computed once.
- **The bumps**, each a step of its own computed once, in section 5's order: the parallel ±Δ (`getParallelShift`), the parallel ±δ (`getDv01Shift`), each key rate's ±δ in tenor order, and the volatility. Each value is the shifted valuation's `presentValue` at the held spread.
  - `EFFECTIVE_DURATION` = (V₋ − V₊)/(2·V₀·Δ), `EFFECTIVE_CONVEXITY` = (V₊ + V₋ − 2·V₀)/(V₀·Δ²), each `NOT_APPLICABLE` where V₀ is 0, as step 9 guards the durations;
  - `EFFECTIVE_DV01` = (V₋ − V₊)/2 at ±δ;
  - `KEY_RATE_DV01`: for each key tenor, (V₋ − V₊)/2 for `CurveShift.keyRate(keyTenors, i, ±δ)`;
  - `VEGA` = (V(σ + Δσ) − V(σ − Δσ))/2, or, where `allowsVolatilityShift(−Δσ)` is false, V(σ + Δσ) − V(σ) with V(σ) = V₀ and the note `FORWARD_DIFFERENCE` (D-9). The dates are those the model reads the volatility at, for BDT the lattice's level dates: a path's value between them is never read, so it decides nothing (R-23, as reworded; Codex's design review).
- **A bump too small to resolve.** R-25 accepts any positive finite shift, so a shift of 1e-200 can leave V₊ = V₋ = V₀ and its square underflow, and a convexity of 0/0. Step 9's guard (19.6) already refuses a measure whose value is not finite, as `INVALID_INPUT` naming it, so the result is a typed error, not a NaN (Codex's design review). A shift larger than that but still too small, 1e-9 say, can leave the convexity's second difference V₊ + V₋ − 2·V₀ within the rounding of the values, and a convexity of noise, 0 say, that is finite (Codex's code review). So `EFFECTIVE_CONVEXITY` is `INVALID_INPUT` where |V₊ + V₋ − 2·V₀| is at most 64 ulps of the largest of the three values: far above the rounding of a few sums, and far below the change at the default shift, about V·C·Δ², some 7·10⁸ times the bound for V of 100 and a convexity of 1. It detects a total loss of the second difference, not a partial one: a difference a little above the bound passes, with the relative error its rounding gives, which at the default shift is negligible. V₀ of 0 is decided first, before any bump, as `NOT_APPLICABLE`, and a value that is not finite is left to step 9's refusal. The run divides by V₀, 2 and Δ one at a time, and takes the second difference as (V₊ − V₀)/V₀ + (V₋ − V₀)/V₀, with the rounding bound taken relative to V₀ too, so that no intermediate overflows where the values and their differences are finite (Codex's code reviews). No setting is refused; an instrument whose convexity is truly 0 also gets the error at such a shift (the user's decision on #73, 2026-11-24). `KEY_RATE_DV01`'s value is not a number, so the run refuses each of its DV01s that is not finite the same way, naming the tenor (the stand-in's code review).
- **What `Analysis` reports**: `getCurve()` and `getVolatility()` are the unbumped ones, as before.

### 21.6 What `RELEASES.md` records

The new types `Bumps`, `KeyRateDv01s`, `CurveShift` (in `model.curve`) and `Measure.KeyRateMeasure`; the measures `EFFECTIVE_DURATION`, `EFFECTIVE_CONVEXITY`, `EFFECTIVE_DV01`, `KEY_RATE_DV01` and `VEGA`, with the four new `ValueKind`s; `ZeroRateCurve.shifted`; the context's bumps; `MeasureNote.FORWARD_DIFFERENCE`; and `ModelValuation`'s three default methods. Each is an addition, and nothing a caller could do before is changed: a `switch` over `Measure`, `ValueKind` or `MeasureNote` in a caller's code that names every case no longer compiles, a break of types added since 0.1.2 (#71), so it is recorded too.

### 21.7 Tests

- **The shifts**: `shiftAt` of each triangle at, before, between and after the tenors; the triangles of every index sum to the parallel shift at the tenors, between them and outside them, within `4 * Math.ulp(size)`; a shifted curve's zero rate is the curve's plus the shift, under linear and stepwise interpolation; a subclass that overrides `getAtDate` is shifted on its own rates; `withBasis` of a shifted curve keeps the shift at its knots, and works on a base with no extrapolation; each refusal.
- **`Bumps`**: the defaults (D-4), the copies, each setter's refusal naming its setting, and the context's default and copy.
- **Effective duration and convexity** (R-19), section 18's Fabozzi test: the callable from an `OASQuote` of 35bp under `bdt()`, its four-level trees on the curve shifted by 0, +Δ and −Δ calibrated in the test by bisection on F-007's state prices, and the callable valued on each by backward induction; the unshifted tree reproduces F-007's hand value at 35bp (`OASLatticeCallableTest.CALLABLE_AT_35`) to 1e-8, which checks the test's tree; the engine's duration to 1e-10 relative, its convexity to the larger of 1e-6 relative and 1e-8 absolute, and `EFFECTIVE_DV01` against the same trees at ±δ to 1e-9 relative: the two trees agree to about 1e-12 per 100 (section 18), and the DV01 is about 0.024 per 100, so its error is about 4e-11 relative, which 1e-9 holds with room. The callable and the putable are valued under `OptionConventions.ALL_OPTIMAL`, which exercises both calls and puts (`ONLY_OPTIMAL_CALLS` never exercises a put).
- **Key rates** (R-21): option-free bullets of 10 and 30 years under `DiscountingModel`, settlement on the curve's date, under continuous and annual compounding: the DV01s sum to `EFFECTIVE_DV01` within R-21's bound, which the test computes from the bond's cash flows, each payment's time on the curve's day count, and the basis's closed-form g‴ at ε = −δ, where |g‴| is largest over [−δ, δ] for both forms; each key rate's DV01 is checked against the test's own sum of (V₋ − V₊)/2 over the cash flows, discounted on the shifted rates by the basis's formula, to 1e-12 per 100, absolute (a key rate past the bond's maturity has a DV01 of 0). With one key tenor, `KEY_RATE_DV01`'s one DV01 equals `EFFECTIVE_DV01` bit for bit. For the Fabozzi callable under `bdt()` the sum is within 1% of `EFFECTIVE_DV01`, and the difference measured is recorded in the test's comment.
- **Vega** (R-23): 0 exactly for an option-free bond under `bdt()`, with no volatility in the scenario; negative for the Fabozzi callable and positive for the same bond putable at 100, under `bdt()`; at a volatility of 0.005 with Δσ of 0.01, the forward difference with the `FORWARD_DIFFERENCE` note, equal to the difference of two `PRESENT_VALUE`s from `OASQuote`s at the held spread with volatilities 0.015 and 0.005, each to 1e-10 per 100: against the engine's own two values, and against the test's own trees' forward difference, which agree to about 2e-12; at a volatility equal to Δσ, which leaves σ − Δσ = 0, allowed (F-007 R-08a), the central difference with no note.
- **A shift too small to resolve**: a parallel shift of 1e-200 gives `EFFECTIVE_CONVEXITY` `INVALID_INPUT`, not a NaN, and one of 1e-9 gives it `INVALID_INPUT`, not a convexity of 0, while `EFFECTIVE_DURATION` keeps its value.
- **The shifted curve's derived curves**: for a subclass whose lookups override its points, `constantForwardCurve` and `withBasis` of the shifted curve are made from its points plus the shift, as the unshifted curve's are from its points.
- **Vega's dates**: a volatility path that is 0.005 between the lattice's level dates and 0.02 at them gives the central difference, with no note.
- **Floating cash flows** (R-24a): a floating-rate bond's effective measures and `KEY_RATE_DV01` are `NOT_APPLICABLE` on a path that does not move with the curve, and its other measures have values. `FloaterBumpTest` has those of one that does (#95).
- **Section 9's table**: the bump measures for a bullet and a callable under `DiscountingModel` (the callable's `NOT_APPLICABLE`, vega's for both), `bdt()` and `bdt(Scope.ALL)`; a held lattice is recalibrated on its own curve (the effective DV01 from a scenario holding only the lattice equals one from a scenario holding its curve and volatility, bit for bit); a held lattice of a subclass gives `NOT_APPLICABLE`; a caller's model without the `with` methods gives `NOT_APPLICABLE`, one whose `withCurveShift` throws `LatticeCalibrationException` gives `CALIBRATION_FAILED` to the curve-bump measures and values to the rest, and one whose shifted valuation's `presentValue` throws `IllegalArgumentException` (as a lattice walk refuses a spread outside its domain) gives `INVALID_INPUT` to the curve-bump measures, while `OAS`, `PRICE` and the lives keep their values.
- **Determinism** (R-32, R-40, R-41): the bump measures join section 18's tests, bit for bit, shuffled and on 8 threads.

## 22. The facade and the removals, as #74 builds it

Built (#74). This section is what #74 builds of sections 3, 10, 11, 16 and 18: `PricingContext.forInstrument`, the bond's facade, the option convention's move off the bond, the removal of the bond's other calculation methods and of the analysis types, the test against the removed methods, and goal 1's sweep (R-07, R-29, R-33). Where it and an earlier section differ, this one says what exists.

### 22.1 The facade's context (sections 3 and 10)

`PricingContext.forInstrument(Priceable instrument, Scenario scenario)` returns the context built from `builder(scenario)` with every setting at section 3's default but the yield's and the yield to worst's solvers, which are the instrument's market convention's (`instrument.getPricingTerms().getMarketConvention().getYieldSolverConfig()`, or none where it sets none). Its option convention is none, so a call takes the terms' default, which for a bond is its market's (22.3): section 10's "the option convention is the market's default" through the terms, so that a caller's `Priceable` whose terms name another default keeps it. The terms are read for the market convention because `Priceable.getMarket()` is a `Market`, which has none: only `BondMarket` has `getMarketConvention()`. It refuses a null argument with `NullPointerException` naming it.

### 22.2 The facade (section 10, R-33)

- **`Bond`'s default methods.** `analyze(Quote quote, Set<? extends Measure<?>> measures, Scenario scenario)` is `PricingEngine.of(PricingContext.forInstrument(this, scenario)).analyze(this, quote, measures)`. The scalar methods are each `analyze` of one measure, then `getDouble`:

  | Method | Measure |
  |--------|---------|
  | `presentValue(tradeDate, scenario)` | `PRESENT_VALUE` from `Quote.ofOAS(0.0, tradeDate, getMarket())` |
  | `presentValueFromQuote(quote, scenario)` | `PRESENT_VALUE` |
  | `priceFromQuote(quote, scenario)` | `PRICE` |
  | `yieldFromQuote(quote, scenario)` | `YIELD`; a `YieldQuote` gives its own value, on whatever basis it names, as today (below) |
  | `yieldToWorstFromQuote(quote, scenario)` | `YIELD_TO_WORST`, or `Measures.yieldToWorst(basis)` for a `YieldQuote` that names a basis, so that it is on the quote's basis as `yieldFromQuote` is. It is the yield-to-worst solve from the quote's present value, with its bounds (R-15, R-26), even for an option-free bond: it need not return the quoted number, and, where the yield is solved or bounded (a closed form is bounded only where the market sets a yield config, F-006 design 10.4), a quoted yield outside the yield-to-worst solver's bounds is `NOT_CONVERGED` where `yieldFromQuote` returns it (new: the bond had only `yieldToWorstFromPrice`) |
  | `zSpreadFromQuote(quote, scenario)` | `Z_SPREAD` |
  | `oasFromQuote(quote, scenario)` | `OAS` |

  **A quote of the variable asked for** gives its own value, without the engine, as today's methods do: `priceFromQuote` of a `PriceQuote`, `yieldFromQuote` of a `YieldQuote` (on whatever basis it names), `zSpreadFromQuote` of a `ZSpreadQuote` and `oasFromQuote` of an `OASQuote` return `quote.getValue()`, after refusing a null scenario. `yieldFromQuote` of a `SpreadQuote` returns its benchmark's rate plus its spread (`asYieldQuote(scenario).getValue()`), as today, so it needs the benchmark and nothing else of the scenario (the stand-in's code review). So does `oasFromQuote` of a `ZSpreadQuote` where the terms have no rate-dependent option under their default convention (`terms.hasRateDependentOptions(terms.getDefaultOptionConvention())`, the convention the facade's context prices by): F-007 R-22's rule, which makes that OAS the quoted spread (D-8), as today. So such a call needs nothing of the scenario, as today: a floating bond quoted at 5% gives 5% from `yieldFromQuote` even with its index's fixing missing, where the engine would first price the quote and fail `MISSING_DATA`. This is a rule of the quote and, for the last case, of the terms' options under their convention, not of the kind of bond: it holds for every instrument. 22.5's `FacadeTest` checks each case with `Scenario.empty()`.

  Under the default model a bond with no rate-dependent option is valued on the curve (R-16), so `presentValue` is its value at a zero z-spread, as today's, and a bond with one its lattice value at a zero OAS, as today's.
- **`accruedInterest(settleDate, scenario)` and `notional(settleDate, scenario)` stay the bond's own**, where section 10 and R-33 list them among the methods that call the engine. The terms read the accrued interest (`PricingTerms.Builder.setAccruedInterest(this::accruedInterest)`, section 14.1), so a default method that called the engine would call itself; and the engine has no measure of the notional to answer `notional` with. Both are conventions of the bond, as its schedule is, not analytics of a quote. R-33 is amended to say so. `FixedCouponBond`'s and `InterestAtMaturityBond`'s accrued interest is taken on `getCashflows()` with the scenario (`CashflowCalculations.accruedInterest`), so a subclass that gives other cash flows accrues on the cash flows the engine discounts; on the library's bonds it equals the fixed-coupon accrual it was (Codex's code review). `maturityInYears`, `settleDate`, `hasOptions` and the accessors stay too.
- **`Instrument.presentValue` and `presentValueFromQuote`** stay abstract in `Instrument`; `Bond`'s defaults implement them. `AbstractBond`'s own implementations of the kept methods (`presentValue`, `presentValueFromQuote`, `priceFromQuote`, `yieldFromQuote`, `zSpreadFromQuote`, `oasFromQuote`) go, since a class's method overrides an interface's default: so `AbstractBond` holds none of the analytics (section 10).
- **`FixedRateBond` and `FloatingRateBond`** (D-10, section 11). Their methods returning a `double` call the facade, with the quote they build and a scenario holding the curve or rate path they are given (`Scenario.builder().addFactor(...)`), or `Scenario.empty()`. Those that returned an analysis type become, with the same leading parameters and the measures last:
  - `FixedRateBond`: `analyzeFromYield(tradeDate, yield, measures)`, `analyzeFromZSpread(tradeDate, zSpread, zeroCurve, measures)`, `analyzeFromPrice(tradeDate, price, measures)` and `analyzeFromPrice(tradeDate, price, zeroCurve, measures)`;
  - `FloatingRateBond`: `analyzeFromYield(tradeDate, yield, indexRatePath, measures)`, `analyzeFromZSpread(tradeDate, zSpread, zeroCurve, indexRatePath, measures)`, `analyzeFromPrice(tradeDate, price, indexRatePath, measures)` and `analyzeFromPrice(tradeDate, price, zeroCurve, indexRatePath, measures)`.

  Their methods named for a removed method (`presentValueFromPrice(tradeDate, price)`, `priceFromYield(yield, tradeDate)`, `zSpreadFromPrice(tradeDate, price, zeroCurve)` and the others) keep their names and parameters: they take primitives, not quotes, so they do not collide with the removed ones. No library class implements `FloatingRateBond`; it is kept for F-002, and its tests use a test-only implementation (22.5).
- **Errors**: a scalar method throws `MeasureException`, with the engine's error and its cause (section 10). A null quote, scenario or measure set is refused as the engine and `forInstrument` refuse it.

### 22.3 The option convention (R-07)

- `Bond.getOptionConvention()` becomes a default method returning `getMarket().getDefaultOptionConvention()`. The bonds' own fields and overrides go: `FixedCouponBond`'s and `ZeroCouponBond`'s fields, and `MunicipalZeroCouponBond`'s constructor argument. `InterestAtMaturityBond`, which has no field, overrides it to return `ALL_NEVER`; the override goes, so it returns its market's default too (`US_MUNICIPAL` for a `MunicipalNote`). It has no options, so no value changes, but the getter's answer does, and `RELEASES.md` records it.
- **What goes**: `Bond.withOptionConvention` and its overrides; `WithOptionsBuilder.setOptionConvention` and `getOptionConvention`, and each builder's implementation; `FixedCouponBondSpec`'s read of it; the protected copy constructors that take a convention (`FixedCouponBond(FixedCouponBond, OptionConvention)`, `ZeroCouponBond(ZeroCouponBond, OptionConvention)`), which become copy constructors of the bond alone, for a subclass (the tests' bonds that override `getCashflows` use them). Every constructor that takes a convention, public or protected (`FixedCouponBond`'s, `ZeroCouponBond`'s four field constructors, `MunicipalZeroCouponBond`'s), loses that parameter, so none is left to ignore it.
- `hasRateDependentOptions()` becomes `hasRateDependentOptions(OptionConvention convention)`, the same test under the convention given, refusing null with `NullPointerException` naming `convention`.
- **Where each choice survives**: every convention a builder could set is set in the context (`PricingContext.Builder.setOptionConvention`), through `PricingEngine` (section 11), and the curve bootstrap takes a context for it (22.4a). The facade has no convention parameter: it prices by the market's (D-1).

### 22.4 What goes (sections 11 and 16)

- **`Bond`**: `presentValueFromPrice`, `presentValueFromYield`, `presentValueFromZSpread`, `presentValueFromOAS`; `priceAnalysisFromQuote`, `priceFromYield`, `priceAnalysisFromYield`, `priceFromZSpread`, `priceAnalysisFromZSpread`, `priceFromOAS`, `priceAnalysisFromOAS`; `yieldAnalysisFromQuote`, `yieldFromPrice` (three overloads), `yieldAnalysisFromPrice` (two); `priceFromYieldToWorst`, `priceAnalysisFromYieldToWorst`, `yieldToWorstFromPrice` (three), `yieldToWorstAnalysisFromPrice` (two); `zSpreadAnalysisFromQuote`, `zSpreadFromPrice`, `zSpreadAnalysisFromPrice`; `oasAnalysisFromQuote`, `oasFromPrice`, `oasAnalysisFromPrice`; and 22.3's. Their implementations in `AbstractBond`, `FixedCouponBond`, `ZeroCouponBond` and `InterestAtMaturityBond` go with them, and so do `AbstractBond`'s protected helpers that are left with no caller: `priceFromPresentValue` and `yieldSolverConfig` (which have none today), `marketYieldSolverConfig` and `yieldBasisOf`, and the private lattice helpers. `discountTo` and `pricingTermsBuilder` stay, for the terms.
- **`calc`**: `BondAnalysis`, `YieldAnalysis`, `ZSpreadAnalysis` and `OASAnalysis`, and every method that returns one: `CashflowYieldCalculations`' `priceAnalysisFromYield` and `yieldAnalysisFromPrice`, `CashflowYieldToWorstCalculations`' `priceFromYieldToWorstAnalysis` and `yieldToWorstFromPriceAnalysis`, `CashflowZSpreadCalculations`' `priceAnalysisFromZSpread`, `zSpreadAnalysisFromPrice` and `presentValueFromZSpreadAnalysis`, `CashflowOASCalculations`' `priceAnalysisFromOAS` and `oasAnalysisFromPrice`, and `DiscountBondYieldCalculations`' `priceFromYieldAnalysis`, `yieldFromPriceAnalysis` and `presentValueFromYieldAnalysis`, in all their overloads, with the private helpers only they call (`CashflowYieldToWorstCalculations`' `Walk.priceAnalysis` and `yieldAnalysisFromPrice` among them). The yield to worst's Newton step, which took its derivatives from `priceAnalysisToWorst`'s analysis, takes them from a `Walk.presentValueDerivatives` of the redemption lowest at the yield (the later on a tie), the same automatic differentiation of the same walk: `CashflowYieldCalculations.presentValueFromYield`'s `DerivativeStructure` form, and for a zero a package-private `DiscountBondYieldCalculations.presentValueDerivatives`. `calc`'s methods that return a `double` stay. The engine does not call the price, yield, spread and OAS ones among them (it uses `calc`'s compiled walk, `redemptionsToWorst`, `walk`, `latticeDates`, and the default solver settings; the terms and `AbstractBond.notional` use `CashflowCalculations`' accrued interest and notional, which stay in use), so after #74 only tests call those: they are 22.5's reference for the facade, and #75, which stops exporting `calc`, decides what it keeps.
- `CurveBootstrapCalculations` and `CurveBootstrapException` are in `model.termstructure` since #78 (section 11's row), so #74 moves nothing there; 22.4a changes what the bootstrap calls.

### 22.4a The curve bootstrap

`CurveBootstrapCalculations.bootstrapZeroRateCurve` prices each term's bond by three of the bond's methods: `presentValueFromQuote` and `yieldFromQuote` for the term's quote, and `presentValueFromZSpread` at a zero z-spread for each trial curve. The last goes (22.4), and through the facade the first two would throw `MeasureException` where the bootstrap today lets `MissingFactorException` and `IllegalArgumentException` propagate (its `@throws` name only `CurveBootstrapException` and `IllegalArgumentException`). A bond's own option convention, which today a caller sets with `withOptionConvention` before putting the bond in a `YieldTermStructure`, also decides how its options are applied in each of the three.
- **Each price is the engine's.** The bootstrap analyzes each term with `PricingEngine`: `PRESENT_VALUE` and the yield from the term's quote, and `PRESENT_VALUE` from the zero `ZSpreadQuote` on the trial curve (a z-spread walk on the curve whatever the model, R-16). The yield, which seeds the knot, is the facade's (22.2): `Measures.yield(basis)` for a `YieldQuote` that names a basis, so its seed is the quoted number as today, with no conversion solve; `YIELD` otherwise.
- **Its exceptions are kept.** Where a measure fails with a cause that is a `RuntimeException` (`MissingFactorException`, `IllegalArgumentException`, `SolverException`, `LatticeCalibrationException`), the bootstrap throws that cause, as today; a failure with no cause throws the `MeasureException`. Its Javadoc says so, `MissingFactorException` among its `@throws`.
- **The convention survives, term by term.** Today each term's bond carries its own convention, so one curve can mix a callable priced under `ALL_NEVER` with another under its market's default. `bootstrapZeroRateCurve(YieldTermStructure, Function<? super Bond, PricingContext> contextFor)` and `bootstrapZeroRateCurve(YieldTermStructure, Function<? super Bond, PricingContext> contextFor, Curve.Builder)` are added: each term's bond is priced under `contextFor.apply(bond)`, applied once per term before its knot's solve, not per trial curve (its scenario, option convention, model and solvers), the trial curves overriding that context's scenario's discount curve for the term's market. One context for every term is `bond -> context`; a convention for one bond is a function that gives that bond its own context. A null function, or a null context it returns, is refused with `NullPointerException` naming `contextFor`. The trial curves are priced with the context's cache replaced by `PricingCache.none()`: each is new, so its entries would only evict the caller's. The two existing overloads, which take a `Scenario`, are `contextFor` = `bond -> PricingContext.forInstrument(bond, scenario)`, so their values are today's for a bond that kept its market's convention. A caller who set a bond's convention sets it in the context. `model.termstructure` is the last layer (architecture.md section 3), so it may use `pricing`.
- **Tests**: `CurveBootstrapCalcTest`'s figures are kept; a premium callable term, whose call the default convention exercises on the curve, bootstrapped under a context with `ALL_NEVER` gives the curve that the same bond with no call gives (to 1e-12, or bit for bit where the walks agree so), and under its market's default a different one; a curve of two such callables, the first given `ALL_NEVER` by `contextFor` and the second its market's default, has the first knot of the curve whose two terms both take `ALL_NEVER` (the first knot depends on the first term only), a second knot that differs from that curve's, and reprices the second term under its market's default to the bootstrap's repricing tolerance; a term quoted by a `YieldQuote` on a basis of its own seeds its knot with the quoted number, and gives today's curve; a term whose `SpreadQuote` benchmark is missing still throws `MissingFactorException`.

### 22.5 The test against the removed methods (section 18)

- **Before the removal**, on the branch, a test compares each removed method with the facade (or with `analyze` under the context a removed method's choice maps to, section 11), for a fixture of each kind of bond the tests of `instrument` and `calc` build, each taking its own path through the calculation: a US Treasury bullet; a corporate callable (American), a European callable and a Bermudan callable; a putable; a partial call; an amortizing bond; a municipal bond with MSRB conventions; an option-free zero, a zero with a call, a Treasury bill on the short-term simple-fraction basis, a `MunicipalZeroCouponBond` and a `MunicipalNote`; an interest-at-maturity bond; a bond with one payment left, in a market that sets a yield `SolverConfig` and in `DEFAULT_BOND_MARKET`, which sets none (22.1's two cases); a pre-refunded bond; and a bond with a floating last coupon. Each is quoted by a price, a yield, a z-spread, an OAS and a benchmark spread, where its market and the bond allow. `FixedRateBond`'s conveniences are compared on the fixed bonds, and `FloatingRateBond`'s on a test-only implementation of it: the floating-last-coupon bond, implementing `FloatingRateBond` with the index's symbol. Section 17's tolerances apply, R-18's normalization is undone by hand, and D-8's OAS change is asserted as section 18 says (the z-spread, and `Scope.ALL` for today's lattice OAS). Its result is recorded on #74 before the removal: 16 of the 17 fixtures agree on every comparison. The one that does not is the floating-last-coupon bond, a test subclass of `FixedCouponBond` that overrides `getCashflows()`. Its yields differ because `FixedCouponBond`'s own yield methods read the schedule it was built with, where the engine reads the terms, which are `getCashflows()` (its z-spreads agree). After #74 such a subclass is priced on its override for every measure, and `RELEASES.md` records it. No bond class builds an amortizing schedule, so that one is compared through `CashflowInstrument` in `FacadeTest`.
- **After the removal**, the parts whose reference still exists are kept, in `FacadeTest`: the facade against `calc`'s surviving `double` methods for the same fixtures and quotes (price, yield, yield to worst, z-spread, OAS and present value), against `analyze` under an explicit context, D-8's cases, the quote of another market whose scenario holds only that market's curve (R-09), and `FixedRateBond`'s and `FloatingRateBond`'s conveniences, the `analyzeFrom…` methods among them, against the facade and `analyze`. The analysis-type parts (durations, redemption dates, lives) cannot outlive the types; the measures' own tests (sections 18 and 19.9) hold those.

### 22.6 The tests that called what goes

Each test keeps its fixture, its expected figures and their sources:
- a removed method's call becomes the facade's where the bond prices by its market's convention, and `analyze` under a context otherwise (a convention, a `SolverConfig`, a basis or a model the facade does not take, section 11);
- an analysis getter becomes its measure (section 11's table). A raw derivative a test compared becomes −PV × duration or PV × convexity, as section 17 says, with the same tolerance;
- a test of `calc`'s analysis methods moves to `calc`'s `double` methods where the figure is one they give, or to `analyze` on a `CashflowInstrument` (R-04) where it is a duration, a redemption date or a life;
- a test whose bond set an option convention builds the bond without it and sets the convention in the context.

Where the engine's solve can stop elsewhere within its accuracy (section 17), the tolerance becomes the solver's accuracy, and the test says so. `yieldFromQuote` of a `YieldQuote` on a basis of its own gives the quoted value, as today (22.2), so no test of it changes.

### 22.7 Goal 1's sweep (R-29, section 18)

`GoalOneSweepTest` runs a bullet and a callable under `DiscountingModel`, `LatticeModel.bdt()` and `bdt(Scope.ALL)`, with a curve and a volatility in the scenario, from a `PriceQuote` and an `OASQuote`, with every measure of `Measures` (the constants, and the yield and risk measures on a basis of their own and to worst). For each cell it asserts section 9's table: a value, or `NOT_APPLICABLE` where the table says so (under `DiscountingModel`, the callable's OAS family, bump measures and vega, every measure from an `OASQuote` for the callable, and vega for both). Any other error, or an exception, fails it. F-002 adds its instruments to it.

### 22.8 What `RELEASES.md` records

Section 16's breaks that #74 makes: the removed methods and types (22.3, 22.4), with where each choice survives (section 11); the facade's exceptions (`MeasureException`); D-8's OAS; R-18's normalization, for a caller moving from an analysis type to a measure; `Bond.analyze(quote, measures, scenario)`, `yieldToWorstFromQuote`, `hasRateDependentOptions(OptionConvention)`, `forInstrument`, the bootstrap's two overloads that take a function from a bond to its context, and `FixedRateBond`'s and `FloatingRateBond`'s `analyzeFrom…` methods, added; `getOptionConvention()` a default method that returns the market's, and `InterestAtMaturityBond`'s answer to it; and the constructors, public and protected, that lose their convention.

### 22.9 The user guide

Every user-guide page that describes what #74 changes is brought in step (the `soliscode:docs` skill's rule):
- `upgrading.md`'s "Breaking changes" gets an entry for each break of 22.8 a caller must act on, with a before and after: `withOptionConvention` and the builders' `setOptionConvention` to the context; each analysis type's getters to measures, durations normalized; the `SolverConfig` overloads to the context's solvers; a basis argument to `Measures.yield(basis)`; and catching `MeasureException` and reading its error's kind and cause.
- `troubleshooting.md`: its entries that say a calculation throws `SolverException` or `MissingFactorException` say the facade throws `MeasureException` with that cause, and its solver advice and its yield-to-worst entry name the context and `analyze`, not a bond's convention or `yieldToWorstFromPrice`.
- `reference/errors.md`: the `SolverException` and `MissingFactorException` entries get the same note, and their advice names the context's solvers.
- `reference/configuration.md`: the option convention is the context's (not `FixedCouponBond.Builder`'s), and the solver section names the context's solvers.
- `glossary.md`: yield to worst cites MSRB Rule G-15 and FINRA Notice 08-52 through `CashflowYieldToWorstCalculations`, not `Bond.priceFromYieldToWorst`.

`FirstStepsTest`, which compiles the getting-started sample, still passes.

### 22.10 The other documents

R-33 in requirements.md is amended for 22.2's `accruedInterest` and `notional`. F-006's and F-007's documents, which describe `YieldAnalysis` (F-006 design sections 3 and 12) and `Bond.hasRateDependentOptions()` with the analytics that chose by it (F-007 design section 10, requirements D-6, R-21, R-22), get a note that #74 removes them, pointing here: they are Built records of what those tasks built, so they are not rewritten.

### 22.11 After Codex's code review: the conversion's accrued interest, and the price to worst

Built (#74). The user's two decisions on #74 (2026-11-25), each keeping a calculation path that the removed methods had and the engine did not.

**A present value from a quote reads no accrued interest it does not need** (section 19.6, steps 1, 3 and 4; R-31). The removed `presentValueFromZSpread`, `presentValueFromYield` and `presentValueFromOAS` valued the cash flows without the accrued interest. The engine read the accrued interest in step 1, before the conversion, so a caller's own instrument whose accrued interest needs a factor its cash flows do not gave `MISSING_DATA` for its present value. The conversion is now two steps, each computed at most once (R-02):
- **The present value**, forced first for every measure, as the conversion was (so step 2's `OASQuote` check, which it makes after refusing a quote whose value is not finite and before anything else, and R-31's "every measure" still hold). From a `YieldQuote`, a `SpreadQuote`, a `ZSpreadQuote` or an `OASQuote`, the compiled form's or the model's value at the quoted variable, reading no accrued interest. Where the terms have a yield view, a yield or spread quote's value is of the view's cash flows and is turned into money, which reads the view's accrued interest and, for a clean price, the money's (F-002 design section 5, Built, #92). From a `PriceQuote`, `presentValueFromPrice(price, accrued)`, which reads it for a clean price. A present value that is not finite is every measure's `INVALID_INPUT`, as step 3 refuses it.
- **The price**, read only by `PRICE` and `PRICE_TO_WORST` (below): a `PriceQuote`'s value; any other quote's `priceFromPresentValue(pv, accrued)`, which reads it for a clean price too. A price that is not finite is `INVALID_INPUT` for those measures.

`ACCRUED` reads the accrued interest, after the forced present value. A dirty price holds the accrued interest already, so its conversions do not ask for it, and its failure is `ACCRUED`'s alone, whatever the quote; `prepare` does not ask for it either (#93). For a clean price, from a yield, spread, z-spread or OAS quote, a failure of the accrued interest alone fails `PRICE`, `PRICE_TO_WORST` and `ACCRUED`, and the other measures (`PRESENT_VALUE`, the solved variables, their durations and convexities, the bump measures, the lives) have their values. From a `PriceQuote` the present value needs the accrued interest, so its failure is every measure's, `PRICE` included, as before (the facade's `priceFromQuote` of a `PriceQuote` returns the quote without the engine, 22.2). R-31 is amended to say that the conversion's error is every measure's where the present value cannot be found, and where only the accrued interest fails, that error is `PRICE`'s and `PRICE_TO_WORST`'s, which read the price, and `ACCRUED`'s. Library bonds read the same factors for their accrued interest as for their cash flows, so their values and errors are unchanged.

**The price to worst** (section 11's row for `priceFromYieldToWorst`). The removed method priced a yield as a yield to worst: the lowest price at the yield over the redemptions `YIELD_TO_WORST` takes, each call forced on its date (`CashflowYieldToWorstCalculations.redemptionsToWorst`). `PRICE` under `ONLY_OPTIMAL_CALLS` gives the same value for the library's options, but not for a caller's `EmbeddedFullCallOption` subclass whose `isExercised` declines a call: the forced redemption counts it, the convention does not, so the price would not invert `YIELD_TO_WORST`. Added:
- **`ValueKind.PRICE_TO_WORST`**, the constant `Measures.PRICE_TO_WORST`, and the factory `Measures.price(YieldKind kind)`, which gives `PRICE` for `CONVENTION` and `PRICE_TO_WORST` for `TO_WORST`.
- **From a `YieldQuote` or a `SpreadQuote`:** the lowest, over the walks of `redemptionsToWorst` compiled on the quote's basis (its own, else the terms'), of the price at the quoted yield, `priceFromPresentValue(pv, accrued)`: `CashflowYieldToWorstCalculations.priceFromYieldToWorst`'s value, the exact inverse of `yieldToWorst` on that basis. Nothing left after settlement is worth 0, as `calc`'s price to worst gives it (only `YIELD_TO_WORST`'s solve refuses it, `requireRemaining`); a spread quote whose benchmark gives a yield that is not finite is `INVALID_INPUT` (Codex's code review).
- **From any other quote:** the price. It solves nothing: each redemption's price falls strictly and continuously in the yield, so the yield to worst a price implies prices back to it. It is the price even where `YIELD_TO_WORST` itself fails (outside its solver's bounds, say), which its Javadoc states.
- **It does not read the quote's present value** from a yield or spread quote: the conversion's forced present value values the convention's walk, whose exercise test (a caller's option's, say) can need what the forced redemptions do not, and the removed method priced the forced redemptions alone. So for `PRICE_TO_WORST` from such a quote the run checks only that the quote's value is finite, and the conversion's errors are not its own (Codex's code review). This is the one exception to the forced present value above, and R-31 names it.
- **The walks are compiled once per basis per call**: the list of to-worst walks on a basis is a step of its own, which `PRICE_TO_WORST` and `YIELD_TO_WORST` on that basis share (R-36).

**The analysis at a quoted yield to worst** (`priceAnalysisFromYieldToWorst`'s date, redemption price and risk) is the convention's measures from the `YieldQuote` under `ONLY_OPTIMAL_CALLS`, which agree for the library's options; for a caller's option whose `isExercised` declines a call they follow its rule, where the removed method forced the call. The `TO_WORST` measures keep one meaning: from a yield quote they are the yield to worst its price implies, solved (the user's decision on #74, after Codex's fifth code review).

It is computed after `YIELD_TO_WORST`, in section 7's order. A bond's `priceFromYieldToWorst` becomes `analyze` with `Measures.PRICE_TO_WORST`; section 11's row and `RELEASES.md` point there. Adding a `ValueKind` breaks a caller's exhaustive `switch` over it, which `RELEASES.md` records.

**Tests:**
- A caller's instrument whose accrued interest throws `MissingFactorException` while its cash flows need nothing, with a clean price: from a `ZSpreadQuote`, a `YieldQuote` and an `OASQuote`, `PRESENT_VALUE`, `YIELD`, `Z_SPREAD` and their durations have values, and `PRICE`, `PRICE_TO_WORST` and `ACCRUED` are `MISSING_DATA`; from a `PriceQuote`, every measure is `MISSING_DATA`. With a dirty price, only `ACCRUED` is, from each of them (#93).
- `PRICE_TO_WORST` from a `YieldQuote` equals `calc`'s `priceFromYieldToWorst` to 1e-12 relative, for the callable fixtures, a zero with a call and a bullet, and from a `YieldQuote` on a basis of its own on that basis; `Measures.yieldToWorst(basis)` from a `PriceQuote` of that price is the quoted yield within the solver's accuracy.
- A caller's call option that declines every exercise: `PRICE_TO_WORST` forces the call and equals `calc`'s, while `PRICE` under `ONLY_OPTIMAL_CALLS` is the maturity price.
- `Measures.price(CONVENTION)` is `PRICE`; from a `PriceQuote`, `PRICE_TO_WORST` is the quote.
- The sharing of the to-worst walks is by construction, a memoized step per basis (`AnalysisRun.worstWalks`): no hook of the compile can count it without a test-only seam, so no counting test is written (as built).

## 23. The exported API, as #75 builds it

Built (#75). Section 13 as it stands, but for where the one offender's overload goes (23.2).

### 23.1 The module name and the test

- **The module name.** `quant-analytics/pom.xml` configures `maven-jar-plugin`'s `archive` with the manifest entry `Automatic-Module-Name: com.soliscode.quant`. The parent sets only the plugin's version, so this is no gate setting. No test reads the jar, which the tests run before; the check is `jar --describe-module --file quant-analytics/target/quant-analytics-*.jar`, run on the branch after `package`, which gives `com.soliscode.quant@0.1-SNAPSHOT automatic`, recorded on #75 as the criterion's evidence.
- **The Javadoc gate.** With the entry, the parent's Javadoc gate (maven-javadoc-plugin 3.12.0) reads the module name from the built jar and runs in module-path mode, patching the dependencies into the module, and failed on 165 `@inheritDoc` warnings in builders that override common-core's methods. The fix was the gate's, in soliscode-parent (soliscode/soliscode-parent#42; the user's decision of 2026-11-25), released in parent 0.1.18; #87 moved this project to 0.1.19 (1.1.0 since #89), and the Javadoc gate passes with the entry.
- **`ExportedApiTest`**, in the root package's tests, holds the two lists as constants: `NOT_EXPORTED` (`calc`, `math`, `math.algebra`) and `EXPORTED` (the 34 other packages of section 13's rule, `math.solver` among them; there is no `pricing.model` or `pricing.internal`, section 19.1). It reads the main class directory, the one that holds `PricingEngine`'s class file, from the test class path, and loads each class without initializing it.
  - **Every package is placed.** The packages of the class files equal the union of the two lists, and no package is in both: a new package fails the test until it is placed, and so does a listed package that no longer exists.
  - **The signatures.** For each type of an exported package that is public, or a public or protected member of such a type (neither local, anonymous nor synthetic), the test walks its type parameters, generic superclass and interfaces, and each public or protected field's type, constructor's and method's type parameters, parameters, return type and thrown types (synthetic and bridge members excepted). It walks too the public and protected fields, methods and member types (and theirs, as types of the API) of each supertype of this module that is not part of the API, a package-private class or interface, which a caller reaches through the public type: javac's visibility bridges for them are synthetic, and fields and interface methods get none. It checks those supertypes' own generic superclass and interfaces too, since a type argument one binds (`Hidden extends Base<DerivativeStructure>`) reaches the caller through an inherited member's type variable (Codex's design review); this is stricter than resolving each binding, since it reports a bound type argument whether or not a member uses it (the stand-in's design review; `time.daycount.AbstractDayCount` is such a class today, with no offender). It follows type arguments, wildcard and type-variable bounds, owner types and array components, and reports every type from `org.hipparchus` or from a package of `NOT_EXPORTED`, each with the member that names it, all at once.
  - **The check's own test.** A nested type of the test whose signatures name `DerivativeStructure` in a parameter, `math.algebra.Algebra` in a wildcard's bound and `calc.CompiledCashflows` in a protected field, and which inherits a method returning `DerivativeStructure` from a package-private class and a default method taking `CompiledCashflows` from a package-private interface, and whose package-private superclass binds a public generic base's type variable to `DerivativeStructure` and declares a public nested interface whose method returns one, gives those seven offenders, so the walk cannot pass by finding nothing. A second nested type gives nine more, each named exactly: a class type parameter bounded by `Algebra`, a public constructor taking `CompiledCashflows`, a method type parameter bounded by `DerivativeStructure` (in its type parameters, parameter and return), a `DerivativeStructure[]` and a `List<DerivativeStructure>[]` return, a thrown Hipparchus exception, and an owner type's argument (`Outer<DerivativeStructure>.Inner`), so each kind of type the walk follows is tested (the stand-in's code review); the inherited member type is Codex's code review, since a caller names it as `Subtype.Nested`. The walk keeps the types it has checked, so a member type that extends its package-private owner ends it, and a third nested type tests that.
- **Generic methods.** A method whose signature is generic, `Compounding`'s and `InterestRateBasis`'s `<N> N discountFactor(N annualRate, …)` among them, names no Hipparchus type and passes: it takes a `Double` or a `DerivativeStructure` at run time, as before. R-34 is about signatures, so this stays (no choice is removed); its Javadoc no longer links to `math.algebra` (23.3). So the exported API keeps a run-time contract with Hipparchus: a caller's own `Compounding` implements the abstract `<N> N compoundFactor(N, double, Frequency)`, and the engine's derivative measures pass it a `DerivativeStructure` (through `InterestRateBasis`' generic methods, from `CompiledCashflows`' discounting). The library's compoundings do it with `Algebras`, which is not exported; a caller's does it with Hipparchus's own arithmetic, or by delegating to a library compounding. `Compounding`'s Javadoc, `RELEASES.md` and the upgrading guide say so. This agrees with R-34's text, with D-3, which is about the engine's API, and with D-5, which names the packages that hold Hipparchus types; `rate` holds none.

### 23.2 What the test found, and the fix

On `main` at the start of #75 the test found one offender, the one section 13 names: `ZeroRateCurve.discountFactor(LocalDate, LocalDate, DerivativeStructure)`, in its parameter and its return type. Section 13 moves it to `math`, but `math` may not use `model.curve`: `rate` uses `math` and `math.algebra` (`Compounding`'s `Algebra`, `SimpleFractionCompounding`'s solver), and `model.curve` uses `rate`, so a `math` helper taking a `ZeroRateCurve` would close a package cycle, which the parent's `noPackageCycles` refuses (`math` → `model.curve` → `rate` → `math`: `SimpleFractionCompounding` imports `math.RootSolvers` and `math.algebra.Algebra`). It goes to `calc`, the other package that is not exported, as `CashflowZSpreadCalculations.discountFactor(ZeroRateCurve, LocalDate, LocalDate, DerivativeStructure)`, beside the z-spread's discounting, with the same arithmetic on the curve's public `getBasis()`, `getBaseDate()` and `getAtDate`. No main code called the overload; its two tests (`ZeroRateCurveTest.discountFactorDerivative` and `CompiledCashflowsTest`'s curve discounting) call the helper, with their figures unchanged. Taking it out of the exported API is the user's decision D-5, which names it.

### 23.3 The Javadoc

The Javadoc of an exported package no longer links to `calc`, `math` or `math.algebra`:
- `rate.Compounding`'s four links to `Algebra` say what the generic methods take, a `Double` or a `DerivativeStructure`, and that any other type is refused;
- `cashflows.CashflowSchedule`'s and `ListCashflowSchedule`'s lists of `calc`'s classes, and `ListCashflowSchedule`'s link to `CashflowPresentValueCalculations`, name the engine (`PricingEngine`, `CashflowInstrument`);
- `instrument.InterestAtMaturityBond`'s link to `CashflowYieldCalculations` names `PricingEngine`, and `ZeroCouponBond`'s to `DiscountBondYieldCalculations` names `TimeMeasure.DiscountBond`, whose period dates bound the final periods;
- `model.curve.ZeroRateCurve`'s to `CashflowZSpreadCalculations` names `PricingEngine`;
- `market.MarketConvention`'s four links to `BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG` state the default yield solver (section 12.4's) in its class description, and the other three point there.

The package descriptions of `calc`, `math` and `math.algebra` say that the package is not exported, is the engine's internals, and may change in any release without a note (D-1, D-5).

The imports used only by those links go. A `{@code}` naming a `calc` method, not a link, stays where it explains the arithmetic (`ListCashflowSchedule`'s `CashflowCalculations.remainingNotional`).

### 23.4 What `RELEASES.md` records

The packages that are not exported (`calc`, `math`, `math.algebra`), the jar's `Automatic-Module-Name`, the removal of the `DerivativeStructure` overload of `ZeroRateCurve.discountFactor` from the curve, with its exported replacement through the curve's basis, and what a caller's own `Compounding` must do in its generic methods.

### 23.5 What is not built

`module-info.java`, as D-7 says: hipparchus-core still has no module name (nor had common-core and common-collection until their 1.0.0, #89). As an automatic module, the jar opens and exports every package; the lists are the contract that the test enforces.
