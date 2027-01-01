# Configuration reference

## Configuration sources

SolisCode Quant reads no configuration file, no system property and no environment variable. Every setting is made in code, through a builder or a constructor:

1. The instrument's own builder, such as a bond's yield basis or price convention.
2. The market the instrument is built in, `BondMarket`, which gives each setting the instrument's builder leaves unset.
3. For a calculation, the `SolverConfig` it is given, and on `main` the pricing context's settings.
4. The defaults below.

A setting that is a method links to its Javadoc rather than repeating it.

## Settings

### The market

Build a market of your own with [`BondMarket.Builder`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/market/BondMarket.Builder.html), or start from a named one, `new BondMarket.Builder(Markets.US_TREASURY_BOND_MARKET)`, which copies every setting of it. The named markets are in [`Markets`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/market/catalog/Markets.html), and each US market's conventions are in its class's Javadoc.

| Setting | Type | Default in a new builder | Description |
|---|---|---|---|
| `setName` | `String` | a generated name | The market's name |
| `setCurrency` | `Currency` | none: required on `main` | The currency of the market's instruments. Not in 0.1.2 |
| `setDefaultCalendar` | `Calendar` | `Calendars.NONE` | The holiday calendar settlement is counted on |
| `setDefaultPaymentCalendar` | `Calendar` | the default calendar | The calendar payments are made on |
| `setDefaultSettlementDateOffset` | `int` | `0` | The business days from trade to settlement |
| `setSettlementChange` | `LocalDate`, `int` | none | A new number of business days, for trades from a date. Setting `setDefaultSettlementDateOffset` drops a change copied from another market. Not in 0.1.2 |
| `setSettlementRounding` | `SettlementRounding` | none | How the market rounds the price, the accrued interest and the settlement amount. No calculation reads it. Not in 0.1.2 |
| `setDefaultYieldBasis` | `InterestRateBasis` | the coupon basis, else `InterestRateBases.DEFAULT` | The basis a yield is quoted on |
| `setDefaultCouponRateBasis` | `InterestRateBasis` | the yield basis, else `InterestRateBases.DEFAULT` | The basis coupons accrue on |
| `setBasis` | `InterestRateBasis` | | Sets the yield and the coupon basis together |
| `setDefaultCallNoticeDays` | `int` | `0` | The days' notice a call needs |
| `setDefaultDateAdjustment` | `DateAdjustment` | `DateAdjustments.NONE` | How a payment date on a holiday moves |
| `setDefaultRollConvention` | `RollConvention` | `RollConventions.DEFAULT` | How a schedule rolls at the end of a month |
| `setDefaultPriceConvention` | `PriceConvention` | `CLEAN_PRICE` | Whether a price includes accrued interest (`DIRTY_PRICE`) or not |
| `setDefaultOptionConvention` | `OptionConvention` | `OptionConventions.FIRST_CALL` | Which embedded options a calculation exercises |
| `setMarketConvention` | `MarketConvention` | `MarketConvention.DEFAULT` | The yield calculation's rules: the date each cash flow is discounted to, when the final period starts and the basis it is on, the zero-coupon convention, the solver settings |

[`MarketConvention`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/market/MarketConvention.html) has a builder of its own, and its Javadoc states each rule with its source. [F-006](../../design/features/006-market-yield-conventions/requirements.md) is the design of the conventions.

### A bond

A bond's builder, `Bond.builder()`, takes its market with `setMarket`, and each of its other settings falls back to the market's. `setMarket` also replaces the conventions set before it, so set the market first. `Bond.builder(BondType)` starts from a named type of bond, such as `BondTypes.US_TREASURY`, which gives the market and what a market does not hold. The settings are in the Javadoc of [`Bond.Builder`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/instrument/Bond.Builder.html) and of [`BondSettings`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/terms/BondSettings.html), whose setters it has:
- the dates, the notional, the offering price and yield, and the price convention;
- the coupon rate, or `setInterestAtMaturity` for a bond that pays its interest at maturity, or neither for one with no coupon;
- the basis of the coupon and of the yield, whole or by day count, frequency and compounding;
- the date adjustment, the roll convention, the first and last regular dates, the ex-coupon rule, and the holiday, payment and settlement calendars;
- how the principal is repaid (`setPrincipal`), how the payments follow a price index (`setIndexation`), the options, and the quotation.

A bond with coupons that change is given its leg whole, with `setLeg` ([`Leg`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/terms/Leg.html)). The option convention is not the bond's: it is its market's by default, and the pricing context's where one sets it ([F-001](../../design/features/001-pricing-engine/requirements.md), R-07; [The pricing context](#the-pricing-context)).

### A floating-rate note

A note that follows an index is given its leg with a [`FloatingCouponTerms`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/terms/FloatingCouponTerms.html), and `Quotations.discountMargin()` as its quotation where it trades on one:

| Part | What it sets |
|---|---|
| `IndexedRate` | The index's symbol, the multiplier, the spread, and a cap and a floor with their `LimitLevel`: on each day's index, on each day's rate, on the period's rate or on the coupon |
| `TermRateObservation` | A rate set once for a period, a number of business days before its start or its end |
| `OvernightObservation` | A rate for each day, compounded or averaged, with a lookback, an observation shift and a lockout, each a number of business days. A "five-day lookback with an observation shift" is a shift of 5 and a lookback of 0. Its Javadoc says how to convert terms that count a lockout another way |
| `ResetAverageObservation` | The average of a rate that resets through the period |

The scenario holds the index's path under the index's symbol. [`ForwardRatePath`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/model/ForwardRatePath.html) gives the fixings published and projects the rest from a curve: the constructor for a term rate, `overnight` for SOFR and the like, and `stepped` for a rate that holds between auctions. A shift of the discount curve moves its projections, so the effective duration and the key-rate DV01s have values. On a path that does not move, such as `ConstantRatePath`, they are `NOT_APPLICABLE`.

### A perpetual or fixed-to-float bond

A leg has a list of `CouponSegment`s, each with its start, its coupon and its schedule, so a bond that pays a fixed rate twice a year can float four times a year from its reset date. Where the segments differ in frequency, day count or grid, and the market measures a yield in coupon periods, give the bond a yield basis: `build()` refuses it without one, unless it is quoted on a discount margin.

A bond with no maturity is given its leg with `setMaturity(Maturity.perpetual())`:

- Its coupons are made to 1 January 2190, or later where its terms change late, and the last years are then repeated without end. [`PerpetualTail`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/pricing/PerpetualTail.html) states the error of that. There is none for a level coupon on a yield in coupon periods.
- Past the last year of its schedule's calendar, only weekends count. [`WeekendsBeyondCoverage`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/time/calendar/WeekendsBeyondCoverage.html) does the same for a calendar that you give a floating coupon's observation or a day count.
- The last segment's period is in months, and its yield basis compounds, with periodic or continuous compounding. A simple yield is refused, since the payments then have no finite value.
- A coupon of your own says from when it repeats, with `CouponTerms.repeatsFrom()`.
- A call that can be exercised at any time needs an expiration date.

Its yield to worst is the lower of its calls' and its yield for ever. `REDEMPTION_DATE`, `REDEMPTION_PRICE` and the lives are `NOT_APPLICABLE` where no call redeems it, and `Bond.isPerpetual()` says whether `getMaturityDate()` has an answer. A model that values it on a rate lattice gives it no value.

### An amortizing or sinking-fund bond

A bond is repaid in full at its maturity unless `setPrincipal` says otherwise. Each coupon is on the notional outstanding.

| Principal | What it repays |
|---|---|
| [`ScheduledPrincipal`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/terms/ScheduledPrincipal.html) | An amount on each date given, at a price per 100 of it, which together are the notional |
| `EqualInstalments` | The same amount on every coupon date from the first one given |
| `LevelPayments` | What makes each coupon and its repayment add up to one level payment, for a fixed coupon of one rate |
| [`SinkingFund`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/terms/SinkingFund.html) | The mandatory payments, and at the maturity what they leave, at par |

Its price is for the original notional by default: with 60 of 100 left, a bond at par is at 60. `Quotations.OUTSTANDING` quotes it for what is outstanding instead, so that it is at 100, and `Quotations.toStatedMaturity()` does so with the yield of a sinking fund whose payments are ignored. The present value, the accrued interest and the `DV01` are in money in each.

The issuer's rights in a sinking fund are options of the bond, on dates given by a Bermudan style:

- `addDeliveryOption()`: to meet a scheduled payment by delivering bonds, which costs the issuer the lower of the payment and the market value. Only a model of rates gives it a value.
- `addSinkingOption()`: to redeem more, a fraction of what the scheduled payment leaves.

The US markets' default option conventions give neither a value. The default bond market's, `ALL_OPTIMAL`, values delivery, and considers an extra payment but redeems none of the holder's bonds by it, as for a partial call. With either option considered, the OAS and its measures need a model of rates. A convention of your own takes both and full calls, and leaves the others out:

```java
OptionConvention convention = OptionConvention.builder()
        .setDefaultStrategy(ExerciseStrategy.NEVER)
        .setStrategy(EmbeddedFullCallOption.class, ExerciseStrategy.OPTIMAL)
        .setStrategy(EmbeddedDeliveryOption.class, ExerciseStrategy.OPTIMAL)
        .setStrategy(EmbeddedSinkingOption.class, ExerciseStrategy.OPTIMAL_PROPORTIONAL)
        .build();
```

### An index-linked bond

`setIndexation` makes each payment follow a price index: the payment in real terms, times the index ratio of its scheduled date. A US TIPS:

```java
Symbol<IndexPath> cpi = Symbol.of("US CPI-U NSA", IndexPath.class);
Rounding fivePlaces = new Rounding(OptionalInt.of(6), OptionalInt.of(5), RoundingMode.HALF_UP);

Bond tips = Bond.builder(BondTypes.US_TREASURY)
        .setFirstSettleDate(LocalDate.of(2025, 1, 15))
        .setMaturityDate(LocalDate.of(2035, 1, 15))
        .setAnnualRate(0.02125)
        .setIndexation(IndexationTerms.builder()
                .setIndex(cpi)
                .setReference(new InterpolatedReference(3, 1, MonthLength.ACTUAL))
                .setBase(new IndexBase.ReferenceDate(LocalDate.of(2025, 1, 15)))
                .setRounding(new IndexRounding(fivePlaces, fivePlaces))
                .setFloor(DeflationFloor.PRINCIPAL)
                .setUplift(UpliftPayment.AT_REDEMPTION)
                .build())
        .setQuotation(Quotations.real(NominalSwitch.NONE))
        .build();
```

[`IndexationTerms`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/terms/IndexationTerms.html) says which level of the index applies to a day, with an `IndexReference`:

| Reference | Level | Used by |
|---|---|---|
| `InterpolatedReference` | Between two months, by days | US TIPS, UK gilts with a lag of 3 months, Germany, Italy, Japan, Sweden |
| `MonthReference` | One month's | UK gilts with a lag of 8 months |
| `GeometricReference` | Between two months, by a power | Brazil |
| `QuarterlyAverageReference` | Australia's K, from a quarterly index | Australia |
| `UnitOfAccount` | The day's published value | Mexico's UDI, Chile's UF |

It also gives the base, the rounding, the floor, when the uplift is paid, and whether a payment takes the ratio of its scheduled or its payment date. A floor is valued as if the projected index were certain, and the note `INTRINSIC_LIMITS` says so.

The scenario holds the index under its symbol: [`PublishedIndexPath`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/model/PublishedIndexPath.html) for a monthly or quarterly index, [`DailyIndexPath`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/model/DailyIndexPath.html) for a unit of account. Neither projects unless you give it a growth, with `withAnnualGrowth`. A level that a calculation needs and the path does not have is `MISSING_DATA`.

The quotation says what the price and the yield are:

| Quotation | Price | Yield |
|---|---|---|
| `Quotations.real(...)` | Real: times the index ratio at settlement, it is money | Real |
| `Quotations.realYield()` | In money | Real |
| `Quotations.assumedInflation(0.03, ...)` | In money | Real, at the inflation assumed |
| `Quotations.NOMINAL`, the default | In money | Nominal, on the payments the scenario projects |

`NominalSwitch.WHEN_ALL_KNOWN` turns the yield of the first and the third into a nominal one once every index level that the remaining payments need is published, as the UK gilts' convention does. The present value and the accrued interest are in money in each. A perpetual leg cannot be indexed.

### An interest-rate swap

A swap is built from a type, which gives its conventions. You give the dates, and the side and rate of the fixed leg:

```java
Swap swap = Swap.builder(SwapTypes.GBP_SONIA_OIS)
        .setStartDate(LocalDate.of(2026, 1, 15))
        .setMaturityDate(LocalDate.of(2031, 1, 15))
        .setFixedSide(Side.PAY)
        .setFixedRate(0.0375)
        .setNotional(10_000_000)
        .build();

Symbol<RatePath> sonia = Symbol.of("GBP.SONIA", RatePath.class);
Scenario scenario = Scenario.of(SwapMarkets.GBP.getDiscountCurveSymbol(), curve)
        .overrideFactor(sonia, ForwardRatePath.overnight(sonia, curve, DayCounts.ACTUAL_365_FIXED,
                fixings, Calendars.LONDON, tradeDate));

double value = swap.presentValue(tradeDate, scenario);
double parRate = swap.parRate(tradeDate, scenario);
```

The types are in [`SwapTypes`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/terms/catalog/SwapTypes.html):

| Type | Index's symbol | What you must set too |
|---|---|---|
| `USD_SOFR_OIS` | `USD.SOFR` | `setHolidayCalendar`, `setDateAdjustment` |
| `GBP_SONIA_OIS` | `GBP.SONIA` | |
| `EUR_ESTR_OIS` | `EUR.ESTR` | `setMarket`, `setDateAdjustment` |
| `JPY_TONA_OIS` | `JPY.TONA` | |
| `CHF_SARON_OIS` | `CHF.SARON` | |
| `EUR_EURIBOR_3M`, `EUR_EURIBOR_6M` | `EUR.EURIBOR_3M`, `EUR.EURIBOR_6M` | |

- The last column is what no source was found for. `SwapType.getAssumed()` says what a type uses without a source, and why.
- Each convention can be replaced, by the setters of [`Swap.Builder`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/instrument/Swap.Builder.html). Legs of your own go in whole, with `Swap.builder().setMarket(market).setLegs(...)`.
- The swap is valued on the trade date, and a payment counts until it is made. A new swap usually starts on `SwapMarket.getSpotDate(tradeDate)`.
- The index may be projected on another curve than the one that discounts. EURIBOR is fixed two business days before its period, so its path needs `startingAfter(2, Calendars.TARGET, DateAdjustments.MODIFIED_FOLLOWING)`.
- The measures are the value, the accrued interest, `PAR_RATE`, the effective measures, the key-rate DV01s, and the vega under a model with a volatility. Near the par rate the value is near 0, and the effective duration and convexity, which divide by it, say little: use `EFFECTIVE_DV01`. Yields, spreads and lives are `NOT_APPLICABLE`.
- The par rate is the fixed leg's. Of two floating legs, it is the spread of the one given first. Where it is solved for, and there are two such rates or the legs cannot be made at a bound, narrow the bounds with `setParRateSolverConfig`.

### The solver

A price-to-yield or price-to-spread conversion solves for its variable. The pricing context sets a [`SolverConfig`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/math/solver/SolverConfig.html) for each variable (`setYieldSolverConfig`, `setYieldToWorstSolverConfig`, `setZSpreadSolverConfig`, `setModelSpreadSolverConfig`, and `setParRateSolverConfig` for a swap's par rate that has no formula). A context that sets none uses the library's default for the variable; a bond's methods price under `PricingContext.forInstrument`, which sets the yield's and the yield to worst's to the market convention's (`MarketConvention.getYieldSolverConfig`) where it has one.

| Setting | Type | Description |
|---|---|---|
| method | `SolverMethod` | `NEWTON_BISECTION` or `BRENT`; empty for the variable's default |
| accuracy | `double` | How close to the root the variable must be |
| function accuracy | `double` | How close to zero the residual must be, in the function's units (per 100 of face for a price-to-yield or spread solve) |
| most evaluations | `int` | The most times the function is evaluated before the solve gives up |
| bounds | `double`, `double` | The bracket the root is searched for in |

The defaults for each variable are the table in the [F-001 design, section 12.4](../../design/features/001-pricing-engine/design.md#124-the-defaults), and the par rate's are in the Javadoc of `PricingContext.getParRateSolverConfig`. A solve that does not converge is `NOT_CONVERGED`, a `MeasureException` whose cause is the `SolverException` ([Error reference](errors.md#solverexception)).

### The pricing context

On `main`, the pricing engine prices under a `PricingContext`, built with `PricingContext.builder(scenario)`: the scenario, the valuation model, the option convention, the discount curve's and volatility's symbols, the solver for each solved variable, and the cache. Each setting and its default is in the [F-001 design, section 3](../../design/features/001-pricing-engine/design.md#3-the-pricing-context-r-06-r-07-r-09), as section 19.4 builds it. It comes in the next release.

## See also

- [API reference](api.md)
- [Error messages](errors.md)
