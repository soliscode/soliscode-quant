/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.calc.CashflowOASCalculations;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.DefaultBondMarket;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.OASQuote;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.ZSpreadQuote;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.option.BermudanOptionStyle;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.TestEngines;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// A bond's OAS methods value on the curve and volatility the quote names (#57). Since #74 the bond's OAS-named
/// methods are gone: what they valued on the lattice for every bond is `analyze` under `LatticeModel.bdt(Scope.ALL)`
/// ([#onLattice]), and the quote analytics are the facade's (F-001 design sections 11 and 22.6).
///
/// An [OASQuote] names a discount curve and a volatility; the lattice is built from them when the scenario holds
/// none. A lattice the scenario holds is read under the quote's market's `getDiscountLatticeSymbol()` when the
/// quote names that market's discount curve, and under the key of any other curve it names (`Symbol.of(key,
/// RateLattice.class)`, as that method keys it by default). A quote that names no curve or volatility, such as a
/// [PriceQuote], takes them from its market, and a [ZSpreadQuote] names a curve and takes its volatility from its
/// market: the user's decisions on #57, in agreement with #53's rule for the z-spread. Until #57 every OAS method
/// read the bond's market's symbols, whatever the quote named.
///
/// The bond is [OASScenarioLatticeBondTest]'s: 5% semiannual coupons on 100 from 15 January 2025 to 15 January
/// 2028, on the 30/360 day count of ISDA 2006 section 4.16(f), traded on Friday 13 March 2026 and settled on Monday
/// 16 March. Every quote names that settlement date. The bond's market's curve is flat at 6%, and the curve the
/// quotes name is flat at 4%, both at zero volatility. At zero volatility the lattice discounts as its curve does
/// (F-007 R-09), so at a zero OAS the bond is worth, on the 4% curve, its buyer's cash flows, 2.5 at 119, 299 and 479
/// days (30/360) and 102.5 at 659, discounted: 2.5 × (1.02^(−238/360) + 1.02^(−598/360) + 1.02^(−958/360)) + 102.5 ×
/// 1.02^(−1318/360) = 102.5900298258584520682823048295534116300, worked outside the code in Python's `decimal` to 50
/// digits ([OASScenarioLatticeBondTest]). On the 6% curve it is some 3.5 lower.
@DisplayName("A bond's OAS methods value on the curve and volatility the quote names")
class OASQuoteCurveAndVolatilityTest {

    private static final double OAS_TOLERANCE = BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG.getAccuracy();

    /// A present value at a given OAS against the hand figure: the lattice's calibration, at 1e-12 (F-007 R-07), and
    /// rounding.
    private static final double PV_TOLERANCE = 1e-9;

    /// A price from a solved OAS against the price solved from: under 1.84 years × 110 ≈ 200 per unit of OAS, times
    /// the solver's accuracy ([OASScenarioLatticeBondTest]).
    private static final double SOLVED_PRICE_TOLERANCE = 2e-3;

    private static final double HAND_PV_AT_FOUR = 102.5900298258584520682823048295534116300;

    private static final InterestRateBasis BASIS = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
    private static final LocalDate TRADE = LocalDate.of(2026, 3, 13);
    private static final LocalDate SETTLE = LocalDate.of(2026, 3, 16);

    /// A curve and a volatility the bond's market does not name.
    private static final Symbol<ZeroRateCurve> OTHER_CURVE = Symbol.of("T-0057 Other Discount", ZeroRateCurve.class);
    private static final Symbol<FactorPath<Double>> OTHER_VOLATILITY =
            Symbol.ofGenericType("T-0057 Other Vol", FactorPath.class);
    private static final Symbol<RateLattice> OTHER_LATTICE = Symbol.of(OTHER_CURVE.getKey(), RateLattice.class);

    /// A market other than the bond's, for the quotes that name no curve or volatility.
    private static final Market OTHER_MARKET = Markets.US_CORPORATE_BOND_MARKET;

    private static FixedCouponBond bond() {
        return FixedCouponBond.builder()
                .setMarket(Markets.DEFAULT_BOND_MARKET.withBasis(BASIS))
                .setBasis(BASIS)
                .setFirstSettleDate(LocalDate.of(2025, 1, 15))
                .setMaturityDate(LocalDate.of(2028, 1, 15))
                .setAnnualRate(0.05)
                .build();
    }

    private static ZeroRateCurve flat(final double rate) {
        return new ZeroRateCurve.Builder().setBaseDate(SETTLE).setBasis(BASIS).addPoint(0.25, rate)
                .addPoint(30.0, rate).build();
    }

    private static RateLattice lattice(final FixedCouponBond bond, final ZeroRateCurve curve) {
        return CashflowOASCalculations.lattice(bond.getCashflows(), TRADE, SETTLE, bond.getOptions(),
                bond.getOptionConvention(), Scenario.empty(), curve, new ConstantFactorPath<>(0.0));
    }

    /// The bond's market's curve flat at 6%. No volatility is held under the bond's market's symbol, so a method
    /// that reads it is refused for want of it.
    private static Scenario bondMarketCurve(final FixedCouponBond bond) {
        return Scenario.empty().overrideFactor(bond.getMarket().getDiscountCurveSymbol(), flat(0.06));
    }

    /// An analysis on the lattice for every bond, as the bond's methods named for an OAS valued (F-001 design
    /// section 11: `LatticeModel.bdt(Scope.ALL)`).
    private static Analysis onLattice(final FixedCouponBond bond, final Quote quote, final Scenario scenario,
            final Measure<?>... measures) {
        return TestEngines.analyze(TestEngines.onLattice(bond, scenario), bond, quote, measures);
    }

    private static OASQuote otherOAS(final double oas, final FixedCouponBond bond) {
        return new OASQuote(oas, OTHER_CURVE, OTHER_VOLATILITY, TRADE, SETTLE, bond.getMarket());
    }

    @Test
    @DisplayName("an OAS quote is valued on the curve and volatility it names when the scenario holds no lattice")
    void quoteCurveAndVolatility() {
        final FixedCouponBond bond = bond();
        final ZeroRateCurve curve = flat(0.04);
        final FactorPath<Double> volatility = new ConstantFactorPath<>(0.0);
        final Scenario scenario = bondMarketCurve(bond).overrideFactor(OTHER_CURVE, curve)
                .overrideFactor(OTHER_VOLATILITY, volatility);
        final OASQuote quote = otherOAS(0.0, bond);

        final Analysis analysis = onLattice(bond, quote, scenario, Measures.PRESENT_VALUE, Measures.PRICE);
        assertEquals(HAND_PV_AT_FOUR, analysis.getDouble(Measures.PRESENT_VALUE), PV_TOLERANCE);
        assertSame(curve, analysis.getCurve().orElseThrow());
        assertSame(volatility, analysis.getVolatility().orElseThrow());
        // The price is the present value less the accrued interest, the default market's clean price.
        assertEquals(analysis.getDouble(Measures.PRESENT_VALUE) - bond.accruedInterest(SETTLE, scenario),
                analysis.getDouble(Measures.PRICE), PV_TOLERANCE);
    }

    @Test
    @DisplayName("a lattice the scenario holds is read under the curve key the OAS quote names")
    void heldLatticeUnderQuoteCurveKey() {
        final FixedCouponBond bond = bond();
        final RateLattice lattice = lattice(bond, flat(0.04));
        final Scenario scenario = bondMarketCurve(bond)
                .overrideFactor(bond.getMarket().getDiscountLatticeSymbol(), lattice(bond, flat(0.06)))
                .overrideFactor(OTHER_LATTICE, lattice);
        final OASQuote quote = otherOAS(0.0, bond);

        final Analysis analysis = onLattice(bond, quote, scenario, Measures.PRESENT_VALUE);
        assertEquals(HAND_PV_AT_FOUR, analysis.getDouble(Measures.PRESENT_VALUE), PV_TOLERANCE);
        assertSame(lattice.getRateCurve(), analysis.getCurve().orElseThrow());
    }

    @Test
    @DisplayName("an OAS quote on the bond's market still reads the market's lattice, curve and volatility")
    void marketQuoteUnchanged() {
        final FixedCouponBond bond = bond();
        final Scenario scenario = Scenario.empty()
                .overrideFactor(bond.getMarket().getDiscountCurveSymbol(), flat(0.04))
                .overrideFactor(bond.getMarket().getVolatilitySymbol(), new ConstantFactorPath<>(0.0));
        final OASQuote quote = new OASQuote(0.0, bond.getMarket().getDiscountCurveSymbol(),
                bond.getMarket().getVolatilitySymbol(), TRADE, SETTLE, bond.getMarket());

        assertEquals(HAND_PV_AT_FOUR, onLattice(bond, quote, scenario, Measures.PRESENT_VALUE)
                .getDouble(Measures.PRESENT_VALUE), PV_TOLERANCE);
    }

    @Test
    @DisplayName("a quote on its market's curve reads a held lattice under the market's own discount-lattice symbol")
    void marketLatticeSymbolOverride() {
        final Symbol<RateLattice> shared = Symbol.of("T-0057 Shared Lattice", RateLattice.class);
        final BondMarket market = new DefaultBondMarket() {
            @Override
            public Symbol<RateLattice> getDiscountLatticeSymbol() {
                return shared;
            }
        };
        final FixedCouponBond bond = FixedCouponBond.builder()
                .setMarket(market)
                .setBasis(BASIS)
                .setFirstSettleDate(LocalDate.of(2025, 1, 15))
                .setMaturityDate(LocalDate.of(2028, 1, 15))
                .setAnnualRate(0.05)
                .build();
        final RateLattice lattice = lattice(bond, flat(0.04));
        final Scenario scenario = Scenario.empty().overrideFactor(shared, lattice);
        final OASQuote quote = new OASQuote(0.0, market.getDiscountCurveSymbol(), market.getVolatilitySymbol(), TRADE,
                SETTLE, market);

        final Analysis analysis = onLattice(bond, quote, scenario, Measures.PRESENT_VALUE, Measures.PRICE);
        assertEquals(HAND_PV_AT_FOUR, analysis.getDouble(Measures.PRESENT_VALUE), PV_TOLERANCE);
        final double price = analysis.getDouble(Measures.PRICE);
        assertEquals(0.0, onLattice(bond, new PriceQuote(price, TRADE, SETTLE, market), scenario, Measures.OAS)
                .getDouble(Measures.OAS), OAS_TOLERANCE);
    }

    @Test
    @DisplayName("a price quote's OAS is solved on its market's curve and volatility, and round-trips through them")
    void priceQuoteOnItsMarket() {
        final FixedCouponBond bond = bond();
        assertNotEquals(bond.getMarket().getDiscountCurveSymbol(), OTHER_MARKET.getDiscountCurveSymbol());
        final Scenario scenario = bondMarketCurve(bond)
                .overrideFactor(bond.getMarket().getVolatilitySymbol(), new ConstantFactorPath<>(0.0))
                .overrideFactor(OTHER_MARKET.getDiscountCurveSymbol(), flat(0.04))
                .overrideFactor(OTHER_MARKET.getVolatilitySymbol(), new ConstantFactorPath<>(0.0));
        final OASQuote zero = new OASQuote(0.0, OTHER_MARKET.getDiscountCurveSymbol(),
                OTHER_MARKET.getVolatilitySymbol(), TRADE, SETTLE, OTHER_MARKET);

        final Analysis atZero = onLattice(bond, zero, scenario, Measures.PRESENT_VALUE, Measures.PRICE);
        assertEquals(HAND_PV_AT_FOUR, atZero.getDouble(Measures.PRESENT_VALUE), PV_TOLERANCE);
        final PriceQuote price = new PriceQuote(atZero.getDouble(Measures.PRICE), TRADE, SETTLE, OTHER_MARKET);
        assertEquals(0.0, onLattice(bond, price, scenario, Measures.OAS).getDouble(Measures.OAS), OAS_TOLERANCE);

        final double oas = onLattice(bond, new PriceQuote(101.0, TRADE, SETTLE, OTHER_MARKET), scenario,
                Measures.OAS).getDouble(Measures.OAS);
        assertEquals(101.0, onLattice(bond, new OASQuote(oas, OTHER_MARKET.getDiscountCurveSymbol(),
                OTHER_MARKET.getVolatilitySymbol(), TRADE, SETTLE, OTHER_MARKET), scenario, Measures.PRICE)
                .getDouble(Measures.PRICE), SOLVED_PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("a price quote's OAS reads a held lattice under its market's discount-lattice symbol")
    void priceQuoteHeldLattice() {
        final FixedCouponBond bond = bond();
        final RateLattice lattice = lattice(bond, flat(0.04));
        final Scenario scenario = Scenario.empty()
                .overrideFactor(bond.getMarket().getDiscountLatticeSymbol(), lattice(bond, flat(0.06)))
                .overrideFactor(OTHER_MARKET.getDiscountLatticeSymbol(), lattice);
        final OASQuote zero = new OASQuote(0.0, OTHER_MARKET.getDiscountCurveSymbol(),
                OTHER_MARKET.getVolatilitySymbol(), TRADE, SETTLE, OTHER_MARKET);
        final double price = onLattice(bond, zero, scenario, Measures.PRICE).getDouble(Measures.PRICE);

        final Analysis analysis = onLattice(bond, new PriceQuote(price, TRADE, SETTLE, OTHER_MARKET), scenario,
                Measures.OAS);
        assertEquals(0.0, analysis.getDouble(Measures.OAS), OAS_TOLERANCE);
        assertSame(lattice.getRateCurve(), analysis.getCurve().orElseThrow());
    }

    @Test
    @DisplayName("the OAS analysis of an OAS quote, for a bond with no options, carries the volatility it names")
    void optionFreeAnalysisVolatility() {
        final FixedCouponBond bond = bond();
        final FactorPath<Double> volatility = new ConstantFactorPath<>(0.0);
        final Scenario scenario = bondMarketCurve(bond)
                .overrideFactor(bond.getMarket().getVolatilitySymbol(), new ConstantFactorPath<>(0.0))
                .overrideFactor(OTHER_CURVE, flat(0.04))
                .overrideFactor(OTHER_VOLATILITY, volatility);

        final Analysis analysis = bond.analyze(otherOAS(0.0, bond), Set.of(Measures.PRESENT_VALUE, Measures.OAS),
                scenario);
        assertEquals(HAND_PV_AT_FOUR, analysis.getDouble(Measures.PRESENT_VALUE), PV_TOLERANCE);
        assertSame(volatility, analysis.getVolatility().orElseThrow());
    }

    /// The OAS analysis of a z-spread quote on a bond with an option whose exercise depends on rates solves on the
    /// lattice (F-007 R-22). The bond is callable at 110 on 15 January 2027, exercised optimally (the default market's
    /// `ALL_OPTIMAL`). On the 4% curve at zero volatility the bond is worth far less than 110 there, so the call is
    /// never exercised and the price at a zero z-spread is [#HAND_PV_AT_FOUR]: the OAS solved from it on the lattice
    /// of the curve the quote names is 0. On the market's 6% curve it would be some −2%.
    @Test
    @DisplayName("the OAS analysis of a z-spread quote is on the curve it names, with its market's volatility")
    void zSpreadQuoteCurve() {
        final FixedCouponBond bond = FixedCouponBond.builder(bond())
                .addOption(new EmbeddedFullCallOption(110.0,
                        new BermudanOptionStyle(List.of(LocalDate.of(2027, 1, 15)), 0), false))
                .build();
        assertTrue(bond.hasRateDependentOptions(bond.getOptionConvention()));
        final ZeroRateCurve curve = flat(0.04);
        final FactorPath<Double> volatility = new ConstantFactorPath<>(0.0);
        final Scenario scenario = bondMarketCurve(bond)
                .overrideFactor(bond.getMarket().getVolatilitySymbol(), volatility)
                .overrideFactor(OTHER_CURVE, curve);

        final Analysis analysis = bond.analyze(new ZSpreadQuote(0.0, OTHER_CURVE, TRADE, SETTLE, bond.getMarket()),
                Set.of(Measures.OAS, Measures.PRESENT_VALUE), scenario);
        assertEquals(0.0, analysis.getDouble(Measures.OAS), OAS_TOLERANCE);
        assertEquals(HAND_PV_AT_FOUR, analysis.getDouble(Measures.PRESENT_VALUE), SOLVED_PRICE_TOLERANCE);
        assertSame(curve, analysis.getCurve().orElseThrow());
        assertSame(volatility, analysis.getVolatility().orElseThrow());
    }

    /// A bond with no options takes the curve for the same quote (F-007 R-22, D-8): its OAS analysis is the z-spread
    /// analysis at the quoted spread, on the curve the quote names.
    @Test
    @DisplayName("the OAS analysis of a z-spread quote on a bond with no options is its z-spread analysis there")
    void zSpreadQuoteCurveOptionFree() {
        final FixedCouponBond bond = bond();
        final ZeroRateCurve curve = flat(0.04);
        final Scenario scenario = bondMarketCurve(bond).overrideFactor(OTHER_CURVE, curve);

        final Analysis analysis = bond.analyze(new ZSpreadQuote(0.0, OTHER_CURVE, TRADE, SETTLE, bond.getMarket()),
                Set.of(Measures.OAS, Measures.PRESENT_VALUE), scenario);
        assertEquals(0.0, analysis.getDouble(Measures.OAS), 0.0);
        assertEquals(HAND_PV_AT_FOUR, analysis.getDouble(Measures.PRESENT_VALUE), PV_TOLERANCE);
        assertSame(curve, analysis.getCurve().orElseThrow());
    }
}
