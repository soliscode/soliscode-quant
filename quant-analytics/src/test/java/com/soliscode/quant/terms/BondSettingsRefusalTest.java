/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// The settings that the bond's builder refuses together, or without another (F-002 design section 2.5).
@DisplayName("Settings of a bond that do not go together are refused")
class BondSettingsRefusalTest {

    private static final LocalDate START = LocalDate.of(2025, 3, 15);
    private static final LocalDate CHANGE = LocalDate.of(2028, 3, 15);
    private static final LocalDate MATURITY = LocalDate.of(2032, 3, 15);

    private static Bond.Builder dated() {
        return Bond.builder().setFirstSettleDate(START).setMaturityDate(MATURITY).setOfferingYield(0.04);
    }

    private static Leg leg(final int months) {
        return TestLegs.leg(START, MATURITY, TestLegs.fixed(0.04).build(), TestLegs.months(months).build());
    }

    private static void refused(final Executable build, final String... parts) {
        assertThat(assertThrows(IllegalArgumentException.class, build).getMessage()).contains(parts);
    }

    private static void incomplete(final Executable build, final String... parts) {
        assertThat(assertThrows(IncompleteBuilderException.class, build).getMessage()).contains(parts);
    }

    @Test
    @DisplayName("a coupon rate and interest at maturity")
    void bothRates() {
        refused(() -> dated().setCouponRate(0.05).setInterestAtMaturity(0.05).build(), "couponRate",
                "interestAtMaturity");
    }

    @Test
    @DisplayName("a setting of a periodic coupon, with no coupon rate")
    void forgottenCouponRate() {
        incomplete(() -> dated().setCouponDayCount(DayCounts.ACTUAL_360).build(), "couponRate is required",
                "couponDayCount");
        incomplete(() -> dated().setCouponRateBasis(TestLegs.ACT_360).build(), "couponRate", "couponFrequency");
        incomplete(() -> dated().setCouponCompounding(CompoundingMethod.SIMPLE).build(), "couponRate",
                "couponCompounding");
        incomplete(() -> dated().setCouponFrequency(Frequency.ANNUAL).build(), "couponRate", "couponFrequency");
        incomplete(() -> dated().setAccrualDayCount(DayCounts.ACTUAL_360).build(), "couponRate", "accrualDayCount");
        incomplete(() -> dated().setRollConvention(RollConventions.NONE).build(), "couponRate", "rollConvention");
        incomplete(() -> dated().setFirstRegularDate(CHANGE).build(), "couponRate", "firstRegularDate");
        incomplete(() -> dated().setLastRegularDate(CHANGE).build(), "couponRate", "lastRegularDate");
        incomplete(() -> dated().setExCoupon(Optional.empty()).build(), "couponRate", "exCoupon");
    }

    @Test
    @DisplayName("a setting of interest at maturity, with no such rate or beside a coupon rate")
    void forgottenInterestAtMaturity() {
        incomplete(() -> dated().setMaturityInterestDayCount(DayCounts.ACTUAL_360).build(),
                "interestAtMaturity is required", "maturityInterestDayCount");
        refused(() -> dated().setCouponRate(0.05).setMaturityInterestFrequency(Frequency.ANNUAL).build(),
                "maturityInterestFrequency", "couponRate");
    }

    @Test
    @DisplayName("interest at maturity beside a setting of a periodic coupon")
    void interestAtMaturityBesideThePeriodic() {
        refused(() -> dated().setInterestAtMaturity(0.05).setCouponFrequency(Frequency.ANNUAL)
                .setRollConvention(RollConventions.NONE).build(), "couponFrequency, rollConvention",
                "interestAtMaturity");
    }

    @Test
    @DisplayName("a zero, or interest at maturity, with no offering yield")
    void missingOfferingYield() {
        final Bond.Builder builder = Bond.builder().setFirstSettleDate(START).setMaturityDate(MATURITY);

        incomplete(builder::build, "offeringYield", "couponRate");
        incomplete(() -> builder.copy().setInterestAtMaturity(0.05).build(), "offeringYield");
    }

    @Test
    @DisplayName("a leg beside a setting that the leg is made of")
    void legBesideItsSettings() {
        final Bond.Builder builder = Bond.builder().setLeg(leg(6));

        refused(() -> builder.copy().setFirstSettleDate(START).build(), "startDate", "leg");
        refused(() -> builder.copy().setMaturityDate(MATURITY).build(), "maturityDate", "leg");
        refused(() -> builder.copy().setOriginalNotional(100.0).build(), "originalNotional", "leg");
        refused(() -> builder.copy().setCouponRate(0.05).build(), "couponRate", "leg");
        refused(() -> builder.copy().setInterestAtMaturity(0.05).build(), "interestAtMaturity", "leg");
        refused(() -> builder.copy().setDateAdjustment(DateAdjustments.NONE).build(), "dateAdjustment", "leg");
        refused(() -> builder.copy().setRedemptionAdjustment(DateAdjustments.NONE).build(), "redemptionAdjustment",
                "leg");
        refused(() -> builder.copy().setPaymentCalendar(Calendars.LONDON).build(), "paymentCalendar", "leg");
        refused(() -> builder.copy().setCouponFrequency(Frequency.ANNUAL).build(), "couponFrequency", "leg");
        assertThat(builder.copy().setDateAdjustment(DateAdjustments.NONE)
                .setMarket(Markets.US_TREASURY_BOND_MARKET).build().getMarket())
                .isEqualTo(Markets.US_TREASURY_BOND_MARKET);
    }

    @ParameterizedTest(name = "every {0} months")
    @ValueSource(ints = {2, 4, 9})
    @DisplayName("a given leg whose period no frequency has, where the yield is measured in periods")
    void periodOfNoFrequency(final int months) {
        final Bond.Builder treasury = Bond.builder().setMarket(Markets.US_TREASURY_BOND_MARKET).setLeg(leg(months));

        incomplete(treasury::build, "yieldBasis", "P" + months + "M");
        assertThat(treasury.copy().setYieldBasis(TestLegs.ACT_360).build().getYieldBasis())
                .isEqualTo(TestLegs.ACT_360);
        assertThat(Bond.builder().setLeg(leg(months)).build().getYieldBasis())
                .isEqualTo(Markets.DEFAULT_BOND_MARKET.getDefaultYieldBasis());
    }

    @Test
    @DisplayName("a given leg of segments that differ has no default yield basis, and one of segments alike has")
    void segmentsThatDiffer() {
        final CouponTerms coupon = TestLegs.fixed(0.04).build();
        final CouponTerms other = TestLegs.fixed(0.05).build();
        final ScheduleTerms halfYears = TestLegs.months(6).build();

        assertThat(segments(coupon, halfYears, other, halfYears).build().getYieldBasis().getFrequency())
                .isEqualTo(Frequency.SEMIANNUAL);
        incomplete(() -> segments(coupon, halfYears, other, TestLegs.months(3).build()).build(), "yieldBasis",
                START.toString(), CHANGE.toString());
        incomplete(() -> segments(coupon, halfYears, other,
                TestLegs.months(6).setRoll(RollConventions.END_OF_MONTH).build()).build(), "yieldBasis");
        incomplete(() -> segments(coupon, halfYears, TestLegs.fixed(0.05).setBasis(TestLegs.ACT_360).build(),
                halfYears).build(), "yieldBasis");
        incomplete(() -> segments(coupon, halfYears, new NoCoupon(), halfYears).build(), "yieldBasis");
        assertThat(segments(coupon, halfYears, other, TestLegs.months(3).build()).setYieldBasis(TestLegs.ACT_360)
                .build().getYieldBasis()).isEqualTo(TestLegs.ACT_360);
    }

    private static Bond.Builder segments(final CouponTerms first, final ScheduleTerms firstSchedule,
            final CouponTerms second, final ScheduleTerms secondSchedule) {
        return Bond.builder().setMarket(Markets.US_TREASURY_BOND_MARKET).setLeg(TestLegs.leg(START, MATURITY)
                .addCoupons(new CouponSegment(START, first, firstSchedule))
                .addCoupons(new CouponSegment(CHANGE, second, secondSchedule)).build());
    }

    @Test
    @DisplayName("a perpetual leg, for now")
    void perpetual() {
        final Leg perpetual = leg(6).toBuilder().setMaturity(Maturity.perpetual()).build();

        refused(() -> Bond.builder().setLeg(perpetual).build(), "maturity");
        incomplete(() -> Bond.builder().setMarket(Markets.US_TREASURY_BOND_MARKET).setLeg(perpetual).build(),
                "yieldBasis", "perpetual");
    }
}
