/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FloatingCoupon;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.OASQuote;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.SpreadQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.market.quote.ZSpreadQuote;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.ConstantRatePath;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.rate.FloatingRate;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.schedule.PeriodLength;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.Frequency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// A bond's z-spread methods agree on the curve and the scenario, and every quote gives a z-spread (#53).
///
/// A quote that names a discount curve ([ZSpreadQuote], [OASQuote]) is priced, and its z-spread solved, on that
/// curve; a [PriceQuote], which names none, on its market's discount curve (the user's decision on #53). The caller's
/// scenario reaches the cash flows when the z-spread is solved from a price, as it does when the price is found from
/// a z-spread. Until #53 the z-spread from a price read the bond's market's curve and an empty scenario, and
/// `zSpreadFromQuote` of an [OASQuote] returned a yield.
///
/// Most tests use [OptionFreeOASAnalysisTest]'s zero coupon bond, settled on Friday 16 January 2026 and maturing on
/// 15 January 2031, on flat zero curves based at settlement, so its price at a zero rate `r` plus a z-spread `s` is
/// the textbook one, \\( 100 / (1 + (r + s)/2)^{2t} \\) (J. C. Hull, *Options, Futures, and Other Derivatives*, 10th
/// edition, section 4.2), and the z-spread of a price `P` is its inverse, \\( 2((100/P)^{1/(2t)} - 1) - r \\).
@DisplayName("The z-spread methods agree on the curve and the scenario, and every quote gives a z-spread")
class ZSpreadCurveAndScenarioTest {

    private static final LocalDate TRADE = LocalDate.of(2026, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2031, 1, 15);

    /// The settle date of a quote traded on [#TRADE] in the bond's market: one business day later.
    private static final LocalDate QUOTE_SETTLE = LocalDate.of(2026, 1, 16);

    /// [OptionFreeOASAnalysisTest#YEARS_TO_MATURITY]: Actual/Actual (ISDA), 350/365 + 4 + 14/365.
    private static final double YEARS_TO_MATURITY = 4.0 + 364.0 / 365.0;

    /// The spread solver's absolute accuracy (`BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG`).
    private static final double SPREAD_TOLERANCE = BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG.getAccuracy();

    /// A price from a given spread against the hand calculation: rounding only.
    private static final double PRICE_TOLERANCE = 1e-9;

    /// A price from a solved z-spread against the price it was solved from. A price moves with the spread by at most
    /// its time-weighted cash flows, under 5 years × 100 = 500 per unit of spread here, so the solver's accuracy
    /// allows 5e-3 per 100.
    private static final double SOLVED_PRICE_TOLERANCE = 5e-3;

    private static final double MARKET_RATE = 0.04;
    private static final double OTHER_RATE = 0.06;
    private static final double SPREAD = 0.01;

    /// A discount curve the bond's market does not name.
    private static final Symbol<ZeroRateCurve> OTHER_CURVE = Symbol.of("T-0053 Other Discount", ZeroRateCurve.class);

    /// A benchmark rate, for the spread quote and the floating coupon.
    private static final String BENCHMARK_KEY = "T-0053 Benchmark";
    private static final Symbol<RatePath> BENCHMARK = Symbol.of(BENCHMARK_KEY, RatePath.class);
    private static final double BENCHMARK_RATE = 0.03;

    private static ZeroCouponBond zeroBond() {
        return new ZeroCouponBond.BuilderBase()
                .setFirstSettleDate(TRADE)
                .setMaturityDate(MATURITY)
                .setOfferingYield(0.04)
                .build();
    }

    /// A flat zero curve, semiannual, Actual/Actual (ISDA), based at [#QUOTE_SETTLE].
    private static ZeroRateCurve flat(final double rate) {
        return new ZeroRateCurve.Builder()
                .setBaseDate(QUOTE_SETTLE)
                .setBasis(InterestRateBases.DEFAULT)
                .addPoint(0.5, rate)
                .addPoint(10.0, rate)
                .build();
    }

    /// The bond's market's curve at 4%, another curve at 6%, zero volatility and a 3% benchmark rate.
    private static Scenario scenario(final Bond bond) {
        return Scenario.empty()
                .overrideFactor(bond.getMarket().getDiscountCurveSymbol(), flat(MARKET_RATE))
                .overrideFactor(OTHER_CURVE, flat(OTHER_RATE))
                .overrideFactor(bond.getMarket().getVolatilitySymbol(), new ConstantFactorPath<>(0.0))
                .overrideFactor(BENCHMARK, new ConstantRatePath(BENCHMARK_RATE, InterestRateBases.DEFAULT, 0.5));
    }

    private static double handPrice(final double rate, final double spread) {
        return 100.0 / Math.pow(1.0 + (rate + spread) / 2.0, 2.0 * YEARS_TO_MATURITY);
    }

    private static double handZSpread(final double rate, final double price) {
        return 2.0 * (Math.pow(100.0 / price, 1.0 / (2.0 * YEARS_TO_MATURITY)) - 1.0) - rate;
    }

    @Test
    @DisplayName("a z-spread quote on another curve is priced on it, and its analysis solves the z-spread on it")
    void zSpreadQuoteOnAnotherCurve() {
        final ZeroCouponBond bond = zeroBond();
        final Scenario scenario = scenario(bond);
        final ZSpreadQuote quote = ZSpreadQuote.builder(bond).setSpread(SPREAD).setTradeDate(TRADE)
                .setDiscountCurveSymbol(OTHER_CURVE).build();

        assertThat(bond.priceFromQuote(quote, scenario))
                .isCloseTo(handPrice(OTHER_RATE, SPREAD), within(PRICE_TOLERANCE));
        // zSpreadFromQuote returns a z-spread quote's own value: this documents the contract, and cannot fail
        assertThat(bond.zSpreadFromQuote(quote, scenario)).isCloseTo(SPREAD, within(SPREAD_TOLERANCE));
        // the engine's Z_SPREAD of a z-spread quote is the quote's spread, on the quote's own curve (R-02, R-09)
        assertThat(bond.analyze(quote, Set.of(Measures.Z_SPREAD), scenario).getDouble(Measures.Z_SPREAD))
                .isCloseTo(SPREAD, within(SPREAD_TOLERANCE));
    }

    @Test
    @DisplayName("an OAS quote on another curve gives its z-spread and its OAS analysis on that curve")
    void oasQuoteOnAnotherCurve() {
        final ZeroCouponBond bond = zeroBond();
        final Scenario scenario = scenario(bond);
        final OASQuote quote = OASQuote.builder().setOAS(SPREAD).setTradeDate(TRADE).setMarket(bond.getMarket())
                .setDiscountCurveSymbol(OTHER_CURVE).build();

        assertThat(bond.zSpreadFromQuote(quote, scenario)).isCloseTo(SPREAD, within(SPREAD_TOLERANCE));
        assertThat(bond.analyze(quote, Set.of(Measures.Z_SPREAD), scenario).getDouble(Measures.Z_SPREAD))
                .isCloseTo(SPREAD, within(SPREAD_TOLERANCE));
        // with no options, the OAS quote is valued on the curve at the quoted spread, on the quote's curve too
        // (R-16): its price is the hand price on the 6% curve, not the market's 4%
        assertThat(bond.priceFromQuote(quote, scenario))
                .isCloseTo(handPrice(OTHER_RATE, SPREAD), within(PRICE_TOLERANCE));
    }

    @Test
    @DisplayName("a price quote's z-spread is solved on the discount curve of the quote's market")
    void priceQuoteOnItsMarketsCurve() {
        final ZeroCouponBond bond = zeroBond();
        final PriceQuote quote = new PriceQuote(handPrice(OTHER_RATE, SPREAD), TRADE, QUOTE_SETTLE,
                Markets.US_CORPORATE_BOND_MARKET);
        assertThat(quote.getMarket().getDiscountCurveSymbol()).isNotEqualTo(bond.getMarket().getDiscountCurveSymbol());
        final Scenario scenario = scenario(bond)
                .overrideFactor(quote.getMarket().getDiscountCurveSymbol(), flat(OTHER_RATE));

        assertThat(bond.zSpreadFromQuote(quote, scenario)).isCloseTo(SPREAD, within(SPREAD_TOLERANCE));
        assertThat(bond.analyze(quote, Set.of(Measures.Z_SPREAD), scenario).getDouble(Measures.Z_SPREAD))
                .isCloseTo(SPREAD, within(SPREAD_TOLERANCE));
        assertThat(bond.zSpreadFromQuote(quote, scenario)).isCloseTo(SPREAD, within(SPREAD_TOLERANCE));
    }

    /// Each quote type the z-spread methods accept, on the bond's market and its 4% curve.
    static Stream<Arguments> quotes() {
        final ZeroCouponBond bond = zeroBond();
        return Stream.of(
                Arguments.of("price", Quote.ofPrice(handPrice(MARKET_RATE, SPREAD), TRADE, bond.getMarket())),
                Arguments.of("yield", Quote.ofYield(0.045, TRADE, bond.getMarket())),
                Arguments.of("spread", Quote.ofSpread(0.012, BENCHMARK, TRADE, bond.getMarket())),
                Arguments.of("z-spread", Quote.ofZSpread(SPREAD, TRADE, bond.getMarket())),
                Arguments.of("OAS", Quote.ofOAS(SPREAD, TRADE, bond.getMarket())));
    }

    /// The z-spread of each quote is the hand z-spread of the price the quote gives, and the price from that z-spread
    /// is the price again. The bond has no options, so an OAS quote is priced as a z-spread. The branch of
    /// `zSpreadFromQuote` for a bond with options, which prices an OAS quote on the rate lattice, is
    /// [OptionPathBondTest]'s.
    @ParameterizedTest(name = "{0}")
    @MethodSource("quotes")
    @DisplayName("every quote type gives the z-spread of its price, and that z-spread gives the price back")
    void everyQuoteGivesAZSpread(final String name, final Quote quote) {
        final ZeroCouponBond bond = zeroBond();
        final Scenario scenario = scenario(bond);
        final double price = bond.priceFromQuote(quote, scenario);

        final double zSpread = bond.zSpreadFromQuote(quote, scenario);

        assertThat(zSpread).isCloseTo(handZSpread(MARKET_RATE, price), within(SPREAD_TOLERANCE));
        assertThat(bond.analyze(quote, Set.of(Measures.Z_SPREAD), scenario).getDouble(Measures.Z_SPREAD))
                .isCloseTo(handZSpread(MARKET_RATE, price), within(SPREAD_TOLERANCE));
        assertThat(bond.priceFromQuote(Quote.ofZSpread(zSpread, TRADE, bond.getMarket()), scenario))
                .isCloseTo(price, within(SOLVED_PRICE_TOLERANCE));
    }

    /// Each quote type with the hand price of the zero bond it gives: a price is itself; a yield, and a spread over
    /// the 3% benchmark, discount at that yield on the curve's basis, Actual/Actual (ISDA) compounded semiannually;
    /// a z-spread, and an OAS on a bond with no options, discount at the 4% curve plus the spread.
    static Stream<Arguments> pricedQuotes() {
        final ZeroCouponBond bond = zeroBond();
        return Stream.of(
                Arguments.of("price", Quote.ofPrice(handPrice(MARKET_RATE, SPREAD), TRADE, bond.getMarket()),
                        handPrice(MARKET_RATE, SPREAD)),
                Arguments.of("yield", Quote.ofYield(0.045, TRADE, bond.getMarket()), handPrice(0.045, 0.0)),
                Arguments.of("spread", Quote.ofSpread(0.012, BENCHMARK, TRADE, bond.getMarket()),
                        handPrice(BENCHMARK_RATE, 0.012)),
                Arguments.of("z-spread", Quote.ofZSpread(SPREAD, TRADE, bond.getMarket()),
                        handPrice(MARKET_RATE, SPREAD)),
                Arguments.of("OAS", Quote.ofOAS(SPREAD, TRADE, bond.getMarket()), handPrice(MARKET_RATE, SPREAD)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pricedQuotes")
    @DisplayName("every quote type's price analysis has the hand price of the quote")
    void everyQuoteGivesAPriceAnalysis(final String name, final Quote quote, final double expectedPrice) {
        final ZeroCouponBond bond = zeroBond();
        assertThat(bond.priceFromQuote(quote, scenario(bond)))
                .isCloseTo(expectedPrice, within(PRICE_TOLERANCE));
    }

    /// A yield or spread quote on another market than the bond's, settled on [#QUOTE_SETTLE] as the bond's quotes are.
    static Stream<Arguments> otherMarketQuotes() {
        return Stream.of(
                Arguments.of("yield", new YieldQuote(0.045, TRADE, QUOTE_SETTLE, Markets.US_CORPORATE_BOND_MARKET)),
                Arguments.of("spread", new SpreadQuote(0.012, BENCHMARK, TRADE, QUOTE_SETTLE,
                        Markets.US_CORPORATE_BOND_MARKET)));
    }

    /// A yield or spread quote is priced on its own market, so its z-spread is to that market's discount curve, here
    /// at 6%, not to the bond's market's at 4%: the hand z-spread of the quote's price on the 6% curve.
    @ParameterizedTest(name = "{0}")
    @MethodSource("otherMarketQuotes")
    @DisplayName("a yield or spread quote on another market gives the z-spread to that market's discount curve")
    void otherMarketQuoteGivesTheZSpreadToItsCurve(final String name, final Quote quote) {
        final ZeroCouponBond bond = zeroBond();
        assertThat(quote.getMarket().getDiscountCurveSymbol()).isNotEqualTo(bond.getMarket().getDiscountCurveSymbol());
        final Scenario scenario = scenario(bond)
                .overrideFactor(quote.getMarket().getDiscountCurveSymbol(), flat(OTHER_RATE));
        final double price = bond.priceFromQuote(quote, scenario);

        assertThat(bond.zSpreadFromQuote(quote, scenario))
                .isCloseTo(handZSpread(OTHER_RATE, price), within(SPREAD_TOLERANCE));
        assertThat(bond.analyze(quote, Set.of(Measures.Z_SPREAD), scenario).getDouble(Measures.Z_SPREAD))
                .isCloseTo(handZSpread(OTHER_RATE, price), within(SPREAD_TOLERANCE));
    }

    /// A 5% bond whose last coupon floats on [#BENCHMARK]: its cash flows need the scenario's benchmark rate, so a
    /// z-spread solved from its price needs the caller's scenario.
    private static final class FloatingLastCouponBond extends FixedCouponBond {

        private final CashflowSchedule floatingCashflows;

        FloatingLastCouponBond(final FixedCouponBond bond) {
            super(bond);
            final List<Cashflow> cashflows = new ArrayList<>(bond.getCashflows());
            final FloatingRate rate = new FloatingRate(BENCHMARK_KEY, 1.0, 0.01, InterestRateBases.DEFAULT,
                    Frequency.SEMIANNUAL, Optional.empty(), Optional.empty());
            cashflows.add(new FloatingCoupon(rate, new SchedulePeriod(MATURITY.minusMonths(6), MATURITY,
                    MATURITY.minusMonths(6), MATURITY, PeriodLength.REGULAR)));
            Collections.sort(cashflows);
            this.floatingCashflows = CashflowSchedule.of(cashflows, bond.getCashflows().getOriginalNotional());
        }

        @Override
        public CashflowSchedule getCashflows() {
            return floatingCashflows;
        }
    }

    @Test
    @DisplayName("the z-spread from a price values floating cash flows with the caller's scenario")
    void floatingCashflowsUseTheScenario() {
        final FixedCouponBond bond = new FloatingLastCouponBond(FixedCouponBond.builder()
                .setFirstSettleDate(TRADE)
                .setMaturityDate(MATURITY)
                .setAnnualRate(0.05)
                .build());
        final Scenario scenario = scenario(bond);
        final double price = bond.priceFromQuote(Quote.ofZSpread(SPREAD, TRADE, bond.getMarket()), scenario);
        final PriceQuote quote = Quote.ofPrice(price, TRADE, bond.getMarket());

        assertThat(bond.zSpreadFromQuote(quote, scenario)).isCloseTo(SPREAD, within(SPREAD_TOLERANCE));
        assertThat(bond.analyze(quote, Set.of(Measures.Z_SPREAD), scenario).getDouble(Measures.Z_SPREAD))
                .isCloseTo(SPREAD, within(SPREAD_TOLERANCE));
    }
}
