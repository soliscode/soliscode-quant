# How to add an instrument

**Goal:** a bond or a swap that the library does not have, priced and analysed like the library's own. The example is a range accrual note: it pays 6% a year, but only for the days on which an index is between 3% and 4%.

Nothing in the library knows about range accruals. You write one record, and the rest is parts that are there already. The library's own instruments are made in the same way, from the same public API, and its build checks that they are.

## Before you start

- The next release of SolisCode Quant, or a build of `main`: the newest release, 0.1.2, does not have the package `terms`. So the links to the Javadoc on this page work once that release is out.
- [First steps](../getting-started/first-steps.md), and the terms of your instrument: what it pays, when, and how it is quoted.

## Decide what you have to write

An instrument is its **terms**, which are data, and the engine never asks what kind it is. A bond has one leg and a swap two or more. A leg has coupons, a schedule and a principal, and may have indexation. Write as little as you can: take the first row that fits.

| Your instrument | What you write |
|---|---|
| Has payments the library's parts can describe: a step-up, a floater with a cap, a sinking fund, a fixed-to-float bond, a basis swap | Nothing. Put the parts in a `Leg`, and the leg in `Bond.builder()` or `Swap.builder()`. See [Configuration](../reference/configuration.md) |
| Is a market's usual bond, which you build often | A `BondType` or a `SwapType`, with your conventions and their sources |
| Floats on an index as the library's floaters do, but reads it on other days, or averages it another way | A `RateObservation`, for `FloatingCouponTerms` |
| Pays interest by another rule | A `CouponTerms`, as in this guide |
| Repays its notional in another pattern, on coupon dates | A `PrincipalTerms` |
| Follows a price index by another rule: other months, or another interpolation | An `IndexReference`, for a bond's `IndexationTerms`. A swap's leg cannot follow a price index |
| Has payments the library can make, but a price or a yield that is for something else, such as another unit | A `Quotation` |
| Is not one leg, or several, of coupons and principal | An `Instrument`, or a `Priceable`: see [the last section](#if-no-leg-describes-it) |

A new part goes in the library's own `Leg`, so the schedule, the business days, the ex-coupon dates, the options and every measure work with it. Make it an immutable value with an `equals`, as a record is: terms are compared by value.

## Steps

1. **Write the coupon's terms.** A [`CouponTerms`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/terms/CouponTerms.html) makes the coupon of each period. It is given the period's dates, and gives back an `InterestPayment`, which reads the index from the scenario when it is asked for its amount.

   This one counts the days from the period's start to its end, the end not counted. A day on which the index is at a bound is inside the range. The interest accrued to a settlement is counted in the same way.

   ```java
   import java.time.LocalDate;
   import java.util.Collection;
   import java.util.List;
   import java.util.Objects;
   import java.util.Optional;

   import com.soliscode.quant.cashflows.FloatingInterestPayment;
   import com.soliscode.quant.cashflows.InterestPayment;
   import com.soliscode.quant.model.RatePath;
   import com.soliscode.quant.model.Symbol;
   import com.soliscode.quant.rate.CompoundingMethod;
   import com.soliscode.quant.rate.InterestRateBasis;
   import com.soliscode.quant.schedule.SchedulePeriod;
   import com.soliscode.quant.terms.CouponPeriod;
   import com.soliscode.quant.terms.CouponTerms;

   /// A coupon that accrues only on the days an index is inside a range: the worked example of the user guide's
   /// `docs/user-guide/how-to/adding-an-instrument.md`, which gives this record whole.
   ///
   /// @param index the index that is observed.
   /// @param rate  the annual rate, as a decimal, earned on a day inside the range.
   /// @param lower the lowest rate inside the range.
   /// @param upper the highest rate inside the range.
   /// @param basis the basis the interest accrues on, which must be simple interest.
   public record RangeAccrualTerms(Symbol<RatePath> index, double rate, double lower, double upper,
           InterestRateBasis basis) implements CouponTerms {

       /// Checks the parts.
       public RangeAccrualTerms {
           Objects.requireNonNull(index, "index");
           Objects.requireNonNull(basis, "basis");
           if (!basis.getCompounding().equals(CompoundingMethod.SIMPLE)) {
               throw new IllegalArgumentException("basis must be simple interest: " + basis);
           }
           if (!Double.isFinite(rate)) {
               throw new IllegalArgumentException("rate must be finite: " + rate);
           }
           if (!Double.isFinite(lower)) {
               throw new IllegalArgumentException("lower must be finite: " + lower);
           }
           if (!Double.isFinite(upper) || upper < lower) {
               throw new IllegalArgumentException("upper must be finite and at least lower, " + lower + ": " + upper);
           }
       }

       @Override
       public InterestPayment coupon(final CouponPeriod period) {
           return new Coupon(this, period);
       }

       @Override
       public Optional<InterestRateBasis> rateBasis() {
           return Optional.of(basis);
       }

       /// The coupon of one period.
       private record Coupon(RangeAccrualTerms terms, CouponPeriod period) implements FloatingInterestPayment {

           @Override
           public double getCashAmount(final RatePath path, final double notional) {
               return interestTo(getAccrualEndDate(), path, notional);
           }

           @Override
           public double accruedInterest(final LocalDate settleDate, final RatePath path, final double notional) {
               return settleDate.isAfter(getAccrualEndDate()) ? 0.0 : interestTo(settleDate, path, notional);
           }

           /// The interest of the days from the period's start to a date, which is not counted itself.
           private double interestTo(final LocalDate end, final RatePath path, final double notional) {
               final LocalDate start = getAccrualStartDate();
               if (!end.isAfter(start)) {
                   return 0.0;
               }
               int days = 0;
               int inside = 0;
               for (LocalDate day = start; day.isBefore(end); day = day.plusDays(1)) {
                   final double observed = path.getAtDate(day);
                   if (!Double.isFinite(observed)) {
                       throw new IllegalArgumentException("index: the rate on " + day + " is not finite: " + observed);
                   }
                   days++;
                   if (observed >= terms.lower && observed <= terms.upper) {
                       inside++;
                   }
               }
               final SchedulePeriod accrual = period.accrual();
               final double years = terms.basis.getDayCount().yearFraction(start, end, accrual.getRefStartDate(),
                       accrual.getRefEndDate(), accrual.getEndDate());
               return notional * (terms.rate * (years * inside / days));
           }

           /// The range limits what the coupon pays, so a value that counts it says that it took no option's value.
           @Override
           public boolean isLimited() {
               return true;
           }

           @Override
           public Symbol<RatePath> getBenchmarkRateSymbol() {
               return terms.index;
           }

           @Override
           public Collection<Symbol<?>> getScenarioSymbols() {
               return List.of(terms.index);
           }

           @Override
           public LocalDate getDate() {
               return period.paymentDate();
           }

           @Override
           public LocalDate getAccrualStartDate() {
               return period.accrual().getStartDate();
           }

           @Override
           public LocalDate getAccrualEndDate() {
               return period.accrual().getEndDate();
           }

           @Override
           public boolean hasExCouponDate() {
               return period.exCoupon().isPresent();
           }

           @Override
           public LocalDate getExCouponDate() {
               return period.exCouponDate().orElse(getAccrualEndDate());
           }
       }
   }
   ```

   > **Note:** these are the example's own rules. Your note's documents say which days are observed, whether the last few take the rate of an earlier day, and how interest accrues. Follow them.

   What the library asks of a coupon:
   - It accrues over `period.accrual()`, is paid on `period.paymentDate()` and goes ex-coupon on `period.exCouponDate()`. The leg is refused when it is built if the coupon does not.
   - It gives a finite amount for any notional from 0 to the leg's.
   - It refuses what it cannot price. This one takes simple interest alone, since a basis that compounds gives no number at some rates and frequencies.
   - `rateBasis()` gives the yield its day count and frequency, where the market takes them from the coupon.
   - For a bond with no maturity, it overrides `repeatsFrom()`. For a swap's par rate, it overrides `withRate(double)`.

2. **Name the market, the index and the dates.** The imports of this step and the next are in the [test](../../../quant-analytics/src/test/java/com/soliscode/quant/guide/AddingAnInstrumentTest.java) that this page's code comes from.

   ```java
   private static final BondMarket MARKET = Markets.US_CORPORATE_BOND_MARKET;
   private static final Symbol<RatePath> INDEX = Symbol.of("MY-INDEX", RatePath.class);
   private static final InterestRateBasis ACT_360 = new InterestRateBasis(DayCounts.ACTUAL_360,
           CompoundingMethod.SIMPLE, Frequency.QUARTERLY);
   private static final LocalDate START = LocalDate.of(2026, 1, 15);
   private static final LocalDate TRADE = LocalDate.of(2026, 2, 27);
   private static final LocalDate JULY = LocalDate.of(2026, 7, 15);
   ```

3. **Put the coupon in a leg, and the leg in a bond.**

   ```java
   private static Bond note() {
       final ScheduleTerms quarterly = ScheduleTerms.builder()
               .setPeriod(Period.ofMonths(3))
               .setRoll(RollConventions.NONE)
               .setCalendar(Calendars.WEEKENDS_ONLY)
               .setCouponAdjustment(DateAdjustments.FOLLOWING)
               .build();
       final RangeAccrualTerms coupon = new RangeAccrualTerms(INDEX, 0.06, 0.03, 0.04, ACT_360);
       final Leg leg = Leg.builder()
               .setSide(Side.RECEIVE)
               .setCurrency(MARKET.getCurrency())
               .setNotional(100.0)
               .setStartDate(START)
               .setMaturityDate(JULY)
               .addCoupons(new CouponSegment(START, coupon, quarterly))
               .setPrincipal(BulletPrincipal.AT_PAR)
               .build();
       return Bond.builder().setMarket(MARKET).setLeg(leg).build();
   }
   ```

4. **Give the scenario the index and a discount curve.** The example has ten fixings, each of which holds until the next, and a flat curve of 4%.

   ```java
   private static Scenario scenario() {
       final RatePath fixings = new DiscreteRatePath.Builder()
               .setBaseDate(START)
               .setBasis(ACT_360)
               .add(LocalDate.of(2026, 1, 15), 0.0350)
               .add(LocalDate.of(2026, 2, 2), 0.0410)
               .add(LocalDate.of(2026, 2, 16), 0.0400)
               .add(LocalDate.of(2026, 3, 9), 0.0380)
               .add(LocalDate.of(2026, 3, 30), 0.0295)
               .add(LocalDate.of(2026, 4, 13), 0.0300)
               .add(LocalDate.of(2026, 5, 11), 0.0425)
               .add(LocalDate.of(2026, 6, 1), 0.0390)
               .add(LocalDate.of(2026, 6, 15), 0.0320)
               .add(LocalDate.of(2026, 7, 6), 0.0405)
               .build();
       final ZeroRateCurve curve = new ZeroRateCurve.Builder()
               .setBaseDate(TRADE)
               .setBasis(new InterestRateBasis(DayCounts.ACTUAL_365_FIXED, CompoundingMethod.CONTINUOUS,
                       Frequency.ANNUAL))
               .addPoint(0.0, 0.04)
               .addPoint(10.0, 0.04)
               .build();
       return Scenario.of(INDEX, fixings).overrideFactor(MARKET.getDiscountCurveSymbol(), curve);
   }
   ```

5. **Analyse it.** The trade is on Friday 27 February 2026, and settles on Monday 2 March. A z-spread of 0 values the note on the curve itself.

   ```java
   private static Analysis analyze() {
       final Quote quote = Quote.ofZSpread(0.0, TRADE, MARKET);
       return note().analyze(quote, Set.of(Measures.PRICE, Measures.ACCRUED, Measures.PRESENT_VALUE, Measures.YIELD,
               Measures.EFFECTIVE_DURATION, Measures.KEY_RATE_DV01), scenario());
   }
   ```

## Check that it worked

Print the cash flows and the results:

```java
for (final InstrumentCashflow cashflow : note().cashflows(scenario())) {
    System.out.printf(Locale.ROOT, "%s %s %.6f%n", cashflow.paymentDate(), cashflow.kind(), cashflow.amount());
}
final Analysis analysis = analyze();
System.out.printf(Locale.ROOT, "price %.6f, accrued %.6f%n", analysis.getDouble(Measures.PRICE),
        analysis.getDouble(Measures.ACCRUED));
System.out.println(analysis.getNotes(Measures.PRICE));
```

You should see:

```text
2026-04-15 INTEREST 1.033333
2026-07-15 INTEREST 1.016667
2026-07-15 PRINCIPAL 100.000000
price 100.028204, accrued 0.533333
[INTRINSIC_LIMITS]
```

Check the coupons of an instrument of your own by hand, as here. The index is inside the range on 62 of the 90 days to 15 April, and on 61 of the 91 days after it. At 6% on Actual/360 each of those days pays 1/60, so the coupons are 62/60 and 61/60. By 2 March it has been inside on 32 days, and 32/60 has accrued.

## Read the results with care

- **`INTRINSIC_LIMITS`** is there because the coupon's `isLimited()` is `true`. The days inside are counted on the path as the scenario projects it. What the range may gain or lose as rates move, its option value, is not in the price, and nothing in the library values it. A coupon whose terms limit what it pays should say so, and then the price, the present value and what is solved from them carry the note. The accrued interest does not. Nor do the price and the present value where you quoted the price yourself.
- **The effective measures and `KEY_RATE_DV01`** are `NOT_APPLICABLE` here. They shift the curve, and a path of fixings does not move with it. Use a [`ForwardRatePath`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/model/ForwardRatePath.html), which projects the index from a curve, and they have values.
- **A `ForwardRatePath` never fills in a past rate** unless you say how, and this coupon reads every calendar day, weekends too. A day before the projection starts that has no rate is `MISSING_DATA`, for the price as well. So for a coupon like this, choose the path by the index. For a term rate, such as a three-month one, use `ForwardRatePath.stepped` with the rate's tenor: it holds each rate for up to the number of days you give, and then projects over the tenor. For an overnight rate, and for no other, use `ForwardRatePath.overnight`: it gives a day that is not a business day the rate of the business day before, and projects from one business day to the next. The constructor's path needs a rate on every one of those days.
- **The effective measures jump for a range accrual.** A coupon that counts days changes by a whole day's interest when a shift takes a forward across a bound, and not at all when it does not. So the figure depends on the size of the shift.

## If no leg describes it

If the cash flows are not coupons and principal on a leg, give the engine the cash flows themselves:

- **For a schedule you have already,** use [`CashflowInstrument`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/pricing/CashflowInstrument.html): cash flows, a bond market, a yield basis and a price convention, with options if there are any. You write no class.
- **For a type of your own,** implement [`Instrument`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/instrument/Instrument.html), or extend `AbstractInstrument`, which holds the market and the calendar. `getPricingTerms()` is the method that matters: build its answer with `PricingTerms.builder(cashflows, marketConvention, priceConvention)`. Give it `setYieldBasis` if the instrument has a yield. If it has options, give it both `setOptions` and `setDefaultOptionConvention`, since by default no option is exercised. `cashflows` and `analyze` then work as they are. You write `settleDate`, `presentValue` and `presentValueFromQuote` too.
- **For the engine alone,** implement [`Priceable`](https://soliscode.github.io/soliscode-quant/latest/com/soliscode/quant/pricing/Priceable.html), which has two methods to write, `getMarket()` and `getPricingTerms()`.

## Troubleshooting

| Symptom | Fix |
|---|---|
| `Leg.Builder.build()` throws an `IllegalArgumentException` that starts with `coupon: the coupon scheduled on` | Take the dates from the `CouponPeriod`, and not from the schedule you gave |
| `MissingFactorException`, or a measure that is `MISSING_DATA` | Put the index in the scenario under the symbol that your coupon names, with a rate for every day it reads |
| `INVALID_INPUT`, or an `IllegalArgumentException` that names `date` | A `DiscreteRatePath` has no rate before its first date. Start it on or before the first day that the coupon reads |
| A leg with no maturity is refused | Override `repeatsFrom()`, if the coupon's terms stop changing |

## See also

- The code of this page, which the build runs and checks against the output above: [`RangeAccrualTerms.java`](../../../quant-analytics/src/test/java/com/soliscode/quant/guide/RangeAccrualTerms.java) and [`AddingAnInstrumentTest.java`](../../../quant-analytics/src/test/java/com/soliscode/quant/guide/AddingAnInstrumentTest.java)
- [Configuration](../reference/configuration.md): the library's own parts
- [API reference](../reference/api.md)
- [The design of the parts](../../design/features/002-instrument-composition/design.md)
