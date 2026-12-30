/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.calc.CashflowOASCalculations;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.OASQuote;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.ZSpreadQuote;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.ConstantRatePath;
import com.soliscode.quant.model.ForwardRatePath;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.CurveShift;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.option.BermudanOptionStyle;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.terms.FixingTime;
import com.soliscode.quant.terms.Floaters;
import com.soliscode.quant.terms.FloatingCouponTerms;
import com.soliscode.quant.terms.IndexedRate;
import com.soliscode.quant.terms.LimitLevel;
import com.soliscode.quant.terms.RateObservation;
import com.soliscode.quant.terms.TermRateObservation;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;
import com.soliscode.quant.time.series.DoubleDateSeries;

import static com.soliscode.quant.terms.Floaters.ACT_360;
import static com.soliscode.quant.terms.Floaters.INDEX;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// The curve bumps of a floater whose projections move with the curve (F-002 design section 8.1): F-001 R-24a, settled.
@DisplayName("Bumps of a floating-rate note")
class FloaterBumpTest {

    private static final BondMarket MARKET = Markets.US_TREASURY_BOND_MARKET;
    /// The first coupon date of a note from 15 October 2025 to 15 January 2027. None of its dates is on a weekend.
    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 15);
    private static final LocalDate START = LocalDate.of(2025, 10, 15);
    private static final LocalDate MATURITY = LocalDate.of(2027, 1, 15);
    private static final TermRateObservation TERM = new TermRateObservation(0, Calendars.WEEKENDS_ONLY,
            FixingTime.IN_ADVANCE);
    private static final double SHIFT = Bumps.DEFAULT.getParallelShift();
    private static final ConstantFactorPath<Double> VOLATILITY = new ConstantFactorPath<>(0.1);
    private static final Measure<?>[] CURVE_BUMPS = {Measures.EFFECTIVE_DURATION, Measures.EFFECTIVE_CONVEXITY,
        Measures.EFFECTIVE_DV01, Measures.KEY_RATE_DV01};

    private static ZeroRateCurve curve() {
        return Floaters.curve(SETTLE, 0.03, 0.06);
    }

    private static Bond note(final RateObservation observation) {
        return note(new FloatingCouponTerms(IndexedRate.of(INDEX, 0.0), ACT_360, observation));
    }

    private static Bond note(final FloatingCouponTerms coupon) {
        return Floaters.note(Floaters.leg(START, MATURITY, coupon, Calendars.WEEKENDS_ONLY));
    }

    private static Bond callable(final FloatingCouponTerms coupon) {
        return note(coupon).toBuilder().addOption(new EmbeddedFullCallOption(100.0, new BermudanOptionStyle(
                List.of(LocalDate.of(2026, 4, 15), LocalDate.of(2026, 7, 15), LocalDate.of(2026, 10, 15)), 0),
                false)).build();
    }

    private static ForwardRatePath term(final DoubleDateSeries fixings, final ZeroRateCurve curve) {
        return new ForwardRatePath(INDEX, curve, Period.ofMonths(3), ACT_360, fixings);
    }

    private static Scenario scenario(final RatePath path) {
        return Floaters.scenario(path).overrideFactor(MARKET.getDiscountCurveSymbol(), curve())
                .overrideFactor(MARKET.getVolatilitySymbol(), VOLATILITY);
    }

    private static Quote spread(final double spread) {
        return new OASQuote(spread, MARKET.getDiscountCurveSymbol(), MARKET.getVolatilitySymbol(), SETTLE, SETTLE,
                MARKET);
    }

    private static Analysis analyze(final Scenario scenario, final ValuationModel model, final Bond bond,
            final Quote quote, final Measure<?>... measures) {
        return TestEngines.analyze(PricingContext.builder(scenario).setModel(model)
                .setOptionConvention(OptionConventions.ALL_OPTIMAL).build(), bond, quote, measures);
    }

    private static MeasureErrorKind failure(final Analysis analysis, final Measure<?> measure) {
        return ((MeasureResult.Failure<?>) analysis.result(measure)).kind();
    }

    // The values

    @Test
    @DisplayName("With the next coupon fixed, the effective duration is the time to its payment")
    void nextCouponFixed() {
        // The value is (1 + c·τ)·P(T₁)·100, and T₁ is 90 days.
        final Scenario scenario = scenario(term(Floaters.percents("2025-10-15 4, 2026-01-15 5"), curve()));
        for (final ValuationModel model : List.of(DiscountingModel.INSTANCE, LatticeModel.bdt(),
                LatticeModel.bdt(LatticeModel.Scope.ALL))) {
            final Analysis analysis = analyze(scenario, model, note(TERM), spread(0.0), Measures.EFFECTIVE_DURATION,
                    Measures.EFFECTIVE_DV01, Measures.KEY_RATE_DV01, Measures.PRESENT_VALUE);
            final double value = 100.0 * (1.0 + 0.05 * 90.0 / 360.0)
                    * curve().discountFactor(SETTLE, LocalDate.of(2026, 4, 15));

            assertThat(analysis.get(Measures.PRESENT_VALUE)).isCloseTo(value, within(1e-9));
            assertThat(analysis.get(Measures.EFFECTIVE_DURATION)).as(model.getName())
                    .isCloseTo(90.0 / 365.0, within(1e-6));
            assertThat(analysis.get(Measures.EFFECTIVE_DV01)).isCloseTo(value * 90.0 / 365.0 * 1e-4, within(1e-9));
            // The key rates' shifts add up to a parallel one, and so do their first-order effects.
            assertThat(analysis.get(Measures.KEY_RATE_DV01).sum())
                    .isCloseTo(analysis.get(Measures.EFFECTIVE_DV01), within(1e-7));
        }
    }

    @Test
    @DisplayName("With no coupon fixed, a note is at par on every curve, and its effective duration is 0")
    void nothingFixed() {
        final DoubleDateSeries past = Floaters.percents("2025-10-15 4");
        final DoubleDateSeries overnights = weekdays(START, SETTLE.minusDays(1));
        final ForwardRatePath overnight = ForwardRatePath.overnight(INDEX, curve(), DayCounts.ACTUAL_360, overnights,
                Calendars.WEEKENDS_ONLY, SETTLE);

        for (final ValuationModel model : List.of(DiscountingModel.INSTANCE, LatticeModel.bdt())) {
            assertAtPar(analyze(scenario(term(past, curve())), model, note(TERM), spread(0.0),
                    Measures.EFFECTIVE_DURATION, Measures.PRESENT_VALUE));
            assertAtPar(analyze(scenario(overnight), model, note(Floaters.COMPOUNDED), spread(0.0),
                    Measures.EFFECTIVE_DURATION, Measures.PRESENT_VALUE));
        }
    }

    private static void assertAtPar(final Analysis analysis) {
        assertThat(analysis.get(Measures.PRESENT_VALUE)).isCloseTo(100.0, within(1e-9));
        assertThat(analysis.get(Measures.EFFECTIVE_DURATION)).isCloseTo(0.0, within(1e-9));
    }

    @Test
    @DisplayName("A callable floater's bump on a held lattice is that of two lattices built on the shifted curves")
    void callableOnHeldLattice() {
        final FloatingCouponTerms coupon = new FloatingCouponTerms(IndexedRate.of(INDEX, 0.004), ACT_360, TERM);
        final Bond bond = callable(coupon);
        final Analysis bumped = analyze(held(bond, curve()), LatticeModel.bdt(), bond, spread(0.002),
                Measures.EFFECTIVE_DURATION, Measures.PRESENT_VALUE, Measures.EFFECTIVE_CONVEXITY);
        final double middle = bumped.get(Measures.PRESENT_VALUE);
        final double up = value(bond, curve().shifted(CurveShift.parallel(SHIFT)));
        final double down = value(bond, curve().shifted(CurveShift.parallel(-SHIFT)));

        assertThat(bumped.get(Measures.EFFECTIVE_DURATION)).isCloseTo((down - up) / (2.0 * middle * SHIFT),
                within(1e-10));
        assertThat(bumped.get(Measures.EFFECTIVE_CONVEXITY)).isCloseTo((down + up - 2.0 * middle)
                / (middle * SHIFT * SHIFT), within(1e-6));
        // The option is worth something, or the test would show nothing of the lattice.
        assertThat(middle).isLessThan(analyze(held(bond, curve()), LatticeModel.bdt(LatticeModel.Scope.ALL),
                note(coupon), spread(0.002), Measures.PRESENT_VALUE).get(Measures.PRESENT_VALUE) - 1e-3);
        assertThat(bumped.getNotes(Measures.PRESENT_VALUE)).contains(MeasureNote.PROJECTED_COUPONS);
    }

    private static double value(final Bond bond, final ZeroRateCurve curve) {
        return analyze(held(bond, curve), LatticeModel.bdt(), bond, spread(0.002), Measures.PRESENT_VALUE)
                .get(Measures.PRESENT_VALUE);
    }

    /// A lattice and a projection, both on one curve, and no curve of the scenario's own.
    private static Scenario held(final Bond bond, final ZeroRateCurve curve) {
        final Scenario projected = Floaters.scenario(term(Floaters.percents("2025-10-15 4, 2026-01-15 5"), curve));
        final PricingTerms terms = bond.getPricingTerms();
        return projected.overrideFactor(MARKET.getDiscountLatticeSymbol(), new RateLattice(
                CashflowOASCalculations.latticeDates(terms.getCashflows(), SETTLE, SETTLE, terms.getOptions(),
                        OptionConventions.ALL_OPTIMAL, projected), curve, VOLATILITY));
    }

    // Fixings

    @Test
    @DisplayName("Yesterday's fixing left out is MISSING_DATA, unshifted and under a bump, and today's is projected")
    void missingFixings() {
        final LocalDate settle = SETTLE.plusDays(1);
        final Bond bond = note(Floaters.COMPOUNDED);
        final Quote quote = new OASQuote(0.0, MARKET.getDiscountCurveSymbol(), MARKET.getVolatilitySymbol(), SETTLE,
                settle, MARKET);
        final Measure<?>[] measures = {Measures.PRESENT_VALUE, Measures.EFFECTIVE_DURATION, Measures.KEY_RATE_DV01};
        final Scenario yesterday = scenario(ForwardRatePath.overnight(INDEX, curve(), DayCounts.ACTUAL_360,
                weekdays(LocalDate.of(2025, 10, 15), LocalDate.of(2026, 1, 13)), Calendars.WEEKENDS_ONLY, SETTLE));
        final Scenario today = scenario(ForwardRatePath.overnight(INDEX, curve(), DayCounts.ACTUAL_360,
                weekdays(LocalDate.of(2025, 10, 15), LocalDate.of(2026, 1, 14)), Calendars.WEEKENDS_ONLY, SETTLE));

        // The coupon that ended on the 15th is paid, so the note from the 14th is what reads the 14th's rate.
        final Bond reads = Floaters.note(Floaters.leg(LocalDate.of(2026, 1, 14), LocalDate.of(2027, 1, 14),
                new FloatingCouponTerms(IndexedRate.of(INDEX, 0.0), ACT_360, Floaters.COMPOUNDED),
                Calendars.WEEKENDS_ONLY));
        for (final Measure<?> measure : measures) {
            final Analysis analysis = analyze(yesterday, DiscountingModel.INSTANCE, reads, quote, measures);
            assertThat(failure(analysis, measure)).as(measure.getName()).isEqualTo(MeasureErrorKind.MISSING_DATA);
            assertThat(((MeasureResult.Failure<?>) analysis.result(measure)).message())
                    .contains("INDEX", "2026-01-14");
            assertThat(analyze(today, DiscountingModel.INSTANCE, reads, quote, measures).result(measure).isValue())
                    .isTrue();
        }
        assertThat(analyze(yesterday, DiscountingModel.INSTANCE, bond, quote, Measures.EFFECTIVE_DURATION)
                .result(Measures.EFFECTIVE_DURATION).isValue()).isTrue();
        final Analysis none = analyze(scenario(Floaters.fixings(Floaters.percents("2020-01-01 1"))),
                DiscountingModel.INSTANCE, note(TERM), spread(0.0), measures);
        assertThat(failure(none, Measures.EFFECTIVE_DURATION)).isEqualTo(MeasureErrorKind.MISSING_DATA);
    }

    private static DoubleDateSeries weekdays(final LocalDate from, final LocalDate to) {
        final DoubleDateSeries.Builder fixings = DoubleDateSeries.builder();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            if (Calendars.WEEKENDS_ONLY.isBusinessDay(day)) {
                fixings.add(day, 0.04);
            }
        }
        return fixings.build();
    }

    // What does not move

    @Test
    @DisplayName("A path that does not move with the curve, or a model that cannot move one, is NOT_APPLICABLE")
    void notApplicable() {
        final Analysis constant = analyze(scenario(new ConstantRatePath(0.04, ACT_360, 0.25)),
                DiscountingModel.INSTANCE, note(TERM), spread(0.0), CURVE_BUMPS);
        final Analysis model = analyze(scenario(term(Floaters.percents("2025-10-15 4"), curve())), new OtherModel(),
                note(TERM), spread(0.0), CURVE_BUMPS);
        final Analysis absent = analyze(Scenario.of(MARKET.getDiscountCurveSymbol(), curve()),
                DiscountingModel.INSTANCE, note(TERM), spread(0.0), CURVE_BUMPS);

        for (final Measure<?> measure : CURVE_BUMPS) {
            assertThat(failure(constant, measure)).as(measure.getName()).isEqualTo(MeasureErrorKind.NOT_APPLICABLE);
            assertThat(((MeasureResult.Failure<?>) constant.result(measure)).message()).contains("INDEX");
            assertThat(failure(model, measure)).as(measure.getName()).isEqualTo(MeasureErrorKind.NOT_APPLICABLE);
            assertThat(failure(absent, measure)).as(measure.getName()).isEqualTo(MeasureErrorKind.MISSING_DATA);
        }
    }

    @Test
    @DisplayName("A bond whose floating coupons are past is bumped as a fixed bond, with no index or an unmoving one")
    void floatingCouponsPast() {
        final Bond fixed = Bond.builder().setMarket(MARKET).setLeg(Floaters.floatingThenFixed(START, SETTLE, MATURITY,
                0.05)).setYieldBasis(ACT_360).build();
        final Scenario none = Scenario.of(MARKET.getDiscountCurveSymbol(), curve());
        // 5% on 30/360, four quarters of 1.25.
        double value = 0.0;
        double first = 0.0;
        for (int quarter = 1; quarter <= 4; quarter++) {
            final LocalDate date = SETTLE.plusMonths(3L * quarter);
            final double present = (quarter == 4 ? 101.25 : 1.25) * curve().discountFactor(SETTLE, date);
            value += present;
            first += present * ChronoUnit.DAYS.between(SETTLE, date) / 365.0;
        }

        for (final Scenario scenario : List.of(none, none.overrideFactor(INDEX,
                new ConstantRatePath(0.04, ACT_360, 0.25)))) {
            for (final ValuationModel model : List.of(DiscountingModel.INSTANCE, new OtherModel())) {
                final Analysis analysis = analyze(scenario, model, fixed, spread(0.0), CURVE_BUMPS);
                assertThat(analysis.get(Measures.EFFECTIVE_DURATION)).isCloseTo(first / value, within(1e-5));
                assertThat(analysis.get(Measures.KEY_RATE_DV01).sum()).isCloseTo(first * 1e-4, within(1e-6));
            }
        }
    }

    /// A model of a caller's own, written before cash flows could move with the curve.
    private static final class OtherModel implements ValuationModel {

        @Override
        public String getName() {
            return "other";
        }

        @Override
        public SpreadKind getSpreadKind() {
            return DiscountingModel.INSTANCE.getSpreadKind();
        }

        @Override
        public boolean valuesRateDependentOptions() {
            return false;
        }

        @Override
        public boolean hasVolatility() {
            return false;
        }

        @Override
        public ModelValuation prepare(final ValuationRequest request) {
            return DiscountingModel.INSTANCE.prepare(request);
        }
    }

    // The notes

    @Test
    @DisplayName("A value that took a floor says so, but for a price that is the quote itself")
    void intrinsicLimits() {
        final Bond floored = note(new FloatingCouponTerms(IndexedRate.of(INDEX, 0.0).withLimits(Optional.empty(),
                Optional.of(0.0), LimitLevel.COUPON), ACT_360, TERM));
        final Scenario scenario = scenario(term(Floaters.percents("2025-10-15 4"), curve()));
        final Measure<?>[] measures = {Measures.PRICE, Measures.PRESENT_VALUE, Measures.YIELD, Measures.Z_SPREAD,
            Measures.OAS, Measures.DISCOUNT_MARGIN, Measures.PRICE_TO_WORST};
        final Analysis fromPrice = analyze(scenario, DiscountingModel.INSTANCE, floored, new PriceQuote(99.0, SETTLE,
                SETTLE, MARKET), measures);
        final Analysis fromSpread = analyze(scenario, DiscountingModel.INSTANCE, floored, new ZSpreadQuote(0.001,
                MARKET.getDiscountCurveSymbol(), SETTLE, SETTLE, MARKET), measures);
        final Analysis free = analyze(scenario, DiscountingModel.INSTANCE, note(TERM), spread(0.001), measures);

        final List<Measure<?>> ofThePrice = new ArrayList<>(List.of(Measures.PRICE, Measures.PRESENT_VALUE,
                Measures.PRICE_TO_WORST));
        for (final Measure<?> measure : measures) {
            assertThat(fromPrice.getNotes(measure).contains(MeasureNote.INTRINSIC_LIMITS)).as(measure.getName())
                    .isEqualTo(!ofThePrice.contains(measure));
            assertThat(fromSpread.getNotes(measure)).as(measure.getName()).contains(MeasureNote.INTRINSIC_LIMITS);
            assertThat(free.getNotes(measure)).as(measure.getName()).doesNotContain(MeasureNote.INTRINSIC_LIMITS,
                    MeasureNote.PROJECTED_COUPONS);
        }
    }

    @Test
    @DisplayName("A callable floater's spread and value on a lattice say that the coupons are projected outside it")
    void projectedCoupons() {
        final Bond bond = callable(new FloatingCouponTerms(IndexedRate.of(INDEX, 0.004), ACT_360, TERM));
        final Scenario scenario = scenario(term(Floaters.percents("2025-10-15 4"), curve()));
        final Analysis fromPrice = analyze(scenario, LatticeModel.bdt(), bond, new PriceQuote(100.0, SETTLE, SETTLE,
                MARKET), Measures.OAS, Measures.PRICE, Measures.Z_SPREAD);

        assertThat(fromPrice.getNotes(Measures.OAS)).contains(MeasureNote.PROJECTED_COUPONS);
        assertThat(fromPrice.getNotes(Measures.PRICE)).doesNotContain(MeasureNote.PROJECTED_COUPONS);
        assertThat(fromPrice.getNotes(Measures.Z_SPREAD)).doesNotContain(MeasureNote.PROJECTED_COUPONS);
        final Measure<?>[] solved = {Measures.OAS, Measures.PRICE, Measures.PRESENT_VALUE, Measures.YIELD,
            Measures.DISCOUNT_MARGIN, Measures.Z_SPREAD};
        final Analysis fromSpread = analyze(scenario, LatticeModel.bdt(), bond, spread(0.002), solved);
        for (final Measure<?> measure : solved) {
            assertThat(fromSpread.getNotes(measure)).as(measure.getName()).contains(MeasureNote.PROJECTED_COUPONS);
        }
    }
}
