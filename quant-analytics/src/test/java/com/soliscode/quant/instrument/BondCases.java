/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.CustomBondMarket;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.AmericanOptionStyle;
import com.soliscode.quant.option.BermudanOptionStyle;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedPutOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.terms.catalog.BondTypes;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

/// A bond for each way that the bond classes of before #94 could be built, for [BondFiguresTest].
final class BondCases {

    private static final LocalDate START = LocalDate.of(2025, 3, 1);
    private static final LocalDate MATURITY = LocalDate.of(2032, 3, 1);
    private static final LocalDate MID_MONTH = LocalDate.of(2032, 5, 15);
    private static final LocalDate MONTH_END = LocalDate.of(2032, 8, 31);
    private static final LocalDate NOTE_MATURITY = LocalDate.of(2026, 6, 15);

    private static final InterestRateBasis WITH_FINAL_PERIOD = new InterestRateBasis(DayCounts.ACTUAL_365_FIXED,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL, new InterestRateBasis(DayCounts.ACTUAL_360,
                    CompoundingMethod.SIMPLE, Frequency.SEMIANNUAL));

    private static final Map<String, BondMarket> MARKETS = markets();

    private BondCases() {
    }

    private static Map<String, BondMarket> markets() {
        final Map<String, BondMarket> markets = new LinkedHashMap<>();
        markets.put("default", Markets.DEFAULT_BOND_MARKET);
        markets.put("treasury", Markets.US_TREASURY_BOND_MARKET);
        markets.put("corporate", Markets.US_CORPORATE_BOND_MARKET);
        markets.put("agency", Markets.US_AGENCY_BOND_MARKET);
        markets.put("municipal", Markets.US_MUNICIPAL_BOND_MARKET);
        markets.put("treasury by year fraction", CustomBondMarket.builder(Markets.US_TREASURY_BOND_MARKET)
                .setMarketConvention(MarketConvention.builder()
                        .setDiscountTime(MarketConvention.DiscountTime.YEAR_FRACTION)
                        .setAccrualByCouponPeriodFraction().build()).build());
        return markets;
    }

    private static Bond.Builder fixed() {
        return Bond.builder().setFirstSettleDate(START).setMaturityDate(MATURITY).setAnnualRate(0.05);
    }

    private static Bond.Builder zero() {
        return Bond.builder().setFirstSettleDate(START).setMaturityDate(MATURITY).setOfferingYield(0.04);
    }

    private static Bond.Builder note() {
        return Bond.builder().setFirstSettleDate(START).setMaturityDate(NOTE_MATURITY).setInterestAtMaturity(0.04)
                .setOfferingYield(0.04);
    }

    /// Returns three trade dates of a bond: near its start, half-way, and in its last coupon period.
    static List<LocalDate> trades(final Bond bond) {
        final long days = ChronoUnit.DAYS.between(bond.getFirstSettleDate(), bond.getMaturityDate());
        return List.of(bond.getFirstSettleDate().plusDays(40), bond.getFirstSettleDate().plusDays(days / 2),
                bond.getMaturityDate().minusDays(45));
    }

    /// Returns a scenario with a rising discount curve from the trade date and a volatility of 10%.
    static Scenario scenario(final Bond bond, final LocalDate trade) {
        return Scenario.builder()
                .addFactor(bond.getMarket().getDiscountCurveSymbol(), new ZeroRateCurve.Builder().setBaseDate(trade)
                        .setBasis(InterestRateBases.DEFAULT).addPoint(0.5, 0.03).addPoint(12.0, 0.045).build())
                .addFactor(bond.getMarket().getVolatilitySymbol(), new ConstantFactorPath<>(0.1)).build();
    }

    /// Returns the bonds by name, in order.
    static Map<String, Bond> bonds() {
        final Map<String, Bond> bonds = new LinkedHashMap<>();
        MARKETS.forEach((name, market) -> {
            bonds.put(name + ", coupon", fixed().setMarket(market).build());
            bonds.put(name + ", mid-month, irregular first period", fixed().setMarket(market)
                    .setMaturityDate(MID_MONTH).build());
            bonds.put(name + ", month end", fixed().setMarket(market).setMaturityDate(MONTH_END)
                    .setRollConvention(RollConventions.END_OF_MONTH).build());
            bonds.put(name + ", annual coupon", fixed().setMarket(market).setCouponFrequency(Frequency.ANNUAL)
                    .build());
            bonds.put(name + ", weekly coupon", fixed().setMarket(market).setMaturityDate(NOTE_MATURITY)
                    .setCouponFrequency(Frequency.WEEKLY)
                    .setCouponDayCount(DayCounts.ACTUAL_ACTUAL_ISDA).build());
            bonds.put(name + ", long last coupon", fixed().setMarket(market)
                    .setMaturityDate(LocalDate.of(2032, 5, 1)).setLastRegularDate(LocalDate.of(2031, 9, 1)).build());
            bonds.put(name + ", long first coupon", fixed().setMarket(market)
                    .setMaturityDate(LocalDate.of(2032, 11, 1)).setFirstRegularDate(LocalDate.of(2025, 11, 1))
                    .build());
            bonds.put(name + ", coupon day count given", fixed().setMarket(market)
                    .setCouponDayCount(DayCounts.ACTUAL_365_FIXED).build());
            bonds.put(name + ", yield frequency given", fixed().setMarket(market)
                    .setYieldFrequency(Frequency.ANNUAL).build());
            bonds.put(name + ", callable", fixed().setMarket(market).addOption(new EmbeddedFullCallOption(101.0,
                    new AmericanOptionStyle(LocalDate.of(2028, 3, 1), MATURITY, 30), false)).build());
            bonds.put(name + ", zero", zero().setMarket(market).build());
            bonds.put(name + ", bill", zero().setMarket(market).setMaturityDate(LocalDate.of(2025, 8, 28)).build());
            bonds.put(name + ", zero on a given basis", zero().setMarket(market).setYieldBasis(WITH_FINAL_PERIOD)
                    .build());
            bonds.put(name + ", callable zero", zero().setMarket(market).addOption(new EmbeddedFullCallOption(90.0,
                    new BermudanOptionStyle(List.of(LocalDate.of(2029, 3, 1), LocalDate.of(2030, 3, 1)), 0), false))
                    .build());
            bonds.put(name + ", interest at maturity", note().setMarket(market).build());
            bonds.put(name + ", interest at maturity on a given basis", note().setMarket(market)
                    .setMaturityInterestDayCount(DayCounts.ACTUAL_360)
                    .setMaturityInterestCompounding(CompoundingMethod.PERIODIC)
                    .setMaturityInterestFrequency(Frequency.QUARTERLY).build());
        });
        bonds.put("simple coupon compounding", fixed().setCouponCompounding(CompoundingMethod.SIMPLE).build());
        bonds.put("continuous coupon compounding", fixed().setCouponCompounding(CompoundingMethod.CONTINUOUS)
                .build());
        bonds.put("coupon rate basis given", fixed().setMarket(Markets.US_TREASURY_BOND_MARKET)
                .setCouponRateBasis(WITH_FINAL_PERIOD).build());
        bonds.put("one basis for both", fixed().setMarket(Markets.US_CORPORATE_BOND_MARKET)
                .setBasis(WITH_FINAL_PERIOD).build());
        bonds.put("yield compounding given", fixed().setMarket(Markets.US_MUNICIPAL_BOND_MARKET)
                .setYieldCompounding(CompoundingMethod.CONTINUOUS).build());
        bonds.put("yield day count given", fixed().setMarket(Markets.US_TREASURY_BOND_MARKET)
                .setYieldDayCount(DayCounts.ACTUAL_365_FIXED).build());
        bonds.put("notional, offering, calendar and adjustment given", fixed().setOriginalNotional(1000.0)
                .setOfferingPrice(990.0).setOfferingYield(0.0512).setHolidayCalendar(Calendars.SIFMA_US)
                .setDateAdjustment(DateAdjustments.MODIFIED_FOLLOWING).build());
        bonds.put("dirty price", fixed().setPriceConvention(PriceConvention.DIRTY_PRICE).build());
        bonds.put("putable", fixed().addOption(new EmbeddedPutOption(100.0,
                new EuropeanOptionStyle(LocalDate.of(2029, 3, 1), 15), false)).build());
        bonds.put("market set last", fixed().setCouponFrequency(Frequency.QUARTERLY)
                .setYieldDayCount(DayCounts.ACTUAL_360).setMarket(Markets.US_MUNICIPAL_BOND_MARKET).build());
        bonds.put("market set last, interest at maturity", note().setMaturityInterestDayCount(DayCounts.ACTUAL_360)
                .setMarket(Markets.US_TREASURY_BOND_MARKET).build());
        bonds.put("copy with another rate and notional", fixed().setMarket(Markets.US_TREASURY_BOND_MARKET).build()
                .toBuilder().setAnnualRate(0.03).setOriginalNotional(250.0).build());
        bonds.put("copy in another market", fixed().setMarket(Markets.US_TREASURY_BOND_MARKET).build()
                .toBuilder().setMarket(Markets.US_CORPORATE_BOND_MARKET).build());
        bonds.put("copy of a zero with another notional", zero().setMarket(Markets.US_TREASURY_BOND_MARKET).build()
                .toBuilder().setOriginalNotional(1000.0).build());
        bonds.put("copy of interest at maturity in another market", note().build()
                .toBuilder().setMarket(Markets.US_MUNICIPAL_BOND_MARKET).build());
        bonds.put("municipal type", Bond.builder(BondTypes.US_MUNICIPAL).setFirstSettleDate(START)
                .setMaturityDate(MATURITY).setAnnualRate(0.05).build());
        bonds.put("municipal note type", Bond.builder(BondTypes.US_MUNICIPAL_NOTE).setFirstSettleDate(START)
                .setMaturityDate(NOTE_MATURITY).setInterestAtMaturity(0.04).build());
        bonds.put("municipal zero type", Bond.builder(BondTypes.US_MUNICIPAL_ZERO).setFirstSettleDate(START)
                .setMaturityDate(MATURITY).setOfferingYield(0.04).build());
        return bonds;
    }
}
