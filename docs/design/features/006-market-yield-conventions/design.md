# F-006: Market yield conventions, design

How the code meets [requirements.md](requirements.md). Task #29, label `quant::F-006`. Status: Built (#29). Where the code departed from the reviewed design, the text says so.

## 1. Today

Built (before #29). Every bond prices from a yield by discounting each cash flow from settlement with `InterestRateBasis.discountFactor(yield, settle, date)`: periodic compounding over the day count's year fraction (`CashflowYieldCalculations`, `CashflowPresentValueCalculations`, `DiscountBondYieldCalculations`, `InterestAtMaturityBondYieldCalculations`). The US Treasury market's basis is the two-argument `ACTUAL_ACTUAL_ICMA`, which measures time in annual periods from settlement, not in coupon periods; the municipal market's is `THIRTY_360_ISDA` semiannual. Neither follows its market's formula: Appendix B example II.B gives about 99.8387 for a published 99.838183 (#29). Yield to worst is the option engine's backward pass (`OptionConventions.US_MUNICIPAL`), or the explicit `CashflowYieldToWorstCalculations`, kept "for validation". The bonds solve yields with `BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG` (accuracy 1e-5, 20 evaluations, [−0.10, 0.20]). There are no bill yields and no corporate or agency market.

## 2. The shape

Built (#29). A **yield convention** is the formula a market uses to turn a yield into a price for one redemption, and back. The market holds it, and a bond's yield methods use it in place of day-count discounting when the bond's yield basis is its market's default (R-25). Yield to worst is a separate step over the candidate redemptions (R-23), not the option engine.

```mermaid
graph LR
  bond[FixedCouponBond, ZeroCouponBond, InterestAtMaturityBond]
  market[BondMarket.getYieldConvention]
  ytw[YieldToWorst]
  conv[YieldConvention]
  street[StreetConvention]
  msrb[MsrbConvention]
  auction[TreasuryAuctionConvention]
  bills[TreasuryBills]
  bond --> market
  bond --> ytw
  bond -- Treasury zero within a year --> bills
  ytw --> conv
  conv --> street
  conv --> msrb
  conv --> auction
```

The formulas are written over `math.algebra.Algebra<N>`, as the present-value code is, so one formula gives the price as a `double` and, with `DerivativeStructure`, its first and second derivatives in the yield for `YieldAnalysis` (duration and convexity). The bill formulas are too.

## 3. Types

Built (#29). New package `com.soliscode.quant.calc.convention`, `@NullMarked`, with a `package-info.java`; it joins the list in [architecture.md](../../system/architecture.md) section 3. Every type is final or sealed and immutable.

| Type | What |
|------|------|
| `YieldConvention` | Sealed interface, permits `StreetConvention`, `MsrbConvention`, `TreasuryAuctionConvention`. `accruedInterest(terms, settle)` (per 100), `priceFromYield(algebra, terms, settle, redemption, yield)` (clean, per 100) and its `double` form, `yieldFromPrice(terms, settle, redemption, price)`. (The design named them `price` and `yield`; ErrorProne refuses a method named like the contextual keyword `yield`.) |
| `CouponTerms` | Record: annual rate (decimal), payments a year M, dated date, first regular date, last regular date, maturity, end-of-month flag; factories `regular` and `zeroCoupon` (a zero's grid is anchored at whichever redemption date is being priced, §4). A bond's terms are read by the package-private `instrument.MarketYields.couponTerms`, which places the grid as the bond's schedule does: from an explicit first or last regular date, else back from maturity (the schedule's default short first stub). The design had `CouponTerms.of(Bond)`; it lives in `instrument` so that `calc.convention` does not depend on the instruments. The coupon day count the design listed is not needed: an interest-at-maturity bond's basis goes to its formula directly |
| `Redemption` | Record: date and price per 100 (RV) |
| `CouponGrid` | Package-private. R-01 and R-02: the grid of a `CouponTerms` and a redemption date, in scheduled dates; finds the period holding settlement and gives N, A, E, DSC, DFC, Nq, and the DC_i, A_i, DSC_i and NL_i of the odd periods, counted with a `DayBasis` |
| `DayBasis` | Package-private enum: `ACTUAL` (calendar days; E the actual period length; Treasuries, R-09), `THIRTY_360_STREET` (FINRA 11620(b) by `DayCounts.THIRTY_360_ISDA`, but by `DayCounts.THIRTY_360_PSA` for an end-of-month bond, whose periods starting on the last day of February start on the 30th; E = 360/M; R-09) and `THIRTY_360_MSRB` (`DayCounts.THIRTY_360_ISDA`, whose rule is G-33(e)'s; E counted by G-33(e)) |
| `StreetConvention` | SSCM, R-03 to R-10: `US_TREASURY` (`ACTUAL`) and `US_CORPORATE` (`THIRTY_360_STREET`, also the agencies') |
| `MsrbConvention` | G-33, R-17 to R-22 and R-24: `INSTANCE`; static `interestAtMaturityPrice`/`Yield` ((b)(i)(A), (b)(ii)(A)), `discountedPrice` and `returnOnInvestment` ((c)); and the (d) calls `truncatedPrice(double)`, `disclosedYieldPercent(double yield)` (yield in decimal in, percent out), `disclosedAccrued(double accruedPer100, double par)`, each first rounded to G-33(d)(i)'s ten decimal places with `BigDecimal`, then truncated or rounded, so that a computed 101.12999999999998 truncates to 101.130, not 101.129 |
| `TreasuryAuctionConvention` | Appendix B I.D and II, R-11: `INSTANCE`. The case A to G follows from where settlement falls in the grid; `roundedAccruedPer1000` applies I.D.4 |
| `TreasuryBills` | Utility, R-12 to R-14, over `Algebra<N>`: `priceFromDiscountRate`, `discountRateFromPrice`, `investmentRate`, `priceFromInvestmentRate`, `moneyMarketYield`, `daysInYear(issueDate)` |
| `YieldToWorst` | Utility, R-16 and R-23: `priceFromYield(convention, terms, redemptions, settle, yield)` and `yieldFromPrice(…, price)`, each a `YieldResult`; `candidates(maturityDate, options, originalNotional, tradeDate, settle)` lists the redemptions, and `maturityOnly(maturityDate)` the one-candidate list for `yieldFromPrice`, which gives the yield to maturity of SEC 10b-10(a)(5)(ii) |
| `YieldResult` | Record: `yieldRate`, clean price, accrued interest, and the `Redemption` it was computed to (G-15(c)(vi)) |
| `YieldNotFoundException` | Unchecked, `serialVersionUID`: no yield above −M gives the price, or the solver did not converge; names the redemption date and the price, and keeps the solver's exception as its cause (R-08) |

**Markets.** `BondMarket` gains `Optional<YieldConvention> getYieldConvention()`, empty by default. `USTreasuryBondMarket` returns `StreetConvention.US_TREASURY`, `USMunicipalBondMarket` `MsrbConvention.INSTANCE`. Two new markets in `market.us`: `USCorporateBondMarket` and `USAgencyBondMarket`, both `StreetConvention.US_CORPORATE`, with `Markets.US_CORPORATE_BOND_MARKET` and `Markets.US_AGENCY_BOND_MARKET`. Their defaults: the SIFMA calendar; settlement T+1 (SEC Rule 15c6-1 as amended in 2024); yield and coupon basis 30/360 (`THIRTY_360_ISDA`, with R-09's end-of-month rule in the convention) semiannual periodic; call notice 30 days, as the municipal market's (a default only: a bond's call states its own notice); following business day; roll `RollConventions.DEFAULT`; option convention `OptionConventions.ONLY_OPTIMAL_CALLS`; clean prices. `BondMarket.Builder` and `CustomBondMarket` carry the convention, with a setter; a builder made from a market keeps it unless its yield basis is changed (so `withBasis` clears it) or it is set. `AbstractBondMarket`'s `equals`, `hashCode` and `toString` include it.

**Pre-refunding.** A pre-refunded or escrowed bond will be redeemed on a set date at a set price, which `EmbeddedOption.isDefeased` does not say: there a defeased option is one no longer exercisable (`EmbeddedOption`'s constructor, `isRemaining`), which stays its meaning. The design gave `AbstractBond` a `getPrerefunding()`; the code instead adds `option.EmbeddedPrerefunding`, a full call always exercised on its one date, added to a bond like any option (`addOption`). It reaches `YieldToWorst` through the options every bond already carries, and the option engine exercises it too, with no change to the bonds' constructors. `EmbeddedCallOption`'s constructor Javadoc, which says the opposite of the code, is corrected.

## 4. Algorithms

Built (#29).

**Grid (R-01, R-02).** The regular dates come from the bond's terms: from the first regular date to the last, every 12/M months, end of month if the bond's roll is. Quasi-coupon dates extend the grid back from the first regular date and forward from the last. A redemption date off the grid ends a final odd period there (R-02), so a call between coupons and a continuously callable bond's earliest date are priced by R-07.

**Street price (R-03 to R-07).** Settlement in an odd first period: the first coupon and accrued interest by R-05 (short) or R-06 (long), later exponents from Nq + DSC/E. Redemption at the end of the settlement's period: R-04, or R-07's in-period form when that period is odd. Otherwise each payment is discounted by (1 + Y/M)^−t with t = DSC/E + whole periods (R-03), and a final odd coupon and its exponent follow R-07. Accrued interest is subtracted undiscounted.

**MSRB price (R-17 to R-22).** The same grid with G-33(e) day counts and E counted by G-33(e); accrued in the formulas as 100·(A/B)·R. Every coupon is 100·R/M but a final odd one and a long first one, priced as SSCM prices them (R-22: G-33's 1986 interpretation excludes long first coupons); A of the (b) formulas counts from the regular grid's previous date; `accruedInterest` counts by G-33(a), from the dated date in a first coupon. Zeros on a semiannual grid built for each candidate redemption, ending at its date, so R-02 never applies to a zero (R-21; R-15 likewise for Treasury zeros); notes by R-19 with the bond's coupon day count.

**Treasury auction price (R-11).** Appendix B's formulas as printed. A is unrounded unless I.D.4's rounding is asked for; the examples round A and P + A to six places, which the tests' tolerance allows (section 6).

**Yield from price (R-08).** Closed forms where the source gives one (R-04, R-07 in-period, R-12 to R-14, R-19, R-20). Otherwise the price is strictly decreasing in Y on (−M, ∞), so the yield is bracketed: start at [−0.5, 1.0]; while the price at the upper end is above the target, double the upper end (at most 30 times); while the price at the lower end is below it, move the lower end halfway to −M (at most 30 times); then solve with the existing `NewtonRaphsonWithBisectionSolver`, which stays in its bracket, by a new `CONVENTION_SOLVER_CONFIG`: accuracy 1e-10, at most 200 evaluations, enough for bisection alone over the widest bracket (log₂ of 2³⁰·1.5/1e-10 < 70). No bracket, or a solver exception, throws `YieldNotFoundException` with the cause. Hipparchus's Brent solver can replace it when #30 lands, without a change here.

**Yield to worst (R-16, R-23).** `candidates`: an `EmbeddedPrerefunding` among the options, if there is one, alone; otherwise maturity at 100, and for each issuer call that redeems in whole (`isFullRedemption`) and is not defeased, each exercise date from `getExerciseDates(tradeDate)` on or after the day after the trade date plus its notice days (G-15(c)(iv)(B), one rule for scheduled and continuous calls), at its price; for an American-style call, also that earliest date itself. For a yield, the price to each candidate, lowest wins; for a price, the yield to each, lowest wins. Ties go to the earlier date.

**Bonds (R-25).** `FixedCouponBond`, `ZeroCouponBond` and `InterestAtMaturityBond` use the convention when their market has one, their yield basis is the market's default, and they have no put: `priceFromYield`, `yieldFromPrice`, their analyses, `presentValueFromYield` and `accruedInterest` go through the package-private `instrument.MarketYields`, which holds each kind's formula (the convention with `YieldToWorst`'s candidates; a bill's investment rate; G-33(b)(i)(A) on the issuer's day count, B the days of its year) and scales the per-100 figures to the bond's notional. A Treasury zero maturing within a year of issue goes to `TreasuryBills` (R-15). Otherwise today's path runs. OAS, z-spread and the scenario-based option analysis keep their discounting; they see the new accrued interest (R-17) through `presentValueFromPrice`. `InterestAtMaturityBond`'s builder took the yield basis's day count from the accrual day count (`setDayCount`), so a note on its issuer's actual/365 basis lost its market's yield basis; it now takes it from `setYieldDayCount`, as the other bonds do.

## 5. Edge cases and refusals

Built (#29).
- Results are unrounded `double`s; rounding is a separate call (R-11, R-24).
- Refused with `IllegalArgumentException` naming the argument: settlement on or after the redemption date, settlement before the dated date, a negative or non-finite price, a frequency other than 1, 2, 4 or 12, a negative rate. Yields above −M are allowed, negative ones included (G-15's examples have them).
- Settlement on a coupon date: A = 0, DSC = E; that day's coupon belongs to the seller.
- A long odd period of several quasi-coupon periods is covered by R-06's and R-07's sums.
- A bill: `daysInYear` for an issue on 29 February is 366 (R-13).

## 6. Tests

Built (#29). In `quant-analytics/src/test/java/com/soliscode/quant/calc/convention/` and `market/us/`, a `@ParameterizedTest` where a table fits, every row citing its source. The expected figures are literals: from the source where it prints them, otherwise computed outside the code (a hand calculation in Python with `decimal`, its steps written into the test as Appendix B writes its own). No test re-implements a formula in Java to get its expected value, so a misreading of the source cannot pass on both sides.

| Test | Expected figures from | Tolerance and why |
|------|----------------------|-------------------|
| `TreasuryAuctionConventionTest` | Appendix B II.A to II.G, the printed P; I.D's accrued interest (one and two half-years) and its rounding | 1e-6: P is printed to six places, and D to G round A and P + A to six places first, so P may differ by one unit in the sixth |
| `TreasuryBillsTest` | VI.A (98.097500), VI.C (8.042%), VI.D.1 (.080756, 8.076%), VI.D.2 (.082373244, 8.237%); worked: r = 182 and 183 with y = 365 and 366, an issue on 29 February, and the money-market yield | prices 1e-6; the six- and nine-place intermediates 5e-6 (VI.D.1's unrounded value is .0807573); the three-place rates 5e-6 in decimal |
| `StreetConventionTest` | Treasury: Appendix B II.A at issue on a coupon date, where both conventions agree (r = s). Worked: a fractional first period, short and long odd first, odd last in and before the period, a call between coupons, the final period; corporates on 30/360 with FINRA 11620(b)'s day-count table, a 28 February / 31 August end-of-month bond settled on 29 and 30 August and on 27 February, a 28 February / 28 August bond that is not end of month settled on 27 August, and quarterly end-of-month coupons. Microsoft's printed results: `PRICE` 94.63, `ODDFPRICE` 113.60, `ODDLYIELD` 0.04519 | worked 1e-9 (the hand calculation carries 20 digits); Microsoft's 0.005 (two places) and 5e-6 (`ODDLYIELD`'s five) |
| `MsrbConventionTest` | Worked: more than one period, one period or less, a period whose E by G-33(e) is not 180, odd short first settled at issue (A of (b) ≠ 0, accrued 0), a long first, an odd last, interest at maturity on an actual/365 issuer basis, discounted, a zero, a zero in its last half-year and a zero called off the coupon cycle, and G-33(d) on computed values just below a boundary (101.12999999999998) | 1e-9; (d) exact |
| `YieldToWorstTest` | Worked: premium callable to call, discount callable to maturity, declining premium calls, a pre-refunded bond, a defeased call ignored, a partial call ignored, a continuously callable bond, lowest yield from a price | 1e-9 |
| `YieldSolverTest` | Round trips from −1.5 to 6.0, outside the first bracket; a price the widened bracket cannot reach and a final-period price whose closed form would be at or below −M (`YieldNotFoundException`); refused terms; a zero priced on its semiannual grid whatever M its terms carry. The wrapping of a solver exception (`TooManyEvaluationsException`, `NoBracketingException`) keeps the cause by construction, but no monotone price reaches it within 200 evaluations, so no test does | 1e-10 |
| `market.us.USCorporateBondMarketTest`, `market.YieldConventionBuilderTest` | The new markets' defaults, each US market's convention, the convention carried, set, cleared by a new yield basis, and in `equals` | exact |
| `instrument.MarketYieldsTest` | A Treasury note, a corporate bond, a callable and a pre-refunded municipal bond, a Treasury bill and a municipal note, each built in its market and priced by its own methods to the figures above; explicit first and last regular dates and an end-of-month roll; a notional of 1,000,000 with a dirty price (`yieldAnalysisFromPrice` too) and a call priced for that notional; the analysis's derivative against a finite difference; a bond with another yield basis keeps today's result | 1e-9; the derivative 1e-4 (a central difference) |

No test holds a CUSIP or figures copied from EMMA or TRACE (the user's decision, #29). All run in `scripts/verify.sh`.

## 7. What it leaves to other features

The pricing engine (F-001, #34) will hold the yield convention in its pricing context and replace the bonds' yield methods; these tests carry over. #30 replaces Commons Math's `DerivativeStructure` with Hipparchus's. Puts and mandatory tenders (G-15(c)(iv)(C), (D)), variable-rate bonds and sinking-fund average-life yields are outside #29, whose list is the lower of call and maturity; a bond with a put keeps today's path whole.
