/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.guide.RangeAccrualTerms;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.instrument.Instrument;
import com.soliscode.quant.instrument.Swap;
import com.soliscode.quant.instrument.Swaps;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.quote.OASQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.ForwardRatePath;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.option.EmbeddedDeliveryOption;
import com.soliscode.quant.option.EmbeddedSinkingOption;
import com.soliscode.quant.option.ExerciseStrategy;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.terms.CouponSegment;
import com.soliscode.quant.terms.DeflationFloor;
import com.soliscode.quant.terms.EqualInstalments;
import com.soliscode.quant.terms.FixedCouponTerms;
import com.soliscode.quant.terms.FixingTime;
import com.soliscode.quant.terms.Floaters;
import com.soliscode.quant.terms.FloatingCouponTerms;
import com.soliscode.quant.terms.IndexedRate;
import com.soliscode.quant.terms.Leg;
import com.soliscode.quant.terms.Linkers;
import com.soliscode.quant.terms.Maturity;
import com.soliscode.quant.terms.NominalSwitch;
import com.soliscode.quant.terms.Quotations;
import com.soliscode.quant.terms.RateStep;
import com.soliscode.quant.terms.Repayment;
import com.soliscode.quant.terms.Side;
import com.soliscode.quant.terms.SinkingFund;
import com.soliscode.quant.terms.TermRateObservation;
import com.soliscode.quant.time.calendar.catalog.Calendars;

import static org.junit.jupiter.api.Assertions.assertTrue;

/// Goal 1's sweep (F-001 requirements R-29, design sections 9, 18 and 22.7): a bullet and a callable under
/// `DiscountingModel`, `LatticeModel.bdt()` and `bdt(Scope.ALL)`, from a price and from an OAS, with every measure of
/// [Measures], the constants and the forms on a basis of their own and to worst. Each cell is section 9's: a value, or
/// `NOT_APPLICABLE` where the table says so. Any other error, or an exception, fails the sweep, naming the cell.
/// F-002 adds its instruments to it, every one of its requirements R-51, and the user guide's range accrual note, which
/// the library does not have.
@DisplayName("Goal 1's sweep: every measure, every model, each instrument")
class GoalOneSweepTest {

    private static final LocalDate TRADE = LocalDate.of(2026, 1, 15);
    private static final InterestRateBasis ANNUAL = InterestRateBases.DEFAULT;
    /// The index of the basis swap's semiannual leg, with a projection of its own.
    private static final Symbol<RatePath> SIX_MONTHS = Symbol.of("T-0100 Six months", RatePath.class);

    /// Section 9's measures that hold the OAS, the bump measures and vega: not applicable under a model that
    /// cannot value a rate-dependent option, for a bond that has one.
    private static final Set<Measure<?>> NEEDS_THE_LATTICE = Set.of(Measures.OAS, Measures.OAS_DURATION,
            Measures.OAS_CONVEXITY, Measures.EFFECTIVE_DURATION, Measures.EFFECTIVE_CONVEXITY, Measures.EFFECTIVE_DV01,
            Measures.KEY_RATE_DV01, Measures.VEGA);

    /// F-002 section 8's measures that a perpetual has only where an option redeems it, and vega, which no model that
    /// values a perpetual has.
    private static final Set<Measure<?>> NEEDS_A_REDEMPTION = Set.of(Measures.REDEMPTION_DATE,
            Measures.REDEMPTION_PRICE, Measures.WORST_DATE, Measures.WORST_PRICE, Measures.Z_SPREAD_REDEMPTION_DATE,
            Measures.AVERAGE_LIFE, Measures.MAXIMUM_LIFE, Measures.VEGA, Measures.redemptionDate(ANNUAL),
            Measures.redemptionPrice(ANNUAL), Measures.worstDate(ANNUAL), Measures.worstPrice(ANNUAL));

    /// F-002 section 8's measures of a swap, but for vega.
    private static final Set<Measure<?>> OF_A_SWAP = Set.of(Measures.PRICE, Measures.PRESENT_VALUE, Measures.ACCRUED,
            Measures.PAR_RATE, Measures.EFFECTIVE_DURATION, Measures.EFFECTIVE_CONVEXITY, Measures.EFFECTIVE_DV01,
            Measures.KEY_RATE_DV01);

    /// Every measure of [Measures]: its constants, and each family on an annual basis of its own and to worst.
    static List<Measure<?>> everyMeasure() {
        return List.of(Measures.PRICE, Measures.PRICE_TO_WORST, Measures.PRESENT_VALUE, Measures.ACCRUED,
                Measures.YIELD, Measures.REDEMPTION_DATE, Measures.REDEMPTION_PRICE, Measures.YIELD_TO_WORST,
                Measures.WORST_DATE,
                Measures.WORST_PRICE, Measures.DISCOUNT_MARGIN,
                Measures.Z_SPREAD, Measures.Z_SPREAD_REDEMPTION_DATE, Measures.OAS,
                Measures.MODIFIED_DURATION, Measures.MODIFIED_CONVEXITY, Measures.DV01, Measures.Z_SPREAD_DURATION,
                Measures.Z_SPREAD_CONVEXITY, Measures.OAS_DURATION, Measures.OAS_CONVEXITY,
                Measures.EFFECTIVE_DURATION, Measures.EFFECTIVE_CONVEXITY, Measures.EFFECTIVE_DV01,
                Measures.KEY_RATE_DV01, Measures.VEGA, Measures.AVERAGE_LIFE, Measures.MAXIMUM_LIFE,
                Measures.PAR_RATE,
                Measures.yield(ANNUAL), Measures.yieldToWorst(ANNUAL), Measures.redemptionDate(ANNUAL),
                Measures.redemptionPrice(ANNUAL), Measures.worstDate(ANNUAL), Measures.worstPrice(ANNUAL),
                Measures.modifiedDuration(ANNUAL), Measures.modifiedConvexity(ANNUAL), Measures.dv01(ANNUAL),
                Measures.modifiedDuration(YieldKind.TO_WORST, null), Measures.modifiedConvexity(YieldKind.TO_WORST,
                        null), Measures.dv01(YieldKind.TO_WORST, null),
                Measures.modifiedDuration(YieldKind.TO_WORST, ANNUAL), Measures.modifiedConvexity(YieldKind.TO_WORST,
                        ANNUAL), Measures.dv01(YieldKind.TO_WORST, ANNUAL));
    }

    /// A 5% semiannual bullet of seven years in the default market.
    private static Bond bullet() {
        return Bond.builder()
                .setFirstSettleDate(LocalDate.of(2025, 1, 15))
                .setMaturityDate(LocalDate.of(2032, 1, 15))
                .setAnnualRate(0.05)
                .build();
    }

    /// A semiannual bond whose coupon steps up from 4% to 6%.
    private static Bond stepped() {
        final Leg leg = bullet().getTerms().leg();
        final CouponSegment segment = leg.coupons().getFirst();
        final FixedCouponTerms coupon = FixedCouponTerms.builder().setRates(List.of(RateStep.always(0.04),
                new RateStep(LocalDate.of(2028, 1, 15), 0.06))).setBasis(segment.coupon().rateBasis().orElseThrow())
                .build();
        return Bond.builder().setLeg(leg.toBuilder().setMaturityDate(LocalDate.of(2032, 7, 15)).setCoupons(List.of(
                new CouponSegment(segment.startDate(), coupon, segment.schedule()))).build()).build();
    }

    /// A zero-coupon bond.
    private static Bond zero() {
        return Bond.builder().setFirstSettleDate(LocalDate.of(2025, 1, 15))
                .setMaturityDate(LocalDate.of(2029, 1, 15)).setOfferingYield(0.04).build();
    }

    /// A bond that pays all its interest at maturity.
    private static Bond interestAtMaturity() {
        return Bond.builder().setFirstSettleDate(LocalDate.of(2025, 1, 15))
                .setMaturityDate(LocalDate.of(2027, 7, 15)).setInterestAtMaturity(0.05).setOfferingYield(0.05)
                .build();
    }

    /// Two years of 5%, then two that float (F-002 requirements R-10), quoted on its cash flows as projected.
    private static Bond fixedToFloat() {
        final Leg floating = floater().getTerms().leg();
        final CouponSegment segment = floating.coupons().getFirst();
        final LocalDate change = LocalDate.of(2028, 1, 15);
        return Bond.builder().setLeg(floating.toBuilder().setMaturityDate(LocalDate.of(2030, 1, 15))
                .setCoupons(List.of(new CouponSegment(floating.startDate(), FixedCouponTerms.builder().setRate(0.05)
                        .setBasis(Floaters.ACT_360).build(), segment.schedule()),
                        new CouponSegment(change, segment.coupon(), segment.schedule()))).build()).build();
    }

    /// The user guide's range accrual note, on an index that is projected (F-002 design section 15).
    private static Bond rangeAccrual() {
        return Bond.builder().setLeg(Floaters.leg(TRADE, LocalDate.of(2028, 7, 15), new RangeAccrualTerms(
                Floaters.INDEX, 0.06, 0.03, 0.04, Floaters.ACT_360), Calendars.WEEKENDS_ONLY)).build();
    }

    /// A quarterly floater of the US Treasury market, whose maturity is a Saturday, quoted on its discount margin and
    /// projected on a curve (F-002 section 8.1).
    private static Bond floater() {
        return Floaters.note(Floaters.leg(LocalDate.of(2026, 1, 15), LocalDate.of(2028, 1, 15),
                new FloatingCouponTerms(IndexedRate.of(Floaters.INDEX, 0.01), Floaters.ACT_360,
                        new TermRateObservation(0, Calendars.WEEKENDS_ONLY, FixingTime.IN_ADVANCE)),
                Calendars.WEEKENDS_ONLY));
    }

    /// A semiannual bond repaid in equal instalments, quoted on the notional outstanding (F-002 section 7).
    private static Bond amortizing() {
        return bullet().toBuilder().setMaturityDate(LocalDate.of(2033, 1, 15))
                .setPrincipal(new EqualInstalments(LocalDate.of(2027, 1, 15))).setQuotation(Quotations.OUTSTANDING)
                .build();
    }

    /// A 5% semiannual perpetual that is not called (F-002 section 6).
    private static Bond perpetual() {
        final Leg leg = bullet().getTerms().leg();
        return Bond.builder().setLeg(leg.toBuilder().setMaturity(Maturity.perpetual()).build()).build();
    }

    /// An index-linked bond with a floor under its principal, quoted at a real price (F-002 section 5).
    private static Bond linker() {
        return bullet().toBuilder().setMaturityDate(LocalDate.of(2031, 1, 15)).setIndexation(Linkers.flat()
                .toBuilder().setFloor(DeflationFloor.PRINCIPAL).build())
                .setQuotation(Quotations.real(NominalSwitch.NONE)).build();
    }

    /// A sinking fund with the issuer's two rights, under a convention that takes both.
    private static Bond sinking() {
        final LocalDate first = LocalDate.of(2028, 1, 15);
        final LocalDate second = LocalDate.of(2030, 1, 15);
        final Bond bond = bullet();
        return bond.toBuilder().setMarket(new BondMarket.Builder(bond.getMarket()).setDefaultOptionConvention(
                        OptionConvention.builder().setDefaultStrategy(ExerciseStrategy.OPTIMAL)
                                .setStrategy(EmbeddedSinkingOption.class, ExerciseStrategy.OPTIMAL_PROPORTIONAL)
                                .build()).build())
                .setMaturityDate(LocalDate.of(2034, 1, 15)).setQuotation(Quotations.OUTSTANDING)
                .setPrincipal(new SinkingFund(List.of(new Repayment(first, 20.0, 100.0),
                        new Repayment(second, 20.0, 100.0))))
                .addOption(new EmbeddedDeliveryOption(List.of(first, second)))
                .addOption(new EmbeddedSinkingOption(List.of(second), List.of(0.25), List.of(100.0))).build();
    }

    /// Two years of a fixed 4% paid against an index each quarter (F-002 section 8.2).
    private static Swap swap() {
        return Swaps.swap(
                Swaps.leg(Side.PAY, TRADE, TRADE.plusYears(2), Swaps.fixed(0.04), Swaps.every(Period.ofYears(1))),
                Swaps.leg(Side.RECEIVE, TRADE, TRADE.plusYears(2), Swaps.floating(Floaters.INDEX, 0.0),
                        Swaps.every(Period.ofMonths(3))));
    }

    /// Two years of a three-month index each quarter for a six-month one each half year and a spread.
    private static Swap basisSwap() {
        return Swaps.swap(
                Swaps.leg(Side.PAY, TRADE, TRADE.plusYears(2), Swaps.floating(SIX_MONTHS, 0.001),
                        Swaps.every(Period.ofMonths(6))),
                Swaps.leg(Side.RECEIVE, TRADE, TRADE.plusYears(2), Swaps.floating(Floaters.INDEX, 0.0),
                        Swaps.every(Period.ofMonths(3))));
    }

    /// F-002 section 8's column of a swap: no yield, spread or life.
    private static boolean notApplicableToSwap(final ValuationModel model, final Measure<?> measure) {
        return measure.equals(Measures.VEGA) ? !model.hasVolatility() : !OF_A_SWAP.contains(measure);
    }

    /// F-002 section 8's column of a perpetual that is not called: no redemption and no life, no vega, and nothing of a
    /// model on its lattice.
    private static boolean notApplicableToPerpetual(final ValuationModel model, final Quote quote,
            final Measure<?> measure) {
        final boolean onLattice = model instanceof LatticeModel lattice
                && lattice.getScope() == LatticeModel.Scope.ALL;
        return onLattice && (quote instanceof OASQuote || NEEDS_THE_LATTICE.contains(measure))
                || NEEDS_A_REDEMPTION.contains(measure);
    }

    /// Section 9's cell: whether the measure is `NOT_APPLICABLE` for the bond, the model and the quote.
    private static boolean notApplicable(final Bond bond, final ValuationModel model, final Quote quote,
            final Measure<?> measure) {
        if (measure.equals(Measures.PAR_RATE)) {
            return true;
        }
        if (bond.isPerpetual() && notApplicableToPerpetual(model, quote, measure)) {
            return true;
        }
        final boolean rateDependent = bond.hasRateDependentOptions(bond.getOptionConvention());
        final boolean floats = bond.getTerms().quotation().equals(Quotations.discountMargin());
        if (measure.equals(Measures.VEGA) && !model.hasVolatility()) {
            return true;
        }
        if (measure.equals(Measures.DISCOUNT_MARGIN) && !floats) {
            return true;
        }
        if (rateDependent && !model.valuesRateDependentOptions()) {
            return quote instanceof OASQuote || NEEDS_THE_LATTICE.contains(measure);
        }
        return false;
    }

    /// Whether section 9's table says that a measure has no value under a model from a quote.
    private interface Table {
        boolean notApplicable(ValuationModel model, Quote quote, Measure<?> measure);
    }

    @Test
    @DisplayName("each cell of section 9's table is a value, or NOT_APPLICABLE where the table says so")
    void sweep() {
        final List<String> wrong = new ArrayList<>();
        int cells = 0;
        for (final Bond bond : List.of(bullet(), stepped(), zero(), interestAtMaturity(),
                AnalyzeAgainstBondTest.callable(), floater(), fixedToFloat(), amortizing(), sinking(), perpetual(),
                linker(), rangeAccrual())) {
            cells += sweep(bond, bond.isPerpetual() ? "perpetual" : bond.getMaturityDate().toString(), 0.01,
                    (model, quote, measure) -> notApplicable(bond, model, quote, measure), wrong);
        }
        // No spread but 0 values a swap.
        cells += sweep(swap(), "swap", 0.0, (model, quote, measure) -> notApplicableToSwap(model, measure), wrong);
        cells += sweep(basisSwap(), "basis swap", 0.0,
                (model, quote, measure) -> notApplicableToSwap(model, measure), wrong);
        final int total = cells;
        assertTrue(wrong.isEmpty(), () -> wrong.size() + " of " + total + " cells are wrong:\n  "
                + String.join("\n  ", wrong));
    }

    /// Sweeps one instrument, adding the cells that are wrong, and returns how many there are.
    private static int sweep(final Instrument<?> instrument, final String name, final double oas, final Table table,
            final List<String> wrong) {
        final Market market = instrument.getMarket();
        final Scenario scenario = AnalyzeAgainstBondTest.scenario(market, 0.04)
                .overrideFactor(market.getVolatilitySymbol(), new ConstantFactorPath<>(0.1))
                .overrideFactor(Floaters.INDEX, new ForwardRatePath(Floaters.INDEX, Floaters.curve(TRADE, 0.03,
                        0.05), Period.ofMonths(3), Floaters.ACT_360, Floaters.percents("2026-01-15 4")))
                .overrideFactor(SIX_MONTHS, new ForwardRatePath(SIX_MONTHS, Floaters.curve(TRADE, 0.035, 0.055),
                        Period.ofMonths(6), Floaters.ACT_360, Floaters.percents("2026-01-15 4.1")))
                .overrideFactor(Linkers.INDEX, Linkers.constant(112.0));
        int cells = 0;
        for (final ValuationModel model : List.of(DiscountingModel.INSTANCE, LatticeModel.bdt(),
                LatticeModel.bdt(LatticeModel.Scope.ALL))) {
            final PricingEngine engine = PricingEngine.of(PricingContext.builder(scenario).setModel(model).build());
            for (final Quote quote : List.of(Quote.ofPrice(101.0, TRADE, market),
                    Quote.ofOAS(oas, TRADE, market))) {
                final String where = name + ", " + model.getName() + ", " + quote.getClass().getSimpleName();
                final Analysis analysis;
                try {
                    analysis = engine.analyze(instrument, quote, new LinkedHashSet<>(everyMeasure()));
                } catch (final RuntimeException e) {
                    wrong.add(where + ": analyze threw " + e);
                    continue;
                }
                for (final Measure<?> measure : everyMeasure()) {
                    cells++;
                    final MeasureResult<?> result = analysis.result(measure);
                    final boolean expectNotApplicable = table.notApplicable(model, quote, measure);
                    final boolean ok = expectNotApplicable
                            ? result instanceof MeasureResult.Failure<?> f
                                    && f.kind() == MeasureErrorKind.NOT_APPLICABLE
                            : result.isValue();
                    if (!ok) {
                        wrong.add(where + ", " + measure.getName() + ": expected "
                                + (expectNotApplicable ? "NOT_APPLICABLE" : "a value") + ", got " + result);
                    }
                }
            }
        }
        return cells;
    }
}
