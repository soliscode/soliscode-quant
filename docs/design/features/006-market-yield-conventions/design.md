# F-006: Market yield conventions, design

How each rule of [requirements.md](requirements.md) is carried by the parts of the library's calculation, so that the calculation knows nothing about the kind of bond or market. Paths are under `quant-analytics/src/main/java/com/soliscode/quant/`.

Status: Built (#43); section 10 Built (#44); section 11 Built (#45); section 12 Built (#49). Section 8 lists what of the earlier version on `main`, built by #29, this replaces. Where the design left a choice open, the build's readings are marked *Built reading*. Since #74 (F-001 design section 22) the analysis types (`YieldAnalysis` and the others) and the bond's yield and yield-to-worst methods named here are gone: a duration, convexity, redemption date or redemption price is a measure of the pricing engine, on the same calculation, and a bond's yield to worst is `Bond.yieldToWorstFromQuote` or `Measures.YIELD_TO_WORST`. This record of what #43 to #49 built is not rewritten. Since #94 (F-002 design section 12) one class, `Bond`, replaces the bond classes and specs named here (`FixedCouponBond`, `ZeroCouponBond`, `InterestAtMaturityBond`, `AbstractBond`, `FixedRateBond`, `FloatingRateBond`, the municipal ones and the specs). What is said of them holds for a `Bond` of those terms, and F-002's section 12 says where each choice is.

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
- **The option still decides.** An option's `isExercised` keeps its contract, a comparison at the exercise date. The walk gives it the continuation as a value at that date: with cont_s the continuation's present value at settlement, D_ex(s, u) the exercise stream's discount factor from settlement to u, and a(u) the interest the exercise stream pays at u beyond the price (the coupon accrued to u when u falls between coupon dates; the full coupon paid on u when u is a coupon date), the value passed is cont_s / D_ex(s, u) − a(u). cont_s covers the continuation's cash flows from u on, the coupon on u among them, each discounted by the continuation's own basis; cash flows before u are common to both branches and stay out of the test. For a partial call, a(u) and P are both for the portion redeemed, as `isExercised` takes the notional left. Then the option's test against its price P, cont_s / D_ex − a(u) > P, is cont_s > D_ex·(P + a(u)): exactly the comparison of continuation and exercise at settlement, whatever the two streams' bases. The lattice (`CashflowOASCalculations`) calls `isExercised` with its node values, unchanged. (Since #24 the lattice's walk applies this section's rules at each node: [F-007](../007-oas-rate-lattice/design.md) section 5.)
- **The final-period basis reaches the present value** as a second discount function beside the bond's: `presentValueFromCashflows` takes both. The z-spread, a curve-based caller, passes the same function twice, and its results do not change, since discounting directly from settlement equals discounting in steps along a curve. The OAS's lattice path (`CashflowOASCalculations`) does not use the walk and is unchanged. (#24 rewrote it on this walk's rules: [F-007](../007-oas-rate-lattice/design.md).)
- **Interest-at-maturity bonds** go through the cash-flow present value (D-1): their cash flows are one interest payment and the principal (3.3). `InterestAtMaturityBondYieldCalculations` is removed (section 8).
- **Zero-coupon bonds** keep `DiscountBondYieldCalculations` (D-2), changed the same way as the walk: it takes the trade date, gets its exercise dates from `EmbeddedOption.remainingEvaluations` (so notice, defeasance and American dates reach it), exercises on the date being evaluated, and values from settlement.
- **The date discounted to** (D-7) is a parameter of the present value (3.4).
- **The cut-off at settlement.** The buyer receives the cash flows after the settlement date: a coupon (or principal) scheduled on the settlement date is the seller's, and its accrued interest at settlement is zero (A = 0), so it is not in the present value. *Built (#43's review):* the walk took the coupon on the settlement date, which made a clean price settled on a coupon date one coupon too high, in every market, the default one among them. *Built (#46):* `CashflowSchedule.remaining` is the one statement of the cut-off, which the walk uses: each cash flow pending after the settlement date, judged exclusively by its scheduled date (a principal payment's as well as a coupon's), with the notional left after the principal payments that are not, so a partial principal payment scheduled on the settlement date is the seller's in the notional too, and a maturity scheduled after it but paid on it is the buyer's. `ListCashflowSchedule.remainingToRedemption` and `CashflowYieldToWorstCalculations` use the same cut-off, and yield to worst redeems only on exercise dates after the settlement date, as the walk does.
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

Section 10 amends this section: the coupon basis's compounding (10.1) and a coupon day count the caller sets (10.2).

- **Amount.** A regular coupon pays exactly 100·R/M (R-07): its fraction is one coupon period over M. An odd coupon pays R × the coupon's accrual fraction over its period: prorated by the coupon-period measure under SSCM (R-03 to R-06), and R × days / 360 under G-33 (R-17, the 1982 letter).
- **Accrual day count.** A coupon gets an accrual day count beside the day count of its amount, set from the market's accrual parameter (section 4): the coupon-period measure for the street convention, so accrued interest is (A/E)·(R/M); 30/360 ISDA over 360 for municipals, so it is R × days / 360 (R-13), which differs from (A/E)·(R/M) where a period's 30/360 length is not 180. `AbstractCoupon` uses one day count for both today; it takes the accrual day count as an argument, defaulting to the amount's.
- **Accrued interest at a redemption** (R-06). A stream whose redemption date u falls strictly between two coupon dates pays that coupon's accrued interest to u with the redemption: the walk adds the coupon's `accruedInterest(u)` at u, and leaves out the rest of that coupon. A redemption on a coupon date adds none: that date's coupon is paid in full in the stream.
- **Interest at redemption** (R-15). One interest payment from the issue date to redemption on the issuer's day count, accrued on the same, and the principal. The interest paid and accrued follow the accrual rate's basis (`FixedCoupon.AmountRule.COMPOUNDED`): the notional times its accrual factor from the issue date, so a `SIMPLE` basis pays G-33(b)(i)(A)'s (DIR/B)·R·100 and a compounded basis compounds (a 5% rate compounded annually for three years pays 15.7625 per 100). Where the caller gives the accrual no compounding, the market convention's interest-at-maturity accrual compounding is taken (`SIMPLE` for the US markets), else the market's coupon basis's. `MunicipalNote` is built with `MunicipalNote.builder()` (Built, #28; until then its builder's constructor was package-private, and it could not be built from outside its package); an `InterestAtMaturityBond` in the municipal market takes the same basis and is priced the same way. With none given, the yield basis is the market convention's interest-at-maturity basis, a `YieldBasisRule` (a day-count rule and a compounding) made from the issue date and the accrual day count when the bond is built; for the US markets `SIMPLE` (G-33(b)(i)(A)'s 1 + ((DIR − A)/B)·Y) on a day count measured from the issue date: yearFraction(a, b) = (days(issue, b) − days(issue, a)) / B, so that a year fraction from settlement is (DIR − A)/B even under 30/360, which does not add across a month end (31 January to 15 February is 15 days, 15 February to 31 March 46, 31 January to 31 March 60).

### 3.4 The date discounted to (requirements D-7)

Each cash flow has a payment date (`getDate`, adjusted for business days) and a scheduled date (`getScheduledDate`). The present value takes the accessor to discount to (`Cashflow::getScheduledDate` or `Cashflow::getDate`), which the bond passes from its market's parameter (`DiscountTo.SCHEDULED_DATE` or `PAYMENT_DATE`; since #92 also `SCHEDULED_EXCEPT_REDEMPTION`, F-002 R-32). It is used only where a cash flow is discounted; the order of the cash flows and the dates reported stay the payment dates. SSCM, G-33 and Appendix B count to the scheduled date. `FullPrincipalPayment` and `PartialPrincipalPayment` gain the scheduled date they lack today.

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
- **Two redemptions by the issuer on the same date.** *Reading* (no source defines it): where the two are of different kinds, a value does not depend on the order they were added in. A call in whole redeems every bond at its price, so it is decided on what a call in part, or a sinking fund's extra payment, leaves the bond worth, and where it is exercised nothing is redeemed in part. A certain redemption takes place at its price whatever else falls on its date, a put included. *Built reading* (#97): `EmbeddedOption.remainingEvaluations` orders one date's options as certain, the issuer's full, the issuer's partial, the holder's, and the walk goes backward through them. Options of one kind keep the order they were given in, and a value can depend on it: a partial call and a sinking fund's extra payment at different prices, under a proportional portion.
- **Notice** (requirements D-6). An option style's earliest exercise date is the later of its initial exercise date and the trade date plus the market's days of notice after trade (the days after the trade date before notice of a call may be given) plus its notice days; its last notice date, `isRemaining` and its exercise dates count the same days. Notice may be given one day after trade under G-15(c)(iv)(B), and on the trade date where a market has no such rule; the bond gives it to its styles when it is built. An exercise date on or before settlement is not in the walk. *Built readings:* a style's own non-zero days of notice after trade win over the market's (it is the caller's setting, R-21), and the bond gives the market's only to a style with none; a certain redemption takes no days of notice after trade, since its date is set; an American option whose earliest exercise date falls on or before settlement leaves the walk, rather than being exercised at settlement.
- **Ties** report the later date (requirements D-5): an option is exercised only when exercising is strictly better, as `isExercised` decides today.
- **The redemption used is shown** (R-19): `YieldAnalysis` reports the redemption date (`getPriceToDate`, today) and gains the redemption price. *Built reading:* the redemption price is in the units of a call's price, for the bond's original notional (par at maturity for a bond redeemed at par), and zero when no redemption is left.

### 3.6 Zero-coupon bonds, bills and discounted securities (requirements D-2, D-3)

`DiscountBondYieldCalculations` takes the bond's yield basis like the coupon calculation (section 2). A zero takes its market's **zero-coupon yield basis**, a parameter of the market (section 4), when it is built. One basis serves every settlement date to maturity.

- **The bases are the convention's** (requirements R-22). The zero-coupon convention holds the short-term basis itself, a `YieldBasisRule` (a day-count rule, made from the issue date, and a compounding) with its limit on the original term, and the long-term compounding and the quasi-periods' inner day count (by default the market's yield compounding and coupon day count). A zero builds its basis from them; no basis is written into the bond.
- **Treasury bills** (R-11). A new `Compounding`, periodic over whole periods and simple over the fraction: cf(y, t) = (1 + y/M)^n·(1 + (y/M)·φ), n = ⌊tM⌋, φ = tM − n. At semiannual frequency on actual days over y (a new `DayCount`, y fixed from the issue date by VI.D's rule), with T = 2r/y: T ≤ 1 gives 1 + i·r/y (VI.D.1); 1 < T ≤ 2 gives (1 + i/2)(1 + i(r − y/2)/y) (VI.D.2).
- **Discount rate and money-market yield** (R-10, R-12) are bases a yield can be stated in: a new simple-discount `Compounding` (discount factor 1 − d·t) on Actual/360, and `SIMPLE` on Actual/360. A `YieldQuote` may name the basis of its value; a bond's price from a yield quote and its yield from a price, given a quote that names a basis, answer in it, and otherwise in the bond's own basis.
- **Municipal discounted securities** (R-16): the simple-discount compounding and `SIMPLE` on G-33(e)(i)'s 30/360.
- **Other zeros** (section 9): SSCM's periodic convention with a zero coupon, on the coupon-period day count of half-year quasi-coupon periods counted back from maturity, with the final-period basis; municipal zeros (R-18) the same at semiannual compounding with G-33(e)'s 30/360. *Built reading:* the quasi-coupon schedule is built from the issue date to maturity at the zero-coupon frequency, with the market's roll convention, on the convention's period day count (the market's coupon day count by default) and the market convention's period length; the month-end inner day count of section 4 is not substituted, since a zero pays no coupon on a month end. `MunicipalZeroCouponBond` is built with `MunicipalZeroCouponBond.builder()` (Built, #28; until then its builder's constructor was package-private and its `setMarket` threw, so none could be built), and a `ZeroCouponBond` in the municipal market takes the same basis.
- **Solving the new compoundings.** Each new `Compounding` has its `impliedRate`: for the simple-fraction compounding it is the root of its factor, solved for any number of whole periods n (beyond n = 1 by a solve on the factor, or since #69 its logarithm, which is increasing in the rate, to 1e-12 within at most 200 evaluations, throwing `SolverException` if it does not converge; by bisection with Hipparchus's `MathIllegalStateException` until F-001's #69, which solves it by `NEWTON_BISECTION` on the factor's logarithm far from the target and its relative residual near it, with closed-form derivatives; F-001 design section 12.3), and in closed form for n ≤ 1: linear for n = 0, and for VI.D.2 the quadratic's root i = 2c / (−b − √(b² − 4ac)), a = r/(2y) − 1/4, b = r/y, c = (P − 100)/P.

### 3.7 Solver settings (requirements D-8)

Each market convention may give a `SolverConfig` for yields (section 4; the US markets do); a bond's yield methods take an optional `SolverConfig` from the caller in its place. A price no yield within the bounds gives is refused with the solver's `SolverException` (`NO_BRACKET`; Hipparchus's `MathIllegalArgumentException`, `NOT_BRACKETING_INTERVAL`, until F-001's #69) (Hipparchus's, since #30, by the user's decision of 2026-11-16; Commons Math's `NoBracketingException` before). The closed-form yield of an option-free zero is checked against the bounds only where a `SolverConfig` is given, by the caller or by the market convention, through the overloads of `DiscountBondYieldCalculations` that take the trade date (the signatures from before F-006 keep returning the closed form whatever the bounds); `MarketConvention.DEFAULT` sets none (its `getYieldSolverConfig()` is empty), so a yield is solved with `BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG` and a closed-form yield is returned whatever it is, as before F-006. The US markets' accuracy (1e-12) is finer than G-33(d)'s four places of a percent and Appendix B VI.D.2's nine.

### 3.8 Rounding

G-33(d) (R-20) is a separate step on decimals (`BigDecimal`), applied by a caller to a result; the calculations return unrounded values.

## 4. The markets

A market's defaults are the values its bonds take when they are built (requirements R-22). Section 10 amends the table: the US markets' coupon bases (10.1), a caller's coupon day count (10.2) and periods that are not whole months (10.3). Its option convention and notice days are the defaults for its bonds' own option conventions and styles, not part of the calculation (requirements D-5). Every value is set by `BondMarket.Builder` and `CustomBondMarket.Builder`, so another market is configuration alone. The defaults a market has today (calendars, settlement, roll, price convention, coupon and yield bases, call notice days, option convention) stay; these are added:

The parameters are one immutable value, `MarketConvention`, with a builder, which a market holds and `BondMarket.Builder` and `CustomBondMarket.Builder` set. Its default reproduces the calculation as it was before this feature (for coupons, as before #26, section 10.1): the discount time as the yield basis's year fraction, no final-period basis, accrual as the coupon, discounting to the payment date, no days of notice after trade, interest-at-maturity bonds on the market's yield and coupon bases, zeros on the market's yield basis, and no yield `SolverConfig` of its own (`BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG` in a solve, no bounds on a closed-form yield, 3.7). So a market with no convention of its own (`DefaultBondMarket`, a market built from scratch) prices as it did. The first parameter in the table is the **discount time** (`DiscountTime`), the time to a payment: the yield basis's year fraction (`YEAR_FRACTION`) or a number of the bond's coupon periods (`COUPON_PERIODS`, the coupon-period measure of 3.1); the US markets take coupon periods.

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

Removed: `instrument/MarketYields.java`; the package `calc/convention` (`YieldConvention`, `StreetConvention`, `MsrbConvention`, `TreasuryAuctionConvention`, `TreasuryBills`, `PeriodicPricer`, `DayBasis`, `CouponTerms`, `CouponGrid`, `YieldToWorst`, `Redemption`, `YieldResult`, `YieldNotFoundException`); `BondMarket.getYieldConvention` and its builder setters; every branch in the bonds' yield, price and accrued methods that chose between the engines; `InterestAtMaturityBondYieldCalculations` (its bonds go through the cash-flow present value). The G-33(d) rounding moves to its own class. `USCorporateBondMarket`, `USAgencyBondMarket` and `EmbeddedPrerefunding` stay. `CashflowYieldToWorstCalculations` stays: removing it would take away a calculation a caller can use. No bond used it until section 12 (#49), which brings it up to this feature's conventions. The earlier version's tests are replaced by section 7's; Appendix B I.D's tests (`FixedCouponBondScheduleTest`) stay.

## 9. The user's answers to the design's questions (2026-11-10)

1. **Municipal short first period:** the prorated coupon the bond pays is priced, with A and E counted in the short period from the dated date (R-17). G-33(b)'s formula applies to it with that coupon.
2. **Zeros:** the calculations match the market convention. Treasury bills (a Treasury zero of an original term of one year or less) use Appendix B VI (3.6); every other zero (Treasury STRIPS, corporate and agency zeros) uses SSCM's periodic convention with a zero coupon, on half-year quasi-coupon periods counted back from maturity, with the final-period basis. The original term is fixed when the bond is built, so each zero has one basis for every settlement date to maturity (requirements D-3); the Treasury market's zero-coupon basis parameter holds both, and a zero takes one when it is built.
3. **Municipal zeros:** semiannual compounding, time in half-year quasi-coupon periods counted back from maturity, a call between them ending a short final period. A municipal discounted security (G-33(c)) is a zero of the municipal market given the G-33(c) basis by the caller.


## 10. The caller's settings over the convention (requirements D-12, #44)

Built (#44). The user's decisions of 2026-11-10 on #44's audit restore choices that a caller had in the imported code (`7e499bf`) and that sections 3 and 4 took away. The decisions are recorded on #44. Each is made when the bond is built, from the bond's own settings, so the calculation stays parameterized. Where 10 and an earlier section differ, 10 holds; sections 3.3 and 4 and requirements R-07, R-09, R-13 and R-17 point here.

### 10.1 The coupon rate basis's compounding (audit L8)

The coupon rate basis, which coupons accrue on, and the yield basis, which yields are quoted on, are separate. `setCouponRateBasis`, `setCouponDayCount` and `setCouponCompounding` set the first, `setYieldBasis` the second, and `setBasis` both to one value. A fixed coupon's amount follows its coupon rate basis's compounding, as in the imported code. With f the coupon's fraction by its amount rule (3.3), it pays notional × `accrualFactor(R, f)`:
- **Amount rules and f:**
  - `COUPON_PERIODS`: f is 1/M for a regular period, and the accrual fraction for an odd one.
  - `DAY_COUNT`: f is the period's fraction by the coupon day count.
- **Under `SIMPLE`:** `accrualFactor(R, f)` = R·f, today's figures, exactly. `SimpleCompounding` overrides `accrualFactor` (its `double` and `Algebra` forms) to return R·t, not (1 + R·t) − 1, which differs in the last places.
- **Under `PERIODIC` at the coupon frequency:** a coupon pays (1 + R/M)^(Mf) − 1, the imported coupon. That is R/M where f = 1/M exactly (`COUPON_PERIODS`' regular periods, Actual/Actual (ICMA), a 30/360 period of 180 days), and differs wherever f ≠ 1/M. On `DAY_COUNT` with Actual/Actual (ISDA), f is days/365 or days/366, so every coupon compounds, regular ones too: a 5% coupon over 181 days pays 100·(1.025^(2·181/365) − 1) ≈ 2.479199 in place of 2.479452.

The accrued interest is a straight line over the period, as the imported coupon's was (`getCashAmount × accruedPeriodFraction`). With no accrual day count of its own it is the amount times the share of the period accrued, as now. With one, it is the simple accrual R·f_acc(d) scaled by the compounded amount over the simple one, `accrualFactor(R, f)` / (R·f). So it reaches the amount at the period's end where f_acc(end) = f, and under `SIMPLE` the factor is 1, today's G-33(a) and (A/E)(R/M) figures. With R·f = 0 the factor is 1. There is no test of the kind of compounding: the factor is one formula. `AmountRule.COMPOUNDED`, a single interest-at-maturity payment, is unchanged (3.3).

**The markets' coupon bases.** Each US market's default coupon rate basis is `InterestRateBases.US_TREASURY_BOND`, `US_CORPORATE_BOND` or `US_MUNI_BOND` today, all `PERIODIC`: the same values as their yield bases. Their coupons accrue without compounding: "annual coupon rate × number of days accrued / number of days in year" (ICMA Rule 251.1), SSCM's and G-33's 100·R/M and prorated odd coupons. So the markets get coupon bases of their own, on the same day counts and frequency, with `SIMPLE` compounding: `InterestRateBases.US_TREASURY_COUPON`, `US_CORPORATE_COUPON` and `US_MUNI_COUPON`. Their yield bases keep `PERIODIC`.

`DefaultBondMarket` keeps `InterestRateBases.DEFAULT` (Actual/Actual (ISDA), `PERIODIC`, semiannual) as its coupon basis, as in the imported code. So every one of its coupons compounds again, as in the imported code before #26 (ICMA Rule 251.1's simple coupon). Section 4's "its default reproduces the calculation as it was before this feature" holds for coupons as they were before #26. A caller who gives a coupon rate basis with another compounding gets compounded coupons: `setBasis(US_TREASURY_BOND)` gives a Treasury bond a `PERIODIC` coupon basis, so a short first coupon pays (1 + R/2)^(2f) − 1. The `setBasis` Javadoc, whose example is that call, says so. The same holds for a market: `BondMarket.withBasis(b)` and `BondMarket.Builder.setBasis` set the coupon and yield bases to one value, so a US market derived with a `PERIODIC` basis (`US_TREASURY_BOND_MARKET.withBasis(...)`, or one built by configuration, R-22) pays compounded coupons, unlike the market it came from. Their Javadoc says so, and a market wanting simple coupons sets the coupon basis apart (`setDefaultCouponRateBasis`). An interest-at-maturity bond's accrual compounding is the convention's first (3.3, `SIMPLE` for the US markets), so it does not change.

### 10.2 A coupon day count the caller sets (audit L4)

`AbstractCouponBond.Builder.isCouponDayCountGiven()` says whether the caller set the coupon day count since the market's defaults were set: `setCouponDayCount`, `setCouponRateBasis` or `setBasis`, as since #43. A copied bond keeps it (`FixedCouponBond.Builder(FixedCouponBond)`). Today it only decides the month-end inner day count (3.1). With it set, `FixedCouponBond` builds its coupons on that day count, whatever the convention's accrual and discount-time parameters:
- **Amount:** `FixedCoupon.AmountRule.DAY_COUNT`, f by the coupon day count against its reference period (ICMA Rule 251.1), under 10.1's compounding. It replaces `COUPON_PERIODS`' exact R/M.
  - Actual/Actual (ICMA) gives f = 1/M on a regular period.
  - 30/360 gives 180/360 on most semiannual periods, but not all: under 30/360 ISDA a period from the end of February counts 178 or 183 days (3.3), and then pays R·178/360 or R·183/360. That is the user's decision: the day count the caller sets is the one the coupon is counted by.
- **Accrual:** the coupon day count, as the coupon's accrual day count, so the accrued interest reaches the amount at the period's end. It replaces `COUPON_PERIOD_FRACTION`'s (A/E)·(R/M) and `ACCRUAL_DAY_COUNT`'s convention day count (municipal 30/360 over 360).
- **Discount time:** unchanged. The coupon-period measure already counts on the caller's day count (3.1), and the yield basis is the convention's.

A bond with no coupon day count set keeps sections 3.3 and 4.

### 10.3 Periods that are not 1 to 12 whole months (audit N1)

`PeriodicSchedule.couponPeriodDayCount` measures time only in periods of 1 to 12 whole months. A `FixedCouponBond` paying weekly or daily (its period comes from a `Frequency`) cannot be measured in coupon periods. So where its market's convention asks for `COUPON_PERIODS` discount time or `COUPON_PERIOD_FRACTION` accrual, the bond takes the year-fraction path instead, as under `MarketConvention.DEFAULT`:
- the discount time is the yield basis's year fraction;
- the yield basis is the market's default yield basis, or the caller's, with no final-period basis, so R-09's frequency M does not apply;
- the amount is `DAY_COUNT`;
- the accrual is the coupon day count's, or the convention's own day count under `ACCRUAL_DAY_COUNT`.

The choice is made from the schedule's period, a property of the bond, when the bond is built.

The Treasury market's coupon day count, Actual/Actual (ICMA), still refuses a reference period under half a month (the user's decision, #44). Its message now says that such a coupon needs a day count that needs no coupon frequency, such as Actual/Actual (ISDA), and the bond refuses when it is built, not when it is first priced. It computes each coupon's amount once in its constructor, so the coupon's refusal surfaces there.

### 10.4 One payment left: the closed-form yield (audit N2)

`InterestAtMaturityBondYieldCalculations` gave an exact, unbounded yield. Through the cash-flow present value, the yield is solved within a `SolverConfig`'s bounds, by default −10% to 20% to 1e-5. `CashflowYieldCalculations.yieldFromPresentValue` therefore inverts the basis directly when every one of these holds:
- **Cash flows:** every cash flow the walk keeps after settlement (the strict cut-off of section 2, `CashflowSchedule.remaining`) has the same date discounted to, T.
- **Options:** no option has an exercise date in the walk: `EmbeddedOption.remainingEvaluations` under the option convention from the trade date gives none in (s, T], T included, the test the zero-coupon calculation makes (`DiscountBondYieldCalculations`, 3.6). An option exercisable on T would otherwise be decided under the trial discount functions.
- **The basis:** read from the walk, not decided again. The present value with the bond's discount function set to one and the final-period one to zero gives A_b; the other way round gives A_f. Exactly one of them is non-zero, the payment's amount A, and it names the stream's basis.
- **Sign:** A > 0 and PV > 0, each taken with the notional's sign: both are negative for a negative notional (#94).
- **Time:** the basis's year fraction from s to T is positive. Under 30/360 a settlement on the 30th with T on the 31st gives none.

Then y = basis.impliedRate(A / PV, s, T), `InterestRateBasis.impliedRate` being the inverse of its `compoundFactor` (`discountFactor` = 1 / `compoundFactor`).
- **Any condition failing:** both A_b and A_f non-zero, a present value of zero or less (or more, for a negative notional), or no time to T. The yield is solved as before, so a present value of zero or less is refused by the solver with `SolverException` (`NO_BRACKET`; Hipparchus's `MathIllegalArgumentException`, `NOT_BRACKETING_INTERVAL`, until F-001's #69), as now.
- **The order of checks:** "no cash flow after settlement" comes first, so a settlement on T is refused before the closed form. *Built (#54):* it gave 0; the solve now refuses with `IllegalArgumentException` naming `settleDate` when `CashflowSchedule.remaining` is empty, as the z-spread and OAS do, and the zero-coupon yield refuses a settlement on or after maturity.

**Bounds.** The closed-form yield is checked against a `SolverConfig`'s bounds only where one is given, as for zeros (3.7). One outside them is refused with `SolverException` (`NO_BRACKET`; Hipparchus's `MathIllegalArgumentException`, `NOT_BRACKETING_INTERVAL`, until F-001's #69).
- **The mechanism:** `CashflowYieldCalculations` gains `yieldFromPrice`, `yieldAnalysisFromPrice` and `yieldFromPresentValue` overloads with no `SolverConfig`, meaning none given. They solve with `BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG`, and return a closed-form yield whatever it is. The overloads that take one treat it as given.
- **The bonds:** each passes the caller's or the market convention's `SolverConfig` (`marketYieldSolverConfig()`) where there is one. Otherwise it calls the overloads without one, in place of `yieldSolverConfig()`.

This keys on the cash flows, not the kind of bond. So it also makes exact the yield of an option-free coupon bond in its final period. The duration and convexity of `yieldAnalysisFromPrice` come from the present value at that yield, as now.

### 10.5 Notice after trade set to zero (audit L7)

An option style's days of notice after trade are the caller's setting where they set them (R-21), and the market's notice fills only a style with none (3.5). Today a zero reads as none.

**The flag.** `OptionStyle` gains `isNoticeAfterTradeDaysGiven()`, a default method that answers `getNoticeAfterTradeDays() != 0`, today's reading, for other implementations. `AbstractOptionStyle` holds the flag:
- **Set (true):** by the public constructors that take `noticeAfterTradeDays` (`new EuropeanOptionStyle(d, 30, 0)` is given 0), by the builders' `setNoticeAfterTradeDays`, and by `withNoticeAfterTradeDays`.
- **Unset (false):** by the constructors and builders that take none.
- **Carried:** the builders' `build()` and the copies pass it through a constructor that takes it.

**The market's fill.** `OptionStyle` and `EmbeddedOption` gain `withMarketNoticeAfterTradeDays(int)`. `EmbeddedPrerefunding` and `EmbeddedMandatoryTender` override it as they override `withNoticeAfterTradeDays`, returning themselves, so a certain redemption still takes no days of notice after trade (3.5). It sets the days and leaves the flag false, so a built bond's options keep "not given" and take another market's days when reused there. `AbstractBond.withMarketNoticeAfterTrade` calls it, and only for a style whose flag is false. Its default in `OptionStyle` is `withNoticeAfterTradeDays`.

**Equality.** Two styles that differ only in the flag are not equal, since a bond treats them differently; `hashCode` includes it.

### 10.6 `setMarket` resets the option convention and roll (audit N3)

Kept, by the user's decision (#44). The builders' `setMarket` sets the market's default option convention and roll convention over any set before it, or copied from a bond. A coupon bond's builder sets the market's date adjustment the same way, and so, since #45, do the zero's and the interest-at-maturity bond's (section 11.1). A caller who wants their own sets them after `setMarket`. The builders' Javadoc says so, and `RELEASES.md` records it. The imported code's `setMarket` reset the coupon basis the same way.

### 10.7 Tests

Expected figures are worked by hand from the cited rule, with tolerances stated.
- **10.1:**
  - each US market's default coupon basis is `SIMPLE`, and the US convention figures are unchanged. `USTreasuryBondMarketTest`, `USMunicipalBondMarketTest` and `USCorporateBondMarketTest`, which assert the coupon basis is the yield constant, are changed to the new constants;
  - the default market's coupons compound. `DefaultMarketBondTest` (its coupon of 5 × the ISDA fraction, its price, and its "prices as before F-006") and `FixedCouponTest`'s `PERIODIC` Actual/365L stub are reworked to the compounded formula, worked by hand. The default-market curve bootstrap, lattice and OAS tests (`CurveBootstrapCalcTest`, `RateLatticeTest`, `OptionFreeOASAnalysisTest`) are checked; any whose figures move is reworked from an independent figure. `FixedCoupon`'s class Javadoc example is corrected;
  - a Treasury bond with a short first coupon given `setCouponRateBasis(US_TREASURY_BOND)` pays 100·((1 + R/2)^(2f) − 1), and its accrued interest at settlement in that stub is that amount × A / (the stub's days), the straight line over the stub;
  - a default-market bond's odd coupon compounds, as in the imported code;
  - a `CONTINUOUS` coupon basis pays 100·(e^(R·f) − 1).
- **10.2:**
  - a municipal and a Treasury bond with Actual/365 Fixed set, their amounts and accrued interest worked from ICMA Rule 251.1, and the same bonds with nothing set keeping the convention's figures;
  - a municipal bond with 30/360 ISDA set and a period from 28 February.
  - `ConventionSettingsBondTest`'s test of a caller's Actual/365 ("a regular coupon still pays exactly 3") and design section 7's "a bond whose coupon day count is not its market's" are reworked to 10.2's figures.
- **10.3:**
  - a weekly and a daily `FixedCouponBond` in the Treasury market (Actual/Actual (ISDA) set) and in the municipal market: they build, and their prices are worked on the year-fraction path;
  - without the day count set, the Treasury bond is refused when built, and the message names the remedy.
- **10.4:**
  - an `InterestAtMaturityBond` in the default market at −20% and at 50%, its price worked by hand and its yield from that price within 1e-12;
  - a coupon bond in its final period, against G-33(b)(i)(B)(1)'s closed form;
  - a price outside a given `SolverConfig`'s bounds refused;
  - a present value of zero refused by the solver;
  - settlement on T giving 0;
  - a 30/360 year fraction of zero falling back to the solver;
  - an option in the walk falling back to the solver.
- **10.5:**
  - in the municipal market, a callable whose style's constructor gives 0 days of notice after trade, and one whose builder sets 0, keep trade + notice, against one that sets none;
  - a built bond's options reused in the Treasury market take its 0;
  - the equality and hash code of given and unset styles.

### 10.8 Public API and results that change

- **Added:**
  - `InterestRateBases.US_TREASURY_COUPON`, `US_CORPORATE_COUPON` and `US_MUNI_COUPON`;
  - `CashflowYieldCalculations`' overloads without a `SolverConfig`;
  - `OptionStyle.isNoticeAfterTradeDaysGiven()` and `withMarketNoticeAfterTradeDays(int)`, and `EmbeddedOption.withMarketNoticeAfterTradeDays(int)`;
  - `AbstractOptionStyle`'s constructor with the flag;
  - the schedule items on #44: `PeriodicSchedule` open, with a protected constructor, `generatePeriods()` and `adjust(LocalDate)`; `DayCount.yearFractionToYearsMonthsAndDays(double)`; the holiday classes and `BondSpecs` open, `BondSpecs` with a protected constructor.
- **Changed:**
  - the US markets' `getDefaultCouponRateBasis()`, now `SIMPLE`;
  - `SimpleCompounding.accrualFactor`, exactly R·t;
  - `CouponPeriodDayCount.withOwnLengthFirstPeriod`, which takes the first period's end as well (the schedule design, L11);
  - `FixedCoupon`'s amount and accrual under a compounded basis;
  - `OptionStyle` equality;
  - the bonds' yield path with no `SolverConfig` given.
- **Results:**
  - a coupon basis with compounding: every default-market coupon whose fraction is not 1/M; any bond's `setBasis` or `setCouponRateBasis`, and any market's `withBasis` or `setBasis`, with a compounding;
  - a caller's coupon day count in a US market;
  - weekly and daily bonds in coupon-period markets, which now build;
  - the one-payment yield, now exact and unbounded with no `SolverConfig` given;
  - an explicit 0 of notice after trade.

  Each goes in `RELEASES.md`.

## 11. Interest-at-maturity bonds and zeros pay on the adjusted maturity date (#45)

Built (#45). Found by #44's audit: only `FixedCouponBond` adjusted its payments to business days (#27). `InterestAtMaturityBond` and `ZeroCouponBond` paid on the unadjusted maturity date, so a bond maturing on a holiday paid on the holiday. Sections 3.3, 3.4 and 3.6 hold, with this section's dates.

### 11.1 The payment date

- **The bond's date adjustment.** Each of the two bonds has a date adjustment, `getDateAdjustment()`, as a coupon bond has: the one its builder is given with `setDateAdjustment`, else its market's default (`BondMarket.getDefaultDateAdjustment()`) when it is built. The setter and getter go on the builders' `AbstractBuilder` classes, not the `Builder` interfaces. `setMarket` sets the market's default date adjustment, as `AbstractCouponBond.Builder.setMarket` does (section 10.6), so a date adjustment is set after `setMarket`, and a builder made from a bond copies the bond's, which a later `setMarket` replaces with the new market's. The subclasses `MunicipalNote` and `MunicipalZeroCouponBond` take it the same way: their market is always the municipal market, so an adjustment not set is that market's when the bond is built (`MunicipalNote.Builder.setMarket` accepts only that market and sets nothing).
- **The payment calendar** is `FixedCouponBond`'s rule: the bond's calendar, or the market's payment calendar (`BondMarket.getDefaultPaymentCalendar()`) when the bond's calendar is the market's default: SIFMA's for the municipal and corporate markets, the Federal Reserve's for the Treasury market. The rule is cited as `FixedCouponBond` cites it, from 31 CFR 356.30(a) (a Treasury payment due on a day that is not a business day is paid on the next business day); the other markets' payment rule is their date adjustment, `FOLLOWING`.
- **The cash flows.** The payment date is the maturity date adjusted on the payment calendar by the date adjustment. The principal is `new FullPrincipalPayment(paymentDate, maturityDate)`: paid on the payment date, scheduled on the maturity date. The interest-at-maturity coupon accrues from the issue date to the unadjusted maturity date, so its amount and accrued interest are unchanged, and is paid on the payment date; its scheduled date is the end of its accrual, the maturity date. A new `FixedCoupon(FixedRate, LocalDate start, LocalDate end, LocalDate paymentDate, AmountRule)`, on a new protected `AbstractCoupon` constructor of a date range with a payment date, carries it; each refuses a null payment date with a `NullPointerException` naming it. The other date-range constructors are paid on their end date, as before.
- **Constructors.** Each existing constructor that builds the cash flows gains an overload with a `DateAdjustment` after the calendar: `InterestAtMaturityBond`'s two public constructors, `ZeroCouponBond`'s two protected ones, and `MunicipalNote`'s protected one. The existing constructors stay, and take the market's default date adjustment. `MunicipalZeroCouponBond`'s package-private constructor takes it in place.

### 11.2 The date discounted to

The market convention chooses the date (section 3.4, requirements D-7): `DiscountTo.SCHEDULED_DATE`, the US markets', discounts to the maturity date; `PAYMENT_DATE`, the default, to the adjusted date.

- **Interest at maturity.** Its cash flows go through `CashflowYieldCalculations` with the bond's `discountTo()` already, so the coupon and principal are discounted to the date the convention chooses with no other change.
- **Zeros.** `DiscountBondYieldCalculations` takes a maturity date. Each of its methods that takes period dates gains an overload that takes, in place of the maturity date, the redemption at maturity as a `PrincipalPayment` and the date it is discounted to as a `Function<Cashflow, LocalDate>`, the coupon walk's parameter (section 3.4). Only the redemption's dates are read; the amount redeemed stays the notional. Each refuses a null `redemption` or `discountTo` with a `NullPointerException` naming it. In the walk, the redemption's scheduled date is the maturity: it bounds the walk (no cash flow remains for a settlement on or after it, #54), the exercise dates in the walk are those not after it, and it chooses the final-period basis (section 3.2). The maturity stream is discounted from settlement to `discountTo.apply(redemption)`, and so is the closed-form yield's inverse. The redemption date reported and the average life are to its payment date, `getDate()`, as the coupon walk reports them. The overloads that take a maturity date are a redemption paid on its scheduled date, as before. The zero passes its principal and `discountTo()`.
- **Exercise dates.** The zero's walk keeps the exercise dates not after the scheduled maturity, where the coupon walk keeps those not after the last payment date. They differ only for an exercise date between a maturity and a later payment date, which the zero's rule leaves out, since the principal is owed by its scheduled date. The difference is intended; the coupon walk is not changed here.
- **No time to the payment** (*reading*). A date adjustment that moves the payment before the maturity date (preceding, or modified following at a month end) can put the payment on or before a settlement date while the principal is still owed, since it is owed by its scheduled date (`Cashflow.hasOccurred`). Its price discounts to that date as given, a factor of 1 or more, as the coupon walk's does. Its yield: the zero's closed form is taken, as section 10.4's is, only when the yield basis's year fraction from settlement to the date discounted to is positive; otherwise the yield is solved, as an interest-at-maturity bond's is under 10.4, and the solver refuses a present value it cannot bracket (`SolverException` (`NO_BRACKET`; Hipparchus's `MathIllegalArgumentException`, `NOT_BRACKETING_INTERVAL`, until F-001's #69)). At a price equal to the redemption every yield fits, and the solver returns the lower bound of its configuration. Neither returns NaN.

### 11.3 Results that change

- The cash flows of an interest-at-maturity bond or zero maturing on a day that is not a business day on its payment calendar, under a date adjustment that moves it: their `getDate()`, and the redemption date `YieldAnalysis.getPriceToDate()` reports.
- Under every convention, those bonds' z-spread and OAS figures and their quote-free present value (`Bond.presentValue(tradeDate, scenario)`, through the z-spread or OAS), which take the bond's cash flows by their payment dates, as for a coupon bond.
- Under `PAYMENT_DATE`, those bonds' yield-based prices, yields and analytics; the default market's date adjustment is `NONE`, so a default-market bond moves only with a date adjustment set.
- Under `SCHEDULED_DATE`, the US markets, no yield-based price or yield changes.
- **Added:** `ZeroCouponBond.getDateAdjustment()` and `InterestAtMaturityBond.getDateAdjustment()`; `setDateAdjustment` and `getDateAdjustment` on `ZeroCouponBond.AbstractBuilder` and `InterestAtMaturityBond.AbstractBuilder`; the constructors of 11.1 (`InterestAtMaturityBond`, `ZeroCouponBond`, `MunicipalNote`); the `FixedCoupon` and `AbstractCoupon` constructors of 11.1; and the `DiscountBondYieldCalculations` overloads of 11.2.
- **Changed:** the builders' `setMarket` sets the market's date adjustment.

Each goes in `RELEASES.md`.

### 11.4 Tests

Figures are worked by hand outside the code; prices and yields to 1e-10, the convention tests' tolerances (`MaturityOnHolidayBondTest`). Holidays are from 5 U.S.C. 6103 and SIFMA's recommended US bond-market holidays: Independence Day, Wednesday 4 July 2029, is on SIFMA's and the Federal Reserve's calendars.
- **US municipal market** (`SCHEDULED_DATE`, `FOLLOWING`, SIFMA). Both bonds due 4 July 2029 pay on Thursday 5 July 2029, scheduled on 4 July, and `getPriceToDate()` is 5 July; their prices are worked to the scheduled date:
  - a zero issued 5 July 2019, settled 5 January 2026, 1 day (30/360) into the half-year from 4 January, 6 half-years after the one to 4 July 2026: P = 100 v^(6 + 179/180), v = 1/1.02, at 4% (R-18), and the yield from that price;
  - a 4% interest-at-maturity security issued 5 July 2028, settled 5 October 2028, DIR = 359, A = 90, B = 360, at 4.5%: G-33(b)(i)(A)'s P = [(100 + (359/360)·4) / (1 + (269/360)·0.045)] − (90/360)·4.
- **The default market with SIFMA's calendar and `FOLLOWING`**, by configuration (`PAYMENT_DATE`, the default market's yield and coupon bases, `InterestRateBases.DEFAULT`: Actual/Actual (ISDA), periodic, semiannual). The same bonds, with v = 1/(1 + y/2) and t by Actual/Actual (ISDA):
  - the zero settled 5 January 2026 at 4%: P = 100 v^(2t), t to 5 July 2029, against the figure to 4 July, which it is not;
  - the interest-at-maturity bond at 4.5%: P = (100 + I) v^(2t) − AI, t from 5 October 2028 to 5 July 2029, I = 100((1.02)^(2 t_I) − 1) with t_I from 5 July 2028 to 4 July 2029, unchanged by the adjustment, and AI = 100((1.02)^(2 t_A) − 1) with t_A to 5 October 2028 (`FixedCoupon.AmountRule.COMPOUNDED` on the coupon basis).
- **A date adjustment set** (`NONE`) pays on the holiday; a builder made from a bond keeps the bond's date adjustment; and a builder made from a default-market bond with `setMarket` to the municipal market takes `FOLLOWING`.
- **No time to the payment.** In the default market with `PRECEDING` and the Federal Reserve calendar, a zero due Saturday 30 June 2029, paid Friday 29 June, settled 29 June: its price is 100 (a factor of 1 under `PAYMENT_DATE`); its yield from 99 is refused with `SolverException` (`NO_BRACKET`; Hipparchus's `MathIllegalArgumentException`, `NOT_BRACKETING_INTERVAL`, until F-001's #69), not NaN.

## 12. `Bond` offers yield to worst (#49)

Built (#49). Until #49 `CashflowYieldToWorstCalculations` computed yield to worst, but no bond called it, and it lagged the conventions the bonds' yields follow (sections 2 and 3). It discounted every redemption with the yield basis, never its final-period basis (3.2), and always to the payment date (3.4). It solved with a fixed `DEFAULT_YIELD_SOLVER_CONFIG` (3.7), priced on `Scenario.empty()`, had no period grid for a zero (3.6), and paid no interest accrued to a call between coupon dates (3.3, R-06). A certain redemption (3.5) was one candidate among others, so a prerefunded bond could be priced to maturity, after the redemption that is certain. The user's decision (#49, 2026-11-15): `Bond`'s yield to worst goes through `CashflowYieldToWorstCalculations`, brought up to this feature's conventions.

### 12.1 The definition

Yield to worst is the lowest of the yields to each date the issuer may redeem the bond in whole and to maturity, and the price from a yield to worst is the lowest of the prices to those redemptions. The sources:
- G-15's "lower of call or maturity" (sources.md, G-15(a)(i)(A)(5));
- FINRA's "the lower of yield to call (if the bond is callable) or yield to maturity, or so-called "yield-to-worst"" (sources.md, Regulatory Notice 08-52);
- IFT's "Yield is calculated for every scenario. The lowest yield is called the yield-to-worst" (sources.md, the example of 12.6).

**The redemptions** are listed as the walk lists them:
- each evaluation of `EmbeddedOption.remainingEvaluations(options, tradeDate, ONLY_OPTIMAL_CALLS)` dated after settlement whose option is not certain. These are the in-whole calls (`EmbeddedFullCallOption`), remaining and not defeased, each on its exercise dates after notice and notice after trade (3.5, D-6), an American call on its earliest date;
- maturity.

In-part calls and puts are not redemptions to worst, as in G-15(c)'s pricing calls. A certain redemption is not a choice: it is on every path. The calculation takes no option convention: yield to worst fixes which redemptions are tried, so the bond's own convention is not read.

### 12.2 One redemption, valued by the walk

The price to a redemption is the present value walk (`CashflowPresentValueCalculations` through `CashflowYieldCalculations`, or `DiscountBondYieldCalculations` for a zero), with an option set that forces it:
- **To an exercise date d of a call:** the options are a new `EmbeddedFullCallOption` at the call's price (`getPrice()`), European on d with no notice and not defeased, followed by every certain redemption of the bond, valued under `OptionConventions.FIRST_CALL`. It gives the new call `ALWAYS`, includes no other call, and the certain redemptions are exercised whatever it says. A subclass of `EmbeddedFullCallOption` of a caller's own is redeemed at its price as a plain full call, as before; only certain redemptions keep their own type.
- **To maturity:** the options are the certain redemptions of the bond alone, under `ALL_NEVER`.

So each redemption takes every rule the walk applies:
- the final-period basis of a stream whose final period holds settlement, to the call as to maturity (3.2);
- the coupon accrued to a call between coupon dates, paid with it (3.3, R-06); a call on a coupon date pays that coupon in full;
- an interest-at-maturity bond's interest accrued to the call;
- the date discounted to (3.4);
- the notional outstanding, and a call on a principal payment's date (#47, #50);
- the scenario and the settlement cut-off (2, #46);
- for a zero, its period dates (3.6) and its maturity's scheduled date (11.2).

A certain redemption before d is exercised first, as in the walk (D-5), so a redemption after it prices to it, and maturity after it is not reached. No rule is copied: the walk is the one statement of them.

**Price from yield to worst** is the lowest price over the redemptions at the yield. Its analysis is the walk's `YieldAnalysis` for that redemption, whose `getPriceToDate()` and `getRedemptionPrice()` name it.

**Yield to worst from price** is the yield at which the lowest price over the redemptions is the price given, solved once. Each price falls as the yield rises, so the lowest price does too, and its yield is the lowest of the yields to each redemption (3.5).
- **One solve.** The function solved is P(y) = min over redemptions of P_r(y), whose derivative is the derivative of the redemption that is lowest at y. The solver configuration bounds it, as the walk's yield is bounded. A redemption whose yield lies outside the bounds does not refuse the yield to worst: the solve refuses (`SolverException` (`NO_BRACKET`; Hipparchus's `MathIllegalArgumentException`, `NOT_BRACKETING_INTERVAL`, until F-001's #69)) only when the yield to worst itself lies outside them, as `yieldFromPrice` under `ONLY_OPTIMAL_CALLS` does. `SolverException` (`MAX_EVALUATIONS`; `MathIllegalStateException` until #69) propagates, as there.
- **No call.** With no redemption but maturity, the yield is `yieldFromPrice`'s to maturity with no options but the certain redemptions, its closed form for one payment left included (10.4).
- **The analysis** is the price analysis at that yield.

**Ties.** Where two redemptions give the same lowest price, the later is reported (D-5), as the walk reports it. The old calculation reported the earlier.

### 12.3 The calculation's API

`CashflowYieldToWorstCalculations` gains the forms of `CashflowYieldCalculations`, as that class's description sets them out ("Discount functions and the date discounted to"):
- **Cash flows, with the conventions:**
  - `priceFromYieldToWorst` and `priceFromYieldToWorstAnalysis(cashflows, yield, yieldBasis, tradeDate, settleDate, priceConvention, options, scenario, discountTo)`;
  - `yieldToWorstFromPrice` and `yieldToWorstFromPriceAnalysis(cashflows, price, yieldBasis, tradeDate, settleDate, priceConvention, options, scenario, discountTo)`, each with an overload that takes a `SolverConfig` after `scenario`.

  The form without a `SolverConfig` solves with the default configuration and bounds no closed form, as `CashflowYieldCalculations` does.
- **A zero:** the same four, with a `SolverConfig` overload of each that solves. They take the parameters of `DiscountBondYieldCalculations`' redemption form (11.2), in its order: `(redemption, discountTo, notional, yield or price, yieldBasis, tradeDate, settleDate, periodDates, options)`.
- **The existing four** keep their signatures and are the calculation as it was before F-006, as `CashflowYieldCalculations`' forms without `discountTo` are: the yield basis with no final-period basis, payment dates, `Scenario.empty()`, and `DEFAULT_YIELD_SOLVER_CONFIG` given, so a closed-form yield is bounded by it. They go through 12.2 as well.

Each new method refuses a null argument with a `NullPointerException` naming it. A yield with no cash flow remaining after settlement is refused with `IllegalArgumentException` (#54).

### 12.4 `Bond`'s API

Beside each yield-to-maturity method, `Bond` gains its yield-to-worst form, as an abstract method. `AbstractBond` implements it on `getCashflows()` with `discountTo()`, for `FixedCouponBond`, `InterestAtMaturityBond` and their subclasses (`MunicipalNote`). `ZeroCouponBond` overrides it, as `final` as its yield methods, on its principal, `discountTo()` and period dates, for itself and `MunicipalZeroCouponBond`. A class outside the library that implements `Bond` must add the methods.

| Yield to maturity | Yield to worst |
|---|---|
| `priceFromYield(YieldQuote, Scenario)` | `priceFromYieldToWorst(YieldQuote, Scenario)` |
| `priceAnalysisFromYield(YieldQuote, Scenario)` | `priceAnalysisFromYieldToWorst(YieldQuote, Scenario)` |
| `yieldFromPrice(PriceQuote, Scenario)` | `yieldToWorstFromPrice(PriceQuote, Scenario)` |
| `yieldFromPrice(PriceQuote, Scenario, SolverConfig)` | `yieldToWorstFromPrice(PriceQuote, Scenario, SolverConfig)` |
| `yieldFromPrice(PriceQuote, InterestRateBasis, Scenario)` | `yieldToWorstFromPrice(PriceQuote, InterestRateBasis, Scenario)` |
| `yieldAnalysisFromPrice(PriceQuote, Scenario)` | `yieldToWorstAnalysisFromPrice(PriceQuote, Scenario)` |
| `yieldAnalysisFromPrice(PriceQuote, Scenario, SolverConfig)` | `yieldToWorstAnalysisFromPrice(PriceQuote, Scenario, SolverConfig)` |

Each passes what its yield-to-maturity method passes, with the bond's options:
- the quote's trade and settlement dates and value;
- the yield basis: the quote's where a `YieldQuote` names one, else the bond's (`yieldBasisOf`); the caller's in the basis overload;
- the solver configuration: the caller's, else the market convention's, else the default with no bound on a closed form (10.4);
- for a coupon or interest-at-maturity bond, the cash flows, price convention, scenario and the date discounted to;
- for a zero, its principal, notional, period dates and the date discounted to.

Only the option convention differs, as 12.1 says. A bond without options has no redemption but maturity, so its yield to worst is its yield to maturity.

### 12.5 Results that change

For the existing four methods of `CashflowYieldToWorstCalculations`:
- **A call between coupon dates** is paid with the coupon accrued to it (R-06), where it was paid without. A call on a coupon date is paid that coupon, discounted to the call date.
- **A callable interest-at-maturity bond's** call pays the interest accrued since issue, where it paid none.
- **A coupon scheduled on a call date and paid after it** is discounted to the call date, the walk's exercise, where it was discounted to its payment date.
- **An exercise date after the last remaining payment** is not a redemption, as in the walk.
- **A schedule with no principal payment** is priced, where `finalRedemption().get()` threw `NoSuchElementException`.
- **A certain redemption** (prerefunding, mandatory tender) is priced to, never maturity or a call after it.
- **A yield** is refused only when the yield to worst lies outside the solver's bounds, where any redemption's yield outside them refused it. With one payment left and no call, it is the closed form (10.4), where it was solved, within the solver's accuracy of it.
- **On a tie** the later redemption is reported (D-5), where the earlier was.

Otherwise their results are unchanged, a solved yield within the solver's accuracy: the yield to worst is one solve of the lowest price, where it was the lowest of separate solves. **Added:** the methods of 12.3 and 12.4; the abstract methods on `Bond` that an outside implementation must add.

Each goes in `RELEASES.md`.

### 12.6 Tests

Expected figures are worked in Python `decimal` from the periodic formula of SSCM and G-33(b), outside the code, and checked to 1e-10. The published figures are checked at their own rounding.

- **The published example.** IFT, *Introduction to Fixed Income Valuation*, Level I notes, part 4 (sources.md). A 5% semiannual bond with 4 years to maturity at 101.75, callable at the end of year 2 at 102.50, of year 3 at 101.50 and of year 4 at 100. IFT gives:
  - the yield to the first call, 2.6342% a half-year, 5.2684% a year;
  - to the second call, 4.84%;
  - to maturity, 4.52%;
  - yield to worst 4.52%, to maturity.

  The bond is settled on a coupon date (no accrued interest), on 30/360. Tolerances are in decimal yield (0.01 is 1%). The test checks the yield to worst and its redemption (maturity, at 100) to 5e-5. It checks each yield to a call through `yieldFromPrice` on the bond with that call alone under `FIRST_CALL`: the first to 5e-7 a half-year (IFT's 2.6342 is rounded; Python gives 2.634154%), the second to 5e-5. All are also checked against Python's 5.268308%, 4.836919% and 4.516879% to 1e-10.
- **A call is worst.** The same bond at 112: the first call, at 0.230540%; and the price from 2% to the first call, 108.255399. The analysis names the call's date and 102.50.
- **A certain redemption.** The same bond, its calls kept, prerefunded at the end of year 3 at 101.50. At 6% it prices to the prerefunding (98.547631), not to maturity (96.490154, which the old calculation gave), and its analysis names it.
- **A call between coupon dates** pays its accrued coupon (R-06). *Built:* a call on a principal payment's date redeeming the notional before it (a sinking-fund date) is `YieldToWorstNotionalTest`'s (#47), which runs through 12.2.
- **The final period to a call, and notice.** *Built:* one case, an American call in the municipal market tried on its earliest date after notice and notice after trade (D-6), in the final period of its stream, so the stream to it takes the final-period basis, with the coupon accrued to it.
- **Every bond type.** `FixedCouponBond`, `InterestAtMaturityBond`, `ZeroCouponBond`, `MunicipalNote` and `MunicipalZeroCouponBond`:
  - without options, in the default market and the US municipal market (`SCHEDULED_DATE`, a final-period basis), settled in the final period and before it: yield to worst equals yield to maturity in all four methods and their analyses, to 1e-10;
  - with calls: a callable zero with a call between quasi-coupon dates, against Python figures; and, since `InterestAtMaturityBond` takes no options, an interest-at-maturity note's cash flows with a call, through the calculation.
- **Agreement with the walk.** For a bond with several calls, `yieldToWorstFromPrice` and the price from yield to worst equal `yieldFromPrice` and `priceFromYield` under `ONLY_OPTIMAL_CALLS` (3.5). This is a cross-check, not an independent source.
- **The conventions reach yield to worst:**
  - the solver configuration: bounds that exclude the yield to worst give `SolverException` (`NO_BRACKET`; Hipparchus's `MathIllegalArgumentException`, `NOT_BRACKETING_INTERVAL`, until F-001's #69); a deep-discount bond with a near call whose yield is above the bounds still gives the yield to worst;
  - the basis overload, and a `YieldQuote` that names a basis;
  - the date discounted to.
