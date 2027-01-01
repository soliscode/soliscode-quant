/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;

import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.Rounding;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.model.IndexPath;
import com.soliscode.quant.model.PublishedIndexPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.PricingContext;
import com.soliscode.quant.pricing.PricingEngine;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

/// The parts that the tests of index-linked bonds share.
public final class Linkers {

    public static final Symbol<IndexPath> INDEX = Symbol.of("TEST CPI", IndexPath.class);

    /// The daily reference with a lag of 3 months that most markets have.
    static final InterpolatedReference DAILY = new InterpolatedReference(3, 1, MonthLength.ACTUAL);

    /// Truncated to 6 decimals and rounded to 5.
    static final Rounding SIX_THEN_FIVE = new Rounding(OptionalInt.of(6), OptionalInt.of(5), RoundingMode.HALF_UP);

    static final IndexRounding TIPS_ROUNDING = new IndexRounding(SIX_THEN_FIVE, SIX_THEN_FIVE);

    private static final InterestRateBasis ICMA = new InterestRateBasis(DayCounts.ACTUAL_ACTUAL_ICMA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);

    /// A market that discounts to scheduled dates in coupon periods, compounding the last of them too, as gilts do.
    static final BondMarket GILTS = new BondMarket.Builder(Markets.DEFAULT_BOND_MARKET)
            .setDefaultCalendar(Calendars.WEEKENDS_ONLY).setBasis(ICMA)
            .setMarketConvention(MarketConvention.builder()
                    .setDiscountTime(MarketConvention.DiscountTime.COUPON_PERIODS)
                    .setDiscountTo(MarketConvention.DiscountTo.SCHEDULED_DATE).build()).build();

    private Linkers() {
    }

    /// The indexation of a bond with a floor under its principal, at a base.
    static IndexationTerms.Builder indexation(final IndexReference reference, final IndexBase base) {
        return IndexationTerms.builder().setIndex(INDEX).setReference(reference).setBase(base)
                .setRounding(IndexRounding.NONE).setFloor(DeflationFloor.NONE)
                .setUplift(UpliftPayment.AT_REDEMPTION);
    }

    /// The index at one level for every month, and the base of 100, so that every ratio is the level over 100.
    public static IndexationTerms flat() {
        return indexation(DAILY, new IndexBase.Level(100.0)).build();
    }

    /// A scenario whose index is at one level from 2020 to 2060.
    public static Scenario at(final double level) {
        return Scenario.of(INDEX, constant(level));
    }

    /// An index of one level from 2020 on.
    public static IndexPath constant(final double level) {
        return PublishedIndexPath.of(INDEX, Map.of(YearMonth.of(2020, 1), level)).withAnnualGrowth(0.0);
    }

    /// Levels that follow one another monthly.
    static PublishedIndexPath monthly(final YearMonth first, final double... levels) {
        final Map<YearMonth, Double> months = new TreeMap<>();
        for (int i = 0; i < levels.length; i++) {
            months.put(first.plusMonths(i), levels[i]);
        }
        return PublishedIndexPath.of(INDEX, months);
    }

    static Quote yield(final Bond bond, final LocalDate settle, final double yield) {
        return new YieldQuote(yield, settle, settle, bond.getMarket());
    }

    static Quote price(final Bond bond, final LocalDate settle, final double price) {
        return new PriceQuote(price, settle, settle, bond.getMarket());
    }

    static Analysis analyze(final Bond bond, final Quote quote, final Scenario scenario,
            final Measure<?>... measures) {
        return PricingEngine.of(PricingContext.forInstrument(bond, scenario)).analyze(bond, quote, Set.of(measures));
    }

    static double value(final Bond bond, final Quote quote, final Scenario scenario, final Measure<Double> measure) {
        return analyze(bond, quote, scenario, measure).get(measure);
    }
}
