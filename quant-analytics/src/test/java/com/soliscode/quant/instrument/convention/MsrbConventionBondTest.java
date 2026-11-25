/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument.convention;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.instrument.InterestAtMaturityBond;
import com.soliscode.quant.instrument.ZeroCouponBond;
import com.soliscode.quant.instrument.spec.us.municipal.MunicipalFixedCouponBondSpec;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.market.us.MsrbRounding;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.pricing.MeasureException;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.TestEngines;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static com.soliscode.quant.math.solver.SolverFailures.notBracketing;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// MSRB Rule G-33 and its interpretations (F-006 requirements R-13 to R-20) through municipal bonds built in the
/// municipal market. Each figure is worked outside the code from the clause it tests, with Python's `decimal` at 40
/// digits: v = 1/(1 + Y/M), and every day count by G-33(e)'s formula, Number of Days = (Y2 - Y1) 360 + (M2 - M1) 30
/// + (D2 - D1), D1 = 31 made 30, D2 = 31 made 30 when D1 is 30 or 31. The working is in each test's comment.
@DisplayName("MSRB Rule G-33, through municipal bonds")
class MsrbConventionBondTest {

    /// The double arithmetic of a price summed over a few dozen discount factors; G-33(d)(i) asks for ten places.
    private static final double PRICE_TOLERANCE = 1e-10;

    /// A yield back from a price, solved to the municipal market's 1e-12 (F-006 design section 3.7).
    private static final double YIELD_TOLERANCE = 1e-10;

    private static final BondMarket MUNICIPAL = Markets.US_MUNICIPAL_BOND_MARKET;

    private static YieldQuote yieldQuote(final double yield, final LocalDate settle) {
        return new YieldQuote(yield, settle.minusDays(1), settle, MUNICIPAL);
    }

    private static YieldQuote yieldQuote(final double yield, final LocalDate settle, final InterestRateBasis basis) {
        return new YieldQuote(yield, settle.minusDays(1), settle, MUNICIPAL, basis);
    }

    private static PriceQuote priceQuote(final double price, final LocalDate settle) {
        return new PriceQuote(price, settle.minusDays(1), settle, MUNICIPAL);
    }

    private static FixedCouponBond.Builder municipal(final LocalDate dated, final LocalDate maturity) {
        return MunicipalFixedCouponBondSpec.builder()
            .setFirstSettleDate(dated)
            .setMaturityDate(maturity)
            .setAnnualRate(0.05);
    }

    private static void assertPriceAndYield(final FixedCouponBond bond, final LocalDate settle, final double yield,
            final double expectedPrice) {
        assertEquals(expectedPrice, bond.priceFromQuote(yieldQuote(yield, settle), Scenario.empty()),
            PRICE_TOLERANCE);
        assertEquals(yield, bond.yieldFromQuote(priceQuote(expectedPrice, settle), Scenario.empty()),
            YIELD_TOLERANCE);
    }

    /// A 5% municipal bond paying on 28/29 February and 31 August, 31 August 2025 to 31 August 2030: a period whose
    /// 30/360 length is not 180 days, so that G-33(b)'s accrued term A/B * R differs from (A/E)(R/M).
    private static FixedCouponBond monthEnd() {
        return municipal(LocalDate.of(2025, 8, 31), LocalDate.of(2030, 8, 31)).build();
    }

    @Test
    @DisplayName("R-14: G-33(b)(i)(B)(2), more than one coupon period to redemption")
    void periodicMoreThanOnePeriod() {
        // Settled 15 November 2026 in the period 31 August 2026 to 28 February 2027: A = 75, E = 178 (30*6 + 28 -
        // 30), B = 360, N = 8. At 4.5%, P = 100 v^(7 + 103/178) + sum_{K=1..8} 2.5 v^(K - 1 + 103/178)
        // - 100 * (75/360) * 0.05 = 101.72912960793134.
        assertPriceAndYield(monthEnd(), LocalDate.of(2026, 11, 15), 0.045, 101.72912960793134);
    }

    @Test
    @DisplayName("R-14: G-33(b)(i)(B)(1), one coupon period or less to redemption")
    void periodicOnePeriodOrLess() {
        // Settled 10 May 2030 in the final period 28 February to 31 August 2030: A = 30*3 + 10 - 28 = 72, E = 30*6
        // + 31 - 28 = 183 (D1 = 28, so D2 stays 31). P = (RV/100 + R/M)/(1 + ((E - A)/E)(Y/M)) - (A/B) R per unit,
        // so per 100, 102.5/(1 + (111/183)(0.0225)) - 100 * (72/360) * 0.05 = 100.11996118546072.
        assertPriceAndYield(monthEnd(), LocalDate.of(2030, 5, 10), 0.045, 100.11996118546072);
    }

    @Test
    @DisplayName("R-13, R-17: a short first coupon accrues from the dated date and is priced as the bond pays it")
    void shortFirstPeriod() {
        // Dated 10 June 2025, first coupon 1 December 2025, due 1 December 2030. The odd coupon is its days of 30/360
        // interest (the MSRB's 1982 letter on securities dated on the 15th): 5 * 171/360 = 2.375. G-33(a): accrued
        // "from the dated date, in the case of first coupons", at 20 August 2025 5 * 70/360 = 0.9722222222222222.
        final FixedCouponBond bond = municipal(LocalDate.of(2025, 6, 10), LocalDate.of(2030, 12, 1)).build();
        final LocalDate settle = LocalDate.of(2025, 8, 20);
        assertEquals(2.375, bond.getCashflows().getFirst().getCashAmount(Scenario.empty(), 100.0), PRICE_TOLERANCE);
        assertEquals(0.9722222222222222, bond.accruedInterest(settle, Scenario.empty()), PRICE_TOLERANCE);
        // G-33(b)(i)(B)(2) with the prorated coupon, A and E counted in the short period from the dated date (R-17,
        // the user's decision of 2026-11-10): A = 70, E = 171, N = 11. At 4.5%, P = 2.375 v^(101/171)
        // + sum_{K=2..11} 2.5 v^(K - 1 + 101/171) + 100 v^(10 + 101/171) - 100 * (70/360) * 0.05 =
        // 102.253764531512.
        assertPriceAndYield(bond, settle, 0.045, 102.253764531512);
    }

    @Test
    @DisplayName("R-17: a long first coupon by SSCM on 30/360, its amount its days of interest")
    void longFirstPeriod() {
        // Dated 10 March 2025, first coupon 1 December 2025, due 1 December 2030. The odd coupon is 261 days of
        // 30/360 interest, 5 * 261/360 = 3.625 (the 1982 letter: "the day count on a coupon for the period June 15 to
        // September 1 would correctly be figured as 76 days"). Priced by SSCM's long first period (R-04) over the
        // quasi-coupon periods 1 December 2024 to 1 June 2025 and 1 June to 1 December 2025, 180 days each: settled 15
        // April 2025, 134 days into the first, the coupon is 1 + 46/180 periods away. At 4.5%, P = 3.625 v^(1 +
        // 46/180) + sum_{k=1..10} 2.5 v^(1 + 46/180 + k) + 100 v^(11 + 46/180) - 5 * 35/360 = 102.439481712253, the
        // accrued 35 days from the dated date by G-33(a).
        final FixedCouponBond bond = municipal(LocalDate.of(2025, 3, 10), LocalDate.of(2030, 12, 1))
            .setFirstRegularDate(LocalDate.of(2025, 12, 1))
            .build();
        final LocalDate settle = LocalDate.of(2025, 4, 15);
        assertEquals(3.625, bond.getCashflows().getFirst().getCashAmount(Scenario.empty(), 100.0), PRICE_TOLERANCE);
        assertEquals(0.4861111111111111, bond.accruedInterest(settle, Scenario.empty()), PRICE_TOLERANCE);
        assertPriceAndYield(bond, settle, 0.045, 102.439481712253);
    }

    @Test
    @DisplayName("R-17: a first regular date off the grid makes two short coupons, the first in its own length")
    void firstRegularDateOffTheGrid() {
        // Dated 10 June 2025, first regular date 15 August 2025, due 1 December 2030 (#44, L11): back from 1 December
        // the coupon dates are 1 June and 1 December, so 15 August is off the grid and the days to 1 December are a
        // second short stub. The coupons are their days of 30/360 interest: 10 June to 15 August is 30*2 + 5 = 65
        // days, 5 * 65/360; 15 August to 1 December is 30*4 + (1 - 15) = 106 days, 5 * 106/360. Accrued at 20 July
        // from the dated date by G-33(a), 40 days: 5 * 40/360.
        final FixedCouponBond bond = municipal(LocalDate.of(2025, 6, 10), LocalDate.of(2030, 12, 1))
            .setFirstRegularDate(LocalDate.of(2025, 8, 15))
            .build();
        final LocalDate settle = LocalDate.of(2025, 7, 20);
        assertEquals(LocalDate.of(2025, 8, 15), bond.getCashflows().getFirst().getDate());
        assertEquals(0.9027777777777778, bond.getCashflows().getFirst().getCashAmount(Scenario.empty(), 100.0),
            PRICE_TOLERANCE);
        assertEquals(1.4722222222222223, bond.getCashflows().get(1).getCashAmount(Scenario.empty(), 100.0),
            PRICE_TOLERANCE);
        assertEquals(0.5555555555555556, bond.accruedInterest(settle, Scenario.empty()), PRICE_TOLERANCE);
        // The first period in its own length (R-17's reading, the schedule design): A = 40, E = 65, so the first
        // coupon is 25/65 periods away. The stub left over is measured on the grid: 15 August is 74 days into the
        // 180-day period 1 June to 1 December, so 1 December is 106/180 periods after it. At 4.5%,
        // P = 5 * 65/360 v^(25/65) + 5 * 106/360 v^(25/65 + 106/180) + sum_{k=1..10} 2.5 v^(25/65 + 106/180 + k)
        // + 100 v^(25/65 + 106/180 + 10) - 5 * 40/360 = 101.806447267042058.
        assertPriceAndYield(bond, settle, 0.045, 101.80644726704206);
    }

    @Test
    @DisplayName("R-17: an odd last period by SSCM on 30/360, settled in it and before it")
    void oddLastPeriod() {
        // From 1 June 2025, last regular coupon 1 June 2029, due 15 October 2029: the odd coupon is 134 days of
        // 30/360 interest, 5 * 134/360, so the final cash flow is 101.86111111111111. The quasi-coupon period 1 June
        // to 1 December 2029 is 180 days.
        final FixedCouponBond bond = municipal(LocalDate.of(2025, 6, 1), LocalDate.of(2029, 10, 15))
            .setLastRegularDate(LocalDate.of(2029, 6, 1))
            .build();
        // Settled 20 July 2029 in it, A = 49: P = 101.86111111111111/(1 + (85/180)(0.0225)) - 5 * 49/360 =
        // 100.10965952037381.
        assertPriceAndYield(bond, LocalDate.of(2029, 7, 20), 0.045, 100.10965952037381);
        // Settled 20 August 2028, A = 79: P = 2.5 v^(101/180) + 2.5 v^(1 + 101/180) + 101.86111111111111 v^(1 +
        // 101/180 + 134/180) - 5 * 79/360 = 100.55381608288598.
        assertPriceAndYield(bond, LocalDate.of(2028, 8, 20), 0.045, 100.55381608288598);
    }

    @Test
    @DisplayName("R-15: an interest-at-maturity security's yield by G-33(b)(ii)(A)")
    void interestAtRedemptionYield() {
        // G-33(b)(ii)(A): Y = [((RV + (DIR/B) R) - (P + (A/B) R))/(P + (A/B) R)] (B/(DIR - A)), per unit. Issued 15
        // January 2026, due 15 January 2027, 4%, settled 20 March 2026 at 99.5: DIR = 360, A = 65, B = 360, so
        // Y = ((1.04 - (0.995 + 65/360 * 0.04))/(0.995 + 65/360 * 0.04)) (360/295) = 0.04599947386222707.
        final InterestAtMaturityBond bond = InterestAtMaturityBond.newBuilder()
            .setMarket(MUNICIPAL)
            .setFirstSettleDate(LocalDate.of(2026, 1, 15))
            .setMaturityDate(LocalDate.of(2027, 1, 15))
            .setAnnualRate(0.04)
            .setOfferingYield(0.04)
            .build();
        assertEquals(0.04599947386222707, bond.yieldFromQuote(priceQuote(99.5, LocalDate.of(2026, 3, 20)),
            Scenario.empty()), YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("R-18: a municipal zero compounds semiannually in half-years counted back from maturity")
    void municipalZero() {
        // The MSRB's 1982 notice: a zero-coupon yield "must be computed on a basis that presumes semi-annual
        // compounding". A zero due 1 June 2035, issued 1 June 2020, settled 20 August 2027: 79 days (30/360) into the
        // half-year 1 June to 1 December 2027, 16 half-years to go. At 4%, P = 100 v^(15 + 101/180) =
        // 73.48044396701568.
        final ZeroCouponBond zero = ZeroCouponBond.newBuilder()
            .setMarket(MUNICIPAL)
            .setFirstSettleDate(LocalDate.of(2020, 6, 1))
            .setMaturityDate(LocalDate.of(2035, 6, 1))
            .setOfferingYield(0.04)
            .build();
        final LocalDate settle = LocalDate.of(2027, 8, 20);
        assertEquals(73.48044396701568, zero.priceFromQuote(yieldQuote(0.04, settle), Scenario.empty()),
            PRICE_TOLERANCE);
        assertEquals(0.04, zero.yieldFromQuote(priceQuote(73.48044396701568, settle), Scenario.empty()),
            YIELD_TOLERANCE);
        // In the final half-year, 1 December 2034 to 1 June 2035, simple interest as a coupon bond's final period:
        // settled 10 February 2035, A = 69, P = 100/(1 + (111/180)(0.02)) = 98.78169245966414.
        assertEquals(98.78169245966414, zero.priceFromQuote(yieldQuote(0.04, LocalDate.of(2035, 2, 10)),
            Scenario.empty()), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("D-8: an option-free zero's yield outside the solver configuration's bounds is refused")
    void zeroYieldOutsideSolverBounds() {
        // The zero of municipalZero at 73.48044396701568 yields 4% (worked there), outside a caller's bounds of 0 to
        // 1%: the closed-form yield is refused as the solver refuses a price it cannot bracket (F-006 design 3.7).
        final ZeroCouponBond zero = ZeroCouponBond.newBuilder()
            .setMarket(MUNICIPAL)
            .setFirstSettleDate(LocalDate.of(2020, 6, 1))
            .setMaturityDate(LocalDate.of(2035, 6, 1))
            .setOfferingYield(0.04)
            .build();
        final PriceQuote quote = priceQuote(73.48044396701568, LocalDate.of(2027, 8, 20));
        // The facade's engine reports the refusal as a MeasureException whose cause is the solver's (F-001 R-31).
        final MeasureException refused = assertThrows(MeasureException.class, () -> TestEngines.value(
            TestEngines.withYieldSolver(zero, Scenario.empty(), new SolverConfig(1e-12, 200, 0.0, 0.01)), zero, quote,
            Measures.YIELD));
        notBracketing(assertInstanceOf(SolverException.class, refused.getCause()));
        // Within bounds that hold it, the yield is the closed form's.
        assertEquals(0.04, TestEngines.value(TestEngines.withYieldSolver(zero, Scenario.empty(),
            new SolverConfig(1e-12, 200, 0.0, 0.05)), zero, quote, Measures.YIELD), YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("R-16: a discounted security's price from its discount rate and its return on investment")
    void discountedSecurity() {
        // G-33(c)(i)(A): P = RV - DR * RV * DSM/B; (c)(ii)(A): IR = ((RV - P)/P)(B/DSM), DSM by G-33(e)(i)'s 30/360.
        // A note issued 15 January 2026, due 15 October 2026, settled 20 March 2026: DSM = 30*7 + 15 - 20 = 205.
        // At DR = 3.5%, P = 100 - 3.5 * 205/360 = 98.00694444444444; at P = 97.9, IR = (2.1/97.9)(360/205) =
        // 0.03766909987792421.
        final InterestRateBasis discount = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.SIMPLE_DISCOUNT, Frequency.SEMIANNUAL);
        final InterestRateBasis returnOnInvestment = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.SIMPLE, Frequency.SEMIANNUAL);
        final ZeroCouponBond note = ZeroCouponBond.newBuilder()
            .setMarket(MUNICIPAL)
            .setFirstSettleDate(LocalDate.of(2026, 1, 15))
            .setMaturityDate(LocalDate.of(2026, 10, 15))
            .setOfferingYield(0.035)
            .build();
        final LocalDate settle = LocalDate.of(2026, 3, 20);
        assertEquals(98.00694444444444, note.priceFromQuote(yieldQuote(0.035, settle, discount), Scenario.empty()),
            PRICE_TOLERANCE);
        assertEquals(0.03766909987792421, note.analyze(priceQuote(97.9, settle),
            Set.of(Measures.yield(returnOnInvestment)), Scenario.empty()).getDouble(Measures.yield(returnOnInvestment)),
            YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("R-20: G-33(d) truncates and rounds a computed price, yield and accrued interest")
    void rounding() {
        // The month-end bond of R-14 settled 15 November 2026 at 4.5%: the price 101.72912960793134 truncated to
        // three places is 101.729 (G-33(d)(ii)(B)); the accrued 5 * 75/360 = 1.0416666 truncated to three is 1.041 and
        // rounded to two 1.04 ((ii)(A)). The yield from the truncated price 101.729, worked by bisection on R-14's
        // formula, is 4.5000371883665%, truncated to four places 4.5000 and rounded to three 4.500 ((ii)(C)).
        final FixedCouponBond bond = monthEnd();
        final LocalDate settle = LocalDate.of(2026, 11, 15);
        final double price = bond.priceFromQuote(yieldQuote(0.045, settle), Scenario.empty());
        assertEquals(new BigDecimal("101.729"), MsrbRounding.price(BigDecimal.valueOf(price)));
        assertEquals(new BigDecimal("1.04"),
            MsrbRounding.accruedInterest(BigDecimal.valueOf(bond.accruedInterest(settle, Scenario.empty()))));
        final double yield = bond.yieldFromQuote(priceQuote(101.729, settle), Scenario.empty());
        assertEquals(0.04500037188366468, yield, YIELD_TOLERANCE);
        assertEquals(new BigDecimal("4.500"), MsrbRounding.yieldPercent(BigDecimal.valueOf(yield * 100)));
    }
}
