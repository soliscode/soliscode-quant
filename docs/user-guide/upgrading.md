# Upgrading

For the full list of changes in each release, see [RELEASES.md](../../RELEASES.md).

## Moving to a new release

1. Install the new release, and the SolisCode parent it builds on, as [Installation](getting-started/installation.md) says.
2. Change the `<version>` of `com.soliscode:quant-analytics` in your POM.
3. Read the section below for each release between yours and the new one, and make the changes it lists.
4. Build, and fix each use of a deprecated class or member that the compiler reports.

## Upgrading to the next release from 0.1.2

**Summary:** the next release adds the pricing engine (`PricingEngine.analyze`), makes a bond a facade over it, and gives every market a currency. Code that calls a bond's `priceFromQuote`, `yieldFromQuote`, `zSpreadFromQuote`, `oasFromQuote` or `presentValueFromQuote` builds unchanged. Code that calls the bond's other calculation methods or the analysis types, sets a bond's option convention, catches a calculation's exceptions, implements `Market`, `BondMarket` or `Instrument` itself, or builds a custom market, needs the changes below. These are on `main`, under `## Unreleased` in [RELEASES.md](../../RELEASES.md).

The next release builds on the SolisCode parent 0.1.19, where 0.1.2 builds on 0.1.14: install the parent 0.1.19 from its tag, `v0.1.19`, as step 1 of [Installation](getting-started/installation.md#1-the-soliscode-parent) says for 0.1.14.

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

#### The bond's calculation methods other than the facade are gone

**What changed:** `Bond` keeps `presentValue`, `presentValueFromQuote`, `priceFromQuote`, `yieldFromQuote`, `yieldToWorstFromQuote` (new), `zSpreadFromQuote`, `oasFromQuote`, `analyze` (new), `accruedInterest` and `notional`. The others, named for a quote type (`priceFromYield`, `yieldFromPrice`, `zSpreadFromPrice`, `oasFromPrice`, `presentValueFromZSpread` and the rest), are gone.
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

**What changed:** `BondAnalysis`, `YieldAnalysis`, `ZSpreadAnalysis` and `OASAnalysis`, the bond's `…AnalysisFrom…` methods and `calc`'s methods that return one are gone; `FixedRateBond`'s and `FloatingRateBond`'s analysis methods are `analyzeFromYield`, `analyzeFromZSpread` and `analyzeFromPrice`.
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

### Changed results

- A bond with no option whose exercise depends on rates, quoted by price, yield or benchmark spread, has its z-spread as its OAS, where it had a lattice OAS ([F-001](../design/features/001-pricing-engine/requirements.md), D-8). A lattice OAS for any bond is `analyze` under a context with `LatticeModel.bdt(LatticeModel.Scope.ALL)`.
- Durations and convexities are normalized, as above.
- A yield or z-spread solved from a price can move within the solver's accuracy.

RELEASES.md gives each.

## Upgrading to 0.1.2 from 0.1.1

**Summary:** 0.1.2 publishes the Javadoc to GitLab Pages ([API reference](reference/api.md)). It changes no API and no result: nothing to do.

## Version support

Before 1.0.0, versions are `0.1.N`, and any release may change the public API. Only the newest release gets fixes: a fault is fixed in the next release, not in an older one.

## See also

- [API reference](reference/api.md#stability-and-versioning)
- [Installation](getting-started/installation.md)
