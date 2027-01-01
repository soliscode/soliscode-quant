# F-001: The pricing engine, requirements

What the pricing engine must do, and the source of each rule. Label `quant::F-001`. The design is in [design.md](design.md).

Status: Designed (#34). The implementation tasks that #34 proposes build it, and each one marks what it builds. Built (#69): R-27, R-28 and R-28a, and R-26's `SolverConfig` with its method, residual and defaults; the context that sets a solver for each variable is #71's (the user's decision on #69, 2026-11-19), but for the yield's and the z-spread's, which #70 builds. Built (#70): R-36, R-37 and R-38, and R-03 in part, as each says. Built (#71; design section 19): R-01 to R-05, R-06 but for the bumps (#73's), R-09, R-11 to R-18, R-22's `DV01`, R-26's context, R-30 to R-32, R-36's reuse through the cache, R-37's comparison with `analyze`, R-40 and R-41; R-07's option convention in the context (its removal from the bond is #74's); R-08's `ValuationModel` and `DiscountingModel` (`LatticeModel` is #72's); R-10's set but for the bump measures and vega, which #73 adds (the user's decision on #71); R-24 and R-29 under `DiscountingModel` (the lattice's columns are #72's). The default model was `DiscountingModel` until #72 (the user's decision on #71). Built (#72; design section 20): R-08's `LatticeModel`, with R-08's agreement at zero volatility; R-16's rule under it; R-18's OAS durations and R-24's lives on the lattice; R-29's lattice column but for the bump measures and vega (#73's); R-40's lattice in the cache; and `LatticeModel.bdt()` as the default model (R-06). Built (#73; design section 21): R-06's bumps, R-19 to R-21, R-23, R-24a and R-25; R-10's bump measures and vega; and R-29's cells for them under both models. Built (#74; design section 22): R-07's removal of the convention from the bond, R-29's sweep (goal 1), and R-33, with `accruedInterest` and `notional` the bond's own (design section 22.2). Built (#75; design section 23): R-34, and R-35 but `module-info.java`, which waits for its dependencies' module names (D-7). The rest is Designed. Since #94 (F-002 design section 12) one class, `Bond`, replaces the bond classes and specs named here (`FixedCouponBond`, `ZeroCouponBond`, `InterestAtMaturityBond`, `AbstractBond`, `FixedRateBond`, `FloatingRateBond`, the municipal ones and the specs). What is said of them holds for a `Bond` of those terms, and F-002's section 12 says where each choice is.

## Why

The design review of 2026-11-03 (#23) found the analytics built into the instruments: 28 calculation methods on `Bond`, nine copies of `switch (quote)` in `AbstractBond`, and 58 public static methods in `calc` that take 8 to 11 positional parameters. No model can be plugged in, and "duration" means something different in each analysis: in `YieldAnalysis` it is the raw dPV/dy, and in `ZSpreadAnalysis` and `OASAnalysis` it is dPV/ds. F-001 is the engine that the other features build on:
- F-002 builds instruments that the engine prices;
- F-003 builds curves that it discounts on;
- F-004 builds models that plug in behind its model interface;
- F-005 runs it over the positions of a portfolio.

It serves four of the goals in [constitution.md](../../system/constitution.md) section 3:
- **Goal 1**, through its one entry point, its model interface and its measures (R-01 to R-29).
- **Goal 2**, through its primitive path, its precompiled cash flows and its allocation targets (R-36 to R-39).
- **Goal 3**, through its public instrument interface (R-03, R-04). F-002 builds the instruments on it.
- **Goal 4**, through results that carry their currency, engines that hold no state, and results that do not depend on the cache or the thread (R-30, R-40, R-41). F-005 builds the portfolios on them.

It also meets the second requirement of constitution section 6, "Bonds with embedded options get every analytic", for every measure in the set (R-29), and keeps its first requirement, "Price↔yield follows market convention", by computing every price↔yield through F-006's calculation (R-14).

### Strong means

Each goal's criterion as it applies to F-001. Each can be tested:
- **Goal 1.**
  - Every measure of R-10 is answered through `analyze`, with a value or one of R-31's typed errors, never another exception. This is checked for a bullet, a callable and the instruments that F-002 adds, under the discounting model and the BDT lattice model. F-004 adds Hull-White to the same test (R-29, design sections 9 and 18).
  - The same instrument is analysed under two models by changing only the pricing context (R-05).
  - At zero volatility, the lattice model with `Scope.ALL` gives the discounting model's present value to within 1e-10 per 100, for a European callable and an option-free bond (R-08, from F-007 R-16).
- **Goal 2.**
  - `priceFromYield` and `yieldFromPrice` on a `PreparedInstrument` (R-37), for a 30-year semiannual bullet, allocate less than 1,024 bytes in all over 10,000 calls of each once warm (R-38). A test measures it the way `DoubleDateSeriesTest` does (#33), with the thread's allocation counter.
  - The benchmark under JMH with `-prof gc` measures what F-001 adds to the shared benchmark gate: soliscode/soliscode-parent#21, which supersedes #31.
- **Goal 3.**
  - A caller's own instrument, implementing only the public `Priceable` interface, is priced through `analyze` (R-03).
  - A raw cash-flow schedule is priced through `CashflowInstrument` (R-04).
- **Goal 4.**
  - Every result carries its instrument's currency (R-30).
  - `analyze` gives bit-identical results with and without a cache, with the cache cold or warm, and on any thread (R-40, R-41).

## The user's decisions

- **From #23:**
  - One model interface, a pricing context, one entry point and a sealed set of measures with one meaning each.
  - The risk policy: automatic differentiation for sensitivities to the solved variable (yield, spread, OAS); bump and revalue, with the model recalibrated, for curve and volatility measures, with bumps that are stated and configurable.
  - Public API may be broken before 0.1.1 where this design calls for it, with each break in `RELEASES.md` (constitution section 6).
- **D-1 (2026-11-19). The bond stays a facade.**
  - `Bond` keeps a few convenience methods that call the engine (R-33).
  - The engine the bond uses follows the market's conventions: the facade prices through a context built from the bond's market (its option convention, its yield solver settings, its symbols).
  - The public static methods of `calc` become the engine's internals.
- **D-2 (2026-11-19). DV01 is yield-based:** −dP/dy × 0.0001, from automatic differentiation of the yield (R-17). A separate measure, `EFFECTIVE_DV01`, gives the change for a parallel shift of the curve with the model recalibrated (R-22).
- **D-3 (2026-11-19). No Hipparchus type in the engine's exported API.** The engine uses the library's own types: the solver choice, its settings, a typed solver exception, and doubles in results (R-34).
- **D-4 (2026-11-19). The default bumps:**
  - ±1bp, central difference, for effective DV01 and key-rate DV01;
  - ±25bp parallel for effective duration and convexity;
  - ±1 point (0.01) of absolute volatility, central difference, for vega.

  Each is configurable in the pricing context (R-25).
- **D-5 (2026-11-19). No package that holds Hipparchus types is exported.** `module-info.java` does not export:
  - `math` and `math.algebra`;
  - the Newton solver class;
  - `ZeroRateCurve`'s `DerivativeStructure` overload of `discountFactor`.

  `math.solver` stays exported, for `SolverConfig`, the solver choice and `SolverException`. Each break is in `RELEASES.md` (R-35).
- **D-6 (2026-11-19). Every market has a currency.** `Market` gains `getCurrency()`. The predefined markets each have theirs, and the builder of a custom market refuses to build a market without one (R-30).

- **D-7 (2026-11-19, design review round 1). `module-info.java` is deferred.** common-core, common-collection and hipparchus-core 4.0.3 have no module name (neither a `module-info` nor an `Automatic-Module-Name`; `jar --describe-module` derives one from the file name), so a `module-info` could not name them. Until they have names, `quant-analytics` declares the `Automatic-Module-Name` `com.soliscode.quant`, and its API is the list of exported packages that design section 13 documents, enforced by R-35's test. `module-info.java` comes once its dependencies have module names. Since #89 only hipparchus-core lacks one.
- **D-8 (2026-11-19). One OAS rule for every quote type.** (The user's words were "a price, yield or spread quote". Against the code, "spread" is the benchmark `SpreadQuote`; a `ZSpreadQuote` already takes R-22's rule today.) F-007 R-22's rule (an instrument with no option whose exercise depends on rates is valued on the curve) applies whatever the quote. Today the OAS from a price, yield or spread quote solves on the lattice for every bond (F-007 R-24), so for such a bond quoted by price, yield or benchmark spread (`SpreadQuote`) the facade's OAS becomes its z-spread. From a `ZSpreadQuote` it is the quoted spread today, and stays so. `RELEASES.md` records the change. A lattice OAS for any bond stays a choice, through `LatticeModel.bdt(Scope.ALL)` (R-16). This supersedes F-007 R-22's list of quote types and R-24's methods, which go with D-1.
- **D-9 (2026-11-19). Vega at a small volatility.** Where σ − Δσ would be negative, vega is the forward difference V(σ + Δσ) − V(σ), and the result carries a `FORWARD_DIFFERENCE` note (R-23).
- **D-10 (2026-11-19). `FixedRateBond`'s and `FloatingRateBond`'s conveniences stay.**
  - Their default methods that return a `double` stay. Each builds its scenario from the curve or rate path it is given, and calls the facade.
  - Those that return an analysis type become `analyze` overloads that take the curve or path (R-33).

The task's own scope (#34) moves the option convention off the instrument and into the pricing context. Every choice it gave survives there (R-07).

## Sources

| Subject | Source | What it gives |
|---------|--------|---------------|
| Price↔yield, accrued interest, yield to call and to worst | F-006 ([requirements](../006-market-yield-conventions/requirements.md)): SSCM (Mayle, *Standard Securities Calculation Methods*, vol. 1, 3rd ed., SIA, 1993), 31 CFR Part 356 Appendix B, MSRB Rules G-33 and G-15(a) | The one price↔yield calculation, parameterized by `MarketConvention`. The engine calls it and changes nothing in it |
| OAS on a rate lattice | F-007 ([requirements](../007-oas-rate-lattice/requirements.md)): Black, Derman and Toy (1990); Hull, the chapters on interest-rate trees; Jamshidian (1991) | The BDT lattice, its calibration, the OAS walk and the rule for the generic analytics (R-20 to R-24) |
| Yield-based DV01, modified duration and convexity | B. Tuckman and A. Serrat, *Fixed Income Securities: Tools for Today's Markets*, 3rd ed., Wiley, 2012, chapter 4 ("DV01, Duration, and Convexity") | DV01 = −(1/10,000)·dP/dy; duration D = −(1/P)·dP/dy; convexity C = (1/P)·d²P/dy². P is the full price, accrued interest included |
| Effective duration and convexity | The CFA Institute curriculum reading "Valuation and Analysis of Bonds with Embedded Options", which F-007 cites, and F. J. Fabozzi, *Bond Markets, Analysis, and Strategies*, 9th ed., Pearson, 2016, chapter 4 ("The Measurement of Interest-Rate Risk") | D_eff = (V₋ − V₊)/(2·V₀·Δy), with the curve shifted by ±Δy, the OAS held and the model recalibrated. The convexity is the CFA reading's form, C_eff = (V₊ + V₋ − 2·V₀)/(V₀·Δy²), the central estimate of (1/V)·d²V/dy², which matches R-17's convexity. Fabozzi's "convexity measure" has 2·V₀·Δy² in the denominator, which is half of it; the implementing task cites the page of each it uses |
| Key-rate durations | T. S. Y. Ho, "Key Rate Durations: Measures of Interest Rate Risks", *Journal of Fixed Income* 2(2), 1992, pp. 29–44; Tuckman and Serrat, chapter 5 ("Multi-Factor Risk Metrics and Hedges") | Triangular shifts of the spot curve, each peaking at its key rate and falling to zero at the key rates on either side, flat outside the first and last. The shifts add up to a parallel shift |
| Newton's method with bisection | W. H. Press, S. A. Teukolsky, W. T. Vetterling and B. P. Flannery, *Numerical Recipes*, 3rd ed., Cambridge, 2007, section 9.4 (`rtsafe`) | A Newton step taken only when it stays inside the bracket, otherwise a bisection, with the bracket kept around the root |
| Brent's method | R. P. Brent, *Algorithms for Minimization without Derivatives*, Prentice-Hall, 1973, chapter 4; Hipparchus's `BrentSolver`, which implements it | A bracketed root finder needing no derivative, which converges superlinearly on smooth functions and never needing more than about the square of the evaluations bisection needs |
| Automatic differentiation | Hipparchus's `DerivativeStructure` (Hipparchus 4.0.3, #30), as the library uses it today through `math.algebra` | Exact first and second derivatives of the present value with respect to one variable, to rounding |

## Requirements

### The entry point and the context

- **R-01. One entry point.** `PricingEngine.analyze(instrument, quote, measures)` takes:
  - an instrument (R-03);
  - one quote, of any of the five quote types (`market.quote.Quote`, sealed since #32);
  - a non-empty set of measures (R-10).

  It returns one `Analysis` (R-30) holding each measure asked for. Its pricing context (R-06) is part of the engine, so changing a context changes the engine, never the instrument.
- **R-02. The quote becomes a price once.** The quote is converted to a price once per call, and every measure is computed from that price. A measure that needs a solved variable (the yield, the z-spread, the model's spread) solves it once per call, and every measure that needs it shares it (design section 5). If the quote has the variable a measure needs, the measure takes it from the quote and solves nothing: the OAS of an `OASQuote` valued on the model, the z-spread of a `ZSpreadQuote`, and the yield of a `YieldQuote` without a basis of its own, or with one that is the measure's.
- **R-03. A public instrument interface.** Built (#71): the currency (D-6) and `Instrument extends Priceable` (the user's decision on #71, 2026-11-23). Partly built (#70): `Priceable` with its market and terms, `PricingTerms` with every item below, `TimeMeasure` and its refusals, and `AbstractBond` implementing `Priceable`. The engine prices any `Priceable`: a public interface giving the instrument's currency, market and `PricingTerms`. `PricingTerms` gives:
  - the cash flows, projected for a scenario where they float;
  - the embedded options;
  - the default option convention;
  - the yield basis;
  - the price convention;
  - the market convention;
  - the notional at a date;
  - the accrued interest at a date;
  - how its times are measured, a `TimeMeasure`: by coupon periods with its regular period dates (quasi-coupon dates before the first coupon and after the last), or, for a discount bond, by its zero-coupon convention (`MarketConvention.getZeroCouponConvention`, F-006 D-2) with the period dates that bound its yield basis's final periods (`ZeroCouponBond.getPeriodDates`). So a zero takes F-006's discount-bond calculation through the same parameters, not by the kind of instrument. A `TimeMeasure` whose period dates are not strictly increasing, or a `DiscountBond` measure whose zero-coupon convention is not the terms' market convention's (`getZeroCouponConvention`), is refused with an `IllegalArgumentException` naming `timeMeasure` and the dates or conventions;
  - the date each cash flow is discounted to, as a function of the cash flow (by default the market convention's `DiscountTo`);
  - whether its cash flows depend on the scenario (a floating coupon does).

  `Instrument` extends `Priceable`, so every bond is one. A caller's own instrument that implements `Priceable` is priced by the same calculation as the library's, which does not know what kind of instrument it has. F-002 builds its instruments on this interface.
- **R-04. A raw cash-flow schedule.** `CashflowInstrument`, a public final class, makes a `Priceable` from:
  - a `CashflowSchedule`;
  - a `BondMarket`;
  - a yield basis;
  - a price convention;
  - optional embedded options;
  - optionally, a function giving the date each cash flow is discounted to, as `calc`'s methods take one today;
  - optionally, a `TimeMeasure` (by default `CouponPeriods` with no period dates, which is what `calc`'s coupon calculation takes today, its yield basis's day count carrying the periods), so that a zero's cash flows take the discount-bond calculation with its period dates, as `DiscountBondYieldCalculations`' methods take them today.

  A caller who priced cash flows with no bond through `calc`'s public static methods keeps each of those choices through it (D-1).
- **R-05. The model is chosen in the context.** The model is a `ValuationModel` (R-08) held by the context. Changing the model changes nothing in the instrument or the call.
- **R-06. The pricing context.** `PricingContext` is an immutable value made by a builder. It holds:
  - the scenario;
  - the valuation model;
  - the option convention, if overridden (R-07);
  - the symbols of the discount curve and the volatility, if overridden (R-09);
  - the solver settings for each solved variable (R-26);
  - the bumps (R-25);
  - the cache (R-40).

  Each has the default that design section 3 states. Only the scenario is required.
- **R-07. The option convention is in the context.** The convention that decides which options are exercised is the context's, and by default the instrument's default convention (`PricingTerms`). For a bond, that is its market's default convention (`BondMarket.getDefaultOptionConvention`). It is no longer a property of the bond:
  - `Bond.withOptionConvention` goes;
  - so does the bond builders' `setOptionConvention`;
  - `Bond.getOptionConvention` becomes the market's default.

  A caller who chose a convention for a bond chooses it in the context, where every convention a builder could set can be set. `Bond.hasRateDependentOptions()` takes the convention: `hasRateDependentOptions(OptionConvention)`.
- **R-08. The model interface.** `ValuationModel` is a public interface that values a `Priceable` under a scenario:
  - at a spread added to the model's rates;
  - with the instrument's options exercised by the context's convention;
  - with the first and second derivatives in the spread when asked.

  It states:
  - what its spread is: a z-spread on the curve's zero rates, or an OAS on the lattice's short rates;
  - whether it can value options whose exercise depends on rates;
  - whether it has a volatility.

  The library provides two models:
  - `DiscountingModel`, the curve with the options applied by the convention at settlement (F-006 design section 2);
  - `LatticeModel`, F-007's BDT rate lattice.

  F-004 adds Hull-White and a corrected BDT behind the same interface. At zero volatility, a lattice model with `Scope.ALL` gives the discounting model's present value with no spread to within 1e-10 per 100, for a bond with no options or with European, Bermudan or certain options, on the lattices the library builds (F-007 R-16; American options differ by F-007 R-15). A model holds no mutable state.
- **R-09. The curve and volatility the analysis uses.** The analysis uses the discount curve and volatility that the quote names (an `OASQuote` names both). Failing that, it uses the ones the context overrides; failing that, the quote's market's (`Market.getDiscountCurveSymbol`, `getVolatilitySymbol`), as the bond's methods use today. Every quote has a market, so the instrument's market's symbols are the fallback only for the primitive path (R-37), which takes no quote. A lattice that the scenario holds under the curve's lattice symbol is used as F-007 R-10 and R-11 say.

### The measures

- **R-10. A sealed set of measures.** `Measure<T>` is a sealed interface, and `T` is the type of its value. Each measure has one meaning, defined in R-11 to R-24. The set:
  - `PRICE`, `PRESENT_VALUE`, `ACCRUED`;
  - `YIELD`, `REDEMPTION_DATE`, `REDEMPTION_PRICE`;
  - `YIELD_TO_WORST`, `WORST_DATE`, `WORST_PRICE`;
  - `Z_SPREAD`, `Z_SPREAD_REDEMPTION_DATE`, `OAS`;
  - `MODIFIED_DURATION`, `MODIFIED_CONVEXITY`, `DV01`;
  - `Z_SPREAD_DURATION`, `Z_SPREAD_CONVEXITY`, `OAS_DURATION`, `OAS_CONVEXITY`;
  - `EFFECTIVE_DURATION`, `EFFECTIVE_CONVEXITY`, `EFFECTIVE_DV01`, `KEY_RATE_DV01`;
  - `VEGA`;
  - `AVERAGE_LIFE`, `MAXIMUM_LIFE`.

  The yield measures and the yield-based risk measures also come with a basis of the caller's choosing (`Measures.yield(InterestRateBasis)` and the others; R-14). Amounts are in the units of the terms' cash flows, so per 100 of notional for a notional of 100, the library's default, as the bond's methods give them (R-33; design section 19.6), in the instrument's currency. Rates and spreads are decimals (0.05 is 5%). Durations are in years, convexities in years², and lives in years on the curve's day count.
- **R-11. Price.** `PRICE` is the price that the instrument's price convention quotes (clean for the US markets), from the quote.
- **R-12. Present value.** `PRESENT_VALUE` is the value at settlement, the price with the accrued interest the price convention adds (`PriceConvention.presentValueFromPrice`).
- **R-13. Accrued.** `ACCRUED` is the accrued interest at settlement, by the market convention (F-006).
- **R-14. Yield.** `YIELD` is the yield, on the instrument's yield basis or the measure's own, that gives the price by F-006's calculation. Its options are exercised by the context's option convention, so it is a yield to maturity, to call or to put as the convention says.
  - `REDEMPTION_DATE` is the date that the yield prices to.
  - `REDEMPTION_PRICE` is what is paid there, in the units of R-10 (per 100 for a notional of 100).
  - The calculation and its tests are F-006's; the engine adds no other price↔yield.
- **R-15. Yield to worst.** `YIELD_TO_WORST` is the lowest yield over the redemptions that the instrument's options allow, whatever the context's convention, on the yield basis: SSCM, with MSRB Rule G-15(a) for municipals, as `CashflowYieldToWorstCalculations` computes it today. `WORST_DATE` is the date it prices to, and `WORST_PRICE` what is paid there, in the units of R-10 (per 100 for a notional of 100), of the same redemption. Each of `REDEMPTION_DATE`, `REDEMPTION_PRICE`, `WORST_DATE` and `WORST_PRICE` also comes with a basis (`Measures.worstPrice(basis)` and the others), and takes the redemption of the yield or yield to worst on that basis.
- **R-16. Z-spread and OAS.**
  - `Z_SPREAD` is the spread over the discount curve's zero rates that gives the present value, with the options applied by the convention (`CashflowZSpreadCalculations`), whatever the model. `Z_SPREAD_REDEMPTION_DATE` is the date that walk redeems to at the z-spread, which can differ from `REDEMPTION_DATE`'s yield walk under an optimal-exercise convention (`ZSpreadAnalysis.getPriceToDate` today).
  - `OAS` is the spread of the context's model that gives the present value, with the rule of F-007 R-22: a lattice model values an instrument with no option whose exercise depends on rates on the curve, unless it is set to value every instrument on its lattice. That setting keeps F-007 R-24's lattice OAS for any bond.
  - The rule holds for every quote type (D-8).
  - Under `DiscountingModel`, the OAS of an instrument with no rate-dependent option is its z-spread. For an instrument with one, it is not applicable (R-31), and so is every measure of an `OASQuote` for it, since that model cannot turn the quote into a price.
- **R-17. Yield-based risk (D-2).** At the solved yield y, with PV the present value:
  - `MODIFIED_DURATION` is −(1/PV)·dPV/dy;
  - `MODIFIED_CONVEXITY` is (1/PV)·d²PV/dy²;
  - `DV01` is −dPV/dy × 0.0001.

  Each derivative comes from automatic differentiation of F-006's present value from yield, with the options exercised as for `YIELD` (Tuckman and Serrat, chapter 4).

  Each also comes for the yield to worst: `Measures.modifiedDuration(YieldKind.TO_WORST, basis)`, `modifiedConvexity(YieldKind.TO_WORST, basis)` and `dv01(YieldKind.TO_WORST, basis)`. These take their derivatives at the solved yield to worst, on the walk of the redemption it selects, the one `WORST_DATE` and `WORST_PRICE` report, from the yield-to-worst solve with its own `SolverConfig` (R-26). `YieldKind.CONVENTION` is the default, and gives the measures above.
- **R-18. Spread durations.**
  - `Z_SPREAD_DURATION` is −(1/PV)·dPV/ds at the z-spread s, and `Z_SPREAD_CONVEXITY` is (1/PV)·d²PV/ds².
  - `OAS_DURATION` and `OAS_CONVEXITY` are the same at the OAS, on the model.
  - Each derivative comes from automatic differentiation. They keep the values that `ZSpreadAnalysis.getDuration` and the others give today, normalized: today's are the raw dPV/ds and d²PV/ds².
- **R-19. Effective duration and convexity.** With V₀ the model's present value at the held spread, the OAS (or the z-spread under `DiscountingModel`), on the curve unshifted, and V₊ and V₋ its values with every zero rate of the curve shifted by +Δ and −Δ:
  - `EFFECTIVE_DURATION` = (V₋ − V₊)/(2·V₀·Δ);
  - `EFFECTIVE_CONVEXITY` = (V₊ + V₋ − 2·V₀)/(V₀·Δ²).

  The spread is held, and the model is recalibrated to each shifted curve (a lattice is rebuilt). Δ is 25bp by default (D-4; Fabozzi, chapter 4).
- **R-20. Effective DV01.** `EFFECTIVE_DV01` = (V₋ − V₊)/2 for a parallel shift of ±Δ, with Δ 1bp by default. The spread is held and the model recalibrated, as R-19 says.
- **R-21. Key-rate DV01.** `KEY_RATE_DV01`'s value is a `KeyRateDv01s`: the key tenors and, for each, (V₋ − V₊)/2 for the triangular shift of ±Δ at that key rate (Ho, 1992), with Δ 1bp by default. The spread is held and the model recalibrated, as R-19 says.
  - The default key tenors are 0.25, 0.5, 1, 2, 3, 5, 7, 10, 20 and 30 years; the context can set others.
  - Outside the first and last key tenors, a shift is flat, so the shifts add up to the parallel shift. For an option-free bond under `DiscountingModel`, the second-order terms cancel in the central differences and the third-order ones do not. With settlement on the curve's date, each cash flow's discount factor depends on the shift at its own time t only: write it g(ε) = DF(t) on the zero rate r(t) + s + ε, in the curve's basis, with s the spread held (R-19). By Taylor's theorem with the Lagrange remainder, each central difference is its first-order term plus a remainder of at most (h³/6)·M, where h is the shift that difference applies at t (δ for the parallel shift, wδ and (1 − w)δ for the two key rates either side of t) and M = max |g‴(ε)| over −δ ≤ ε ≤ δ. The first-order terms cancel, since the key shifts add up to the parallel one. So the sum is within (δ³/6)·Σ |CF|·M·(1 + w³ + (1 − w)³) ≤ (δ³/3)·Σ |CF|·M of `EFFECTIVE_DV01`, plus 1e-12 per 100 for rounding (design section 17). This holds for any basis whose discount factor has a continuous third derivative over the interval, at any rate: it bounds every term of higher order too, which a bound from g‴(0) alone would not (Codex's review: a payment at 1.5 years at a rate plus spread of −99%). For continuous compounding |g‴(ε)| = t³·e^−(r+s+ε)t; for annual periodic compounding, t(t + 1)(t + 2)·(1 + r + s + ε)^−(t+3); the test takes the maximum over the interval from each closed form. With settlement after the curve's date, the discount factor is normalized by the one to settlement, so two shifts enter it, and no bound is stated: the sum and `EFFECTIVE_DV01` can differ widely at extreme rates (Codex's review: 36% at a zero rate of −99.98%). The tests put settlement on the curve's date.
  - For a callable the sum is not bounded so. 1% is not a property of the measure but a tolerance for one named fixture, the Fabozzi callable of design section 18, with settlement on the curve's date; its test asserts it and records the difference it measures.
- **R-22. Effective DV01 and DV01 are different measures (D-2).** `DV01` moves the yield; `EFFECTIVE_DV01` moves the curve with the spread held. Each keeps its one meaning, and neither stands in for the other.
- **R-23. Vega.** `VEGA` = (V(σ + Δσ) − V(σ − Δσ))/2, per Δσ as set, so per point of volatility by default (design section 21.3). Every volatility of the model's volatility path is shifted by ±Δσ, the spread held and the model recalibrated. Δσ is 0.01 by default (D-4), in the units of the model's volatility. Where σ − Δσ would be negative at any of the dates the model reads the volatility at (for BDT, the lattice's level dates; design section 21.5), vega is the forward difference V(σ + Δσ) − V(σ), with a `FORWARD_DIFFERENCE` note (D-9). Under a model with no volatility, vega is not applicable (R-31). F-004 states whether 0.01 suits a normal-volatility model such as Hull-White, and the user decides.
- **R-24. Average and maximum life.** `AVERAGE_LIFE` and `MAXIMUM_LIFE` are the model's:
  - under `DiscountingModel`, the z-spread analysis's (F-006 design section 6), with `MAXIMUM_LIFE` the years to the redemption date it reaches (F-007 R-23);
  - under `LatticeModel`, the lattice's (F-007 R-18).

- **R-24a. Floating cash flows and the curve shifts.** A curve shift alone moves the discount curve, not the scenario's projection of a floating coupon (its index's `RatePath`). So, for terms whose cash flows depend on the scenario (R-03), `EFFECTIVE_DURATION`, `EFFECTIVE_CONVEXITY`, `EFFECTIVE_DV01` and `KEY_RATE_DV01` are `NOT_APPLICABLE` where the projection cannot move with the curve. A value that treated the coupons as fixed would be wrong. Settled (Built, #95): F-002's R-53 and design section 8.1 say how the projection moves. The factors the cash flows read are shifted with the curve where they can be, known fixings do not move, and the measures are then given; they stay `NOT_APPLICABLE` for a rate path that cannot be shifted.

### Risk policy, bumps and solvers

- **R-25. The bumps are stated and configurable (D-4).** `Bumps` in the context holds:
  - the parallel shift for effective duration and convexity (25bp);
  - the shift for effective DV01 and for key-rate DV01 (1bp);
  - the key tenors;
  - the volatility shift (0.01).

  Each must be positive and finite; the key tenors must be positive, finite and strictly increasing. Any other value is refused with an `IllegalArgumentException` naming it.
- **R-26. The solver for each variable.** Partly built (#69): `SolverConfig`, `SolverMethod` and the defaults of design section 12.4; the context's settings for the other variables are built by #71 (the user's decision on #69). Built (#70): the context's settings for the yield and the z-spread, which the primitive path uses. Built (#71): those for the yield to worst and the model's spread, the latter by default the z-spread's under a model whose spread is a z-spread (design section 19.4). The context sets the solver for each solved variable (the yield, the yield to worst, the z-spread, the model's spread) as a `SolverConfig`. F-002 adds one more, a swap's par rate where it has to be solved for (F-002 design section 8.2; Built, #99). Each sets:
  - the method, `NEWTON_BISECTION` or `BRENT` (`SolverMethod`);
  - the accuracy on the variable;
  - the accuracy on the residual;
  - the most evaluations;
  - the bounds, which are the bracket.

  The defaults are today's accuracy, evaluations and bounds, with the method and the residual's accuracy that design section 12.4 states for each variable:
  - the yield, the yield to worst and the z-spread: `NEWTON_BISECTION`. The yield to worst's function, the lowest of several prices, has kinks, but the Newton step is taken only inside the bracket, so the method keeps to it. Under `ONLY_OPTIMAL_CALLS`, the yield and the yield to worst are the same function (F-006 design section 12), so the same method gives them the same value;
  - a swap's par rate: `BRENT`, since the value has no derivative in the rate, with F-002's own accuracy and bounds;
  - an OAS on a lattice: `BRENT`, whose walk's exercise decisions make the function kinked and whose derivative costs a second walk;
  - an OAS on the curve (R-16): the z-spread's.

  A market's yield solver settings (`MarketConvention.getYieldSolverConfig`, F-006 D-8) are its instruments' default for the yield and the yield to worst (D-1).
- **R-27. The solver contract.** Built (#69). Every solve is bracketed and bounded:
  - it starts from a bracket that it finds within the bounds in a bounded number of evaluations;
  - it keeps the root inside that bracket;
  - it stops only when both the root is located within the accuracy on the variable (its last step is within it, or f is exactly zero there, or a sign-change bracket no wider than the accuracy holds the point) and the residual is within the accuracy on the residual;
  - it never evaluates the function more often than the most evaluations allow.

  It never returns an estimate it did not converge to.
- **R-28. A typed failure.** Built (#69). A solve that finds no bracket, runs out of evaluations, or meets a value that is not finite throws `SolverException`. It is unchecked, it is in `math.solver`, it has a `serialVersionUID`, and it carries:
  - its reason (`NO_BRACKET`, `MAX_EVALUATIONS`, `NOT_FINITE`);
  - the variable it solved for;
  - the last bracket;
  - the evaluations used.

  It replaces the Hipparchus `MathIllegalArgumentException` and `MathIllegalStateException` that the solvers threw until #69 (#30's decision left the typed exception to F-001).
- **R-28a. The solver contract's reach.** Built (#69). R-27 and R-28 apply to every solve the library makes:
  - the engine's;
  - the lattice's calibration of each level (`RateLattice`), whose `LatticeCalibrationException` then keeps a `SolverException` as its cause (F-007 R-08);
  - the curve bootstrap (`CurveBootstrapCalculations`);
  - the implied rate of `SimpleFractionCompounding` (`InterestRateBasis.impliedRate`), which threw Hipparchus's `MathIllegalStateException` until #69.

### Options, results and errors

- **R-29. Every measure works for a bond with embedded options.**
  - Each measure of R-10 has a defined value for a bond with options, under a model that can value them (design section 9).
  - Under `DiscountingModel`, an instrument with an option whose exercise depends on rates gets the measures that apply its options by the convention (the price, the yield and the yield-based risk, the yield to worst, the z-spread and its durations, and the lives).
  - It gets R-31's `NOT_APPLICABLE` for the OAS and the measures that hold it: the OAS durations, the effective measures, key-rate DV01 and vega. Those it gets under a lattice model.
- **R-30. The result.** `Analysis` is immutable. It holds:
  - the instrument's currency (D-6; a bond's is its market's until F-002 puts a currency on its leg and its cash flows, Designed there);
  - the trade and settlement dates;
  - the model's name;
  - the discount curve and the volatility the analysis used, each where it used one;
  - for each measure asked for, a `MeasureResult<T>`: either a `Value<T>` or an `Error`.

  `getNotes(measure)` returns the set of `MeasureNote`s that say how a value was reached, where the design allows a choice: `FORWARD_DIFFERENCE` for vega at a small volatility, and `SOLVER_FALLBACK` when a solve fell back to `BRENT` (design sections 8 and 12.3). `get(measure)` returns the value or throws `MeasureException` with the error. `getDouble` does the same for a measure whose value is a `Double`, without boxing on the caller's side. `result(measure)` returns the `MeasureResult` itself. A measure not asked for is refused with an `IllegalArgumentException` naming it.
- **R-31. Typed errors.** An `Error` holds a `MeasureErrorKind`, a message naming the measure, and the cause where there is one:
  - `NOT_APPLICABLE`: the measure has no meaning for this instrument or model. A measure that needs a yield basis is not applicable to an instrument with none, and vega is not applicable under a model with no volatility (R-29).
  - `MISSING_DATA`: the scenario lacks a factor (`MissingFactorException`).
  - `NOT_CONVERGED`: a solve failed (`SolverException`).
  - `CALIBRATION_FAILED`: the model could not be calibrated (`LatticeCalibrationException`).
  - `INVALID_INPUT`: a calculation refused its input. Examples: settlement on or after the last cash flow (#54), or a lattice that does not start at settlement (F-007 R-11).

  One measure's error does not stop the others. If the quote cannot be converted to a present value, every measure has that error; where only the accrued interest fails, from a quote whose present value does not need it, `PRICE`, `PRICE_TO_WORST` and `ACCRUED` have that error and the others their values (amended by #74, design section 22.11). A dirty price does not need the accrued interest, so there only `ACCRUED` has it (#93). `PRICE_TO_WORST` from a yield or spread quote reads no conversion, only the forced redemptions, so the conversion's error is not its own. A null argument or an empty set of measures is refused with an exception, as R-30 and design section 4 say. Any other exception (a fault, not a refusal) propagates.
- **R-32. Deterministic order.** The measures are computed in a fixed order of steps (design sections 5 and 19.6), whatever the order in which they were asked for; measures of one kind on several bases are taken in the order asked, which changes no value, since every step is a pure function of its inputs. The same inputs give the same values bit for bit.
- **R-33. The bond's facade (D-1).** `Bond` keeps these methods, each calling the engine with the context that the bond's market gives (`PricingContext.forInstrument(bond, scenario)`, design section 10):
  - `presentValue(tradeDate, scenario)`;
  - `presentValueFromQuote`, `priceFromQuote`, `yieldFromQuote`, `yieldToWorstFromQuote`, `zSpreadFromQuote` and `oasFromQuote`, each given a quote and a scenario; a quote of the variable asked for gives its own value without the engine, as before (design section 22.2);
  - `analyze(quote, measures, scenario)`.

  `accruedInterest` and `notional` stay too, as the bond's own conventions, not calls to the engine: the terms read the accrued interest, so it cannot call the engine, and the engine has no measure of the notional (design section 22.2, amended by #74).

  `FixedRateBond` and `FloatingRateBond` keep their default methods that return a `double`. Those that return an analysis type become `analyze` overloads taking the same curve or rate path (D-10).

  Today's other calculation methods go, and so do the analysis types (`BondAnalysis`, `YieldAnalysis`, `ZSpreadAnalysis`, `OASAnalysis`). Every choice they gave survives as a measure, a measure's basis or a context setting (design section 11 maps each one), so this is a consolidation, not a narrowing. The facade gives the values that the removed methods gave, except where these change them, and `RELEASES.md` records each:
  - R-18's normalization;
  - R-28's exception;
  - D-8's OAS for a bond with no rate-dependent option, quoted by price, yield or benchmark spread (`SpreadQuote`). From a `ZSpreadQuote` such a bond's OAS is the quoted spread today, and is unchanged.
- **R-34. No Hipparchus in the exported API (D-3).** Built (#75): `ExportedApiTest`. No exported type has a Hipparchus type in a public or protected signature. The solver choice, `SolverConfig`, `SolverException`, `Analysis` and the models use the library's own types and doubles.
- **R-35. The exported API (D-5, D-7).** Built (#75), but `module-info.java` (D-7): the manifest entry, and `ExportedApiTest`. `quant-analytics`'s jar declares the `Automatic-Module-Name` `com.soliscode.quant`. Design section 13 lists the exported packages; `calc`, `math` and `math.algebra` are not among them, and the engine's internals are package-private in `pricing` (the user's decision on #71, design section 19.1). A test fails when a public or protected signature of a type in an exported package names a Hipparchus type or a type of a package that is not exported. `module-info.java` with those exports follows once Hipparchus has a module name (D-7; common-core and common-collection have theirs since 1.0.0, #89).

### Performance

- **R-36. Precompiled cash flows.** Built (#70), with its key; Built (#71): the reuse across calls through the cache (design section 19.7). For each instrument and every input of the compile step (the form compiled, the yield's or the z-spread's, the trade and settlement dates, the option convention, the yield basis or the identity of the z-spread's curve, and the scenario where the cash flows depend on it or the instrument has options, which read it), the engine compiles the cash flows that the buyer receives into primitive arrays once:
  - the payment times on the yield basis;
  - the amounts;
  - the notional outstanding before each.

  It reuses them across the measures of a call, and across calls through the cache (R-40).
- **R-37. A primitive path.** Built (#70); Built (#71): the bit-for-bit comparison with `analyze`'s measures, on the same compiled form and solve (`AnalyzeAgainstBondTest.againstThePrimitivePath`). `PricingEngine.prepare(instrument, tradeDate, settleDate)` returns a `PreparedInstrument`: the terms read and the cash flows compiled once. Its methods `priceFromYield`, `yieldFromPrice`, `priceFromZSpread` and `zSpreadFromPrice` each take a `double` and return one, use no automatic differentiation, solve with the context's `SolverConfig` for their variable, and give the same value as `analyze`'s measure, bit for bit, from the same price: `yieldFromPrice(p)` and `zSpreadFromPrice(p)` are `analyze`'s `YIELD` and `Z_SPREAD` from a `PriceQuote` of p, under the same context (accrued interest whatever it is), and `priceFromYield(y)` and `priceFromZSpread(s)` its `PRICE` from a `YieldQuote` of y on the terms' basis and a `ZSpreadQuote` of s on the curve the primitive path takes. From a yield or spread quote, `analyze`'s present value is not the round trip through the price that `yieldFromPrice(price)` takes (design section 19.6, step 4), so its solved variables are not held to that.
- **R-38. No allocation on the primitive path.** Built (#70): `PreparedInstrumentAllocationTest`. On a `PreparedInstrument` for a 30-year semiannual bullet with no options, under the default solver settings, `priceFromYield` and `yieldFromPrice` allocate less than 1,024 bytes in all over 10,000 calls of each, after 10,000 to warm the path, measured by the thread's allocation counter (`ThreadMXBean.getCurrentThreadAllocatedBytes`) as `DoubleDateSeriesTest` does (#33).
  - The JMH benchmark with `-prof gc` is the shared gate's: soliscode/soliscode-parent#21, which supersedes #31.
  - Its task is filed once soliscode/soliscode-parent#24 is released.
- **R-39. Automatic differentiation only when asked.** A call computes derivatives only when a measure needs them (R-17, R-18), once per solved variable at its solved value.
- **R-40. The cache.** `PricingCache` is the one mutable type of the engine, and says so. It memoizes compiled cash flows and calibrated lattices. Each is keyed by every input it is computed from: the compiled cash flows by R-36's inputs; a lattice by the identity of its curve and volatility, its level dates, its rate basis and the model's parameters. It is thread-safe, bounded by a stated number of entries, and optional: `PricingCache.none()` holds nothing. A result never depends on whether a value came from the cache.
- **R-41. Engines safe to share.** `PricingEngine`, `PricingContext`, the models, the measures and `Analysis` are immutable and safe to share between threads. Analyses run in parallel on one engine give the values that they give run one at a time, bit for bit.
