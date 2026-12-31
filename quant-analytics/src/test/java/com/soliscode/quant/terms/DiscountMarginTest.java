/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.model.ConstantRatePath;
import com.soliscode.quant.model.ForwardRatePath;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.option.BermudanOptionStyle;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.DiscountingModel;
import com.soliscode.quant.pricing.MeasureErrorKind;
import com.soliscode.quant.pricing.MeasureResult;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PreparedInstrument;
import com.soliscode.quant.pricing.PricingContext;
import com.soliscode.quant.pricing.PricingEngine;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static com.soliscode.quant.terms.Floaters.ACT_360;
import static com.soliscode.quant.terms.Floaters.INDEX;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/// The discount margin (F-002 requirements R-33): the Treasury's examples of 31 CFR 356 Appendix B, section IV, its
/// published accruals, and what the margin holds and refuses.
@DisplayName("Quotations.discountMargin()")
class DiscountMarginTest {

    /// The regulation prints six decimals.
    private static final double PRINTED = 5e-7;
    private static final LocalDate ISSUE = LocalDate.of(2012, 7, 31);
    private static final LocalDate REOPENED = LocalDate.of(2012, 8, 31);

    /// The auctions of example C's table 1, each from the day after it, the 30 July one before the issue included.
    private static final String AUCTIONS_2012 = "2012-07-24 0.095022819, 2012-07-31 0.110030595, "
            + "2012-08-07 0.100025284, 2012-08-14 0.110030595, 2012-08-21 0.105028183, 2012-08-28 0.105027876";

    /// The index of the 13-week bills that the Treasury publishes for the note 91282CMJ7 (*FRN Daily Indexes*, Fiscal
    /// Data), each from the day after its auction. An auction with the
    /// same result as the one before it repeats its rate.
    private static final String AUCTIONS_2025 = """
            2025-01-28 4.239960661, 2025-02-04 4.265501048, 2025-02-11 4.270609516,
            2025-02-18 4.270609516, 2025-02-25 4.239960661, 2025-03-04 4.255284501,
            2025-03-11 4.245068477, 2025-03-18 4.250678261, 2025-03-25 4.234852975,
            2025-04-01 4.250176424, 2025-04-08 4.219530700, 2025-04-15 4.270609516,
            2025-04-22 4.270609516, 2025-04-29 4.245068477, 2025-05-06 4.265501048,
            2025-05-13 4.347252216, 2025-05-20 4.331921326, 2025-05-28 4.301263071,
            2025-06-03 4.296153819, 2025-06-10 4.296153819, 2025-06-17 4.285425510,
            2025-06-24 4.239960661, 2025-07-01 4.280826846, 2025-07-08 4.301263071,
            2025-07-15 4.291044698, 2025-07-22 4.285935706, 2025-07-29 4.280826846,
            2025-08-05 4.209316503
            """;

    private static RatePath auctions(final String rates, final LocalDate today) {
        return ForwardRatePath.stepped(INDEX, Floaters.curve(today, 0.001, 0.001), Period.ofDays(91), ACT_360,
                Floaters.percents(rates), 8, today);
    }

    private static PricingEngine engine(final Scenario scenario) {
        return PricingEngine.of(PricingContext.builder(scenario).build());
    }

    private static PreparedInstrument prepare(final Bond note, final Scenario scenario, final LocalDate settle) {
        return engine(scenario).prepare(note, settle.minusDays(1), settle);
    }

    @ParameterizedTest(name = "spread {0}, margin {1}")
    @CsvSource({"0.00120, 0.00120, 100.000000", "-0.00150, -0.00150, 100.111551"})
    @DisplayName("Treasury examples A and B: a new note from its margin, and the margin from its price")
    void newIssue(final double spread, final double margin, final double price) {
        final Scenario scenario = Floaters.scenario(auctions(AUCTIONS_2012, ISSUE));
        final PreparedInstrument note = prepare(Floaters.treasuryNote(spread), scenario, ISSUE);

        assertThat(note.priceFromDiscountMargin(margin)).isCloseTo(price, within(PRINTED));
        // A price to six decimals is good to 5e-7/200 in the margin.
        assertThat(note.discountMarginFromPrice(price)).isCloseTo(margin, within(3e-9));
    }

    @Test
    @DisplayName("Treasury example C: a reopened note, its accrued interest and both its prices")
    void reopening() {
        final Scenario scenario = Floaters.scenario(auctions(AUCTIONS_2012, REOPENED));
        final Bond note = Floaters.treasuryNote(0.00120);
        final double yield = 0.00105027876 + 0.00100;
        final Analysis analysis = engine(scenario).analyze(note, new YieldQuote(yield,
                REOPENED.minusDays(1), REOPENED, Markets.US_TREASURY_BOND_MARKET), Set.of(Measures.PRICE,
                Measures.PRESENT_VALUE, Measures.ACCRUED, Measures.DISCOUNT_MARGIN));

        // The regulation rounds inside its accrued interest, 0.019432992.
        assertThat(analysis.get(Measures.ACCRUED)).isCloseTo(0.019432992, within(5e-9));
        assertThat(analysis.get(Measures.PRESENT_VALUE)).isCloseTo(100.058173, within(PRINTED));
        assertThat(analysis.get(Measures.PRICE)).isCloseTo(100.038740, within(PRINTED));
        assertThat(analysis.get(Measures.DISCOUNT_MARGIN)).isCloseTo(0.00100, within(1e-15));

        final Analysis fromPrice = engine(scenario).analyze(note, new PriceQuote(
                100.038740, REOPENED.minusDays(1), REOPENED, Markets.US_TREASURY_BOND_MARKET),
                Set.of(Measures.DISCOUNT_MARGIN, Measures.YIELD));
        assertThat(fromPrice.get(Measures.DISCOUNT_MARGIN)).isCloseTo(0.00100, within(3e-9));
        assertThat(fromPrice.get(Measures.YIELD)).isCloseTo(yield, within(3e-9));
        final PreparedInstrument prepared = prepare(note, scenario, REOPENED);
        assertThat(prepared.priceFromDiscountMargin(0.00100)).isCloseTo(100.038740, within(PRINTED));
        assertThat(prepared.discountMarginFromPrice(100.038740)).isCloseTo(fromPrice.get(Measures.DISCOUNT_MARGIN),
                within(1e-14));
    }

    @ParameterizedTest(name = "to {0}")
    @CsvSource({"2025-04-30, 1.075713577", "2025-07-31, 1.121592762"})
    @DisplayName("The coupons are the Treasury's published accruals, the auctions in each lockout left out")
    void publishedCoupons(final LocalDate payment, final double published) {
        // 28 April and 28 July were Mondays, with the payments on a Wednesday and a Thursday: both auctions took effect
        // inside the lockout. Each of some ninety days is published to nine decimals.
        final Bond note = Floaters.note(Floaters.leg(LocalDate.of(2025, 1, 31), LocalDate.of(2027, 1, 31),
                Floaters.treasuryCoupon(0.00098), Calendars.US_FEDERAL_RESERVE));
        final Scenario scenario = Floaters.scenario(auctions(AUCTIONS_2025, LocalDate.of(2025, 8, 5)));

        assertThat(note.getTerms().leg().coupons()).hasSize(1);
        assertThat(CashflowGenerator.generate(note.getTerms().leg()).schedule().stream()
                .filter(cashflow -> cashflow.isInterest() && cashflow.getScheduledDate().equals(payment))
                .findFirst().orElseThrow().getCashAmount(scenario, 100.0)).isCloseTo(published, within(5e-8));
    }

    @ParameterizedTest(name = "on {0}")
    @CsvSource({"2025-05-01, 0.012135026", "2025-05-02, 0.024199105"})
    @DisplayName("The payment date still accrues at the rate held, and the day after at the new one")
    void publishedAccrualsAfterPayment(final LocalDate date, final double published) {
        // The settlement of 2 May has a lockout of 30 April and 1 May, which the auction of 28 April comes before, and
        // that of 1 May one of 29 and 30 April, which it does not.
        final Leg leg = Floaters.leg(LocalDate.of(2025, 1, 31), LocalDate.of(2027, 1, 31),
                Floaters.treasuryCoupon(0.00098), Calendars.US_FEDERAL_RESERVE);

        assertThat(CashflowGenerator.generate(leg).accruedInterest(date, Floaters.scenario(auctions(AUCTIONS_2025,
                LocalDate.of(2025, 8, 5))))).isCloseTo(published, within(1e-9));
    }

    @Test
    @DisplayName("A coupon paid late by a holiday is a whole period away, and one paid on a moved date is on that date")
    void periodsEndWhereCouponsAreDiscountedTo() {
        // From Friday 30 January to Friday 31 July 2026, with payments on 30 April and 31 July, and from Saturday
        // 28 February to Saturday 30 May, whose payment is on Monday 1 June.
        final LocalDate start = LocalDate.of(2026, 2, 28);
        final LocalDate end = LocalDate.of(2026, 5, 30);
        final FloatingCouponTerms coupon = new FloatingCouponTerms(IndexedRate.of(INDEX, 0.01), ACT_360,
                new TermRateObservation(2, Calendars.WEEKENDS_ONLY, FixingTime.IN_ADVANCE));
        final Leg leg = TestLegs.leg(start, end, coupon, TestLegs.months(3)
                .setRedemptionAdjustment(DateAdjustments.FOLLOWING).build());
        final Scenario scenario = Floaters.scenario(Floaters.fixings(Floaters.percents("2026-02-26 4")));
        final double paid = 100.0 + 100.0 * 0.05 * 91.0 / 360.0;

        // Scheduled dates: 91 days. Payment dates: 93.
        assertThat(prepare(Floaters.note(leg), scenario, start).priceFromDiscountMargin(0.02))
                .isCloseTo(paid / (1.0 + 0.06 * 91.0 / 360.0), within(1e-11));
        assertThat(prepare(Floaters.note(leg, Markets.DEFAULT_BOND_MARKET), scenario, start)
                .priceFromDiscountMargin(0.02)).isCloseTo(paid / (1.0 + 0.06 * 93.0 / 360.0), within(1e-11));
    }

    @Test
    @DisplayName("A redemption paid after its scheduled date has its risk measures, and a callable its yields")
    void redemptionPaidLate() {
        // 15 January 2028 is a Saturday, paid on Monday 17 January, and both markets discount to the Saturday.
        final LocalDate start = LocalDate.of(2026, 1, 15);
        final LocalDate maturity = LocalDate.of(2028, 1, 15);
        final Leg leg = Floaters.leg(start, maturity, new FloatingCouponTerms(IndexedRate.of(INDEX, 0.0), ACT_360,
                new TermRateObservation(2, Calendars.WEEKENDS_ONLY, FixingTime.IN_ADVANCE)), Calendars.WEEKENDS_ONLY);
        final Scenario scenario = Floaters.scenario(new ConstantRatePath(0.04, ACT_360, 0.25));
        final Bond note = Floaters.note(leg);
        final Analysis analysis = engine(scenario).analyze(note, new PriceQuote(100.0, start, start,
                note.getMarket()), Set.of(Measures.DISCOUNT_MARGIN, Measures.MODIFIED_DURATION,
                Measures.REDEMPTION_DATE, Measures.WORST_DATE));
        final Bond callable = Floaters.note(leg, Markets.US_CORPORATE_BOND_MARKET).toBuilder()
                .addOption(new EmbeddedFullCallOption(100.0, new BermudanOptionStyle(List.of(LocalDate.of(2027, 1, 15)),
                        0), false)).build();

        // At par on a flat index the margin is the spread, and the duration is Σ τ·P: that of a par bond, by its
        // discount factors at 4%.
        double duration = 0.0;
        double factor = 1.0;
        for (LocalDate from = start; from.isBefore(maturity); from = from.plusMonths(3)) {
            final double years = ChronoUnit.DAYS.between(from, from.plusMonths(3)) / 360.0;
            factor /= 1.0 + 0.04 * years;
            duration += years * factor;
        }
        assertThat(analysis.get(Measures.DISCOUNT_MARGIN)).isCloseTo(0.0, within(1e-10));
        assertThat(analysis.get(Measures.MODIFIED_DURATION)).isCloseTo(duration, within(1e-8));
        // The date the redemption is paid, as for a bond on its nominal yield.
        assertThat(analysis.get(Measures.REDEMPTION_DATE)).isEqualTo(LocalDate.of(2028, 1, 17));
        assertThat(engine(scenario).analyze(note.toBuilder().setQuotation(Quotations.NOMINAL).build(),
                new PriceQuote(100.0, start, start, note.getMarket()), Set.of(Measures.REDEMPTION_DATE))
                .get(Measures.REDEMPTION_DATE)).isEqualTo(LocalDate.of(2028, 1, 17));
        assertThat(analysis.result(Measures.WORST_DATE).isValue()).isTrue();
        final PricingEngine optimal = PricingEngine.of(PricingContext.builder(scenario)
                .setOptionConvention(OptionConventions.ALL_OPTIMAL).build());
        assertThat(optimal.prepare(callable, start, start).discountMarginFromPrice(optimal.prepare(callable, start,
                start).priceFromDiscountMargin(0.001))).isCloseTo(0.001, within(1e-10));
        assertThat(optimal.analyze(callable, new PriceQuote(99.0, start, start, callable.getMarket()),
                Set.of(Measures.DISCOUNT_MARGIN)).get(Measures.DISCOUNT_MARGIN)).isPositive();
    }

    @Test
    @DisplayName("A rate fixed by settlement stays, in advance or in arrears, and later ones take the current index")
    void fixedRatesStay() {
        // One business day before the payment of 15 April: the coupon was fixed in arrears on the 13th, at 7%, and the
        // current index is that of two business days before settlement, 10 April, 4%. The one after it is held at 4%,
        // whatever the path projects.
        final LocalDate start = LocalDate.of(2026, 1, 15);
        final LocalDate settle = LocalDate.of(2026, 4, 14);
        final LocalDate payment = LocalDate.of(2026, 4, 15);
        final LocalDate maturity = LocalDate.of(2026, 7, 15);
        final Scenario scenario = Floaters.scenario(Floaters.fixings(Floaters.percents("2026-01-13 3, 2026-04-10 4, "
                + "2026-04-13 7, 2026-07-13 99")));
        final double first = 1.0 + 0.04 / 360.0;
        final double second = 1.0 + 0.04 * 91.0 / 360.0;

        final double arrears = prepare(term(start, maturity, FixingTime.IN_ARREARS), scenario, settle)
                .priceFromDiscountMargin(0.0);
        assertThat(arrears).isCloseTo(100.0 * 0.07 * 90.0 / 360.0 / first
                + (100.0 + 100.0 * 0.04 * 91.0 / 360.0) / (first * second) - 100.0 * 0.07 * 89.0 / 360.0,
                within(1e-11));
        final double advance = prepare(term(start, maturity, FixingTime.IN_ADVANCE), scenario, settle)
                .priceFromDiscountMargin(0.0);
        assertThat(advance).isCloseTo(100.0 * 0.03 * 90.0 / 360.0 / first
                + (100.0 + 100.0 * 0.07 * 91.0 / 360.0) / (first * second) - 100.0 * 0.03 * 89.0 / 360.0,
                within(1e-11));
        assertThat(payment.plusMonths(3)).isEqualTo(maturity);
    }

    private static Bond term(final LocalDate start, final LocalDate maturity, final FixingTime time) {
        return Floaters.note(TestLegs.leg(start, maturity, new FloatingCouponTerms(IndexedRate.of(INDEX, 0.0), ACT_360,
                new TermRateObservation(2, Calendars.WEEKENDS_ONLY, time)), TestLegs.months(3).build()));
    }

    @Test
    @DisplayName("A bond whose coupon is fixed and then floats has a margin, and needs no yield basis")
    void fixedToFloating() {
        final LocalDate start = LocalDate.of(2026, 1, 15);
        final LocalDate change = LocalDate.of(2026, 7, 15);
        final FloatingCouponTerms coupon = new FloatingCouponTerms(IndexedRate.of(INDEX, 0.01), ACT_360,
                new TermRateObservation(0, Calendars.WEEKENDS_ONLY, FixingTime.IN_ADVANCE));
        final Leg leg = TestLegs.leg(start, LocalDate.of(2026, 10, 15))
                .addCoupons(new CouponSegment(start, TestLegs.fixed(0.06).build(), TestLegs.months(3).build()))
                .addCoupons(new CouponSegment(change, coupon, TestLegs.months(3).build())).build();
        final Scenario scenario = Floaters.scenario(Floaters.fixings(Floaters.percents("2026-01-15 4, 2026-07-15 99")));
        final Bond bond = Floaters.note(leg);

        // 90 and 91 days to coupons of 1.5 on 30/360, and 92 to the last, 5% on Actual/360, discounted at 4% + 2%.
        final double first = 1.0 + 0.06 * 90.0 / 360.0;
        final double second = first * (1.0 + 0.06 * 91.0 / 360.0);
        final double third = second * (1.0 + 0.06 * 92.0 / 360.0);
        assertThat(prepare(bond, scenario, start).priceFromDiscountMargin(0.02)).isCloseTo(1.5 / first + 1.5 / second
                + (100.0 + 5.0 * 92.0 / 360.0) / third, within(1e-11));
        assertThat(bond.getTerms().yieldBasis()).isEmpty();
        assertThatIllegalStateException().isThrownBy(bond::getYieldBasis);
        assertThatThrownBy(() -> Bond.builder().setMarket(Markets.US_TREASURY_BOND_MARKET).setLeg(leg).build())
                .isInstanceOf(IncompleteBuilderException.class).hasMessageContaining("yieldBasis");
        assertThat(Quotations.NOMINAL.givesYieldBasis()).isFalse();
        // Once the floating segment is all that is left, and the settlement is on its last payment.
        assertThat(Floaters.treasuryNote(0.0).getTerms().yieldBasis()).isPresent();
    }

    @Test
    @DisplayName("A bond with no index, or two, is refused, naming the coupons")
    void refusals() {
        final LocalDate start = LocalDate.of(2026, 1, 15);
        final LocalDate change = LocalDate.of(2026, 7, 15);
        final LocalDate maturity = LocalDate.of(2027, 1, 15);
        final Symbol<RatePath> other = Symbol.of("OTHER", RatePath.class);
        final RateObservation observation = new ResetAverageObservation(Frequency.QUARTERLY);
        final Leg twoIndexes = TestLegs.leg(start, maturity)
                .addCoupons(new CouponSegment(start, new FloatingCouponTerms(IndexedRate.of(INDEX, 0.0), ACT_360,
                        observation), TestLegs.months(6).build()))
                .addCoupons(new CouponSegment(change, new FloatingCouponTerms(IndexedRate.of(other, 0.0), ACT_360,
                        observation), TestLegs.months(6).build())).build();

        assertThatIllegalArgumentException().isThrownBy(() -> Floaters.note(twoIndexes))
                .withMessageContaining("coupons").withMessageContaining("OTHER");
        assertThatIllegalArgumentException().isThrownBy(() -> Floaters.note(TestLegs.leg(start, maturity,
                TestLegs.fixed(0.05).build(), TestLegs.months(6).build()))).withMessageContaining("coupons");
    }

    @Test
    @DisplayName("Without a margin's quotation DISCOUNT_MARGIN is NOT_APPLICABLE, and a missing index is MISSING_DATA")
    void notApplicableAndMissing() {
        final Bond note = Floaters.treasuryNote(0.0012);
        final Bond nominal = note.toBuilder().setQuotation(Quotations.NOMINAL).build();
        final PriceQuote quote = new PriceQuote(100.0, REOPENED.minusDays(1), REOPENED,
                Markets.US_TREASURY_BOND_MARKET);
        final Scenario scenario = Floaters.scenario(auctions(AUCTIONS_2012, REOPENED));

        assertThat(failure(nominal, scenario, quote)).isEqualTo(MeasureErrorKind.NOT_APPLICABLE);
        assertThat(failure(note, Scenario.empty(), quote)).isEqualTo(MeasureErrorKind.MISSING_DATA);
        assertThatIllegalStateException().isThrownBy(() -> prepare(nominal, scenario, REOPENED)
                .priceFromDiscountMargin(0.0)).withMessageContaining("discount margin");
        assertThatIllegalStateException().isThrownBy(() -> prepare(nominal, scenario, REOPENED)
                .discountMarginFromPrice(100.0)).withMessageContaining("discount margin");
        assertThatIllegalArgumentException().isThrownBy(() -> prepare(note, scenario, REOPENED)
                .priceFromDiscountMargin(Double.NaN)).withMessageContaining("margin");
    }

    private static MeasureErrorKind failure(final Bond bond, final Scenario scenario, final PriceQuote quote) {
        final MeasureResult<?> result = PricingEngine.of(PricingContext.builder(scenario)
                .setModel(DiscountingModel.INSTANCE).build()).analyze(bond, quote, Set.of(Measures.DISCOUNT_MARGIN))
                .result(Measures.DISCOUNT_MARGIN);
        return ((MeasureResult.Failure<?>) result).kind();
    }

    @ParameterizedTest(name = "price {0}")
    @CsvSource({"1", "50", "1000", "100000"})
    @DisplayName("The margin of any price keeps every period's factor above zero, and gives the price back")
    void marginOfExtremePrices(final double price) {
        final LocalDate start = LocalDate.of(2026, 1, 15);
        final Bond bond = term(start, LocalDate.of(2027, 1, 15), FixingTime.IN_ADVANCE);
        final RatePath four = new ConstantRatePath(0.04, ACT_360, 0.25);
        // The default bounds are those of a yield, -10% to 20%.
        final PreparedInstrument note = solved(four, -3.9).prepare(bond, start, start);
        final double margin = note.discountMarginFromPrice(price);

        // The longest period is 92 days.
        assertThat(1.0 + (0.04 + margin) * 92.0 / 360.0).isPositive();
        assertThat(note.priceFromDiscountMargin(margin)).isCloseTo(price, within(1e-6 * price));
        // Below the limit: the four factors, each negative, would have a positive product.
        assertThatIllegalArgumentException().isThrownBy(() -> note.priceFromDiscountMargin(-4.0))
                .withMessageContaining("margin");
        assertThatIllegalArgumentException().isThrownBy(() -> note.priceFromDiscountMargin(-10.0))
                .withMessageContaining("margin");
    }

    @Test
    @DisplayName("A margin at which the distant factors come to 0 gives no price, and is refused")
    void marginWithoutAFinitePrice() {
        final LocalDate start = LocalDate.of(2026, 1, 15);
        final PreparedInstrument note = prepare(term(start, LocalDate.of(2086, 1, 15), FixingTime.IN_ADVANCE),
                Floaters.scenario(new ConstantRatePath(0.04, ACT_360, 0.25)), start);

        // Each factor is at least 1 - 3.86·92/360 = 0.013, and 240 of them multiply to less than the least double.
        assertThatIllegalArgumentException().isThrownBy(() -> note.priceFromDiscountMargin(-3.9))
                .withMessageStartingWith("margin").withMessageContaining("finite price");
    }

    @ParameterizedTest(name = "settled on {0}")
    @CsvSource({"2027-05-13, 4", "2027-05-14, 3", "2027-05-17, 3"})
    @DisplayName("From the day a moved coupon ends a floating segment, the index is read by the rule of the next")
    void segmentEndMovedByAWeekend(final LocalDate settle, final double percent) {
        // The change is on Saturday 15 May 2027, moved back to the Friday. The first segment reads the index on the
        // day, 4% from the 13th, and the second five business days before, 3%.
        final LocalDate start = LocalDate.of(2026, 5, 15);
        final ScheduleTerms schedule = TestLegs.months(3).setCouponAdjustment(DateAdjustments.PRECEDING)
                .setInterestFollowsAdjustment(true).build();
        final Bond bond = Floaters.note(TestLegs.leg(start, LocalDate.of(2027, 11, 15))
                .addCoupons(new CouponSegment(start, inAdvance(0), schedule))
                .addCoupons(new CouponSegment(LocalDate.of(2027, 5, 15), inAdvance(5), schedule)).build());
        final Scenario scenario = Floaters.scenario(Floaters.fixings(Floaters.percents("2027-02-15 3, 2027-05-06 3, "
                + "2027-05-07 3, 2027-05-10 3, 2027-05-13 4, 2027-05-14 4, 2027-05-17 4, 2027-08-06 9")));
        final PreparedInstrument note = prepare(bond, scenario, settle);

        assertThat(note.yieldFromPrice(100.0) - note.discountMarginFromPrice(100.0)).isCloseTo(percent / 100.0,
                within(1e-12));
    }

    private static FloatingCouponTerms inAdvance(final int lookback) {
        return new FloatingCouponTerms(IndexedRate.of(INDEX, 0.0), ACT_360, new TermRateObservation(lookback,
                Calendars.WEEKENDS_ONLY, FixingTime.IN_ADVANCE));
    }

    private static PricingEngine solved(final RatePath path, final double lowest) {
        return PricingEngine.of(PricingContext.builder(Floaters.scenario(path))
                .setYieldSolverConfig(new SolverConfig(1e-12, 1_000, lowest, 1_000.0)).build());
    }

    @Test
    @DisplayName("A solve whose bounds take a period's factor below zero is NOT_CONVERGED, not a false margin")
    void boundsOutsideTheDomain() {
        final LocalDate start = LocalDate.of(2026, 1, 15);
        final MeasureResult<?> result = solved(new ConstantRatePath(0.04, ACT_360, 0.25), -10.0)
                .analyze(term(start, LocalDate.of(2027, 1, 15), FixingTime.IN_ADVANCE), new PriceQuote(1.0, start,
                        start, Markets.US_TREASURY_BOND_MARKET), Set.of(Measures.DISCOUNT_MARGIN))
                .result(Measures.DISCOUNT_MARGIN);

        assertThat(((MeasureResult.Failure<?>) result).kind()).isEqualTo(MeasureErrorKind.NOT_CONVERGED);
    }

    @ParameterizedTest(name = "price {0}")
    @ValueSource(doubles = {99.0, 100.0, 101.0})
    @DisplayName("With no time to the last payment the price is the same at every margin, and no margin is given")
    void noTimeToTheLastPayment(final double price) {
        // 30E/360 counts 90 days from 31 October to 30 January, and none from there to 31 January.
        final LocalDate settle = LocalDate.of(2026, 1, 30);
        final Bond note = Floaters.note(TestLegs.leg(LocalDate.of(2025, 10, 31), LocalDate.of(2026, 1, 31),
                new FloatingCouponTerms(IndexedRate.of(INDEX, 0.0), Floaters.simple(DayCounts.THIRTY_E_360),
                        new TermRateObservation(2, Calendars.WEEKENDS_ONLY, FixingTime.IN_ADVANCE)),
                TestLegs.months(3).build()));
        final Scenario scenario = Floaters.scenario(new ConstantRatePath(0.04, ACT_360, 0.25));
        final PreparedInstrument prepared = engine(scenario).prepare(note, settle, settle);

        assertThat(prepared.priceFromDiscountMargin(0.0)).isCloseTo(100.0, within(1e-12));
        assertThat(prepared.priceFromDiscountMargin(0.5)).isCloseTo(100.0, within(1e-12));
        assertThatIllegalArgumentException().isThrownBy(() -> prepared.discountMarginFromPrice(price))
                .withMessageContaining("settleDate");
        assertThat(failure(note, scenario, new PriceQuote(price, settle, settle, note.getMarket())))
                .isEqualTo(MeasureErrorKind.INVALID_INPUT);
    }

    @Test
    @DisplayName("A note compounded in arrears, at par, has a margin above its spread by the interest on interest")
    void compoundedNoteAtPar() {
        // At 5% held over 92 days on Actual/360, weekends compounded as three days: worked below day by day.
        final LocalDate start = LocalDate.of(2026, 7, 15);
        final LocalDate end = LocalDate.of(2026, 10, 15);
        final Bond note = Floaters.note(TestLegs.leg(start, end, new FloatingCouponTerms(IndexedRate.of(INDEX, 0.01),
                ACT_360, Floaters.COMPOUNDED), TestLegs.months(3).build()));
        final Scenario scenario = Floaters.scenario(new ConstantRatePath(0.05, ACT_360,
                1.0 / 365.0));
        double factor = 1.0;
        LocalDate day = start;
        while (day.isBefore(end)) {
            final int days = day.getDayOfWeek() == DayOfWeek.FRIDAY ? 3 : 1;
            factor *= 1.0 + 0.05 * days / 360.0;
            day = day.plusDays(days);
        }
        final double excess = (factor - 1.0) * 360.0 / 92.0 - 0.05;

        assertThat(prepare(note, scenario, start).discountMarginFromPrice(100.0)).isCloseTo(0.01 + excess,
                within(1e-12));
        assertThat(excess).isBetween(3.0e-4, 3.3e-4);
    }

    @Test
    @DisplayName("A floor on the Treasury's note is worth something in example B, and the note says it is limited")
    void limited() {
        final Bond note = Floaters.treasuryNote(-0.0015);

        assertThat(note.getPricingTerms().getCashflows().stream().filter(cashflow -> cashflow.isLimited()).count())
                .isEqualTo(8);
        assertThat(note.getTerms().leg().coupons().getFirst().coupon()).isEqualTo(Floaters.treasuryCoupon(-0.0015));
        assertThat(Optional.of(note.getTerms().quotation())).contains(Quotations.discountMargin());
    }

    @Test
    @DisplayName("A last payment moved back to settlement is worth its amount, at any margin")
    void paidOnSettlement() {
        // 17 January 2026 is a Saturday, paid on Friday the 16th, and the default market discounts to the payment.
        // The coupon is 92 days at 4%, of which 91 have accrued.
        final LocalDate settle = LocalDate.of(2026, 1, 16);
        final Bond note = Floaters.note(TestLegs.leg(LocalDate.of(2025, 10, 17), LocalDate.of(2026, 1, 17),
                new FloatingCouponTerms(IndexedRate.of(INDEX, 0.0), ACT_360, new TermRateObservation(2,
                        Calendars.WEEKENDS_ONLY, FixingTime.IN_ADVANCE)),
                TestLegs.months(3).setCouponAdjustment(DateAdjustments.PRECEDING).build()),
                Markets.DEFAULT_BOND_MARKET);
        final Scenario scenario = Floaters.scenario(new ConstantRatePath(0.04, ACT_360, 0.25));
        final PreparedInstrument prepared = engine(scenario).prepare(note, settle, settle);
        final double price = 100.0 + 100.0 * 0.04 / 360.0;

        assertThat(prepared.priceFromDiscountMargin(0.0)).isCloseTo(price, within(1e-12));
        assertThat(prepared.priceFromDiscountMargin(0.5)).isCloseTo(price, within(1e-12));
        assertThat(engine(scenario).analyze(note, new YieldQuote(0.04, settle, settle, note.getMarket()),
                Set.of(Measures.PRICE)).get(Measures.PRICE)).isCloseTo(price, within(1e-12));
        assertThatThrownBy(() -> prepared.discountMarginFromPrice(99.0)).isInstanceOf(SolverException.class);
        assertThat(failure(note, scenario, new PriceQuote(99.0, settle, settle, note.getMarket())))
                .isEqualTo(MeasureErrorKind.NOT_CONVERGED);
    }

    @ParameterizedTest(name = "index {0}")
    @ValueSource(doubles = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
    @DisplayName("An index with no finite rate for settlement is INVALID_INPUT, naming the index")
    void indexNotFinite(final double rate) {
        final LocalDate start = LocalDate.of(2026, 1, 15);
        final Bond note = term(start, LocalDate.of(2026, 7, 15), FixingTime.IN_ADVANCE);
        final Scenario scenario = Floaters.scenario(new Unchecked(rate));

        assertThatIllegalArgumentException().isThrownBy(() -> prepare(note, scenario, start))
                .withMessageContaining("INDEX").withMessageContaining(Double.toString(rate));
        assertThat(failure(note, scenario, new PriceQuote(100.0, start, start, note.getMarket())))
                .isEqualTo(MeasureErrorKind.INVALID_INPUT);
    }

    /// A caller's path, which does not check its rate.
    private record Unchecked(double rate) implements RatePath {

        @Override
        public Double getAtDate(final LocalDate date) {
            return rate;
        }

        @Override
        public boolean isConstant() {
            return true;
        }

        @Override
        public FixedRate getRateAtDate(final LocalDate date) {
            return new FixedRate(rate, ACT_360);
        }

        @Override
        public FixedRate getRateAtYears(final double years) {
            return new FixedRate(rate, ACT_360);
        }

        @Override
        public InterestRateBasis getBasis() {
            return ACT_360;
        }
    }
}
