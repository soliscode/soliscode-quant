# Error reference

Every exception the library throws is unchecked. A refused argument throws at once, with a message that most often names the argument; a calculation that cannot finish throws one of the typed exceptions below. On `main`, the pricing engine reports these as typed failures of the measures they stop, and a bond's methods throw them as the cause of a `MeasureException` (see [`MeasureException`](#measureexception)).

## Error index

| Exception | Message (shortened) |
|---|---|
| [`IllegalArgumentException`](#illegalargumentexception) | `<argument>: <why it is refused>` |
| [`NullPointerException`](#nullpointerexception) | `<argument>`, or its position, `[0]` |
| [`IncompleteBuilderException`](#incompletebuilderexception) | `Missing maturity date`, `Missing field MaturityDate`, … |
| [`SolverException`](#solverexception) | `<REASON> solving for the <variable> in [...]` |
| [`MissingFactorException`](#missingfactorexception) | `Missing market factor [...] of type ...` |
| [`YearNotCoveredException`](#yearnotcoveredexception) | `<calendar> covers <first> to <last>, not <year>` |
| [`LatticeCalibrationException`](#latticecalibrationexception) | `Cannot calibrate lattice level ...` |
| [`CurveBootstrapException`](#curvebootstrapexception) | `Could not solve for a zero rate ...` |
| [`MeasureException`](#measureexception) | `<measure>: <why it has no value>` |

---

### `IllegalArgumentException`

**Message**

```text
<argument>: <why it is refused>
```

For example, a trade settled after a bond's last cash flow:

```text
settleDate: <date> is on or after the last cash flow's scheduled date, so no cash flow remains to solve a yield for
```

**Cause:** an argument is outside what the calculation accepts. The message begins with the argument's name. Settlement on or after a bond's last cash flow is the most common: nothing remains to price or to solve a yield for. Others are a value that is not finite, a negative settle delay, or a date outside a day count's range.

**Fix:**
1. Read the argument the message names, and the value it gives.
2. For the message above, settle the trade before the bond's last cash flow.

**See also:** [Troubleshooting](../troubleshooting.md#runtime)

---

### `NullPointerException`

**Message**

```text
maturityDate
```

or, from a method that checks its arguments by position:

```text
[0]
```

**Cause:** an argument that must not be null was null. Most messages are the argument's name. Some give only its position among the arguments, `[0]` for the first (the bonds' `priceFromQuote` and `yieldFromQuote` among them), and a builder's setter may give no message at all. Every package of the library is null-marked: a parameter may be null only where its Javadoc says `@Nullable`.

**Fix:**
1. Give the argument the message names, or the one at the position it gives; for no message, read the stack trace's top frame.

**See also:** [API reference](api.md)

---

### `IncompleteBuilderException`

**Message**

```text
maturityDate is required
```

or, from a bond given a setting that does nothing without another:

```text
couponRate is required: couponFrequency was set, and does nothing without it
```

**Cause:** a builder was asked to build before a required setting was made. It is `com.soliscode.common.core.builder.IncompleteBuilderException`, from `common-core`. On `main`, a custom market's builder throws it without a currency: `currency is required: every market has a currency`.

**Fix:**
1. Set what the message names before `build()`. A bond needs its first settle date, its maturity date, and either its coupon rate or, for a bond with no coupon or with its interest at maturity, its offering yield.
2. For a market, set its currency with `setCurrency`, or start the builder from a named market, whose currency it copies.

**See also:** [Configuration](configuration.md#the-market)

---

### `SolverException`

**Message**

```text
<REASON> solving for the <variable> in [<lower>, <upper>] after <n> evaluations: <what the solve met>
```

For example, for a price that needs a yield above a market's bounds of -10% to 20%:

```text
NO_BRACKET solving for the yield in [-0.1, 0.2] after 2 evaluations: f(-0.1) = <value> and f(0.2) = <value> have the same sign
```

**Cause:** a solve for a yield, a spread or a curve's rate did not converge. A bond's methods and `PricingEngine.analyze` report it as `NOT_CONVERGED`, a `MeasureException` whose cause it is; the curve bootstrap throws it, or a `CurveBootstrapException` with it as the cause where a knot cannot be solved. `getReason()` says why: `NO_BRACKET` (no root between the bounds: the price needs a yield outside them; the bounds are the market's, -50% to 100% in the US markets and -10% to 20% otherwise, as the [F-001 design's table](../../design/features/001-pricing-engine/design.md#124-the-defaults) gives them), `MAX_EVALUATIONS` (the evaluations ran out), or `NOT_FINITE` (the function gave a value that is not finite). The message names the variable, the last bracket and the evaluations used. It is in `com.soliscode.quant.math.solver`.

A swap's par rate that is solved for can also have two values between its bounds, and the same sign at both.

**Fix:**
1. Check the price you quoted: a price far from the bond's value needs a yield outside the market's bounds.
2. If the price is right, set the variable's `SolverConfig` in the pricing context, with wider bounds or more evaluations, and call `PricingEngine.analyze` ([Configuration](configuration.md#the-solver)). For a par rate, narrow the bounds to the rate you mean.

**See also:** [F-001 design, section 12](../../design/features/001-pricing-engine/design.md#12-solvers-r-26-to-r-28a)

---

### `MissingFactorException`

**Message**

```text
Missing market factor [<symbol's key>] of type <type>
```

**Cause:** the calculation needs market data that the `Scenario` does not hold under the symbol it looks in (a bond's methods and `PricingEngine.analyze` report it as `MISSING_DATA`, a `MeasureException` whose cause it is; the curve bootstrap throws it): a discount curve for a z-spread or an OAS, a rate path for a floating coupon, a volatility for an OAS on a lattice (or the lattice itself). The message names the symbol's key and type. Where the factor is there and lacks a date, the message goes on `: it has no value for <date>`: a `ForwardRatePath` never projects a fixing that should have been published before its first projected date.

**Fix:**
1. Add the factor to the scenario under the symbol the message names. A curve goes under the quote's market's discount curve symbol, `market.getDiscountCurveSymbol()`, unless the quote names one of its own.
2. A price from a yield needs no factor, so `Scenario.empty()` does for it.
3. For a date with no value, add the fixing to the path's fixings.

**See also:** [Glossary](../glossary.md)

---

### `YearNotCoveredException`

**Message**

```text
<calendar> covers <first year> to <last year>, not <year>
```

**Cause:** a holiday calendar was asked about a year its rules do not cover. Each calendar's Javadoc states the years it covers and cites the sources of its rules.

**Fix:**
1. Use a calendar that covers the dates, or keep the dates inside its years.

**See also:** [API reference](api.md)

---

### `LatticeCalibrationException`

**Message**

```text
Cannot calibrate lattice level <k> (<level date>) to the curve's discount factor <factor> to <target date>: <reason>
```

**Cause:** the Black-Derman-Toy lattice of an OAS calculation could not be calibrated to the discount curve at one level. The cause, where there is one, is the level's `SolverException`. A curve that is not smooth, or a volatility far from the curve's scale, can give a level no root.

**Fix:**
1. Check the discount curve and the volatility in the scenario for the level's dates.

**See also:** [F-007](../../design/features/007-oas-rate-lattice/requirements.md), the OAS on a rate lattice

---

### `CurveBootstrapException`

**Message**

```text
Could not solve for a zero rate from <lowest> to <highest> that reprices the instrument of the term at <date> at its present value <value>: <the solver's message>
```

or

```text
The bootstrapped curve does not reprice the instrument of the term at <date>: it prices it at <value>, not its present value <value>, beyond the tolerance <tolerance>
```

**Cause:** bootstrapping a curve from bond quotes found no zero rate for a term that reprices its bond, or the curve it built does not reprice one of its inputs. It is in `com.soliscode.quant.model.termstructure`.

**Fix:**
1. Check the input quotes for the term the message names: a quote far from its neighbours can have no solution.

**See also:** [API reference](api.md)

---

### `MeasureException`

**Message**

```text
<measure>: <the message of the exception that stopped it>
```

For example, a z-spread with no discount curve in the scenario: `Z_SPREAD: Missing market factor [<symbol's key>] of type ZeroRateCurve`.

**Cause:** on `main`, an `Analysis` from `PricingEngine.analyze` holds, for each measure, a value or a typed failure. `get` and `getDouble` throw `MeasureException` for a measure that has none, and so do a bond's methods (`priceFromQuote`, `yieldFromQuote` and the others), which call it. `getKind()` says why (`NOT_APPLICABLE`, `MISSING_DATA`, `NOT_CONVERGED`, `CALIBRATION_FAILED` or `INVALID_INPUT`), and its cause is the exception the calculation threw. Not in 0.1.2.

**Fix:**
1. Call `result(measure)` to read the failure without an exception, or fix its cause as this page says for that exception.

**See also:** [F-001 design, section 15](../../design/features/001-pricing-engine/design.md#15-errors-r-31)

---

## See also

- [Troubleshooting and FAQ](../troubleshooting.md)
- [API reference](api.md)
