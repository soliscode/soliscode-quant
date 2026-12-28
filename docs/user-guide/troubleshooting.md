# Troubleshooting and FAQ

## Before you start

1. Check which version you use: the `<version>` of `com.soliscode:quant-analytics` in your POM, or `mvn -B dependency:tree -Dincludes=com.soliscode`.
2. Check that the version is installed: `ls ~/.m2/repository/com/soliscode/quant-analytics/`.
3. Search the [existing issues](https://github.com/soliscode/soliscode-quant/issues?q=is%3Aissue).

## Installation

### Maven cannot find `com.soliscode:quant-analytics:0.1.2`

**Cause:** no release of SolisCode Quant is in a remote repository before 1.0.0, so Maven finds it only in your local repository, where you install it yourself.
**Fix:** install it as [Installation](getting-started/installation.md) says, and use the version you installed.

### Maven cannot find `com.soliscode:soliscode-parent`

**Cause:** the build of SolisCode Quant 0.1.2 needs the SolisCode parent it names, installed first, and the SolisCode libraries it uses need the parent they name, 0.1.8. Neither is on Maven Central. (`main` names the parent 1.1.0, which is: if Maven cannot find that one, it is offline, or your Maven settings send downloads to a mirror without Central's artifacts.)
**Fix:** install the parent at 0.1.8 and at 0.1.14 as step 1 of [Installation](getting-started/installation.md#1-the-soliscode-parent) says, then build again.

### Maven cannot find `com.soliscode:common-core`, `common-collection` or `soliscode-test`

**Cause:** SolisCode Quant 0.1.2 uses these SolisCode libraries at 0.1.3, which is not on Maven Central, and its install runs tests that use soliscode-test.
**Fix:** install each at the version step 2 of [Installation](getting-started/installation.md#2-the-soliscode-libraries-it-depends-on) shows.

### The build fails while you install it

**Cause:** the install runs every test and gate. On a JDK older than 25, or Maven older than 3.9, the build stops at once.
**Fix:** check `java -version` and `mvn -version`. For any other failure, the [parent's troubleshooting page](https://github.com/soliscode/soliscode-parent/blob/v0.1.14/docs/guide/06-troubleshooting.md) explains each gate's message.

## Runtime

### A yield or spread calculation fails with `SolverException`

**Cause:** the solve found no root between its bounds (`NO_BRACKET`), or ran out of evaluations. Most often the quoted price is far from the bond's value, so the yield it needs is outside the market's bounds ([`SolverException`](reference/errors.md#solverexception) gives them). A bond's methods (`priceFromQuote`, `yieldFromQuote` and the others) throw it as the cause of a `MeasureException` ([`MeasureException`](reference/errors.md#measureexception)): read `e.getCause()`.
**Fix:** check the price. If it is right, give the solve wider bounds in the pricing context, for the variable it solves (`setYieldSolverConfig`, `setYieldToWorstSolverConfig`, `setZSpreadSolverConfig` or `setModelSpreadSolverConfig` on `PricingContext.forInstrument(bond, scenario).toBuilder()`), and call `PricingEngine.of(context).analyze(bond, quote, measure)` ([Configuration](reference/configuration.md#the-solver)). See [`SolverException`](reference/errors.md#solverexception).

### A z-spread fails with `MissingFactorException`

**Cause:** a z-spread discounts on a curve, which the scenario must hold under the quote's market's discount curve symbol. `Scenario.empty()` holds none. A bond's methods (`priceFromQuote`, `yieldFromQuote` and the others) throw it as the cause of a `MeasureException` ([`MeasureException`](reference/errors.md#measureexception)): read `e.getCause()`.
**Fix:** build the scenario with the curve, `Scenario.empty().overrideFactor(market.getDiscountCurveSymbol(), curve)`. See [`MissingFactorException`](reference/errors.md#missingfactorexception).

### An OAS fails with `MissingFactorException`

**Cause:** a bond's OAS is solved on a rate lattice where its options' exercise depends on rates, or under a context with `LatticeModel.bdt(LatticeModel.Scope.ALL)` for any bond; a bond with no such option has its z-spread as its OAS, on the curve alone ([F-001](../design/features/001-pricing-engine/requirements.md), D-8). The lattice needs the discount curve and a volatility, under the quote's market's `getDiscountCurveSymbol()` and `getVolatilitySymbol()`, or a lattice built already, under `getDiscountLatticeSymbol()`.
**Fix:** put the curve and the volatility into the scenario under those two symbols, or the lattice under its own.

### A yield calculation fails with `IllegalArgumentException` about the settlement date

**Cause:** the trade settles on or after the bond's last cash flow, so nothing remains to solve a yield for. A bond's methods (`priceFromQuote`, `yieldFromQuote` and the others) throw it as the cause of a `MeasureException` ([`MeasureException`](reference/errors.md#measureexception)): read `e.getCause()`.
**Fix:** use a trade date that settles before the bond's maturity. See [`IllegalArgumentException`](reference/errors.md#illegalargumentexception).

### My price is off by the accrued interest

**Cause:** the price convention. The US markets quote [clean prices](glossary.md), with no [accrued interest](glossary.md); a [present value](glossary.md) includes it.
**Fix:** check the bond's price convention (`getPriceConvention()`), and compare clean with clean. `presentValueFromQuote` gives the value with the accrued interest.

## Frequently asked questions

### Which yield does a callable bond's yield calculation give?

The yield to the redemption its option convention chooses: to maturity, to a call or to a put. A bond's `yieldFromQuote` uses its market's convention; another is set in the pricing context (`PricingContext.Builder.setOptionConvention`) for `PricingEngine.analyze`. The yield to worst, the lowest over the redemptions the options allow, is `yieldToWorstFromQuote`, or the measure `Measures.YIELD_TO_WORST`. [F-006](../design/features/006-market-yield-conventions/requirements.md) is the design of both.

### Why is a calculation's scenario empty in the examples?

A price from a yield, and a yield from a price, need no market data. A scenario holds the data a calculation does need: a discount curve for a z-spread, a rate path for a floating coupon, a volatility for an OAS.

## Still stuck?

[Open an issue](https://github.com/soliscode/soliscode-quant/issues/new). Include the version you use, your Java version and operating system, the code that fails, and the whole error output.

## See also

- [Error reference](reference/errors.md)
- [Installation](getting-started/installation.md)
