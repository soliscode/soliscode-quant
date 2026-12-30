/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.option.AmericanOptionStyle;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.OptionStyle;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.terms.BondParts;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Test for Bond.Builder")
class FixedCouponBondBuilderTest {

    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 15);

    @Test
    @DisplayName(" that it works with a minimum number of attributes")
    public void testMinimalBuild() {

        LocalDate maturityDate = SETTLE.plusYears(5);

        Bond bond = Bond.builder()
            .setFirstSettleDate(SETTLE)
            .setMaturityDate(maturityDate)
            .setAnnualRate(0.05)
            .build();

        // Instrument Fields
        assertEquals(Markets.DEFAULT_BOND_MARKET, bond.getMarket());
        assertEquals(Calendars.WEEKENDS_ONLY, bond.getCalendar());

        // Bond Fields
        assertEquals(SETTLE, bond.getFirstSettleDate());
        assertEquals(maturityDate, bond.getMaturityDate());
        assertEquals(Frequency.SEMIANNUAL, bond.getYieldBasis().getFrequency());
        assertEquals(CompoundingMethod.PERIODIC, bond.getYieldBasis().getCompounding());
        assertEquals(DayCounts.ACTUAL_ACTUAL_ISDA, bond.getYieldBasis().getDayCount());
        assertEquals(100.0, bond.getOriginalNotional());
        assertEquals(0.05, bond.getOfferingYield());
        assertEquals(100.0, bond.getOfferingPrice());

        // Coupon Bond Fields
        assertEquals(DateAdjustments.NONE, BondParts.schedule(bond).couponAdjustment());
        assertEquals(RollConventions.DEFAULT, BondParts.schedule(bond).roll());

        // Fixed Coupon Bond Fields
        assertEquals(0.05, BondParts.fixedCoupon(bond).rates().getFirst().rate());
        assertEquals(Frequency.SEMIANNUAL, BondParts.fixedCoupon(bond).basis().getFrequency());
        assertEquals(CompoundingMethod.PERIODIC, BondParts.fixedCoupon(bond).basis().getCompounding());
        assertEquals(DayCounts.ACTUAL_ACTUAL_ISDA, BondParts.fixedCoupon(bond).basis().getDayCount());
    }

    @Test
    @DisplayName(" it fails with the correct exception when not complete")
    public void testFailOnIncompleteBuild() {
        assertThrows(IncompleteBuilderException.class, () -> {
            Bond.builder().build();
        });

        assertThrows(IncompleteBuilderException.class, () -> {
            Bond.builder()
                .setMaturityDate(SETTLE.plusYears(5))
                .build();
        });

        assertThrows(IncompleteBuilderException.class, () -> {
            Bond.builder()
                .setAnnualRate(0.05)
                .build();
        });

        // Without a first settle date: until T-0028 the builder took today's.
        IncompleteBuilderException e = assertThrows(IncompleteBuilderException.class, () -> {
            Bond.builder()
                .setMaturityDate(SETTLE.plusYears(5))
                .setAnnualRate(0.05)
                .build();
        });
        assertTrue(e.getMessage().contains("first settle date"), e.getMessage());
    }

    @Test
    @DisplayName(" it can set any field for the bond")
    public void testSetAllFields() {

        LocalDate firstSettleDate = LocalDate.of(2023, 3, 1);
        LocalDate maturityDate = firstSettleDate.plusYears(5);

        Bond bond = Bond.builder()
                .setMarket(Markets.US_MUNICIPAL_BOND_MARKET)
                .setHolidayCalendar(Calendars.SIFMA_US)
                .setFirstSettleDate(firstSettleDate)
                .setMaturityDate(maturityDate)
                .setYieldDayCount(DayCounts.THIRTY_360_PSA)
                .setYieldCompounding(CompoundingMethod.CONTINUOUS)
                .setYieldFrequency(Frequency.DAILY)
                .setOriginalNotional(50.0)
                .setOfferingYield(0.04)
                .setOfferingPrice(95)
                .setDateAdjustment(DateAdjustments.FOLLOWING)
                .setRollConvention(RollConventions.END_OF_MONTH)
                .setAnnualRate(0.05)
                .setCouponFrequency(Frequency.QUARTERLY)
                .setCouponCompounding(CompoundingMethod.SIMPLE)
                .setCouponDayCount(DayCounts.THIRTY_360_ISDA)
                .build();

        // Instrument Fields
        assertEquals(Markets.US_MUNICIPAL_BOND_MARKET, bond.getMarket());
        assertEquals(Calendars.SIFMA_US, bond.getCalendar());

        // Bond Fields
        assertEquals(firstSettleDate, bond.getFirstSettleDate());
        assertEquals(maturityDate, bond.getMaturityDate());
        assertEquals(Frequency.DAILY, bond.getYieldBasis().getFrequency());
        assertEquals(CompoundingMethod.CONTINUOUS, bond.getYieldBasis().getCompounding());
        assertEquals(DayCounts.THIRTY_360_PSA, bond.getYieldBasis().getDayCount());
        assertEquals(50.0, bond.getOriginalNotional());
        assertEquals(0.04, bond.getOfferingYield());
        assertEquals(95.0, bond.getOfferingPrice());

        // Coupon Bond Fields
        assertEquals(DateAdjustments.FOLLOWING, BondParts.schedule(bond).couponAdjustment());
        assertEquals(RollConventions.END_OF_MONTH, BondParts.schedule(bond).roll());

        // Fixed Coupon Bond Fields
        assertEquals(0.05, BondParts.fixedCoupon(bond).rates().getFirst().rate());
        assertEquals(Frequency.QUARTERLY, BondParts.fixedCoupon(bond).basis().getFrequency());
        assertEquals(CompoundingMethod.SIMPLE, BondParts.fixedCoupon(bond).basis().getCompounding());
        assertEquals(DayCounts.THIRTY_360_ISDA, BondParts.fixedCoupon(bond).basis().getDayCount());
    }

    @Test
    @DisplayName(" copy includes all the fields")
    public void testCopy() {

        LocalDate firstSettleDate = LocalDate.of(2023, 3, 1);
        LocalDate maturityDate = firstSettleDate.plusYears(5);

        Bond.Builder original = Bond.builder()
                .setMarket(Markets.US_MUNICIPAL_BOND_MARKET)
                .setHolidayCalendar(Calendars.SIFMA_US)
                .setFirstSettleDate(firstSettleDate)
                .setMaturityDate(maturityDate)
                .setYieldDayCount(DayCounts.THIRTY_360_PSA)
                .setYieldCompounding(CompoundingMethod.CONTINUOUS)
                .setYieldFrequency(Frequency.DAILY)
                .setOriginalNotional(50.0)
                .setOfferingYield(0.04)
                .setOfferingPrice(95)
                .setDateAdjustment(DateAdjustments.FOLLOWING)
                .setRollConvention(RollConventions.END_OF_MONTH)
                .setAnnualRate(0.05)
                .setCouponFrequency(Frequency.ANNUAL)
                .setCouponCompounding(CompoundingMethod.SIMPLE)
                .setCouponDayCount(DayCounts.THIRTY_360_ISDA);

        Bond bond = original.copy().build();

        // Instrument Fields
        assertEquals(Markets.US_MUNICIPAL_BOND_MARKET, bond.getMarket());
       assertEquals(Calendars.SIFMA_US, bond.getCalendar());

        // Bond Fields
        assertEquals(firstSettleDate, bond.getFirstSettleDate());
        assertEquals(maturityDate, bond.getMaturityDate());
        assertEquals(Frequency.DAILY, bond.getYieldBasis().getFrequency());
        assertEquals(CompoundingMethod.CONTINUOUS, bond.getYieldBasis().getCompounding());
        assertEquals(DayCounts.THIRTY_360_PSA, bond.getYieldBasis().getDayCount());
        assertEquals(50.0, bond.getOriginalNotional());
        assertEquals(0.04, bond.getOfferingYield());
        assertEquals(95.0, bond.getOfferingPrice());

        // Coupon Bond Fields
        assertEquals(DateAdjustments.FOLLOWING, BondParts.schedule(bond).couponAdjustment());
        assertEquals(RollConventions.END_OF_MONTH, BondParts.schedule(bond).roll());

        // Fixed Coupon Bond Fields
        assertEquals(0.05, BondParts.fixedCoupon(bond).rates().getFirst().rate());
        assertEquals(Frequency.ANNUAL, BondParts.fixedCoupon(bond).basis().getFrequency());
        assertEquals(CompoundingMethod.SIMPLE, BondParts.fixedCoupon(bond).basis().getCompounding());
        assertEquals(DayCounts.THIRTY_360_ISDA, BondParts.fixedCoupon(bond).basis().getDayCount());
    }

    @Test
    @DisplayName(" can add full call options using minimal fields")
    void testAddMinimalFullCallOption() {

        Bond bond = Bond.builder()
                .setFirstSettleDate(SETTLE)
                .setMaturityDate(LocalDate.of(2055, 3, 1))
                .setAnnualRate(0.05)
                .addFullCallOption()
                    .setAmericanOptionStyle()
                        .setInitialExerciseDate(LocalDate.of(2035, 3, 1))
                        .done()
                    .done()
                .build();

        assertEquals(1, bond.getOptions().size());

        EmbeddedOption option = bond.getOptions().get(0);
        assertInstanceOf(EmbeddedFullCallOption.class, option);
        assertEquals(LocalDate.of(2035, 3, 1), option.getInitialExerciseDate());
        assertEquals(LocalDate.of(2055, 3, 1), option.getExpirationDate());
        assertEquals(false, option.isDefeased());
        assertEquals(0, option.getNoticeDays());

        OptionStyle style = option.getExerciseStyle();
        assertInstanceOf(AmericanOptionStyle.class, style);
    }

    @Test
    @DisplayName(" can add full call options using minimal fields")
    void testAddMaximalFullCallOption() {

        Bond bond = Bond.builder()
                .setFirstSettleDate(SETTLE)
                .setMaturityDate(LocalDate.of(2055, 3, 1))
                .setAnnualRate(0.05)
                .addFullCallOption()
                    .setPrice(100.0)
                    .setAmericanOptionStyle()
                        .setInitialExerciseDate(LocalDate.of(2035, 3, 1))
                        .setExpirationDate(LocalDate.of(2045, 3, 1))
                        .setNoticeDays(20)
                        .done()
                    .done()
                .build();

        assertEquals(1, bond.getOptions().size());
    }
}
