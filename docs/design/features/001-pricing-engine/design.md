# F-001: The pricing engine, design

How the code will meet [requirements.md](requirements.md). Label `quant::F-001`. Every part is Designed (#34) unless marked Built. The implementation tasks that #34 proposes build it, and each one marks here what it builds. Built (#69): section 12, but for the parts of 12.3 and 12.4 it names as #70's and #71's.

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
  internal[pricing.internal: compiled cash flows, quote conversion, the call]
  calc[calc, not exported]
  instrument[instrument: Bond facade]
  solver[math.solver: SolverConfig, SolverMethod, SolverException]
  instrument --> pricing
  pricing --> model
  pricing --> internal
  model --> internal
  internal --> calc
  internal --> solver
  internal --> math[math, not exported]
  model --> lattice[model.lattice]
  lattice --> math
```

| Package | Exported | Types |
|---------|----------|-------|
| `com.soliscode.quant.pricing` (new) | yes | `PricingEngine`, `PreparedInstrument`, `PricingContext` and its `Builder`, `Priceable`, `PricingTerms` and its `Builder`, `TimeMeasure` (sealed: `CouponPeriods(periodDates)`, or `DiscountBond(periodDates, zeroCouponConvention)`, each with the period dates that bound its final periods, possibly empty; `PricingTerms`' builder refuses one whose period dates are not strictly increasing, or a `DiscountBond` whose convention is not the market convention's, as R-03 says), `CashflowInstrument`, `Measure<T>` (sealed), `Measures`, `YieldKind` (`CONVENTION`, `TO_WORST`), `KeyRateDv01s`, `Analysis`, `MeasureNote`, `MeasureResult<T>` (sealed: `Value<T>`, `Error`), `MeasureErrorKind`, `MeasureException`, `Bumps`, `PricingCache` |
| `com.soliscode.quant.pricing.model` (new) | yes | `ValuationModel`, `ModelValuation`, `ValuationRequest`, `SpreadKind`, `ModelSensitivity`, `ModelLives`, `DiscountingModel`, `LatticeModel`, `CurveShift` (sealed: `Parallel`, `KeyRate`) |
| `com.soliscode.quant.pricing.internal` (new) | no | `CompiledCashflows`, `QuoteToPrice`, `AnalysisRun`, `IdentityKey`, the bounded cache's implementation |
| `com.soliscode.quant.calc` | no (D-1) | The calculations as they are, public in a package that is not exported. `CurveBootstrapCalculations` and `CurveBootstrapException` move to `model.termstructure`, so the bootstrap stays a public choice (F-003 redesigns it). Built (#78): the two are in `model.termstructure`, not `model.curve` as this design first said, since the bootstrap uses bonds, quotes and markets, which `model.curve` is below (architecture.md section 3, knot 6) |
| `com.soliscode.quant.math.solver` | yes | `SolverConfig` (with a method, section 12), `SolverMethod`, `SolverException`. The Newton solver class and the Brent wrapper move to `math` (D-5), which is not exported, so that `model.lattice` and `model.termstructure` (the curve bootstrap, #78) reach them without depending on the engine. Built (#69): these types, and in `math` `NewtonRaphsonWithBisectionSolver`, `BrentRootSolver`, `RootSolvers` (which picks the method) and `DifferentiableFunction`; `math`'s not being exported is #75's |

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

   The compile step's key is every input it reads (R-36): the instrument, the trade and settlement dates, the option convention, the yield basis, and the scenario where the terms say their cash flows depend on it. A yield asked for on another basis compiles its own times.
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
- **The cache.** The calibrated lattice is cached by (curve identity, volatility identity, level dates, rate basis).
- **F-004** adds Hull-White and the corrected BDT as further `ValuationModel`s. Their factories are F-004's to name.

## 7. The measures (R-10 to R-24)

`Measures` holds the constants and the factories with a basis. Each measure is a record implementing the sealed `Measure<T>`. A measure's basis and its `YieldKind` are components of its record, so two measures are equal only with the same kind and basis: `modifiedDuration(TO_WORST, b)` is not `modifiedDuration(CONVENTION, b)`, and `Analysis` looks each up by that equality.

| Measure | T | Definition | From | Needs the model |
|---------|---|------------|------|------------------|
| `PRICE` | Double | the price convention's price | the quote | no |
| `PRESENT_VALUE` | Double | price plus the accrued interest the convention adds | the price | no |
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
- **Floating cash flows** (R-24a). The curve shifts move only the discount curve, so for terms whose cash flows depend on the scenario the curve-bump measures are `NOT_APPLICABLE`, decided before any step (section 15). F-002 designs the projection of floating coupons from the shifted curve.
- **The spread is held** at the value step 5 solved, or at the quote's.
- **Key-rate DV01 and effective DV01.** The DV01s of the key rates sum to `EFFECTIVE_DV01` exactly, to rounding, for any instrument whose value is linear across ±δ. For an option-free bond the second-order terms cancel in the central differences, and the third-order terms leave R-21's bound, (δ³/3)·Σ |CF|·M, with M the largest |g‴| over the bump's interval, g at the zero rate plus the held spread, with settlement on the curve's date and g‴ from the curve basis's closed form. At δ = 1bp, under continuous compounding, the bound is about 3e-7 per 100 for a 30-year 5% bond and 2.3e-8 for a 10-year one; the differences measured in review were about 3e-8 and 7e-10. Codex's reviews found two earlier forms exceeded: a t³ form, which holds only for continuous compounding (7.5e-11 against 1.35e-11 for one payment at a year, annual compounding), and a g‴(0) form, which misses the higher-order terms (a payment at 1.5 years at −99%). The Lagrange bound, with M taken over the whole interval, covers both. A callable's sum differs by more, through the cross terms and the exercise kinks; its test holds the Fabozzi callable to R-21's 1% tolerance for that fixture. With settlement after the curve's date no bound is stated (R-21).

## 9. Bonds with embedded options (R-29)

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

The yield measures exercise the options by the convention at settlement, as F-006 does. That is the market's convention for a yield, and it holds under every model. For terms whose cash flows depend on the scenario, the effective measures and key-rate DV01 are `NOT_APPLICABLE` under every model (R-24a).

## 10. The bond's facade (D-1, R-33)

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

| Today | Becomes |
|-------|---------|
| `presentValueFromPrice`, `presentValueFromYield`, `presentValueFromZSpread`, `presentValueFromOAS` | `presentValueFromQuote` with that quote type |
| `priceFromYield`, `priceFromZSpread`, `priceFromOAS`, `priceFromYieldToWorst` | `priceFromQuote`. The price from a yield to worst: `analyze` with `PRICE` and a `YieldQuote`, under a context whose option convention is `OptionConventions.ONLY_OPTIMAL_CALLS`. That walk is the lowest price over the in-whole calls and maturity, the redemptions of `priceFromYieldToWorst` (`CashflowYieldToWorstCalculations`, ONLY_OPTIMAL_CALLS; checked in review round 1), and section 18's test against today's method shows it |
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
    - Built by #70 (the user's decision on #69): the derivative from the compiled cash flows, with `discountFactorDerivative`, which needs them.
  - For a caller's own `Compounding` without the method, the solve uses `BRENT`, and the result's notes hold `SOLVER_FALLBACK`. Built by #70 and #71, with the evaluation that needs the method and the notes (the user's decision on #69). Today's solves take their derivative from `DerivativeStructure`, which any `Compounding` gives.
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

  The new `pricing` and `pricing.model` are exported. The list is a constant in the exports test, and `architecture.md` section 3 names the packages that are not exported. As an automatic module, the jar still opens every package on the module path. The list is the API contract that the test enforces until `module-info.java` can (D-7).
- **The exports test** (R-35). It walks each exported package's public types by reflection, from the class files on the test class path. It checks every public and protected member's signature, type parameters and supertypes included, and fails on a type from `org.hipparchus` or from a package of this module that is not exported. It lists every offender, not only the first. A second test fails when a main package exists that is in neither the exported list nor the not-exported list, so a new package must be placed.
- **What the test finds today, and the fix.**
  - `ZeroRateCurve.discountFactor(…, DerivativeStructure …)` moves to `math` as a static helper (D-5).
  - Javadoc in exported packages that links to `calc` or `math.algebra` (`rate.Compounding`, `CashflowSchedule`, `ZeroRateCurve`) is rewritten to name the engine's types.
  - Any other offender the test finds is the implementing task's to fix the same way, or to put to the user if fixing it would remove a choice.
- **`module-info.java`** follows, as its own task, once common-core, common-collection and Hipparchus declare module names. soliscode-common's names are a task there, filed on the user's word.

## 14. Performance (R-36 to R-41)

- **`CompiledCashflows`** (internal, immutable) holds:
  - `double[] times`, `double[] amounts`, `double[] notionals`;
  - per redemption stream, its offsets into those arrays;
  - the final-period bases as indices into a small array of `Compounding`s.

  Its key is every input of the compile step (section 5): the instrument's identity, the trade and settlement dates, the option convention, the yield basis, and, where the terms' cash flows depend on the scenario, the scenario's identity.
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


## 15. Errors (R-31)

The run catches exactly these, from the step where they arise, and turns each into an `Error` for every measure that needs that step:

| Thrown | `MeasureErrorKind` |
|--------|--------------------|
| `MissingFactorException` | `MISSING_DATA` |
| `SolverException`, from any solve (R-28a), `SimpleFractionCompounding.impliedRate`'s included, which throws it in place of Hipparchus's exception | `NOT_CONVERGED` |
| `LatticeCalibrationException` | `CALIBRATION_FAILED` |
| `IllegalArgumentException` from a calculation of `calc` or a model (F-007 R-11 and R-13a, #54, F-006's refusals) | `INVALID_INPUT` |

`NOT_APPLICABLE` is decided before any step, from the terms and the model:
- a yield measure for terms with no yield basis;
- the OAS family under a model that cannot value the instrument's rate-dependent options (section 9);
- vega under a model with no volatility;
- the curve-bump measures for terms whose cash flows depend on the scenario (R-24a).

A refusal at the entry point (section 4) is thrown, not reported. Any other exception propagates: it is a fault.

`MeasureException` is unchecked, has a `serialVersionUID`, and carries the measure and the `Error`.

## 16. Results and public API that change (RELEASES.md)

The breaks, which each implementing task records in `RELEASES.md` as it makes them:
- **The methods that go.** `Bond`'s calculation methods other than R-33's, and the analysis types `BondAnalysis`, `YieldAnalysis`, `ZSpreadAnalysis` and `OASAnalysis` (section 11).
- **Packages no longer exported:** `calc` (D-1), and `math` and `math.algebra` with the Newton solver class (D-5). `CurveBootstrapCalculations` and `CurveBootstrapException` move to `model.termstructure` (#78).
- **The option convention** goes from the bond: `withOptionConvention`, the builders' `setOptionConvention`, and `hasRateDependentOptions()` without its argument (R-07).
- **Currency.** `Market.getCurrency()`, a `java.util.Currency`, is added, and a custom market's builder refuses to build without a currency (D-6). The predefined markets: USD for the four US bond markets. The default markets, `DEFAULT_MARKET` and `DEFAULT_BOND_MARKET`, also take USD, the one currency #23 allowed.
- **Durations are normalized.** A duration is now −(1/PV)·dPV/dx where it was dPV/dx, and a convexity (1/PV)·d²PV/dx² where it was d²PV/dx² (R-17, R-18).
- **The solver's failures** are `SolverException`, not Hipparchus's exceptions (R-28). Its stop also needs the residual within the function accuracy, so a result can move by up to the old accuracy. Built (#69).
- **An OAS on a lattice** solves with `BRENT` by default, so its value moves within the solver's accuracy. Built (#69).
- **The facade's exceptions.** A scalar facade method throws `MeasureException`, with the original exception as its cause, where today it throws `MissingFactorException`, `IllegalArgumentException`, `LatticeCalibrationException` or Hipparchus's exceptions. A caller that catches those types catches `MeasureException` and reads its `Error`'s kind.
- **The model the facade uses** is the context's, by default BDT as today.
- **The OAS of a bond with no rate-dependent option**, quoted by price, yield or benchmark spread (`SpreadQuote`), is its z-spread (D-8), where today it is a lattice OAS. From a `ZSpreadQuote` it is the quoted spread, unchanged. A lattice OAS for any bond is `LatticeModel.bdt(Scope.ALL)`.
- **`Market.getCurrency()`** is a new abstract method of the open interfaces `Market` and `BondMarket`, so a caller's own implementation of either must add it (D-6).
- **`Compounding.discountFactorDerivative`** is a new default method of the open interface `rate.Compounding`. A caller's own `Compounding` keeps working without it, falling back to `BRENT` (section 12.3). Built (#69): the method; the `BRENT` fallback is #70's and #71's, and until then a caller's `Compounding` is solved through `DerivativeStructure`, as before.
- **`LatticeCalibrationException`'s cause** is a `SolverException` where it was Hipparchus's exception (R-28a). So is the exception of the curve bootstrap and of `SimpleFractionCompounding.impliedRate`. Built (#69).
- **`FixedRateBond` and `FloatingRateBond`**: their methods returning an analysis type become `analyzeFrom…` methods (D-10, section 11).
- **The jar** declares `Automatic-Module-Name: com.soliscode.quant` (D-7).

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
- **The solver** (R-27, R-28, R-28a). Built (#69), but the yield to worst's risk measures, whose measures #71 builds; the Brent cases are `BrentRootSolverTest` and `ConvergenceTest`, the 30-year bullet `SolverDefaultsTest`, and the Fabozzi callable's OAS `OptionPathBondTest`, under `DEFAULT_OAS_SOLVER_CONFIG`:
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
- **Exports** (R-35): section 13's test.
- **A caller's instrument and raw cash flows** (R-03, R-04). A test-only `Priceable`, and a `CashflowInstrument` built from a bond's schedule, each give the bond's measures exactly. The bonds tested are a coupon bond and a zero; the zero's `CashflowInstrument` takes a `DiscountBond` time measure with the zero's period dates. Each of R-03's refusals of a `TimeMeasure` is tested.
- **Floating cash flows** (R-24a). A floating-rate bond's curve-bump measures are `NOT_APPLICABLE`, and its other measures have values.
- **Zero volatility** (R-08). Under `LatticeModel.bdt(Scope.ALL)` at zero volatility, an option-free bond and a European callable match `DiscountingModel` within 1e-10 per 100.
- **Allocation** (R-38): section 14's test.

No test holds market data copied from a vendor (the user's decision, #29).
