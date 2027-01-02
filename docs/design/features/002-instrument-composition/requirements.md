# F-002: Instruments built from parts, requirements

What the library must do so that an instrument is described by its parts (legs, coupons, principal, schedule, indexation and options), turned into cash flows by one generator, and priced by the engine of F-001 without the engine knowing what kind of instrument it is. Label `quant::F-002`, task #35. The design is in [design.md](design.md); the conventions' sources are in [sources.md](sources.md).

Status: Partly built (#35). Built (#91): the multiplier of R-11, and the negative accrued interest of R-16. Built (#92), as parameters that no catalogue type sets yet: R-30's yield view in the engine, R-31, R-32, R-34's periods of days, R-36, and R-37's rule in the market. Built (#93), in `terms`: R-01 to R-04 for a leg with a maturity and no indexation, R-05 but for the swap, R-06's builders of the terms and their parts, R-08, R-09, R-10 between fixed coupons and none, R-14, R-15, R-16's terms that say zero, and R-17's bullet. Built (#94), in `instrument` and `terms.catalog`: R-06 and R-07 for a bond, R-30's accrued interest of a market's own formula and its simple yield, R-37's settlement amount, R-40 to R-45 for the eight types of the US markets, R-50 for a bond, and R-56 for every bond that the classes of before #94 could describe. Built (#95): R-11 to R-13 in `terms`, R-10 between fixed and floating coupons, R-33, R-53, R-54 for caps and floors, and R-52 for a floater. Built (#96): R-17 but for a swap's notional that is never paid, R-18, R-19, R-20, and R-52 for an amortizing bond and a sinking fund. Built (#97): R-21, R-01 to R-04 for a perpetual leg, R-10 for every change of segment, and R-46's calendar type for the years past a calendar's. Built (#98): R-22 to R-27, R-01 to R-04 for an indexed leg, R-30's uses for an index-linked bond, R-54 for a deflation floor, and R-52 for an index-linked bond. Built (#99): R-05 and R-17 for a swap, R-39, R-55, R-50 and R-52 for a swap, and R-40 to R-45 for the seven types of swap. Built (#100): R-60 and R-61. Built (#101): R-46's calendars of Europe and Israel. Nothing else here is built. "Today" is the code as #35 found it, before #91. Where a rule rests on code that exists, it says so. The numbers R-28, R-29 and R-47 to R-49 and R-57 to R-59 are not used: each group starts on a round number.

## Goals served

- **Goal 3** of [constitution.md](../../system/constitution.md) section 3, a framework for building more instrument types. *Strong means:*
  - the floating-rate note, the amortizing bond, the sinking-fund bond and the interest-rate swap are each built from the public parts, and a test that reads the compiled classes fails when one of them, or the guide's worked example, uses a package that is not exported (R-60);
  - the guide's worked example adds an instrument the library does not have, and runs as a test (R-61);
  - no class of `calc` or `pricing` names a class of the packages that hold terms or instruments (R-04).
- **Goal 4**, uniform analysis in portfolios. *Strong means:* every instrument gives its cash flows through one method with the sign, currency, dates and kind of each (R-50), and answers every measure through `analyze` with a value or one of F-001's typed errors (R-52), so F-005 needs nothing specific to an instrument.

It also carries section 6 of the constitution to the new instruments: price and yield follow each market's convention (R-30 to R-39), and a bond with options gets every analytic (R-52).

## The user's decisions

- **D-1. Today's bond classes go** (2026-12-28). Only the terms-based bond remains. `FixedCouponBond`, `ZeroCouponBond`, `InterestAtMaturityBond` and the municipal classes are removed. Every choice a caller has today survives, and the design maps each one (design section 12).
- **D-2. The catalogue covers every market** (2026-12-28), those whose holiday calendar is not built included, and the calendars are part of the work.
- **D-3. Terms are records** (2026-12-28), with accessors in record style (`coupon()`). Instruments, markets and the engine keep `getX()`.
- **D-4. Currencies.** Every major market's currency is in scope (#61, 2026-11-16).
- **D-5. Out for now** (#23, #35): mortgage-backed and asset-backed securities, convertibles, and defaulted or credit-contingent bonds.
- **D-6. F-006's rule holds.** Once the cash flows, options and convention are built, the calculation does not know what it prices. This feature adds parameters to the one calculation, never a branch for an instrument.
- **D-7. Past a calendar's published years** (2026-12-28) the catalogue goes on with weekends only, marked, through a calendar type of its own (R-46). The regional calendars still refuse those years (F-008 D-5). #90 is the task for calendars that end soon.
- **D-8. Brazil's NTN-B** (2026-12-28) is prorated between the 15ths by business days, as ANBIMA has it: the secondary market's convention, as for TIPS (R-38). The Treasury's calendar days can be set.

## Terms

- **R-01. An instrument is described by an immutable value of typed parts.** The parts are records, compared by value, with no free-form keys. Each family of instruments has its own top-level terms: `BondTerms` holds one leg, options and how the bond is quoted; `SwapTerms` holds two or more legs. No record serves both.
- **R-02. The parts belong to a leg, not to a bond.** A leg has a side (pay or receive), a currency, a notional, a start, a maturity (a date, or perpetual), its coupons, its principal and its indexation. The same leg serves a bond and a swap.
- **R-03. The parts that hold a formula are open.** A caller can write a coupon, a principal pattern, a rate observation or an index reference of their own, by implementing a public interface, and use it in the library's own bond or swap. The generator calls the interface and never tests which implementation it has.
- **R-04. One generator.** One cash-flow generator turns a leg into cash flows, for every instrument. The engine takes its result through `PricingTerms`. `calc` and `pricing` depend on neither the terms nor the instruments.
- **R-05. Invalid terms are refused when they are built**, with an `IllegalArgumentException` naming the part: a coupon segment that does not start on a period end of the one before, where that one pays periodic coupons; a rate step inside a coupon period; repayments that do not sum to the notional, or that are not on a payment date; an option on a leg that has no principal; an indexed leg with no index; a swap whose legs have different currencies, or no two sides.
- **R-06. One builder convention.** Every record of more than three parts that a caller makes, every instrument and every catalogue type has a static `builder()` and an instance `toBuilder()`; setters are named `setX` and return the builder; `build()` validates. A setting the caller leaves out is taken when `build()` runs, from one source: what the catalogue type gives, if there is one and it gives that setting, otherwise the bond's market. A part built alone knows no market, so its builder refuses a setting left out, unless leaving it out has a meaning (design section 2). The terms then hold every setting's value, so they mean the same thing later.
- **R-07. The caller's own settings win** (F-006 D-12) over the market's, when `build()` fills what was left out. `setMarket` resets what it resets today, so a caller sets their own after it (the user's decision, #44; F-006 design 10.6).

## Coupons and schedules

- **R-08. Fixed coupons.** A fixed coupon has a rate, or a rate with dated steps up or down. It has a rule for a regular period's amount (the three of `FixedCoupon.AmountRule`: by day count, the rate over the number of payments, or compounded), a day count for accrued interest that may differ from the one for the amount (Peru, Italy, Switzerland), and a rule for an irregular first coupon: prorated, or paid in full (Brazil, Sweden, Denmark).
- **R-09. Interest at maturity, and none.** A leg may pay all its interest at redemption, simple or compounded, or pay none.
- **R-10. Fixed-to-float and changes of frequency.** A leg's coupons are a list of segments, each with its start, its coupon and its schedule, so the frequency, day count and date adjustment may change with the coupon.
- **R-11. Floating coupons.** A floating coupon is a multiplier times an observed index, plus a spread, between a cap and a floor. The multiplier is applied (Built, #91, in `FloatingRate.getAnnualRate`, which ignored it). The cap and floor act where the terms say: on each day's index, on each day's index plus spread, on the period's rate, or on the coupon.
- **R-12. How the index is observed is a part of its own**, with these from the library:
  - a term rate set a number of business days before the period, or in arrears;
  - an overnight rate compounded in arrears, with a lookback, an observation shift, a lockout and a payment delay, each separate and combinable as the ISDA and ARRC documents define them;
  - the arithmetic average of a rate reset through the period, which `FloatingRate.toAverageFixedRate` does today.
- **R-13. Accrued interest of a floating coupon depends on the settlement date where the terms say so.** The Treasury's floating-rate note leaves out a rate that would take effect in the two business days before a settlement or a payment, or on the payment date itself (31 CFR 356 Appendix B, I.C.2 and I.C.3, and the Treasury's FAQ on the notes).
- **R-14. Schedules.** A schedule has:
  - a period as months or days, so that Mexico's 182 and 28 days are periods;
  - its roll convention, stubs and first and last regular dates;
  - its calendar, which may join several;
  - the adjustment of coupon dates, and separately of the redemption date (India pays coupons after a holiday and principal before it);
  - whether interest follows the adjusted date (Hong Kong's Exchange Fund Notes) or not;
  - a payment lag.
- **R-15. Ex-coupon dates.** A leg may have an ex-coupon rule: a count of calendar or business days before the coupon's scheduled or payment date, whether the date counted rolls back to a business day, and whether the first settlement without the coupon is that date or the next day or business day. A date can be replaced for one coupon. The rule comes from the caller's terms or the market.
- **R-16. The buyer's cash flows and accrued interest follow the ex-coupon date.** From the first settlement without the coupon, the buyer does not get it. Accrued interest is then negative, the interest accrued less the whole coupon, unless the terms say it is zero. Built (#91) in `CashflowCalculations.accruedInterest`, which kept it positive; the terms that say zero are Built (#93), in `LegCashflows.accruedInterest`. *Source:* DMO, *Formulae for Calculating Gilt Prices from Yields*, section 3; settlement on the ex-dividend date itself still carries the coupon.

## Principal

- **R-17. Patterns of repayment.** Bullet; dated amounts; equal instalments; level payments (annuity); a sinking fund; and, for a swap, a notional that is never paid. A repayment may have a price other than par.
- **R-18. Interest is on the notional outstanding**, after every repayment before the period. A price is for the bond's notional outstanding, or its original notional, as its market quotes it.
- **R-19. Sinking funds.** A sinking fund's mandatory payments are scheduled principal. Two rights of the issuer are options, priced by the option models: to meet a payment by delivering bonds it bought, and to pay more than is due. *Source:* the Kentucky Power Company indenture, sections 3.04 to 3.06 ([sources.md](sources.md), part A section 5).
- **R-20. The yield of an amortizing or sinking-fund bond** is on its scheduled cash flows. The caller can ask for the yield to stated maturity instead, which the MSRB's interpretation of 15 August 1989 of Rule G-15 uses for sinking funds. A yield to average life is not offered: the rule names it and does not require it, and no source for its formula was found.
- **R-21. Perpetual bonds.** A leg with no maturity is priced on an infinite stream: exactly on a yield where its payments are level and discounted in regular coupon periods, and otherwise, level payments on any other discount time included, with its last cycle of whole periods and leap years repeated without end. The error of the second is stated (design section 6). A leg whose payments do not repeat is refused, and so are a last segment on a schedule in days, whose periods need not be equal, and a yield whose compounding is not geometric: the stream then has no finite value (simple interest), or has one that repeating a cycle does not give. Its yield is that of the DMO's formula for undated gilts (3rd edition, 2005, pages 17 to 19). With a call, the yield to worst is the lower of the calls' and the perpetual yield. A measure that needs a last date (the redemption date, the lives) is `NOT_APPLICABLE` when the bond is not redeemed.

## Inflation-linked legs

- **R-22. An indexed leg's cash flows are its real cash flows times an index ratio**, taken on the scheduled date, or on the payment date for a unit of account. The parts are the index, the reference (which months' index applies to a day, and how it is interpolated), the base, the rounding, the floor, and when the uplift is paid.
- **R-23. The references the library gives:**
  - daily linear interpolation between two months' index, from a chosen day of the month, over actual or 30-day months (United States, United Kingdom from 2005, euro area, Canada, Japan from the 10th, Sweden);
  - one month's index with a lag and no interpolation (United Kingdom before 2005);
  - the two-quarter average of a quarterly index (Australia);
  - geometric proration between two dates by calendar or business days (Brazil);
  - a unit of account published each day (Mexico's UDI, Chile's UF, Colombia's UVR).
- **R-24. Rounding of the index and the ratio** is a parameter: the decimals, whether truncated first, and the mode, for each.
- **R-25. Floors.** None; on principal only; or on principal and each coupon with a base that only rises (BTP Italia). A floor on principal does not raise the last coupon (31 CFR 356.30(b)).
- **R-26. Uplift** is paid with the principal, or with each coupon (BTP Italia).
- **R-27. Index levels come from the scenario**: published ones and projections. F-002 reads them; F-003 (#36) builds the projection curve. A missing one is `MISSING_DATA`.

## Price and yield in each market

- **R-30. The cash flows behind a quote may differ from those the buyer receives**, and a parameter says how, for any instrument: the flows, the accrued interest inside the formula, and the unit the price is quoted in. Its uses:
  - a real price and real yield, the unit being the index ratio at settlement (TIPS, gilts from 2005);
  - a nominal price on assumed inflation of 3% (gilts before 2005);
  - a price for the outstanding notional of an amortizing bond (R-18);
  - a nominal price on a real yield (Australia, Sweden);
  - accrued interest for settlement on one day count and in the formula on another (Canada);
  - Japan's simple yield;
  - the discount margin of a floater (R-33).
- **R-31. The final period** may have its own day count as well as its own compounding (Australia, New Zealand, Canada and South Africa: simple, actual/365). Whether the rule starts with settlement in the final period or when one payment remains is a parameter (Australia's starts with the first settlement without the coupon before the last, the day after its record date).
- **R-32. Dates in the formula.** Each payment is discounted to its scheduled date, its payment date, or its scheduled date except the redemption (Spain).
- **R-33. Floating-rate notes are quoted on a discount margin**: the coupons are projected at the current index, held flat, and discounted period by period at the index plus the margin. Price and margin are each found from the other. *Source:* 31 CFR 356 Appendix B, section IV; the DMO's formula for floating-rate gilts (1st edition, 1998) has the same form. A simple margin is not offered: no source was read.
- **R-34. Yield compounding** may be on periods of days (Mexico), annual with semi-annual coupons (Brazil, Peru), simple on a broken first period (`SimpleFractionCompounding` exists), or simple to maturity (Japan).
- **R-35. Bills** are quoted on a simple yield, a rate of discount, or a rate that compounds beyond a year, on the day count of their market, through `ZeroCouponConvention` or an ordinary yield basis.
- **R-36. A market's settlement lag may change on a date.** The European Union and the United Kingdom settle at T+1 from 11 October 2027. The trade date chooses the lag.
- **R-37. Rounding for settlement is a separate step** (F-006 R-20), with its rule in the market: the decimals and mode for the price, the accrued interest and the settlement amount. Calculations return unrounded values. A market whose rule rounds inside the formula (Brazil, Mexico) is matched to the tolerance that this leaves, and its test states it.
- **R-38. The TIPS price follows the secondary market's convention** (F-006 D-10), not the auction formula, which discounts the first part-period with simple interest. The two agree when settlement is on a coupon date.
- **R-39. Interest-rate swaps** have no yield or clean price, and their value includes any payment due that is not yet paid, though its period has ended. A swap's value is the sum of its legs' values on the curves; its par rate is the fixed rate that makes the value zero. *Source:* Bianchetti, *Two Curves, One Price*, equations 44 to 65; the conventions' sources are in [sources.md](sources.md), part A section 3.

## The catalogue

- **R-40. Predetermined terms.** The library ships named types of bond and swap for every market of D-2: the currency, coupon and accrual day counts, frequency, date adjustment, calendar, settlement lag, ex-coupon rule, yield convention, quotation, indexation and rounding. The caller gives the individual bond's dates, coupon and amounts. Design section 11 lists them.
- **R-41. Found by name.** Each type has a stable identifier (`GB.GILT`), a constant, and a place in the list of all types. A lookup by an unknown identifier is empty.
- **R-42. A caller can define a type**, with the same builder, and every setting of a type can be overridden for one bond.
- **R-43. Each convention cites its source** in the type's Javadoc and in the type itself.
- **R-44. A convention with no source is not filled in**, and nor is one on which primary sources disagree, unless the user has decided it (D-8). The type names it as not established. `build()` refuses a bond of that type until the caller sets it, naming the setting. Where the user has decided a convention that has no source, the type says so and names the decision (design section 11, `getAssumed()`). A test checks that no type has a value with neither a source nor a decision.
- **R-45. Conventions that vary within a market** (a record date by series in Poland, a deflation floor by loan in Sweden) are named in the type as the bond's own, and treated as R-44 treats them.
- **R-46. Calendars.** Every market of the catalogue has its holiday calendar, to F-008's rules. A calendar taken from yearly tables covers only its years. A long bond's dates pass them, so the catalogue uses such a calendar with weekends only for the years it does not cover, through a calendar type whose name and Javadoc say so. The regional calendars themselves still refuse those years (F-008 D-5).

## Instruments

- **R-50. Every instrument gives its cash flows.** `cashflows(scenario)` gives each one's amount, signed (positive when received), with its currency, scheduled and payment dates, kind and leg.
- **R-51. The instruments specified here** are the bond (fixed, stepped, floating, fixed-to-float, zero-coupon, interest at maturity, amortizing, sinking fund, perpetual, inflation-linked, with or without options) and the interest-rate swap (fixed against floating, and basis). Each is a composition of parts, with no class for each kind.
- **R-52. Every measure is answered** for each of them, under each model, with a value or a typed error. Design section 8 has the table.
- **R-53. Curve shifts move the projections** (this settles F-001 R-24a; Built, #95). Under a shift of the curve, a floating coupon is projected again from its own shifted curve, and known fixings do not move. Inflation projections are held. The effective measures and key-rate DV01 are then given. They stay `NOT_APPLICABLE` where the scenario's rate path cannot be shifted.
- **R-54. Caps, floors and deflation floors** on projected amounts are valued at their intrinsic value, and the result carries a note that says so. F-004 (#37) values them with a model.
- **R-55. A swap reaches the engine** as one schedule of signed cash flows in one currency, discounted on one curve, each floating leg projected on its own. Its yield measures, spreads and lives are `NOT_APPLICABLE`.
- **R-56. Every result stays as it is** for a bond that today's classes can describe: the same price, yield, accrued interest and measures, to 1e-10 per 100 of notional, or bit for bit where the cash flows are built the same way. The exceptions are the fixes of R-11 and R-16, which no library bond reaches today.

## Extension, documents and tests

- **R-60. The check of goal 3.** Built (#100): `InstrumentsUseExportedApiTest`. A test reads the compiled classes of the instruments, the terms and the worked example, and fails on a reference to a package that is not exported (`calc`, `math`, `math.algebra`). It needs no new library or module.
- **R-61. The guide.** Built (#100): `docs/user-guide/how-to/adding-an-instrument.md`, with `AddingAnInstrumentTest`. "How to add an instrument" explains the parts, the open interfaces and the choice between new terms and a new part, with a worked example whose code runs as a test.
- **R-62. Tests.** Each worked example in [sources.md](sources.md) that the source prints and that was reproduced is a test citing it, to the precision printed. Every other rule has a test worked from its formula, outside the code. Each catalogue type has a test of its accrued interest, and of its price and yield where its formula has a source.
- **R-63. Documents.** `RELEASES.md` records each break and each change in results; the constitution, the architecture, the features list and F-001's rules that name F-002 agree with this feature.
