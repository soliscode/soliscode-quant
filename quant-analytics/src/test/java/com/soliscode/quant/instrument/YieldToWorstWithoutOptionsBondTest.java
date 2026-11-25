/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.instrument.us.municipal.MunicipalNote;
import com.soliscode.quant.instrument.us.municipal.MunicipalZeroCouponBond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.CustomBondMarket;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PricingContext;
import com.soliscode.quant.pricing.TestEngines;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// A bond without options has no redemption but maturity, so its yield to worst is its yield to maturity (F-006 design
/// section 12.4, #49): every yield-to-worst measure gives what its yield-to-maturity measure gives, the same
/// redemption included (`YIELD_TO_WORST`, `WORST_DATE` and `WORST_PRICE` against `YIELD`, `REDEMPTION_DATE` and
/// `REDEMPTION_PRICE`; since #74 the bond's methods are the engine's measures). The bond
/// types are `FixedCouponBond`, `InterestAtMaturityBond`, `ZeroCouponBond`, `MunicipalNote` and
/// `MunicipalZeroCouponBond`, in three markets:
/// - the default market (`PAYMENT_DATE`, no date adjustment);
/// - the default market on SIFMA's calendar paying on the following business day, the maturity on Independence Day,
///   Wednesday 4 July 2029, so the date discounted to is the payment date, 5 July (5 U.S.C. 6103);
/// - the US municipal market (`SCHEDULED_DATE`, a final-period basis, MSRB Rule G-33).
///
/// Each is settled before its final coupon period and in it, where the final-period basis applies (F-006 design
/// section 3.2). This is a test of agreement between two of the library's paths, which section 12.4 says agree, not
/// against an independent figure; the yield-to-maturity methods are checked against independent figures in their own
/// tests (`MaturityOnHolidayBondTest`, `MarketConventionBondTest`).
///
/// Tolerances: 1e-10, a price or a yield the two paths compute from the same walk.
@DisplayName("A bond without options gives its yield to maturity as its yield to worst")
class YieldToWorstWithoutOptionsBondTest {

    private static final double TOLERANCE = 1e-10;

    private static final LocalDate HOLIDAY = LocalDate.of(2029, 7, 4);

    private static final BondMarket PAYMENT_DATED = CustomBondMarket.builder(Markets.DEFAULT_BOND_MARKET)
        .setName("Default, SIFMA, following")
        .setDefaultCalendar(Calendars.SIFMA_US)
        .setDateAdjustment(DateAdjustments.FOLLOWING)
        .build();

    private static final List<BondMarket> MARKETS = List.of(Markets.DEFAULT_BOND_MARKET, PAYMENT_DATED,
        Markets.US_MUNICIPAL_BOND_MARKET);

    /// A basis other than every bond's own, for the overload that states the yield in another basis.
    private static final InterestRateBasis ANNUAL = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
        CompoundingMethod.PERIODIC, Frequency.ANNUAL);

    private static final double YIELD = 0.045;

    static Stream<Arguments> bonds() {
        final List<Arguments> bonds = new ArrayList<>();
        // Before the final period, and in it (from 4 January 2029).
        final List<LocalDate> couponSettles = List.of(LocalDate.of(2026, 10, 5), LocalDate.of(2029, 3, 5));
        final List<LocalDate> zeroSettles = List.of(LocalDate.of(2026, 1, 5), LocalDate.of(2029, 3, 5));
        final List<LocalDate> noteSettles = List.of(LocalDate.of(2028, 10, 5), LocalDate.of(2029, 5, 7));
        for (final BondMarket market : MARKETS) {
            final Bond coupon = FixedCouponBond.builder().setMarket(market).setFirstSettleDate(LocalDate.of(2026, 7, 5))
                .setMaturityDate(HOLIDAY).setAnnualRate(0.05).build();
            final Bond note = InterestAtMaturityBond.newBuilder().setMarket(market)
                .setFirstSettleDate(LocalDate.of(2028, 7, 5)).setMaturityDate(HOLIDAY).setAnnualRate(0.04)
                .setOfferingYield(0.04).build();
            final Bond zero = ZeroCouponBond.newBuilder().setMarket(market).setFirstSettleDate(LocalDate.of(2019, 7, 5))
                .setMaturityDate(HOLIDAY).setOfferingYield(0.04).build();
            for (int i = 0; i < 2; i++) {
                bonds.add(Arguments.of(coupon, couponSettles.get(i)));
                bonds.add(Arguments.of(note, noteSettles.get(i)));
                bonds.add(Arguments.of(zero, zeroSettles.get(i)));
            }
        }
        final Bond municipalNote = MunicipalNote.builder().setFirstSettleDate(LocalDate.of(2028, 7, 5))
            .setMaturityDate(HOLIDAY).setAnnualRate(0.04).build();
        final Bond municipalZero = MunicipalZeroCouponBond.builder().setFirstSettleDate(LocalDate.of(2019, 7, 5))
            .setMaturityDate(HOLIDAY).setOfferingYield(0.04).build();
        for (int i = 0; i < 2; i++) {
            bonds.add(Arguments.of(municipalNote, noteSettles.get(i)));
            bonds.add(Arguments.of(municipalZero, zeroSettles.get(i)));
        }
        return bonds.stream();
    }

    private static YieldQuote yieldQuote(final Bond bond, final LocalDate settle) {
        return new YieldQuote(YIELD, settle.minusDays(1), settle, bond.getMarket());
    }

    private static PriceQuote priceQuote(final Bond bond, final LocalDate settle) {
        return new PriceQuote(bond.priceFromQuote(yieldQuote(bond, settle), Scenario.empty()), settle.minusDays(1),
            settle, bond.getMarket());
    }

    /// The yield measures and the yield to worst's, from one analysis: the same redemption and value from both.
    private static void assertSameRedemption(final Analysis analysis, final Measure<Double> yield,
            final Measure<Double> toWorst) {
        assertEquals(analysis.getDouble(yield), analysis.getDouble(toWorst), TOLERANCE);
        assertEquals(analysis.get(Measures.REDEMPTION_DATE), analysis.get(Measures.WORST_DATE));
        assertEquals(analysis.getDouble(Measures.REDEMPTION_PRICE), analysis.getDouble(Measures.WORST_PRICE),
            TOLERANCE);
    }

    private static Analysis yieldsAndRedemptions(final PricingContext context, final Bond bond, final Quote quote) {
        return TestEngines.analyze(context, bond, quote, Measures.PRICE, Measures.PRESENT_VALUE, Measures.YIELD,
            Measures.YIELD_TO_WORST, Measures.REDEMPTION_DATE, Measures.WORST_DATE, Measures.REDEMPTION_PRICE,
            Measures.WORST_PRICE);
    }

    @ParameterizedTest(name = "{0} settled {1}")
    @MethodSource("bonds")
    @DisplayName("the price from a yield to worst is the price from the yield to maturity")
    void priceFromYieldToWorst(final Bond bond, final LocalDate settle) {
        // The price from a yield to worst is the price under ONLY_OPTIMAL_CALLS (F-001 design section 11).
        final YieldQuote quote = yieldQuote(bond, settle);
        final PricingContext toWorst = TestEngines.withConvention(bond, Scenario.empty(),
            OptionConventions.ONLY_OPTIMAL_CALLS);
        assertEquals(bond.priceFromQuote(quote, Scenario.empty()),
            TestEngines.value(toWorst, bond, quote, Measures.PRICE), TOLERANCE);
        final Analysis toMaturity = yieldsAndRedemptions(PricingContext.forInstrument(bond, Scenario.empty()), bond,
            quote);
        final Analysis worst = yieldsAndRedemptions(toWorst, bond, quote);
        assertEquals(toMaturity.getDouble(Measures.PRESENT_VALUE), worst.getDouble(Measures.PRESENT_VALUE),
            TOLERANCE);
        // From a yield quote the yield to worst is solved from the present value, so only the redemptions compare.
        assertEquals(worst.get(Measures.REDEMPTION_DATE), worst.get(Measures.WORST_DATE));
        assertEquals(worst.getDouble(Measures.REDEMPTION_PRICE), worst.getDouble(Measures.WORST_PRICE), TOLERANCE);
    }

    @ParameterizedTest(name = "{0} settled {1}")
    @MethodSource("bonds")
    @DisplayName("a yield to worst from a price is the yield to maturity")
    void yieldToWorstFromPrice(final Bond bond, final LocalDate settle) {
        final PriceQuote quote = priceQuote(bond, settle);
        assertEquals(bond.yieldFromQuote(quote, Scenario.empty()),
            bond.yieldToWorstFromQuote(quote, Scenario.empty()), TOLERANCE);
        assertSameRedemption(yieldsAndRedemptions(PricingContext.forInstrument(bond, Scenario.empty()), bond, quote),
            Measures.YIELD, Measures.YIELD_TO_WORST);
    }

    @ParameterizedTest(name = "{0} settled {1}")
    @MethodSource("bonds")
    @DisplayName("a yield to worst solved with the caller's solver configuration is the yield to maturity")
    void yieldToWorstFromPriceWithSolverConfig(final Bond bond, final LocalDate settle) {
        final PriceQuote quote = priceQuote(bond, settle);
        final SolverConfig config = new SolverConfig(1e-12, 100, -0.5, 1.0);
        assertSameRedemption(yieldsAndRedemptions(TestEngines.withYieldSolver(bond, Scenario.empty(), config), bond,
            quote), Measures.YIELD, Measures.YIELD_TO_WORST);
    }

    @ParameterizedTest(name = "{0} settled {1}")
    @MethodSource("bonds")
    @DisplayName("a yield to worst stated in another basis is the yield to maturity in that basis")
    void yieldToWorstFromPriceInBasis(final Bond bond, final LocalDate settle) {
        final PriceQuote quote = priceQuote(bond, settle);
        final Analysis analysis = bond.analyze(quote, Set.of(Measures.yield(ANNUAL), Measures.yieldToWorst(ANNUAL)),
            Scenario.empty());
        assertEquals(analysis.getDouble(Measures.yield(ANNUAL)), analysis.getDouble(Measures.yieldToWorst(ANNUAL)),
            TOLERANCE);
    }
}
