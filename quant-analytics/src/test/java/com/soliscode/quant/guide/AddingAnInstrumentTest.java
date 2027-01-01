/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.guide;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.instrument.InstrumentCashflow;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.ContinuousRatePath;
import com.soliscode.quant.model.DiscreteRatePath;
import com.soliscode.quant.model.ForwardRatePath;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.MeasureErrorKind;
import com.soliscode.quant.pricing.MeasureNote;
import com.soliscode.quant.pricing.MeasureResult;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.terms.BulletPrincipal;
import com.soliscode.quant.terms.CouponSegment;
import com.soliscode.quant.terms.Leg;
import com.soliscode.quant.terms.ScheduleTerms;
import com.soliscode.quant.terms.Side;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;
import com.soliscode.quant.time.series.DoubleDateSeries;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;
import static org.assertj.core.api.Assertions.withinPercentage;

/// The code of the user guide's `docs/user-guide/how-to/adding-an-instrument.md`: a range accrual note, made of
/// [RangeAccrualTerms] and the library's own parts. Each statement of [#note()], [#scenario()] and [#analyze()] is the
/// page's, and [#output()] checks each line that the page shows. The expected figures are counted by hand from the ten
/// fixings (F-002 design section 15): a day inside the range pays 6%/360 of 100, which is 1/60.
@DisplayName("The user guide's range accrual note")
class AddingAnInstrumentTest {

    private static final double TOLERANCE = 1e-10;
    private static final BondMarket MARKET = Markets.US_CORPORATE_BOND_MARKET;
    private static final Symbol<RatePath> INDEX = Symbol.of("MY-INDEX", RatePath.class);
    private static final InterestRateBasis ACT_360 = new InterestRateBasis(DayCounts.ACTUAL_360,
            CompoundingMethod.SIMPLE, Frequency.QUARTERLY);
    private static final LocalDate START = LocalDate.of(2026, 1, 15);
    private static final LocalDate TRADE = LocalDate.of(2026, 2, 27);
    private static final LocalDate APRIL = LocalDate.of(2026, 4, 15);
    private static final LocalDate JULY = LocalDate.of(2026, 7, 15);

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

    private static Analysis analyze() {
        final Quote quote = Quote.ofZSpread(0.0, TRADE, MARKET);
        return note().analyze(quote, Set.of(Measures.PRICE, Measures.ACCRUED, Measures.PRESENT_VALUE, Measures.YIELD,
                Measures.EFFECTIVE_DURATION, Measures.KEY_RATE_DV01), scenario());
    }

    private static double accrued(final LocalDate settleDate) {
        return note().getPricingTerms().accruedInterest(settleDate, scenario());
    }

    @Test
    @DisplayName("prints what the page shows")
    void output() {
        final StringBuilder out = new StringBuilder();
        for (final InstrumentCashflow cashflow : note().cashflows(scenario())) {
            out.append(String.format(Locale.ROOT, "%s %s %.6f%n", cashflow.paymentDate(), cashflow.kind(),
                    cashflow.amount()));
        }
        final Analysis analysis = analyze();
        out.append(String.format(Locale.ROOT, "price %.6f, accrued %.6f%n", analysis.getDouble(Measures.PRICE),
                analysis.getDouble(Measures.ACCRUED)));
        out.append(String.format(Locale.ROOT, "%s%n", analysis.getNotes(Measures.PRICE)));

        assertThat(out.toString().lines()).containsExactly(
                "2026-04-15 INTEREST 1.033333",
                "2026-07-15 INTEREST 1.016667",
                "2026-07-15 PRINCIPAL 100.000000",
                "price 100.028204, accrued 0.533333",
                "[INTRINSIC_LIMITS]");
    }

    @Test
    @DisplayName("pays for 62 of the first 90 days and 61 of the next 91, both bounds being inside")
    void coupons() {
        final List<InstrumentCashflow> cashflows = note().cashflows(scenario());

        assertThat(cashflows).extracting(InstrumentCashflow::paymentDate).containsExactly(APRIL, JULY, JULY);
        assertThat(cashflows.get(0).amount()).isCloseTo(62.0 / 60.0, within(TOLERANCE));
        assertThat(cashflows.get(1).amount()).isCloseTo(61.0 / 60.0, within(TOLERANCE));
        assertThat(cashflows.get(0).certain()).isFalse();
    }

    @Test
    @DisplayName("has accrued the 32 days inside the range by 2 March, and nothing on a period's first day")
    void accruedInterest() {
        assertThat(accrued(LocalDate.of(2026, 3, 2))).isCloseTo(32.0 / 60.0, within(TOLERANCE));
        assertThat(accrued(LocalDate.of(2026, 2, 10))).as("outside the range since 2 February")
                .isCloseTo(18.0 / 60.0, within(TOLERANCE));
        assertThat(accrued(START)).isZero();
        assertThat(accrued(APRIL)).isZero();
    }

    @Test
    @DisplayName("is worth its two payments discounted on the curve from the settlement date")
    void value() {
        final Analysis analysis = analyze();
        final double presentValue = 62.0 / 60.0 * Math.exp(-0.04 * 44 / 365)
                + (100.0 + 61.0 / 60.0) * Math.exp(-0.04 * 135 / 365);

        assertThat(analysis.getSettleDate()).isEqualTo(LocalDate.of(2026, 3, 2));
        assertThat(analysis.getDouble(Measures.PRESENT_VALUE)).isCloseTo(presentValue, within(TOLERANCE));
        assertThat(analysis.getDouble(Measures.PRICE)).isCloseTo(presentValue - 32.0 / 60.0, within(TOLERANCE));
        assertThat(analysis.result(Measures.YIELD).isValue()).isTrue();
    }

    @Test
    @DisplayName("notes that its value took the range as projected, and has no curve risk on a path of fixings")
    void whatTheResultsSay() {
        final Analysis analysis = analyze();

        assertThat(analysis.getNotes(Measures.PRESENT_VALUE)).containsExactly(MeasureNote.INTRINSIC_LIMITS);
        assertThat(analysis.getNotes(Measures.YIELD)).containsExactly(MeasureNote.INTRINSIC_LIMITS);
        assertThat(analysis.getNotes(Measures.ACCRUED)).isEmpty();
        for (final MeasureResult<?> result : List.of(analysis.result(Measures.EFFECTIVE_DURATION),
                analysis.result(Measures.KEY_RATE_DV01))) {
            assertThat(result).isInstanceOfSatisfying(MeasureResult.Failure.class,
                    failure -> assertThat(failure.kind()).isEqualTo(MeasureErrorKind.NOT_APPLICABLE));
        }
    }

    /// The rates set by the trade date, each by the day it takes effect.
    private static DoubleDateSeries ratesSet() {
        return DoubleDateSeries.builder().add(LocalDate.of(2026, 1, 15), 0.0350)
                .add(LocalDate.of(2026, 2, 2), 0.0410).add(LocalDate.of(2026, 2, 16), 0.0400).build();
    }

    /// The index is inside the range for 18 days from 15 January, and from 16 February on: at 4% while that rate is
    /// held, and then at the curve's forwards, which are about 3.965% on Actual/360: over 91 days,
    /// (e^(0.04 · 91/365) - 1) · 360/91. So 76 of the first 90 days pay, and all of the next 91.
    @Test
    @DisplayName("has curve risk on a path that holds the rates set and then projects, settled inside a period")
    void projectedIndex() {
        final Scenario flat = scenario();
        final ZeroRateCurve curve = flat.requireFactor(MARKET.getDiscountCurveSymbol());
        final Scenario projected = flat.overrideFactor(INDEX, ForwardRatePath.stepped(INDEX, curve,
                Period.ofMonths(3), ACT_360, ratesSet(), 21, TRADE));

        final List<InstrumentCashflow> cashflows = note().cashflows(projected);
        final Analysis analysis = note().analyze(Quote.ofZSpread(0.0, TRADE, MARKET), Set.of(Measures.ACCRUED,
                Measures.EFFECTIVE_DURATION, Measures.EFFECTIVE_CONVEXITY, Measures.EFFECTIVE_DV01,
                Measures.KEY_RATE_DV01), projected);

        assertThat(cashflows.get(0).amount()).isCloseTo(76.0 / 60.0, within(TOLERANCE));
        assertThat(cashflows.get(1).amount()).isCloseTo(91.0 / 60.0, within(TOLERANCE));
        assertThat(analysis.getDouble(Measures.ACCRUED)).isCloseTo(32.0 / 60.0, within(TOLERANCE));
        assertThat(analysis.getMeasures()).allMatch(measure -> analysis.result(measure).isValue());
    }

    @Test
    @DisplayName("has no amount on a term rate's path that lacks a past day's fixing, which is never held or projected")
    void missingFixing() {
        final Scenario flat = scenario();
        final Scenario gaps = flat.overrideFactor(INDEX, new ForwardRatePath(INDEX,
                flat.requireFactor(MARKET.getDiscountCurveSymbol()), Period.ofMonths(3), ACT_360, ratesSet()));

        assertThatExceptionOfType(MissingFactorException.class).isThrownBy(() -> note().cashflows(gaps))
                .withMessageContaining("2026-01-16");
    }

    @Test
    @DisplayName("has a finite amount at any rate whose interest is finite")
    void hugeRate() {
        final Leg leg = note().getTerms().leg();
        final CouponSegment segment = leg.coupons().getFirst();
        final Leg huge = leg.toBuilder().setCoupons(List.of(new CouponSegment(START,
                new RangeAccrualTerms(INDEX, 1e306, 0.0, 1.0, ACT_360), segment.schedule()))).build();
        final Bond bond = Bond.builder().setMarket(MARKET).setLeg(huge).build();

        // All of the 90 days to 15 April are inside: 100 · 1e306 · 90/360.
        assertThat(bond.cashflows(scenario()).getFirst().amount()).isCloseTo(2.5e307, withinPercentage(1e-10));
    }

    @Test
    @DisplayName("refuses a day on which the index has no finite rate, and does not count it as outside the range")
    void rateThatIsNotFinite() {
        final Function<Double, Double> noRate = years -> Double.NaN;
        final RatePath broken = new ContinuousRatePath(noRate, START, ACT_360);

        assertThatIllegalArgumentException().isThrownBy(() -> note().cashflows(Scenario.of(INDEX, broken)))
                .withMessageContaining("index").withMessageContaining("2026-01-15");
    }

    @Test
    @DisplayName("refuses a rate or a bound that is not finite, a range upside down, and interest that compounds")
    void refusals() {
        for (final Compounding compounding : List.of(CompoundingMethod.PERIODIC, CompoundingMethod.SIMPLE_DISCOUNT)) {
            assertThatIllegalArgumentException().isThrownBy(() -> new RangeAccrualTerms(INDEX, 0.06, 0.03, 0.04,
                    ACT_360.withCompounding(compounding))).withMessageContaining("basis");
        }
        assertThatIllegalArgumentException().isThrownBy(() -> new RangeAccrualTerms(INDEX, Double.NaN, 0.03, 0.04,
                ACT_360)).withMessageContaining("rate");
        assertThatIllegalArgumentException().isThrownBy(() -> new RangeAccrualTerms(INDEX, 0.06, Double.NaN, 0.04,
                ACT_360)).withMessageContaining("lower");
        assertThatIllegalArgumentException().isThrownBy(() -> new RangeAccrualTerms(INDEX, 0.06, 0.03, Double.NaN,
                ACT_360)).withMessageContaining("upper");
        assertThatIllegalArgumentException().isThrownBy(() -> new RangeAccrualTerms(INDEX, 0.06, 0.04, 0.03,
                ACT_360)).withMessageContaining("upper");
    }
}
