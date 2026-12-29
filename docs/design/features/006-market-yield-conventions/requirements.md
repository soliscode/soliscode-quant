# F-006: Market yield conventions, requirements

What the price, yield and accrued-interest calculations must do so that each US bond market's convention is met, and the source each rule follows. Label `quant::F-006`. It serves the first quality requirement of [constitution.md](../../system/constitution.md) section 6, "Price↔yield follows market convention". The design is in [design.md](design.md).

Status: Built (#43); D-12 and design section 10 Built (#44). The code on `main` before #43 was an earlier version of this feature, built by #29, that met the sources' figures with a second calculation engine; this version replaced it (see "The rule" and design.md section 8).

## The rule

Once a bond's cash flows, its option schedule (its embedded options and option convention) and its market convention are constructed, the calculation does not know what kind of bond it is calculating for and does not detect what kind of market convention it has. Each part of the market convention parameterizes the calculation, so that it works for the bond with no special handling. The design is never weakened to pass a test. The user's decisions on how this applies (2026-11-09):

- **D-1. The cash-flow present value is the foundation** of price, yield, duration, convexity and accrued interest for every bond that pays coupons or interest. The calculation (`CashflowPresentValueCalculations`, `CashflowYieldCalculations`) keeps its design; its bugs are fixed.
- **D-2. Zero-coupon bonds** have a yield convention of their own and keep their own calculation (`DiscountBondYieldCalculations`), with its bugs fixed, parameterized by the market convention the same way.
- **D-3. One basis per bond.** A bond's yield basis gives the market's price and yield for any settlement date from today to the day before maturity, so it is not chosen by the settlement date or the time left, and the caller does not have to know which calculation to call. A zero takes its market's zero-coupon basis (D-2).
- **D-4. The final period.** Where a convention discounts the final coupon period differently from the others, the yield basis gives the basis for the final period. The basis does not know dates.
- **D-5. Options are not part of the market convention.** Which redemptions a bond is priced to comes from its embedded options and its option convention only. Where two redemptions give the same price, the later date is reported. A pre-refunding does not stop the issuer calling earlier under a call that is not defeased.
- **D-6. Notice** of a call follows the market's convention, for any bond with embedded options in any market.
- **D-7. Which date a cash flow is discounted to,** its scheduled date or its payment date, is a parameter of the market convention. F-002 R-32 adds a third choice, the scheduled date but for the redemption (Built, #92).
- **D-8. The yield solver** takes its accuracy and bounds from a `SolverConfig`; it is not otherwise changed. Built (F-001, #69; designed in #34): the `SolverConfig` gains a residual accuracy and a method, and every solve stops only when both the root's location and the residual are within their accuracies (F-001 R-27); a solve that does not converge throws `SolverException` (F-001 R-28) ([F-001 design](../001-pricing-engine/design.md) section 12).
- **D-9. Sources.** The rules come from the sources below. Excel's functions are not a source. The figures in the earlier version's tests are not authoritative: expected figures come from the sources' worked examples, or are worked from the sources' formulas outside the code.
- **D-10. Treasury auctions.** The Treasury market's convention is the secondary market's. Appendix B Section II's auction formulas are not carried.
- **D-11. The option walk values from settlement.** The present value with options values each possible redemption's cash flows directly from settlement, each with its own basis (the final-period basis where settlement lies in that redemption's final period), and makes each exercise choice at settlement (2026-11-10). This changes how the walk works, so that the lower of call and maturity is right for every basis.

- **D-12. The bond's own settings win** (2026-11-10, #44). A fixed coupon follows its coupon rate basis's compounding, which is separate from the yield basis; the US markets' coupon bases are `SIMPLE`. A coupon day count the caller sets overrides the market convention for that bond's coupon amounts and accrual; a bond with none set keeps the convention's. Periods that are not 1 to 12 whole months, which the coupon-period measure cannot count, take the year-fraction path. When the cash flows left are one payment and no option is in the walk, the yield is the basis's closed-form inverse. An option style's days of notice after trade set to zero stay zero. Removing or narrowing what a caller could choose is the user's decision (`CLAUDE.md`, "Tasks"). Design section 10.

D-9 and D-10 amend two of the task's acceptance criteria as first written (Excel's printed results and Appendix B Section II among the figures to reproduce).

## Sources

| Market | Source | What it gives |
|--------|--------|---------------|
| US Treasury notes and bonds, US corporates and agencies (the street convention) | J. Mayle, *Standard Securities Calculation Methods* (SSCM), vol. 1, 3rd ed., Securities Industry Association, 1993: its periodic formula as MSRB Rule G-33(b) states it for the municipal market, and its rules for odd coupon periods as given by the user (quoted on the task, 2026-11-09) | Price and yield with more than one and with one coupon period to redemption; odd short and long first periods; odd last periods |
| Day count for corporates and agencies | FINRA Rule 11620(b) ("Basis of Interest") | 30/360 and its table of elapsed days |
| Day count for Treasuries | 31 CFR Part 356, Appendix B ("r" and "s": actual days) | Actual days, the period's actual length |
| US Treasury bills | 31 CFR Part 356, Appendix B, Section VI | Discount price and rate, investment rate for not more than and more than half a year, the year length y |
| Money-market yield | 31 CFR Part 356, Appendix B, Section I.C | "Simple-interest money market yield computed on an actual/360 basis" |
| Confirmations | SEC Rule 10b-10(a)(5)(ii), (a)(6)(iii) | Yield to maturity on a dollar-price trade; yield to maturity also when lower than a yield to call |
| US municipals | MSRB Rule G-33 (a) to (e); its interpretations "Price Calculation for Securities with an Initial Non-Interest Paying Period" (1986) and "Non-Standard Features" (1995); MSRB Rule G-15(a)(i)(A)(5) and its interpretations; the MSRB's 1982 notice on zero-coupon yields | Accrued interest; price and yield for periodic, interest-at-maturity and discounted securities; 30/360; truncation and rounding; the lower of call and maturity; notice; zeros' semiannual compounding |

The verbatim texts, with their URLs, are in [sources.md](sources.md), with SSCM's rules for odd periods as the user gave them. Cited but not quoted there: TBMA *Standard Formulas* SF E.1 (the end-of-February rule of R-07, from the earlier version of this feature), FINRA Rule 11620(b), SEC Rule 10b-10 and Appendix B Section I.C.

## Requirements

Notation (G-33's): R the annual coupon rate (decimal), M the coupon payments a year, Y the yield (decimal), E the days in the coupon period in which settlement falls, A the days from the beginning of that period to settlement, N the coupons from settlement to redemption, RV the redemption value per 100, B the days in the year. The fraction of the settlement's period still to run is (E − A)/E. A **quasi-coupon date** is a date on which the bond would pay a coupon if its coupon periods continued regularly, before its first coupon or after its last; a **quasi-coupon period** runs between two such dates.

### Periodic bonds: the street convention (SSCM)

- **R-01. More than one coupon period to redemption.** P = RV / (1 + Y/M)^(N − 1 + (E − A)/E) + Σ_{K=1..N} 100·(R/M) / (1 + Y/M)^(K − 1 + (E − A)/E) − 100·(R/M)·(A/E). Each payment is discounted at (1 + Y/M) per coupon period, over its distance from settlement in coupon periods.
- **R-02. One coupon period or less to redemption.** P = (RV + 100·R/M) / (1 + ((E − A)/E)·(Y/M)) − 100·(R/M)·(A/E): simple interest over the fraction of the final period.
- **R-03. Odd short first period.** The first coupon is prorated, 100·(R/M)·(days in the odd period / E); it is discounted over the fraction of a period from settlement, as R-01. *Reading:* E is the days of the quasi-coupon period that ends at the first coupon, and accrued interest counts from the dated date (SSCM's text names neither).
- **R-04. Odd long first period.** The period is split into quasi-coupon periods; the coupon accrues across each, 100·(R/M)·Σ (days in each part / days in its quasi-coupon period), and is discounted over the combined fraction of periods from settlement.
- **R-05. Odd last period.** The final period is a fractional period, measured in quasi-coupon periods counted forward from the last regular coupon date. The final cash flow is RV plus the prorated coupon. With settlement in that period it is discounted with simple interest (R-02). *Reading:* with settlement before it, it is discounted over its distance in periods, the odd period counting its fraction, as R-01 (SSCM's "treat it as a fractional final period").
- **R-06. Redemption between coupon dates.** *Reading* (no source defines it): a redemption on a date that is not a coupon date (a call off the coupon dates) ends an odd last period at that date: R-05 applies, and the redemption pays the coupon accrued to that date with the redemption price.
- **R-07. Day counts.** Treasuries count actual days, E the period's actual length (Appendix B). Corporates and agencies count 30/360 by FINRA Rule 11620(b), with E = 360/M; for a bond whose coupons fall on month ends, a period starting on the last day of February starts on the 30th (TBMA *Standard Formulas* SF E.1). A regular coupon pays exactly 100·R/M, unless the caller set the bond's coupon day count, or its coupon basis compounds (D-12, design 10.1 and 10.2).
- **R-08. Yield from price.** The yield is the Y that gives the price, solved within the accuracy and bounds of the `SolverConfig` (D-8).
- **R-09. Yield frequency.** Yields compound at the coupon frequency M (for a bond paying weekly or daily, see D-12 and design 10.3).

### US Treasury bills (Appendix B Section VI)

- **R-10. Discount rate.** P = 100(1 − d·r/360), r the days from settlement to maturity; d = ((100 − P)/100)·(360/r).
- **R-11. Investment rate.** Not more than half a year: i = ((100 − P)/P)·(y/r). More than half a year: the root of P[1 + (r − y/2)(i/y)](1 + i/2) = 100. y is 366 if the year after the issue date contains 29 February, else 365.
- **R-12. Money-market yield.** ((100 − P)/P)·(360/r).

### US municipals (MSRB)

- **R-13. Accrued interest** (G-33(a)): Rate × Par × days / days in year, the days counted "from the previous interest payment date (from the dated date, in the case of first coupons)" to settlement, by G-33(e)'s 30/360, or the issuer's basis for interest paid only at redemption. A coupon day count the caller sets replaces it (D-12, design 10.2).
- **R-14. Periodic interest** (G-33(b)(i)(B)): (2), more than one period: P = RV / (1 + Y/M)^(N − 1 + (E − A)/E) + Σ_{K=1..N} 100·(R/M) / (1 + Y/M)^(K − 1 + (E − A)/E) − 100·(A/B)·R; (1), one period or less: P = (RV/100 + R/M) / (1 + ((E − A)/E)·(Y/M)) − (A/B)·R, per unit. A is counted "from the beginning of the interest payment period", E is "the number of days in the interest payment period in which the settlement date falls", both by G-33(e).
- **R-15. Interest at redemption** (G-33(b)(i)(A)): P = [(RV + (DIR/B)·R·100) / (1 + ((DIR − A)/B)·Y)] − (A/B)·R·100, DIR "the number of days from the issue date to the redemption date" and A from the issue date to settlement, both by the issuer's day count.
- **R-16. Discounted securities** (G-33(c)): P = RV − DR·RV·DSM/B; IR = ((RV − P)/P)·(B/DSM), DSM counted by G-33(e)(i)'s 30/360 unless the issuer's basis is another.
- **R-17. Non-standard periods.** First and last coupon periods longer than the standard period are outside G-33's formulas ("Non-Standard Features", 1995), which leaves them to industry convention: SSCM's R-04 and R-05, with G-33(e)'s day count; an odd coupon's amount is its days of 30/360 interest, R × days / 360 (the MSRB's interpretive letter on securities dated on the 15th of a month, 1982). A short first period is priced by G-33(b), with A and E as R-14 defines them; accrued interest at settlement is R-13's. The short first coupon priced is the prorated coupon the bond pays, with A and E counted in the short period from the dated date (the user's decision, 2026-11-10). A coupon day count the caller sets replaces it (D-12, design 10.2).
- **R-18. Zero-coupon bonds.** Yield on a basis that presumes semiannual compounding (the MSRB's 1982 notice), time in half-year periods counted back from maturity (the user's decision, 2026-11-10).
- **R-18a. Other zeros** (the user's decision, 2026-11-10: the calculations match the market convention). Treasury bills, Treasury zeros of an original term of one year or less, follow R-11; every other zero, in any US market, follows SSCM's periodic convention with a zero coupon, on half-year periods counted back from maturity.
- **R-19. The lower of call and maturity** (G-15(c)). The yield shown is to the lower of the call and maturity dates, over in-whole calls only ("pricing calls"; in-part, sinking-fund and extraordinary calls excluded), declining premium calls each at their price, a continuously callable bond's earliest redemption with notice issued on the day after the trade date, a pre-refunded bond's pre-refunding date and price (G-15(c)(iv)(E)), a mandatory tender's date and price (G-15(c)(iv)(C)), and, for a trade effected on the basis of a yield to put, the put date and price (G-15(c)(iv)(D)); the date and price used are shown. These follow from the bond's options and option convention (D-5); the municipal market's default option convention is the one that takes the lower.
- **R-20. Truncation and rounding** (G-33(d)). Intermediate values to at least ten places; accrued interest truncated to three places and rounded to two; price truncated to three; yield truncated to four and rounded to three. A separate step on decimal values; the calculations return unrounded values.

### All markets

- **R-21. Settings reach the calculation.** Every setting of a bond reaches its price, yield and accrued interest: its option convention and exercise strategies (yield to maturity, to call and to worst), partial calls, notice, coupon day count and compounding (D-12), roll convention, payment calendar, yield basis, price convention and solver settings.
- **R-22. Markets.** Each US bond market's convention is a value made of the parameters above, set on its `BondMarket`; a market for another country or a variant is built by configuration alone.

### Tests and documents

- **R-23. Tests.** Each worked example the sources print is reproduced to the precision it prints, citing its paragraph: Appendix B Section VI, Section I.D's accrued interest, and Section II's Example A, the one whose settlement is on a coupon date, so that the auction and secondary-market prices agree (the others, Examples B and C among those `sources.md` quotes, discount the first fraction with simple interest, the auction rule D-10 leaves out). Every other rule has a test that works its formula step by step, outside the code, for a bond described in the test, citing the formula and stating its tolerance. Tests cover the settings of R-21, including a callable municipal and a callable Treasury under each standard option convention and a custom one, a callable bill, a partial call, a pre-refunded bond, a mandatory tender, a bond whose coupon day count is not its market's, and a market convention built by configuration.
- **R-24. Documents.** `build-and-test.md` says these tests are part of the full verify. `java-conventions.md` says a bond type supports its market's convention through these parameters, not through `calc.convention`. `constitution.md` (its F-006 sources, and F-006's status), `architecture.md` (its package list) and `features/README.md` (F-006's task) agree with this version. `RELEASES.md` records each change in results and API.
