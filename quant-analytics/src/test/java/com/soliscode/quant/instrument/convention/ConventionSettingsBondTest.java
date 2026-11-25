/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument.convention;

import java.time.LocalDate;
import java.time.Period;
import java.util.Currency;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.instrument.InterestAtMaturityBond;
import com.soliscode.quant.instrument.ZeroCouponBond;
import com.soliscode.quant.instrument.spec.us.municipal.MunicipalFixedCouponBondSpec;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.CustomBondMarket;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.YieldBasisRule;
import com.soliscode.quant.market.ZeroCouponConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverFailures;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedMandatoryTender;
import com.soliscode.quant.option.EmbeddedPrerefunding;
import com.soliscode.quant.option.ExerciseStrategy;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.MeasureException;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.TestEngines;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.CouponPeriodDayCount;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

/// Every setting of a bond reaches its price, yield and accrued interest (F-006 requirements R-19, R-21 and R-22,
/// design sections 3.4, 3.5, 3.7 and 4), through bonds built in `Markets`' US markets and in markets built by
/// configuration. Each figure is worked outside the code with Python's `decimal` at 40 digits, from SSCM's periodic
/// formula and G-33(b) (requirements R-01, R-02, R-14): v = 1/(1 + Y/M), and P = sum of each cash flow times
/// v^(its distance from settlement in coupon periods) less the accrued interest. The price to each redemption is
/// worked on its own, and the lower of call and maturity is the least of them, worked by hand (G-15(c)(i)). The
/// working is in each test's comment.
@DisplayName("The settings of a bond reach its price, yield and accrued interest")
class ConventionSettingsBondTest {

    private static final Currency USD = Currency.getInstance("USD");

    /// The double arithmetic of a price summed over a few dozen discount factors.
    private static final double PRICE_TOLERANCE = 1e-10;

    /// A yield back from a price, solved to the US markets' 1e-12 (F-006 design section 3.7).
    private static final double YIELD_TOLERANCE = 1e-10;

    private static final BondMarket TREASURY = Markets.US_TREASURY_BOND_MARKET;
    private static final BondMarket MUNICIPAL = Markets.US_MUNICIPAL_BOND_MARKET;
    private static final BondMarket CORPORATE = Markets.US_CORPORATE_BOND_MARKET;

    /// The settlement of most tests, 20 August 2027, traded the day before.
    private static final LocalDate SETTLE = LocalDate.of(2027, 8, 20);

    /// A custom option convention: the issuer always calls at the first full call, whatever it costs.
    private static final OptionConvention FIRST_CALL_ALWAYS = new OptionConvention.Builder()
        .setDefaultStrategy(ExerciseStrategy.NEVER)
        .setFullCallStrategy(ExerciseStrategy.ALWAYS)
        .build();

    private static YieldQuote yieldQuote(final double yield, final LocalDate settle, final BondMarket market) {
        return new YieldQuote(yield, settle.minusDays(1), settle, market);
    }

    private static PriceQuote priceQuote(final double price, final LocalDate settle, final BondMarket market) {
        return new PriceQuote(price, settle.minusDays(1), settle, market);
    }

    /// The price from a yield and its redemption, under an option convention set in the pricing context: a bond's
    /// convention is its market's since #74, and another is the context's (F-001 requirements R-07).
    private static Analysis priceAnalysis(final Bond bond, final OptionConvention convention, final double yield,
            final LocalDate settle) {
        return TestEngines.analyze(TestEngines.withConvention(bond, Scenario.empty(), convention), bond,
            yieldQuote(yield, settle, bond.getMarket()), Measures.PRICE, Measures.REDEMPTION_DATE,
            Measures.REDEMPTION_PRICE);
    }

    /// The price from a yield and its redemption, under the bond's market's convention.
    private static Analysis priceAnalysis(final Bond bond, final double yield, final LocalDate settle) {
        return priceAnalysis(bond, bond.getOptionConvention(), yield, settle);
    }

    /// The yield from a price under an option convention set in the pricing context.
    private static double yieldUnder(final Bond bond, final OptionConvention convention, final PriceQuote quote) {
        return TestEngines.value(TestEngines.withConvention(bond, Scenario.empty(), convention), bond, quote,
            Measures.YIELD);
    }

    private static void assertRedemption(final Analysis analysis, final double price, final LocalDate date,
            final double redemptionPrice) {
        assertEquals(price, analysis.getDouble(Measures.PRICE), PRICE_TOLERANCE);
        assertEquals(date, analysis.get(Measures.REDEMPTION_DATE));
        assertEquals(redemptionPrice, analysis.getDouble(Measures.REDEMPTION_PRICE), 1e-12);
    }

    // ---------------------------------------------------------------------------------------------------------------
    // The option conventions (design 3.5)
    // ---------------------------------------------------------------------------------------------------------------

    /// A 5% municipal bond, 1 June 2025 to 1 June 2035, callable in whole at 101 on 1 June 2030 and at 100 on 1 June
    /// 2031 (declining premium calls, G-15(c)(iv)(A)), with the market's 30 days' notice.
    private static FixedCouponBond callableMunicipalBond() {
        return MunicipalFixedCouponBondSpec.builder()
            .setFirstSettleDate(LocalDate.of(2025, 6, 1))
            .setMaturityDate(LocalDate.of(2035, 6, 1))
            .setAnnualRate(0.05)
            .addFullCallOption()
                .setPrice(101.0)
                .setEuropeanOptionStyle()
                    .setExpirationDate(LocalDate.of(2030, 6, 1))
                    .done()
                .done()
            .addFullCallOption()
                .setPrice(100.0)
                .setEuropeanOptionStyle()
                    .setExpirationDate(LocalDate.of(2031, 6, 1))
                    .done()
                .done()
            .build();
    }

    @Test
    @DisplayName("a callable municipal: the lower of call and maturity, to maturity, and a custom convention")
    void callableMunicipal() {
        // Settled 20 August 2027: A = 79 by 30/360 in the period 1 June to 1 December 2027, E = 180, accrued 5 *
        // 79/360. The price to each redemption, P = sum_{k=0..n-1} 2.5 v^(101/180 + k) + RV v^(101/180 + n - 1) -
        // 5 * 79/360:
        //   at 4%:   to 1 June 2030 at 101 (n = 6) 103.49656634792924; to 1 June 2031 at 100 (n = 8)
        //            103.47039375627501; to maturity (n = 16) 106.6237956380624;
        //   at 5.5%: 99.57855633833622, 98.30571938505532 and 96.861055850519.
        final FixedCouponBond bond = callableMunicipalBond();

        // The municipal market's default, ONLY_OPTIMAL_CALLS: the least of the three (G-15(c)(i) and (iv)(A)).
        assertRedemption(priceAnalysis(bond, 0.04, SETTLE), 103.47039375627501, LocalDate.of(2031, 6, 1), 100.0);
        assertRedemption(priceAnalysis(bond, 0.055, SETTLE), 96.861055850519, LocalDate.of(2035, 6, 1), 100.0);
        // The yield from a price is the least of the yields to each redemption, each solved by bisection on its
        // formula: at 104, 0.03812298172703765 (to 2030), 0.03851241280093135 (2031), 0.04386599165807640
        // (maturity); at 97, 0.0652712214105794, 0.05894145044217666 and 0.05477407755603549.
        assertEquals(0.03812298172703765, bond.yieldFromQuote(priceQuote(104.0, SETTLE, MUNICIPAL),
            Scenario.empty()), YIELD_TOLERANCE);
        assertEquals(0.05477407755603549, bond.yieldFromQuote(priceQuote(97.0, SETTLE, MUNICIPAL),
            Scenario.empty()), YIELD_TOLERANCE);

        // ALL_NEVER: to maturity (SEC Rule 10b-10(a)(5)(ii)).
        assertRedemption(priceAnalysis(bond, OptionConventions.ALL_NEVER, 0.04, SETTLE), 106.6237956380624,
            LocalDate.of(2035, 6, 1), 100.0);
        assertEquals(0.0438659916580764, yieldUnder(bond, OptionConventions.ALL_NEVER,
            priceQuote(104.0, SETTLE, MUNICIPAL)), YIELD_TOLERANCE);

        // A custom convention that always calls at the first call: to 1 June 2030 at 101, even at 5.5% where it is not
        // the lowest.
        assertRedemption(priceAnalysis(bond, FIRST_CALL_ALWAYS, 0.055, SETTLE), 99.57855633833622,
            LocalDate.of(2030, 6, 1), 101.0);
        assertEquals(0.0652712214105794, yieldUnder(bond, FIRST_CALL_ALWAYS, priceQuote(97.0, SETTLE, MUNICIPAL)),
            YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("a callable Treasury: to maturity by default, the lower of call and maturity, and a custom convention")
    void callableTreasury() {
        // A 4% note, 15 May 2025 to 15 May 2035, callable at 100 on 15 May 2030. Settled 20 August 2027, A = 97 of
        // E = 184 actual days, accrued 2 * 97/184; P = sum_{k=0..n-1} 2 v^(87/184 + k) + 100 v^(87/184 + n - 1) -
        // 2 * 97/184:
        //   at 3%: to the call (n = 6) 102.60466916055778, to maturity (n = 16) 106.85493689928234;
        //   at 5%: 97.46574418554575 and 93.64286445230536.
        final FixedCouponBond note = FixedCouponBond.builder()
            .setMarket(TREASURY)
            .setFirstSettleDate(LocalDate.of(2025, 5, 15))
            .setMaturityDate(LocalDate.of(2035, 5, 15))
            .setAnnualRate(0.04)
            .addFullCallOption()
                .setPrice(100.0)
                .setEuropeanOptionStyle()
                    .setExpirationDate(LocalDate.of(2030, 5, 15))
                    .done()
                .done()
            .build();

        // The Treasury market's convention, ALL_NEVER (OptionConventions.US_TREASURY): to maturity.
        assertEquals(OptionConventions.US_TREASURY, note.getOptionConvention());
        assertRedemption(priceAnalysis(note, 0.03, SETTLE), 106.85493689928234, LocalDate.of(2035, 5, 15), 100.0);

        // ONLY_OPTIMAL_CALLS: the lower; at 103 the yields are 0.02851208101671674 to the call and
        // 0.03552432875452521 to maturity.
        final OptionConvention worst = OptionConventions.ONLY_OPTIMAL_CALLS;
        assertRedemption(priceAnalysis(note, worst, 0.03, SETTLE), 102.60466916055778, LocalDate.of(2030, 5, 15),
            100.0);
        assertRedemption(priceAnalysis(note, worst, 0.05, SETTLE), 93.64286445230536, LocalDate.of(2035, 5, 15),
            100.0);
        assertEquals(0.02851208101671674, yieldUnder(note, worst, priceQuote(103.0, SETTLE, TREASURY)),
            YIELD_TOLERANCE);
        assertEquals(0.03552432875452521, note.yieldFromQuote(priceQuote(103.0, SETTLE, TREASURY),
            Scenario.empty()), YIELD_TOLERANCE);

        // The custom convention: to the call, at 5% too.
        assertRedemption(priceAnalysis(note, FIRST_CALL_ALWAYS, 0.05, SETTLE), 97.46574418554575,
            LocalDate.of(2030, 5, 15), 100.0);
    }

    @Test
    @DisplayName("a bond built in a market takes the market's default option convention")
    void marketDefaultOptionConvention() {
        // F-006 design section 4: a market's option convention is its bonds' option convention, which since #74 is
        // the market's and no bond's own (F-001 requirements R-07; another is set in the pricing context): ALL_NEVER
        // for the Treasury market (SEC Rule 10b-10(a)(5)(ii), yield to maturity) and ONLY_OPTIMAL_CALLS for the
        // municipal market (G-15(c)(i), the lower of call and maturity; requirements R-19).
        final FixedCouponBond treasury = FixedCouponBond.builder()
            .setMarket(TREASURY)
            .setFirstSettleDate(LocalDate.of(2025, 5, 15))
            .setMaturityDate(LocalDate.of(2035, 5, 15))
            .setAnnualRate(0.04)
            .build();
        final FixedCouponBond municipal = FixedCouponBond.builder()
            .setMarket(MUNICIPAL)
            .setFirstSettleDate(LocalDate.of(2025, 6, 1))
            .setMaturityDate(LocalDate.of(2035, 6, 1))
            .setAnnualRate(0.05)
            .build();
        final ZeroCouponBond zero = ZeroCouponBond.newBuilder()
            .setMarket(MUNICIPAL)
            .setFirstSettleDate(LocalDate.of(2020, 6, 1))
            .setMaturityDate(LocalDate.of(2035, 6, 1))
            .setOfferingYield(0.04)
            .build();
        assertAll(
            () -> assertEquals(TREASURY.getDefaultOptionConvention(), treasury.getOptionConvention(), "Treasury"),
            () -> assertEquals(MUNICIPAL.getDefaultOptionConvention(), municipal.getOptionConvention(), "municipal"),
            () -> assertEquals(MUNICIPAL.getDefaultOptionConvention(), zero.getOptionConvention(), "zero"));
    }

    @Test
    @DisplayName("a call not exercised leaves the price to maturity unchanged")
    void unexercisedCallLeavesPriceToMaturity() {
        // The note of the callable Treasury test with the call priced to the lower, at 6%: to the call (n = 6) the
        // price would be 91.9, above the price to maturity, sum_{k=0..15} 2 v^(87/184 + k) + 100 v^(15 + 87/184) -
        // 2 * 97/184 = 87.75774933456599, which the bond without the call gives too.
        final FixedCouponBond.Builder builder = FixedCouponBond.builder()
            .setMarket(TREASURY)
            .setFirstSettleDate(LocalDate.of(2025, 5, 15))
            .setMaturityDate(LocalDate.of(2035, 5, 15))
            .setAnnualRate(0.04);
        final FixedCouponBond plain = builder.copy().build();
        final FixedCouponBond callable = builder
            .addFullCallOption()
                .setPrice(100.0)
                .setEuropeanOptionStyle()
                    .setExpirationDate(LocalDate.of(2030, 5, 15))
                    .done()
                .done()
            .build();
        final Analysis analysis = priceAnalysis(callable, OptionConventions.ONLY_OPTIMAL_CALLS, 0.06, SETTLE);
        final double price = analysis.getDouble(Measures.PRICE);
        assertEquals(87.75774933456599, price, PRICE_TOLERANCE);
        assertEquals(plain.priceFromQuote(yieldQuote(0.06, SETTLE, TREASURY), Scenario.empty()), price, 0.0);
        assertEquals(LocalDate.of(2035, 5, 15), analysis.get(Measures.REDEMPTION_DATE));
    }

    @Test
    @DisplayName("a callable bill is priced to the lower of its call and maturity on Appendix B VI's basis")
    void callableBill() {
        // The 52-week bill of VI.D.2's example, 7 June 1990 to 6 June 1991, callable at 94 on 6 December 1990, at
        // the investment rate i = .082373244, y = 365. To maturity (r = 364 > y/2, VI.D.2) 100/((1 + 182.5 i/365)
        // (1 + i/2)) = 92.26500001103189; to the call (r = 182, not more than half a year, VI.D.1)
        // 94/(1 + 182 i/365) = 90.29139109128216, the lower.
        final LocalDate issue = LocalDate.of(1990, 6, 7);
        final ZeroCouponBond bill = ZeroCouponBond.newBuilder()
            .setMarket(TREASURY)
            .setFirstSettleDate(issue)
            .setMaturityDate(LocalDate.of(1991, 6, 6))
            .setOfferingYield(0.08)
            .addFullCallOption()
                .setPrice(94.0)
                .setEuropeanOptionStyle()
                    .setExpirationDate(LocalDate.of(1990, 12, 6))
                    .done()
                .done()
            .build();
        assertRedemption(priceAnalysis(bill, OptionConventions.ONLY_OPTIMAL_CALLS, 0.082373244, issue),
            90.29139109128216, LocalDate.of(1990, 12, 6), 94.0);
        assertRedemption(priceAnalysis(bill, OptionConventions.ALL_NEVER, 0.082373244, issue), 92.26500001103189,
            LocalDate.of(1991, 6, 6), 100.0);
    }

    @Test
    @DisplayName("a partial call redeems its portion when optimal, and is not a pricing call for the lower")
    void partialCall() {
        // A 6% corporate bond, 15 March 2025 to 15 March 2030, of which 50 of 100 is callable at 100 on 15 March
        // 2028. Settled 21 June 2027, A = 96 of E = 180 (30/360), accrued 3 * 96/180 on the whole. At 4%, with
        // f = 84/180: to maturity sum_{k=0..5} 3 v^(f + k) + 100 v^(f + 5) - 1.6 = 105.12264032162954; with the
        // portion called, 3 v^f + 3 v^(f + 1) + 50 v^(f + 1) + sum_{k=2..5} 1.5 v^(f + k) + 50 v^(f + 5) - 1.6 =
        // 103.27327624919347 (design section 2: a partial redemption is a stream of its own for the portion).
        // A custom convention exercises the partial call when optimal, redeeming its portion
        // (ExerciseStrategy.OPTIMAL_PROPORTIONAL; plain OPTIMAL redeems no portion of a partial call).
        final FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(CORPORATE)
            .setFirstSettleDate(LocalDate.of(2025, 3, 15))
            .setMaturityDate(LocalDate.of(2030, 3, 15))
            .setAnnualRate(0.06)
            .addPartialCallOption()
                .setPrice(100.0)
                .setNotionalAmount(50.0)
                .setEuropeanOptionStyle()
                    .setExpirationDate(LocalDate.of(2028, 3, 15))
                    .setNoticeDays(0)
                    .done()
                .done()
            .build();
        final OptionConvention proportional = new OptionConvention.Builder()
            .setDefaultStrategy(ExerciseStrategy.NEVER)
            .setPartialCallStrategy(ExerciseStrategy.OPTIMAL_PROPORTIONAL)
            .build();
        final LocalDate settle = LocalDate.of(2027, 6, 21);
        assertEquals(103.27327624919347, priceAnalysis(bond, proportional, 0.04, settle).getDouble(Measures.PRICE),
            PRICE_TOLERANCE);
        // An in-part call is not a pricing call (G-15(c)(ii)): under ONLY_OPTIMAL_CALLS it is not exercised.
        assertEquals(105.12264032162954, priceAnalysis(bond, OptionConventions.ONLY_OPTIMAL_CALLS, 0.04, settle)
            .getDouble(Measures.PRICE), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("a continuously callable municipal is called on the day after the trade plus its notice")
    void continuouslyCallableMunicipal() {
        // Callable at 100 at any time from 1 June 2025, with the market's 30 days' notice. G-15(c)(iv)(B): "a notice
        // of call may be issued on the day after trade date"; the MSRB's letter of 15 August 1989: "which would result
        // in the redemption of the issue 31 days after trade date". Traded 19 August 2027 and settled the next day,
        // the call is on 19 September 2027, in the settlement's period, so by simple interest (R-14(1)): it pays 100
        // and 5 * 108/360 accrued (30/360 from 1 June), so P = (100 + 1.5)/(1 + (29/180)(0.02)) - 5 * 79/360 =
        // 100.0767726830829 at 4%, far below the 106.62 to maturity.
        final FixedCouponBond bond = MunicipalFixedCouponBondSpec.builder()
            .setFirstSettleDate(LocalDate.of(2025, 6, 1))
            .setMaturityDate(LocalDate.of(2035, 6, 1))
            .setAnnualRate(0.05)
            .addFullCallOption()
                .setPrice(100.0)
                .setAmericanOptionStyle()
                    .setInitialExerciseDate(LocalDate.of(2025, 6, 1))
                    .setExpirationDate(LocalDate.of(2035, 6, 1))
                    .done()
                .done()
            .build();
        assertRedemption(priceAnalysis(bond, 0.04, SETTLE), 100.0767726830829, LocalDate.of(2027, 9, 19), 100.0);
    }

    @Test
    @DisplayName("a callable municipal copied into the corporate market takes that market's notice after trade")
    void copiedBondTakesNewMarketsNoticeAfterTrade() {
        // The continuously callable municipal of continuouslyCallableMunicipal, called on 19 September 2027: the
        // trade date 19 August, plus the municipal market's one day of notice after trade (G-15(c)(iv)(B)), plus 30
        // days' notice. Copied and moved to the corporate market, which has no days of notice after trade, the call is
        // on 18 September 2027, the trade date plus the 30 days alone; the caller gave the option no days of notice
        // after trade of its own.
        final FixedCouponBond bond = MunicipalFixedCouponBondSpec.builder()
            .setFirstSettleDate(LocalDate.of(2025, 6, 1))
            .setMaturityDate(LocalDate.of(2035, 6, 1))
            .setAnnualRate(0.05)
            .addFullCallOption()
                .setPrice(100.0)
                .setAmericanOptionStyle()
                    .setInitialExerciseDate(LocalDate.of(2025, 6, 1))
                    .setExpirationDate(LocalDate.of(2035, 6, 1))
                    .done()
                .done()
            .build();
        assertEquals(LocalDate.of(2027, 9, 19), priceAnalysis(bond, 0.04, SETTLE).get(Measures.REDEMPTION_DATE));
        final FixedCouponBond moved = FixedCouponBond.builder(bond).setMarket(CORPORATE).build();
        assertEquals(0, moved.getOptions().getFirst().getExerciseStyle().getNoticeAfterTradeDays());
        assertEquals(LocalDate.of(2027, 9, 18), priceAnalysis(moved, 0.04, SETTLE).get(Measures.REDEMPTION_DATE));

        // A municipal zero's option, copied the same way, loses the municipal day of notice after trade too.
        final ZeroCouponBond zero = ZeroCouponBond.newBuilder()
            .setMarket(MUNICIPAL)
            .setFirstSettleDate(LocalDate.of(2020, 6, 1))
            .setMaturityDate(LocalDate.of(2035, 6, 1))
            .setOfferingYield(0.04)
            .addFullCallOption()
                .setPrice(101.0)
                .setEuropeanOptionStyle()
                    .setExpirationDate(LocalDate.of(2030, 6, 1))
                    .done()
                .done()
            .build();
        assertEquals(1, zero.getOptions().getFirst().getExerciseStyle().getNoticeAfterTradeDays());
        final ZeroCouponBond movedZero = new ZeroCouponBond.BuilderBase(zero).setMarket(CORPORATE).build();
        assertEquals(0, movedZero.getOptions().getFirst().getExerciseStyle().getNoticeAfterTradeDays());
    }

    @Test
    @DisplayName("a pre-refunded municipal is priced to its pre-refunding, or to an earlier call not defeased")
    void prerefundedMunicipal() {
        // Pre-refunded at 100 on 1 June 2032 (G-15(c)(iv)(E)), and callable at 101 on 1 June 2030, a call the
        // pre-refunding has not defeased (requirements D-5). Settled 20 August 2027, as the callable municipal:
        //   at 4%: to the call (n = 6) 103.49656634792924, to the pre-refunding (n = 10) 104.30617799319453;
        //   at 6%: 98.31298866096511 and 95.88773907700731; the maturity (93.85 at 6%) is not a redemption left.
        final FixedCouponBond bond = MunicipalFixedCouponBondSpec.builder()
            .setFirstSettleDate(LocalDate.of(2025, 6, 1))
            .setMaturityDate(LocalDate.of(2035, 6, 1))
            .setAnnualRate(0.05)
            .addOption(new EmbeddedPrerefunding(LocalDate.of(2032, 6, 1), 100.0))
            .addFullCallOption()
                .setPrice(101.0)
                .setEuropeanOptionStyle()
                    .setExpirationDate(LocalDate.of(2030, 6, 1))
                    .done()
                .done()
            .build();
        assertRedemption(priceAnalysis(bond, 0.04, SETTLE), 103.49656634792924, LocalDate.of(2030, 6, 1), 101.0);
        assertRedemption(priceAnalysis(bond, 0.06, SETTLE), 95.88773907700731, LocalDate.of(2032, 6, 1), 100.0);
        // Under ALL_NEVER the pre-refunding, a certain redemption, is still the redemption.
        assertRedemption(priceAnalysis(bond, OptionConventions.ALL_NEVER, 0.04, SETTLE), 104.30617799319453,
            LocalDate.of(2032, 6, 1), 100.0);
    }

    @Test
    @DisplayName("a mandatory tender is priced to its date and price under every convention")
    void mandatoryTender() {
        // G-15(c)(iv)(C): "the mandatory tender date and dollar price of redemption shall be used in computations in
        // lieu of nominal maturity date and maturity value." Tendered at 100 on 1 December 2029, settled 20 August
        // 2027: n = 5, so P = sum_{k=0..4} 2.5 v^(101/180 + k) + 100 v^(4 + 101/180) - 5 * 79/360 = 102.1529825803113
        // at 4%.
        final FixedCouponBond bond = MunicipalFixedCouponBondSpec.builder()
            .setFirstSettleDate(LocalDate.of(2025, 6, 1))
            .setMaturityDate(LocalDate.of(2035, 6, 1))
            .setAnnualRate(0.05)
            .addOption(new EmbeddedMandatoryTender(LocalDate.of(2029, 12, 1), 100.0))
            .build();
        for (final OptionConvention convention : List.of(OptionConventions.ONLY_OPTIMAL_CALLS,
                OptionConventions.ALL_NEVER, FIRST_CALL_ALWAYS)) {
            assertRedemption(priceAnalysis(bond, convention, 0.04, SETTLE), 102.1529825803113,
                LocalDate.of(2029, 12, 1), 100.0);
        }
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Coupon day count, roll convention, payment calendar, the date discounted to, price convention, solver (design 3.1
    // to 3.7)
    // ---------------------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("a corporate bond given Actual/365 as its coupon day count counts E and its coupons in actual days")
    void couponDayCountNotTheMarkets() {
        // The 6% corporate bond of 15 March 2025 to 15 March 2030 with an Actual/365 coupon day count: E = 360/M
        // applies only to a 30/360 count (design 3.1), so E is the period's 184 actual days, A = 98 at 21 June 2027.
        // The caller's day count counts the coupons and their accrual (design 10.2, ICMA Rule 251.1, the market's
        // SIMPLE coupon basis of 10.1): each coupon pays 6 x days/365, so the coupon of 15 March to 15 September
        // 2027 pays 6 x 184/365 = 3.0246575342..., and the coupons left pay 6 x (184, 182, 184, 181, 184, 181)/365;
        // accrued is 6 x 98/365 = 1.6109589041... The discount time is unchanged: at 5.5%, v = 1/1.0275,
        // P = sum_{k=0..5} c_k v^(86/184 + k) + 100 v^(5 + 86/184) - 6 x 98/365 = 101.2475431764741175 (Python
        // decimal, 40 digits).
        final FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(CORPORATE)
            .setFirstSettleDate(LocalDate.of(2025, 3, 15))
            .setMaturityDate(LocalDate.of(2030, 3, 15))
            .setAnnualRate(0.06)
            .setCouponDayCount(DayCounts.ACTUAL_365_FIXED)
            .build();
        final LocalDate settle = LocalDate.of(2027, 6, 21);
        assertEquals(DayCounts.ACTUAL_365_FIXED,
            ((CouponPeriodDayCount) bond.getYieldBasis().getDayCount()).getInnerDayCount());
        assertEquals(3.024657534246575342, bond.getCashflows().get(4).getCashAmount(Scenario.empty(), 100.0),
            PRICE_TOLERANCE);
        assertEquals(1.610958904109589041, bond.accruedInterest(settle, Scenario.empty()), PRICE_TOLERANCE);
        assertEquals(101.2475431764741175, bond.priceFromQuote(yieldQuote(0.055, settle, CORPORATE), Scenario.empty()),
            PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("a roll convention the caller gives sets the coupon dates the bond is priced on")
    void rollConvention() {
        // A 4% Treasury note, 30 April 2025 to 30 April 2030. By the market's end-of-month roll its coupons fall on
        // 31 October and 30 April; with no roll they fall on the 30th, 30 October. Settled 20 August 2027, A = 112:
        // with no roll E = 183 (30 April to 30 October 2027), P = sum_{k=0..5} 2 v^(71/183 + k) + 100 v^(5 +
        // 71/183) - 2 * 112/183 = 99.36492799983152 at 4.25%; with the roll E = 184 and P = 99.36454532891314.
        final FixedCouponBond.Builder builder = FixedCouponBond.builder()
            .setMarket(TREASURY)
            .setFirstSettleDate(LocalDate.of(2025, 4, 30))
            .setMaturityDate(LocalDate.of(2030, 4, 30))
            .setAnnualRate(0.04);
        final FixedCouponBond endOfMonth = builder.copy().build();
        final FixedCouponBond noRoll = builder.setRollConvention(RollConventions.NONE).build();
        assertEquals(LocalDate.of(2025, 10, 31), endOfMonth.getCashflows().getFirst().getScheduledDate());
        assertEquals(LocalDate.of(2025, 10, 30), noRoll.getCashflows().getFirst().getScheduledDate());
        assertEquals(99.36454532891314, endOfMonth.priceFromQuote(yieldQuote(0.0425, SETTLE, TREASURY),
            Scenario.empty()), PRICE_TOLERANCE);
        assertEquals(99.36492799983152, noRoll.priceFromQuote(yieldQuote(0.0425, SETTLE, TREASURY),
            Scenario.empty()), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("a payment calendar the caller gives, and a market by configuration that discounts to payment dates")
    void paymentCalendarAndDateDiscountedTo() {
        // A 4% Treasury note, 15 May 2025 to 15 November 2027: its coupons due Sunday 15 November 2026 and Saturday
        // 15 May 2027 are paid on the Mondays after on the market's calendar, and on their days on a calendar with no
        // holidays the caller gives.
        final FixedCouponBond.Builder builder = FixedCouponBond.builder()
            .setMarket(TREASURY)
            .setFirstSettleDate(LocalDate.of(2025, 5, 15))
            .setMaturityDate(LocalDate.of(2027, 11, 15))
            .setAnnualRate(0.04);
        final FixedCouponBond onMarket = builder.copy().build();
        final FixedCouponBond onNone = builder.copy().setHolidayCalendar(Calendars.NONE).build();
        assertEquals(List.of(LocalDate.of(2026, 11, 16), LocalDate.of(2027, 5, 17)),
            paymentDates(onMarket, LocalDate.of(2026, 11, 1), LocalDate.of(2027, 6, 1)));
        assertEquals(List.of(LocalDate.of(2026, 11, 15), LocalDate.of(2027, 5, 15)),
            paymentDates(onNone, LocalDate.of(2026, 11, 1), LocalDate.of(2027, 6, 1)));

        // The Treasury market discounts to the scheduled dates (Appendix B), so the two price alike. Settled 20
        // August 2026, A = 97 of 184, at 4.25%: P = 2 v^(87/184) + 2 v^(1 + 87/184) + 102 v^(2 + 87/184) - 2 *
        // 97/184 = 99.69670887525742.
        final LocalDate settle = LocalDate.of(2026, 8, 20);
        assertEquals(99.69670887525742, onMarket.priceFromQuote(yieldQuote(0.0425, settle, TREASURY),
            Scenario.empty()), PRICE_TOLERANCE);
        assertEquals(99.69670887525742, onNone.priceFromQuote(yieldQuote(0.0425, settle, TREASURY),
            Scenario.empty()), PRICE_TOLERANCE);

        // A market built from the Treasury market's that discounts to payment dates (requirements D-7): the coupon
        // paid 16 November 2026 is 87/184 + 1/181 periods away, the one paid 17 May 2027 1 + 87/184 + 2/184, and the
        // last 2 + 87/184: P = 99.69603571437245.
        final BondMarket paymentDated = CustomBondMarket.builder(TREASURY)
            .setMarketConvention(TREASURY.getMarketConvention().toBuilder()
                .setDiscountTo(MarketConvention.DiscountTo.PAYMENT_DATE)
                .build())
            .build();
        final FixedCouponBond onPaymentDates = builder.copy().setMarket(paymentDated).build();
        assertEquals(99.69603571437245, onPaymentDates.priceFromQuote(yieldQuote(0.0425, settle, paymentDated),
            Scenario.empty()), PRICE_TOLERANCE);
    }

    private static List<LocalDate> paymentDates(final FixedCouponBond bond, final LocalDate from,
            final LocalDate to) {
        return bond.getCashflows().stream()
            .map(Cashflow::getDate)
            .filter(date -> date.isAfter(from) && date.isBefore(to))
            .distinct()
            .toList();
    }

    @Test
    @DisplayName("a dirty price convention adds the accrued interest to the price, and the yield is solved from it")
    void dirtyPriceConvention() {
        // The 6% corporate bond of 15 March 2025 to 15 March 2030 settled 21 June 2027 at 5.5%: the clean price of
        // R-01, 101.24287353149026, plus the accrued 3 * 96/180 = 1.6, is 102.84287353149026.
        final FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(CORPORATE)
            .setFirstSettleDate(LocalDate.of(2025, 3, 15))
            .setMaturityDate(LocalDate.of(2030, 3, 15))
            .setAnnualRate(0.06)
            .setPriceConvention(PriceConvention.DIRTY_PRICE)
            .build();
        final LocalDate settle = LocalDate.of(2027, 6, 21);
        assertEquals(102.84287353149026, bond.priceFromQuote(yieldQuote(0.055, settle, CORPORATE), Scenario.empty()),
            PRICE_TOLERANCE);
        assertEquals(0.055, bond.yieldFromQuote(priceQuote(102.84287353149026, settle, CORPORATE), Scenario.empty()),
            YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("a zero's and an interest-at-maturity bond's yields are solved with the caller's solver settings")
    void callersSolverConfig() {
        // The municipal zero of R-18 at 73.48044396701568 has a yield of 4%; the interest-at-maturity security of
        // R-15 at 99.5 one of 0.04599947386222707. Bounds of 0% to 1% hold neither, and the solver refuses them. A
        // zero with no option has its yield in closed form, with no solver, so this zero is callable at 101 on 1 June
        // 2030: at 4% the zero is worth 100/1.02^10 = 82.03 there, below the call price, so the call is not exercised
        // and the price is the R-18 figure, but the yield is solved.
        final SolverConfig narrow = new SolverConfig(1e-12, 200, 0.0, 0.01);
        final SolverConfig wide = new SolverConfig(1e-12, 200, -0.5, 1.0);
        final ZeroCouponBond zero = ZeroCouponBond.newBuilder()
            .setMarket(MUNICIPAL)
            .setFirstSettleDate(LocalDate.of(2020, 6, 1))
            .setMaturityDate(LocalDate.of(2035, 6, 1))
            .setOfferingYield(0.04)
            .addFullCallOption()
                .setPrice(101.0)
                .setEuropeanOptionStyle()
                    .setExpirationDate(LocalDate.of(2030, 6, 1))
                    .done()
                .done()
            .build();
        final PriceQuote zeroPrice = priceQuote(73.48044396701568, SETTLE, MUNICIPAL);
        // The facade's engine reports the refusal as a MeasureException whose cause is the solver's (F-001 R-31).
        assertThatThrownBy(() -> TestEngines.value(TestEngines.withYieldSolver(zero, Scenario.empty(), narrow), zero,
            zeroPrice, Measures.YIELD)).isInstanceOf(MeasureException.class).cause()
            .satisfies(SolverFailures::notBracketing);
        assertEquals(0.04, TestEngines.value(TestEngines.withYieldSolver(zero, Scenario.empty(), wide), zero, zeroPrice,
            Measures.YIELD), YIELD_TOLERANCE);

        final InterestAtMaturityBond note = InterestAtMaturityBond.newBuilder()
            .setMarket(MUNICIPAL)
            .setFirstSettleDate(LocalDate.of(2026, 1, 15))
            .setMaturityDate(LocalDate.of(2027, 1, 15))
            .setAnnualRate(0.04)
            .setOfferingYield(0.04)
            .build();
        final PriceQuote notePrice = priceQuote(99.5, LocalDate.of(2026, 3, 20), MUNICIPAL);
        assertThatThrownBy(() -> TestEngines.analyze(TestEngines.withYieldSolver(note, Scenario.empty(), narrow), note,
            notePrice, Measures.YIELD, Measures.REDEMPTION_DATE).getDouble(Measures.YIELD))
            .isInstanceOf(MeasureException.class).cause().satisfies(SolverFailures::notBracketing);
        assertEquals(0.04599947386222707, TestEngines.analyze(TestEngines.withYieldSolver(note, Scenario.empty(), wide),
            note, notePrice, Measures.YIELD, Measures.REDEMPTION_DATE).getDouble(Measures.YIELD), YIELD_TOLERANCE);
    }

    // ---------------------------------------------------------------------------------------------------------------
    // A market by configuration (requirements R-22)
    // ---------------------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("a market built by configuration: 30E/360, annual coupons, no final-period basis")
    void marketByConfiguration() {
        // A market that is not a US one: annual coupons and yields on 30E/360, time in coupon periods with E counted
        // (360 days a year by 30E/360), accrual by the coupon-period measure, no final-period basis, discounting to
        // the scheduled date. A 3% bond, 15 March 2025 to 15 March 2030, v = 1/(1 + Y):
        //   settled 21 June 2027, A = 96: P = sum_{k=0..2} 3 v^(264/360 + k) + 100 v^(2 + 264/360) - 3 * 96/360 =
        //   98.70786380375662 at 3.5%;
        //   settled 22 October 2029 in the final period, A = 217, compounded as any other period:
        //   P = 103 v^(143/360) - 3 * 217/360 = 99.79374358665993.
        final InterestRateBasis annual = new InterestRateBasis(DayCounts.THIRTY_E_360, CompoundingMethod.PERIODIC,
            Frequency.ANNUAL);
        final BondMarket market = CustomBondMarket.builder().setCurrency(USD)
            .setName("30E/360 annual")
            .setDefaultCalendar(Calendars.WEEKENDS_ONLY)
            .setDefaultYieldBasis(annual)
            .setDefaultCouponRateBasis(annual)
            .setDateAdjustment(DateAdjustments.FOLLOWING)
            .setDefaultOptionConvention(OptionConventions.ONLY_OPTIMAL_CALLS)
            .setMarketConvention(MarketConvention.builder()
                .setDiscountTime(MarketConvention.DiscountTime.COUPON_PERIODS)
                .setPeriodLength(CouponPeriodDayCount.PeriodLength.COUNTED)
                .setAccrualByCouponPeriodFraction()
                .setDiscountTo(MarketConvention.DiscountTo.SCHEDULED_DATE)
                .setYieldSolverConfig(new SolverConfig(1e-12, 200, -0.5, 1.0))
                .build())
            .build();
        final FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(market)
            .setFirstSettleDate(LocalDate.of(2025, 3, 15))
            .setMaturityDate(LocalDate.of(2030, 3, 15))
            .setAnnualRate(0.03)
            .build();
        assertEquals(Frequency.ANNUAL, bond.getYieldBasis().getFrequency());
        final LocalDate settle = LocalDate.of(2027, 6, 21);
        assertEquals(0.8, bond.accruedInterest(settle, Scenario.empty()), PRICE_TOLERANCE);
        assertEquals(98.70786380375662, bond.priceFromQuote(yieldQuote(0.035, settle, market), Scenario.empty()),
            PRICE_TOLERANCE);
        assertEquals(0.035, bond.yieldFromQuote(priceQuote(98.70786380375662, settle, market), Scenario.empty()),
            YIELD_TOLERANCE);
        assertEquals(99.79374358665993, bond.priceFromQuote(yieldQuote(0.035, LocalDate.of(2029, 10, 22), market),
            Scenario.empty()), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("a market by configuration whose bills yield simple Actual/365 and longer zeros annual on 30E/360")
    void zeroBasesByConfiguration() {
        // A market that is not a US one, whose zero-coupon convention gives a zero of an original term of a year or
        // less a simple yield on Actual/365 Fixed, and a longer zero annual compounding over annual quasi-coupon
        // periods of 30E/360 counted back from maturity, neither being the market's default yield basis (Actual/
        // Actual ISDA, semiannual). Worked outside the code:
        //   a bill issued 1 February 2026, due Sunday 1 November 2026 and paid Monday 2 November (the market's
        //   default FOLLOWING), discounted to the payment date (the default PAYMENT_DATE; F-006 design 11.2), settled
        //   2 March 2026, 245 days to payment: P = 100/(1 + 0.03 * 245/365) = 98.02605075869478 at 3%, and from 98,
        //   y = (100/98 - 1)(365/245) = 0.030403998334027522;
        //   a zero, 15 March 2025 to 15 March 2030, settled 21 June 2027, 96 days (30E/360) into the quasi-coupon
        //   year from 15 March 2027: P = 100 v^(2 + 264/360), v = 1/1.035, = 91.02549386347449 at 3.5%.
        final BondMarket market = CustomBondMarket.builder().setCurrency(USD)
            .setName("Actual/365 bills")
            .setDefaultCalendar(Calendars.WEEKENDS_ONLY)
            .setMarketConvention(MarketConvention.builder()
                .setZeroCouponConvention(ZeroCouponConvention.builder()
                    .setDiscountTime(MarketConvention.DiscountTime.COUPON_PERIODS)
                    .setFrequency(Frequency.ANNUAL)
                    .setCompounding(CompoundingMethod.PERIODIC)
                    .setPeriodDayCount(DayCounts.THIRTY_E_360)
                    .setShortTerm(Period.ofYears(1), YieldBasisRule.of(DayCounts.ACTUAL_365_FIXED,
                        CompoundingMethod.SIMPLE))
                    .build())
                .setYieldSolverConfig(new SolverConfig(1e-12, 200, -0.5, 1.0))
                .build())
            .build();
        final ZeroCouponBond bill = ZeroCouponBond.newBuilder()
            .setMarket(market)
            .setFirstSettleDate(LocalDate.of(2026, 2, 1))
            .setMaturityDate(LocalDate.of(2026, 11, 1))
            .setOfferingYield(0.03)
            .build();
        final LocalDate billSettle = LocalDate.of(2026, 3, 2);
        assertEquals(98.02605075869478, bill.priceFromQuote(yieldQuote(0.03, billSettle, market), Scenario.empty()),
            PRICE_TOLERANCE);
        assertEquals(0.030403998334027522, bill.yieldFromQuote(priceQuote(98.0, billSettle, market),
            Scenario.empty()), YIELD_TOLERANCE);

        final ZeroCouponBond zero = ZeroCouponBond.newBuilder()
            .setMarket(market)
            .setFirstSettleDate(LocalDate.of(2025, 3, 15))
            .setMaturityDate(LocalDate.of(2030, 3, 15))
            .setOfferingYield(0.035)
            .build();
        assertEquals(91.02549386347449, zero.priceFromQuote(yieldQuote(0.035, LocalDate.of(2027, 6, 21), market),
            Scenario.empty()), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("an interest-at-maturity bond's interest follows its accrual basis: simple, or compounded")
    void interestAtMaturityCompounding() {
        // A 5% note on 30/360 compounded annually, 15 January 2026 to 15 January 2029: it pays 100(1.05^3 - 1) =
        // 15.7625 at maturity, and has accrued 100(1.05^1.5 - 1) = 7.592983042575783 on 15 July 2027.
        final InterestAtMaturityBond compounded = InterestAtMaturityBond.newBuilder()
            .setMarket(Markets.DEFAULT_BOND_MARKET)
            .setFirstSettleDate(LocalDate.of(2026, 1, 15))
            .setMaturityDate(LocalDate.of(2029, 1, 15))
            .setAnnualRate(0.05)
            .setAccrualRateBasis(new InterestRateBasis(DayCounts.THIRTY_360_ISDA, CompoundingMethod.PERIODIC,
                Frequency.ANNUAL))
            .setOfferingYield(0.05)
            .build();
        assertEquals(15.7625, compounded.getCashflows().getFirst().getCashAmount(Scenario.empty(), 100.0),
            PRICE_TOLERANCE);
        assertEquals(7.592983042575783, compounded.accruedInterest(LocalDate.of(2027, 7, 15), Scenario.empty()),
            PRICE_TOLERANCE);

        // A municipal note, whose accrual the municipal convention makes simple (G-33(b)(i)(A)'s (DIR/B) R 100):
        // 4% for a year of 30/360 pays 4, and has accrued 4 * 65/360 = 0.7222222222222222 on 20 March 2026.
        final InterestAtMaturityBond simple = InterestAtMaturityBond.newBuilder()
            .setMarket(MUNICIPAL)
            .setFirstSettleDate(LocalDate.of(2026, 1, 15))
            .setMaturityDate(LocalDate.of(2027, 1, 15))
            .setAnnualRate(0.04)
            .setOfferingYield(0.04)
            .build();
        assertEquals(4.0, simple.getCashflows().getFirst().getCashAmount(Scenario.empty(), 100.0), PRICE_TOLERANCE);
        assertEquals(0.7222222222222222, simple.accruedInterest(LocalDate.of(2026, 3, 20), Scenario.empty()),
            PRICE_TOLERANCE);
    }
}
