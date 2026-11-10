# F-006: Market yield conventions, design

How each rule of [requirements.md](requirements.md) is carried by the parts of the library's calculation, so that the calculation knows nothing about the kind of bond or market. Paths are under `quant-analytics/src/main/java/com/soliscode/quant/`.

Status: Built (#43). Section 8 lists what of the earlier version on `main`, built by #29, this replaces. Where the design left a choice open, the build's readings are marked *Built reading*.

## 1. The calculation, as it stood

The imported design, as it stood before #43; section 2 says what #43 changed:

- **Cash flows.** A coupon bond builds its `CashflowSchedule` from its schedule and coupons. Each coupon knows its amount and its accrued interest at a date, by its own day count and reference period (`cashflows/AbstractCoupon.java`, `FixedCoupon.java`).
- **Discount function.** `CashflowYieldCalculations` turns a yield into a function `(from, to) → factor` through the bond's yield basis: `InterestRateBasis.discountFactor(y, from, to)` = `compounding.discountFactor(y, dayCount.yearFraction(from, to), frequency)` (`rate/InterestRateBasis.java`).
- **Present value.** `CashflowPresentValueCalculations` discounts the remaining cash flows to settlement. With options it walks back over the exercise dates that `EmbeddedOption.remainingEvaluations` gives under the bond's `OptionConvention`, discounting the value at each date to the one before, and asks each option whether it is exercised (`isExercised`) and with what cash flow (`getCashflowOnExercise`).
- **Price and yield.** The `PriceConvention` turns present value into a clean or dirty price with the coupons' accrued interest (`CashflowCalculations.accruedFixedInterest`). A yield is solved from a price with the solver and a `SolverConfig`. Duration and convexity are the derivatives of the present value in the yield (`DerivativeStructure` through the same calculation, `YieldAnalysis`).

Three other calculations sit beside it: `DiscountBondYieldCalculations` for zero-coupon bonds, with its own option walk over `OptionConvention.includedOptions` at each option's initial exercise date and no trade date; `InterestAtMaturityBondYieldCalculations` for `InterestAtMaturityBond` and `MunicipalNote`, which compounds the accrual by the accrual basis; and `CashflowYieldToWorstCalculations`, a minimum over a list of call dates that no bond uses.

## 2. What changes in the calculation

Built (#43). By the user's decisions (requirements D-1, D-2, D-11), and nothing else:

- **The walk values from settlement** (D-11). Each possible redemption (each exercise date the option convention gives, and maturity) ends a stream of cash flows: those paid up to it, the coupon accrued to it where it falls inside a coupon period (R-06), and its redemption cash flow. Every value in the walk is a present value at settlement: each cash flow is discounted directly from settlement with the stream's basis (3.2). The walk keeps its order, from the last exercise date back to the first, and its use of the option convention: at each exercise date the option decides between the present value of exercising there and the present value of the best continuation, both at settlement. So for any basis, calls alone under the issuer's optimal choice give the lowest price over the call dates and maturity, and puts alone under the holder's the highest; calls and puts together give the value of the walk's sequence of choices (3.5). A partial redemption is a stream of its own for the portion it redeems, ending at its date; the rest continues at the notional left.
- **The option still decides.** An option's `isExercised` keeps its contract, a comparison at the exercise date. The walk gives it the continuation as a value at that date: with cont_s the continuation's present value at settlement, D_ex(s, u) the exercise stream's discount factor from settlement to u, and a(u) the interest the exercise stream pays at u beyond the price (the coupon accrued to u when u falls between coupon dates; the full coupon paid on u when u is a coupon date), the value passed is cont_s / D_ex(s, u) − a(u). cont_s covers the continuation's cash flows from u on, the coupon on u among them, each discounted by the continuation's own basis; cash flows before u are common to both branches and stay out of the test. For a partial call, a(u) and P are both for the portion redeemed, as `isExercised` takes the notional left. Then the option's test against its price P, cont_s / D_ex − a(u) > P, is cont_s > D_ex·(P + a(u)): exactly the comparison of continuation and exercise at settlement, whatever the two streams' bases. The lattice (`CashflowOASCalculations`) calls `isExercised` with its node values, unchanged.
- **The final-period basis reaches the present value** as a second discount function beside the bond's: `presentValueFromCashflows` takes both. The z-spread, a curve-based caller, passes the same function twice, and its results do not change, since discounting directly from settlement equals discounting in steps along a curve. The OAS's lattice path (`CashflowOASCalculations`) does not use the walk and is unchanged.
- **Interest-at-maturity bonds** go through the cash-flow present value (D-1): their cash flows are one interest payment and the principal (3.3). `InterestAtMaturityBondYieldCalculations` is removed (section 8).
- **Zero-coupon bonds** keep `DiscountBondYieldCalculations` (D-2), changed the same way as the walk: it takes the trade date, gets its exercise dates from `EmbeddedOption.remainingEvaluations` (so notice, defeasance and American dates reach it), exercises on the date being evaluated, and values from settlement.
- **The date discounted to** (D-7) is a parameter of the present value (3.4).
- **The cut-off at settlement.** The buyer receives the cash flows after the settlement date: a coupon (or principal) scheduled on the settlement date is the seller's, and its accrued interest at settlement is zero (A = 0), so it is not in the present value. *Built (#43's review):* the walk took the coupon on the settlement date, which made a clean price settled on a coupon date one coupon too high, in every market, the default one among them.
- **The bugs** of section 6 are fixed.

## 3. The parts

### 3.1 The coupon-period day count

**New `DayCount`**, built for each coupon bond from its schedule when the bond is built. It measures time in the bond's own coupon periods: the regular periods, and quasi-coupon periods before the first regular coupon date and after the last, by 12/M months with the bond's end-of-month rule.

A date d in the k-th period [c_k, c_{k+1}) has position pos(d) = k + a_k(d)/E_k, a_k(d) the days from c_k to d and E_k the period's length, both by the bond's inner day count (3.1's parameters, section 4). `yearFraction(a, b) = (pos(b) − pos(a)) / M`.

- **R-01.** For settlement s in period k and a payment on c_{k+K}: pos(c_{k+K}) − pos(s) = K − A/E = (K − 1) + (E − A)/E. With `PeriodicCompounding` at frequency M the discount factor is (1 + Y/M)^−(K − 1 + (E − A)/E).
- **R-03, R-04, R-05.** A short or long first period, or an odd last period, spans whole and part quasi-coupon periods, and pos counts each part by its own period's length: SSCM's Σ (days in each part / days in its quasi-coupon period).
- **Inner day count.** The bond's coupon day count: the market's default, or the caller's `setCouponDayCount` (requirements R-21). For a bond paying on month ends, a market can give a month-end inner day count in its place (30/360 PSA for corporates and agencies, R-07); the bond takes it when it is built, from its own end-of-month rule. For the US markets' defaults: actual days (Treasuries); 30/360 ISDA, or PSA for a month-end bond (corporates and agencies); 30/360 ISDA (municipals, G-33(e)).
- **Short first period.** A short first period is measured either in the quasi-coupon period that ends at the first coupon (SSCM, R-03, `ShortFirstPeriod.QUASI_COUPON_PERIOD`) or in its own length (`OWN_LENGTH`), from the dated date to the first coupon (G-33 for municipals, R-17, the user's decision): with its own length, A counts from the dated date and E is the first period's days. It is the market's parameter, applied when the bond is built.
- **E.** Counted by the inner day count (`PeriodLength.COUNTED`), or the nominal 360/M days (`NOMINAL`, FINRA Rule 11620(b) for corporates and agencies), by the market's parameter. A nominal E applies only when the inner day count is a 30/360 count; with any other inner day count (a caller's Actual/365, say) E is counted, so that a position never passes the end of its period.

The time is a difference of one function of the date, so with a periodic basis D(a, b)·D(b, c) = D(a, c). The walk of section 2 no longer depends on that, since it discounts every cash flow from settlement.

For actual days with E counted, this is Actual/Actual (ICMA) measured against the bond's own coupon periods; `ActualActualICMADayCount` gives it for one reference period in its four-argument form, but `InterestRateBasis` calls the two-argument form, which has none.

### 3.2 The final-period basis (requirements D-4)

**`InterestRateBasis` gains an optional final-period basis**: another `InterestRateBasis`, `SIMPLE` at frequency M on the same day count for SSCM and G-33. The basis does not know dates; it only holds the basis for the final period.

The calculation uses it per stream (section 2): a stream whose final period holds settlement is discounted with the final-period basis; any other stream with the bond's basis. A stream's final period is the coupon period from c_{j−1} to c_j with c_{j−1} < u ≤ c_j, u its redemption date: the accrual period of the coupon paid at or after u. For maturity it is the last coupon's accrual period; for a call on a coupon date c_j it is the period that ends on c_j. Settlement s lies in it when s is in [c_{j−1}, c_j): settlement on c_{j−1} (A = 0) leaves one coupon period to redemption, which R-02, R-05 and R-06 discount with the final-period basis; exercise dates on or before settlement are not in the walk. The no-option zero calculation uses the stream's basis the same way. That gives R-02 and R-14(1) (simple interest over (E − A)/E when settlement is in the final period), R-05 with settlement in an odd last period, and R-06's call in the settlement's period.

### 3.3 Coupons and interest payments

- **Amount.** A regular coupon pays exactly 100·R/M (R-07): its fraction is one coupon period over M. An odd coupon pays R × the coupon's accrual fraction over its period: prorated by the coupon-period measure under SSCM (R-03 to R-06), and R × days / 360 under G-33 (R-17, the 1982 letter).
- **Accrual day count.** A coupon gets an accrual day count beside the day count of its amount, set from the market's accrual parameter (section 4): the coupon-period measure for the street convention, so accrued interest is (A/E)·(R/M); 30/360 ISDA over 360 for municipals, so it is R × days / 360 (R-13), which differs from (A/E)·(R/M) where a period's 30/360 length is not 180. `AbstractCoupon` uses one day count for both today; it takes the accrual day count as an argument, defaulting to the amount's.
- **Accrued interest at a redemption** (R-06). A stream whose redemption date u falls strictly between two coupon dates pays that coupon's accrued interest to u with the redemption: the walk adds the coupon's `accruedInterest(u)` at u, and leaves out the rest of that coupon. A redemption on a coupon date adds none: that date's coupon is paid in full in the stream.
- **Interest at redemption** (R-15). One interest payment from the issue date to redemption on the issuer's day count, accrued on the same, and the principal. The interest paid and accrued follow the accrual rate's basis (`FixedCoupon.AmountRule.COMPOUNDED`): the notional times its accrual factor from the issue date, so a `SIMPLE` basis pays G-33(b)(i)(A)'s (DIR/B)·R·100 and a compounded basis compounds (a 5% rate compounded annually for three years pays 15.7625 per 100). Where the caller gives the accrual no compounding, the market convention's interest-at-maturity accrual compounding is taken (`SIMPLE` for the US markets), else the market's coupon basis's. `MunicipalNote` cannot be built from outside its package (its builder's constructor is package-private) until #28, which covers the municipal builders; an `InterestAtMaturityBond` in the municipal market takes the same basis and is priced the same way. With none given, the yield basis is the market convention's interest-at-maturity basis, a `YieldBasisRule` (a day-count rule and a compounding) made from the issue date and the accrual day count when the bond is built; for the US markets `SIMPLE` (G-33(b)(i)(A)'s 1 + ((DIR − A)/B)·Y) on a day count measured from the issue date: yearFraction(a, b) = (days(issue, b) − days(issue, a)) / B, so that a year fraction from settlement is (DIR − A)/B even under 30/360, which does not add across a month end (31 January to 15 February is 15 days, 15 February to 31 March 46, 31 January to 31 March 60).

### 3.4 The date discounted to (requirements D-7)

Each cash flow has a payment date (`getDate`, adjusted for business days) and a scheduled date (`getScheduledDate`). The present value takes the accessor to discount to (`Cashflow::getScheduledDate` or `Cashflow::getDate`), which the bond passes from its market's parameter (`DiscountTo.SCHEDULED_DATE` or `PAYMENT_DATE`). It is used only where a cash flow is discounted; the order of the cash flows and the dates reported stay the payment dates. SSCM, G-33 and Appendix B count to the scheduled date. `FullPrincipalPayment` and `PartialPrincipalPayment` gain the scheduled date they lack today.

### 3.5 Options

- **The lower of call and maturity.** With every value at settlement (section 2), an option convention that has the issuer call when it is optimal (`ONLY_OPTIMAL_CALLS`, the municipal market's default) gives the lowest price over the call dates and maturity, for any basis. Since each price falls as the yield rises, solving it for a price gives the lowest of the yields to each redemption: G-15(c)'s lower of call and maturity and SSCM's yield to worst. `ALL_NEVER` gives the yield to maturity (SEC 10b-10(a)(5)(ii)); a `CustomOptionConvention` is honoured.
- **G-15's rules** (R-19) are the option model's:
  - in-whole calls are `EmbeddedFullCallOption`s; in-part calls are `EmbeddedPartialCallOption`s, never exercised under the municipal default;
  - declining premium calls are several calls, each at its price;
  - a continuously callable bond's style is American, whose earliest exercise date is its only date in the walk;
  - a defeased call is not remaining (`EmbeddedOption.isRemaining`);
  - a pre-refunding (`EmbeddedPrerefunding`) and a mandatory tender (a new `EmbeddedMandatoryTender`, which like it extends `EmbeddedFullCallOption`: a certain redemption on its date at its price) are not choices: they are in the walk and exercised under every option convention; an earlier call that is not defeased can still be chosen before them (requirements D-5);
  - a put (`EmbeddedPutOption`) is exercised under the option convention given for a trade on the basis of a yield to put (G-15(c)(iv)(D)).
- **Option conventions match by type.** `CustomOptionConvention` looks up an option's strategy by its exact class today, so a subclass gets the default strategy. It looks up by the nearest registered type instead, so a subclass of a registered type takes that type's strategy (`RELEASES.md` records the change). Certain redemptions are included whatever the convention says (above). `ALWAYS`'s "first option of a class" rule applies per type. *Built reading:* that rule passes over certain redemptions, so a pre-refunding or mandatory tender listed first does not stop the first call of its type being considered.
- **A call and a put on the same date.** *Reading* (no source defines it): the call is decided first, since the issuer's notice precedes the holder's election. *Built reading:* `EmbeddedOption.remainingEvaluations` orders the issuer's options before the holder's on one date, so the backward walk values the put first and the issuer calls on what is left: the value is min(call, max(continuation, put)).
- **Notice** (requirements D-6). An option style's earliest exercise date is the later of its initial exercise date and the trade date plus the market's days of notice after trade (the days after the trade date before notice of a call may be given) plus its notice days; its last notice date, `isRemaining` and its exercise dates count the same days. Notice may be given one day after trade under G-15(c)(iv)(B), and on the trade date where a market has no such rule; the bond gives it to its styles when it is built. An exercise date on or before settlement is not in the walk. *Built readings:* a style's own non-zero days of notice after trade win over the market's (it is the caller's setting, R-21), and the bond gives the market's only to a style with none; a certain redemption takes no days of notice after trade, since its date is set; an American option whose earliest exercise date falls on or before settlement leaves the walk, rather than being exercised at settlement.
- **Ties** report the later date (requirements D-5): an option is exercised only when exercising is strictly better, as `isExercised` decides today.
- **The redemption used is shown** (R-19): `YieldAnalysis` reports the redemption date (`getPriceToDate`, today) and gains the redemption price. *Built reading:* the redemption price is in the units of a call's price, for the bond's original notional (par at maturity for a bond redeemed at par), and zero when no redemption is left.

### 3.6 Zero-coupon bonds, bills and discounted securities (requirements D-2, D-3)

`DiscountBondYieldCalculations` takes the bond's yield basis like the coupon calculation (section 2). A zero takes its market's **zero-coupon yield basis**, a parameter of the market (section 4), when it is built. One basis serves every settlement date to maturity.

- **The bases are the convention's** (requirements R-22). The zero-coupon convention holds the short-term basis itself, a `YieldBasisRule` (a day-count rule, made from the issue date, and a compounding) with its limit on the original term, and the long-term compounding and the quasi-periods' inner day count (by default the market's yield compounding and coupon day count). A zero builds its basis from them; no basis is written into the bond.
- **Treasury bills** (R-11). A new `Compounding`, periodic over whole periods and simple over the fraction: cf(y, t) = (1 + y/M)^n·(1 + (y/M)·φ), n = ⌊tM⌋, φ = tM − n. At semiannual frequency on actual days over y (a new `DayCount`, y fixed from the issue date by VI.D's rule), with T = 2r/y: T ≤ 1 gives 1 + i·r/y (VI.D.1); 1 < T ≤ 2 gives (1 + i/2)(1 + i(r − y/2)/y) (VI.D.2).
- **Discount rate and money-market yield** (R-10, R-12) are bases a yield can be stated in: a new simple-discount `Compounding` (discount factor 1 − d·t) on Actual/360, and `SIMPLE` on Actual/360. A `YieldQuote` may name the basis of its value; a bond's price from a yield quote and its yield from a price, given a quote that names a basis, answer in it, and otherwise in the bond's own basis.
- **Municipal discounted securities** (R-16): the simple-discount compounding and `SIMPLE` on G-33(e)(i)'s 30/360.
- **Other zeros** (section 9): SSCM's periodic convention with a zero coupon, on the coupon-period day count of half-year quasi-coupon periods counted back from maturity, with the final-period basis; municipal zeros (R-18) the same at semiannual compounding with G-33(e)'s 30/360. *Built reading:* the quasi-coupon schedule is built from the issue date to maturity at the zero-coupon frequency, with the market's roll convention, on the convention's period day count (the market's coupon day count by default) and the market convention's period length; the month-end inner day count of section 4 is not substituted, since a zero pays no coupon on a month end. `MunicipalZeroCouponBond` cannot be built from outside its package (its builder's constructor is package-private, and its builder's `setMarket` throws) until #28 fixes its builder; a municipal zero is built as a `ZeroCouponBond` in the municipal market meanwhile, and takes the same basis.
- **Solving the new compoundings.** Each new `Compounding` has its `impliedRate`: for the simple-fraction compounding it is the root of its factor, solved for any number of whole periods n (beyond n = 1 by bisection on the factor, which is increasing in the rate, to 1e-12 within at most 200 evaluations, throwing the solver's `TooManyEvaluationsException` if it does not converge), and in closed form for n ≤ 1: linear for n = 0, and for VI.D.2 the quadratic's root i = 2c / (−b − √(b² − 4ac)), a = r/(2y) − 1/4, b = r/y, c = (P − 100)/P.

### 3.7 Solver settings (requirements D-8)

Each market convention may give a `SolverConfig` for yields (section 4; the US markets do); a bond's yield methods take an optional `SolverConfig` from the caller in its place. A price no yield within the bounds gives is refused with the solver's `NoBracketingException`. The closed-form yield of an option-free zero is checked against the bounds only where a `SolverConfig` is given, by the caller or by the market convention, through the overloads of `DiscountBondYieldCalculations` that take the trade date (the signatures from before F-006 keep returning the closed form whatever the bounds); `MarketConvention.DEFAULT` sets none (its `getYieldSolverConfig()` is empty), so a yield is solved with `BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG` and a closed-form yield is returned whatever it is, as before F-006. The US markets' accuracy (1e-12) is finer than G-33(d)'s four places of a percent and Appendix B VI.D.2's nine.

### 3.8 Rounding

G-33(d) (R-20) is a separate step on decimals (`BigDecimal`), applied by a caller to a result; the calculations return unrounded values.

## 4. The markets

A market's defaults are the values its bonds take when they are built (requirements R-22). Its option convention and notice days are the defaults for its bonds' own option conventions and styles, not part of the calculation (requirements D-5). Every value is set by `BondMarket.Builder` and `CustomBondMarket.Builder`, so another market is configuration alone. The defaults a market has today (calendars, settlement, roll, price convention, coupon and yield bases, call notice days, option convention) stay; these are added:

The parameters are one immutable value, `MarketConvention`, with a builder, which a market holds and `BondMarket.Builder` and `CustomBondMarket.Builder` set. Its default reproduces the calculation as it was before this feature: the discount time as the yield basis's year fraction, no final-period basis, accrual as the coupon, discounting to the payment date, no days of notice after trade, interest-at-maturity bonds on the market's yield and coupon bases, zeros on the market's yield basis, and no yield `SolverConfig` of its own (`BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG` in a solve, no bounds on a closed-form yield, 3.7). So a market with no convention of its own (`DefaultBondMarket`, a market built from scratch) prices as it did. The first parameter in the table is the **discount time** (`DiscountTime`), the time to a payment: the yield basis's year fraction (`YEAR_FRACTION`) or a number of the bond's coupon periods (`COUPON_PERIODS`, the coupon-period measure of 3.1); the US markets take coupon periods.

| Parameter | US Treasury | US corporate, US agency | US municipal |
|-----------|-------------|-------------------------|--------------|
| Discount time | coupon periods (3.1) | coupon periods | coupon periods |
| Period length E | counted | nominal, 360/M | counted |
| Final-period basis | `SIMPLE` | `SIMPLE` | `SIMPLE` |
| Accrual | the fraction of the coupon period (`COUPON_PERIOD_FRACTION`) | the same | 30/360 ISDA over 360 (`ACCRUAL_DAY_COUNT`) |
| Discount to | the scheduled date | the scheduled date | the scheduled date |
| Notice after trade | 0 | 0 | 1 day |
| Month-end inner day count | none | 30/360 PSA | none |
| Zero-coupon yield basis | bills (original term ≤ 1 year): Appendix B VI (`ActualOverYDayCount`, `SIMPLE_FRACTION`); others: SSCM, periodic, half-years from maturity | SSCM, periodic, half-years from maturity | periodic semiannual, half-years from maturity |
| Interest-at-maturity basis | `SIMPLE` on `IssueDateDayCount` (G-33(b)(i)(A)) | the same | the same |
| Interest-at-maturity accrual compounding | `SIMPLE` (G-33(b)(i)(A)) | the same | the same |
| Yield `SolverConfig` | 1e-12, 200 evaluations, [−0.5, 1.0] | the same | the same |
| Default option convention | `ALL_NEVER` (`US_TREASURY`) | `ONLY_OPTIMAL_CALLS` | `ONLY_OPTIMAL_CALLS` (`US_MUNICIPAL`) |

The inner day counts are the markets' coupon bases' day counts (3.1). The yield's frequency is the coupon frequency (R-09): a bond's yield basis takes the frequency of its coupon schedule when it is built. A bond given a yield basis by the caller uses it as given, with the final-period basis the caller gives it, if any.

## 5. Public API

Added: the coupon-period `DayCount`, the actual-over-y `DayCount`, the issue-date-measured `DayCount` (3.3), the simple-fraction and simple-discount `Compounding`s; `YieldBasisRule`; `FixedCoupon.AmountRule.COMPOUNDED`; `InterestRateBasis`'s final-period basis; `AbstractCoupon`'s accrual day count; the scheduled date of principal payments; `EmbeddedMandatoryTender`; the market parameters of section 4 with their builder setters; `YieldQuote`'s basis; the `SolverConfig` overloads of the bonds' yield methods; `YieldAnalysis`'s redemption price; the G-33(d) rounding class.

Changed: `CashflowPresentValueCalculations`' and `CashflowYieldCalculations`' public methods take the accessor of the date discounted to, and the present value takes the final-period discount function beside the bond's; `DiscountBondYieldCalculations`' take the trade date; `CustomOptionConvention`'s lookup by type, and certain redemptions included under every convention; the option styles' days of notice after trade; the markets' month-end inner day count.

Removed: section 8. Each is recorded in `RELEASES.md`.

## 6. Bugs fixed

In `CashflowPresentValueCalculations`:
- **B1.** The walk reads a cash flow twice, and its index can fall below zero.
- **B2.** It exercises on the option's initial exercise date, not the date being evaluated.
- **B3.** The value at the first exercise date is never discounted to settlement before the cash flows before it are added (section 2's walk values from settlement, which removes the step).
- **B4.** Average life is always zero. It becomes the principal-weighted mean time to the principal payments of the stream valued, in years of the bond's yield basis from settlement.
- **B5.** A coupon paid on an exercise date is in the continuation value the call is compared with but not in the exercise value, and is then dropped on exercise. Both branches now carry it: the continuation in cont_s, the exercise in a(u) (section 2).
- **B6.** The amortizing walk's test of the running value against zero is inverted.

In `DiscountBondYieldCalculations`: the initial exercise date for the evaluated date, and a product where a sum is meant when an exercise redeems part of the notional.

## 7. Tests

Per requirements R-23. Each part has its own tests: the coupon-period day count against positions counted by hand, the compoundings against their formulas, the accrual day count, the issue-date measure. Each market's rules are tested through bonds built in it, through their public methods, with figures from the sources' worked examples (Appendix B Section VI, I.D, and Section II Example A) or worked outside the code from the sources' formulas, each citing its clause and stating its tolerance. For R-21: a callable municipal and a callable Treasury under `ONLY_OPTIMAL_CALLS`, `ALL_NEVER` and a custom convention; a callable bill; a partial call; a continuously callable bond with notice; a pre-refunded bond with an earlier call; a mandatory tender; a bond whose coupon day count is not its market's; a roll convention and a payment calendar a caller gives (the payment dates, and the price through a market that discounts to payment dates); a dirty price convention; a caller's `SolverConfig`; a convention built by configuration for a market that is not a US one. A test shows that a call that is not exercised leaves the price to maturity unchanged.

## 8. What this replaces

Removed: `instrument/MarketYields.java`; the package `calc/convention` (`YieldConvention`, `StreetConvention`, `MsrbConvention`, `TreasuryAuctionConvention`, `TreasuryBills`, `PeriodicPricer`, `DayBasis`, `CouponTerms`, `CouponGrid`, `YieldToWorst`, `Redemption`, `YieldResult`, `YieldNotFoundException`); `BondMarket.getYieldConvention` and its builder setters; every branch in the bonds' yield, price and accrued methods that chose between the engines; `InterestAtMaturityBondYieldCalculations` (its bonds go through the cash-flow present value). The G-33(d) rounding moves to its own class. `USCorporateBondMarket`, `USAgencyBondMarket` and `EmbeddedPrerefunding` stay. `CashflowYieldToWorstCalculations` stays as it is: no bond uses it, and removing it would take away a calculation a caller can use. The earlier version's tests are replaced by section 7's; Appendix B I.D's tests (`FixedCouponBondScheduleTest`) stay.

## 9. The user's answers to the design's questions (2026-11-10)

1. **Municipal short first period:** the prorated coupon the bond pays is priced, with A and E counted in the short period from the dated date (R-17). G-33(b)'s formula applies to it with that coupon.
2. **Zeros:** the calculations match the market convention. Treasury bills (a Treasury zero of an original term of one year or less) use Appendix B VI (3.6); every other zero (Treasury STRIPS, corporate and agency zeros) uses SSCM's periodic convention with a zero coupon, on half-year quasi-coupon periods counted back from maturity, with the final-period basis. The original term is fixed when the bond is built, so each zero has one basis for every settlement date to maturity (requirements D-3); the Treasury market's zero-coupon basis parameter holds both, and a zero takes one when it is built.
3. **Municipal zeros:** semiannual compounding, time in half-year quasi-coupon periods counted back from maturity, a call between them ending a short final period. A municipal discounted security (G-33(c)) is a zero of the municipal market given the G-33(c) basis by the caller.
