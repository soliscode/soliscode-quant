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

import org.apache.commons.math3.exception.NoBracketingException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.instrument.spec.us.municipal.MunicipalFixedCouponBondSpec;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.CustomBondMarket;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.ActualOverYDayCount;
import com.soliscode.quant.time.daycount.CouponPeriodDayCount;
import com.soliscode.quant.time.daycount.DayCounts;
import com.soliscode.quant.time.daycount.IssueDateDayCount;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;

/// Bonds take their market's convention when they are built (F-006 design sections 3.1 to 3.8 and 4): the yield
/// basis, the coupons' amounts and accrual, the options' days of notice after trade, the zero-coupon basis, a quote's
/// basis and the yield solver. Each figure is worked outside the code from the source's formula, with Python's
/// `decimal` at 40 digits; the working is in each test's comment.
@DisplayName("Bonds built from their market's convention")
class MarketConventionBondTest {

    /// The double arithmetic of a price over a few periods, far finer than any figure a source prints.
    private static final double PRICE_TOLERANCE = 1e-9;

    /// A yield solved to the US markets' accuracy of 1e-12 (F-006 design section 3.7), with room for the price's
    /// rounding.
    private static final double YIELD_TOLERANCE = 1e-9;

    /// A 4% Treasury note, 15 May 2025 to 15 May 2030, semiannual, on the Treasury market's defaults.
    private static FixedCouponBond treasuryNote() {
        return FixedCouponBond.builder()
            .setMarket(Markets.US_TREASURY_BOND_MARKET)
            .setFirstSettleDate(LocalDate.of(2025, 5, 15))
            .setMaturityDate(LocalDate.of(2030, 5, 15))
            .setAnnualRate(0.04)
            .build();
    }

    /// A 6% corporate bond paying on the last day of February and August, 31 August 2025 to 31 August 2030.
    private static FixedCouponBond.Builder corporateMonthEnd() {
        return FixedCouponBond.builder()
            .setMarket(Markets.US_CORPORATE_BOND_MARKET)
            .setFirstSettleDate(LocalDate.of(2025, 8, 31))
            .setMaturityDate(LocalDate.of(2030, 8, 31))
            .setAnnualRate(0.06);
    }

    private static YieldQuote yieldQuote(final double yield, final LocalDate settle, final BondMarket market) {
        return new YieldQuote(yield, settle.minusDays(1), settle, market);
    }

    private static PriceQuote priceQuote(final double price, final LocalDate settle, final BondMarket market) {
        return new PriceQuote(price, settle.minusDays(1), settle, market);
    }

    @Test
    @DisplayName("a Treasury bond's yield basis is its coupon periods at its frequency, simple over the final period")
    void treasuryYieldBasis() {
        final InterestRateBasis basis = treasuryNote().getYieldBasis();

        assertThat(basis.getDayCount()).isInstanceOf(CouponPeriodDayCount.class);
        final CouponPeriodDayCount periods = (CouponPeriodDayCount) basis.getDayCount();
        assertEquals(6, periods.getMonths());
        assertEquals(DayCounts.ACTUAL_ACTUAL_ICMA, periods.getInnerDayCount());
        assertEquals(CouponPeriodDayCount.PeriodLength.COUNTED, periods.getPeriodLength());
        assertEquals(Frequency.SEMIANNUAL, basis.getFrequency());
        assertEquals(CompoundingMethod.PERIODIC, basis.getCompounding());
        assertThat(basis.getFinalPeriodBasis())
            .contains(new InterestRateBasis(periods, CompoundingMethod.SIMPLE, Frequency.SEMIANNUAL));
    }

    @Test
    @DisplayName("a Treasury bond is priced by SSCM's periodic formula, and by simple interest in its final period")
    void treasuryPrice() {
        final FixedCouponBond note = treasuryNote();
        // R-01, settlement 20 August 2027 in the period 15 May to 15 November 2027: A = 97, E = 184 actual days,
        // N = 6 coupons of 2 to go. P = 100/1.0225^(5 + 87/184) + sum_{K=1..6} 2/1.0225^(K - 1 + 87/184)
        // - 2 * 97/184 = 98.72054925855186 (Python decimal).
        final LocalDate settle = LocalDate.of(2027, 8, 20);
        assertEquals(98.72054925855186,
            note.priceFromYield(yieldQuote(0.045, settle, note.getMarket()), Scenario.empty()), PRICE_TOLERANCE);
        // Accrued interest by the coupon-period measure, (A/E)(R/M) = 97/184 * 2 = 1.0543478260869565.
        assertEquals(1.0543478260869565, note.accruedInterest(settle, Scenario.empty()), PRICE_TOLERANCE);

        // R-02, settlement 10 January 2030 in the final period 15 November 2029 to 15 May 2030: A = 56, E = 181.
        // P = 102 / (1 + (125/181) * 0.0225) - 2 * 56/181 = 99.82052182799476.
        final LocalDate finalSettle = LocalDate.of(2030, 1, 10);
        assertEquals(99.82052182799476,
            note.priceFromYield(yieldQuote(0.045, finalSettle, note.getMarket()), Scenario.empty()),
            PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("a corporate bond paying on month ends takes 30/360 PSA as its inner day count")
    void corporateMonthEndTakesPsa() {
        final FixedCouponBond bond = corporateMonthEnd().build();
        final CouponPeriodDayCount periods = (CouponPeriodDayCount) bond.getYieldBasis().getDayCount();
        assertEquals(DayCounts.THIRTY_360_PSA, periods.getInnerDayCount());
        assertEquals(CouponPeriodDayCount.PeriodLength.NOMINAL, periods.getPeriodLength());
        // The coupon basis itself stays the market's 30/360 ISDA.
        assertEquals(DayCounts.THIRTY_360_ISDA, bond.getCouponBasis().getDayCount());

        // Accrued interest at 15 March 2027 in the period from 28 February 2027 (FINRA Rule 11620(b), E = 360/2 =
        // 180; TBMA SF E.1, a period starting on the last day of February starts on the 30th): 30/360 PSA counts
        // 30 * (3 - 2) + (15 - 30) = 15 days, so (A/E)(R/M) = 15/180 * 3 = 0.25.
        assertEquals(0.25, bond.accruedInterest(LocalDate.of(2027, 3, 15), Scenario.empty()), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("a corporate bond not paying on month ends keeps 30/360 ISDA as its inner day count")
    void corporateMidMonthKeepsIsda() {
        final FixedCouponBond bond = corporateMonthEnd()
            .setFirstSettleDate(LocalDate.of(2025, 8, 15))
            .setMaturityDate(LocalDate.of(2030, 8, 15))
            .build();
        final CouponPeriodDayCount periods = (CouponPeriodDayCount) bond.getYieldBasis().getDayCount();
        assertEquals(DayCounts.THIRTY_360_ISDA, periods.getInnerDayCount());
    }

    @Test
    @DisplayName("a caller's coupon day count is the inner day count, even for a bond paying on month ends")
    void callersCouponDayCountIsInner() {
        final FixedCouponBond bond = corporateMonthEnd().setCouponDayCount(DayCounts.THIRTY_360_ISDA).build();
        final CouponPeriodDayCount periods = (CouponPeriodDayCount) bond.getYieldBasis().getDayCount();
        assertEquals(DayCounts.THIRTY_360_ISDA, periods.getInnerDayCount());
        // 30/360 ISDA counts 15 March 2027 from 28 February 2027 as 30 * (3 - 2) + (15 - 28) = 17 days:
        // 17/180 * 3 = 0.28333333333333333.
        assertEquals(0.28333333333333333, bond.accruedInterest(LocalDate.of(2027, 3, 15), Scenario.empty()),
            PRICE_TOLERANCE);
        // A copy of the bond keeps the caller's coupon day count; a copy of the market's bond takes PSA again.
        assertEquals(DayCounts.THIRTY_360_ISDA,
            ((CouponPeriodDayCount) FixedCouponBond.builder(bond).build().getYieldBasis().getDayCount())
                .getInnerDayCount());
        assertEquals(DayCounts.THIRTY_360_PSA,
            ((CouponPeriodDayCount) FixedCouponBond.builder(corporateMonthEnd().build()).build().getYieldBasis()
                .getDayCount()).getInnerDayCount());
    }

    @Test
    @DisplayName("a caller's yield basis is used as given, with its final-period basis")
    void callersYieldBasisAsGiven() {
        final FixedCouponBond plain = FixedCouponBond.builder(treasuryNote())
            .setYieldBasis(InterestRateBases.DEFAULT)
            .build();
        assertEquals(InterestRateBases.DEFAULT, plain.getYieldBasis());

        final InterestRateBasis withFinal = InterestRateBases.DEFAULT
            .withFinalPeriodBasis(InterestRateBases.DEFAULT.withCompounding(CompoundingMethod.SIMPLE));
        final FixedCouponBond given = FixedCouponBond.builder(treasuryNote()).setYieldBasis(withFinal).build();
        assertEquals(withFinal, given.getYieldBasis());
        assertEquals(withFinal, FixedCouponBond.builder(given).build().getYieldBasis());
    }

    @Test
    @DisplayName("a municipal coupon accrues R x days / 360 by 30/360 ISDA")
    void municipalAccrual() {
        final FixedCouponBond bond = MunicipalFixedCouponBondSpec.builder()
            .setFirstSettleDate(LocalDate.of(2025, 8, 31))
            .setMaturityDate(LocalDate.of(2035, 8, 31))
            .setAnnualRate(0.05)
            .build();
        // MSRB Rule G-33(a), Rate x Par x days / 360: from 31 August 2026 to 15 November 2026, 30/360 ISDA counts
        // 30 * (11 - 8) + (15 - 30) = 75 days, so 5 * 75/360 = 1.0416666666666667. The period to 28 February 2027 is
        // 178 days by 30/360, so (A/E)(R/M) = 75/178 * 2.5 = 1.0533707865 would differ.
        assertEquals(1.0416666666666667, bond.accruedInterest(LocalDate.of(2026, 11, 15), Scenario.empty()),
            PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("a callable municipal's option takes the market's notice one day after trade")
    void municipalNoticeAfterTrade() {
        final FixedCouponBond bond = MunicipalFixedCouponBondSpec.builder()
            .setFirstSettleDate(LocalDate.of(2025, 6, 1))
            .setMaturityDate(LocalDate.of(2035, 6, 1))
            .setAnnualRate(0.05)
            .addFullCallOption()
                .setPrice(100.0)
                .setEuropeanOptionStyle()
                    .setExpirationDate(LocalDate.of(2030, 6, 1))
                    .done()
                .done()
            .build();
        // MSRB Rule G-15(c)(iv)(B): notice "may be issued on the day after trade date".
        assertEquals(1, bond.getOptions().getFirst().getExerciseStyle().getNoticeAfterTradeDays());
    }

    @Test
    @DisplayName("a municipal interest-at-maturity bond is priced by G-33(b)(i)(A) on 30/360 from its issue date")
    void municipalInterestAtMaturity() {
        final InterestAtMaturityBond bond = InterestAtMaturityBond.newBuilder()
            .setMarket(Markets.US_MUNICIPAL_BOND_MARKET)
            .setFirstSettleDate(LocalDate.of(2026, 1, 15))
            .setMaturityDate(LocalDate.of(2027, 1, 15))
            .setAnnualRate(0.04)
            .setOfferingYield(0.04)
            .build();
        assertEquals(new InterestRateBasis(new IssueDateDayCount(LocalDate.of(2026, 1, 15), DayCounts.THIRTY_360_ISDA),
            CompoundingMethod.SIMPLE, Frequency.SEMIANNUAL), bond.getYieldBasis());
        // G-33(b)(i)(A), settlement 20 March 2026: DIR = 360 and A = 30 * 2 + (20 - 15) = 65 by 30/360, B = 360.
        // P = (100 + 360/360 * 4) / (1 + (295/360) * 0.045) - (65/360) * 4 = 99.57916415511352.
        assertEquals(99.57916415511352, bond.priceFromYield(
            yieldQuote(0.045, LocalDate.of(2026, 3, 20), bond.getMarket()), Scenario.empty()), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("a 26-week Treasury bill takes Appendix B VI's basis, the same at two settlement dates")
    void treasuryBill() {
        final ZeroCouponBond bill = ZeroCouponBond.newBuilder()
            .setMarket(Markets.US_TREASURY_BOND_MARKET)
            .setFirstSettleDate(LocalDate.of(1982, 12, 30))
            .setMaturityDate(LocalDate.of(1983, 6, 30))
            .setOfferingYield(0.08)
            .build();
        assertEquals(new InterestRateBasis(new ActualOverYDayCount(LocalDate.of(1982, 12, 30)),
            CompoundingMethod.SIMPLE_FRACTION, Frequency.SEMIANNUAL), bill.getYieldBasis());
        assertThat(bill.getYieldBasis().getFinalPeriodBasis()).isEmpty();

        // VI.D.1, i = ((100 - P)/P)(y/r), y = 365 (30 December 1982 to 30 December 1983 holds no 29 February).
        // At issue, r = 182: P = 95.934567 gives i = 4.065433/95.934567 * 365/182 = 0.0849871302797045.
        final LocalDate issue = LocalDate.of(1982, 12, 30);
        assertEquals(0.0849871302797045,
            bill.yieldFromPrice(priceQuote(95.934567, issue, bill.getMarket()), Scenario.empty()), YIELD_TOLERANCE);
        // On 30 March 1983, r = 92, the same y: P = 98 gives i = 2/98 * 365/92 = 0.0809671694764862.
        final LocalDate later = LocalDate.of(1983, 3, 30);
        assertEquals(0.0809671694764862,
            bill.yieldFromPrice(priceQuote(98.0, later, bill.getMarket()), Scenario.empty()), YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("a 10-year Treasury zero takes SSCM's basis in half-years from maturity, the same at two settlements")
    void treasuryZero() {
        final ZeroCouponBond zero = ZeroCouponBond.newBuilder()
            .setMarket(Markets.US_TREASURY_BOND_MARKET)
            .setFirstSettleDate(LocalDate.of(2020, 5, 15))
            .setMaturityDate(LocalDate.of(2030, 5, 15))
            .setOfferingYield(0.04)
            .build();
        final CouponPeriodDayCount periods = (CouponPeriodDayCount) zero.getYieldBasis().getDayCount();
        assertEquals(6, periods.getMonths());
        assertEquals(LocalDate.of(2030, 5, 15), periods.getAnchor());
        assertEquals(CompoundingMethod.PERIODIC, zero.getYieldBasis().getCompounding());
        assertThat(zero.getYieldBasis().getFinalPeriodBasis())
            .contains(new InterestRateBasis(periods, CompoundingMethod.SIMPLE, Frequency.SEMIANNUAL));
        assertThat(zero.getPeriodDates()).hasSize(21)
            .startsWith(LocalDate.of(2020, 5, 15)).endsWith(LocalDate.of(2030, 5, 15));

        // SSCM with a zero coupon, settlement 20 August 2025: A = 97, E = 184 actual days in the quasi-coupon period
        // 15 May to 15 November 2025, 10 periods to go. P = 100 / 1.02^(9 + 87/184) = 82.89571247357816.
        assertEquals(82.89571247357816, zero.priceFromYield(
            yieldQuote(0.04, LocalDate.of(2025, 8, 20), zero.getMarket()), Scenario.empty()), PRICE_TOLERANCE);
        // In the final quasi-coupon period, 15 November 2029 to 15 May 2030, simple interest: settlement
        // 10 January 2030, A = 56, E = 181. P = 100 / (1 + (125/181) * 0.02) = 98.63760217983651.
        assertEquals(98.63760217983651, zero.priceFromYield(
            yieldQuote(0.04, LocalDate.of(2030, 1, 10), zero.getMarket()), Scenario.empty()), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("a quote may name its basis: a bill's discount rate from a price, and a price from a discount rate")
    void quoteBasis() {
        final InterestRateBasis discount = new InterestRateBasis(DayCounts.ACTUAL_360,
            CompoundingMethod.SIMPLE_DISCOUNT, Frequency.SEMIANNUAL);
        final ZeroCouponBond bill = ZeroCouponBond.newBuilder()
            .setMarket(Markets.US_TREASURY_BOND_MARKET)
            .setFirstSettleDate(LocalDate.of(1982, 12, 30))
            .setMaturityDate(LocalDate.of(1983, 6, 30))
            .setOfferingYield(0.08)
            .build();
        // Appendix B VI.C's example: the 26-week bill issued 30 December 1982, due 30 June 1983, at 95.934567 has
        // d = .080415158 (printed to nine places).
        assertEquals(0.080415158, bill.yieldFromPrice(
            priceQuote(95.934567, LocalDate.of(1982, 12, 30), bill.getMarket()), discount, Scenario.empty()), 5e-10);

        // Appendix B VI.A's example: the bill issued 24 November 1989, due 22 February 1990, at a discount rate of
        // 7.610%, r = 90: P = 100(1 - .0761 * 90/360) = 98.097500 (printed to six places).
        final ZeroCouponBond vi = ZeroCouponBond.newBuilder()
            .setMarket(Markets.US_TREASURY_BOND_MARKET)
            .setFirstSettleDate(LocalDate.of(1989, 11, 24))
            .setMaturityDate(LocalDate.of(1990, 2, 22))
            .setOfferingYield(0.08)
            .build();
        final LocalDate settle = LocalDate.of(1989, 11, 24);
        final YieldQuote quote = YieldQuote.builder()
            .setYield(0.0761)
            .setTradeDate(settle)
            .setSettleDate(settle)
            .setMarket(vi.getMarket())
            .setBasis(discount)
            .build();
        assertThat(quote.getBasis()).contains(discount);
        assertEquals(98.0975, vi.priceFromYield(quote, Scenario.empty()), 5e-7);
    }

    @Test
    @DisplayName("the yield is solved with the market's solver configuration, or the caller's in its place")
    void solverConfig() {
        final FixedCouponBond note = treasuryNote();
        final LocalDate settle = LocalDate.of(2027, 8, 20);
        // The price of the R-01 test at 4.5%.
        final PriceQuote quote = priceQuote(98.72054925855186, settle, note.getMarket());
        assertEquals(0.045, note.yieldFromPrice(quote, Scenario.empty()), YIELD_TOLERANCE);

        // A caller's bounds of 0% to 1% hold no yield that gives the price.
        final SolverConfig narrow = new SolverConfig(1e-12, 200, 0.0, 0.01);
        assertThatThrownBy(() -> note.yieldFromPrice(quote, Scenario.empty(), narrow))
            .isInstanceOf(NoBracketingException.class);
        assertThatThrownBy(() -> note.yieldAnalysisFromPrice(quote, Scenario.empty(), narrow))
            .isInstanceOf(NoBracketingException.class);

        // A market whose convention has those bounds refuses it too.
        final BondMarket narrowMarket = CustomBondMarket.builder(Markets.US_TREASURY_BOND_MARKET)
            .setMarketConvention(Markets.US_TREASURY_BOND_MARKET.getMarketConvention().toBuilder()
                .setYieldSolverConfig(narrow)
                .build())
            .build();
        final FixedCouponBond narrowNote = FixedCouponBond.builder(note).setMarket(narrowMarket).build();
        assertThatThrownBy(() -> narrowNote.yieldFromPrice(priceQuote(98.72054925855186, settle, narrowMarket),
            Scenario.empty())).isInstanceOf(NoBracketingException.class);
        // The caller's configuration in place of the market's finds it.
        assertEquals(0.045, narrowNote.yieldFromPrice(priceQuote(98.72054925855186, settle, narrowMarket),
            Scenario.empty(), new SolverConfig(1e-12, 200, -0.5, 1.0)), YIELD_TOLERANCE);
    }
}
