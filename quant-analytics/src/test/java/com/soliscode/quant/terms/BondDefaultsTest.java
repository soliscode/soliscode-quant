/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.terms.catalog.BondTypes;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.CouponPeriodDayCount;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;

/// What a bond has where its caller set nothing: a test for each row of the table of F-002 design section 2.5.
@DisplayName("A bond's defaults, row by row")
class BondDefaultsTest {

    private static final LocalDate START = LocalDate.of(2025, 3, 15);
    private static final LocalDate MATURITY = LocalDate.of(2032, 3, 15);

    /// A market that measures the yield in coupon periods and accrues on the coupon's own day count.
    private static final BondMarket PERIODS = market(MarketConvention.builder()
            .setDiscountTime(MarketConvention.DiscountTime.COUPON_PERIODS).build());

    private static BondMarket market(final MarketConvention convention) {
        return new BondMarket.Builder(Markets.US_TREASURY_BOND_MARKET).setMarketConvention(convention).build();
    }

    private static Bond.Builder dated(final BondMarket market) {
        return Bond.builder().setMarket(market).setFirstSettleDate(START).setMaturityDate(MATURITY);
    }

    private static Bond.Builder fixed(final BondMarket market) {
        return dated(market).setAnnualRate(0.05);
    }

    private static FixedCouponTerms coupon(final Bond.Builder builder) {
        return BondParts.fixedCoupon(builder.build());
    }

    private static CouponPeriodDayCount periods(final InterestRateBasis basis) {
        return (CouponPeriodDayCount) basis.getDayCount();
    }

    private static CouponPeriodDayCount accrual(final Bond.Builder builder) {
        return (CouponPeriodDayCount) coupon(builder).accrualDayCount().orElseThrow();
    }

    @Test
    @DisplayName("market and original notional: the default market, and 100")
    void marketAndNotional() {
        final Bond bond = Bond.builder().setFirstSettleDate(START).setMaturityDate(MATURITY).setAnnualRate(0.05)
                .build();

        assertThat(bond.getMarket()).isSameAs(Markets.DEFAULT_BOND_MARKET);
        assertThat(bond.getOriginalNotional()).isEqualTo(100.0);
    }

    @Test
    @DisplayName("coupon basis: the market's default coupon rate basis")
    void couponBasis() {
        assertThat(coupon(fixed(Markets.US_TREASURY_BOND_MARKET)).basis())
                .isEqualTo(InterestRateBases.US_TREASURY_COUPON);
        assertThat(coupon(fixed(Markets.US_MUNICIPAL_BOND_MARKET)).basis())
                .isEqualTo(InterestRateBases.US_MUNI_COUPON);
        assertThat(coupon(fixed(Markets.DEFAULT_BOND_MARKET)).basis()).isEqualTo(InterestRateBases.DEFAULT);
    }

    @Test
    @DisplayName("amount rule: coupon periods only in a market of them, for whole months, with no day count given")
    void amountRule() {
        final InterestRateBasis weekly = new InterestRateBasis(DayCounts.ACTUAL_365_FIXED,
                CompoundingMethod.PERIODIC, Frequency.WEEKLY);
        final BondMarket paidWeekly = new BondMarket.Builder(Markets.US_TREASURY_BOND_MARKET)
                .setDefaultCouponRateBasis(weekly).build();

        assertThat(coupon(fixed(Markets.US_TREASURY_BOND_MARKET)).amountRule())
                .isEqualTo(FixedCoupon.AmountRule.COUPON_PERIODS);
        assertThat(coupon(fixed(Markets.US_TREASURY_BOND_MARKET).setCouponFrequency(Frequency.ANNUAL)).amountRule())
                .isEqualTo(FixedCoupon.AmountRule.COUPON_PERIODS);
        assertThat(coupon(fixed(Markets.DEFAULT_BOND_MARKET)).amountRule())
                .isEqualTo(FixedCoupon.AmountRule.DAY_COUNT);
        assertThat(coupon(fixed(paidWeekly)).amountRule()).isEqualTo(FixedCoupon.AmountRule.DAY_COUNT);
        assertThat(coupon(fixed(Markets.US_TREASURY_BOND_MARKET).setCouponDayCount(DayCounts.THIRTY_360_ISDA))
                .amountRule()).isEqualTo(FixedCoupon.AmountRule.DAY_COUNT);
    }

    @Test
    @DisplayName("accrual day count: the caller's own, or the coupon's if that is given")
    void accrualDayCountOfTheCaller() {
        assertThat(coupon(fixed(Markets.US_TREASURY_BOND_MARKET).setCouponDayCount(DayCounts.THIRTY_360_ISDA))
                .accrualDayCount()).contains(DayCounts.THIRTY_360_ISDA);
        assertThat(coupon(fixed(Markets.US_TREASURY_BOND_MARKET).setCouponDayCount(DayCounts.THIRTY_360_ISDA)
                .setAccrualDayCount(DayCounts.ACTUAL_360)).accrualDayCount()).contains(DayCounts.ACTUAL_360);
    }

    @Test
    @DisplayName("accrual day count, in a market that accrues on the coupon's: that under coupon periods, or none")
    void accrualByCouponDayCount() {
        assertThat(coupon(fixed(PERIODS)).accrualDayCount())
                .contains(InterestRateBases.US_TREASURY_COUPON.getDayCount());
        assertThat(coupon(fixed(Markets.DEFAULT_BOND_MARKET)).accrualDayCount()).isEmpty();
    }

    @Test
    @DisplayName("accrual day count, in a market that accrues by the period's fraction: the coupon periods'")
    void accrualByPeriodFraction() {
        final CouponPeriodDayCount treasury = accrual(fixed(Markets.US_TREASURY_BOND_MARKET));
        assertThat(treasury.getAnchor()).isEqualTo(MATURITY);
        assertThat(treasury.getMonths()).isEqualTo(6);
        assertThat(treasury.getInnerDayCount()).isEqualTo(DayCounts.ACTUAL_ACTUAL_ICMA);
        assertThat(treasury.getPeriodLength()).isEqualTo(CouponPeriodDayCount.PeriodLength.COUNTED);

        final CouponPeriodDayCount corporate = accrual(fixed(Markets.US_CORPORATE_BOND_MARKET));
        assertThat(corporate.getInnerDayCount()).isEqualTo(DayCounts.THIRTY_360_ISDA);
        final CouponPeriodDayCount monthEnds = accrual(fixed(Markets.US_CORPORATE_BOND_MARKET)
                .setMaturityDate(LocalDate.of(2032, 8, 31)).setRollConvention(RollConventions.END_OF_MONTH));
        assertThat(monthEnds.getInnerDayCount()).isEqualTo(DayCounts.THIRTY_360_PSA);

        final BondMarket paidWeekly = new BondMarket.Builder(Markets.US_TREASURY_BOND_MARKET)
                .setDefaultCouponRateBasis(new InterestRateBasis(DayCounts.ACTUAL_365_FIXED,
                        CompoundingMethod.PERIODIC, Frequency.WEEKLY)).build();
        assertThat(coupon(fixed(paidWeekly)).accrualDayCount()).isEmpty();
    }

    @Test
    @DisplayName("accrual day count, in a market that names one: that one")
    void accrualByTheMarketsDayCount() {
        assertThat(coupon(fixed(Markets.US_MUNICIPAL_BOND_MARKET)).accrualDayCount())
                .contains(DayCounts.THIRTY_360_ISDA);
    }

    @Test
    @DisplayName("interest at maturity: the market's compounding, on its default coupon basis's day count")
    void interestAtMaturity() {
        final InterestRateBasis coupon = InterestRateBases.US_MUNI_COUPON;
        assertThat(atMaturity(dated(Markets.US_MUNICIPAL_BOND_MARKET))).isEqualTo(
                new InterestRateBasis(coupon.getDayCount(), CompoundingMethod.SIMPLE, coupon.getFrequency()));
        assertThat(atMaturity(dated(Markets.DEFAULT_BOND_MARKET))).isEqualTo(InterestRateBases.DEFAULT);
        assertThat(atMaturity(dated(Markets.US_MUNICIPAL_BOND_MARKET)
                .setMaturityInterestDayCount(DayCounts.ACTUAL_360).setMaturityInterestFrequency(Frequency.ANNUAL)
                .setMaturityInterestCompounding(CompoundingMethod.PERIODIC))).isEqualTo(
                new InterestRateBasis(DayCounts.ACTUAL_360, CompoundingMethod.PERIODIC, Frequency.ANNUAL));
    }

    private static InterestRateBasis atMaturity(final Bond.Builder builder) {
        final Bond bond = builder.setInterestAtMaturity(0.05).setOfferingYield(0.05).build();
        return bond.getTerms().leg().coupons().getFirst().coupon().rateBasis().orElseThrow();
    }

    @Test
    @DisplayName("yield basis of a periodic coupon, on coupon periods: the coupon's frequency, and the last period's")
    void yieldBasisOnCouponPeriods() {
        final InterestRateBasis basis = fixed(Markets.US_TREASURY_BOND_MARKET)
                .setCouponFrequency(Frequency.QUARTERLY).build().getYieldBasis();

        assertThat(periods(basis).getMonths()).isEqualTo(3);
        assertThat(basis.getFrequency()).isEqualTo(Frequency.QUARTERLY);
        assertThat(basis.getCompounding()).isEqualTo(InterestRateBases.US_TREASURY_BOND.getCompounding());
        assertThat(basis.getFinalPeriodBasis()).contains(
                new InterestRateBasis(basis.getDayCount(), CompoundingMethod.SIMPLE, Frequency.QUARTERLY));
    }

    @Test
    @DisplayName("yield basis of the last period: the part the market gives, and the yield's own for the other")
    void yieldBasisOfTheLastPeriod() {
        final BondMarket dayCount = market(PERIODS.getMarketConvention().toBuilder()
                .setFinalPeriodDayCount(DayCounts.ACTUAL_365_FIXED).build());

        final InterestRateBasis basis = fixed(dayCount).build().getYieldBasis();
        assertThat(basis.getFinalPeriodBasis()).contains(new InterestRateBasis(DayCounts.ACTUAL_365_FIXED,
                basis.getCompounding(), Frequency.SEMIANNUAL));
        assertThat(fixed(PERIODS).build().getYieldBasis().getFinalPeriodBasis()).isEmpty();
    }

    @Test
    @DisplayName("yield basis of a periodic coupon, without coupon periods: the market's default")
    void yieldBasisWithoutCouponPeriods() {
        final BondMarket paidWeekly = new BondMarket.Builder(Markets.US_TREASURY_BOND_MARKET)
                .setDefaultCouponRateBasis(new InterestRateBasis(DayCounts.ACTUAL_365_FIXED,
                        CompoundingMethod.PERIODIC, Frequency.WEEKLY)).build();

        assertThat(fixed(Markets.DEFAULT_BOND_MARKET).setCouponFrequency(Frequency.QUARTERLY).build()
                .getYieldBasis()).isEqualTo(InterestRateBases.DEFAULT);
        assertThat(fixed(paidWeekly).build().getYieldBasis()).isEqualTo(InterestRateBases.US_TREASURY_BOND);
    }

    @Test
    @DisplayName("yield basis of a zero: half-years with simple interest in the last, or a bill's within a year")
    void yieldBasisOfAZero() {
        final InterestRateBasis strip = dated(Markets.US_TREASURY_BOND_MARKET).setOfferingYield(0.04).build()
                .getYieldBasis();
        assertThat(periods(strip).getAnchor()).isEqualTo(MATURITY);
        assertThat(strip.getFrequency()).isEqualTo(Frequency.SEMIANNUAL);
        assertThat(strip.getCompounding()).isEqualTo(CompoundingMethod.PERIODIC);
        assertThat(strip.getFinalPeriodBasis().map(InterestRateBasis::getCompounding))
                .contains(CompoundingMethod.SIMPLE);

        final InterestRateBasis bill = dated(Markets.US_TREASURY_BOND_MARKET).setMaturityDate(START.plusYears(1))
                .setOfferingYield(0.04).build().getYieldBasis();
        assertThat(bill.getCompounding()).isEqualTo(CompoundingMethod.SIMPLE_FRACTION);
        assertThat(dated(Markets.US_TREASURY_BOND_MARKET).setMaturityDate(START.plusYears(1).plusDays(1))
                .setOfferingYield(0.04).build().getYieldBasis().getCompounding())
                .isEqualTo(CompoundingMethod.PERIODIC);

        assertThat(dated(Markets.DEFAULT_BOND_MARKET).setOfferingYield(0.04).build().getYieldBasis())
                .isEqualTo(InterestRateBases.DEFAULT);
    }

    @Test
    @DisplayName("yield basis of interest at maturity: simple from the issue date, or the market's default")
    void yieldBasisOfInterestAtMaturity() {
        final InterestRateBasis note = dated(Markets.US_MUNICIPAL_BOND_MARKET).setInterestAtMaturity(0.05)
                .setOfferingYield(0.05).build().getYieldBasis();

        assertThat(note).isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET.getMarketConvention()
                .getInterestAtMaturityBasis().orElseThrow()
                .basisFor(START, DayCounts.THIRTY_360_ISDA, Frequency.SEMIANNUAL));
        assertThat(note.getCompounding()).isEqualTo(CompoundingMethod.SIMPLE);
        assertThat(dated(Markets.DEFAULT_BOND_MARKET).setInterestAtMaturity(0.05).setOfferingYield(0.05).build()
                .getYieldBasis()).isEqualTo(InterestRateBases.DEFAULT);
    }

    @Test
    @DisplayName("a yield basis given is used for every kind, and one given in part takes the rest from the market")
    void yieldBasisGiven() {
        for (final Bond.Builder builder : List.of(fixed(Markets.US_TREASURY_BOND_MARKET),
                dated(Markets.US_TREASURY_BOND_MARKET).setOfferingYield(0.04),
                dated(Markets.US_TREASURY_BOND_MARKET).setInterestAtMaturity(0.05).setOfferingYield(0.05))) {
            assertThat(builder.copy().setYieldBasis(TestLegs.ACT_360).build().getYieldBasis())
                    .isEqualTo(TestLegs.ACT_360);
            final Bond.Builder part = builder.copy().setYieldDayCount(DayCounts.ACTUAL_365_FIXED);
            assertThat(part.isYieldBasisGiven()).isTrue();
            assertThat(part.build().getYieldBasis()).isEqualTo(
                    InterestRateBases.US_TREASURY_BOND.withDayCount(DayCounts.ACTUAL_365_FIXED));
        }
    }

    @Test
    @DisplayName("roll, adjustment and calendars: the market's, with its payment calendar for the payments")
    void schedule() {
        final Bond bond = fixed(Markets.US_TREASURY_BOND_MARKET).build();
        final ScheduleTerms schedule = BondParts.schedule(bond);

        assertThat(schedule.roll()).isEqualTo(Markets.US_TREASURY_BOND_MARKET.getDefaultRollConvention());
        assertThat(schedule.couponAdjustment())
                .isEqualTo(Markets.US_TREASURY_BOND_MARKET.getDefaultDateAdjustment());
        assertThat(schedule.calendar()).isEqualTo(Calendars.US_FEDERAL_RESERVE);
        assertThat(bond.getCalendar()).isEqualTo(Calendars.SIFMA_US);
    }

    @Test
    @DisplayName("price convention, currency and the option's days of notice: the market's")
    void ofTheMarket() {
        final BondMarket dirty = new BondMarket.Builder(Markets.US_MUNICIPAL_BOND_MARKET)
                .setDefaultPriceConvention(PriceConvention.DIRTY_PRICE).setDefaultCallNoticeDays(17).build();
        final Bond.Builder builder = fixed(dirty);

        assertThat(builder.build().getPriceConvention()).isEqualTo(PriceConvention.DIRTY_PRICE);
        assertThat(builder.build().getTerms().leg().currency()).isEqualTo(dirty.getCurrency());
        assertThat(builder.getDefaultCallNoticeDays()).isEqualTo(17);
    }

    @Test
    @DisplayName("offering price: the original notional")
    void offeringPrice() {
        assertThat(fixed(Markets.DEFAULT_BOND_MARKET).setOriginalNotional(1000.0).build().getOfferingPrice())
                .isEqualTo(1000.0);
    }

    @Test
    @DisplayName("offering yield: the coupon rate, and for a municipal note its rate")
    void offeringYield() {
        assertThat(fixed(Markets.DEFAULT_BOND_MARKET).build().getOfferingYield()).isEqualTo(0.05);
        assertThat(Bond.builder(BondTypes.US_MUNICIPAL_NOTE).setFirstSettleDate(START).setMaturityDate(MATURITY)
                .setInterestAtMaturity(0.03).build().getOfferingYield()).isEqualTo(0.03);
    }

    @Test
    @DisplayName("ex-coupon rule, quotation and redemption adjustment: none, nominal and the coupon's")
    void notOfAMarket() {
        final Bond bond = fixed(Markets.US_TREASURY_BOND_MARKET).setDateAdjustment(DateAdjustments.PRECEDING)
                .build();

        assertThat(BondParts.schedule(bond).exCoupon()).isEmpty();
        assertThat(bond.getTerms().quotation()).isEqualTo(Quotations.NOMINAL);
        assertThat(BondParts.schedule(bond).redemptionAdjustment()).isEqualTo(DateAdjustments.PRECEDING);
    }

    @Test
    @DisplayName("a given leg's yield basis: by its own timing, day count and period")
    void yieldBasisOfAGivenLeg() {
        final Bond.Builder treasury = Bond.builder().setMarket(Markets.US_TREASURY_BOND_MARKET);
        final ScheduleTerms schedule = TestLegs.months(12).build();

        final InterestRateBasis annual = legBasis(treasury, TestLegs.fixed(0.05).build(), schedule);
        assertThat(annual.getFrequency()).isEqualTo(Frequency.ANNUAL);
        assertThat(periods(annual).getMonths()).isEqualTo(12);
        assertThat(periods(annual).getInnerDayCount()).isEqualTo(DayCounts.THIRTY_360_ISDA);

        final InterestRateBasis noBasis = legBasis(treasury,
                new FloatingLastCoupon(TestLegs.fixed(0.05).build(), "index"), schedule);
        assertThat(periods(noBasis).getInnerDayCount()).isEqualTo(DayCounts.ACTUAL_ACTUAL_ICMA);

        assertThat(legBasis(treasury, new NoCoupon(), schedule))
                .isEqualTo(dated(Markets.US_TREASURY_BOND_MARKET).setOfferingYield(0.04).build().getYieldBasis());
        assertThat(legBasis(treasury, new InterestAtMaturityTerms(0.05, InterestRateBases.US_TREASURY_COUPON),
                schedule)).isEqualTo(dated(Markets.US_TREASURY_BOND_MARKET).setInterestAtMaturity(0.05)
                        .setOfferingYield(0.05).build().getYieldBasis());
        assertThat(legBasis(treasury, TestLegs.fixed(0.05).build(),
                TestLegs.months(1).setPeriod(Period.ofWeeks(1)).build()))
                .isEqualTo(InterestRateBases.US_TREASURY_BOND);
        assertThat(Bond.builder().setLeg(TestLegs.leg(START, MATURITY, TestLegs.fixed(0.05).build(), schedule))
                .build().getYieldBasis()).isEqualTo(InterestRateBases.DEFAULT);
    }

    private static InterestRateBasis legBasis(final Bond.Builder builder, final CouponTerms coupon,
            final ScheduleTerms schedule) {
        return builder.copy().setLeg(TestLegs.leg(START, MATURITY, coupon, schedule)).build().getYieldBasis();
    }

    @Test
    @DisplayName("a new builder answers for the default market, and has no basis of interest at maturity")
    void gettersOfANewBuilder() {
        final BondMarket market = Markets.DEFAULT_BOND_MARKET;
        final Bond.Builder builder = Bond.builder();

        assertThat(builder.getMarket()).contains(market);
        assertThat(builder.getOriginalNotional()).contains(100.0);
        assertThat(builder.getHolidayCalendar()).contains(market.getDefaultCalendar());
        assertThat(builder.getPaymentCalendar()).contains(market.getDefaultPaymentCalendar());
        assertThat(builder.getCouponDayCount()).contains(InterestRateBases.DEFAULT.getDayCount());
        assertThat(builder.getCouponCompounding()).contains(InterestRateBases.DEFAULT.getCompounding());
        assertThat(builder.getCouponFrequency()).contains(InterestRateBases.DEFAULT.getFrequency());
        assertThat(builder.getYieldDayCount()).contains(InterestRateBases.DEFAULT.getDayCount());
        assertThat(builder.getYieldCompounding()).contains(InterestRateBases.DEFAULT.getCompounding());
        assertThat(builder.getYieldFrequency()).contains(InterestRateBases.DEFAULT.getFrequency());
        assertThat(builder.getYieldFinalPeriodBasis()).isEmpty();
        assertThat(builder.getDateAdjustment()).contains(market.getDefaultDateAdjustment());
        assertThat(builder.getRollConvention()).contains(market.getDefaultRollConvention());
        assertThat(builder.getPriceConvention()).contains(market.getDefaultPriceConvention());
        assertThat(builder.getQuotation()).isEqualTo(Quotations.NOMINAL);
        assertThat(builder.isYieldBasisGiven()).isFalse();
        assertThat(builder.isCouponDayCountGiven()).isFalse();
        assertThat(builder.isOfferingYieldFromInterest()).isFalse();
        assertThat(builder.getOptions()).isEmpty();
        for (final Optional<?> unset : List.of(builder.getFirstSettleDate(), builder.getMaturityDate(),
                builder.getAnnualRate(), builder.getInterestAtMaturity(), builder.getMaturityInterestDayCount(),
                builder.getMaturityInterestFrequency(), builder.getMaturityInterestCompounding(),
                builder.getAccrualDayCount(), builder.getRedemptionAdjustment(), builder.getFirstRegularDate(),
                builder.getLastRegularDate(), builder.getExCoupon(), builder.getOfferingPrice(),
                builder.getOfferingYield(), builder.getLeg())) {
            assertThat(unset).isEmpty();
        }
    }
}
