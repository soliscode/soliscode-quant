/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.List;

import org.hipparchus.exception.MathIllegalArgumentException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.calc.CashflowYieldToWorstCalculations;
import com.soliscode.quant.calc.YieldAnalysis;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.instrument.us.municipal.MunicipalNote;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.OptionConventions;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedPrerefunding;
import com.soliscode.quant.option.style.AmericanOptionStyle;
import com.soliscode.quant.option.style.EuropeanOptionStyle;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static com.soliscode.quant.math.solver.SolverFailures.notBracketing;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// `Bond`'s yield to worst on callable bonds (F-006 design section 12, #49): the lowest of the yields to each in-whole
/// call date and to maturity, MSRB Rule G-15's "lower of call or maturity" (G-15(a)(i)(A)(5)) and FINRA's "the lower of
/// yield to call (if the bond is callable) or yield to maturity, or so-called "yield-to-worst"" (Regulatory Notice
/// 08-52).
///
/// The published example is IFT's, *Introduction to Fixed Income Valuation*, IFT Notes for Level I CFA Program, part 4
/// (https://ift.world/booklets/fixed-income-introduction-to-fixed-income-valuation-part4/; sources.md of F-006): "A bond
/// with 4 years remaining until maturity is currently trading for 101.75 per 100 of par value. The bond offers a 5%
/// coupon rate with interest paid semiannually. The bond is first callable in 2 years", at 102.50 at the end of year 2,
/// 101.50 at the end of year 3 and 100.00 at the end of year 4. IFT: the yield to first call is 2.6342% a half-year,
/// 5.2684% a year; "Yield-to-first-call = 5.27%, Yield-to-second-call = 4.84%, and Yield to maturity = 4.52%"; "The
/// yield-to-worst is 4.52%". Here the bond is issued and settled on 15 January 2026, a coupon date (no accrued
/// interest), on 30/360 ISDA (ISDA 2006 section 4.16(f)), periodic semiannual, and matures 15 January 2030.
///
/// The other figures are worked by hand in Python `decimal` to 50 digits from the periodic formula of SSCM and MSRB
/// Rule G-33(b), outside the code: P = Σ C v^(t_k) + (RV + AI_r) v^(t_r) − AI, v = 1 / (1 + y/2), t in half-years of
/// 30/360 from settlement, AI_r the coupon accrued to a redemption between coupon dates (F-006 R-06), and in a final
/// coupon period the simple discount 1 / (1 + y · days / 360) (G-33(b)(i)(B)(2), F-006 design section 3.2).
///
/// Tolerances, in decimal yield or per 100: 1e-10 against the Python figures, with a solver accuracy of 1e-12; the
/// published figures at their own rounding, 5e-7 on IFT's half-year 2.6342% and 5e-5 on its 4.84% and 4.52%; and the
/// default solver's accuracy, 1e-5, where the default solver is the subject.
@DisplayName("A callable bond's yield to worst")
class BondYieldToWorstTest {

    private static final double TOLERANCE = 1e-10;
    private static final double PUBLISHED_HALF_YEAR_TOLERANCE = 5e-7;
    private static final double PUBLISHED_TOLERANCE = 5e-5;
    private static final double DEFAULT_SOLVER_TOLERANCE = BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG.getAccuracy();

    private static final SolverConfig PRECISE = new SolverConfig(1e-12, 200, -0.5, 1.0);

    private static final InterestRateBasis SEMIANNUAL = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
        CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
    private static final InterestRateBasis ANNUAL = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
        CompoundingMethod.PERIODIC, Frequency.ANNUAL);
    private static final BondMarket MARKET = Markets.DEFAULT_BOND_MARKET.withBasis(SEMIANNUAL);

    private static final LocalDate TRADE = LocalDate.of(2026, 1, 14);
    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 15);
    private static final LocalDate YEAR_2 = LocalDate.of(2028, 1, 15);
    private static final LocalDate YEAR_3 = LocalDate.of(2029, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2030, 1, 15);

    private static final EmbeddedOption CALL_YEAR_2 = call(YEAR_2, 102.5);
    private static final EmbeddedOption CALL_YEAR_3 = call(YEAR_3, 101.5);
    private static final EmbeddedOption CALL_YEAR_4 = call(MATURITY, 100.0);

    private static EmbeddedOption call(final LocalDate date, final double price) {
        return new EmbeddedFullCallOption(price, new EuropeanOptionStyle(date, 0), false);
    }

    private static FixedCouponBond.Builder builder() {
        return FixedCouponBond.builder().setMarket(MARKET).setBasis(SEMIANNUAL).setFirstSettleDate(SETTLE)
            .setMaturityDate(MATURITY).setAnnualRate(0.05);
    }

    private static Bond bond(final EmbeddedOption... options) {
        final FixedCouponBond.Builder builder = builder();
        for (final EmbeddedOption option : options) {
            builder.addOption(option);
        }
        return builder.build();
    }

    /// IFT's bond, callable at the end of years 2, 3 and 4.
    private static Bond ift() {
        return bond(CALL_YEAR_2, CALL_YEAR_3, CALL_YEAR_4);
    }

    private static PriceQuote priceQuote(final double price) {
        return new PriceQuote(price, TRADE, SETTLE, MARKET);
    }

    private static YieldQuote yieldQuote(final double yield) {
        return new YieldQuote(yield, TRADE, SETTLE, MARKET);
    }

    @Test
    @DisplayName("IFT's example: the yield to worst is 4.52%, to maturity")
    void publishedExample() {
        final Bond bond = ift();
        final YieldAnalysis analysis = bond.yieldToWorstAnalysisFromPrice(priceQuote(101.75), Scenario.empty(),
            PRECISE);

        assertEquals(0.0452, analysis.getYield(), PUBLISHED_TOLERANCE);
        assertEquals(0.045168790977953701137, analysis.getYield(), TOLERANCE);
        assertEquals(0.045168790977953701137,
            bond.yieldToWorstFromPrice(priceQuote(101.75), Scenario.empty(), PRECISE), TOLERANCE);
        // The redemption that sets the worst: maturity at 100 (the call at the end of year 4 at 100 is the same).
        assertEquals(MATURITY, analysis.getPriceToDate());
        assertEquals(100.0, analysis.getRedemptionPrice(), TOLERANCE);
    }

    @Test
    @DisplayName("IFT's example: the yields to the first and second calls are 5.2684% and 4.84%")
    void publishedYieldsToCalls() {
        // Each through the yield to that call alone, the call always exercised.
        final double toFirst = bond(CALL_YEAR_2).withOptionConvention(OptionConventions.FIRST_CALL)
            .yieldFromPrice(priceQuote(101.75), Scenario.empty(), PRECISE);
        assertEquals(0.026342, toFirst / 2, PUBLISHED_HALF_YEAR_TOLERANCE);
        assertEquals(0.052683084674687659883, toFirst, TOLERANCE);

        final double toSecond = bond(CALL_YEAR_3).withOptionConvention(OptionConventions.FIRST_CALL)
            .yieldFromPrice(priceQuote(101.75), Scenario.empty(), PRECISE);
        assertEquals(0.0484, toSecond, PUBLISHED_TOLERANCE);
        assertEquals(0.048369186270110826551, toSecond, TOLERANCE);
    }

    @Test
    @DisplayName("at a high price the first call is worst, and the analysis names it")
    void callIsWorst() {
        final Bond bond = ift();
        // At 112: to the first call 0.230540%, the second 1.393270%, maturity 1.872249%.
        final YieldAnalysis fromPrice = bond.yieldToWorstAnalysisFromPrice(priceQuote(112.0), Scenario.empty(),
            PRECISE);
        assertEquals(0.0023054027921009400550, fromPrice.getYield(), TOLERANCE);
        assertEquals(YEAR_2, fromPrice.getPriceToDate());
        assertEquals(102.5, fromPrice.getRedemptionPrice(), TOLERANCE);

        // At 2%: to the first call 108.255399, the second 110.106283, maturity 111.477517.
        assertEquals(108.25539918878459828, bond.priceFromYieldToWorst(yieldQuote(0.02), Scenario.empty()), TOLERANCE);
        final YieldAnalysis fromYield = bond.priceAnalysisFromYieldToWorst(yieldQuote(0.02), Scenario.empty());
        assertEquals(108.25539918878459828, fromYield.getPrice(), TOLERANCE);
        assertEquals(YEAR_2, fromYield.getPriceToDate());
        assertEquals(102.5, fromYield.getRedemptionPrice(), TOLERANCE);
    }

    @Test
    @DisplayName("a pre-refunded bond is priced to its pre-refunding, never to maturity after it")
    void prerefunded() {
        final Bond bond = bond(CALL_YEAR_2, CALL_YEAR_3, CALL_YEAR_4, new EmbeddedPrerefunding(YEAR_3, 101.5));
        // At 6%: to the first call 100.362668, to the pre-refunding 98.547631, and to maturity 96.490154, which the
        // calculation gave before #49, though maturity cannot be reached after the pre-refunding.
        assertEquals(98.547630663086387449, bond.priceFromYieldToWorst(yieldQuote(0.06), Scenario.empty()), TOLERANCE);
        final YieldAnalysis analysis = bond.priceAnalysisFromYieldToWorst(yieldQuote(0.06), Scenario.empty());
        assertEquals(YEAR_3, analysis.getPriceToDate());
        assertEquals(101.5, analysis.getRedemptionPrice(), TOLERANCE);
    }

    @Test
    @DisplayName("a call between coupon dates is paid the coupon accrued to it")
    void callBetweenCouponDates() {
        // Callable on 15 April 2028 at 101, 2.25 years (4.5 half-years) after settlement, with 90 days of the coupon
        // from 15 January accrued: 2.5 × 90/180 = 1.25. At 2%: Σ_{k=1..4} 2.5 v^k + 102.25 v^4.5 = 107.527507, below
        // maturity's 111.477517.
        final LocalDate callDate = LocalDate.of(2028, 4, 15);
        final Bond bond = bond(call(callDate, 101.0));
        final YieldAnalysis analysis = bond.priceAnalysisFromYieldToWorst(yieldQuote(0.02), Scenario.empty());
        assertEquals(107.52750722051454436, analysis.getPrice(), TOLERANCE);
        assertEquals(callDate, analysis.getPriceToDate());
        assertEquals(101.0, analysis.getRedemptionPrice(), TOLERANCE);
        assertEquals(0.02, bond.yieldToWorstFromPrice(priceQuote(107.52750722051454436), Scenario.empty(), PRECISE),
            TOLERANCE);
    }

    @Test
    @DisplayName("a municipal American call is tried after notice, in the final period's basis, with accrued coupon")
    void municipalAmericanCall() {
        // A 5% municipal bond issued 15 March 2026, due 15 March 2030, callable at 100.5 from 15 March 2027 on 30
        // days' notice. Traded 14 December 2028: notice may first be given a day after trade (G-15(c)(iv)(B)), so the
        // earliest call is 14 December + 1 + 30 = 14 January 2029. Settled 15 December 2028, 90 days (30/360) into
        // the period from 15 September, so AI = 5 × 90/360 = 1.25, and the call is in the same, final, period of its
        // stream: P = (100.5 + 5 × 119/360) / (1 + 0.04 × 29/360) − 1.25 = 100.574676 at 4%. To maturity, SSCM's
        // periodic formula with DSC/E = 1/2 gives 101.201339; a call the day after settlement would give 100.502583.
        final LocalDate trade = LocalDate.of(2028, 12, 14);
        final LocalDate settle = LocalDate.of(2028, 12, 15);
        final BondMarket municipal = Markets.US_MUNICIPAL_BOND_MARKET;
        final Bond bond = FixedCouponBond.builder().setMarket(municipal).setFirstSettleDate(LocalDate.of(2026, 3, 15))
            .setMaturityDate(LocalDate.of(2030, 3, 15)).setAnnualRate(0.05)
            .addOption(new EmbeddedFullCallOption(100.5,
                new AmericanOptionStyle(LocalDate.of(2027, 3, 15), LocalDate.of(2030, 3, 15), 30), false))
            .build();
        final YieldQuote quote = new YieldQuote(0.04, trade, settle, municipal);

        assertEquals(1.25, bond.accruedInterest(settle, Scenario.empty()), TOLERANCE);
        final YieldAnalysis analysis = bond.priceAnalysisFromYieldToWorst(quote, Scenario.empty());
        assertEquals(100.57467604385867759, analysis.getPrice(), TOLERANCE);
        assertEquals(LocalDate.of(2029, 1, 14), analysis.getPriceToDate());
        assertEquals(100.5, analysis.getRedemptionPrice(), TOLERANCE);
        // The municipal market's own convention, ONLY_OPTIMAL_CALLS, gives the same price through the walk.
        assertEquals(bond.priceFromYield(quote, Scenario.empty()), analysis.getPrice(), TOLERANCE);
    }

    @Test
    @DisplayName("a callable zero is priced to its call by the zero's walk")
    void callableZero() {
        // Issued and settled 15 January 2026, due 15 January 2030, callable at 90 on 15 April 2028, between its
        // quasi-coupon dates. At 4%, v = 1/1.02: to the call 90 v^4.5 = 82.326895, to maturity 100 v^8 = 85.349037.
        final LocalDate callDate = LocalDate.of(2028, 4, 15);
        final Bond zero = ZeroCouponBond.newBuilder().setMarket(MARKET).setYieldBasis(SEMIANNUAL)
            .setFirstSettleDate(SETTLE).setMaturityDate(MATURITY).setOfferingYield(0.04)
            .addOption(call(callDate, 90.0)).build();
        final YieldAnalysis analysis = zero.priceAnalysisFromYieldToWorst(yieldQuote(0.04), Scenario.empty());
        assertEquals(82.326895080335277385, analysis.getPrice(), TOLERANCE);
        assertEquals(callDate, analysis.getPriceToDate());
        assertEquals(90.0, analysis.getRedemptionPrice(), TOLERANCE);
        assertEquals(0.04, zero.yieldToWorstFromPrice(priceQuote(82.326895080335277385), Scenario.empty(), PRECISE),
            TOLERANCE);
    }

    @Test
    @DisplayName("an interest-at-maturity security's call pays the interest accrued since issue")
    void callableInterestAtMaturity() {
        // InterestAtMaturityBond takes no options, so the calculation is given its cash flows with a call. A 4%
        // municipal note issued 15 March 2028, due 15 March 2029, settled 15 June 2028 (A = 90), callable at 100.25
        // on 15 December 2028 (270 days from issue). MSRB Rule G-33(b)(i)(A) at 1%: to maturity
        // (100 + 4) / (1 + (270/360) 0.01) − 1 = 102.225806; to the call (100.25 + (270/360) 4) /
        // (1 + (180/360) 0.01) − 1 = 101.736318.
        final MunicipalNote note = MunicipalNote.builder().setFirstSettleDate(LocalDate.of(2028, 3, 15))
            .setMaturityDate(LocalDate.of(2029, 3, 15)).setAnnualRate(0.04).build();
        final LocalDate settle = LocalDate.of(2028, 6, 15);
        final LocalDate callDate = LocalDate.of(2028, 12, 15);
        final YieldAnalysis analysis = CashflowYieldToWorstCalculations.priceFromYieldToWorstAnalysis(
            note.getCashflows(), 0.01, note.getYieldBasis(), settle.minusDays(1), settle, note.getPriceConvention(),
            List.of(call(callDate, 100.25)), Scenario.empty(), Cashflow::getScheduledDate);
        assertEquals(101.73631840796019900, analysis.getPrice(), TOLERANCE);
        assertEquals(callDate, analysis.getPriceToDate());
    }

    @Test
    @DisplayName("the yield to worst agrees with the walk under ONLY_OPTIMAL_CALLS")
    void agreesWithOnlyOptimalCalls() {
        // F-006 design section 3.5: a cross-check of two of the library's paths, not an independent source.
        final Bond bond = ift();
        final Bond optimal = bond.withOptionConvention(OptionConventions.ONLY_OPTIMAL_CALLS);
        for (final double y : new double[] {0.02, 0.045, 0.06}) {
            assertEquals(optimal.priceFromYield(yieldQuote(y), Scenario.empty()),
                bond.priceFromYieldToWorst(yieldQuote(y), Scenario.empty()), TOLERANCE);
        }
        for (final double p : new double[] {101.75, 112.0, 98.0}) {
            assertEquals(optimal.yieldFromPrice(priceQuote(p), Scenario.empty(), PRECISE),
                bond.yieldToWorstFromPrice(priceQuote(p), Scenario.empty(), PRECISE), TOLERANCE);
        }
    }

    @Test
    @DisplayName("a yield to worst outside the solver's bounds is refused")
    void yieldToWorstOutsideBounds() {
        final SolverConfig belowWorst = new SolverConfig(1e-12, 200, -0.5, 0.03);
        notBracketing(assertThrows(MathIllegalArgumentException.class,
            () -> ift().yieldToWorstFromPrice(priceQuote(101.75), Scenario.empty(), belowWorst)));
    }

    @Test
    @DisplayName("a call whose own yield is outside the solver's bounds does not refuse the yield to worst")
    void callOutsideBounds() {
        // Callable at 102 three months after settlement, at 95: the yield to the call, 36.245%, is above the default
        // bounds (-10% to 20%), and the yield to worst is the yield to maturity, 6.437747%.
        final Bond bond = bond(call(LocalDate.of(2026, 4, 15), 102.0));
        assertEquals(0.064377467219254058395, bond.yieldToWorstFromPrice(priceQuote(95.0), Scenario.empty()),
            DEFAULT_SOLVER_TOLERANCE);
    }

    @Test
    @DisplayName("the calculation's forms with the conventions refuse a null argument, naming it")
    void nullArguments() {
        final Bond bond = ift();
        final List<EmbeddedOption> options = bond.getOptions();
        assertNullNamed("discountTo", () -> CashflowYieldToWorstCalculations.priceFromYieldToWorst(
            bond.getCashflows(), 0.04, SEMIANNUAL, TRADE, SETTLE, bond.getPriceConvention(), options,
            Scenario.empty(), null));
        assertNullNamed("options", () -> CashflowYieldToWorstCalculations.yieldToWorstFromPrice(
            bond.getCashflows(), 101.75, SEMIANNUAL, TRADE, SETTLE, bond.getPriceConvention(), null,
            Scenario.empty(), Cashflow::getDate));
        assertNullNamed("scenario", () -> CashflowYieldToWorstCalculations.yieldToWorstFromPriceAnalysis(
            bond.getCashflows(), 101.75, SEMIANNUAL, TRADE, SETTLE, bond.getPriceConvention(), options, null,
            Cashflow::getDate));
        assertNullNamed("solverConfig", () -> CashflowYieldToWorstCalculations.yieldToWorstFromPrice(
            bond.getCashflows(), 101.75, SEMIANNUAL, TRADE, SETTLE, bond.getPriceConvention(), options,
            Scenario.empty(), null, Cashflow::getDate));
        assertNullNamed("yieldBasis", () -> CashflowYieldToWorstCalculations.priceFromYieldToWorstAnalysis(
            bond.getCashflows(), 0.04, null, TRADE, SETTLE, bond.getPriceConvention(), options, Scenario.empty(),
            Cashflow::getDate));
        assertNullNamed("basis", () -> bond.yieldToWorstFromPrice(priceQuote(101.75), null, Scenario.empty()));
    }

    private static void assertNullNamed(final String name, final Executable call) {
        final NullPointerException e = assertThrows(NullPointerException.class, call);
        assertEquals(name, e.getMessage());
    }

    @Test
    @DisplayName("a yield to worst is stated in the basis the caller or the quote names")
    void basis() {
        final Bond bond = ift();
        // Annual compounding on 30/360, at 101.75: to maturity 4.567885%, the first call 5.337696%, the second
        // 4.895408%.
        assertEquals(0.045678845897556219054, bond.yieldToWorstFromPrice(priceQuote(101.75), ANNUAL, Scenario.empty()),
            DEFAULT_SOLVER_TOLERANCE);
        // A yield quote that names the annual basis, at 4%: to maturity 103.809610, the first call 104.290865, the
        // second 104.245980.
        final YieldQuote annual = new YieldQuote(0.04, TRADE, SETTLE, MARKET, ANNUAL);
        assertEquals(103.80961045400619689, bond.priceFromYieldToWorst(annual, Scenario.empty()), TOLERANCE);
    }
}
