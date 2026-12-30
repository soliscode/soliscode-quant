/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.BermudanOptionStyle;
import com.soliscode.quant.option.EmbeddedDeliveryOption;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedPartialCallOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.option.ExerciseStrategy;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.MeasureErrorKind;
import com.soliscode.quant.pricing.MeasureResult;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// The prices of what is outstanding of a bond, and the yields on its scheduled cash flows and to its stated maturity
/// (F-002 requirements R-19 and R-20). The bond pays 5% a year on 30/360 for five years and repays 20 of its 100 each
/// year. The figures are its payments discounted a year at a time, worked apart from this library.
@DisplayName("Prices for the notional outstanding")
class OutstandingNotionalTest {

    private static final double WORKED = 1e-9;

    private static final LocalDate START = LocalDate.of(2025, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2030, 1, 15);
    private static final LocalDate AFTER_TWO = LocalDate.of(2027, 1, 15);

    private static final OptionConvention PARTIAL_CALLS = OptionConvention.builder()
            .setDefaultStrategy(ExerciseStrategy.OPTIMAL)
            .setPartialCallStrategy(ExerciseStrategy.OPTIMAL_PROPORTIONAL).build();

    private static BondMarket market(final OptionConvention options) {
        return new BondMarket.Builder(Markets.DEFAULT_BOND_MARKET).setDefaultCalendar(Calendars.WEEKENDS_ONLY)
                .setDefaultSettlementDateOffset(0).setDefaultOptionConvention(options)
                .setMarketConvention(MarketConvention.builder()
                        .setDiscountTime(MarketConvention.DiscountTime.COUPON_PERIODS)
                        .setFinalPeriodCompounding(CompoundingMethod.SIMPLE).build()).build();
    }

    private static Bond.Builder bond(final Quotation quotation) {
        return bond(quotation, OptionConventions.ALL_OPTIMAL);
    }

    private static Bond.Builder bond(final Quotation quotation, final OptionConvention options) {
        return Bond.builder().setMarket(market(options)).setFirstSettleDate(START).setMaturityDate(MATURITY)
                .setCouponRate(0.05).setCouponFrequency(Frequency.ANNUAL).setCouponDayCount(DayCounts.THIRTY_360_ISDA)
                .setDateAdjustment(DateAdjustments.NONE).setPrincipal(new EqualInstalments(LocalDate.of(2026, 1, 15)))
                .setQuotation(quotation);
    }

    private static List<LocalDate> deliveries() {
        return List.of(LocalDate.of(2026, 1, 15), AFTER_TWO, LocalDate.of(2028, 1, 15), LocalDate.of(2029, 1, 15));
    }

    /// 25/1.08 + 24/1.08^2 + 23/1.08^3 + 22/1.08^4 + 21/1.08^5 on the scheduled cash flows, and five coupons of 5 and
    /// 100 at the end to the stated maturity.
    @ParameterizedTest(name = "with a delivery option: {0}")
    @CsvSource({"false", "true"})
    @DisplayName("at 8%, on the scheduled cash flows and to the stated maturity, with a delivery option and without")
    void scheduledAndStated(final boolean withDelivery) {
        final List<EmbeddedOption> options = withDelivery
                ? List.of(new EmbeddedDeliveryOption(deliveries())) : List.of();
        final Bond scheduled = bond(Quotations.OUTSTANDING).setOptions(options).build();
        final Bond stated = bond(Quotations.toStatedMaturity()).setOptions(options).build();

        assertThat(scheduled.priceFromYield(0.08, START)).isCloseTo(92.445325278086, within(WORKED));
        assertThat(stated.priceFromYield(0.08, START)).isCloseTo(88.021869888766, within(WORKED));
        assertThat(scheduled.yieldFromPrice(START, 92.445325278086)).isCloseTo(0.08, within(WORKED));
        assertThat(stated.yieldFromPrice(START, 88.021869888766)).isCloseTo(0.08, within(WORKED));
    }

    /// On the date of the second repayment, which is the seller's, 60 is left: (23/1.08 + 22/1.08^2 + 21/1.08^3)/0.6,
    /// and to the stated maturity 5/1.08 + 5/1.08^2 + 105/1.08^3.
    @Test
    @DisplayName("on the date of a repayment, a price is for what the buyer gets, and the present value is in money")
    void onARepaymentDate() {
        final Bond scheduled = bond(Quotations.OUTSTANDING).build();

        assertThat(scheduled.priceFromYield(0.08, AFTER_TWO)).isCloseTo(94.713712340598, within(WORKED));
        assertThat(bond(Quotations.toStatedMaturity()).build().priceFromYield(0.08, AFTER_TWO))
                .isCloseTo(92.268709038256, within(WORKED));
        final Analysis analysis = scheduled.analyze(Quote.ofPrice(100.0, AFTER_TWO, scheduled.getMarket()),
                Set.of(Measures.PRESENT_VALUE, Measures.YIELD), Scenario.empty());
        assertThat(analysis.getDouble(Measures.PRESENT_VALUE)).isCloseTo(60.0, within(WORKED));
        assertThat(analysis.getDouble(Measures.YIELD)).isCloseTo(0.05, within(WORKED));
    }

    /// The same money at one yield, whatever its price is for. The market's last period has simple interest, and the
    /// coupons go ex ten days before they are paid: the settlement dates are after two repayments, in the last period,
    /// and after the last ex-coupon date, when the redemption alone is left.
    @ParameterizedTest(name = "{0} settled {1}")
    @CsvSource({"CLEAN_PRICE, 2027-03-15, 0.6", "DIRTY_PRICE, 2027-03-15, 0.6", "CLEAN_PRICE, 2028-01-10, 0.6",
            "CLEAN_PRICE, 2029-03-15, 0.2", "CLEAN_PRICE, 2030-01-10, 0.2", "DIRTY_PRICE, 2030-01-10, 0.2"})
    @DisplayName("a price for what is outstanding is that of the whole over the share")
    void overTheShare(final PriceConvention convention, final LocalDate settle, final double share) {
        final Bond.Builder whole = exCoupon(bond(Quotations.NOMINAL)).setPriceConvention(convention);
        final double price = whole.copy().build().priceFromYield(0.07, settle);
        final Bond outstanding = whole.setQuotation(Quotations.OUTSTANDING).build();

        assertThat(outstanding.priceFromYield(0.07, settle) * share).isCloseTo(price, within(1e-10));
        assertThat(outstanding.yieldFromPrice(settle, price / share)).isCloseTo(0.07, within(1e-9));
    }

    private static Bond.Builder exCoupon(final Bond.Builder bond) {
        return bond.setExCoupon(ExCouponRule.builder().setCount(10, ExCouponRule.DayKind.CALENDAR_DAYS)
                .setAnchor(ExCouponRule.Anchor.SCHEDULED_DATE).setCalendar(Calendars.WEEKENDS_ONLY)
                .setFirstWithout(ExCouponRule.FirstWithout.ON_DATE).build());
    }

    /// A call on 10 January 2028, in a period whose coupon has gone ex, and a partial call of 10 of the bond's own
    /// notional a year before the maturity. At 2% both are worth exercising.
    @Test
    @DisplayName("a call, and a partial call of an amount, redeem what they do of the bond")
    void options() {
        final LocalDate settle = LocalDate.of(2027, 3, 15);
        final EmbeddedOption call = new EmbeddedFullCallOption(100.0,
                new EuropeanOptionStyle(LocalDate.of(2028, 1, 10), 0), false);
        final EmbeddedOption part = new EmbeddedPartialCallOption(100.0, 10.0,
                new BermudanOptionStyle(List.of(LocalDate.of(2028, 7, 15)), 0), false);
        final double without = exCoupon(bond(Quotations.NOMINAL, PARTIAL_CALLS)).build().priceFromYield(0.02, settle);
        for (final EmbeddedOption option : List.of(call, part)) {
            final Bond.Builder whole = exCoupon(bond(Quotations.NOMINAL, PARTIAL_CALLS)).addOption(option);
            final double price = whole.copy().build().priceFromYield(0.02, settle);

            assertThat(price).isLessThan(without - 0.01);
            assertThat(whole.setQuotation(Quotations.OUTSTANDING).build().priceFromYield(0.02, settle) * 0.6)
                    .isCloseTo(price, within(1e-10));
        }
    }

    @Test
    @DisplayName("the stated maturity has the price of the last repayment")
    void statedMaturityAtAPremium() {
        final Bond bond = bond(Quotations.toStatedMaturity()).setPrincipal(new SinkingFund(List.of(
                new Repayment(AFTER_TWO, 40.0, 100.0), new Repayment(MATURITY, 60.0, 102.0)))).build();

        // Five coupons of 5, and 102 rather than 100 at the end.
        assertThat(bond.priceFromYield(0.08, START))
                .isCloseTo(88.021869888766 + 2.0 / Math.pow(1.08, 5), within(WORKED));
    }

    /// Three thirds at 102 repay everything but their rounding, which the maturity repays at par.
    @Test
    @DisplayName("a payment of the rounding that is left does not set the stated maturity's price")
    void statedMaturityAfterRounding() {
        final Bond bond = bond(Quotations.toStatedMaturity()).setPrincipal(new Thirds()).build();

        assertThat(bond.priceFromYield(0.08, START))
                .isCloseTo(88.021869888766 + 2.0 / Math.pow(1.08, 5), within(WORKED));
    }

    private record Thirds() implements PrincipalTerms {

        @Override
        public List<PrincipalPayment> payments(final PrincipalPeriods periods) {
            final List<PrincipalPayment> payments = new ArrayList<>();
            for (final LocalDate date : deliveries().subList(0, 3)) {
                payments.add(new PartialPrincipalPayment(periods.paymentDate(date), periods.scheduledDate(date), 34.0,
                        100.0 / 3.0));
            }
            payments.add(new FullPrincipalPayment(periods.redemptionPaymentDate(), periods.redemptionDate()));
            return payments;
        }
    }

    @Test
    @DisplayName("with everything repaid, there is nothing to quote a price for")
    void nothingOutstanding() {
        final LocalDate settle = LocalDate.of(2029, 3, 15);
        for (final Quotation quotation : List.of(Quotations.OUTSTANDING, Quotations.toStatedMaturity())) {
            final Bond bond = bond(quotation).setPrincipal(new ScheduledPrincipal(List.of(
                    new Repayment(LocalDate.of(2028, 1, 15), 100.0, 100.0)))).build();
            final MeasureResult<Double> yield = bond.analyze(Quote.ofPrice(99.0, settle, bond.getMarket()),
                    Set.of(Measures.YIELD), Scenario.empty()).result(Measures.YIELD);

            final MeasureResult.Failure<Double> failure = assertInstanceOf(MeasureResult.Failure.class, yield);
            assertThat(failure.kind()).isEqualTo(MeasureErrorKind.INVALID_INPUT);
            assertThat(failure.message()).contains("settleDate");
        }
    }

    @Test
    @DisplayName("a stated maturity is refused where the notional is not repaid, or there is no maturity")
    void statedMaturityRefusals() {
        final Leg leg = bond(Quotations.NOMINAL).build().getTerms().leg();
        final Bond.Builder unrepaid = Bond.builder().setMarket(market(OptionConventions.ALL_OPTIMAL))
                .setQuotation(Quotations.toStatedMaturity())
                .setLeg(leg.toBuilder().setPrincipal(new Unrepaid()).build());
        assertThat(assertThrows(IllegalArgumentException.class, unrepaid::build).getMessage()).startsWith("principal");
        final BondTerms terms = bond(Quotations.NOMINAL).build().getTerms();
        final LegCashflows cashflows = CashflowGenerator.generate(leg);
        final BondTerms perpetual = terms.toBuilder().setLeg(leg.toBuilder().setMaturity(new Maturity.Perpetual())
                .setPrincipal(new Unrepaid()).build()).build();
        assertThat(assertThrows(IllegalArgumentException.class, () -> Quotations.toStatedMaturity()
                .view(perpetual, cashflows)).getMessage()).startsWith("maturity");
    }

    private record Unrepaid() implements PrincipalTerms {

        @Override
        public boolean repaysNotional() {
            return false;
        }

        @Override
        public List<PrincipalPayment> payments(final PrincipalPeriods periods) {
            return List.of();
        }
    }

    /// 5, 5, 10, 10, 20 and 50 repaid after 5 to 10 years: (25 + 30 + 70 + 80 + 180 + 500)/100 = 8.85.
    @ParameterizedTest
    @EnumSource(PriceConvention.class)
    @DisplayName("the average life weights each repayment by its years")
    void averageLife(final PriceConvention convention) {
        final double[] amounts = {5.0, 5.0, 10.0, 10.0, 20.0, 50.0};
        final List<Repayment> repayments = new ArrayList<>();
        for (int i = 0; i < amounts.length; i++) {
            repayments.add(new Repayment(START.plusYears(5 + i), amounts[i], 100.0));
        }
        final Bond bond = bond(Quotations.OUTSTANDING).setMaturityDate(START.plusYears(10))
                .setPriceConvention(convention).setPrincipal(new ScheduledPrincipal(repayments)).build();

        // The years are on the curve's day count.
        final Scenario curve = Scenario.empty().overrideFactor(bond.getMarket().getDiscountCurveSymbol(),
                new ZeroRateCurve.Builder().setBaseDate(START).setBasis(TestLegs.THIRTY_360).addPoint(0.25, 0.05)
                        .addPoint(30.0, 0.05).build());
        assertThat(bond.analyze(Quote.ofPrice(99.0, START, bond.getMarket()), Set.of(Measures.AVERAGE_LIFE),
                curve).getDouble(Measures.AVERAGE_LIFE)).isCloseTo(8.85, within(1e-12));
    }
}
