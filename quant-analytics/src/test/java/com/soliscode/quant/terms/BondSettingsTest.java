/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.terms.catalog.BondType;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// What the bond's builder keeps, what `setMarket` replaces (the user's decision on #44), and the calendars.
@DisplayName("The bond builder's settings, and what a new market replaces")
class BondSettingsTest {

    private static final LocalDate START = LocalDate.of(2025, 3, 15);
    private static final LocalDate MATURITY = LocalDate.of(2032, 3, 15);
    private static final LocalDate FIRST = LocalDate.of(2025, 9, 15);
    private static final LocalDate LAST = LocalDate.of(2031, 9, 15);
    private static final BondMarket MUNICIPAL = Markets.US_MUNICIPAL_BOND_MARKET;

    private static final ExCouponRule EX_COUPON = ExCouponRule.builder()
            .setCount(7, ExCouponRule.DayKind.CALENDAR_DAYS).setAnchor(ExCouponRule.Anchor.SCHEDULED_DATE)
            .setCalendar(Calendars.LONDON).setFirstWithout(ExCouponRule.FirstWithout.ON_DATE).build();

    private static final EmbeddedFullCallOption CALL = new EmbeddedFullCallOption(101.0,
            new EuropeanOptionStyle(LocalDate.of(2029, 3, 15), 0), false);

    private static Bond.Builder fixed() {
        return Bond.builder().setFirstSettleDate(START).setMaturityDate(MATURITY).setCouponRate(0.05);
    }

    @Test
    @DisplayName("each setting is read back, from the builder and from its copy")
    void readBack() {
        final InterestRateBasis yield = new InterestRateBasis(DayCounts.ACTUAL_365_FIXED,
                CompoundingMethod.PERIODIC, Frequency.ANNUAL, TestLegs.ACT_360);
        final Bond.Builder set = fixed().setMarket(MUNICIPAL).setHolidayCalendar(Calendars.LONDON)
                .setPaymentCalendar(Calendars.WEEKENDS_ONLY).setOriginalNotional(50.0)
                .setCouponDayCount(DayCounts.ACTUAL_360).setCouponCompounding(CompoundingMethod.SIMPLE)
                .setCouponFrequency(Frequency.QUARTERLY).setAccrualDayCount(DayCounts.THIRTY_360_ISDA)
                .setDateAdjustment(DateAdjustments.PRECEDING).setRedemptionAdjustment(DateAdjustments.NONE)
                .setRollConvention(RollConventions.END_OF_MONTH).setFirstRegularDate(FIRST).setLastRegularDate(LAST)
                .setExCoupon(EX_COUPON).setYieldBasis(yield).setPriceConvention(PriceConvention.DIRTY_PRICE)
                .setQuotation(Quotations.formulaAccrual(DayCounts.ACTUAL_360, DayCounts.ACTUAL_360))
                .setOfferingPrice(49.0).setOfferingYield(0.06).setOfferingYieldFromInterest(true).addOption(CALL)
                .setMaturityInterestBasis(TestLegs.ACT_360).setInterestAtMaturity(0.03);

        for (final Bond.Builder builder : List.of(set, set.copy())) {
            assertThat(builder.getMarket()).contains(MUNICIPAL);
            assertThat(builder.getHolidayCalendar()).contains(Calendars.LONDON);
            assertThat(builder.getPaymentCalendar()).contains(Calendars.WEEKENDS_ONLY);
            assertThat(builder.getFirstSettleDate()).contains(START);
            assertThat(builder.getMaturityDate()).contains(MATURITY);
            assertThat(builder.getOriginalNotional()).contains(50.0);
            assertThat(builder.getAnnualRate()).contains(0.05);
            assertThat(builder.getCouponDayCount()).contains(DayCounts.ACTUAL_360);
            assertThat(builder.isCouponDayCountGiven()).isTrue();
            assertThat(builder.getCouponCompounding()).contains(CompoundingMethod.SIMPLE);
            assertThat(builder.getCouponFrequency()).contains(Frequency.QUARTERLY);
            assertThat(builder.getAccrualDayCount()).contains(DayCounts.THIRTY_360_ISDA);
            assertThat(builder.getDateAdjustment()).contains(DateAdjustments.PRECEDING);
            assertThat(builder.getRedemptionAdjustment()).contains(DateAdjustments.NONE);
            assertThat(builder.getRollConvention()).contains(RollConventions.END_OF_MONTH);
            assertThat(builder.getFirstRegularDate()).contains(FIRST);
            assertThat(builder.getLastRegularDate()).contains(LAST);
            assertThat(builder.getExCoupon()).contains(EX_COUPON);
            assertThat(builder.getInterestAtMaturity()).contains(0.03);
            assertThat(builder.getMaturityInterestDayCount()).contains(DayCounts.ACTUAL_360);
            assertThat(builder.getMaturityInterestCompounding()).contains(CompoundingMethod.SIMPLE);
            assertThat(builder.getMaturityInterestFrequency()).contains(Frequency.SEMIANNUAL);
            assertThat(builder.getYieldDayCount()).contains(DayCounts.ACTUAL_365_FIXED);
            assertThat(builder.getYieldCompounding()).contains(CompoundingMethod.PERIODIC);
            assertThat(builder.getYieldFrequency()).contains(Frequency.ANNUAL);
            assertThat(builder.getYieldFinalPeriodBasis()).contains(TestLegs.ACT_360);
            assertThat(builder.getPriceConvention()).contains(PriceConvention.DIRTY_PRICE);
            assertThat(builder.getQuotation())
                    .isEqualTo(Quotations.formulaAccrual(DayCounts.ACTUAL_360, DayCounts.ACTUAL_360));
            assertThat(builder.getOfferingPrice()).contains(49.0);
            assertThat(builder.getOfferingYield()).contains(0.06);
            assertThat(builder.isOfferingYieldFromInterest()).isTrue();
            assertThat(builder.getOptions()).containsExactly(CALL);
        }
    }

    @Test
    @DisplayName("the setters that say the same thing another way do the same")
    void otherSetters() {
        assertThat(Bond.builder().setStartDate(START).getFirstSettleDate()).contains(START);
        assertThat(Bond.builder().setAnnualRate(0.05).getAnnualRate()).contains(0.05);
        assertThat(Bond.builder().setCouponRate(new FixedRate(0.05, TestLegs.ACT_360)).getAnnualRate())
                .contains(0.05);
        final Bond bond = fixed().setBasis(TestLegs.ACT_360).build();
        assertThat(BondParts.fixedCoupon(bond).basis()).isEqualTo(TestLegs.ACT_360);
        assertThat(bond.getYieldBasis()).isEqualTo(TestLegs.ACT_360);
        assertThat(fixed().setExCoupon(EX_COUPON).setExCoupon(Optional.empty()).getExCoupon()).isEmpty();
        assertThat(fixed().addOption(CALL).setOptions(List.of()).getOptions()).isEmpty();
    }

    @Test
    @DisplayName("setMarket replaces the settings that it always has")
    void resets() {
        final Bond.Builder builder = fixed().setHolidayCalendar(Calendars.LONDON)
                .setPaymentCalendar(Calendars.LONDON).setBasis(TestLegs.ACT_360)
                .setAccrualDayCount(DayCounts.ACTUAL_360).setDateAdjustment(DateAdjustments.PRECEDING)
                .setRollConvention(RollConventions.END_OF_MONTH).setPriceConvention(PriceConvention.DIRTY_PRICE)
                .setMarket(MUNICIPAL);

        assertThat(builder.getHolidayCalendar()).contains(MUNICIPAL.getDefaultCalendar());
        assertThat(builder.getPaymentCalendar()).contains(MUNICIPAL.getDefaultPaymentCalendar());
        assertThat(builder.getCouponDayCount()).contains(InterestRateBases.US_MUNI_COUPON.getDayCount());
        assertThat(builder.isCouponDayCountGiven()).isFalse();
        assertThat(builder.getAccrualDayCount()).isEmpty();
        assertThat(builder.getDateAdjustment()).contains(MUNICIPAL.getDefaultDateAdjustment());
        assertThat(builder.getRollConvention()).contains(MUNICIPAL.getDefaultRollConvention());
        assertThat(builder.isYieldBasisGiven()).isFalse();
        assertThat(builder.getPriceConvention()).contains(MUNICIPAL.getDefaultPriceConvention());
        assertThat(builder.build().getTerms()).isEqualTo(fixed().setMarket(MUNICIPAL).build().getTerms());
        assertThat(fixed().setSettlementCalendar(Calendars.LONDON).setMarket(MUNICIPAL).build().getCalendar())
                .isEqualTo(MUNICIPAL.getDefaultCalendar());
    }

    @Test
    @DisplayName("setMarket leaves every other setting")
    void leaves() {
        final Quotation quotation = Quotations.formulaAccrual(DayCounts.ACTUAL_360, DayCounts.ACTUAL_360);
        final Bond.Builder builder = fixed().setOriginalNotional(50.0).setFirstRegularDate(FIRST)
                .setLastRegularDate(LAST).setExCoupon(EX_COUPON).setQuotation(quotation)
                .setRedemptionAdjustment(DateAdjustments.NONE).setOfferingPrice(49.0).setOfferingYield(0.06)
                .setMaturityInterestBasis(TestLegs.ACT_360).addOption(CALL).setMarket(MUNICIPAL);

        assertThat(builder.getOriginalNotional()).contains(50.0);
        assertThat(builder.getAnnualRate()).contains(0.05);
        assertThat(builder.getFirstRegularDate()).contains(FIRST);
        assertThat(builder.getLastRegularDate()).contains(LAST);
        assertThat(builder.getExCoupon()).contains(EX_COUPON);
        assertThat(builder.getQuotation()).isEqualTo(quotation);
        assertThat(builder.getRedemptionAdjustment()).contains(DateAdjustments.NONE);
        assertThat(builder.getOfferingPrice()).contains(49.0);
        assertThat(builder.getOfferingYield()).contains(0.06);
        assertThat(builder.getMaturityInterestDayCount()).contains(DayCounts.ACTUAL_360);
        assertThat(builder.getMaturityInterestFrequency()).contains(Frequency.SEMIANNUAL);
        assertThat(builder.getMaturityInterestCompounding()).contains(CompoundingMethod.SIMPLE);
        assertThat(builder.getOptions()).containsExactly(CALL);
    }

    @Test
    @DisplayName("interest at maturity takes the market that the bond ends with, whichever is set first")
    void interestAtMaturityInTheLastMarket() {
        final Bond.Builder dated = Bond.builder().setFirstSettleDate(START).setMaturityDate(MATURITY)
                .setOfferingYield(0.03);

        assertThat(dated.copy().setInterestAtMaturity(0.03).setMarket(MUNICIPAL).build().getTerms())
                .isEqualTo(dated.copy().setMarket(MUNICIPAL).setInterestAtMaturity(0.03).build().getTerms());
    }

    @Test
    @DisplayName("a setting reset by setMarket no longer counts as given, so interest at maturity can follow it")
    void resetIsNotGiven() {
        final Bond bond = Bond.builder().setFirstSettleDate(START).setMaturityDate(MATURITY)
                .setCouponFrequency(Frequency.QUARTERLY).setMarket(MUNICIPAL).setInterestAtMaturity(0.03)
                .setOfferingYield(0.03).build();

        assertThat(bond.getCashflows().size()).isEqualTo(2);
    }

    @Test
    @DisplayName("a type's own conventions stay when the market changes, and its market's do not")
    void typeUnderAnotherMarket() {
        final BondMarket treasury = Markets.US_TREASURY_BOND_MARKET;
        final Quotation quotation = Quotations.formulaAccrual(DayCounts.ACTUAL_360, DayCounts.ACTUAL_360);
        final BondType type = BondType.builder("TEST", MUNICIPAL).addDefaults(settings -> settings
                .setExCoupon(EX_COUPON).setQuotation(quotation).setRedemptionAdjustment(DateAdjustments.NONE)
                .setPriceConvention(PriceConvention.DIRTY_PRICE)).build();

        final Bond moved = Bond.builder(type).setMarket(treasury).setFirstSettleDate(START)
                .setMaturityDate(MATURITY).setCouponRate(0.05).build();

        assertThat(moved.getTerms()).isEqualTo(fixed().setMarket(treasury).setExCoupon(EX_COUPON)
                .setQuotation(quotation).setRedemptionAdjustment(DateAdjustments.NONE).build().getTerms());
        assertThat(moved.getPriceConvention()).isEqualTo(treasury.getDefaultPriceConvention());
    }

    /// Mumbai's calendar has no year before 2017. The interest starts in 2016 and is paid on Tuesday 15 December 2026.
    @Test
    @DisplayName("interest at maturity may start before the first year of the calendar it is paid by")
    void calendarFromAfterTheStart() {
        final Bond bond = Bond.builder().setMarket(Markets.US_CORPORATE_BOND_MARKET)
                .setHolidayCalendar(Calendars.MUMBAI).setFirstSettleDate(LocalDate.of(2016, 12, 15))
                .setMaturityDate(LocalDate.of(2026, 12, 15)).setInterestAtMaturity(0.05).setOfferingYield(0.05)
                .build();

        assertThat(bond.getCashflows().get(0).getDate()).isEqualTo(LocalDate.of(2026, 12, 15));
    }

    /// The first coupon is paid on Thursday 15 June 2017, in the first year of Mumbai's calendar.
    @Test
    @DisplayName("periodic interest may start before the first year of the calendar it is paid by")
    void periodicFromBeforeTheCalendar() {
        final Bond bond = Bond.builder().setMarket(Markets.US_CORPORATE_BOND_MARKET)
                .setHolidayCalendar(Calendars.MUMBAI).setFirstSettleDate(LocalDate.of(2016, 12, 15))
                .setMaturityDate(LocalDate.of(2026, 12, 15)).setCouponRate(0.05).build();

        assertThat(bond.getCashflows().get(0).getDate()).isEqualTo(LocalDate.of(2017, 6, 15));
        assertThat(bond.getCashflows().size()).isEqualTo(21);
    }

    /// A 5% Treasury from 2 May 2025 to 15 January 2035: 74 days of the 181 from 15 January to 15 July 2025, so its
    /// first coupon is 2.5 x 74/181 whatever the accrued interest is counted by (31 CFR Part 356, Appendix B, I.D).
    @Test
    @DisplayName("an accrual day count changes the accrued interest of a short first period, and not its coupon")
    void accrualDayCountOfAStub() {
        final Bond.Builder treasury = Bond.builder().setMarket(Markets.US_TREASURY_BOND_MARKET)
                .setFirstSettleDate(LocalDate.of(2025, 5, 2)).setMaturityDate(LocalDate.of(2035, 1, 15))
                .setCouponRate(0.05);
        final LocalDate settle = LocalDate.of(2025, 6, 2);
        final Bond own = treasury.build();
        final Bond counted = treasury.copy().setAccrualDayCount(DayCounts.ACTUAL_365_FIXED).build();

        for (final Bond bond : List.of(own, counted, counted.toBuilder().build(), Bond.of(counted.getTerms()))) {
            assertThat(bond.getCashflows().get(0).getCashAmount(Scenario.empty(), 100.0))
                    .isCloseTo(2.5 * 74 / 181, within(1e-12));
        }
        assertThat(own.accruedInterest(settle)).isCloseTo(2.5 * 31 / 181, within(1e-12));
        assertThat(counted.accruedInterest(settle)).isCloseTo(5.0 * 31 / 365, within(1e-12));
    }

    @Test
    @DisplayName("a negative notional gives every amount and price its sign, at the same yield")
    void negativeNotional() {
        final LocalDate settle = LocalDate.of(2026, 3, 16);
        final double price = fixed().build().priceFromYield(0.04, settle);
        final Bond negative = fixed().setOriginalNotional(-100.0).build();

        assertThat(negative.priceFromYield(0.04, settle)).isEqualTo(-price);
        assertThat(negative.yieldFromPrice(settle, -price)).isCloseTo(0.04, within(1e-10));
        assertThat(negative.accruedInterest(settle)).isEqualTo(-fixed().build().accruedInterest(settle));
    }

    @Test
    @DisplayName("a bond's own holiday calendar moves its payments too, unless they have a calendar by name")
    void ownHolidayCalendar() {
        final BondMarket treasury = Markets.US_TREASURY_BOND_MARKET;
        final Bond own = fixed().setMarket(treasury).setHolidayCalendar(Calendars.LONDON).build();
        assertThat(own.getCalendar()).isEqualTo(Calendars.LONDON);
        assertThat(BondParts.schedule(own).calendar()).isEqualTo(Calendars.LONDON);

        final Bond both = fixed().setMarket(treasury).setPaymentCalendar(Calendars.WEEKENDS_ONLY)
                .setHolidayCalendar(Calendars.LONDON).build();
        assertThat(both.getCalendar()).isEqualTo(Calendars.LONDON);
        assertThat(BondParts.schedule(both).calendar()).isEqualTo(Calendars.WEEKENDS_ONLY);

        final Bond same = fixed().setMarket(treasury).setHolidayCalendar(treasury.getDefaultCalendar()).build();
        assertThat(BondParts.schedule(same).calendar()).isEqualTo(Calendars.US_FEDERAL_RESERVE);
    }

    @Test
    @DisplayName("a settlement calendar moves no payment, and a later holiday calendar takes its place")
    void settlementCalendar() {
        final Bond.Builder builder = fixed().setMarket(Markets.US_TREASURY_BOND_MARKET)
                .setSettlementCalendar(Calendars.LONDON);

        assertThat(builder.build().getCalendar()).isEqualTo(Calendars.LONDON);
        assertThat(BondParts.schedule(builder.build()).calendar()).isEqualTo(Calendars.US_FEDERAL_RESERVE);
        assertThat(builder.setHolidayCalendar(Calendars.WEEKENDS_ONLY).build().getCalendar())
                .isEqualTo(Calendars.WEEKENDS_ONLY);
    }

    /// 15 March 2031 is a Saturday.
    @Test
    @DisplayName("a redemption adjustment moves the redemption alone")
    void redemptionAdjustment() {
        final Bond bond = fixed().setMarket(MUNICIPAL).setMaturityDate(LocalDate.of(2031, 3, 15))
                .setDateAdjustment(DateAdjustments.NONE).setRedemptionAdjustment(DateAdjustments.FOLLOWING).build();

        final int last = bond.getCashflows().size() - 1;
        assertThat(bond.getCashflows().get(last).getDate()).isEqualTo(LocalDate.of(2031, 3, 17));
        assertThat(bond.getCashflows().get(last).isPrincipal()).isTrue();
        assertThat(bond.getCashflows().get(last - 1).getDate()).isEqualTo(LocalDate.of(2031, 3, 15));
    }

    @Test
    @DisplayName("a given leg answers for its dates and notional, and takes a holiday calendar for settlement alone")
    void givenLeg() {
        final Leg leg = TestLegs.leg(START, MATURITY).setNotional(1000.0).addCoupons(new CouponSegment(START,
                TestLegs.fixed(0.04).build(), TestLegs.months(6).build())).build();
        final Bond.Builder builder = Bond.builder().setLeg(leg).setHolidayCalendar(Calendars.LONDON);

        assertThat(builder.getLeg()).contains(leg);
        assertThat(builder.getFirstSettleDate()).contains(START);
        assertThat(builder.getMaturityDate()).contains(MATURITY);
        assertThat(builder.getOriginalNotional()).contains(1000.0);
        final Bond bond = builder.build();
        assertThat(bond.getTerms().leg()).isEqualTo(leg);
        assertThat(bond.getCalendar()).isEqualTo(Calendars.LONDON);
        assertThat(bond.getOfferingPrice()).isEqualTo(1000.0);
        assertThat(Bond.builder().setLeg(leg.toBuilder().setMaturity(Maturity.perpetual()).build())
                .getMaturityDate()).isEmpty();
    }
}
