# F-002: Instruments built from parts, design

How the library meets [requirements.md](requirements.md). Label `quant::F-002`, task #35.

Status: Partly built (#35). Built: the multiplier of `FloatingRate` (section 2.1) and the accrued interest from an ex-coupon date (section 2.3), both #91; and, in #92, what section 5 marks Built (the yield view and the exercise scale in the engine, the final period, the redemption's discount date, `DayPeriodCompounding`, the dated settlement lag and the rounding settings), with `Rounding` of section 2.4; and, in #93, the package `terms` with the records of section 2 but `SwapTerms`, the fixed, interest-at-maturity and no-coupon terms of section 2.1, `BulletPrincipal` and the checks of section 2.2, section 2.3, the types of section 2.4 without a reference or cash flows, section 3's generator for a leg with a maturity and no indexation, and `Quotation` with `NOMINAL` of section 5; and, in #94, section 2.5, `formulaAccrual`, `simpleYield` and `SettlementAmount` of section 5, section 9 but for `Swap`, section 11's `BondType` with the eight types of the US markets, and section 12; and, in #95, the floating coupons and their observations of section 2.1, a quotation's own yield basis of section 2.5, `discountMargin()` and the discount margin of section 5, `DISCOUNT_MARGIN` of section 8, section 8.1, and section 8.3's notes; and, in #96, the repayment patterns of section 2.2 but `NotionalOnly`, `OUTSTANDING` and `toStatedMaturity()` of section 5, a settlement amount's unit in the same section, and section 7; and, in #97, section 6, the perpetual leg of sections 2 and 3, and section 11's `WeekendsBeyondCoverage`; and, in #98, the rest of section 2.4, the indexed leg of section 3, the indexed views of section 5 and the deflation floor of section 8.3; and, in #99, the swap: `SwapTerms` of section 2, `NotionalOnly` of section 2.2, `ForwardRatePath.startingAfter` of section 8.1, section 8.2, the swap's column and `PAR_RATE` of section 8, `Swap` of section 9, and section 11's `SwapType`, its seven types and `SwapMarket`; and, in #100, sections 14 and 15; and, in #101, section 11's calendars of Europe and Israel. Every section is Designed unless it says Built. "Today" is the code as #35 found it, before #91: the bond classes it names went in #94.

## 1. The shape

```mermaid
graph LR
  type[BondType, SwapType: the catalogue]
  terms[BondTerms, SwapTerms]
  leg[Leg: coupons, principal, indexation]
  gen[CashflowGenerator]
  sched[LegCashflows]
  inst[Bond, Swap]
  pt[PricingTerms]
  eng[PricingEngine]
  type --> terms
  terms --> leg
  leg --> gen
  gen --> sched
  terms --> inst
  sched --> inst
  inst --> pt
  pt --> eng
```

An instrument is two things: its terms, which are data, and an implementation of `Priceable`, which turns them into `PricingTerms`. The engine sees only the second.

### 1.1 Packages (R-04)

| Package | Holds | Uses |
|---------|-------|------|
| `com.soliscode.quant.terms` (new, exported; Built, #93, with what the status above names) | the records, the open part interfaces and their library implementations, `BondSettings`, `CashflowGenerator`, `LegCashflows` | layers 1 to 11 of [architecture.md](../../system/architecture.md) section 3, `pricing` included, for `YieldView` |
| `com.soliscode.quant.instrument` (kept, exported; Built, #94; `Swap`, #99) | `Instrument`, `Bond`, `Swap`, `AbstractInstrument`, `InstrumentCashflow`, `CashflowKind`, `SettlementAmount` | `terms`, `terms.catalog` |
| `com.soliscode.quant.terms.catalog` (new, exported; Built, #94; the swaps, #99) | `BondType`, `BondTypes`, `Source`, `TermsSetting`, `SwapType`, `SwapTypes` | `terms`, `market.catalog` |
| `com.soliscode.quant.market.catalog` (kept) | `Markets`, and the new `EuropeanBondMarkets`, `AsiaPacificBondMarkets`, `AmericasBondMarkets`, `AfricaMiddleEastBondMarkets`, and `SwapMarkets` (Built, #99; the regions' are Designed) | `market`, `time.calendar.catalog` |

The layers become: ..., `calc`, `pricing`, `terms`, `terms.catalog`, `instrument`, `model.termstructure`. `Bond.builder(BondType)` is why the catalogue sits below `instrument`. No package is in a cycle, which soliscode-parent's `noPackageCycles` checks. `instrument.spec`, `instrument.spec.us`, `instrument.spec.us.municipal`, `instrument.us` and `instrument.us.municipal` go (section 12).

`calc` and `pricing` cannot name `terms` or `instrument`: either use would close a cycle and fail that rule. So R-04 is held by a gate that exists.

## 2. The terms

All are records in `terms`, immutable, `@NullMarked`, with lists copied on construction. A part that may be absent is an `Optional` component. Each compact constructor checks its own parts (R-05). A builder's `build()` fills the settings left out (section 2.5) and then calls the constructor, so a record made either way is checked the same.

```java
public record Leg(Side side, Currency currency, double notional, LocalDate startDate, Maturity maturity,
        List<CouponSegment> coupons, PrincipalTerms principal, Optional<IndexationTerms> indexation) { }

public enum Side { RECEIVE, PAY }

public sealed interface Maturity {
    record Dated(LocalDate date) implements Maturity { }
    record Perpetual() implements Maturity { }
}

public record CouponSegment(LocalDate startDate, CouponTerms coupon, ScheduleTerms schedule) { }

public record BondTerms(BondMarket market, Leg leg, List<EmbeddedOption> options, Optional<InterestRateBasis> yieldBasis,
        PriceConvention priceConvention, Quotation quotation, Calendar settlementCalendar, Offering offering) { }

public record SwapTerms(Market market, List<Leg> legs, Calendar settlementCalendar) { }

public record Offering(double price, OptionalDouble yield) { }
```

- **Side.** A bond's leg is `RECEIVE`: the terms describe what the holder gets. `BondTerms` refuses a `PAY` leg. A short position is the portfolio's quantity (F-005). A notional may be negative, as it could before #94, and then every amount and price has its sign. It is the bond of positive notional paid the other way: the engine exercises its options where the other's are exercised, and its yields, spreads, lives and worst redemption are the other's. An option's price, and the amount of a partial call, are sizes on both, and are paid with the notional's sign, so a negative one is refused (the user's decision, #94); an `EmbeddedOption` is asked by the sizes, so one of a caller's own needs nothing for it (Built, #94: until then the options of a negative notional were not exercised, but for a zero's put or certain redemption, which was paid with the wrong sign; and the redemption price of a coupon bond, and every average life, was 0). A notional of 0, or one that is not finite, is refused.
- **Maturity** is sealed: a third kind would change the generator, so it is not an extension point.
- **Start date.** It is the date interest accrues from. `Bond.getFirstSettleDate()` returns it, as today's builders set both with `setFirstSettleDate`.
- **Settlement calendar.** The instrument's own calendar for counting settlement, by default the market's. The coupon dates have the schedule's calendar. `setHolidayCalendar` sets both, as it does today (section 2.5).
- **Which curve.** A leg holds no curve name. A floating coupon names its index, whose rate path is a scenario factor. The discount curve is the context's or the market's (`Market.getDiscountCurveSymbol()`, Built), one for the instrument. F-003's `CurveSet` can supply both under those symbols without a change here. The proposal on #35 to name curves on the leg is answered this way: a leg's index symbol names its projection, and one instrument in one currency has one discount curve.
- **Segments.** The first starts on the leg's start date. Each later one starts on a date where the one before it, running to maturity, would have had a period end. It is refused otherwise. A segment without periodic coupons (`CouponTiming`, section 2.1) has no such dates, so the next one may start on any date before maturity: a bond that pays nothing for five years and then a coupon.
- **What is checked where (Built, #93).** Each record checks what it can see alone. A rule that needs the dates (a segment's start, a rate step inside a period, a repayment on no payment date or paid on another, repayments that do not sum to the notional, a full first coupon on a long first period, a schedule that does not fit the leg's dates, an ex-coupon date on or before its accrual's start or after its end, an ex-coupon replacement for a date with no coupon) is checked by `Leg`'s compact constructor, which generates the leg's real cash flows once and drops them. So a `Leg` that exists generates, and `generate` does the work a second time: a 30-year daily leg makes its 10,958 coupons twice. A record cannot keep them, and a cache is not worth its state. A perpetual leg is checked so too (#97), and so is an indexed one (#98), by its real cash flows: no level of the index is read.
- **Builders (Built, #93).** `Leg`, `ScheduleTerms`, `ExCouponRule`, `FixedCouponTerms`, `IndexationTerms` and `BondTerms` have one (R-06). `CouponPeriod`, `PrincipalPeriods` and `LegCashflows` have none, since the generator makes them. A part's builder knows no market, so it refuses a setting left out with `IncompleteBuilderException`, naming it, but for those whose absence has a meaning: no regular date, no ex-coupon rule, no replacement, no indexation, no lag, no roll back, interest on the unadjusted dates, `StubConvention.DEFAULT`, the redemption's adjustment (the coupon's), the amount rule (`DAY_COUNT`), the first coupon (`PRORATED`), and the accrual after the ex-coupon date (`NEGATIVE`, R-16). `BondTerms.builder()` takes a leg already made, and fills the market, the price convention, the quotation, the settlement calendar and the offering price by section 2.5. The defaults of section 2.5 that read or make the leg's parts, the yield basis and the offering yield among them, are #94's: until then those two stay empty where the caller set none.

### 2.1 Coupons (R-08 to R-13)

```java
public interface CouponTerms {
    InterestPayment coupon(CouponPeriod period);
    default CouponTiming timing() { return CouponTiming.PERIODIC; }
    default void checkSchedule(ScheduleTerms schedule) { }                    // throws where the two don't go together
    default Optional<LocalDate> repeatsFrom() { return Optional.empty(); }   // for a perpetual leg (section 6; Built, #97)
}

public enum CouponTiming { PERIODIC, AT_MATURITY, NONE }

public record CouponPeriod(SchedulePeriod scheduled, SchedulePeriod accrual, Optional<ExCoupon> exCoupon,
        List<LocalDate> regularDates, boolean first, boolean last) { }

public record ExCoupon(LocalDate firstWithout, ExAccrual accrual) { }
```

`timing` says which periods the generator asks for: the schedule's, one from the segment's start to its end, or none. It is how `InterestAtMaturityTerms` and `NoCoupon` differ from the rest with no test on their type (section 3). `scheduled` is the schedule's own period, on unadjusted dates, which rate steps and ex-coupon rules are read against. `accrual` is the period interest accrues over: the same dates, or the adjusted ones where interest follows them (section 2.3), and its adjusted end date is the payment date, lag included, which `paymentDate()` returns. The leg's first day is not adjusted, so a rule that moves the first period's end back before it leaves that period empty, from the end to the end, and not inverted (#98). A coupon is made of it, but for a full first coupon, which `FixedCouponTerms` makes from the start of the reference period (below); the `CouponPeriod` keeps the leg's own dates. `exCoupon` is the first settlement without the coupon and what accrues from it, and `exCouponDate()` the date alone. `regularDates` are the starts and ends of the segment's regular periods, one list that its periods share, which `toString` counts and does not print. `first` and `last` are the leg's. `CouponSegment` calls `checkSchedule`, so that a coupon refuses a schedule it cannot be paid on whatever the dates turn out to be.

`CouponTerms` is open (R-03). The generator calls it once for each period. `InterestPayment` (Built) already takes the scenario and the notional outstanding when asked for its amount, so a coupon needs to know neither when it is made. The generator checks what it is given: a coupon that is not scheduled on the accrual's end, not paid on `paymentDate()`, or not ex on `exCouponDate()`, or that accrues from or to another day than its period does, is refused, naming `coupon`, so a caller's own coupon cannot leave the terms' dates. A coupon at the start of the leg may accrue from an earlier day, as a full one does; one after a segment with no coupon may not, so a full first coupon there is refused where its period is short. A coupon that is certain must have a finite amount, and interest under the amount rule `COMPOUNDED`, which interest at maturity has, whatever the basis, and under the others where the basis's compounding is not simple interest, a rate that `InterestRateBasis.allowsRate` takes over all of it, naming `rate` or `rates`: at −150% compounded annually the payment after two years is a number and the interest accrued after one and a half is not. A basis whose compounding reads its frequency (`PERIODIC`, `SIMPLE_FRACTION`) needs one of at least once a year: at `Frequency.AT_MATURITY` its interest would be nothing, or not a number, so the terms refuse it when they are made, naming `basis`. The basis's day count must measure every period, also where the amount rule does not use it, since the accrued interest does unless it has a day count of its own (Built, #93). The library's implementations (Built, #93, but for `FloatingCouponTerms`, #95's):

| Record | Makes |
|--------|-------|
| `FixedCouponTerms(List<RateStep> rates, InterestRateBasis basis, AmountRule amountRule, Optional<DayCount> accrualDayCount, Optional<DayCount> oddPeriodDayCount, FirstCoupon firstCoupon)` | `FixedCoupon`, with the step in force at the period's start. A step inside a period is refused. With no accrual day count the coupon has its own accrual (section 2.5). `oddPeriodDayCount` (Built, #94) is the day count of an odd period's amount under `COUPON_PERIODS`, where it is not the accrued interest's, and is refused where the coupon would not read it. `FirstCoupon` is `PRORATED` or `FULL` |
| `FloatingCouponTerms(IndexedRate rate, InterestRateBasis basis, RateObservation observation)` (Built, #95) | `ObservedCoupon`, new in `terms` |
| `InterestAtMaturityTerms(double rate, InterestRateBasis basis)` | one `FixedCoupon` over the life |
| `NoCoupon()` | nothing. The generator asks for no period |

`FixedCoupon` (Built) already takes a day count for its accrued interest apart from its rate's, an ex-coupon date and an amount rule, in one constructor. It has one more, the same without the day count (Built, #93): a coupon of its own accrual with an ex-coupon date and an amount rule, which a coupon with no accrual day count and interest at maturity with an ex-coupon date both need. And one more, with the day count of an odd period's amount beside the accrued interest's (Built, #94). The existing ones do not change.

**Rate steps.** `RateStep(LocalDate startDate, double rate)`. They are in order of date, and the first is in force from its date: a coupon period that starts before it is refused. `RateStep.always(rate)` starts at `LocalDate.MIN`. A step is compared with the unadjusted period, so an adjusted accrual date never puts it inside one.

**A full first coupon** (Brazil, Sweden, Denmark) is the coupon of the whole regular period that the short first period is part of: its accrual runs from that period's start, before the leg's, to the coupon's own accrual end, and its amount and accrued interest are a regular coupon's. So the first buyer pays the interest accrued from that date, as Danmarks Nationalbank says: the coupon "covers an interest period of one year, adjustment being made on sale for accrued interest". Settlement before the leg's start, but after that date, has accrued interest too. It does nothing to a regular first period. On a long one it is refused, naming `firstCoupon`: the sources speak only of an issue inside a period.

Built (#95), from here to the end of this section: `IndexedRate(Symbol<RatePath> index, double multiplier, double spread, Optional<Double> cap, Optional<Double> floor, LimitLevel limitLevel)`. `LimitLevel` is `INDEX_DAILY`, `RATE_DAILY`, `PERIOD_RATE` or `COUPON` (R-11). The period's rate is `multiplier × observed + spread`, limited at the level named. `COUPON` limits the period's amount, as Italy's CCTeu sets a negative coupon to zero. It gives the amount `PERIOD_RATE` gives, and is a level of its own because the terms state it on the amount. The two daily levels act on each rate that is observed: `INDEX_DAILY` on the index, and `RATE_DAILY` on multiplier × index + spread. Under `RATE_DAILY`, multiplier × index + spread is limited, and where a limit is reached the rate observed is (limit − spread)/multiplier. The comparison is of the rate and not of the index, since a negative multiplier would make a floor on one a cap on the other. So the spread stays outside the averaging and is never compounded: with `SIMPLE` averaging that is the sum of the limited daily rates, as the Treasury's note is, and the ARRC lists this level for simple averaging alone. So a multiplier of 0 is refused, and so is a cap below the floor, or a number that is not finite. Two public methods do the arithmetic, so that a caller's own observation limits as the library's do: `limited(double index)`, one observed rate under a daily level, and `rate(double observed)`, the period's rate, limited where the level is `PERIOD_RATE` or `COUPON`.

```java
public interface RateObservation {
    double periodRate(BenchmarkRates index, IndexedRate rate, InterestRateBasis basis, CouponPeriod period);
    default double accruedRate(BenchmarkRates index, IndexedRate rate, InterestRateBasis basis, CouponPeriod period,
            LocalDate settleDate) { return periodRate(index, rate, basis, period); }
    default LocalDate observedFor(LocalDate settleDate) { return settleDate; }
    default LocalDate lastObserved(LocalDate settleDate) { return settleDate; }
}
```

`accruedRate` is the annual rate that applies from the period's start to settlement. The coupon multiplies it by the elapsed fraction. `basis` is the coupon's own: its day count is the weight of each day, n_i/B, and the length of the period, d/B, below. `observedFor` is the date that an observation starting on the settlement date would read first, the current index, and `lastObserved` the last date whose own rate a discount margin reads (section 5). Implementations:

- `TermRateObservation(int fixingLag, Calendar calendar, FixingTime time)`: the index at the lagged start (`IN_ADVANCE`) or end (`IN_ARREARS`) of the period, `fixingLag` business days before it. With a lag of 0, a date that is not a business day takes the business day before. `observedFor(s)` is the same lag before s.
- `OvernightObservation(Averaging averaging, AccrualDays days, int lookback, int observationShift, int lockout, boolean lockoutBeforeSettlement, Calendar fixingCalendar)`, `Averaging` being `COMPOUNDED` or `SIMPLE`. `AccrualDays` is `BUSINESS_DAYS`, one rate for each business day weighted by the calendar days n_i to the next (SOFR, SONIA, €STR and TONA), or `CALENDAR_DAYS`, the rate in effect on each calendar day with a weight of 1, which a rate that can change on a weekend or a holiday needs. The compounded rate is `[Π(1 + r_i·n_i/B) − 1]·B/d` (ISDA, 2021). An average divides by the sum of the days' weights, which on a 30/360 day count need not be the period's length, and so does a compounded rate with a daily limit: a rate at its limit every day is at its limit over the period. With a lookback, `r_i` is the rate `lookback` business days earlier and the weights are the interest period's. With a shift, the rates and the weights are the shifted period's, both of whose dates are moved that many business days earlier. The two may be used together, and then the rates of the shifted period are taken `lookback` business days earlier again. That combination is this library's own: ISDA and the ARRC describe one or the other, and what they call a five-day lookback with an observation shift is a shift of 5 and a lookback of 0. The Javadoc says so. Where a shift moves a period's start and a settlement a day or two later to one date, over a weekend, the rate is the one that date takes, its lookback included: of the business day `lookback` days before it. A rate for a day that is not a business day, with `BUSINESS_DAYS`, is that of the business day before it, and a lookback is counted from that business day: with a lookback of 1, a period that starts on a Saturday starts with Thursday's rate. `lockout` is the number k of business days at the period's end whose own rate is not used: they take the rate of the business day before them, and 0 is none. With `CALENDAR_DAYS` the k days are still business days of `fixingCalendar`, and every calendar day from the first of them to the period's end, the end included, takes the rate in effect on the calendar day before it. The end is the next period's first day, so a period's first day takes the rate that the lockout before it held, the leg's first day included. ISDA counts s = k + 1, the day whose rate is held included, so its s of 1 is no lockout ([sources.md](sources.md), part A section 2.3). Terms are converted by the last day whose rate is used, and the Javadoc shows how: the ARRC's rate cut-off two business days before payment is k = 1. The days are those on which a rate takes effect. The Treasury's note has k = 2, and its path dates each rate by the calendar day after its auction, when it takes effect: an auction "whose rate becomes effective during the lockout period will be excluded" (the Treasury's FAQ), and the change comes on the first day after the period (31 CFR 356 App. B, I.C.3), which is the day after the payment: example C's table 2 has the dated date, 31 July 2012, at the rate of the auction on the 23rd, not of the one on the 30th, and the Treasury's published accruals show the same for the payments of 30 April and 31 July 2025 (sources.md, part A section 2.1). It is `SIMPLE` with `CALENDAR_DAYS`, since interest accrues "for a particular calendar day" at the latest auction before it (I.C.3). Two tests, their accruals added up by hand day by day:
  - payment on a Thursday, with auctions on the Friday before, the Monday and the Tuesday: Saturday to Wednesday accrue at Friday's rate, Saturday and Sunday included, and the other two are left out;
  - an auction on a Monday before a Tuesday holiday, outside a lockout: Tuesday accrues at the new rate.

  A test has five business days with five rates: k = 1 uses the fourth day's rate twice, k = 2 the third day's three times, and k = 0 each once. The payment delay is the schedule's, not the observation's.

  Accrued interest to a settlement date inside the period is the same calculation over the days before it. `lockoutBeforeSettlement` applies the k days before settlement too, and a lockout at the period's end stays where it is: a settlement inside it takes the earlier of the two held rates. The rate that a lockout holds is the index's own on that day, whether or not an earlier lockout left it out: for a settlement on 2 May 2025, two business days after a payment, the held day is 29 April, and its rate is that of the auction of 28 April, which was not held in the two days before the settlement (I.C.3). The period's first day, 30 April, still takes the rate that the lockout before the payment held. So the accrued interest is the one that the Treasury publishes for those days, and a test has it. `observedFor(s)` is s, moved by the shift and the lookback, or, where there is a lockout before settlement, the date whose rate that lockout holds. `lastObserved(s)` is then that same date, and otherwise s. The rule for a settlement date is I.C.3's, and IV.A says of an issue that an auction in the two days before it "is not used for calculations related to the issue date and interest payment dates".
- `ResetAverageObservation(Frequency reset)`: today's `FloatingRate.toAverageFixedRate`. Its rates are the observed ones, so today's limit on each reset's rate is `RATE_DAILY`.

`BenchmarkRates` gains nothing. A compounded coupon over a projected path would call it once a day for 30 years, so `OvernightObservation` asks whether the path also implements the new `rate.CompoundedRates` (`LocalDate projectedFrom()`, `DayCount dayCount()`, `Calendar fixingCalendar()`, `double compoundFactor(LocalDate from, LocalDate to)`), `projectedFrom` being the day from which the path holds no fixing, and `dayCount` the one its forwards are on. If it does, that day count is the coupon's and that calendar is the observation's `fixingCalendar`, both of them, then for the days from there on, where the averaging is `COMPOUNDED` over `BUSINESS_DAYS` and there is no lockout, daily limit or lookback, it uses the one factor. A shift alone does not prevent it. The days before are compounded one by one. The overnight forward runs from a business day to the next, over the days it is weighted by (section 8.1), so the daily product is P(from)/P(to) on any curve, where both are business days. A period that ends on another day weights its last rate by fewer days than the rate was projected over, so its last business day is taken by itself, not in the factor. A test holds the two routes to 1e-12 on a sloped curve, over a period with weekends, with today's fixing given and without it, unshifted and under a bump.

`FloatingRate` and `FloatingCoupon` stay for callers who use them. `FloatingRate.getAnnualRate` applies its multiplier (Built, #91): rate = multiplier × benchmark + spread, then cap, then floor.

### 2.2 Principal (R-17 to R-19)

```java
public interface PrincipalTerms {
    List<PrincipalPayment> payments(PrincipalPeriods periods);
    default boolean repaysNotional() { return true; }
    default boolean repaysOnlyAtMaturity() { return false; }   // for a perpetual leg (section 6; Built, #97)
}
```

`PrincipalPeriods(double notional, List<CouponPeriod> couponPeriods, List<InterestPayment> coupons, LocalDate maturityDate, LocalDate redemptionDate, LocalDate redemptionPaymentDate)` gives them the notional, the coupon periods with the coupon of each (Built, #96, for `LevelPayments`), the maturity and the redemption's two dates. A pattern is written in unadjusted dates, those of the schedule, and `PrincipalPeriods` maps each to the two a payment is made with: `scheduledDate(date)`, the end of the accrual of the coupon due then, which is another day where interest follows the adjusted dates, so that the repayment comes after its coupon; and `paymentDate(date)`. At the maturity both are the redemption's, not the last coupon's. Both refuse a date that is neither a coupon's nor the maturity, naming it. The record refuses `couponPeriods` and `coupons` of different sizes, and a notional that is 0 or not finite.

The generator checks the payments, in the order of their scheduled dates, and those of one date in the order they are paid: each is scheduled on a date that `scheduledDate` gives, and paid on the date that `paymentDate` gives for the same day of the schedule, so a caller's own pattern cannot move a payment the terms' adjustments have placed; each pays a finite amount; each redeems no less than 0 and no more than what is left, to 1e-9 of the leg's notional; and nothing is left after the last, to the same. The last may come before the maturity: a coupon after it is on a notional of 0. A sum alone would not do, since a `FullPrincipalPayment` redeems whatever it is given: after 60 and 60 of 100 it would redeem −20. A payment that is uncertain (`Cashflow.isUncertain`) is refused first, naming `principal`: principal is known when the terms are made. So the walk needs no scenario, and is given the empty one. The check is not made where `PrincipalTerms.repaysNotional()` (true by default) is false, as for `NotionalOnly`, which must give no payments; a leg that then has no coupon either pays nothing, and is refused, naming `principal`. `BondTerms` refuses options on such a leg. (A perpetual leg has no redemption: #97.)

**The redemption's dates.** It is scheduled on the date the last accrual ends: the maturity, or the maturity moved by the coupon's adjustment where that segment has a coupon, periodic or at maturity, whose interest follows the adjusted dates, since a coupon scheduled after the principal would be on no notional; or, after a short last segment without coupons, where the last coupon accrued to, if that is later. It is paid on the maturity moved by the last segment's `redemptionAdjustment` on that segment's calendar, with no lag. A lag is the coupons' alone: the ARRC's notes pay the last period at maturity with no delay, which #95 decides with the rate cut-off that goes with it.

**Interest before principal of the same date.** The engine takes the notional before each cash flow in the order of the scheduled dates, and where two shared one, in the order they are paid (#50). A redemption paid before the coupon due with it (India's, moved back where the coupon moves on, or any coupon with a payment lag) would then leave that coupon no notional, and its amount would be 0. So `CashflowCalculations.scheduledOrder` puts principal after the other cash flows scheduled on its date (Built, #93), as `Cashflow.compareTo` does for one payment date. It is the one order the yield walk, the lattice's walk and the total interest use. It is a change in results for a caller's own schedule that has such a pair: its price, yield, spreads and total interest. No library bond has one.

Built (#93): `BulletPrincipal`. Built (#96): the others, but for `NotionalOnly` (Built, #99).

| Record | Payments |
|--------|----------|
| `BulletPrincipal(double redemptionPrice)` | `FullPrincipalPayment` at maturity. None when perpetual |
| `ScheduledPrincipal(List<Repayment> repayments)` | `PartialPrincipalPayment` for each date, amount and price, the last one full |
| `EqualInstalments(LocalDate first)` | equal amounts, at par, on every coupon date from `first`, the last one full |
| `LevelPayments()` | amounts, at par, that make coupon plus principal level, for a fixed coupon of one rate. Refused for any other |
| `SinkingFund(List<Repayment> mandatory)` | the mandatory payments, and what they leave, at par at the maturity. The issuer's rights are options of the bond (section 7) |
| `NotionalOnly()` | none: the notional only sets the interest |

Prices are per 100 of the notional repaid.

**The patterns in detail** (Built, #96).
- `Repayment(LocalDate date, double amount, double price)`, with `Repayment.atPar(date, amount)`. The date is the schedule's, before any adjustment. The amount is a size, positive and finite, and is paid with the sign of the leg's notional, as an option's is; the price is positive and finite. A list has at least one, in strictly increasing order of date. Each record checks its list alone.
- `ScheduledPrincipal` refuses amounts that do not add up to the size of the notional, to 1e-9 of it, naming `principal`. It checks this itself, because its last payment is full and would hide the difference from the generator's walk. A full last payment takes up what rounding leaves.
- `SinkingFund`: the balance is not a mandatory payment, so the list need not have it. A list that repays everything, to 1e-9 of the notional, whether or not its last date is the maturity, has no balance, and its last payment is full. Amounts of more than the notional are refused, and so are amounts of less where the list has a payment at the maturity. A balance repaid at another price is given in the list, as the payment at the maturity.
- `EqualInstalments` refuses a `first` that is neither a coupon date nor the maturity. With n coupon dates from `first`, each amount is the notional over n. Where `first` is a maturity that no coupon is due on, there is one payment, then.
- `LevelPayments` takes c_k, what the k-th coupon pays for a unit of notional, from the coupons themselves. The level payment is L = N / Σ_k Π_{j≤k} 1/(1 + c_j), and the k-th repayment is L less the coupon on what is left, the last one full. What is left is found from the last period back, b_{k−1} = (b_k + L)/(1 + c_k) from b_n = 0, which divides each rounding by 1 + c; a walk forward multiplies it, and over 100 annual periods at 40% its last payment was 25.65 where the others were 40. So the payments are level to rounding whatever the day count, a stub or a full first coupon included. With equal c it is the annuity formula, L = N·c/(1 − (1 + c)^−n), and with c = 0 equal instalments. A leg without a coupon, one whose coupons are not each a `FixedCoupon`, and one with two rates are refused, naming `principal`: what a loan with a changed rate does (a new level payment, or a new term) is its own terms', and a caller's `PrincipalTerms` can say it. A coupon of more than the level payment, after a long period or at a high rate over many unequal ones (14% on Actual/360, monthly for 30 years), would be a negative repayment, which the generator refuses. No payment is rounded to a cent.
- `BondSettings.setPrincipal(PrincipalTerms)` gives the pattern to both builders, `BulletPrincipal.AT_PAR` by default. It is one of the settings that a leg given whole has already.

### 2.3 Schedules and ex-coupon dates (R-14 to R-16)

`ScheduleTerms(Period period, RollConvention roll, StubConvention stub, Optional<LocalDate> firstRegularDate, Optional<LocalDate> lastRegularDate, Calendar calendar, DateAdjustment couponAdjustment, DateAdjustment redemptionAdjustment, boolean interestFollowsAdjustment, int paymentLag, Optional<ExCouponRule> exCoupon)`. The generator gives them to `PeriodicSchedule` (Built), whose builder already takes a `Period` of days.
- A segment that is not the last has its own schedule run to the leg's maturity and cut at the next segment's start, so its dates do not depend on where it is cut. Only the dates it keeps are adjusted, so its calendar need not cover the years after them. Nor is a segment's start adjusted where no coupon is paid on it, the leg's start among them, so the calendar need not cover its year (Built, #94).
- `period` may be `Period.ZERO` (`Frequency.AT_MATURITY`'s) for a segment without periodic coupons. `CouponSegment` refuses it for one with them.
- A payment date is the scheduled date moved by `couponAdjustment`, then `paymentLag` business days later on `calendar`.
- With `interestFollowsAdjustment`, a coupon accrues to its own end moved by `couponAdjustment` (not the lag). Every coupon, whether or not its own segment has the setting, accrues from the date the one before it accrued to, so no day is counted twice or left out where segments differ. A segment's first coupon after one with no coupon accrues from the segment's start, or from where the last coupon accrued to if that is later, and the leg's start is not moved. A regular period's reference period moves with it, so under Actual/Actual (ICMA) such a period pays the rate over the frequency whatever its days, as that day count means a regular coupon to: there the setting moves the accrual's dates and not the amount, and so does an earlier segment's. A period left with no days, as a daily schedule's weekend has, is refused naming `interestFollowsAdjustment`, and so is a stub whose reference period is left with none. `COUPON_PERIODS` pays a regular period the rate over M whatever its days, so `FixedCouponTerms.checkSchedule` refuses the pair, naming `amountRule`. Its `coupon` refuses the same where a regular period's accrual dates differ from its scheduled ones, which the first coupon after a segment whose interest follows the dates can have.
- `FixedCouponTerms.checkSchedule` also refuses `COUPON_PERIODS` on a period that is not 1 to 12 whole months, naming `amountRule`: there is no M, and `FixedCoupon` would round 182 days to six months. Today's bonds take `DAY_COUNT` there (section 2.5), and so does a caller of the terms, by name.

`ExCouponRule(int count, DayKind kind, Anchor anchor, Calendar calendar, boolean rollBack, FirstWithout firstWithout, ExAccrual accrual, Map<LocalDate, LocalDate> replacements)`:
- `kind` is `CALENDAR_DAYS` or `BUSINESS_DAYS`. `anchor` is the coupon's `SCHEDULED_DATE` or `PAYMENT_DATE`.
- `rollBack` moves the counted date to the business day before it when it is not one.
- `firstWithout` is `ON_DATE`, `NEXT_DAY` or `NEXT_BUSINESS_DAY`.
- `accrual` is `NEGATIVE` or `ZERO`.
- `replacements` gives the first settlement without the coupon outright, by scheduled coupon date (unadjusted). One for a date with no coupon in its segment is refused.
- A first settlement without the coupon, counted or replaced, that is on or before the start of the coupon's accrual is refused, naming `exCoupon`: the coupon before it would still be accruing, so two would be ex at once, and the accrued interest is that of one; and on the start itself, no buyer in the period would ever get the coupon. It is the accrual's start, not the scheduled period's, which differ where interest follows the adjusted dates: a coupon scheduled on Saturday 31 January accrues to Monday 2 February, and the next cannot be ex on Sunday the 1st. A replacement can set a later one for a very short first period. One that leaves a business day on or after the end of the coupon's accrual and before it is refused too, naming `exCoupon`: from that end the engine gives the coupon to the seller (Built, #46), paid late or not, so a buyer settling on that day would not get what the terms say. A payment lag with a rule counted from the payment date can do this. The business days are the schedule's calendar's: a leg does not know the calendar its bond settles on.

The date it gives the coupon is the first settlement without it, which is what `InterestPayment.isExCoupon` tests (Built: ex when the date is not after settlement). The rules found:

| Market | Rule | First settlement without the coupon |
|--------|------|--------------------------------------|
| United Kingdom | 7 business days before the scheduled date | the next business day |
| Australia | 8 calendar days, rolled back | the next day |
| New Zealand | 10 calendar days, rolled back | the next day |
| South Africa | 10 calendar days | that date |
| Singapore | 3 business days | that date |
| Norway, Hungary | 2 business days | the next business day |
| Euro area, Denmark, Switzerland, Taiwan, UAE, Eurobonds | none | the payment date, so no rule is needed |

The DMO's example is a test (Built, #91, on a coupon given the date, and #93, on the rule that counts it): for the dividend of 31 January 2025 the ex-dividend date is 22 January, so 22 January carries the coupon and 23 January does not.

**Accrued interest** (Built, #91, and `ZERO` #93). `CashflowCalculations.accruedInterest`, `accruedFixedInterest` and `accrueFloatingInterest` give a coupon's accrual, less the coupon's amount when the coupon is ex. Both are on the notional outstanding when the period starts. `LegCashflows.accruedInterest(date, scenario)` is the schedule's, which it takes from a `PricingTerms` of the schedule, since `terms` does not name `calc` (section 14), and 0 from the ex-coupon date of a coupon whose rule is `ZERO` to its scheduled date (Built, #93); `Bond` gives it to the terms with `setAccruedInterest`. The schedule alone cannot say so, since a coupon's own `accruedInterest` is what has accrued. No library bond sets an ex date today, so only a caller's own coupons changed, and `RELEASES.md` says so. Dirty price less accrued is then continuous across the ex date but for discounting: going ex takes the coupon's present value from the one and the whole coupon from the other, so the difference moves by the coupon's discount over the days left to it, and by nothing at a yield of zero, where no principal is repaid inside the coupon's period. A test shows both.

An option's redemption inside the ex-coupon period that holds the settlement date pays no negative accrual (`CashflowCalculations.interestAtRedemption`): the buyer's cash flows have lost the coupon, so it pays the redemption price alone. No rule is decided for it, and no library bond reaches it. It is to be decided before a callable bond has an ex-coupon rule.

### 2.4 Indexation (R-22 to R-27)

Built (#93: `IndexationTerms`, its enums and `IndexPath`; #98: the rest).

`IndexationTerms(Symbol<IndexPath> index, IndexReference reference, IndexBase base, IndexRounding rounding, DeflationFloor floor, UpliftPayment uplift, IndexDate indexDate)`.

```java
public interface IndexReference {
    double level(IndexPath index, LocalDate date, IndexRounding rounding);
}
```

- `InterpolatedReference(int lagMonths, int anchorDay, MonthLength monthLength)`: with anchor day 1 and actual months, `Ref(d) = I(m−L) + (day − 1)/D × [I(m−L+1) − I(m−L)]`. Another anchor day a moves the whole: m is the month of the last a-th on or before the day, and D the days from it to the next. Japan's is the 10th. `MonthLength` is `ACTUAL` or `THIRTY_DAYS`, Sweden's, the 31st counting as the 30th. On the anchor day itself only the first month is read, so a level that is not published yet is not asked for.
- `MonthReference(int lagMonths)`: one month's level.
- `QuarterlyAverageReference(LocalDate start, LocalDate firstInterestDate)`: Australia's K, whose base is `Level(100)`: it is 100 at the start and on each quarterly interest date after it grows by `K_t = K_{t−1}(1 + p/100)`, rounded to 2 decimals (derived from the AOFM's worked example: its text gives no rounding for K, and the published index chained from May 2015 gives its 107.12 and 107.45 only so). p is `50·(CPI_t/CPI_{t−2} − 1)`, rounded to 2 decimals, with CPI_t the index of the calendar quarter two before the interest date's, which the path has under the quarter's last month. Between two interest dates the level is `K_t(1 + p/100)^(−f/d)`, t the next interest date, f the days to it and d the days in its quarter. On an interest date a payment is at that date's K. A settlement on it is at the formula's f = d, `K_t(1 + p/100)^(−1)` with t the next interest date, which differs from the K before by its rounding (`settlementLevel`, below). The first interest date is after the start and no more than three months after it, or is refused: the source has no rule for a long first period. In a short one the formula is used as it stands, so the level for a settlement on the start is not quite 100: with f/d = 1/2 it is 100·√(1 + p/100), 100.49876 at p = 1% and 99.49874 at p = −1%. The 100 is the capital value that the first quarter's growth is applied to. A day before the start is refused, naming `date`. The caller gives the two dates; how a type of the catalogue gives them for a bond is decided with `AU.TIB` (#105).
- `GeometricReference(int lagMonths, int day, Optional<Calendar> businessDays)`: with m the month of the last such day on or before the date, `I(m−L)·[I(m−L+1)/I(m−L)]^share`, the share being the days since it over the days to the next, all days or the calendar's business days (the first counted, the last not). On the day itself only the first month is read. Brazil's NTN-B has a lag of 1 and the 15th. Chile's UF has a lag of 2 and the 9th, since the UF of the 9th has the index of two months before in full. The NTN-B counts calendar days in the Treasury's document and business days in ANBIMA's, and the price differs. `BR.NTN_B` counts business days, the secondary market's convention (D-8). A caller can set the other.
- `UnitOfAccount()`: the day's published value (`IndexPath.getAtDate`), with the base `Level(1)`.

Anchor days are 1 to 28 and lags 0 or more. Interpolation, the ratio and K are worked in decimal to 34 digits, each `double` read by its shortest form, multiplied first and divided last, because the rule truncates: an exact 154.123455 that came out of `double`s one bit low would truncate to 154.123454 and round to 154.12345, not 154.12346. A test has such a level. Only the geometric powers are `double`s.

`IndexReference` gains two default methods. `settlementLevel(index, date, rounding)` is the level for a settlement on the day, by default `level`: only `QuarterlyAverageReference`'s differs, on an interest date. The other is `accrualDate(LocalDate settleDate, LocalDate couponDate)`, the date whose level interest accrued to settlement is taken at, by default the settlement date. `MonthReference` answers the coupon's: the old UK gilts have a lag of 8 months so that the coupon being accrued is known, and the DMO accrues t/s of that coupon ([sources.md](sources.md), part A section 1.3).

`IndexBase` is sealed: `Level(double level)`, or `ReferenceDate(LocalDate date)`, the date whose reference it is. `IndexRounding(Rounding level, Rounding ratio)` uses `market.Rounding(OptionalInt truncateTo, OptionalInt roundTo, RoundingMode mode)` (Built, #92), a record in `market`, since the market's settlement rounding uses it too and `market` is below `terms`. The United States, Germany and Italy truncate to 6 decimals and round to 5. The United Kingdom rounds to 5. Amounts are not rounded: that is a step of settlement (R-37), so a gilt's coupon rounded to 6 decimals per 100 differs from ours in the seventh.

`DeflationFloor` is `NONE`, `PRINCIPAL`, or `PRINCIPAL_AND_COUPONS_RATCHET`. `UpliftPayment` is `AT_REDEMPTION` or `WITH_COUPONS`. The ratchet and `WITH_COUPONS` go together, each coupon's base being the highest reference used before (BTP Italia). `IndexationTerms` refuses one without the other, naming `uplift`: no bond read has it, and what its base would be is not known (the user's decision, #98, as are the two refusals of `WITH_COUPONS` by a leg in section 16). `WITH_COUPONS` is carried by coupons, so a leg with a segment that has none is refused when it is built, naming `uplift`, rather than paying no indexation. `PRINCIPAL` applies to each repayment, at the price it has; the sources speak of the one at maturity.

**Cash flows.** The generator wraps each real cash flow. There are two wrappers, because the engine asks a cash flow which of two interfaces it has (`CashflowCalculations`, `CompiledCashflows` and `ListCashflowSchedule.finalRedemption` test for `InterestPayment` and `PrincipalPayment`):
- `Indexed.Interest implements InterestPayment`: the accrual dates, the ex-coupon date and the scheduled and payment dates of the coupon it wraps. With R the ratio on its date it pays the coupon times R. With the ratchet it pays the coupon times max(R, 1) and the notional times max(R − 1, 0). Its accrued interest is the coupon's times the ratio at `accrualDate`, over the base of the period that is accruing;
- `Indexed.Principal implements PrincipalPayment`: the dates and `isFinalRedemption` of the payment it wraps, and its notional amount unscaled, since the notional is counted in real terms. It pays the payment times R, or times max(R, 1) under a floor. An indexed zero's one payment is therefore a `PrincipalPayment`, which `discountBond` needs. With `WITH_COUPONS` a repayment is not wrapped: it is nominal, and certain.

Each ratio is taken on the scheduled date, not the business day the payment is made on: a payment that moves earns no interest (31 CFR 356.30, the DMO's section on quasi-coupon dates), and so no indexation. `IndexationTerms` has an `IndexDate`, `SCHEDULED` by default, or `PAYMENT` for a unit of account converted on the day of payment (Mexico, Chile, Colombia). A test has a coupon due on a Saturday. Each adds the index's symbol to `getScenarioSymbols`. Neither is certain, so the terms are scenario-dependent (`PricingTerms.isScenarioDependent`, Built) and are compiled for each scenario. Those with a floor answer `isLimited`, so the note `INTRINSIC_LIMITS` is given. What is solved on a view takes that note from the view's cash flows, so a real yield, whose flows have no floor, does not have it. Every wrapper of a view (`OUTSTANDING`'s repayments among them) therefore passes `isLimited` on, and `Cashflow.isLimited` tells a caller's own to. `PROJECTED_COUPONS` says of a lattice's value that its coupons were projected from the scenario, the same at every node, which is as true of an indexed coupon: its definition says "rates or an index".

**The real side.** `LegCashflows` gains the component `Optional<IndexedLeg> indexed`. `IndexedLeg(CashflowSchedule realCashflows, IndexationTerms indexation)` is public, for a caller's own quotation, and has `settlementRatio(settleDate, scenario)`, on `settlementLevel`, and `paymentRatio(date, scenario)`, on `level`, for an exercise on a day. Each is the ratio of the day. With the ratchet it is measured from the highest reference on a coupon date up to that day, the day included, so a new period starts at 1, or below 1 where the index has not passed its highest: 103.6/104.0 on the sheet's 1 September 2012. A coupon counts from its scheduled date, since the seller has it from then, and with `IndexDate.PAYMENT` its reference is still the one of the day it is paid.
- The accrued interest of an indexed leg (`LegCashflows.accruedInterest`) is the real accrued interest, its ex-coupon rule included, times the ratio at `accrualDate`: settlement's own, or, where that is another date, its level over the base that settlement has, so with the ratchet the coupon date is not its own base. The coupon taken off is at that ratio too, as the DMO has it, and not at its own date's. `InterestPayment.getExCouponAmount`, by default the coupon less its uplift, lets the walk over the wrapped coupons (`CashflowCalculations.accruedInterest`) do the same. Where the real one is 0 the index is not read.
- It has no floor at 1. The decree floors the coefficient "della data di pagamento di una cedola" alone, and gives the settlement date's in the accrued interest and the accrued revaluation with none ([sources.md](sources.md), part A section 1.6). So in a period of deflation the revaluation taken with the price is negative for as long as the index is below its highest, past a coupon too, as the decree's formula has it.
- The money walk's exercise scale (`setExerciseScale`) is `IndexedLeg.exerciseScale(date, scenario)`, which is `paymentRatio(date)`: a call price is for the real notional. It has no floor under `PRINCIPAL`, which the sources give at maturity only. With the ratchet it is at least 1, since the holder's notional is never paid below par. No indexed bond read has a call, so both are this library's own, and the Javadoc says so.
- An option's prices are checked against the real schedule (`BondTerms`).

**`CashflowKind.INDEX_UPLIFT`.** `Cashflow` gains `getIndexUplift(Scenario, double notional)`, 0 by default: the part of its amount that an index adds to principal. The wrappers answer it, and `Instrument.cashflows` gives it as a cash flow of its own after the one it is part of, where it is not 0. It is negative for a principal that has fallen. What an index adds to a coupon stays interest. `CashflowCalculations.totalInterestPayment` and `accruedInterest` leave the uplift out. `Cashflow.isCertainBeforeUplift`, by default `isCertain`, is true of a fixed repayment that an index multiplies, so its principal is listed as certain and its uplift is not.

**`model.IndexPath`** (Built, #93) extends `FactorPath<Double>`: `getLevel(YearMonth)`, published or projected, and `getLastPublishedMonth()`. `getAtDate(date)` is by default the level of the date's month; a unit of account published each day overrides it. A month with no level is a `MissingFactorException`. The library's two:
- `PublishedIndexPath(Symbol<IndexPath> index, SortedMap<YearMonth, Double> levels, SortedMap<YearMonth, Double> estimates, OptionalDouble annualGrowth)`, made by `of(index, levels)`. `withAnnualGrowth(g)` projects a month n after the last known as its level times (1 + g)^(n/12). Without it a later month is missing, and so is a month left out before the last, as a quarterly index's are. `withEstimate(month)` fills a month that the publisher missed by the rule of the United States, Germany and Italy: I(M−N)·[I(M−N)/I(M−N−12)]^(N/12), M−N the last month published before it, never another estimate. The figure is then kept as known, as 31 CFR 356 App. B I.B.4 says, so it counts in `getLastPublishedMonth`. A month already published, or one whose rule needs a month there is not, is refused, naming `month`.
- `DailyIndexPath(Symbol<IndexPath> index, SortedMap<LocalDate, Double> values, OptionalDouble annualGrowth)`, for a unit of account: each day's published value, and after the last its value times (1 + g)^(days/365), where a growth is given. `getLevel(month)` is the value on the month's last day, and the last published month is the last whose last day is published. Where no month's is, as with values for 1 to 15 September alone, it is the month before the first value's, so that no month counts as complete: `getLevel` has nothing for it, and `IndexPath`'s contract says so. Without it no caller could value a Udibono without writing a path.

F-003 adds one built from inflation swaps or breakevens.

**Settings.** `BondSettings.setIndexation` gives the indexation to both builders, none by default. It is one of the settings of a leg, so it is refused beside one given whole, and `setMarket` does not reset it. An indexed bond needs no offering yield, and takes none from its coupon, which is a real rate (section 2.5).

### 2.5 Where a setting comes from (R-06, R-07)

Built (#94; a floating bond, #95; a perpetual, #97; an indexed one, #98).

`BondTerms.builder()` keeps what was set, and its `build()` fills each setting left out from the builder's market, by the table below. It knows nothing of types: `terms.catalog` uses `terms`, so `Bond.Builder`, which is above both, applies a type to it.

**One set of settings (#94).** The settings, their getters, what `setMarket` resets and the table's defaults are in one public abstract class, `terms.BondSettings<B>`, whose setters return `B`. `BondTerms.Builder` and `Bond.Builder` are its two final subclasses, so neither repeats the other, and each setter of `Bond.Builder` returns `Bond.Builder`. Its constructors are protected, since `Bond.Builder` is in another package, and it says that it is not for a caller to extend.
- A new builder has `Markets.DEFAULT_BOND_MARKET`'s values, as `FixedCouponBond.builder()` has today, so its getters answer before `setMarket`. The builders of a zero and of interest at maturity answered empty there, and built with the same values. **The day count, frequency and compounding of interest at maturity are not among them.** Their getters are empty until the caller sets them, and `build()` fills them from the market the bond ends with, since `setMarket` does not reset them.
- **The kind of coupon** follows from what is set: a coupon rate gives a periodic coupon, `setInterestAtMaturity(rate)` interest at maturity, and neither gives none. Both together are refused. A builder with no rate, but with a setting that only a periodic coupon has (its basis, day count, accrual day count, compounding or frequency, the roll convention, a regular date, an ex-coupon rule), is refused with `IncompleteBuilderException` naming `couponRate`, so that a rate forgotten does not make a zero. So is one with a maturity-interest setting and no such rate, naming `interestAtMaturity`. `setInterestAtMaturity` beside a setting that only a periodic coupon has is refused with `IllegalArgumentException` naming both, since it would do nothing. The message for a missing offering yield says that a coupon rate would give one. Only what the caller set counts here, not what the market or the type gave.
- **A leg given whole** (`setLeg`) takes the place of the settings a leg is made of. `build()` refuses a leg beside one of those that the caller set, naming both. What `setMarket` puts there does not count. The getters of the maturity and the original notional answer from the leg, so an option added to it takes its price and expiry from it, as `BondTerms.Builder` does today (#93). `setHolidayCalendar` beside a leg is not refused: it sets the settlement calendar alone.
- **`setSettlementCalendar`** (Built, #93) stays: it sets the settlement calendar and never the schedule's. `setMarket` resets it with the holiday calendar.
- **The yield basis of a given leg** is found by the same table. The coupon's basis is read through a new default method, `CouponTerms.rateBasis()`, empty by default, which the library's coupons with a basis answer. Its day count is the caller's, so no month-end day count replaces it. A coupon with no basis takes the market's default coupon day count. The frequency depends on the timing. For a periodic coupon it is the `Frequency` whose period is as long as the schedule's (12 months and a year are), and where the table needs one and none has that period (every 2, 4 or 9 months) `build()` asks for a yield basis, naming the period. For interest at maturity it is that of `rateBasis()`, or of the market's default coupon basis without one, and never the schedule's period. For no coupon it is the `ZeroCouponConvention`'s. The leg's segments agree when every one is periodic, with the same period, roll convention and day count, and, where the yield is measured in coupon periods, when their coupons are also on one grid of dates: that of the first segment's terms with the last regular date of the last. Segments whose stub conventions or regular dates put them on two do not agree. Whether the last period is a short or a long stub makes no difference, since the yield's day count reads the grid alone. One segment always does. Otherwise `build()` asks for a yield basis, naming the segments' dates. Built (#95): wherever the table gives no basis, for one of these reasons or another, a bond whose quotation's view has a basis of its own needs none. `Quotation.givesYieldBasis()`, a new default method, false, says so: `discountMargin()` and `simpleYield` answer true. The terms then have no yield basis, `build()` asks for nothing, and `getYieldBasis()` throws `IllegalStateException`, as it does today for terms without one.
- `setOptions(List)` replaces the options, since `getOptions()` gives a copy: today's gives the builder's own list, which a caller could clear.
- `BondTerms`' constructor gives each option its market's days of notice after trade (F-006 design 10.5), so that every way to make the terms does, and `Bond.getOptions()` is `getTerms().options()`. An option whose days the caller gave keeps them.

A `BondType` gives its market and the settings that a market does not hold: the ex-coupon rule, the quotation, the redemption adjustment, the indexation, and the offering yield's default for the municipal note. It may also give a setting that a market holds, in place of its own market's. So a setting is the caller's, or else the type's, or else the market's. A later `setMarket` replaces the type's value of each setting that it resets. A setting that is for coupons, in a type of bonds that have none, is refused when the type is built, as it is when a bond is (#98).

| Setting | From the market |
|---------|-----------------|
| Market, original notional | `Markets.DEFAULT_BOND_MARKET`, and 100 |
| Principal (Built, #96) | no market gives it: `BulletPrincipal.AT_PAR` |
| Coupon basis | `getDefaultCouponRateBasis()` |
| Amount rule of a periodic coupon | `COUPON_PERIODS` when all three hold: the convention's `DiscountTime` is `COUPON_PERIODS`, the period is 1 to 12 whole months, and the caller set no coupon day count. Otherwise `DAY_COUNT`. The basis's compounding applies under either (F-006 design 10.1). It is never `COMPOUNDED` |
| Accrual day count of a periodic coupon | the caller's own (`setAccrualDayCount`), or the coupon day count, if the caller set that. Otherwise by the convention's `getAccrual()`: for `COUPON_DAY_COUNT`, the coupon day count under coupon periods and the coupon's own accrual without them; for `COUPON_PERIOD_FRACTION`, the coupon-period day count, with the convention's month-end day count and short-first-period rule, or the coupon's own accrual for a period that is not 1 to 12 whole months; for `ACCRUAL_DAY_COUNT`, the convention's. The caller's own changes the accrued interest alone: under coupon periods an odd period's amount stays on the day count it has without it (`oddPeriodDayCount`) |
| Interest at maturity | the amount rule is `COMPOUNDED`. Its compounding is the caller's, or `MarketConvention.getInterestAtMaturityAccrualCompounding()`, or that basis's. Its day count and frequency are the caller's, or those of the market's default coupon basis, never the builder's periodic ones |
| Yield basis of a periodic coupon | on coupon periods (the convention's `DiscountTime` is `COUPON_PERIODS` and the period is 1 to 12 whole months): the coupon-period day count, with the month-end and short-first-period rules; the compounding of `getDefaultYieldBasis()`; the coupon's own frequency; and, where the convention has a `getFinalPeriodCompounding()` or a `getFinalPeriodDayCount()`, a final-period basis of that compounding on that day count, each the yield basis's own where the convention has none, and the same frequency (F-006 R-09, design 3.2; section 5). Otherwise `getDefaultYieldBasis()` |
| Yield basis of a zero, and of interest at maturity | F-006's rules for each: the `ZeroCouponConvention`'s, and R-15's. A basis the caller gave is used as given for every kind (today's `isYieldBasisGiven`). One given in part takes its other parts, its final-period basis among them, from `getDefaultYieldBasis()`, and counts as given whole, as today |
| Yield basis of a leg of several segments that do not agree (above): one that is not periodic, a different period, roll convention or day count, or coupons on two grids of dates where the yield is on coupon periods | none: `build()` asks for one, naming the segments. A discount margin needs none (above) |
| Roll, adjustment, calendar | `getDefaultRollConvention()`, `getDefaultDateAdjustment()`, `getDefaultPaymentCalendar()` |
| Settlement calendar | `getDefaultCalendar()` |
| Price convention, currency, option notice | the market's |
| Offering price | none is needed: the original notional |
| Offering yield | the coupon rate, for a fixed coupon made from the flat settings (a leg given whole has none unless it is set) and for the type `US.MUNICIPAL_NOTE`. A zero, and interest at maturity of any other type, have no default: `build()` refuses them without one, with `IncompleteBuilderException`, as today. A bond of the new kinds (floating, indexed, perpetual) without one is built, and `getOfferingYield()` throws `IllegalStateException` |
| Ex-coupon rule, quotation, redemption adjustment, indexation | with no type: none, `NOMINAL`, the coupon's, none |

These are today's rules (`FixedCouponBond`, `InterestAtMaturityBond`, `ZeroCouponBond` and their builders), moved to one place.

**`setMarket` resets, as today** (the user's decision, #44; F-006 design 10.6). It puts the new market's value in place of one set before it, or copied from a bond, for the settings that today's `setMarket` resets: the yield basis, the price convention, the holiday calendar, the date adjustment, the roll convention, and a periodic coupon's rate basis. It resets the new payment calendar and settlement calendar with the holiday calendar, and the new accrual day count with the coupon's. The option convention is the market's own. Each counts as not given afterwards. A caller sets their own after `setMarket`. It does not reset the basis of interest at maturity, as today's does not, and nor does it touch what a type gives apart from its market (the ex-coupon rule, the quotation, the redemption adjustment). So `Bond.builder(BondTypes.US_MUNICIPAL).setMarket(m)` has m's coupon and yield bases.

**A bond's own holiday calendar.** Today a calendar set with `setHolidayCalendar` that is not the market's default also sets the payment dates (`FixedCouponBond`, `AbstractBond.paymentDate`). `Bond.Builder.setHolidayCalendar` keeps that: such a calendar is the schedule's too, unless the caller sets the schedule's calendar by name with the new `setPaymentCalendar`. `FixedCouponBondScheduleTest.testOwnCalendar` and `ConventionSettingsBondTest.paymentCalendarAndDateDiscountedTo` are kept.

`toBuilder()` on terms gives a builder in which every setting is given, since the record holds values and not where they came from. (A `setMarket` after it resets what it always resets; the leg, given whole, it does not touch. A yield basis that the terms lack is not given, so `build()` fills it.) Today `FixedCouponBond.builder(bond)` lets the yield basis and coupon basis follow a new market when the caller had not set them. So that this choice survives, `Bond` keeps the builder it was made from, and `Bond.toBuilder()` returns a copy of it with what was given still marked. The copy marks the day count, frequency and compounding of interest at maturity as given, as `InterestAtMaturityBond.newBuilder(bond)` does today, so they do not follow a new market. It marks the offering price and yield as given too, as today's do, so a copy with another coupon rate or notional keeps the first bond's.

A swap has no bond market (Built, #99). Its settings come from its `SwapType`. Without one, its legs are given whole.

## 3. The generator

Built (#93; the perpetual leg, #97; the indexation of step 4, #98). `CashflowGenerator.generate(Leg)` is public and static, and returns `LegCashflows(CashflowSchedule schedule, List<CouponPeriod> couponPeriods, List<LocalDate> regularDates, LocalDate redemptionDate, Optional<PerpetualTail> tail, Optional<IndexedLeg> indexed)`, `regularDates` being those of the segments in order, each once. `CashflowGenerator.generate(BondTerms)` gives those of a bond's leg, whose options a perpetual one's dates depend on (section 6). In order:
1. Make each segment's `PeriodicSchedule`, from its start to the next one's start or to the maturity. For a perpetual leg the horizon stands for the maturity (section 6).
2. For each period, make a `CouponPeriod` with its payment and ex-coupon dates, and ask the segment's `CouponTerms` for the coupon.
3. Ask the leg's `PrincipalTerms` for the payments.
4. Wrap for indexation, if any.
5. Merge in order of date, interest before principal, as `Cashflow.compareTo` does (Built).

It has no test on the type of a part: what it needs to know of one it asks (`CouponTerms.timing`, `PrincipalTerms.repaysNotional`). `Maturity`, which is sealed, is the exception. A leg of n periods makes at most 2n + 1 cash flows. There is no limit on n: a 30-year daily bond, which today's classes build (F-006 design 10.3), has 10,958 periods from 1 January 2020 to 1 January 2050, and a test builds it both ways.

## 4. From terms to the engine

`Bond.getPricingTerms()` builds, once, a `PricingTerms` from the schedule, the market's `MarketConvention`, the price convention, the options with the market's default option convention, the yield basis, and:
- the time measure: `discountBond` for every leg with no coupon and one principal payment, whether or not the caller gave a yield basis, as `ZeroCouponBond.getPricingTerms` does today. Its period dates, and those of a leg with no coupon and several principal payments, which has `couponPeriods` on them (#98), are the quasi-coupon dates, from the start to the maturity at the convention's frequency and the market's roll convention, when the market's `ZeroCouponConvention` measures time in coupon periods, and none otherwise. They decide when a basis's final-period basis applies. A leg with no coupon has no other regular dates. They are `BondTerms.quasiCouponDates()`, which the yield basis's day count is made from too, and `Bond.getPeriodDates()` returns them; a bond with a coupon, or a market without coupon periods for zeros, has none. Every leg with a coupon has `couponPeriods` with no dates, as today, so that the final period is read from the coupons' own accrual periods, a long stub whole. Both measures exist;
- the accrued interest and the notional from the schedule;
- the yield view from the quotation, if it gives one (section 5);
- the perpetual tail, if any (section 6).

The choice of `discountBond` is F-006 D-2's zero-coupon convention. It reads the leg's parts, in `instrument`, and the engine receives only the parameter.

## 5. The quotation (R-30 to R-35)

Built (#92): `YieldView`, `YieldFlows` and how the engine uses them.

```java
package com.soliscode.quant.pricing;

@FunctionalInterface
public interface YieldView {
    YieldFlows at(LocalDate settleDate, Scenario scenario);
}

public record YieldFlows(CashflowSchedule cashflows, double accruedInterest, double unit,
        PricingTerms.DateAmount exerciseScale, Optional<InterestRateBasis> basis, double referenceRate,
        double notionalScale) { }
```

`PricingTerms.Builder.setYieldView(YieldView)` is optional. Without it, and with the exercise scale at its default, nothing changes, bit for bit. With it, for settlement s:
- let V(y) be the present value of the view's cash flows at yield y, A_v the view's accrued interest, u its unit, and A the money accrued interest of the terms;
- a clean price is Q = V(y) − A_v, and the money present value is PV = u·Q + A. A dirty price is Q = V(y), and PV = u·Q, so A is not asked for, and one that cannot be found fails `ACCRUED` alone;
- `PRICE` is (PV − A)/u, or PV/u when dirty. `PRESENT_VALUE` and `ACCRUED` stay in money, so for a clean price `PRESENT_VALUE` = u × `PRICE` + `ACCRUED`;
- `DV01` = −u·V′(y)·0.0001, in money. `MODIFIED_DURATION` = −u·V′(y)/PV, and the convexity is u·V″(y)/PV;
- the view's basis, when it has one, takes the place of the terms' yield basis. A basis the caller names, in a `YieldQuote` or in `Measures.yield(basis)`, takes the place of both, on the view's cash flows, as it does today on the terms';
- the yield walk uses the view's cash flows with the terms' options, each exercise price multiplied by the view's `exerciseScale` at the exercise date, e(t). It is 1 where the view's cash flows are in the quote's unit, as real cash flows are, so that an exercise price is too. It is the index ratio at settlement where the view's cash flows carry that ratio with u = 1 (`realYield`), the same for every date. For `assumedInflation` it is what a redemption on the date is multiplied by: the ratio of the date on the assumed path over the growth to it. It is the terms' own scale where the view is of the nominal cash flows themselves (`WHEN_ALL_KNOWN`, once it applies, and `OUTSTANDING`, `formulaAccrual` and `discountMargin()` of an indexed bond), since a call then pays that date's ratio. The money walk multiplies each exercise price by `PricingTerms.Builder.setExerciseScale(DateAmount)`, 1 by default and the projected index ratio for an indexed bond.

`u` must be positive and finite, and A_v finite: `YieldFlows` refuses others, naming the component. e(t) must be positive and finite where the walk reads it. `referenceRate` is NaN where the view has none, and an infinite one is refused too. `YieldFlows.of(cashflows, accruedInterest)` has u = 1, e = 1 at every date, no basis, no reference rate and a notional scale of 1 (Built, #96), and `withUnit`, `withExerciseScale` (a `DateAmount`, or a number for every date), `withBasis`, `withReferenceRate` and `withNotionalScale` change one each.

How the engine uses them (#92):
- **The view is asked once** for a call of `analyze`, when a measure first needs it, and once in `prepare`. Its cash flows take the terms' discount-to function and time measure. With a `DiscountBond` time measure they must be one principal payment, as the terms' must, or the yield measures are `INVALID_INPUT`.
- **A view that throws** for its settlement date fails what needs it, and nothing else: `INVALID_INPUT` for an `IllegalArgumentException`, and `MISSING_DATA` for a missing index. The yield measures need it, and so do `PRICE` and `PRICE_TO_WORST`, which are in its unit. From a price or yield quote every measure needs it, to have a present value. From a z-spread or OAS quote, `PRESENT_VALUE`, `ACCRUED` and the spread and model measures do not. `prepare` throws the exception itself, since all four of its methods give or take a price. It compiles the money walk only when a z-spread is first asked for (#98), so an index level or an exercise scale that only the money cash flows need fails the two z-spread methods and not `prepare`, as `analyze` still gives the yield.
- **The redemption price** of a yield measure is what the view's walk pays: in the quote's unit, times e at its date where it is an exercise's.
- **The terms' exercise scale** is asked at each exercise date in the walk, and must be positive and finite, or the walk is refused naming `exerciseScale`. An option's exercise test is given the value divided by the scale, and its payment is multiplied by it. The interest due at exercise is already money and is not scaled. It applies on the z-spread's walk and on the lattice, and on the yield's walk where there is no view, since that walk is then of the money cash flows. A view's walk has the view's own, e, used in the same way.
- **What is compiled for a view** depends on the scenario, whatever `isScenarioDependent` says, so its key in the cache holds the scenario.
- `CashflowInstrument.Builder` has `setYieldView` and `setExerciseScale` too.

Built (#98): `NominalSwitch` is `NONE` or `WHEN_ALL_KNOWN`. With the second, once every index level that the buyer's remaining cash flows need is published, the view is those known nominal flows, with a nominal yield. The levels are found by asking each cash flow for its amount on a path that stops the question at the first month it reads that is not published, one after `getLastPublishedMonth()` or one the path has not: the flows are then not all known, the view is the one before the switch, and no projection is fetched. So published data alone, with no growth given, are enough for both quotations. The path is asked for whatever the flow reads, so it holds for a caller's own `IndexReference` too. The levels that the exercise scale of an option reads, at each of its exercise dates after settlement and up to the last payment, are asked for in the same way, since the nominal walk pays them: a call whose ratio is not yet published keeps the view before the switch. A daily value that is asked for (`getAtDate`) is judged by its month, so a unit of account counts as known only once its month is complete. The price keeps its unit: under `real` the nominal flows are divided by the ratio at settlement and u is that ratio, which is the DMO's `P(real) = [1/IR]·v^(r/s)·(D_last + R)`, and e(t) is the terms' scale over that ratio. Under `assumedInflation` the flows are the nominal ones, u = 1 and e(t) is the terms' scale. The DMO's paper gives this for both kinds of index-linked gilt, so only the two UK types set it. For no other market was such a rule found.

`terms.Quotation` is an open interface, `Optional<YieldView> view(BondTerms terms, LegCashflows cashflows)`. The library's, in `Quotations` (Built, #93: the interface and `NOMINAL`; #94: `formulaAccrual` and `simpleYield`; #95: `discountMargin()`; #96: `OUTSTANDING` and `toStatedMaturity()`; #98: the indexed ones):

| Quotation | View |
|-----------|------|
| `NOMINAL` | none. The price is for the original notional, as today |
| `OUTSTANDING` | the same cash flows. u = outstanding notional / original notional, and the flows and accrued are divided by it (below) |
| `real(NominalSwitch)` (Built, #98) | the real cash flows, A_v below, u = the index ratio at settlement: a real price and a real yield |
| `realYield()` (Built, #98) | the real cash flows times the index ratio at settlement, the money accrued interest, u = 1: a nominal price on a real yield. With the two-quarter reference, whose level for settlement is K_t(1 + p/100)^(−f/d), it is the AOFM's formula, an interest date included |
| `assumedInflation(double annual, NominalSwitch)` (Built, #98) | the nominal flows projected at that rate from the last published index, each divided by its growth from settlement, so that a real yield discounts them. u = 1 (below) |
| `formulaAccrual(DayCount regular, DayCount finalPeriod)` | the same cash flows, the accrued interest on the first day count, or on the second when settlement is in the final period, which starts where the last coupon's accrual does. A perpetual bond's are accrued to its own horizon, past its last option. The coupons, one that is taken off from its ex-coupon date included, are the bond's own. u = 1. Canada's are actual/actual and actual/365 |
| `toStatedMaturity()` | the coupons on the whole notional outstanding and one repayment of it at maturity, divided as `OUTSTANDING`: a sinking fund's yield with the fund ignored (R-20; below) |
| `simpleYield(DayCount overOneYear, DayCount withinOneYear)` | one flow at maturity of N + C·T, A_v = 0, on a `SIMPLE` basis: (100 + cT)/(1 + yT). T is on the second day count when maturity is before the first anniversary of settlement. Refused for a bond with options, a dirty price, a coupon that is not one fixed rate each period, or not repaid once, at par and at its maturity |
| `discountMargin()` | the coupons projected with the index held at its value for settlement, on a period-chain basis (below). `referenceRate` is that index. Refused, naming `coupons`, for a bond with no `FloatingCouponTerms`, or with those of two indexes |

**The indexed views** (Built, #98).
- All three refuse a bond whose leg has no indexation, naming `indexation`. `simpleYield` and `toStatedMaturity()` refuse one that has it, by the same name: their one repayment is of a known amount.
- **A_v** is the money accrued interest over u, which is the real accrued interest where the reference accrues at settlement's level. So PV = u·V(y) for every reference.
- **`assumedInflation`.** With π the rate, a month n after the last published has its level times (1 + π)^(n/12), in place of the scenario's own projection. A ratio that reads such a month, for its base too, is not rounded, as the DMO leaves its estimates; one on published months is the terms'. A flow is divided by (1 + π)^T, T the years from settlement to the date it is discounted to, on the day count of the terms' yield basis, so on coupon periods that is u^−(r/s + i) with the DMO's u = (1.03)^(−1/2). The accrued interest asked of a flow on a date, for an exercise, is divided by the growth to that date, as e(t) is. The DMO's formula follows for two known flows and the rest estimated, and for one flow in the penultimate ex-dividend period (α = 1), which differ only in the flows that are left. **Its printed case of one flow, unknown, on or after the penultimate quasi-coupon date (α = 0) is not followed.** It has a/u where the paper's own estimate of a flow, 100·a/u^n with n = 0, has a, so it is higher by 1/u, 1.5%. It is reached only where the last index is published months late ([sources.md](sources.md), part A section 1.3). It needs a yield basis in the terms, and refuses terms without one naming `yieldBasis`, `WITH_COUPONS` naming `uplift`, and a reference that reads daily values (`getAtDate`) naming `reference`, since the assumption is of a monthly index. A quote on another basis is discounted on it, with the growth still measured on the terms'. π must be finite and above −1.
- The DMO uses the revised RPI_L in this formula and the first published elsewhere. A path has one level for a month, so the caller chooses.
- A coupon that is the seller's keeps its real amount in the view, since the walk drops it and its index may be missing.
- With the ratchet, `real(NONE)`'s flows are the real ones, and u is the ratio of the period that holds settlement.

**The outstanding notional** (Built, #96). With s the settlement date, O is the notional left after the repayments scheduled on or before s, which are the seller's (`CashflowSchedule.remaining`), N the original one, and u = O/N.
- The view of `OUTSTANDING` is every cash flow scheduled after s, on a schedule whose original notional is N. A coupon that has gone ex is among them: the walk drops it, as it does for `NOMINAL`, but reads from its accrual period that settlement is in the final one. Each coupon is then on 1/u of its notional, and each repayment is wrapped to pay and redeem 1/u of what it does. The accrued interest is the bond's over u. A price is so for N of notional outstanding: 100 is par for a bond of 100, however much of it is repaid.
- The view of `toStatedMaturity()` is the same coupons, each at its rate and over its period but now on N to the end, since no repayment comes before it, and one redemption of N scheduled on the leg's redemption date and paid where the last segment's `redemptionAdjustment` moves the maturity to, at the price per 100 of the leg's last repayment. One of at most 1e-9 of |N|, the generator's tolerance for nothing left, is the rounding of those before it and does not count as the last. A leg that does not repay its notional is refused, naming `principal`. Nothing of the leg is refused for being a bullet: its view is its own cash flows.
- With nothing outstanding, which is |O| of at most 1e-9 of |N|, the generator's tolerance (every repayment made, and coupons of nothing left), there is no unit, and the view is refused naming `settleDate`, which the measures give as `INVALID_INPUT`.
- **Options on such a view.** An exercise price is for the original notional, and pays its share of what is outstanding, so on the view it needs no scale: e = 1. But an amount, such as that of `EmbeddedPartialCallOption`, is of the bond's own notional, and the view's notional outstanding is 1/u of that. So `YieldFlows` gains `notionalScale`, 1 by default and u here, with `withNotionalScale`; it must be positive and finite. The yield's walk multiplies the value and the notional left by it when it asks an option, and divides the cash and the notional redeemed that the option answers with. A scale of 1 changes no bit.
- `toStatedMaturity()` takes the fund's payments out of the cash flows. The bond's options stay: a call as ever, and an extra payment only under a convention that exercises it (section 7), which none of the library's does by default. The Javadoc says so.

**The discount margin** (Built, #95). The index is held at its value on h = `observedFor(s)`, of the floating segment in force at settlement s, or of the next one, or of the last where none is left. A segment ends where its last coupon accrues to, a date moved by a holiday where interest follows the adjustment. That value is `referenceRate`. Up to `lastObserved(s)` the coupons take the index's own path, and after it the held value. So the current coupon is what has accrued on the known rates and the held rate from settlement on, as the Treasury's formula for a reopening has it (App. B, IV.C), and a term rate fixed by settlement stays: one fixed in arrears two days before a payment that is a day away, and one fixed in advance for a period that starts the day after settlement. h itself is earlier for them, by the fixing lag, since the rate of the settlement date may not be published yet. The view's coupons are the note's own, each reading the held path in place of the index, so a call that repays part of the note changes them as it does the note's.

The index is held as it is quoted. A coupon that compounds a held overnight rate daily pays the interest on that interest, and the discounting adds x for a period simply. So a note that compounds in arrears and is priced at par has a discount margin a little above its spread, by about r²τ/2: 3 basis points at a rate of 5% paid quarterly. The Javadoc says so. No source was found that gives the margin of a compounded note another way.

The factor from settlement to a payment is Π(1 + x·τ_k) over the periods, τ_k on the day count of the floating segment that gives h, the first from settlement. The dates between which the τ_k run are those the market discounts the coupons to (`DiscountTo`), scheduled or paid, since those are the dates the walk asks about: a payment moved by a holiday is still a whole number of periods away. A coupon that has gone ex still ends its period, and one scheduled by settlement, whose payment is still to come, is the seller's and ends none. The last cash flow ends the chain where it is later than the last coupon, and a date between two of them, an exercise's, is a part-period. The compiled yield walk (`CompiledCashflows.YieldDiscounting`, Built) asks a basis for two things, its day count's years to each payment and its compounding's discount factor at those years, and both are open interfaces. So the view, which is made for one settlement date, gives an ordinary `InterestRateBasis` of two package-private parts: a day count that returns the payment's position among the periods (2 for the second payment, 1.5 half-way to it), and a compounding that holds the τ_k and multiplies them up to that position, with simple interest over a part-period. The compounding gives its closed-form derivative, −DF·Σ τ_k/(1 + x·τ_k), so Newton's method applies. Its implied rate, which only a single payment asks for, is closed for one period and a bounded solve otherwise. `calc` does not change. The compiled walk also measures the average life on the basis's day count (`Compiling.yieldWalk`), which here would count periods, and for it asks the position of each redemption's payment date. Where the market discounts to scheduled dates and a redemption is paid later, that is after the last discount date, so the chain has one more period, to the last payment, which no discount factor reads. No measure reads the yield walk's average life: the lives come from the spread's walk or the model. The solved x is index plus margin. The new `Measures.DISCOUNT_MARGIN` is x − `referenceRate`, and is `NOT_APPLICABLE` when the view has no reference rate (`referenceRate` is NaN). `YIELD` is x. A caller who wants a floater's yield on its projected coupons, as `FloatingRateBond` gives today, uses `NOMINAL`. `PreparedInstrument` gains `priceFromDiscountMargin` and `discountMarginFromPrice`, and there is no new quote type: a margin is turned into a `YieldQuote` of index plus margin.

**Final period** (Built, #92). `MarketConvention` gains `setFinalPeriodDayCount(DayCount)` and `setFinalPeriodStart(FinalPeriodStart)`: `LAST_REGULAR_DATE`, today's rule, or `ONE_PAYMENT_DATE_REMAINS`, Australia's. `DiscountTo` gains `SCHEDULED_EXCEPT_REDEMPTION`: the redemption, and what is scheduled on its date, are discounted to the payment date, and every other cash flow to its scheduled date. Spain's order says so. Australia moves the redemption only in its final period: before that it is a whole number of periods away, so this constant is not Australia's rule, and #105 decides how its type states it.
- The final-period day count takes the place of the yield basis's own in the final-period basis. With no final-period compounding, that basis has the yield basis's compounding. Both apply where the final-period compounding applies today: to the coupon-period yield basis of a bond with none given. A caller's own basis carries its own final-period basis, and a zero's comes from its `ZeroCouponConvention`, which gains nothing here.
- `ONE_PAYMENT_DATE_REMAINS` is read by the engine from the terms' market convention, for terms whose cash flows have interest payments. That test reads the terms' whole schedule, past and ex-coupon payments included, never the view's or what remains, so a view that returns only the redemption left is still a coupon bond's. A stream redeemed on a date, at maturity or by an exercise, is in its final period when every cash flow the buyer still receives before that redemption is scheduled on the redemption's date itself. One with no redemption to come ends with the last scheduled date of what it still pays (#98), under either setting. A coupon that has gone ex is not received, so the rule starts at the first settlement without the coupon before the last, in Australia the day after its record date. AFMA's "from the record date" is read that way, since its formula leaves out a coupon that a buyer settling on the record date still receives.
- Terms with no interest payment keep today's rule on their period dates under either setting, whether they have one principal payment, as a zero has, or several. AFMA's rule is for coupon bonds, and a 10-year zero, which has one payment for its whole life, must not be discounted at simple interest.
- "With the redemption" means scheduled on the date the final redemption is scheduled on. A cash flow scheduled after it keeps its own scheduled date. A schedule with no principal payment has no such date, and every cash flow goes to its scheduled date. The mapping from the constant to a date is one method, `DiscountTo.dateFor(CashflowSchedule)`, which `PricingTerms.Builder` and `AbstractBond.discountTo()` both use. A test goes through a bond and through `CashflowInstrument`.

**Compounding** (Built, #92). `rate.DayPeriodCompounding(int periodDays, int yearDays)`: the factor over t years of actual/364 is (1 + y·periodDays/yearDays)^(364·t/periodDays). With 182 and 360 it is Banxico's formula. The basis pairs it with `ACTUAL_364` (Built). It implements the open `Compounding` interface, so nothing else changes.

**Settlement** (Built, #92; `Swap`, #99). `BondMarket.Builder.setSettlementChange(LocalDate firstTradeDate, int offset)` adds a dated lag. `Market` gains the default method `getSettleDelay(LocalDate tradeDate)`, which returns `getDefaultSettleDelay()` unless a change applies. The change is a record, `market.SettlementChange(LocalDate firstTradeDate, int offset)`, which `BondMarket.getSettlementChange()` returns, empty by default, so that a builder made from a market keeps it: `BondMarket.Builder` and `CustomBondMarket.Builder`, which both copy markets. Setting the default lag drops a change that was copied, so that the lag the caller sets is the one used, and keeps one the caller set. `clearSettlementChange()` removes either. A negative offset is refused, as a negative default lag is. A market's `equals` and `hashCode` include it. Every place that turns a trade date into a settlement date reads it, so that a quote and the bond agree:
- `Market.getSettleDate(tradeDate)`, from which every quote takes its settlement date, and so the engine;
- `Bond.settleDate(tradeDate)` and `Swap.settleDate(tradeDate)`, on the instrument's settlement calendar, as `AbstractBond.settleDate` does today. Every method of `Bond` that takes a trade date, and no settlement date, settles on it (Built, #98), so a bond with a calendar of its own, or one not yet issued, has the same settlement in each;
- `CurveBootstrapCalculations`, which goes back from a settlement date to a trade date. It keeps today's count back in business days, and only the lag is chosen by date: the new one when the trade date it gives is on or after the change, and the old one otherwise. With no change of lag, every result is today's. Where a change makes the lag longer, no trade settles on some dates just after it. A curve based on one of them takes the old lag, so its quotes settle after its base date.

**Rounding** (Built, #92, and `SettlementAmount`, #94, with the recovery of its unit, #96). `market.SettlementRounding(Rounding price, Rounding accrued, Rounding amount, double perFace)` is a setting of the market (R-37). `perFace` is the face amount that the price and the accrued interest are rounded per, positive and finite. `Rounding` (section 2.4) truncates first where `truncateTo` is given, then rounds; it refuses a negative number of places, a `roundTo` of more places than `truncateTo`, and `RoundingMode.UNNECESSARY`. It reads a `double` by its shortest decimal form, so 1.005 is a tie, and refuses NaN and infinity. Both builders copy the setting, and a market's `equals` and `hashCode` include it. The setting is `BondMarket.getSettlementRounding()`, a default method that returns an empty `Optional`, set by `BondMarket.Builder.setSettlementRounding`. `instrument.SettlementAmount.of(bond, analysis, faceAmount)` reads it from the bond's market, and refuses a market that has none, naming it. An overload takes the caller's own. It is a record of the price and the accrued interest per `perFace` of original face, each rounded, and the amount: their sum, times `faceAmount` over `perFace`, rounded. `faceAmount` is original face, as a trade's is, so a bond partly repaid needs no factor from the caller. `PRICE` and `ACCRUED` are for the bond's original notional N, so each is multiplied by `perFace`/N. That is done in `BigDecimal`, each double read by its shortest decimal form as `Rounding` reads it multiplied exactly first and divided last, to 34 digits, and the market's rule is applied to the quotient, with no rounding before it. The amount is found the same way. (With N = 300, `perFace` = 100 and a price of 300.015 the quotient is 100.005, a tie; dividing first would put it below.) A dirty price has the accrued interest in it, which is then given and not added. Where the bond has a yield view, its price may not be in money, so the money price is u × `PRICE`, with u = (`PRESENT_VALUE` − `ACCRUED`)/`PRICE`, or `PRESENT_VALUE`/`PRICE` when dirty. The quotient has the last bits of two sums in it, which could decide a tie, so the unit is not used as it is. Until #96 it was rounded to 12 decimals, which an index ratio has and an outstanding share of a third does not. In this order, it is taken:
  1. where the bond's quotation is `OUTSTANDING` or `toStatedMaturity()`, as the share outstanding O/N, from the bond's own repayments and not from the quotient. The quotation is asked, since a caller's own unit may be near the share and not be it: 0.499999999999 with half outstanding. O is N less each repayment scheduled by settlement, in `BigDecimal`, each read by its shortest decimal form, so amounts given in decimals leave exactly the share they say: a repayment of 66.6666666667 of 100 leaves 0.333333333333, and not a third. An amount that is itself a quotient, as an equal instalment is, has the rounding of a `double`, so a share within 5e-16 of a fraction of a denominator up to 1,000 (found by its continued fraction) is that fraction. A share of at most 12 decimals that is not such a fraction is at least 1/(10^12 × 1,000) = 1e-15 from each of them, so it is never taken for one;
  2. as its rounding to 12 decimals, where that is within 1e-14 of it, relative to it: an index ratio;
  3. otherwise there is none to recover, and the money price is the difference.

  In the third case the last bits can decide a tie, which the Javadoc says. Twelve decimals are for a unit below 10. A larger one, a unit of account's, has fewer in a `double`, so the bound is 13 significant digits (Built, #98): 8 decimals for a UF of 37,000. Until then twelve decimals of it held the last bits of the measures.

  Nothing but u is rounded: the money price is `PRICE` times the share or the unit, multiplied first and divided last. So with a third outstanding 99.015 is 33.005 in money, a tie, and 99.0149999999988 is just below it, 33.00 to two places half up. A trial of the 362,355 shares that 2 to 1,000 equal instalments leave of five notionals recovered every one, and none of 200,000 shares of 12 decimals was taken for a fraction that it is not. At a price of 0 there is no u, and the money price is the difference. The analysis must then have `PRESENT_VALUE`, and always `PRICE` and `ACCRUED`. Tests: a notional of 1,000,000 with a price on a tie and one just below it (100.0049999999996 is 100.00 to two places, half up), and a view with a unit other than 1. A measure it lacks is refused as `Analysis.get` refuses it. Two types of one country whose rules differ have two markets. No calculation calls it. `MsrbRounding` (Built) stays.

## 6. Perpetual bonds (R-21)

Built (#97).

The generator makes coupons to a horizon: the first regular date on or after 1 January 2190, or on or after 50 years past the last date the leg changes, if that is later. Where the cycle is longer than 50 years, as that of a 43-month period is (172 years), it is one cycle past the later of 1 January 2140 and 50 years past that date, so that an old leg and a new one have dates to settle on before the cycle starts. It is inside the years of the calendars that hold Easter, which end in 2199 (`WesternHolidays`). Where the leg's calendar does not reach the horizon, the generator uses it through `WeekendsBeyondCoverage` (section 11), for a perpetual leg only. The date is fixed, so the terms do not depend on when they are made, and it serves the old undated gilts as well as a new issue. A semi-annual bond issued today has about 330 coupons before it. Settlement on or after the cycle's start is refused, naming both dates, since the tail needs the whole cycle, and so is one on which a coupon of the cycle is ex-coupon, as cash flows of a caller's own may have. `PricingTerms.Builder.setPerpetualTail(PerpetualTail)` adds what follows, `PerpetualTail(LocalDate cycleStart, LocalDate last)`: the cash flows scheduled after `cycleStart` and up to `last`, repeated without end. The cycle ends at the horizon. Its length is the least common multiple of the period and 48 months, so it holds whole periods and whole leap cycles: 4 years for the usual frequencies, 12 for a period of 9 months, 44 for 11. A perpetual leg whose last segment is on a schedule in days is refused at `build()`, naming the schedule: its periods need not be equal in the day count of its amounts or of its yield, so no short cycle stands for the rest (182 days on 30/360 would be out by 0.8 per 100 at 1%). No perpetual that pays on one was found. The last date a leg changes is the latest of its option dates, its reset dates and its coupons' `repeatsFrom()`.

**How it is built.**
- **The dates are counted forward.** With no maturity there is none to count back from, so a perpetual leg's regular dates run from its first regular date, or else from the segment's start, whatever its stub convention; one that starts off its roll day needs a first regular date. A last regular date is refused, naming `lastRegularDate`. Each earlier segment runs on its own dates past the horizon and is cut at the start of the next, as a dated leg's runs to the maturity.
- **The default yield basis** is section 2.5's, on the same forward dates: where the market measures time in coupon periods, `BondDefaults` takes the grid from the schedule that the generator makes, from the first regular date or the segment's start, and not from the leg's stub convention. Segments are on one grid if those schedules are, and ones that differ in period, roll, day count or grid ask for a yield basis, as those of a dated leg do. So does a period that no `Frequency` has, such as 9 months, where the basis is on coupon periods.
- **A perpetual is given as a leg**, with `setLeg`. The flat settings need a maturity date, and gain no setter for its absence.
- **`CouponPeriod.last` is false for every period.** The horizon's coupon is not the leg's last, and a coupon that treated it as one would have that amount repeated.
- **The last segment pays each period.** One with no coupon, or with interest at maturity, is refused, naming `coupons`. Only its coupon must say from when it repeats, and only its schedule must be in months.
- **What counts as a change:** the leg's start, each segment's start, a first regular date, the last segment's `repeatsFrom()` (`LocalDate.MIN` for a coupon whose terms never change), an ex-coupon date replaced, and an option's last exercise date. A leg does not know its bond's options, so `CashflowGenerator.generate(BondTerms)`, new, gives the cash flows of a bond's leg with a horizon past them, and `generate(Leg)` those of the leg alone. A change that puts the horizon after the year 9999 is refused, naming what changes.
- **A call exercisable at any time** needs an expiration date, since a perpetual has no maturity to take it from: `AmericanOptionStyle`'s builder asks for one, as it does today. It gets no default, because the last date is an approximation that the caller should see. For a period of up to 12 months, one up to 1 January 2140 leaves the horizon where it is, and the Javadoc of `Maturity` says so.
- **A cycle holds its leap days.** Where the cycle that ends at the horizon would span the end of February of a century year that is not a leap year (2200, say, after a change between 2150 and 2154), or would end on 28 February of one with month-end dates, it would hold a day too few and repeat that, and the errors below would not hold. The horizon is then one cycle later. One move is enough for a cycle of up to 50 years, which a period of up to 12 months always has. A longer cycle is left as it is.
- **`LegCashflows`** gains the component `Optional<PerpetualTail> tail`. Its `redemptionDate` is the end of the last cycle for a perpetual leg, which has no redemption. Both dates of the tail are the scheduled dates of coupons: adjusted where interest follows the adjustment, so that the filter and the growth read one pair of dates.
- **`PrincipalTerms.repaysOnlyAtMaturity()`**, a new default method, false, says that a leg with no maturity repays nothing. `BulletPrincipal` answers true. Any other that repays its notional is refused on a perpetual leg, naming `principal`, a caller's own that does not say so among them. One that repays nothing (`repaysNotional()` false) goes with it.
- **The calendars wrapped** are the schedule's and the ex-coupon rule's. A floating coupon's observation, and a business-day day count, hold calendars that the generator does not see, and where one ends before the horizon the caller wraps it. Until then `build()` refuses a coupon's own day count, with the calendar's `YearNotCoveredException`, since the coupons are measured there. An observation's calendar, and a yield basis's day count, are read later, and give `INVALID_INPUT`.
- **`PricingTerms.build()` checks a tail** given with any cash flows: at least one is scheduled in the cycle, none after it, no principal in it, no option after the last of them, and no `DiscountBond` time measure. A yield view brings its own cash flows, known only at a settlement date, so the compiled walk makes the checks of the cash flows again on those, and one that fails is `INVALID_INPUT`. The library's own views pass. `calc` takes the two dates alone, since it may not use `pricing`.
- **A quotation's own basis** is known only at a settlement date. Of the library's, `simpleYield` and `toStatedMaturity()` are refused at `build()`, and `discountMargin()` is not: its period chain is geometric over a cycle, so a floating perpetual, or one that floats after a fixed segment, has a price from a margin and a margin from a price. A test takes one there and back. A caller's own view with a basis that is not geometric is `INVALID_INPUT` when it is asked.
- **A lattice model that values the bond on the curve**, as `LatticeModel.bdt()` does one with no rate-dependent option, uses the discounting model there, so its OAS and bump measures have values. `VEGA` is `NOT_APPLICABLE` all the same (section 8). On its lattice, every model measure is.
- **The lives** come by two ways, and both are `NOT_APPLICABLE` where the bond is not redeemed: `ModelValuation.lives` throws `UnsupportedOperationException`, which the engine maps for the lives alone, and where the engine reads them from the z-spread's walk (a rate-dependent option under a model that values none) it asks the walk whether it redeems. A bond with no exercise date to come is refused before either, so its lives need no curve to be `NOT_APPLICABLE`.

**Which legs may have it.** The tail holds for payments that repeat. `CouponTerms.repeatsFrom()` gives the date from which a coupon's terms no longer change: the last rate step of a fixed coupon, and `LocalDate.MIN` for a floating one, whose terms never change. It is empty by default, so a perpetual leg with a caller's own coupon that does not answer it is refused at `build()`, naming the coupon. An indexed perpetual leg is refused too: its payments grow without end, and no source for one was found.

The compiled walk values the tail as one slot, with C the present value of the cycle's cash flows and g = DF(cycleStart)/DF(last), the growth over the cycle:

    tail = C / (g − 1)

- **Level payments on a yield** (a fixed coupon that pays R/M, time in coupon periods): g is (1 + y/f)^n for the n periods of the cycle, so the sum is exact, and for a regular bond the whole is the DMO's `v^(r/s)[d1 + d2·v + c·v²/(f(1 − v))]`. A test compares the two for undated gilt terms to 1e-10 per 100, and shows that the horizon does not change the value. A perpetual that pays every 9 months is held to its closed form too. Another builds a perpetual on today's US corporate market and one on Wellington's calendar, which ends in 2052.
- **Payments that vary with the days** (a fixed coupon on actual/365, say): the cycle repeats the amounts and the times of four years, leap day included. It leaves out the leap days that century years do not have. Where interest follows the adjusted date, or a payment is discounted to its payment date, it also takes the cycle's weekends as repeating, which they do not exactly. The first leap day it counts and the calendar does not is that of 2200. The error, for a 5% annual coupon on actual/365 with an annual yield, settling on 1 January 2026, against 6,000 years summed one by one outside the code:

  | Yield | Value, about | Discount time on actual/365 | Discount time in coupon periods |
  |---|---|---|---|
  | 5% | 100 | 1e-7 | 3e-6 |
  | 3% | 167 | 2e-6 | 9e-5 |
  | 1% | 500 | 2e-5 | 4e-3 |

  On actual/365 the day too many in an amount is nearly offset by the later payments' longer discounting. In coupon periods nothing offsets it. A cycle of 400 years would be exact, and would make each such bond over twice as many cash flows for a difference below 1 part in 100,000 of the value. Level payments with their discount time on actual/365 have an error of the last column's size and the opposite sign. The errors are larger where weekends or holidays count and are not offset: interest on adjusted dates with unadjusted discount times, or discount time on business/252. They are then about 1e-4 at 5%, 3e-3 at 3% and 0.3 at 1%, the last being 6 parts in 10,000 of the value. So four years is the rule, the Javadoc states these errors, and a test holds the six cases of the table, and the weekend case, to them.
- **The yield's compounding must repeat too.** The sum is geometric only where the discount factor over a cycle is the same for every cycle. With simple interest it is 1/(1 + y·t), whose sum has no finite value at any yield, though g would be above 1. So `Compounding` gains the default method `isGeometric()`, false, and `PERIODIC`, `CONTINUOUS`, `DayPeriodCompounding` and the discount margin's own answer true. `SIMPLE`, simple discount, `SimpleFractionCompounding`, and a caller's own that does not say so are not. The third has a finite value, but its factor is simple in the fraction of a period in each payment's own time, so it need not repeat from one cycle to the next. It is the Treasury bill's investment rate, which no perpetual is quoted on. `PeriodicCompounding` and `ContinuousCompounding` can be subclassed, so each answers true for its own class only. The rule is for the basis's main compounding, not for its final-period basis, which the US markets have as simple: settlement is always before the last cycle, so only a stream that a call redeems can reach that basis, and its value is finite. For a bond with a tail:
  - a yield basis or a quotation's that is not geometric is refused at `build()`, naming it, `simpleYield` and `toStatedMaturity()` among them, which need a maturity;
  - one named in a `YieldQuote` or in `Measures.yield(basis)` gives `INVALID_INPUT` naming it, for a price from a yield and for a yield from a price. Tests have both, for `SIMPLE`, for `SimpleFractionCompounding` and for a caller's own;
  - `calc`'s compiled form, which a caller may use alone, refuses it too, where its discounting on a yield is made. A stream with a tail is never in its final period there, and never solved as one payment, however few come before the tail.
- **On a curve**, it repeats the forward rates of the cycle beyond the horizon, whatever the curve's compounding: that is the rule's meaning there.
- **A floating coupon** is projected to the horizon, and the projections of the cycle are repeated after it. That is a rule of this library, not an exact value: what a rate path says of later years is not used. On a discount margin the index is held, so only the days vary. The Javadoc says both.
- **g ≤ 1** has no finite value: the walk's present value is infinite there, with the sign of the cycle's present value, so negative coupons on a positive notional are worth −∞ and no issuer's call is exercised against them. One whose payments net to 0 has no limit there, and is refused like the others. Just above the edge its C and g − 1 both go to 0 and their quotient, which has a limit, is lost to rounding, so where g − 1 is below 5·10⁻⁴ the tail is extrapolated from three points above, by a parabola in the tail over the discount factor of the cycle's end (`CycleTail`). A rate outside the compounding's domain on any date of the cycle, which a curve and a spread can give at its start alone, has no value either. Nor has one outside it at settlement, where the curve's base date is earlier and settlement's own factor is divided out. A rate of 0 or more is in the domain without asking only where the compounding is geometric: simple discount has an upper limit. A cycle that pays nothing, after a step to a rate of 0, has a tail of 0 at every yield, and the bond a finite value: its payments of 0 are not discounted, since so far ahead the factors of a negative yield are out of the range of a `double`. Each solve is kept away from it:
  - a yield or a z-spread solve of terms with a tail narrows its bracket to the values with g > 1 and both of its discount factors positive, as `ModelValuation.getAllowedSpread` (Built) does for a lattice. g rises with the yield and with the spread, so the edge is found by at most 60 bisections of the solver's bounds, and the lower bound is the first point above it. With an exercise date the search is on the value of the whole walk, in the domain, since a call may redeem the bond where the tail has no value: a bond called years away has a negative yield from any lower bound under an optimal exercise. A range with no such value at all is `NOT_CONVERGED`, for the OAS as for the z-spread. On the curve the OAS keeps its upper bound as given and is narrowed at the lower end alone, and a price that no spread in the range gives is `NOT_CONVERGED`, as for the z-spread (F-001 design, section 20.4);
  - in a yield to worst, the walk that never redeems is +∞ where g ≤ 1 and the coupons are positive, so the lowest price is a full redemption's. Where some walk redeems in full, the solve keeps its own bounds, and a bond priced above a near call can have a negative yield to worst. Where none does (no call, or partial calls only) the bracket is narrowed as above. With negative coupons that walk is −∞ there and is itself the lowest, so the bracket is narrowed to its values too;
  - a yield or spread that is quoted, not solved, with g ≤ 1 is `INVALID_INPUT` naming it.
- The tail's derivatives in y are the closed form's, by the same `Discounting` calls.
- Where the walk's redemption is the tail, `REDEMPTION_DATE`, `REDEMPTION_PRICE`, `AVERAGE_LIFE` and `MAXIMUM_LIFE` are `NOT_APPLICABLE`. Where a call redeems the bond they have their values.
- On a model's lattice a perpetual bond is `NOT_APPLICABLE` until F-004 designs it: `ValuationModel` gains the default method `valuesPerpetualTail()`, false, which `DiscountingModel` overrides. The engine's check is that the model answers false and does not value the bond on the curve (`AnalysisRun.onCurve()`), where a lattice model uses the discounting model.

`Bond.getMaturityDate()` throws `IllegalStateException` for a perpetual bond. `isPerpetual()` asks first.

## 7. Options and sinking funds (R-19)

Built (#96).

Calls, puts, partial calls, mandatory tenders and pre-refundings are today's (`option`), built in through `OptionHostBuilder` (Built), which the new builders implement.

A sinking fund's mandatory payments are always scheduled principal, in the bond's cash flows, so the notional, the accrued interest, the yields and `cashflows(scenario)` need nothing more. The issuer's two rights are options beside them.

**Delivery.** `option.EmbeddedDeliveryOption` is new: the right to meet the scheduled repayments on given dates by delivering bonds. The issuer then pays, for the notional n due on a date, the lower of its price P and its market value V, V being the value of the same notional of what remains of the bond after the payment.
- Under a lattice whose strategy for the option is an optimal one, the walk replaces the repayment n·P at a node by n·min(P, V). With any other strategy it leaves n·P. This is one new step in the lattice's walk (`calc.CashflowOASCalculations`), on a question any option may answer: `EmbeddedOption` gains `isDelivery()`, false by default.
- The order at a repayment date d, going backward, is:
  1. The flows scheduled after d are added and the value is discounted to d, where the walk stops as it does for an option's date. V is this value for each unit of the notional left after the payment.
  2. The repayment on d is added as n·min(P, V), and d's other flows whole. Where the payment is made on a later business day, P is discounted from the payment date to d before it is compared (the walk's `gap`).
  3. The options exercisable on d are taken in the walk's order, from the last: the holder's, the issuer's partial and then full redemptions, and a certain one (`EmbeddedOption.WALK_ORDER`; F-006 design 3.5).
- So a call on d replaces the repayment and its delivery together. A delivery option is not one of the walk's evaluations, and is never exercised as a redemption.
- `build()` refuses a delivery date on which the bond has no scheduled repayment, and the date of the last repayment, after which no bond is left to deliver. It names the date.
- The dates are given as a list, or as a `BermudanOptionStyle` with its days of notice, and must be in strictly increasing order. A date whose notice has passed at the trade is not deliverable, as for any option. No other style is accepted, since the right is tied to dates of repayment.
- `EmbeddedOption.remainingEvaluations` and `remainingEvaluationsForModel` leave a delivery option out, so no walk evaluates one. `EmbeddedOption.deliveryDates(options, tradeDate, convention)` gives the lattice's walk the dates on which one is in force and optimal. `isExercised` answers false, and `getCashflowOnExercise` a payment of nothing.
- **The comparison is per unit of the notional left after d's payments.** Where a caller's own pattern has two repayments scheduled on d, each is compared with the same V.
- **A negative notional.** P and V are sizes per unit, each amount over the notional it is of with both signs kept, so the bond of −N is worth minus the bond of N, here and for the extra payment.
- **Where the refusals are made.** `EmbeddedOption` gains `checkSchedule(CashflowSchedule)`, which does nothing by default. `PricingTerms.Builder.build()` calls it for each option, so a `CashflowInstrument` is checked too, and `BondTerms`' constructor does, for a dated leg, so that terms are refused when they are made (R-05). The dates compared are the scheduled dates of the repayments: where interest follows the adjusted dates, those are the adjusted ones, and the message lists them. `BondTerms` knows the schedule's own dates too, so it refuses an extra payment on one that the adjustment moved, a coupon's or the maturity, naming the date it is scheduled on: the option would otherwise pass for one with no mandatory payment beside it. An uncertain repayment, which today only a caller's own schedule can have, has its date checked and not its price. A payment after it has its price checked where that does not depend on the notional left, which is then not known. An indexed leg's prices are compared with its real cash flows, before indexation (Built, #98).
- The option has a value only where the convention gives it an optimal strategy: `ALL_OPTIMAL`, or a convention built with `setStrategy(EmbeddedDeliveryOption.class, OPTIMAL)`. The conventions that consider full calls alone (`ONLY_OPTIMAL_CALLS`, the US corporate and municipal markets', and `FIRST_CALL`) and `US_TREASURY` give it none, as they give none to a partial call. The Javadoc of both new options says so, and shows the setting. No market's default changes.
- A walk that does not model rates (`CompiledCashflows`: the yield, the yield to worst, the z-spread) ignores a delivery option, whatever the convention. So the yield is on the scheduled cash flows (R-20), and `toStatedMaturity()` is not disturbed.
- `isExerciseRateDependent` is true for an optimal strategy, so under `DiscountingModel` the OAS measures are `NOT_APPLICABLE`, as for a call.

The notional outstanding falls by n either way: the bonds delivered are retired.

**The extra payment.** `option.EmbeddedSinkingOption(dates, fractions, prices)` is new: the right to redeem more on given dates, a fraction of the notional left after the date's mandatory payment. It is a partial call whose size is a fraction, and the convention and strategy exercise it as they do `EmbeddedPartialCallOption`. The walks redeem a share already (`CompiledCashflows.redeemInPart`, Built, and the lattice's). One of everything left ends the stream in both, as a full redemption does, a partial call's among them (Built, #96, in the compiled walk, which reported the maturity as the redemption until then).

Its parts:
- `EmbeddedSinkingOption` has a `BermudanOptionStyle`, and a fraction and a price for each of its dates. The dates are in strictly increasing order, and there are as many fractions and prices as dates, or the argument is refused by name. A fraction is above 0 and at most 1. A price is for the original notional, as every option's is, and not negative.
- The price may differ by date, and `EmbeddedOption.isExercised` is not told the date. So `EmbeddedOption` gains an overload that takes the exercise date first, which calls the other by default, and the walks call it. The option's answer without a date is the first date's.
- Its type is its own, and not a call's, so a convention that considers calls alone leaves it out. `OPTIMAL` and `ALWAYS` redeem none of the holder's bonds, as for a partial call: the portion is the strategy's (`OPTIMAL_PROPORTIONAL` for the fraction, `OPTIMAL_FULL` for all). The Javadoc shows `setStrategy(EmbeddedSinkingOption.class, OPTIMAL_PROPORTIONAL)`. `isExerciseRateDependent` is true for an optimal strategy alone, as a partial call's is.
- `WithOptionsBuilder` gains `addDeliveryOption()` and `addSinkingOption()`. The second's builder has `setFraction` and `setPrice` for one value on every date and `setFractions` and `setPrices` for one each. The fraction is required, and the price is by default the size of the original notional, as a call's is.
- The refusal of a second price compares the two per unit of notional, to 1e-9 of the price, in `checkSchedule`. A date with no mandatory payment has none to differ from, and the fraction is then of the whole notional left.

The walks take the share f of the notional N before the date's mandatory payment m, and scale the rest, m included, by 1 − f. That retires fN + (1 − f)m, which is m + f(N − m): the mandatory payment whole and the fraction of what it leaves. The cash is the same too when both have one price (but for the days' discount on m, where its payment moves to a later business day), so `build()` refuses an extra payment whose price differs from that of a mandatory payment on its date. With a delivery option as well, an extra payment that is forced (`ALWAYS_PROPORTIONAL`) is paid at its price on the whole share f, and delivery applies to the rest. An optimal one is never made where delivery is worth anything, because V is then below P.

Tests:
- one step worked by hand: the price with the delivery option is the price without it, less n·max(P − V, 0) at each node, weighted by the node's state price;
- a call and a delivery option on one date, at one node: 100 outstanding, 3 of interest, 20 repayable at par and the rest worth 0.98 a unit. The value is 101.0 with the call at 100, and 100.0 with it at 97, where a delivery taken after the call would give 99.6;
- 100 outstanding, 5 mandatory and a fraction of 0.05, both at par: 9.75 is retired, and 90.25 is left;
- the two refusals of a delivery date, that of a second price, and that of an extra payment on a date the adjustment moved;
- the bond of negative notional, with each option, is minus its mirror;
- a bond with a delivery option and a volatility of zero, on a curve where V is above P on every date, has the value of the same bond without it;
- after a quarter of the issue is retired, the present value, accrued interest, `DV01` and `notional` are the same with the option and without it;
- 5% annual, five years, 20 repaid each year, at 8%: 92.445 on the scheduled cash flows and 88.022 to stated maturity, with the delivery option and without it.

## 8. Measures

Built: the column of a fixed and an amortizing bond, a sinking fund's among them (#94, #96), the floater's column (#95), the perpetual's (#97), the inflation-linked bond's (#98), the swap's, with `PAR_RATE` (#99), and `DISCOUNT_MARGIN` for the bonds that are built. So every column is.

What each instrument answers. V is a value, N is `NOT_APPLICABLE`.

| Measure | Fixed, amortizing | Floater on a margin | Inflation-linked | Perpetual, not called | Swap |
|---------|---|---|---|---|---|
| `PRICE`, `PRESENT_VALUE`, `ACCRUED` | V | V | V | V | V |
| `YIELD`, yield risk, `DV01` | V | V, on index plus margin | V, real | V | N, no yield basis |
| `DISCOUNT_MARGIN` | N | V | N | N | N |
| `YIELD_TO_WORST`, `WORST_DATE`, `WORST_PRICE` | V | V | V | V, the date and price N | N |
| `PRICE_TO_WORST` | V | V | V | V | N |
| `REDEMPTION_DATE`, `REDEMPTION_PRICE`, `Z_SPREAD_REDEMPTION_DATE` | V | V | V | N | N |
| `Z_SPREAD`, `OAS` and their risk | V | V | V | V | N |
| `EFFECTIVE_DURATION`, `EFFECTIVE_CONVEXITY` | V | V | V | V | V, N at a value of zero |
| `EFFECTIVE_DV01`, `KEY_RATE_DV01` | V | V | V | V | V |
| `VEGA` | as F-001: V under a lattice | same | same | N | same |
| `AVERAGE_LIFE`, `MAXIMUM_LIFE` | V | V | V | N | N |
| `PAR_RATE` | N | N | N | N | V |

The perpetual's column is for a fixed coupon: one on a margin has `DISCOUNT_MARGIN`, and its `YIELD` is the index plus the margin, as the floater's column has them (R-33). It is for the discounting model and for a lattice model that values the bond on the curve. Where a model values the bond on its lattice (one with a rate-dependent option, or any bond under `LatticeModel.Scope.ALL`), `OAS` and its risk, the `EFFECTIVE_` measures, `KEY_RATE_DV01` and `VEGA` are N, and so are the lives, which come from the model's spread. An `OASQuote` there makes every measure N, since the present value is the model's (section 6).

`GoalOneSweepTest` (Built; every instrument, #100) has every column and asserts this table for each model, so that any other outcome fails. It has each instrument of R-51: a bullet, a stepped, a zero-coupon, an interest-at-maturity and a callable bond, a floating-rate note, a fixed-to-float bond, an amortizing bond, a sinking fund, a perpetual, an index-linked bond, a swap of fixed against floating and a basis swap. It also has section 15's range accrual note, an instrument the library does not have. The zero-coupon, stepped and interest-at-maturity bonds, and the fixed-to-float bond and the range accrual note, which are quoted `NOMINAL`, follow the first column, and the basis swap the last.

### 8.1 Projections move with the curve (R-53)

Built (#95).

`model.CurveShiftable` is a new interface with one method, `FactorPath<?> shifted(CurveShift shift)`. For scenario-dependent terms, the engine looks at each factor named by the cash flows that the buyer still receives (`Cashflow.getScenarioSymbols`, `isPending`, Built). A coupon that is past needs no index: a bond whose floating coupons are all past, its later ones fixed, is bumped as a fixed bond is. For the others:
- if there is at least one and all are `CurveShiftable`, a curve bump recompiles the cash flows on the shifted factors and discounts them on the shifted curve. `ValuationModel` gains the default method `ModelValuation prepareShifted(ValuationRequest shifted, ModelValuation unshifted, CurveShift shift)`, which throws `UnsupportedOperationException`, and so gives `NOT_APPLICABLE` for a caller's model that does not have it. The request holds the shifted curve and factors:
  - `DiscountingModel` prepares it as any request;
  - `LatticeModel` builds its lattice on the shifted curve. A lattice held in the scenario is rebuilt on its own curve, shifted, with its dates and volatility, and refused if it is a caller's subclass, as `withCurveShift` does today (Built, `requireRebuildable`). The walk is over the recompiled cash flows;
- otherwise, or where scenario-dependent terms name no factor, the bump measures stay `NOT_APPLICABLE`, with today's message, naming the factor there is.

`model.ForwardRatePath(Symbol<RatePath> index, ZeroRateCurve projection, Period tenor, InterestRateBasis basis, DoubleDateSeries fixings)` is new. It takes one more argument, `LocalDate firstProjected`, by default the projection curve's own date, and refused before it. For an observation date t:
- before `firstProjected`, the fixing is required. Where there is none it throws `MissingFactorException` (Built), which the engine reports as `MISSING_DATA`, with a message that names the index and the date: the exception gains a constructor `(Symbol<?> factorKey, LocalDate date)`, and the path is given its index's symbol. It never projects one, and no shift moves it;
- on or after it, a fixing is used where there is one, and otherwise the forward `[P(t)/P(t + tenor) − 1]/τ`. So today's rate is projected until it is published.

**When a term rate's forward starts.** The rate of a date t runs from t itself. That is so of a rate dated by the day it takes effect, but a EURIBOR fixing is for a deposit that starts two TARGET days later: its forward is F(T₀, T₁) of `sources.md` part A 3.2, from the reset and not from the fixing. `ForwardRatePath.startingAfter(int businessDays, Calendar calendar, DateAdjustment endAdjustment)` (Built, #99) gives the same path with the forward of t taken from s, that many business days after t, to s plus the tenor, moved by the adjustment on that calendar. Fixings are still looked up by t, and `firstProjected` is still a fixing's date. A path made without it is as it was. A shift keeps the days, the calendar and the adjustment, or the bumps would be projected from other dates than the value. A second call replaces the first. Negative days are refused (`businessDays`), and an `overnight` or `stepped` path refuses the call with `UnsupportedOperationException`: an overnight rate runs from its own day, and a stepped one is dated by the day it takes effect. A floating-rate note fixed ahead of its periods needs it too, and the Javadoc of the constructors and of `TermRateObservation` says so.

A caller whose fixings are due up to a later date than the curve's, the trade date for example, gives that date. Its shift moves the projection curve and leaves the fixings. The projection and discount curves move by the same shift, so their basis is held. `ForwardRatePath.overnight(index, projection, dayCount, fixings, fixingCalendar, firstProjected)` makes the path of an overnight rate. A day count may give a business day no time, as a 30/360 one does from the 30th to the 31st: a forward for that day is refused when it is read, naming `dayCount`. The one factor would pass over such a day, so the path offers it (`projectedFrom`) only where every night is known to have time, on a day count that gives some to every calendar day, or on Business/252 with the fixing calendar's own days. Otherwise the days are read one by one. Its forward on a business day t is [P(t)/P(t′) − 1]/τ(t, t′), t′ the next business day of the fixing calendar, three days on from a Friday. On a day that is not a business day it answers the rate of the business day before, a fixing or a forward, as compounding by calendar day needs (Mexico's Bondes).

`ForwardRatePath.stepped(index, projection, tenor, basis, effectiveRates, maximumDaysHeld, firstProjected)` makes the path of a rate set at auctions, dated by the day each takes effect. Before `firstProjected` it answers the latest rate in effect (`DoubleDateSeries.stepValue`, Built), and is `MISSING_DATA` where that rate is older than `maximumDaysHeld` or the date is before the first rate, so an auction left out of a weekly series is noticed. From then on it answers the latest rate in effect while that is no older than `maximumDaysHeld`, and after that the forward. A held rate does not move under a shift.

`overnight`'s path alone implements `CompoundedRates`, and its `projectedFrom`, where it offers the one factor, is the business day after its last fixing, or `firstProjected` if that is later, so no given fixing is passed over. A test leaves out yesterday's fixing: the coupon is `MISSING_DATA`, unshifted and under a curve bump. Another leaves out today's, which is projected and moves with the bump. A callable floater on a held lattice has a test: its bump equals the difference of two analyses, each with the lattice and the projection built on the shifted curve by the test. `IndexPath`'s shift returns itself: the inflation projection is held, so the real rate moves. A `ConstantRatePath` or a caller's plain `RatePath` is not shiftable, as today.

Two tests, of a floater with no spread, projected and discounted on one curve of continuously compounded zero rates, settling on a coupon date. With the next coupon's fixing known, its value is (1 + c·τ)·P(T₁)·100, so its effective duration is the time to the next payment, T₁, to 1e-6. With it not known, the value is par on every shifted curve, and the effective duration is 0 to 1e-9.

### 8.2 The swap (R-55)

Built (#99).

`Swap.getPricingTerms()` gives one schedule. Each cash flow is a `SignedCashflow`, which implements `Cashflow` alone. It answers `getCashAmount` with its leg's amount, on the leg's outstanding notional, times +1 or −1. That notional is found once, when the swap is made: a leg's repayments are certain (section 2.2), so it needs no scenario. Its `getNotionalAmount` is 0, and `isPrincipal` is false. What its leg's cash flow answers for `isInterest`, `isCertain`, `isLimited` and `getScenarioSymbols` is passed on, so a floor is noted and a projection moves with the curve. So the engine adds the legs' present values and needs no idea of a leg. A leg that repays its notional is allowed: two legs with one `ScheduledPrincipal` are an amortizing swap, whose repayments cancel. The schedule's original notional is the size of the first leg's, for `PricingTerms.notional` alone: no amount is on it.
- **Its scheduled date is its payment date.** The engine drops a cash flow once its scheduled date has come (`Cashflow.hasOccurred`, Built). A bond's coupon belongs to the seller from then, but a party to a swap is still owed a payment that is due later: two business days later for a SOFR swap. The accrual end is kept for `InstrumentCashflow`. A test values a swap on the day after a period's end, and finds that period's payments in it.
- **`ACCRUED`** is the legs' accrued interest, signed, from `setAccruedInterest`. It is for information: the price is dirty, so no value uses it.

The price convention is `DIRTY_PRICE` and there is no yield basis.

`SwapTerms` refuses, naming the part: fewer than two legs, or none on one side (`legs`); legs in different currencies, or in another than the market's, whose curve discounts them (`currency`); a leg whose payments follow a price index (`indexation`), since inflation swaps are not in scope; a perpetual leg (`maturity`), since the engine's tail is of one cycle and two legs need not share one; and a leg with an ex-coupon rule (`exCoupon`), which a payment that is not an `InterestPayment` would ignore. `SwapTerms.of(market, legs...)` takes the market's calendar.

`PricingTerms.Builder.setSpreadMeasured(boolean)`, true by default, says whether a spread over the curve has a meaning. With cash flows of both signs, a present value can have no spread or several, so a swap sets false. Then:
- `Z_SPREAD`, `OAS`, their risk measures and dates are `NOT_APPLICABLE`;
- the spread held in the effective measures is 0, whatever the quote, so they are risks of the value on the curves;
- a `ZSpreadQuote` or `OASQuote` of 0 values the swap. Any other value of those two is refused with `INVALID_INPUT`;
- a yield is one rate for every payment, as a spread is, and can be none or several for the same reason. So every yield measure is `NOT_APPLICABLE`, on a basis the caller names too (R-55), with `PRICE_TO_WORST`, and so is every measure from a `YieldQuote` or a `SpreadQuote`;
- `PreparedInstrument` refuses its yield and `zSpreadFromPrice` methods with `IllegalStateException`, and `priceFromZSpread` of any spread but 0 with `IllegalArgumentException`.

The effective duration and convexity divide by the value on the curves. They are `NOT_APPLICABLE` at exactly 0. Near 0, as for a swap just struck at its par rate, they are large and say little: `EFFECTIVE_DV01` is the measure to use, and the Javadoc says so.

`PricingTerms.Builder.setNotionalRepaid(boolean)`, true by default, is false for a swap, and the lives are then `NOT_APPLICABLE`. `Bond` sets it from its leg's `repaysNotional()`, since `NotionalOnly` lets a bond be made that pays interest alone.

`PAR_RATE`: `PricingTerms.Builder.setParRate(DoubleFunction<CashflowSchedule> atRate, boolean linear)` gives the whole swap's signed cash flows at any fixed rate x, and whether they are linear in it. With V(x) their value on the curves, the par rate is the x where V(x) = 0:
- **linear**: −V(0) / (V(1) − V(0)), exact. Each leg of a swap type of the catalogue is. What makes a leg so is below;
- **not linear**: a coupon whose basis compounds, `PERIODIC` or `CONTINUOUS`, which pays e^(Rf) − 1, for example. It is solved for with F-001's solver contract, its bounds and its errors (`NOT_CONVERGED` where there is no root in them).

V is the value with a zero spread on the analysis's discount curve, whatever the model (a held lattice's own curve where the scenario has no other). In the second case the residual is per 100 of the schedule's original notional. The settings are `PricingContext.Builder.setParRateSolverConfig`'s, a new one, or by default Brent's method with an accuracy of 1e-12 on the rate and 1e-10 on the residual, at most 100 evaluations, from −10% to 20%. V has no derivative here, so Newton's method, where the caller names it, is Brent's with the note `SOLVER_FALLBACK`. The linear case has no bounds.

**Which leg x is on.** Two new default methods of `CouponTerms` say what the rate of a coupon is, so that a caller's own coupon can have one: `Optional<CouponTerms> withRate(double rate)`, the same coupon at another rate, or for a floating one at another spread, empty by default; and `boolean isLinearInRate()`, false by default. `FixedCouponTerms` puts the one rate in place of its steps. `InterestAtMaturityTerms` has a rate, and so can be the fixed leg of a zero-coupon swap. x goes on every segment of a leg but those with no coupon. A leg cannot take it where another of its segments has no rate, or where some of its interest is certain and some is not: x would be a rate on one segment and a spread on the next.

**When the value is linear in x.** Only what is known to be so is taken to be, since the formula is silently wrong for anything else:
- `FixedCouponTerms` and `InterestAtMaturityTerms` are linear when their basis is `SIMPLE`;
- `FloatingCouponTerms` is when its basis is `SIMPLE`, it has no cap or floor, and its observation adds the spread to what it observed. A new default method, `RateObservation.isLinearInSpread()`, false, says the last; the library's three observations answer true, and a caller's that compounds the spread with the index is solved for;
- and the leg's repayments must not depend on its coupons. A new default method, `PrincipalTerms.dependsOnCoupons()`, true, says so; the library's patterns answer false but for `LevelPayments`. The par rate of a leg with level payments is that of the swap made anew at each x, its repayments with it. A two-year annual leg of 100 against one worth 100, at discount factors of 0.95 and 0.90, has 5.3588%, where the formula would give 4.8649%.

The leg is the first, in the order of the terms, that can take it and whose cash flows are all certain, or else the first that can take it. So a fixed leg comes before a floating one, and the caller of a basis swap chooses by the order of the legs. With no such leg the function is not set.

It is `NOT_APPLICABLE` where the function is not set, and `INVALID_INPUT` where no one rate is the par rate: V(1) = V(0) in the linear case, and in the solved one V is 0 at both bounds, as it is at every rate after the last payment. Otherwise a V with no change of sign between the bounds is `NOT_CONVERGED`, as F-001 R-28 has it. That says nothing of whether there is a root: V may have two inside the bounds, as one of (x − 0.05)² − 0.0025 has at 0% and 10%, and the caller then narrows the bounds to the one that is meant. Where V changes sign and has several roots, the solver gives one of them. With the library's own coupons and repayments V never turns back in x, but for one: a compounded overnight rate with a limit at `RATE_DAILY`, whose limited days compound the spread the other way. Over the 365 days from 1 January 2026 on Actual/360, each day observed for itself (`Calendars.NONE`), at an index of 3% with such a floor of 5%, and against a second floating leg whose index is 5.5%, the par spreads are −4.7814% and 2.4540%, and the default bounds give `NOT_CONVERGED`; bounds of 0% and 20% give the second. V can be flat where a limit binds, and where it is then 0 over a range the par spread is any rate of the range, of which the solver gives one. For a basis swap x is one leg's spread, and the measure is the par spread. It is linear where the spread is outside the compounding and the leg has no limit, and solved for otherwise. Tests reprice at the par rate and find 0 to 1e-10 per 100, for a simple and for a continuous fixed coupon. With one payment in a year, discounted at 0.95, the second is ln(1/0.95) = 5.129329%.

### 8.3 Notes and what stays for F-004 (R-54)

Built (#95; a deflation floor, and the note of what is solved on a view, #98).

`MeasureNote` gains `INTRINSIC_LIMITS`: the value took a cap, a floor or a deflation floor at its projected amount. It is set when a cash flow the buyer still receives says it is limited, and for what is solved on a view when one of the view's does (section 2.4), through a default method `Cashflow.isLimited()`, false. `ObservedCoupon` and today's `FloatingCoupon` answer true where they have a cap or a floor, whether or not it is reached. A callable floater under a lattice keeps today's treatment, coupons projected outside the lattice, with the note `PROJECTED_COUPONS`, which a yield, a margin or a z-spread solved from that lattice's value carries too.

### 8.4 What the engine gains

Built (#92): `YieldView`, `YieldFlows`, the first two of the builder settings, and the market's settings. Built (#95): `DISCOUNT_MARGIN`, the two notes, `Cashflow.isLimited`, `ValuationModel.prepareShifted`, `CurveShiftable` and `CompoundedRates`. Built (#96): `YieldFlows.notionalScale`, and `EmbeddedOption`'s `isDelivery`, `isExercised` with the date, `checkSchedule` and `deliveryDates`. Built (#97): `PerpetualTail` and its builder setting, `valuesPerpetualTail` and `Compounding.isGeometric`. Built (#98): `Cashflow.getIndexUplift` and `isCertainBeforeUplift`, and `InterestPayment.getExCouponAmount`. Built (#99): `PAR_RATE`, the spread and notional flags and the par rate's cash flows of `PricingTerms`, and `setParRateSolverConfig`. So all of it is.

Every change to `pricing`, `calc`, `market`, `model`, `rate`, `option` and `cashflows` in this design, but for the three at the end of this section, is an addition with a default that keeps today's result: `YieldView`, `YieldFlows`, `PerpetualTail`, six builder settings on `PricingTerms` (the yield view, the exercise scale, the perpetual tail, the spread and notional flags, and the par rate's cash flows), two measures, two notes, `ValuationModel.prepareShifted` and `valuesPerpetualTail`, `EmbeddedOption.isDelivery` with its step in the lattice's walk, `EmbeddedOption.isExercised` with the date and `checkSchedule`, `YieldFlows.notionalScale`, `PricingContext.Builder.setParRateSolverConfig`, the market's settings above, `CurveShiftable`, `CompoundedRates`, `Compounding.isGeometric`. None names an instrument. `Measure` is sealed, and the two measures are new `ValueKind`s, so a caller's exhaustive `switch` over that enum has two more cases. `ValueKind` is public, and so are `MeasureNote`, with two more constants, and `MarketConvention.DiscountTo`, with one. Section 13 lists the three as breaks.

The accrued interest from an ex-coupon date and the multiplier (both Built, #91), and the order of interest and principal scheduled on one date (section 2.2; Built, #93), are the only changes in results.

## 9. The instruments

Built (#94; `INDEX_UPLIFT`, #98; `Swap`, #99).

```java
public interface Instrument<M extends Market> extends Quotable, Priceable {
    default List<InstrumentCashflow> cashflows(Scenario scenario)
    default Analysis analyze(Quote quote, Set<? extends Measure<?>> measures, Scenario scenario)
    // and what it has today
}

public record InstrumentCashflow(LocalDate paymentDate, LocalDate scheduledDate, double amount, Currency currency,
        CashflowKind kind, int leg, boolean certain) { }
```

`cashflows` is a default method, over `getPricingTerms().getCashflows()`, with every amount on the notional outstanding before it, so a caller's own `Instrument` has it. `CashflowKind` is `INTEREST`, `PRINCIPAL` or `INDEX_UPLIFT`. `Swap` overrides it to give the leg. A bond has one, number 0, which is what the default gives. The currency is `getCurrency()`'s, which for a `Bond` is its leg's: a leg given whole may have another than its market's. It returns the scheduled cash flows from the start and applies no option.

`Bond` is `public final class Bond extends AbstractInstrument<BondMarket>`, in place of the interface of that name. It keeps every method of today's interface with its signature: the facade (F-001 R-33), `getCashflows()`, `getMaturityDate()`, `getOptions()` and the rest. It has `getTerms()`, `builder()`, `builder(BondType)` and `toBuilder()`. The methods of `FixedRateBond` and `FloatingRateBond`, which F-001 D-10 keeps, become methods of `Bond` with their signatures. Those that take an index path are refused for a bond with more or fewer than one index, and those that take none are refused, as today, by the missing factor.

`Swap` is `public final class Swap extends AbstractInstrument<Market>`, with `getTerms()`, `of(SwapTerms)`, `builder()`, `builder(SwapType)`, `toBuilder()` and `parRate(tradeDate, scenario)`. #35 had `getParRate(scenario)`, which had no date to value at, and nothing here reads a clock.
- **A swap is valued on the trade date.** R-39 has its value include every payment not yet made. A settlement two days on would drop those of the next two days, which the lag of a payment puts after the end of its period. The spot lag says when a new swap starts, and not when one is valued. So `SwapMarket.getDefaultSettleDelay()` is 0, for every quote and for `settleDate(tradeDate)`, and `SwapMarket.getSpotDate(tradeDate)` gives the usual start. Another `Market` that a caller gives keeps its own lag. Nor is the date moved to the start, as a bond's is: a swap that starts later has a value from its trade.
- **`cashflows(scenario)`** gives each leg's own cash flows, signed, with the leg's number in the terms, in order of payment date and then of leg. `scheduledDate` is the end of the accrual, not the payment date that `SignedCashflow` gives the engine.
- **The builder of a type** needs `setStartDate`, `setMaturityDate`, `setFixedSide(Side)` and `setFixedRate`. None has a default: a side taken for granted would give a value of the wrong sign. `setNotional` is 100 by default and `setFloatingSpread` 0. It makes leg 0 fixed and leg 1 floating, each `NotionalOnly`. Every setting of the type can be replaced (R-42), by the setters in the table of section 11 and `setIndex`; what differs between the legs has a setter for each. `setMarket` resets the calendar to the market's.
- **`builder()`** has no type and takes `setMarket` and `setLegs`, as `Bond`'s takes `setLeg`. The legs beside a setting they are made of are refused, naming both. `of(terms).toBuilder()` holds the terms so.

`Bond.Builder` is one flat builder over the parts, for the common cases:

```java
Bond bond = Bond.builder(BondTypes.GB_GILT)
        .setStartDate(start).setMaturityDate(maturity).setCouponRate(0.0425)
        .build();
```

A caller who needs more passes a `Leg` or `BondTerms`. `Bond.of(BondTerms)` makes a bond of terms, and `setLeg` takes a leg. A record made without a yield basis makes a bond without one: `getYieldBasis()` and `maturityInYears` then throw `IllegalStateException`, and a yield measure fails unless the quote, the measure or the quotation's view gives a basis. `BondTerms.builder()` and `Bond.builder()` fill it or ask for it, but where the table gives none and the quotation has a basis of its own (section 2.5): `getYieldBasis()` and `maturityInYears` then throw as for a record without one. The `toBuilder()` of a bond made by `of` holds what `terms.toBuilder()` does. `CashflowInstrument` (Built) stays for raw cash flows.

## 10. How each instrument in scope is made

| Instrument | Parts | Price and yield |
|------------|-------|-----------------|
| Fixed, stepped | `FixedCouponTerms`, `BulletPrincipal` | its market's |
| Zero, bill | `NoCoupon`, `BulletPrincipal` | the market's `ZeroCouponConvention`, or a given basis |
| Interest at maturity | `InterestAtMaturityTerms`, `BulletPrincipal` | MSRB G-33(b)(i)(A) for municipals (F-006 R-15) |
| Floating-rate note | `FloatingCouponTerms`, `BulletPrincipal` | `discountMargin()`: 31 CFR 356 App. B IV |
| Fixed-to-float | two segments | to the first reset or call under the option convention, or on projected coupons with `NOMINAL` |
| Amortizing | any coupon, `ScheduledPrincipal`, `EqualInstalments` or `LevelPayments` | the market's basis on the scheduled flows, `OUTSTANDING` |
| Sinking fund | fixed coupon, `SinkingFund` | the same, or `toStatedMaturity()` (MSRB, 1989) |
| Perpetual | any coupon that repeats (section 6), `Perpetual`, usually with calls | DMO 2005; to worst by its options |
| Inflation-linked | any of these but the perpetual, with `IndexationTerms` | `real`, `assumedInflation`, or `realYield` (Australia) |
| Interest-rate swap | two legs, `NotionalOnly` | value and par rate |

None needs a class, or a line in `calc` or `pricing` beyond the additions of section 8.4, which name no instrument.

## 11. The catalogue (R-40 to R-46)

Built (#94): `BondType`, `BondTypes`, `Source`, `TermsSetting` and the eight types of the US markets that need nothing new (`US.TREASURY`, `US.AGENCY`, `US.CORPORATE`, `US.MUNICIPAL`, `US.MUNICIPAL_NOTE`, `US.MUNICIPAL_ZERO`, `US.BILL` and `US.STRIPS`). Built (#97): `WeekendsBeyondCoverage`. Built (#99): `SwapType`, `SwapTypes` with its seven types, `SwapMarket` and `SwapMarkets`. Built (#101): the calendars of Europe and Israel. The other types of bond and the other calendars are Designed.

```java
public final class BondType {
    public String getId();                        // "GB.GILT"
    public String getName();
    public BondMarket getMarket();
    public CouponTiming getCouponTiming();        // periodic, at maturity or none
    public Set<TermsSetting> getUnsourced();      // what the caller must set
    public List<Source> getSources();             // document, issuer, URL, date read
    public Map<TermsSetting, String> getAssumed(); // used without a source, and why
    public void applyTo(BondSettings<?> settings); // the market, then the type's own
    public static Builder builder(String id, BondMarket market);
    public Builder toBuilder();
}
```

`BondTypes` has a constant for each, `VALUES`, and `find(String id)`. `find` returns an `Optional`, empty for an unknown identifier. `SwapTypes` is the same. The markets are `BondMarket.builder()` values in `market.catalog`, by region: configuration only, with no new class for a bond market.

`BondType.Builder.addDefaults(Consumer<? super BondSettings<?>>)` gives the settings that a type makes after its market. `BondSettings.setOfferingYieldFromInterest(true)` is how the municipal note's gives its offering yield, and `setExCoupon(Optional)` lets a caller say that there is no ex-coupon rule.

**What a type holds (#94).** Its market; whether its bonds pay a periodic coupon, interest at maturity or none; and each setting that it gives in place of its market's, or that a market does not hold. `Bond.builder(type)` sets the market and then those. A setting the type gives in place of its market's counts as given (`isYieldBasisGiven()`), until `setMarket` resets it.
- **The kind of coupon is what the type is**, not a setting of it: `build()` refuses a coupon rate for a type that pays interest at maturity, and any rate for a type with no coupon, naming the type, and asks for the rate a type needs. So `setCouponRate` on `US.MUNICIPAL_NOTE`, whose builder today takes `setAnnualRate` for its interest at maturity, is refused and does not make a semi-annual bond. A leg given whole is not checked.
- **`Source(String document, String issuer, Optional<URI> uri, LocalDate read, Set<TermsSetting> settings)`** says which settings it is the source of. A book has no URI.
- **`getAssumed()`** holds the settings that the type uses without a source because the user decided so (R-44), each with the decision it rests on. A library type may use it only with a recorded decision. A convention that nobody has decided goes in `getUnsourced()`. For the eight US types it holds those of today's markets that no source was read for: they keep them and ask for nothing (below), since a type that refused to build where today's bonds build would take a choice away (D-1; for the zeros, F-006 R-18a too). #94 lists them.
- **The test of R-44** checks that each setting that applies to a library type is in exactly one of the three: a source, `getUnsourced()` or `getAssumed()`. `TermsSetting.appliesTo(CouponTiming)` says which apply: a bond with no coupon has no coupon frequency, for one. A caller's own type need name none.
- **`TermsSetting`** is an enum of the settings a source can be missing for: `COUPON_DAY_COUNT`, `ACCRUAL_DAY_COUNT`, `COUPON_FREQUENCY`, `YIELD_BASIS`, `DATE_ADJUSTMENT`, `REDEMPTION_ADJUSTMENT`, `ROLL_CONVENTION`, `PAYMENT_CALENDAR`, `SETTLEMENT_LAG`, `EX_COUPON`, `QUOTATION` and `SETTLEMENT_ROUNDING`. Each is answered by the setter of its name; `COUPON_DAY_COUNT` by `setCouponDayCount`, which gives the accrual's too, or by `setMaturityInterestDayCount`; `ACCRUAL_DAY_COUNT` by that or by the new `setAccrualDayCount`, which wins over the table's rule for the accrual alone and which `setMarket` resets with the coupon's; `PAYMENT_CALENDAR` by `setHolidayCalendar` too, but only where the payments follow it, which they do not where it is the market's default and the market has another for payments; `REDEMPTION_ADJUSTMENT` by the new `setRedemptionAdjustment`; and `EX_COUPON` and `QUOTATION` by `setExCoupon` and `setQuotation`. The lag is a market's, so only `setMarket` answers for it, and so is the roll convention of a bond with no coupon, whose builder has no such setting. A type that makes a setting which its bonds do not have is refused by `Bond.builder(type)`. The rounding is a market's too, and no bond needs one to be built, so it is never in `getUnsourced()`, and `BondType.Builder` refuses it there: a type whose rounding has no source has a market without one, and `SettlementAmount` refuses that market. A type whose market has one must have its source, or the decision, like any other setting; the test of R-44 asks it of those types only, and is shown to fail on a type with a rounding and no source. The tasks that add indexed and floating types add theirs.

**A convention without a source.** A type lists it in `getUnsourced()`. `Bond.Builder.build()` throws `IllegalArgumentException` naming the type and the setting, unless the caller set it. It is never filled with a likely value (R-44). `setMarket` counts as setting each of those that a market gives: the caller has then said which market's conventions they are. The implementing task reads the source by hand where a site refused automated reading, and removes the setting from the list with its citation.

The types, with what [sources.md](sources.md) establishes. "Lag" is the secondary market's settlement lag. Coupon frequency: A annual, S semi-annual, Q quarterly. **Own** is what the caller must set, because no source was read, the sources disagree, or it varies by issue. An empty cell is always in Own too. Its letters:

- **Y** the yield's compounding and last period, or the bill's formula
- **P** the adjustment of a payment on a holiday
- **L** the settlement lag
- **X** the ex-coupon rule, or the accrued interest after the ex-coupon date
- **Q** how the price is quoted
- **D** the day count of the accrued interest
- **I** the index's interpolation or rounding
- **F** the coupon frequency
- **C** the calendar

**The end-of-month rule** was found for Switzerland only (the last day of the month). It changes a bond's dates only when its coupon day is the last of a month with fewer than 31 days, so a type with no sourced rule asks for it in that case alone. The types on today's US markets keep those markets' roll conventions, and ask for nothing.

**T+1.** Every T+2 of an EU member state below becomes T+1 on 11 October 2027 (R-36), Sweden, Denmark, Poland, Czechia and Hungary among them. Whether Norway and Switzerland follow was not found.

| Id | Coupon and accrual | Yield and quotation | Lag | Own |
|----|--------------------|---------------------|-----|-----|
| `US.TREASURY`, `US.AGENCY`, `US.CORPORATE`, `US.MUNICIPAL`, `US.MUNICIPAL_NOTE`, `US.MUNICIPAL_ZERO`, `US.BILL`, `US.STRIPS` | F-006 | F-006 | today's markets' | |
| `US.TIPS` | S, actual/actual, CPI-U 3 months daily, floor on principal | `real(NONE)`, street | T+1 | |
| `US.FRN` | Q, actual/360, 13-week bill, daily floor on index plus spread, simple by calendar days, lockout k = 2 (section 2.1) | `discountMargin()` | T+1 | X |
| `US.SOFR_FRN` | Q, actual/360, modified following | `discountMargin()` | T+1 | X, the observation and the floor |
| `US.FIXED_TO_FLOAT`, `US.PREFERRED` | per issue | per option convention | T+1 | X, Q, both coupons |
| `CA.GOC` | S, actual/365 Canadian | S, `formulaAccrual`, last period simple actual/365 | | L |
| `CA.PROVINCE` | as `CA.GOC` | as `CA.GOC` | | L, C |
| `CA.RRB` | S, CPI 3 months daily, no floor | `real(NONE)` | | L, Q, Y in the last period |
| `CA.BILL` | none | simple actual/365 | | L |
| `BR.LTN`, `BR.LFT` | none, `LFT` on Selic | annual, business/252, dirty | | L, P |
| `BR.NTN_F` | S at 1.10^½ − 1, first coupon full | annual, business/252, dirty | | L, P, X |
| `BR.NTN_B` | S at 1.06^½ − 1 on IPCA by business days (section 2.4), first coupon full | annual, business/252, dirty, % of VNA | | L, P, X, the floor |
| `MX.CETES`, `MX.MBONO`, `MX.UDIBONO` | none; 182 days, actual/360 | simple actual/360; 182-day periods | | L, P, X, the Udibono's floor |
| `MX.BONDES` | 28 days, compounded overnight by calendar days, actual/360 | 28-day periods, rate plus spread | | L, P, X |
| `CL.BTP`, `CL.BTU` | S, 30/360; BTU in UF | 365-day base | | Y, L, X, Q |
| `CO.TES`, `CO.TES_UVR` | A, 365/365 without 29 February | annual, dirty | | L, X, D as now in force, I |
| `PE.SOBERANO` | S, 30/360, accrual actual/actual | annual, actual/360, clean | | L |
| `AR.*`, `UY.*` | per issue | | | all but the currency |
| `GB.GILT` | S, actual/actual, ex 7 business days | S, compound to the end, clean | T+1 | |
| `GB.INDEX_LINKED_3M` | S, RPI 3 months daily, no floor | `real(WHEN_ALL_KNOWN)` | T+1 | |
| `GB.INDEX_LINKED_8M` | S, RPI 8 months, no interpolation | `assumedInflation(0.03, WHEN_ALL_KNOWN)` | T+1 | I, the rounding of each gilt, the floor |
| `GB.BILL` | none | simple actual/365 | T+1 | P |
| `DE.BUND`, `NL.DSL`, `AT.RAGB`, `IE.TREASURY`, `PT.OT`, `EU.EFSF` | A, actual/actual ICMA, no ex period | | T+2 | Y, Q |
| `FR.OAT`, `FI.RFGB`, `EU.ESM` | the same | | T+2 | Y, Q, P |
| `BE.OLO` | the same | | | Y, Q, P, L |
| `EU.BOND` | the same | | | Y, Q, L |
| `GR.GGB` | | | T+2, exchange T+1 | F, D, Y, Q, P, C |
| `DE.BUND_EI` | A, actual/actual, euro HICP ex tobacco 3 months daily, floor on principal | | T+2 | Y, Q |
| `FR.OAT_I`, `FR.OAT_EI` | A, French CPI or euro HICP ex tobacco, floor on principal | | T+2 | Y, Q, P, D, I |
| `IT.BTP_EI` | S, euro HICP ex tobacco, floor on principal | | T+2 | Y, Q, D, I |
| `ES.BONO` | A, actual/actual | annual effective, compound to the end, clean, redemption at its payment date | T+2 | P, C |
| `IT.BTP` | S equal halves, accrual actual/actual | clean | T+2 | Y |
| `IT.CCTEU` | S on EURIBOR, actual/360, coupon floored at 0 | clean | T+2 | Y, P |
| `IT.BTP_ITALIA` | S on FOI ex tobacco, uplift with coupons, ratchet | `real(NONE)` on the period's ratio, clean | T+2 | Y |
| `DE.BUBILL`, `AT.ATB` | none | actual/360 | T+2 | Y, Q |
| `FR.BTF`, `PT.BT` | none | actual/360 | T+2 | Y, Q, P |
| `IT.BOT`, `BE.TC` | none | simple actual/360 | T+2 | Q, P |
| `ES.LETRA` | none | simple actual/360, compound beyond a year | T+2 | Q, P, C |
| `NL.DTC`, `FI.RFTB` | none | simple actual/360 | T+2 | Q |
| `IE.BILL` | none | actual/360, in yield | T+2 | Y, P |
| `GR.BILL` | none | actual/360 | T+2 | Y, Q, P, C |
| `CH.CONF` | A, 30/360 | clean | T+2 | Y, P |
| `SE.SGB` | A, 30E/360, first coupon full | annual, compound to the end, in yield | T+2 | X |
| `SE.SSVX` | none | simple actual/360, in yield | T+2 | P |
| `SE.LINKER` | A, 30E/360, CPI on a 30-day month | `realYield()`, clean | T+2 | X, the floor by loan |
| `NO.NGB` | A, coupon 30/360, ex 2 business days | | T+2 | Y, Q, D, X for the accrued interest |
| `DK.DGB` | A, actual/actual, first coupon full | | T+2 | Y, Q |
| `DK.BILL` | none | simple actual/360 | T+2 | Q, P |
| `PL.FIXED` | A or S, actual/actual | clean | T+2 | Y, P, X, F |
| `PL.FLOATING` | compounded, 5-day lookback | clean | T+2 | Y, P, X, F |
| `PL.BILL` | none | actual/360 | T+2 | Y, Q, P |
| `CZ.FIXED`, `CZ.FLOATING` | A, actual/actual ICMA; S, PRIBOR, actual/360 | | T+2 | Y, Q, X |
| `CZ.BILL` | none | actual/360 | T+0 | Y, Q, P |
| `HU.FIXED` | A, actual/actual, ex 2 working days | annual effective, compound to the end, clean | T+2 | X for the accrued interest |
| `HU.BILL` | none | simple actual/360 | T+2 | Q |
| `RO.BOND` | actual/actual | | | Y, Q, L, F |
| `RO.BILL` | none | discount rate, actual/360 | | Q, L |
| `TR.BOND` | actual days | per coupon, last period simple, clean | T+0 | F, P, D (sources disagree) |
| `TR.BILL` | none | simple actual/365 | T+0 | P |
| `IL.SHAHAR`, `IL.GILON` | A, actual/actual | | T+1 | Y, Q, P, X |
| `IL.MAKAM` | none | | | Y, Q, P, L, D |
| `JP.JGB` | S half the rate, accrued actual/365 | `simpleYield`, clean | T+1 | |
| `JP.JGBI` | S, CPI ex fresh food from the 10th, floor on principal from 2013 | | T+1 | Y, Q, D |
| `JP.BILL` | none | simple yield | T+1 | Y |
| `AU.TB` | S, actual/actual, record 8 days before | S, dirty, one payment left simple actual/365 | T+2 | X, its boundary |
| `AU.TIB` | Q, two-quarter average | `realYield()`, dirty | | L, X, the floor |
| `AU.TN` | none | | | L, D, Y |
| `NZ.GB` | S, actual/actual, ex 10 days | S, dirty, last period simple actual/365 | | L |
| `NZ.BILL` | none | simple actual/365 | | L |
| `CN.CGB` | actual/actual interbank, no-leap 365 exchange | per coupon, clean | | F, D by venue, Y in the last period, L, C, P, X |
| `HK.EFN` | S, actual/365, interest follows the adjusted date | clean | | Y, L, X |
| `HK.EFB` | none | simple actual/365 | | L |
| `SG.SGS` | S, actual/actual, ex 3 business days | S, last period simple on the period's fraction, clean | T+1 | |
| `SG.BILL` | none | discount rate, actual/365 | T+1 | |
| `KR.KTB` | S | S, broken period simple (secondary sources: the exchange's own rule is read before it is built) | T+1 | D (sources disagree), P, X |
| `IN.GSEC` | S, 30E/360, redemption before a holiday | S, clean | T+1 | Y in the last period |
| `IN.TBILL` | none | simple actual/365 | T+1 | |
| `ID.SUN` | S, actual/actual | S, clean | | L, P, X |
| `MY.MGS` | S, actual/actual, long first period split | | T+2 | Y, Q, P, X |
| `TH.LB` | | | T+2 | F, D, Y, Q, X |
| `TW.CGB` | A, actual days | A, clean | T+2 | D, P |
| `PH.FXTN` | | clean | T+0 | F, D, Y, P, X |
| `VN.GB` | actual/actual in the period | dirty | T+1 | F, Y, X |
| `ZA.RSA` | S, actual/365, ex 10 days | S, last period simple actual/365 (a secondary source: the exchange's own specification is read before it is built) | T+3 | |
| `AE.TBOND` | S, 30E/360 | | T+2 | Y, Q |
| `SA.SUKUK`, `KE.FXD`, `NG.FGN`, `EG.TBOND` | | | | all but the currency |
| `INTL.EUROBOND` | actual/actual ICMA, following | | T+2 | F, C, Y, Q |
| `INTL.EUROBOND_USD`, `INTL.FRN` | | | T+2 | F, C, Y, Q, D, P |

The BTP Italia's accrued revaluation is its traded price times the current period's ratio less 1, so the price times that ratio is the price with the revaluation in it. That is `real(NONE)`, with u the ratio of the current period.

Swaps: `USD.SOFR.OIS`, `GBP.SONIA.OIS`, `EUR.ESTR.OIS`, `JPY.TONA.OIS`, `CHF.SARON.OIS`, `EUR.EURIBOR_3M`, `EUR.EURIBOR_6M`, with the table of [sources.md](sources.md), part A section 3.1. The SOFR calendar and adjustment, and €STR's spot lag, calendar and adjustment, are unsourced: they were read only for the swaps those replaced.

```java
public final class SwapType {
    public String getId();                          // "GBP.SONIA.OIS"
    public String getName();
    public SwapMarket getMarket();                  // currency, calendar and spot lag
    public FixedCouponTerms getFixedCoupon();       // at a rate of 0, which the swap's replaces
    public ScheduleTerms getFixedSchedule();
    public FloatingCouponTerms getFloatingCoupon(); // the index, at a spread of 0
    public ScheduleTerms getFloatingSchedule();
    public Set<TermsSetting> getUnsourced();
    public List<Source> getSources();
    public Map<TermsSetting, String> getAssumed();
    public static Builder builder(String id, SwapMarket market);
    public Builder toBuilder();
}
```

- `market.SwapMarket(name, currency, calendar, spotLag)` is a final class, a `Market` with no bond conventions. `withSpotLag` and `withCalendar` give another. Its `equals` compares all four, with `hashCode` and `canEqual` to match, as `AbstractBondMarket`'s do. Its discount curve's symbol is by its name, as every market's is, so those keep the curve. The markets are in `market.catalog.SwapMarkets`, one for each currency: every swap of a currency is discounted on one curve, so a EURIBOR swap and an €STR one find the same.
- **`TermsSetting`** gains three constants for what a swap's type must say and no bond's does: `PAYMENT_LAG`, `ACCRUAL_DATES` (whether interest accrues to the adjusted dates) and `INDEX_OBSERVATION`. `appliesTo` is false for them, and a new `appliesToSwap()` is true for them and for `COUPON_DAY_COUNT`, `COUPON_FREQUENCY`, `DATE_ADJUSTMENT`, `ROLL_CONVENTION`, `PAYMENT_CALENDAR` and `SETTLEMENT_LAG`. `SETTLEMENT_LAG` is a swap's spot lag. What answers for each:

  | Setting | Setter of `Swap.Builder` |
  |---------|--------|
  | `COUPON_DAY_COUNT` | `setFixedDayCount` and `setFloatingDayCount`, both |
  | `COUPON_FREQUENCY` | `setFixedPeriod` and `setFloatingPeriod`, both |
  | `DATE_ADJUSTMENT` | `setDateAdjustment` |
  | `ROLL_CONVENTION` | `setRollConvention` |
  | `PAYMENT_CALENDAR` | `setHolidayCalendar` or `setMarket` |
  | `SETTLEMENT_LAG` | `setMarket` |
  | `PAYMENT_LAG` | `setPaymentLag` |
  | `ACCRUAL_DATES` | `setInterestFollowsAdjustment` |
  | `INDEX_OBSERVATION` | `setObservation` |
- **An unsourced setting** is refused until the caller makes it (R-44). The type's getters hold the value that was read for the swap it replaced, and say so. So a SOFR swap needs `setHolidayCalendar` and `setDateAdjustment`, and an €STR one `setMarket` and `setDateAdjustment`.
- **Accrual and roll.** The three TP ICAP templates (GBP, CHF, JPY) adjust the "Calc Period End Dates" by Modified Following, so interest follows the adjusted dates, and roll "on the same day of the month as the Termination Date", so the roll is `NONE` and a stub comes first. No source read says so for the USD and EUR types, whose templates were not found on 2027-01-01. They take the same, in `getAssumed()` (the user's decision, 2027-01-01, #99).
- An overnight swap of under a year pays once, at its end, since its one period is a short stub. A EURIBOR swap's path is one with `startingAfter(2, TARGET, …)`, which the Javadoc of its types says. No source read says how the deposit's end moves from a holiday, so that is the caller's to give, and Modified Following is what the swap's own periods do. It is said there and not checked: a scenario is the caller's, and the swap cannot see how its path was made. Its first period may be a stub, and it reads the index of the full tenor: the library does not interpolate between two.

**Calendars (R-46).** `time.calendar.WeekendsBeyondCoverage(Calendar)` (Built, #97) answers by the calendar inside its years and by its weekends outside them, and `isExtrapolated(date)` says which. The catalogue wraps a calendar only where its coverage ends (D-7). #90 works out what can be known of the later years. New calendars, each to F-008's rules, with the statute or yearly notice its source ([F-008 design](../008-holiday-calendars/design.md) section 5.5 has the first nine, Built, #101): Helsinki, Vienna, Athens, Warsaw, Prague, Budapest, Bucharest, Istanbul and Tel Aviv; Jakarta, Kuala Lumpur, Bangkok, Taipei, Manila and Hanoi; Santiago, Bogotá, Lima, Buenos Aires and Montevideo; Nairobi, Lagos, Cairo, Riyadh and Abu Dhabi. Those whose holidays are proclaimed each year (Indonesia, Malaysia, Thailand, the Philippines, the UAE, Saudi Arabia, Nigeria, Hungary's exchanged days) are yearly tables. Riyadh's weekend is Friday and Saturday.

## 12. What goes, and where each choice survives (D-1)

Built (#94). "Today" is before it.

| Today | Then |
|-------|------|
| `FixedCouponBond`, its builder and constructors | `Bond.builder()` with `FixedCouponTerms` |
| `ZeroCouponBond` | `Bond.builder()` with no coupon |
| `InterestAtMaturityBond` | `Bond.builder()` with `setInterestAtMaturity(rate)` |
| `MunicipalNote`, `MunicipalZeroCouponBond`, `MunicipalFixedCouponBondSpec` | `BondTypes.US_MUNICIPAL_NOTE`, `US_MUNICIPAL_ZERO`, `US_MUNICIPAL` |
| `BondSpecs`, `BondSpec`, `FixedCouponBondSpec` and the other specs, `setSpec` | `BondType`, `Bond.builder(BondType)`. A caller's own spec becomes a type of their own (R-42) |
| `AbstractBond`, `AbstractCouponBond`, `CouponBond`, `FixedRateBond`, `FloatingRateBond`, the interface `Bond` | the class `Bond` |
| `setMarket` and what it resets | the same (section 2.5). The municipal note's, which does nothing today, resets, and the municipal types accept another market, which today's classes refuse |
| `setFirstSettleDate`, `setMaturityDate`, `setOriginalNotional`, `setOfferingPrice`, `setOfferingYield`, `setPriceConvention` | the same setters. `setStartDate` is another name for `setFirstSettleDate` |
| `setYieldBasis`, `setYieldDayCount`, `setYieldFrequency`, `setYieldCompounding` | the same setters |
| `setCouponRate`, `setAnnualRate`, `setCouponRateBasis`, `setBasis`, `setCouponDayCount`, `setCouponCompounding`, `setCouponFrequency` | the same setters |
| `setAccrualRateBasis`, `setAccrualFrequency`, `setDayCount`, `setCompounding` (interest at maturity) | `setMaturityInterestBasis`, `setMaturityInterestFrequency`, `setMaturityInterestDayCount`, `setMaturityInterestCompounding`. They are apart from the periodic coupon's, because `setMarket` does not reset them |
| The builder's getters: `getMarket`, `getHolidayCalendar`, `getOptions`, the `Optional` getter of each setting, `isYieldBasisGiven`, `getYieldFinalPeriodBasis`, `isCouponDayCountGiven` | the same methods of `Bond.Builder`, since a caller's own option builder may read them (`OptionHostBuilder`). Those of interest at maturity take the setters' new names |
| `BondTerms.Builder.setYieldBasis(Optional)` with none (#93, never released) | `BondTerms`' own constructor, with an empty yield basis (section 9). The builder fills one or asks for it |
| `setDateAdjustment`, `setRollConvention`, `setFirstRegularDate`, `setLastRegularDate` | the same setters |
| `setHolidayCalendar`, `getHolidayCalendar`, and the `calendar` argument of the constructors | the same setter, which sets the settlement calendar and, where it is not the market's default, the payment calendar, as today |
| `addOption`, `addFullCallOption`, `addPartialCallOption`, `addPutOption`, `getOptions` | the same, through `WithOptionsBuilder`, but that `getOptions()` is a copy. `setOptions(List)` replaces or clears them, which today is done on the list `getOptions()` returns |
| Copying a builder or starting from a bond, with what was given still marked | `copy()`, `Bond.toBuilder()` (section 2.5) |
| `getCouponRate`, `getAccrualRate`, `getCouponBasis`, `getDateAdjustment`, `getRollConvention`, `getFirstRegularDate`, `getLastRegularDate` | `getTerms()` and the leg's parts |
| `ZeroCouponBond.getPeriodDates`, `compoundAccretedValue` | methods of `Bond`. The second is refused for a bond with a coupon |
| `accruedInterest`, `notional`, `maturityInYears`, the facade and the convenience methods | methods of `Bond`, unchanged |
| `YieldTermStructure.Builder(Bond.Builder)`, `addTerm` of a bond's builder, `YieldTerm(Bond, Quote)`, `Term.getInstrument()`, and the bootstrap's functions of a `Bond` | the same methods on `Instrument<BondMarket>` in place of the interface `Bond`, so that a caller's own instrument can still be bootstrapped. `addTerm(date, instrument, quote)` keeps the caller's own date. The builder forms take `Bond.Builder`, and their term's date is the bond's maturity, as today. `getInstrument()` returns `Instrument<BondMarket>` |
| A caller's own class that implements `Bond` | their own `Instrument<BondMarket>`, which has the facade's `analyze` and `cashflows`, the engine, and the bootstrap |
| Subclassing a bond class to change its cash flows | a caller's own `CouponTerms` or `PrincipalTerms` in the library's `Bond`, `CashflowInstrument`, or their own `Instrument` |

`Bond` is final, so subclassing it is the one route that closes. D-1 decided the removal of the classes, and each use of a subclass has a route above. The tests' own subclasses that override `getCashflows` move to `CashflowInstrument`.

`Bond.Builder`'s setters return `Bond.Builder`, not a type parameter, since nothing extends it. `FixedCouponBond` is used in 14 main and 54 test files, `ZeroCouponBond` in 2 and 22, `InterestAtMaturityBond` in 2 and 13 (text search, 2026-12-28).

**Migration order** (Built, #94). The new types were built beside the old. A comparison test built each of 114 bonds both ways, over the settings above, and held 26 measures from 4 quotes on 3 trade dates to R-56: every value was the same bit for bit. The old classes went last, and their tests moved to `Bond`, with no figure of F-006's or F-001's changed. `BondFiguresTest` holds the old classes' figures for those bonds.

## 13. Public API, and what breaks

- **Exported:** `terms`, `terms.catalog`. `ExportedApiTest`'s list (Built) has `terms` (Built, #93) and `terms.catalog`, and lost the five `instrument` subpackages (Built, #94).
- **Package-private:** `ObservedCoupon`, `Indexed` and its two cash flows, `SignedCashflow`, the period chain's day count and compounding, the defaulting that `BondSettings` calls.
- **Breaks, for `RELEASES.md`** (Built, #94, but for `MeasureNote` and the `ValueKind` `DISCOUNT_MARGIN`, both #95, and the `ValueKind` `PAR_RATE`, #99): the classes of section 12; `Bond` from interface to final class, so code compiled against it is recompiled; `Bond.Builder` losing its type parameters; the term-structure types of section 12, whose parameters and results are `Instrument<BondMarket>` where they were `Bond`; the setters and getters of interest at maturity, renamed (section 12); the builder's `getOptions()`, a copy, with `setOptions` to replace them; and three public enums with new constants, so that a caller's exhaustive `switch` no longer compiles: `ValueKind` (two), `MeasureNote` (two: `INTRINSIC_LIMITS` and `PROJECTED_COUPONS`) and `MarketConvention.DiscountTo` (`SCHEDULED_EXCEPT_REDEMPTION`).
- **Changes in results**, for `RELEASES.md`: the multiplier of `FloatingRate`, and accrued interest from an ex-coupon date (Built, #91); and a coupon scheduled on the date of a principal payment that is paid before it, which is now on the notional before that payment (section 2.2; Built, #93).
- **Of #97** (Built): the additions `LegCashflows.tail`, `CashflowGenerator.generate(BondTerms)`, `PrincipalTerms.repaysOnlyAtMaturity()`, `CouponTerms.repeatsFrom()`, `Compounding.isGeometric()`, `pricing.PerpetualTail`, `PricingTerms.Builder.setPerpetualTail`, `time.calendar.WeekendsBeyondCoverage`, `ValuationModel.valuesPerpetualTail()` and `Bond.isPerpetual()`. The component of `LegCashflows` changes its constructor, which only the generator is meant to call.
- **Of #98** (Built): the additions `IndexReference.accrualDate` and `settlementLevel`, the five references with `MonthLength`, `IndexedLeg`, `NominalSwitch`, `Quotations.real`, `realYield` and `assumedInflation`, `BondSettings.setIndexation`, `Cashflow.getIndexUplift` and `isCertainBeforeUplift`, `InterestPayment.getExCouponAmount`, `model.PublishedIndexPath` and `model.DailyIndexPath`. The component `indexed` of `LegCashflows` changes its constructor, and `IndexationTerms` refuses the pairs of section 2.4.
- **Of #99** (Built): the additions `SwapTerms`, `NotionalOnly`, `Swap`, `SwapType`, `SwapTypes`, `market.SwapMarket`, `market.catalog.SwapMarkets`, `CouponTerms.withRate` and `isLinearInRate`, `RateObservation.isLinearInSpread`, `PrincipalTerms.dependsOnCoupons`, `ForwardRatePath.startingAfter`, `PricingContext.Builder.setParRateSolverConfig`, `TermsSetting.appliesToSwap`, `Measures.PAR_RATE`, and three settings of `PricingTerms.Builder`. The `ValueKind` `PAR_RATE` and the three constants of `TermsSetting` break an exhaustive `switch`.
- **Additions:** the rest of this design, with `terms.BondSettings`, `CouponTerms.rateBasis()`, `BondTerms.quasiCouponDates()`, `Bond.of`, `Quotation.givesYieldBasis()` (Built, #95) and, in `terms.catalog`, `Source` and `TermsSetting` (Built, #94). Built (#92): those of section 5 marked so, and with them the break of `MarketConvention.DiscountTo`. Built (#93): the package `terms` as the status above names it, `model.IndexPath`, and `FixedCoupon`'s constructor. Built (#95): `FloatingCouponTerms` and its parts, `Quotations.discountMargin()`, `CurveShiftable`, `ForwardRatePath`, `CompoundedRates`, `priceFromDiscountMargin` and `discountMarginFromPrice` on `PreparedInstrument`, and `MissingFactorException`'s constructor with a date. Built (#96): the repayment patterns with `Repayment`, `BondSettings.setPrincipal`, `Quotations.OUTSTANDING` and `toStatedMaturity()`, `YieldFlows.notionalScale`, `EmbeddedDeliveryOption` and `EmbeddedSinkingOption` with their builders, the four methods of `EmbeddedOption` that section 8.4 names, and `BermudanOptionStyle.getExerciseDates()`.

A caller's own `Market`, `Instrument`, `Compounding`, `ValuationModel` or `Cashflow` compiles unchanged: every new method on those interfaces is a default.

## 14. The check of goal 3 (R-60)

Built (#100).

`InstrumentsUseExportedApiTest` reads each class file under `instrument`, `terms` and `terms.catalog`, from the main class directory, and under the worked example's package, `guide`, from the test one, with `java.lang.classfile`, which is in Java 25. It collects every class of `com.soliscode.quant` that the file's constant pool names, and fails on one in a package that is not in `ExportedApiTest`'s exported list, which the two tests share, naming the class that names it. The worked example may also name its own package, as a caller's code does.
- **What it reads** is every UTF-8 entry of the pool, for a class's name with slashes (`com/soliscode/quant/calc/CashflowCalculations`) or with dots, or a package's. Each file is read from its own directory, so a test class of the same name does not hide a main one. The pool's class entries, descriptors, generic signatures and annotations keep the first form. The second is what javac leaves of an enum constant that is a `case` of a pattern `switch`, and what a `Class.forName` of a literal has. Any other string literal that holds the name of a class or a package not exported is reported too, and no class scanned has one.
- **What it cannot see** is what the compiler leaves no trace of: a constant in a `case` label or an annotation's value, a type argument in a method's body, an annotation kept in the source alone, and an import alone.
- **That it can fail** is a second case: four classes of the test's own, which name a type that is not exported in a method's body, in a descriptor, in a type argument of a method's signature, and as the enum of a `case` (`PeriodLength`, the scan being told that `schedule` is not exported, since `calc` has no enum), are each reported, by the name of the type. A fifth, whose strings name the package `calc` and a class at the end of a sentence, is reported for the first alone. The first case also asserts that it read `Bond`, `Swap`, the terms of each instrument goal 3 names and the worked example's coupon, so an empty directory does not pass.
- **The other way round** is a third: no class of `calc` or `pricing` names one of `instrument`, `terms` or `terms.catalog` (R-04), by the same scan. The architecture gate holds this already (section 1.1), as a cycle between packages; this one states the rule, and goal 3's measure with it.

Constitution section 3 left the choice between a test and a module of their own. The test needs no new module or library. It sees code in the same module, as `module-info.java` would not.

`Bond.compoundAccretedValue` and the defaults of section 9 use only `pricing` and the packages below it that are exported. Where today's bonds call `calc.CashflowCalculations`, the new ones call `PricingTerms.accruedInterest` and `notional`, which do.

## 15. The guide (R-61)

Built (#100).

`docs/user-guide/how-to/adding-an-instrument.md`, the user guide's first how-to guide, whose contents list it, says when to compose existing parts, when to write a `CouponTerms`, `PrincipalTerms`, `RateObservation`, `IndexReference` or `Quotation`, and when to implement `Instrument`. Its example is a range accrual note, which the library does not have: a coupon of the rate times the share of days on which an index is inside a range, written as a `CouponTerms`, put in a `Bond` and analysed. Its code is in the test package `guide`, beside `FirstStepsTest`: `RangeAccrualTerms`, the coupon, which the page gives whole, and `AddingAnInstrumentTest`, which builds the note and checks each output that the page shows.

**The coupon.** `RangeAccrualTerms(index, rate, lower, upper, basis)` is a public record. A period pays the rate times its years on the day count of `basis`, times n/N, where N is the calendar days from the period's start to its end, the end not counted, and n those on which the index is from `lower` to `upper`, both included. A period with no days pays nothing. Interest accrued to a settlement is the same over the days before it, and is 0 on or before the period's start and after its end, as the library's own coupons have it. These are the example's own terms, and no market's: a note's documents say which days are observed, and whether the rate of the last few is held, and the page says so. The record refuses a basis that is not simple interest, a number that is not finite and a `lower` above `upper`, and a day on which the index's rate is not finite is refused and not counted as outside.

**The figures.** A 6% note on Actual/360, simple, from 15 January to 15 July 2026, paid quarterly, with the range 3% to 4%, in the US corporate market, on a path of ten fixings, each held until the next, and the days counted by hand:

| From | Rate | Days to 15 April | Days from 15 April | Inside |
|------|------|------|------|------|
| 15 January | 3.50% | 18 | | yes |
| 2 February | 4.10% | 14 | | no |
| 16 February | 4.00% | 21 | | yes, on the bound |
| 9 March | 3.80% | 21 | | yes |
| 30 March | 2.95% | 14 | | no |
| 13 April | 3.00% | 2 | 26 | yes, on the bound |
| 11 May | 4.25% | | 21 | no |
| 1 June | 3.90% | | 14 | yes |
| 15 June | 3.20% | | 21 | yes |
| 6 July | 4.05% | | 9 | no |

So 62 of 90 days and 61 of 91. At 6% on Actual/360 a day inside pays 1/60 per 100, and the coupons are 62/60 and 61/60. Traded on Friday 27 February, it settles a business day later, on Monday 2 March: 32 of the 46 days so far are inside, and the accrued interest is 32/60. On a flat curve of 4%, continuous on Actual/365, from a z-spread quote of 0, the present value is 62/60·e^(−0.04·44/365) + (100 + 61/60)·e^(−0.04·135/365), worked in the test, and the price is that less the accrued interest. Tolerance 1e-10 per 100.

**What the page says of the results.** The coupon says it is limited (`Cashflow.isLimited`), so the price, the present value and what is solved from them carry the note `INTRINSIC_LIMITS`; the accrued interest does not, nor do the price and the present value from a price quote. The days inside are counted on the path as it is projected, and what the range is worth when rates move is not in the value. Nothing in the library values that (F-004, #37, designs the option models). The effective measures and `KEY_RATE_DV01` need an index path that moves with the curve (`CurveShiftable`), which a path of fixings is not, and are `NOT_APPLICABLE` without one (R-53). On a `ForwardRatePath`, which the sweep gives the note, they have values. Such a path needs a rate for every past calendar day that the coupon reads, so the page names `stepped` and `overnight`, which hold one, and a test settles inside a period on a `stepped` path: with the rates of 15 January, 2 and 16 February alone and then forwards of about 3.965%, 76 of the first 90 days pay and all of the next 91. The page also warns of the figures, which are to be read with care: the coupon is a count of days, so it jumps where a shift moves a forward across a bound, and the figure depends on the size of the shift.

## 16. Edge cases

| Case | What the caller sees |
|------|----------------------|
| Settlement on or after the last cash flow, but of a swap (below) | `INVALID_INPUT`, as F-001. Of a bond quoted `real` or `realYield`, a missing index level for the settlement date is reported first, as `MISSING_DATA` |
| Settlement before the start | cash flows whole, accrued interest 0, as today, but for a full first coupon (section 2.1) |
| Settlement on an ex-dividend date | the coupon, by the DMO's rule |
| A bond's settlement between a scheduled date and its payment date | the coupon is not the buyer's, as today (`hasOccurred` tests the scheduled date) |
| A rate fixing missing for a date before the path's first projected date | `MISSING_DATA`, naming the index and date |
| A perpetual leg that is indexed, whose last segment pays on a schedule in days, or whose last segment's coupon does not say from when it repeats | refused at `build()` |
| A perpetual bond on a yield basis that is not geometric, such as simple interest | refused at `build()`, or `INVALID_INPUT` where a quote or a measure names the basis |
| An index month not published and not projected | `MISSING_DATA`, naming the index and the month, for what reads it |
| A bond quoted `NOMINAL` with an indexed leg | its yield is on the cash flows as the scenario projects them |
| A real quotation of a bond with no index, or a simple yield or a yield to stated maturity of one with an index | refused at `build()`, naming `indexation` |
| A ratchet without `WITH_COUPONS`, or the reverse | refused, naming `uplift` |
| `WITH_COUPONS` on a leg with a segment that has no coupons | refused when the leg is built, naming `uplift` |
| `WITH_COUPONS` on a leg with an ex-coupon rule: the seller has the coupon's uplift from the ex-coupon date, and no terms read say what a settlement's ratio is from then | refused when the leg is built, naming `exCoupon` |
| A base on a reference date whose level the rounding leaves at 0 | refused when it is read, naming `base`: `INVALID_INPUT` |
| A reference of the caller's own that gives a level that is not positive and finite | refused when it is read, before any floor, naming `reference`, or `base` where it is the base's: `INVALID_INPUT` |
| An index ratio that its rounding leaves at 0, or that is infinite | refused when it is read, naming `rounding`: `INVALID_INPUT` |
| `assumedInflation` on a unit of account, or on another reference that reads daily values | `INVALID_INPUT`, naming `reference` |
| A repayment on a leg with a deflation floor, the index below its base | par, and the coupon due with it on the fallen ratio (31 CFR 356.30(b)) |
| A quarterly average with a first interest date more than three months after the start | refused, naming `firstInterestDate` |
| A floater whose index plus margin gives a factor of 0 or less | there is no factor (NaN): `priceFromDiscountMargin` refuses the margin, naming it, as it does one at which positive factors multiply to 0 and the price is infinite, and a solve whose bounds reach there is `NOT_CONVERGED`, never a false root. The default bounds do only over a period of ten years, and the caller can set others |
| A discount margin from a price where the periods to the one date left have no time in them, such as settlement on 30 January and the last payment on 31 January on 30E/360 | the price is the same at every margin, so there is none to give: `INVALID_INPUT`, naming `settleDate`, where the margin has its closed form. Where an exercise date or several payments send it to the solver, it is as for any bond on a basis with no time left: `NOT_CONVERGED` at a price off that one, and at that price a margin that fits as every other does. The price from a margin is as usual |
| A last payment moved back to the settlement date, in a market that discounts to the payment | no period is left, and the price is the payment's amount at any margin. A margin from another price is `NOT_CONVERGED` |
| An index with no finite rate for h, which only a caller's own path can give | `INVALID_INPUT`, naming the index |
| An observed rate that takes the notional to nothing or beyond over the coupon, compounded or simple, or over one day of a compounded overnight coupon | `INVALID_INPUT`, naming `rate` and the index, as a fixed coupon's is refused at `build()` |
| An observed period with no time in it on the coupon's day count, such as 30 to 31 January on 30E/360 | the rate of its first day, a lockout's held rate where it is locked, and no interest where the coupon's own days have no time either |
| A shifted observation period with no days in it, or a settlement on a period's first day | the rate that its one date takes, `lookback` business days before it, or a lockout's held rate where that date is locked, and no accrued interest on the first day |
| A discount margin asked of a bond whose index has no value for h, or for a date up to `lastObserved(s)` that a coupon reads | `MISSING_DATA` for the yield measures and the price, naming the index |
| A repayment on a date that is not a payment date | refused at `build()`, naming the date |
| A redemption paid before the coupon scheduled with it | the coupon is on the notional before the redemption (section 2.2) |
| A delivery date with no scheduled repayment, or that of the last repayment | refused at `build()`, naming the date |
| An extra payment at another price than the mandatory payment on its date | refused at `build()`, naming the date |
| Level payments at a rate of 0 | equal instalments |
| Amounts that add up to more or less than the notional, or a sinking fund's to more | refused at `build()`, naming `principal` |
| Settlement on the date of a repayment | the repayment is the seller's, and u is after it |
| Settlement after the last repayment, with coupons on nothing still to come | `INVALID_INPUT`, naming `settleDate`, from `OUTSTANDING` and `toStatedMaturity()` |
| A partial call of a fixed amount on a bond quoted `OUTSTANDING` | the amount is of the bond's own notional, so the yield is that of `NOMINAL` |
| A perpetual bond with `ScheduledPrincipal`, `EqualInstalments`, `LevelPayments` or `SinkingFund` | refused |
| A date past a calendar's years, with the regional calendar given by the caller | `YearNotCoveredException`, as F-008, except for a perpetual leg, whose schedule and ex-coupon calendars go on with weekends. An observation's or a day count's calendar is the caller's to wrap (section 6) |
| A swap with one leg, or two on one side | refused |
| A swap's leg that is perpetual, indexed, in another currency, or with an ex-coupon rule | refused, naming the part |
| A swap valued before it starts | the value on the curves on the trade date, not on the start |
| A swap valued on the last day of a period, or the day after, with a payment lag | that period's payments are in the value until they are made |
| A swap after its last payment | a value and `EFFECTIVE_DV01` of 0. The par rate is `INVALID_INPUT`, and the effective duration and convexity are `NOT_APPLICABLE` |
| A floating payment of a period that has ended, not yet paid | valued on its fixings, which are needed |
| A swap with no leg that has a rate | `PAR_RATE` is `NOT_APPLICABLE` |
| The par rate of a long leg with level payments, paid more than once a year (30 years, monthly) | `INVALID_INPUT` naming `principal`, with the default bounds: at 20% a long period's coupon is more than the level payment, so the terms cannot be made (section 2.2). A lower upper bound, by `setParRateSolverConfig`, finds it, and the Javadoc says so. Tested both ways |

## 17. Precision and tests

Tolerances are per 100 of notional unless said. Yield, margin and spread solves use F-001's solver contract and defaults.

| Test | Expected figure from | Tolerance |
|------|----------------------|-----------|
| TIPS index: 154.63333, 154.65000, ratio 1.00011 | 31 CFR 356 App. B I.B | exact at 5 decimals |
| TIPS price, r = s: 99.811030 | the same, III, example A | 5e-7 |
| TIPS with a part-period, street: 99.801134 | the formula of R-01 of F-006 worked outside the code. The source's own figure, 99.797017, is the auction's (R-38), and the test says so | 5e-7 |
| Treasury FRN: 100.000000, 100.111551, 100.058173, 100.038740 | the same, IV, examples A to C | 5e-7 |
| Treasury FRN 91282CMJ7, coupons of 30 April and 31 July 2025: 1.075713577, 1.121592762 | the Treasury's *FRN Daily Indexes*, its daily accruals added up | 5e-8: each day is rounded to 9 decimals |
| Compounding: SOFR index 1.00034365, SONIA 0.7121%, €STR −0.53888%, TONA −0.0305% | New York Fed, Bank of England, ECB, Osaka Exchange | the decimals printed |
| UK 3-month: RefRPI of 20 July 2001, 173.77419 | the DMO's Annex B | exact at 5 decimals |
| UK 3-month and 8-month prices, before and after the switch | the DMO's formulas, worked in the test: it prints no price. Two flows or more, and one with α = 1, before the switch | 1e-9 |
| UK 3-month and 8-month accrued interest, before and after the ex-dividend date | the DMO's section 3, (1)(i) and (ii), worked in the test | 1e-10 |
| Germany's and Japan's references | the formulas worked by hand, no example being published | exact at the rounding |
| Sweden: linker 126.239673, accrued 0.124991 | Swedish National Debt Office, 2023 | 5e-7 |
| Mexico: Bonos 97.45968, Udibonos 98.30596 | Banco de México | 5e-6 |
| Brazil: LTN 753.315323, NTN-F 903.075616, NTN-B 1,678.012540 | Tesouro Nacional | 5e-3 per 1,000: the source truncates inside the formula (R-37). The NTN-B test sets the Treasury's calendar-day proration, which its figure uses |
| Peru: 94.1947 | Ministry of Economy and Finance, 30 September 2026 | 5e-5 |
| Australia, indexed: K 107.12 and 107.45, chained from the published index of September 2014 to June 2019 | AOFM | exact at 2 decimals |
| Australia, indexed: 132.835, 132.794 | AOFM | 5e-4 |
| A UK linker on published data alone, the redemption's index not published and no growth given: `real` and `assumedInflation` with `WHEN_ALL_KNOWN` price it as with `NONE` | the two compared | 0 |
| A daily path with values for 1 to 15 September alone: the last published month is August, which has no level, and a payment in September is not known | the rule | exact |
| Australia, a first period of half a quarter: 100.49876 at p = 1% and 99.49874 at p = −1% at the start | the formula, worked by hand | 5e-6 |
| Australia, settled on the interest date 21 August 2019: 132.71401 | the AOFM's formula with f = d, worked in the test | 5e-5 |
| Canada, accrued: 1.6712, 2.4863 | IIAC | 5e-5 |
| BTP Italia: coupons 16.80, 23.50 and the deflation table | the Ministry's sheet | 5e-3 per 1,000 |
| BTP Italia: accrued to 20 March 2014, 1.03 + 2.27 with a ratio of 1.00227 | the same | 5e-3 per 1,000 |
| BTP Italia: the ratio at settlement on 1 September 2012, 0.99615 | the sheet's index, and the decree's formula | exact at 5 decimals |
| Singapore, ex-coupon accrued −0.04 | MAS, Appendix I | 5e-3 |
| Average life 8.85 years | Touro University text (secondary) | 1e-12 |
| Level payments: 100 over 5 annual periods at 5%, 23.097480 a year | the annuity formula worked in the test | 1e-9 |
| Amortizing, 5% annual, 20 a year at 8%: 92.445, and 88.022 to stated maturity | the discounted flows worked in the test | 5e-4 |
| `OUTSTANDING` against `NOMINAL` with simple interest in the final period, settled after the last ex-coupon date, and with a call in a period whose coupon has gone ex | prices in the ratio u at one yield | 1e-10 |
| The same after two repayments, `OUTSTANDING` and `NOMINAL` | prices in the ratio u at one yield, worked in the test | 1e-10 |
| Perpetual | the DMO's closed form, worked in the test | 1e-10 |
| Swap par rate on one curve | [P(T0) − P(Tn)] / Σ τP, worked in the test | 1e-12 |
| The par spread of a basis swap, and with a floor | the legs' discounted flows worked in the test; repriced to 0 | 1e-12; 1e-10 |
| A solved V equal at both bounds, with roots between them | a caller's coupon as section 8.2 says: `NOT_CONVERGED`, and 10% with bounds of 5% and 20% | 1e-10 |
| A EURIBOR forward, its fixing two TARGET days before the reset, on a curve that is not flat | the discount factors at the deposit's start and end, in the test, and a bump against two paths made on shifted curves | 1e-12 |
| A compounded overnight leg with a daily floor: two par spreads | `NOT_CONVERGED` at the default bounds, −4.7814% with bounds of −10% and 0%, and 2.4540% with bounds of 0% and 20%. Section 8.2 has the inputs; its leg comes first and both legs float, so x is its spread. For a spread s with 3% + s below 5%, s + (360/365)·[(1 + (5% − s)/360)³⁶⁵ − 1] = 5.5%; above it, s = 5.5% − (360/365)·[(1 + 3%/360)³⁶⁵ − 1] | 5e-7 |
| The par rate of a leg with level payments, 5.3588% | worked outside the code | 5e-7 |
| A spread s that a caller's observation compounds: a year's coupon on 30/360 pays (1 + (4% + s)/4)⁴ − 1, against a second floating leg whose index is 5% and comes after it, since a fixed leg would take x itself, so s = 4·(1.05^¼ − 1) − 4% = 0.9089% | the formula, by hand | 5e-7 |
| Swap par rate with two curves and a payment lag | Bianchetti's equation 60 worked in the test | 1e-12 |
| Bond of today, built both ways | today's classes, then the pinned figures of F-001's and F-006's tests | R-56 |

The BTP Italia sheet's figure for 20 March and the Swedish document's list of inputs contradict their own formulas ([sources.md](sources.md), part A sections 1.6 and 1.11). They are not used.

Property tests: price from yield from price returns the price to 1e-9 for each catalogue type with a full set of conventions; the sum of a leg's repayments is its notional; an indexed bond with a flat index equals its nominal twin; a swap's value is minus its mirror's.

**Performance.** The primitive path (F-001 R-36) allocates nothing after preparing, with a view as without: `PreparedInstrument` compiles the view's cash flows once for its settlement date. Building a 30-year bond is measured beside today's `FixedCouponBond`, with no target. Measured (#94, 2026-12-30, 20,000 builds a round after warming up): about 35 µs, where `FixedCouponBond` took 7 to 9 µs. The terms are checked by generating their cash flows, and the bond generates them again.
