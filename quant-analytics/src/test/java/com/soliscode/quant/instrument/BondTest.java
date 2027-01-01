/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Consumer;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.cashflows.FloatingCoupon;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.model.ConstantRatePath;
import com.soliscode.quant.model.ContinuousRatePath;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.rate.FloatingRate;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.terms.BondTerms;
import com.soliscode.quant.terms.CouponPeriod;
import com.soliscode.quant.terms.CouponSegment;
import com.soliscode.quant.terms.CouponTerms;
import com.soliscode.quant.terms.Floaters;
import com.soliscode.quant.terms.FloatingLastCoupon;
import com.soliscode.quant.terms.Leg;
import com.soliscode.quant.terms.Offering;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.within;

/// The bond made from its terms, and what it answers about itself.
@DisplayName("A bond made from its terms")
class BondTest {

    private static final LocalDate START = LocalDate.of(2025, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2035, 1, 15);

    private static Bond.Builder dated() {
        return Bond.builder().setFirstSettleDate(START).setMaturityDate(MATURITY).setOfferingYield(0.04);
    }

    private static Bond fixed() {
        return dated().setCouponRate(0.05).build();
    }

    /// The bond with a second segment of coupons from 15 January 2030, each segment's last coupon on its own index.
    private static Bond twoIndices(final String first, final String second) {
        final BondTerms terms = fixed().getTerms();
        final CouponSegment segment = terms.leg().coupons().getFirst();
        final LocalDate change = LocalDate.of(2030, 1, 15);
        final Leg leg = terms.leg().toBuilder().setCoupons(List.of(
                new CouponSegment(START, new Floats(first), segment.schedule()),
                new CouponSegment(change, new Floats(second), segment.schedule()))).build();
        return Bond.of(terms.toBuilder().setLeg(leg).build());
    }

    /// Every coupon on an index.
    private record Floats(String indexKey) implements CouponTerms {

        @Override
        public InterestPayment coupon(
                final CouponPeriod period) {
            return new FloatingCoupon(new FloatingRate(
                    indexKey, 1.0, 0.0, InterestRateBases.DEFAULT, Frequency.SEMIANNUAL,
                    Optional.empty(), Optional.empty()), period.accrual(), period.exCouponDate());
        }
    }

    @Test
    @DisplayName("of gives a bond with the terms given")
    void ofTerms() {
        final BondTerms terms = fixed().getTerms();

        assertThat(Bond.of(terms).getTerms()).isSameAs(terms);
        assertThatNullPointerException().isThrownBy(() -> Bond.of(null)).withMessage("terms");
    }

    @Test
    @DisplayName("terms without a yield basis or an offering yield make a bond that says so when it is asked")
    void withoutYieldBasis() {
        final BondTerms whole = fixed().getTerms();
        final Bond bond = Bond.of(new BondTerms(whole.market(), whole.leg(), whole.options(), Optional.empty(),
                whole.priceConvention(), whole.quotation(), whole.settlementCalendar(),
                new Offering(100.0, OptionalDouble.empty())));

        assertThat(bond.getCashflows().size()).isEqualTo(21);
        assertThatIllegalStateException().isThrownBy(bond::getYieldBasis).withMessageContaining("yield basis");
        assertThatIllegalStateException().isThrownBy(bond::getOfferingYield).withMessageContaining("offering yield");
        assertThat(bond.toBuilder().build().getYieldBasis()).isEqualTo(InterestRateBases.DEFAULT);
    }

    @Test
    @DisplayName("toBuilder builds the same bond again, however it was made")
    void toBuilder() {
        final Bond note = dated().setMarket(Markets.US_MUNICIPAL_BOND_MARKET).setInterestAtMaturity(0.03).build();
        for (final Bond bond : List.of(fixed(), dated().build(), note, Bond.of(fixed().getTerms()),
                FloatingLastCoupon.of(fixed(), "index"))) {
            assertThat(bond.toBuilder().build().getTerms()).isEqualTo(bond.getTerms());
            assertThat(bond.toBuilder().copy().build().getTerms()).isEqualTo(bond.getTerms());
        }
    }

    @Test
    @DisplayName("toBuilder lets what was not set follow a new market, and keeps the offering and the note's basis")
    void toBuilderUnderAnotherMarket() {
        final Bond moved = fixed().toBuilder().setMarket(Markets.US_TREASURY_BOND_MARKET).setCouponRate(0.06)
                .build();
        assertThat(moved.getYieldBasis()).isEqualTo(dated().setMarket(Markets.US_TREASURY_BOND_MARKET)
                .setCouponRate(0.06).build().getYieldBasis());
        assertThat(moved.getOfferingYield()).isEqualTo(0.04);
        assertThat(dated().setCouponRate(0.05).build().toBuilder().setOriginalNotional(1000.0).build()
                .getOfferingPrice()).isEqualTo(100.0);

        final Bond note = dated().setInterestAtMaturity(0.03).build();
        assertThat(note.toBuilder().setMarket(Markets.US_MUNICIPAL_BOND_MARKET).build().getTerms().leg()
                .coupons().getFirst().coupon().rateBasis()).contains(InterestRateBases.DEFAULT);
    }

    @Test
    @DisplayName("a change to the builder after build() changes neither the bond nor a builder made from it")
    void builtBondIsItsOwn() {
        final Bond.Builder builder = dated().setCouponRate(0.05);
        final Bond bond = builder.build();
        builder.setCouponRate(0.07);
        bond.toBuilder().setCouponRate(0.08);

        assertThat(bond.toBuilder().getAnnualRate()).contains(0.05);
    }

    /// A coupon that takes a constant path alone, under a symbol that says so.
    private record FloatsOnConstant(Symbol<ConstantRatePath> index) implements CouponTerms {

        @Override
        public InterestPayment coupon(final CouponPeriod period) {
            return new FloatingCoupon(new FloatingRate("index", 1.0, 0.0, InterestRateBases.DEFAULT,
                    Frequency.SEMIANNUAL, Optional.empty(), Optional.empty()), period.accrual(),
                    period.exCouponDate()) {

                @Override
                public Collection<Symbol<?>> getScenarioSymbols() {
                    return List.of(index);
                }
            };
        }
    }

    @Test
    @DisplayName("an index rate of a kind that the coupons do not take is refused, naming it")
    void indexRateOfAnotherKind() {
        final BondTerms terms = fixed().getTerms();
        final CouponSegment segment = terms.leg().coupons().getFirst();
        final Bond bond = Bond.of(terms.toBuilder().setLeg(terms.leg().toBuilder().setCoupons(List.of(
                new CouponSegment(START, new FloatsOnConstant(Symbol.of("index", ConstantRatePath.class)),
                        segment.schedule()))).build()).build());
        final RatePath other = new ContinuousRatePath(years -> 0.04, START, InterestRateBases.DEFAULT);

        assertThatIllegalArgumentException().isThrownBy(() -> bond.priceFromYield(START, 0.05, other))
                .withMessageStartingWith("indexRatePath").withMessageContaining("ConstantRatePath");
    }

    @Test
    @DisplayName("the index of its coupons is known where there is one")
    void indexRate() {
        final RatePath path = new ConstantRatePath(0.04, InterestRateBases.DEFAULT, 0.5);
        final Bond one = FloatingLastCoupon.of(fixed(), "index");
        assertThat(one.getIndexRateSymbol().getKey()).isEqualTo("index");
        assertThat(twoIndices("index", "index").getIndexRateSymbol().getKey()).isEqualTo("index");

        for (final Bond other : List.of(fixed(), twoIndices("one", "two"))) {
            assertThatIllegalStateException().isThrownBy(other::getIndexRateSymbol)
                    .withMessageContaining("not one");
            assertThatIllegalArgumentException().isThrownBy(() -> other.priceFromYield(START, 0.05, path))
                    .withMessageStartingWith("indexRatePath");
        }
        assertThatNullPointerException().isThrownBy(() -> one.priceFromYield(START, 0.05, (RatePath) null))
                .withMessage("indexRatePath");
    }

    /// 100/(1 + 4%/2)^(2 x 5) = 82.034830 with five years left of the 30/360 year.
    @Test
    @DisplayName("a zero has a compound accreted value, and a bond with a coupon has none")
    void compoundAccretedValue() {
        final Bond zero = dated().setYieldDayCount(DayCounts.THIRTY_360_ISDA).build();

        assertThat(zero.maturityInYears(LocalDate.of(2030, 1, 15))).isEqualTo(5.0, within(1e-12));
        assertThat(zero.compoundAccretedValue(LocalDate.of(2030, 1, 15))).isEqualTo(82.034830, within(5e-7));
        assertThatIllegalStateException().isThrownBy(() -> fixed().compoundAccretedValue(START));
    }

    @Test
    @DisplayName("a zero in a market of half-years has the dates of its periods, and other bonds have none")
    void periodDates() {
        final Bond.Builder strip = Bond.builder().setMarket(Markets.US_TREASURY_BOND_MARKET)
                .setFirstSettleDate(LocalDate.of(2025, 3, 1)).setMaturityDate(LocalDate.of(2026, 5, 15))
                .setOfferingYield(0.04);

        assertThat(strip.build().getPeriodDates()).containsExactly(LocalDate.of(2024, 11, 15),
                LocalDate.of(2025, 5, 15), LocalDate.of(2025, 11, 15), LocalDate.of(2026, 5, 15));
        assertThat(strip.setCouponRate(0.05).build().getPeriodDates()).isEmpty();
    }

    @Test
    @DisplayName("a setting may be made by a function of the builder, since every setter returns the bond's builder")
    void settersReturnTheBuilder() {
        final Consumer<Bond.Builder> settings = builder -> builder.setCouponRate(0.05).setOriginalNotional(1000.0);
        final Bond.Builder builder = dated();
        settings.accept(builder);

        assertThat(builder.build().getOriginalNotional()).isEqualTo(1000.0);
        assertThat(builder.build().hasOptions()).isFalse();
    }

    /// What a bond is worth on a trade date by each of its methods that take one.
    private static List<Double> byTradeDate(final Bond bond, final LocalDate trade) {
        final ZeroRateCurve curve = Floaters.curve(START, 0.03, 0.05);
        final Scenario scenario = Scenario.of(bond.getMarket().getDiscountCurveSymbol(), curve);
        final Set<Measure<Double>> value = Set.of(Measures.PRESENT_VALUE);
        final Set<Measure<Double>> yield = Set.of(Measures.YIELD);
        return List.of(bond.presentValue(trade, scenario), bond.presentValueFromPrice(trade, 99.0),
                bond.presentValueFromYield(trade, 0.04), bond.presentValueFromZSpread(trade, 0.01, curve),
                bond.priceFromYield(0.04, trade), bond.priceFromZSpread(trade, 0.01, curve),
                bond.yieldFromPrice(trade, 99.0), bond.zSpreadFromPrice(trade, 99.0, curve),
                bond.analyzeFromYield(trade, 0.04, value).get(Measures.PRESENT_VALUE),
                bond.analyzeFromPrice(trade, 99.0, yield).get(Measures.YIELD),
                bond.analyzeFromZSpread(trade, 0.01, curve, value).get(Measures.PRESENT_VALUE));
    }

    /// The same, where the coupons are on an index.
    private static List<Double> byTradeDateOnAnIndex(final Bond bond, final LocalDate trade) {
        final ZeroRateCurve curve = Floaters.curve(START, 0.03, 0.05);
        final RatePath index = new ConstantRatePath(0.05, InterestRateBases.DEFAULT, 0.5);
        final Set<Measure<Double>> value = Set.of(Measures.PRESENT_VALUE);
        final Set<Measure<Double>> yield = Set.of(Measures.YIELD);
        return List.of(bond.presentValueFromPrice(trade, 99.0, index), bond.presentValueFromYield(trade, 0.04, index),
                bond.presentValueFromZSpread(trade, 0.01, curve, index), bond.priceFromYield(trade, 0.04, index),
                bond.priceFromZSpread(trade, 0.01, curve, index), bond.yieldFromPrice(trade, 99.0, index),
                bond.zSpreadFromPrice(trade, 99.0, curve, index),
                bond.analyzeFromPrice(trade, 99.0, index, yield).get(Measures.YIELD),
                bond.analyzeFromYield(trade, 0.04, index, value).get(Measures.PRESENT_VALUE));
    }

    @Test
    @DisplayName("a method that takes a trade date settles on the bond's own calendar, and not before its first date")
    void settlesAsTheBondDoes() {
        // Tokyo is closed from Monday 4 to Wednesday 6 May 2026, so a trade of Friday settles on Thursday 7 May, as one
        // of Wednesday does on weekdays alone.
        final LocalDate friday = LocalDate.of(2026, 5, 1);
        final LocalDate wednesday = LocalDate.of(2026, 5, 6);
        final Bond weekdays = fixed().toBuilder().setSettlementCalendar(Calendars.WEEKENDS_ONLY).build();
        final Bond tokyo = weekdays.toBuilder().setSettlementCalendar(Calendars.TOKYO).build();
        final int delay = weekdays.getMarket().getSettleDelay(friday);
        final LocalDate same = Calendars.WEEKENDS_ONLY.minusBusinessDays(tokyo.settleDate(friday), delay);
        assertThat(tokyo.settleDate(friday)).isAfter(wednesday).isEqualTo(weekdays.settleDate(same));

        assertThat(byTradeDate(tokyo, friday)).isEqualTo(byTradeDate(weekdays, same));
        assertThat(byTradeDateOnAnIndex(FloatingLastCoupon.of(tokyo, "index"), friday))
                .isEqualTo(byTradeDateOnAnIndex(FloatingLastCoupon.of(weekdays, "index"), same));

        // A trade before the first settle date settles on it, as one a settlement earlier does.
        final LocalDate issued = Calendars.WEEKENDS_ONLY.minusBusinessDays(START, delay);
        assertThat(byTradeDate(weekdays, START.minusDays(20))).isEqualTo(byTradeDate(weekdays, issued));
    }
}
