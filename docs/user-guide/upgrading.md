# Upgrading

For the full list of changes in each release, see [RELEASES.md](../../RELEASES.md).

## Moving to a new release

1. Install the new release as [Installation](getting-started/installation.md) says.
2. Change the `<version>` of `com.soliscode:quant-analytics` in your POM.
3. Read the section below for each release between yours and the new one, and make the changes it lists.
4. Build, and fix each use of a deprecated class or member that the compiler reports.

## Upgrading to the next release from 0.1.2

**Summary:** the next release adds the pricing engine (`PricingEngine.analyze`), makes a bond a facade over it, replaces the bond classes with one, `Bond`, and gives every market a currency. Code that builds or names a bond class needs its new name; the calls to a bond's `priceFromQuote`, `yieldFromQuote`, `zSpreadFromQuote`, `oasFromQuote` and `presentValueFromQuote` stay as they are. Code that calls the bond's other calculation methods or the analysis types, sets a bond's option convention, catches a calculation's exceptions, implements `Market`, `BondMarket`, `Instrument` or `Compounding` itself, builds a custom market, calls `calc`, `math` or `math.algebra` (`BondCalculations`' default solver configurations among them) or `ZeroRateCurve.discountFactor` with a `DerivativeStructure`, or names the jar's module on the module path, needs the changes below. These are on `main`, under `## Unreleased` in [RELEASES.md](../../RELEASES.md).

The next release is `0.2.0`, an alpha like every release before 1.0. It builds on the SolisCode parent 1.1.0, and brings soliscode-common 1.0.0 where 0.1.2 brought 0.1.3. Maven downloads both from Maven Central, so you no longer install them yourself. If your own code calls soliscode-common, read [its upgrading page](https://github.com/soliscode/soliscode-common/blob/v1.0.0/docs/user-guide/upgrading.md): its 1.0.0 removes the forms of `Preconditions` that take no argument name, among other changes.

### Breaking changes

#### Every market has a currency

**What changed:** `Market.getCurrency()` is a new abstract method of `Market` and `BondMarket`. The predefined markets give `USD`. `BondMarket.Builder` and `CustomBondMarket.Builder` refuse to build without a currency (`IncompleteBuilderException`), unless the builder was made from a market, whose currency it copies. `CustomBondMarket`'s three public constructors take the currency as a new last parameter, and its `equals` compares the currency.
**Why:** every result of the pricing engine carries its instrument's currency ([F-001](../design/features/001-pricing-engine/requirements.md), D-6).
**What you do:**

```diff
- BondMarket market = BondMarket.builder().setName("mine").build();
+ BondMarket market = BondMarket.builder().setName("mine").setCurrency(Currency.getInstance("USD")).build();
```

A class of your own that implements `Market` or `BondMarket` adds `getCurrency()`.

#### `Instrument` extends `Priceable`

**What changed:** `Instrument` extends the pricing engine's `Priceable`, so it has a new abstract method, `getPricingTerms()`. Every bond of the library has it already.
**Why:** so that the pricing engine prices every instrument, a caller's own among them (F-001, R-03; the user's decision on #71).
**What you do:** a class of your own that implements `Instrument` without extending one of the library's bonds implements `getPricingTerms()`, built with `PricingTerms.builder(cashflows, marketConvention, priceConvention)`.

#### One bond class, `Bond`, replaces the bond classes

**What changed:** `Bond` was an interface, and is now a final class. `FixedCouponBond`, `ZeroCouponBond`, `InterestAtMaturityBond`, `MunicipalNote`, `MunicipalZeroCouponBond`, their base classes and interfaces, and the specifications (`BondSpecs`, `BondSpec`, `FixedCouponBondSpec` and the rest) are gone, with the packages `instrument.spec` and `instrument.us` and those below them. A bond built the new way has the same figures.
**Why:** a bond is described by its parts, so a new kind of bond needs no new class ([F-002](../design/features/002-instrument-composition/requirements.md); the user's decision, D-1).
**What you do:** build each bond with `Bond.builder()`, or from a type:

| Before | Now |
|---|---|
| `FixedCouponBond.builder()…setAnnualRate(0.05)` | `Bond.builder()…setAnnualRate(0.05)`, or `setCouponRate(0.05)` |
| `ZeroCouponBond.newBuilder()…setOfferingYield(0.04)` | `Bond.builder()…setOfferingYield(0.04)`, with no coupon rate |
| `InterestAtMaturityBond.newBuilder()…setAnnualRate(0.03)` | `Bond.builder()…setInterestAtMaturity(0.03)` |
| its `setAccrualRateBasis`, `setDayCount`, `setAccrualFrequency`, `setCompounding` | `setMaturityInterestBasis`, `setMaturityInterestDayCount`, `setMaturityInterestFrequency`, `setMaturityInterestCompounding`, and the getters' names likewise |
| `MunicipalNote.builder()…setAnnualRate(0.03)` | `Bond.builder(BondTypes.US_MUNICIPAL_NOTE)…setInterestAtMaturity(0.03)` |
| `MunicipalZeroCouponBond.builder()` | `Bond.builder(BondTypes.US_MUNICIPAL_ZERO)` |
| `BondSpecs`' specs, and `setSpec` | `BondTypes`, and `Bond.builder(type)`. A specification of your own is a `BondType` of your own, from `BondType.builder(id, market)` |
| `FixedCouponBond.builder(bond)`, `InterestAtMaturityBond.newBuilder(bond)` | `bond.toBuilder()` |
| `bond.getCouponRate()`, `getDateAdjustment()`, `getRollConvention()` and the like | `bond.getTerms()`, and the coupon and schedule of its leg |
| `builder.getOptions().clear()` | `builder.setOptions(List.of())`: `getOptions()` is a copy |

```diff
- FixedCouponBond bond = FixedCouponBond.builder()
+ Bond bond = Bond.builder()
          .setMarket(Markets.US_TREASURY_BOND_MARKET)
```

- A builder refuses settings that would do nothing: a coupon rate beside interest at maturity, or a coupon frequency with no coupon rate.
- `setMarket` replaces the conventions set before it, on a municipal note's builder too, where it did nothing. Set the market first.
- `Bond` cannot be extended. A coupon or a principal of your own goes in its leg (`CouponTerms`, `PrincipalTerms`). An instrument of your own implements `Instrument<BondMarket>`, which needs no `analyze` or `cashflows` of its own.
- The types of `model.termstructure` take and give `Instrument<BondMarket>` where they did `Bond`.
- A call that passes `null` for a scenario no longer compiles where a rate path fits too. Pass `Scenario.empty()`, or call the form without a scenario.

#### Two public enums have new constants

**What changed:** `ValueMeasure.ValueKind` gains `DISCOUNT_MARGIN` and `PAR_RATE`, and `MeasureNote` gains `INTRINSIC_LIMITS` and `PROJECTED_COUPONS`. A result of a schedule with a `FloatingCoupon` that has a cap or a floor carries `INTRINSIC_LIMITS`, and its value is as it was.
**Why:** floating-rate notes are quoted on a discount margin, a swap has a par rate, and a value that took a cap or a floor at its projected amount says so ([F-002](../design/features/002-instrument-composition/requirements.md), R-33 and R-54).
**What you do:** add the constants, or a `default`, to an exhaustive `switch` over either. A test that a result has no notes allows for the new ones.

#### The bond's calculation methods other than the facade are gone

**What changed:** `Bond` keeps `presentValue`, `presentValueFromQuote`, `priceFromQuote`, `yieldFromQuote`, `yieldToWorstFromQuote` (new), `zSpreadFromQuote`, `oasFromQuote`, `analyze` (new), `accruedInterest` and `notional`. The others, which took a quote and were named for its type (`priceFromYield`, `yieldFromPrice`, `zSpreadFromPrice`, `oasFromPrice`, `presentValueFromZSpread` and the rest), are gone.
**Why:** one entry point, the pricing engine, prices every instrument ([F-001](../design/features/001-pricing-engine/requirements.md), R-33).
**What you do:** call the method for the variable you want, with the quote you have:

```diff
- double price = bond.priceFromYield(yieldQuote, scenario);
- double yield = bond.yieldFromPrice(priceQuote, scenario);
- double worst = bond.yieldToWorstFromPrice(priceQuote, scenario);
+ double price = bond.priceFromQuote(yieldQuote, scenario);
+ double yield = bond.yieldFromQuote(priceQuote, scenario);
+ double worst = bond.yieldToWorstFromQuote(priceQuote, scenario);
```

The price from a yield to worst (`priceFromYieldToWorst`) is the measure `Measures.PRICE_TO_WORST` from the yield quote: `bond.analyze(yieldQuote, Set.of(Measures.PRICE_TO_WORST), scenario).getDouble(Measures.PRICE_TO_WORST)`.

#### The analysis types are gone

**What changed:** `BondAnalysis`, `YieldAnalysis`, `ZSpreadAnalysis` and `OASAnalysis`, the bond's `…AnalysisFrom…` methods and `calc`'s methods that return one are gone; the analysis methods of `FixedRateBond` and `FloatingRateBond`, now `Bond`'s, are `analyzeFromYield`, `analyzeFromZSpread` and `analyzeFromPrice`.
**Why:** each value has one meaning, as a measure ([F-001](../design/features/001-pricing-engine/design.md), section 11).
**What you do:** ask for the measures. A duration and a convexity are normalized, −(1/PV)·dPV/dx and (1/PV)·d²PV/dx², where `getDuration()` and `getConvexity()` gave the raw derivatives: the raw ones are −PV × duration and PV × convexity.

```diff
- YieldAnalysis analysis = bond.yieldAnalysisFromPrice(priceQuote, scenario);
- double duration = analysis.getDuration();
- LocalDate redemption = analysis.getPriceToDate();
+ Analysis analysis = bond.analyze(priceQuote,
+         Set.of(Measures.PRESENT_VALUE, Measures.MODIFIED_DURATION, Measures.REDEMPTION_DATE), scenario);
+ double duration = -analysis.getDouble(Measures.PRESENT_VALUE) * analysis.getDouble(Measures.MODIFIED_DURATION);
+ LocalDate redemption = analysis.get(Measures.REDEMPTION_DATE);
```

#### The option convention is the pricing context's

**What changed:** `Bond.withOptionConvention`, the builders' `setOptionConvention`, and the convention parameter of `FixedCouponBond`'s, `ZeroCouponBond`'s and `MunicipalZeroCouponBond`'s constructors are gone. `getOptionConvention()` is the bond's market's default; `hasRateDependentOptions()` takes the convention.
**Why:** which options are exercised is a choice of the analysis, not a term of the bond ([F-001](../design/features/001-pricing-engine/requirements.md), R-07).
**What you do:** set the convention in the context and call the engine:

```diff
- double price = bond.withOptionConvention(OptionConventions.FIRST_CALL).priceFromQuote(yieldQuote, scenario);
+ PricingContext context = PricingContext.forInstrument(bond, scenario).toBuilder()
+         .setOptionConvention(OptionConventions.FIRST_CALL).build();
+ double price = PricingEngine.of(context).analyze(bond, yieldQuote, Measures.PRICE).getDouble(Measures.PRICE);
```

A curve bootstrapped from bonds that carried their own conventions takes a function from each bond to its context: `CurveBootstrapCalculations.bootstrapZeroRateCurve(termStructure, bond -> context)`.

#### The solver and basis overloads are the context's and the measures'

**What changed:** the bond's overloads taking a `SolverConfig` or an `InterestRateBasis` are gone.
**What you do:** set the solver in the context, and ask for the measure on the basis:

```diff
- double yield = bond.yieldFromPrice(priceQuote, scenario, solverConfig);
- double annual = bond.yieldFromPrice(priceQuote, annualBasis, scenario);
+ PricingContext context = PricingContext.forInstrument(bond, scenario).toBuilder()
+         .setYieldSolverConfig(solverConfig).build();
+ double yield = PricingEngine.of(context).analyze(bond, priceQuote, Measures.YIELD).getDouble(Measures.YIELD);
+ double annual = bond.analyze(priceQuote, Set.of(Measures.yield(annualBasis)), scenario)
+         .getDouble(Measures.yield(annualBasis));
```

#### A calculation's failure is a `MeasureException`

**What changed:** a facade method throws `MeasureException` where it threw `MissingFactorException`, `SolverException`, `LatticeCalibrationException` or `IllegalArgumentException`; the original is its cause.
**What you do:**

```diff
- } catch (MissingFactorException e) {
+ } catch (MeasureException e) {
+     if (e.getCause() instanceof MissingFactorException missing) {
```

or read `e.getError().kind()` (`MISSING_DATA`, `NOT_CONVERGED`, `CALIBRATION_FAILED`, `INVALID_INPUT`, `NOT_APPLICABLE`).

#### `MarketConvention.DiscountTo` has a new constant

**What changed:** `DiscountTo` gains `SCHEDULED_EXCEPT_REDEMPTION`.

**What you do:** a `switch` expression over `DiscountTo` with no `default` gains a case for it. Better, call `discountTo.dateFor(cashflows)`, which gives the date for every constant.

#### `calc`, `math` and `math.algebra` are not public API

**What changed:** the packages `calc`, `math` and `math.algebra` leave the supported API: their public classes are the engine's internals, and may change in any release. The Java module system does not enforce this yet: as an automatic module the jar still exports and opens every package, so code on the module path can still compile against them, until `module-info.java` comes (F-001 D-7). The jar declares the module name `com.soliscode.quant` (`Automatic-Module-Name`). `ZeroRateCurve.discountFactor(LocalDate, LocalDate, DerivativeStructure)` is gone from the curve; its `double` overloads stay. `Compounding`'s generic methods stay, but `Algebras`, with which the library's compoundings implement them, is no longer API.
**Why:** the library's API is the pricing engine and the types it takes, with no Hipparchus type in it ([F-001](../design/features/001-pricing-engine/requirements.md), D-1, D-5, D-7, R-34, R-35).
**What you do:** call the engine, or a bond's facade, where you called `calc`'s methods; pass your own `SolverConfig`, or none for the default, where you named `BondCalculations`' default configurations. On the module path, `requires com.soliscode.quant;`. For the curve's discount factor with its derivatives, use the curve's basis, as its overload did: `curve.getBasis().discountFactor(spread.add(curve.getAtDate(future)), curve.getBaseDate(), future)`, times `curve.getBasis().compoundFactor(spread.add(curve.getAtDate(settle)), curve.getBaseDate(), settle)` where settlement is not the curve's base date. A `Compounding` of your own implements its generic `compoundFactor` for a `DerivativeStructure`, which the engine's durations and convexities pass, with Hipparchus's arithmetic or by delegating to one of the library's compoundings.

Each argument of a `calc` method has its place in the engine. The cash flows, their market, yield basis, price convention and options go into a `CashflowInstrument`; the trade date, settlement date, yield and basis into the quote; the scenario and the option convention into the context:

```diff
- double price = CashflowYieldCalculations.priceFromYield(cashflows, tradeDate, settleDate, yield, basis,
-         options, optionConvention, priceConvention, scenario);
+ CashflowInstrument instrument = CashflowInstrument.builder(cashflows, market, basis, priceConvention)
+         .setOptions(options).setDiscountTo(Cashflow::getDate).build();
+ YieldQuote yieldQuote = YieldQuote.builder(instrument).setTradeDate(tradeDate).setSettleDate(settleDate)
+         .setYield(yield).setBasis(basis).build();
+ PricingContext context = PricingContext.builder(scenario).setOptionConvention(optionConvention).build();
+ double price = PricingEngine.of(context).analyze(instrument, yieldQuote, Measures.PRICE).getDouble(Measures.PRICE);
```

That overload discounted each payment to its paid date, `Cashflow::getDate`, so the instrument says so; left unset, it takes the market's discount date, which is the scheduled date for the US markets. That overload also used the yield basis in the final period, where the engine uses the basis's final-period basis if it has one: pass `basis.withoutFinalPeriodBasis()` to keep the old result. Where `calc` took a discount-to function, `CashflowInstrument.Builder.setDiscountTo` takes it; a zero-coupon bond's time measure is `setTimeMeasure(TimeMeasure.DiscountBond…)`. A bond already has its terms: call its facade, or `analyze` with the bond in place of the instrument.

### Refused arguments

- The exception for a null, negative or empty argument names it: `basis must not be null`, `maxEvals must be 0 or more: -1`. Code that matches a message needs the new one; the exceptions' types are as they were.
- The price of a call or a put option, and the amount of a partial call, are refused with `IllegalArgumentException` when they are negative or NaN, by the constructors and the builders. They are sizes, for a bond of negative notional too: give 101, not -101.
- The amounts given to `PartialExercisePortion.PROPORTIONAL` are refused with `IllegalArgumentException` when they are NaN, which was let through.

### Changed results

- `CashflowCursor.subList` gives no cash flow for a period that ends on the first one's date, or for an empty schedule. It could give cash flows outside the period, or throw.
- A bond with no option whose exercise depends on rates, quoted by price, yield or benchmark spread, has its z-spread as its OAS, where it had a lattice OAS ([F-001](../design/features/001-pricing-engine/requirements.md), D-8). A lattice OAS for any bond is `analyze` under a context with `LatticeModel.bdt(LatticeModel.Scope.ALL)`.
- Durations and convexities are normalized, as above.
- A yield or z-spread solved from a price can move within the solver's accuracy.

RELEASES.md gives each.

## Upgrading to 0.1.2 from 0.1.1

**Summary:** 0.1.2 published its Javadoc, to GitLab Pages, which is no longer updated ([API reference](reference/api.md)). It changes no API and no result: nothing to do.

## Version support

SolisCode Quant is an alpha. Before 1.0.0, versions are `0.2.N` (`0.1.N` until 0.1.2), and any release may change the public API. Only the newest release gets fixes: a fault is fixed in the next release, not in an older one.

## See also

- [API reference](reference/api.md#stability-and-versioning)
- [Installation](getting-started/installation.md)
