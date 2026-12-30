/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.Period;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.model.IndexPath;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.schedule.StubConvention;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static com.soliscode.quant.terms.TestLegs.fixed;
import static com.soliscode.quant.terms.TestLegs.leg;
import static com.soliscode.quant.terms.TestLegs.months;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// The terms of a bond, the builders of the terms and their parts (F-002 requirements R-01 and R-06), and the two legs
/// that can be built and not yet generated.
@DisplayName("Bond terms and the builders")
class BondTermsTest {

    private static final LocalDate START = LocalDate.of(2025, 1, 15);
    private static final LocalDate CALL = LocalDate.of(2026, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2027, 1, 15);

    private static final EmbeddedOption CALLABLE = new EmbeddedFullCallOption(101.0,
            new EuropeanOptionStyle(CALL, 0), false);

    private static final Leg LEG = leg(START, MATURITY, fixed(0.04).build(), months(6).build());

    /// The level of the month two before the day's.
    private record TwoMonthsBefore() implements IndexReference {

        @Override
        public double level(final IndexPath index, final LocalDate date, final IndexRounding rounding) {
            return index.getLevel(YearMonth.from(date).minusMonths(2));
        }
    }

    private static IndexationTerms.Builder indexation() {
        return IndexationTerms.builder().setIndex(Symbol.of("CPI", IndexPath.class))
                .setReference(new TwoMonthsBefore()).setBase(new IndexBase.ReferenceDate(START))
                .setRounding(IndexRounding.NONE).setFloor(DeflationFloor.PRINCIPAL)
                .setUplift(UpliftPayment.AT_REDEMPTION);
    }

    private static ExCouponRule.Builder exCoupon() {
        return ExCouponRule.builder().setCount(7, ExCouponRule.DayKind.BUSINESS_DAYS)
                .setAnchor(ExCouponRule.Anchor.PAYMENT_DATE).setCalendar(Calendars.LONDON)
                .setFirstWithout(ExCouponRule.FirstWithout.NEXT_DAY);
    }

    private static void assertMissing(final String setting, final Executable build) {
        assertThat(assertThrows(IncompleteBuilderException.class, build).getMessage()).contains(setting);
    }

    @Test
    @DisplayName("terms given only a leg take the rest from the default market")
    void defaults() {
        final BondTerms terms = BondTerms.builder().setLeg(LEG).build();

        assertEquals(Markets.DEFAULT_BOND_MARKET, terms.market());
        assertEquals(Markets.DEFAULT_BOND_MARKET.getDefaultPriceConvention(), terms.priceConvention());
        assertEquals(Markets.DEFAULT_BOND_MARKET.getDefaultCalendar(), terms.settlementCalendar());
        assertEquals(Quotations.NOMINAL, terms.quotation());
        assertEquals(new Offering(100.0, OptionalDouble.empty()), terms.offering());
        assertEquals(Optional.of(Markets.DEFAULT_BOND_MARKET.getDefaultYieldBasis()), terms.yieldBasis());
        assertEquals(List.of(), terms.options());
    }

    @Test
    @DisplayName("a caller's own settings win over the market's when they are made after it")
    void marketAndOwnSettings() {
        final BondTerms.Builder builder = BondTerms.builder().setLeg(LEG)
                .setMarket(Markets.US_TREASURY_BOND_MARKET).setPriceConvention(PriceConvention.DIRTY_PRICE);

        assertEquals(Markets.US_TREASURY_BOND_MARKET.getDefaultCalendar(), builder.build().settlementCalendar());
        assertEquals(PriceConvention.DIRTY_PRICE, builder.build().priceConvention());
        assertEquals(Calendars.LONDON,
                builder.setSettlementCalendar(Calendars.LONDON).build().settlementCalendar());
    }

    @Test
    @DisplayName("an option built into the terms takes the leg's notional as its price")
    void optionsFromTheLeg() {
        final BondTerms.Builder builder = BondTerms.builder().setLeg(LEG);

        final BondTerms terms = builder.addFullCallOption().setExerciseStyle(new EuropeanOptionStyle(CALL, 0)).done()
                .build();

        assertEquals(List.of(new EmbeddedFullCallOption(100.0, new EuropeanOptionStyle(CALL, 0), false)),
                terms.options());
        assertEquals(terms.options(), builder.getOptions());
        assertEquals(Optional.of(MATURITY), builder.getMaturityDate());
        assertEquals(Optional.of(100.0), builder.getOriginalNotional());
        assertEquals(Markets.DEFAULT_BOND_MARKET.getDefaultCallNoticeDays(), builder.getDefaultCallNoticeDays());
        assertEquals(Optional.empty(), BondTerms.builder().getMaturityDate());
        assertEquals(Optional.of(100.0), BondTerms.builder().getOriginalNotional());
    }

    @Test
    @DisplayName("a leg the holder pays, or an option on a leg with no principal, is refused")
    void refusals() {
        final Leg paid = LEG.toBuilder().setSide(Side.PAY).build();
        assertThat(assertThrows(IllegalArgumentException.class, () -> BondTerms.builder().setLeg(paid).build())
                .getMessage()).startsWith("leg");

        final Leg unpaid = LEG.toBuilder().setPrincipal(new TermsRefusalTest.Unpaid(List.of())).build();
        assertThat(assertThrows(IllegalArgumentException.class,
                () -> BondTerms.builder().setLeg(unpaid).addOption(CALLABLE).build()).getMessage())
                .startsWith("options");
        assertEquals(unpaid, BondTerms.builder().setLeg(unpaid).build().leg());
    }

    @Test
    @DisplayName("the nominal quotation has no view of its own")
    void nominalQuotation() {
        final BondTerms terms = BondTerms.builder().setLeg(LEG).build();

        assertEquals(Optional.empty(), terms.quotation().view(terms, CashflowGenerator.generate(LEG)));
    }

    @Test
    @DisplayName("a builder refuses to build without a setting that has no default, naming it")
    void missingSettings() {
        assertMissing("startDate", () -> BondTerms.builder().build());
        assertMissing("maturityDate", () -> BondTerms.builder().setStartDate(START).build());
        assertMissing("side", () -> Leg.builder().build());
        assertMissing("currency", () -> Leg.builder().setSide(Side.PAY).build());
        assertMissing("principal", () -> Leg.builder().setSide(Side.PAY).setCurrency(TestLegs.USD).setNotional(1.0)
                .setStartDate(START).setMaturityDate(MATURITY).setCoupons(LEG.coupons()).build());
        assertMissing("rates", () -> FixedCouponTerms.builder().setBasis(TestLegs.ACT_360).build());
        assertMissing("basis", () -> FixedCouponTerms.builder().setRate(0.04).build());
        assertMissing("period", () -> ScheduleTerms.builder().setCouponAdjustment(DateAdjustments.NONE).build());
        assertMissing("couponAdjustment", () -> ScheduleTerms.builder().setPeriod(Period.ofMonths(6)).build());
        assertMissing("count", () -> ExCouponRule.builder().build());
        assertMissing("anchor", () -> ExCouponRule.builder().setCount(7, ExCouponRule.DayKind.CALENDAR_DAYS)
                .build());
        assertMissing("index", () -> IndexationTerms.builder().build());
        assertMissing("base", () -> IndexationTerms.builder().setIndex(Symbol.of("CPI", IndexPath.class))
                .setReference(new TwoMonthsBefore()).build());
    }

    @Test
    @DisplayName("toBuilder and copy keep every setting")
    void roundTrips() {
        final ExCouponRule rule = exCoupon().setRollBack(true).setAccrual(ExAccrual.ZERO)
                .setReplacements(Map.of(CALL, LocalDate.of(2026, 1, 5))).build();
        assertEquals(rule, rule.toBuilder().build());
        assertEquals(rule, rule.toBuilder().copy().build());

        final ScheduleTerms schedule = months(6).setStub(StubConvention.SHORT_FINAL).setFirstRegularDate(CALL)
                .setLastRegularDate(MATURITY).setRedemptionAdjustment(DateAdjustments.PRECEDING)
                .setInterestFollowsAdjustment(true).setPaymentLag(2).setExCoupon(rule).build();
        assertEquals(schedule, schedule.toBuilder().build());
        assertEquals(schedule, schedule.toBuilder().copy().build());

        final FixedCouponTerms coupon = fixed(0.04).setAccrualDayCount(DayCounts.ACTUAL_360)
                .setFirstCoupon(FirstCoupon.FULL).build();
        assertEquals(coupon, coupon.toBuilder().build());
        assertEquals(coupon, coupon.toBuilder().copy().build());

        final IndexationTerms indexation = indexation().setIndexDate(IndexDate.PAYMENT).build();
        assertEquals(indexation, indexation.toBuilder().build());
        assertEquals(indexation, indexation.toBuilder().copy().build());

        final Leg leg = LEG.toBuilder().setIndexation(indexation).build();
        assertEquals(leg, leg.toBuilder().build());
        assertEquals(leg, leg.toBuilder().copy().build());

        final BondTerms terms = BondTerms.builder().setLeg(leg).setMarket(Markets.US_TREASURY_BOND_MARKET)
                .addOption(CALLABLE).setYieldBasis(TestLegs.ACT_360).setOfferingPrice(99.0).setOfferingYield(0.045)
                .setSettlementCalendar(Calendars.LONDON).setPriceConvention(PriceConvention.DIRTY_PRICE).build();
        assertEquals(terms, terms.toBuilder().build());
        assertEquals(terms, terms.toBuilder().copy().build());
        assertNotEquals(terms, terms.toBuilder().setOfferingPrice(98.0).build());
    }

    @Test
    @DisplayName("a perpetual leg can be built, and its cash flows are refused for now")
    void perpetualLeg() {
        final Leg perpetual = LEG.toBuilder().setMaturity(Maturity.perpetual()).build();

        assertThat(assertThrows(IllegalArgumentException.class, () -> CashflowGenerator.generate(perpetual))
                .getMessage()).startsWith("maturity");
        assertEquals(Optional.empty(), BondTerms.builder().setLeg(perpetual).getMaturityDate());
    }

    @Test
    @DisplayName("an indexed leg can be built, and its cash flows are refused for now")
    void indexedLeg() {
        final Leg indexed = LEG.toBuilder().setIndexation(indexation().build()).build();

        assertThat(assertThrows(IllegalArgumentException.class, () -> CashflowGenerator.generate(indexed))
                .getMessage()).startsWith("indexation");
        assertEquals(IndexDate.SCHEDULED, indexed.indexation().orElseThrow().indexDate());
    }

    @Test
    @DisplayName("an index path gives a date the level of its month")
    void indexPath() {
        final IndexPath index = new IndexPath() {
            @Override
            public double getLevel(final YearMonth month) {
                return 300.0 + month.getMonthValue();
            }

            @Override
            public YearMonth getLastPublishedMonth() {
                return YearMonth.of(2025, 1);
            }
        };

        assertEquals(305.0, index.getAtDate(LocalDate.of(2025, 5, 31)));
        assertFalse(index.isConstant());
        assertEquals(303.0, new TwoMonthsBefore().level(index, LocalDate.of(2025, 5, 31), IndexRounding.NONE));
    }
}
