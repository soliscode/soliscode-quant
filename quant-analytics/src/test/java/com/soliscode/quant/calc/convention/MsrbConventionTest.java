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
package com.soliscode.quant.calc.convention;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// MSRB Rule G-33 (F-006 R-17 to R-24) against worked figures.
///
/// MSRB publishes no worked examples for G-33's formulas. Each figure here is computed outside this code, with
/// Python's `decimal` module at 40 digits, from the formula named in the test as G-33 prints it (task #29's reference
/// script); the bonds are described here and are no real issue's. Prices are held to 1e-9, yields solved back from
/// them to 1e-10, and G-33(d)'s rounding exactly.
@DisplayName("Tests for MsrbConvention, MSRB Rule G-33")
class MsrbConventionTest {

    private static final double WORKED = 1e-9;
    private static final double YIELD = 1e-10;
    private static final MsrbConvention MSRB = MsrbConvention.INSTANCE;

    @Test
    @DisplayName("(b)(i)(B)(2), more than one period: 5% due 2035-06-01 settled 2025-03-17 at 3.8%")
    void testMoreThanOnePeriod() {
        // A = 106 (2024-12-01 to 2025-03-17 by (e)), E = 180, B = 360, N = 21.
        final CouponTerms terms = CouponTerms.regular(0.05, 2, date(2020, 6, 1), date(2035, 6, 1), false);

        assertWorked(terms, date(2025, 3, 17), Redemption.atPar(date(2035, 6, 1)), 0.038, 110.067553862532);
        // (a): 5% x 100 x 106/360.
        assertThat(MSRB.accruedInterest(terms, date(2025, 3, 17))).isCloseTo(1.472222222222, within(WORKED));
    }

    @Test
    @DisplayName("(b)(i)(B)(1), one period or less: the same bond settled 2035-01-10 at 3.8%")
    void testOnePeriodOrLess() {
        // A = 39, E = 180: P = [(RV/100 + R/M) / (1 + ((E - A)/E)(Y/M)) - (A/B)R] x 100.
        assertWorked(CouponTerms.regular(0.05, 2, date(2020, 6, 1), date(2035, 6, 1), false), date(2035, 1, 10),
                Redemption.atPar(date(2035, 6, 1)), 0.038, 100.455163839303);
    }

    @Test
    @DisplayName("(e) counts E: 4% paying 28 February and 31 August, settled 2024-11-15 in a 178-day period")
    void testPeriodLengthByRuleE() {
        // 2024-08-31 to 2025-02-28 is 178 days by (e), so E = 178 and A = 75; accrued in the price is (A/B)R.
        assertWorked(CouponTerms.regular(0.04, 2, date(2020, 8, 31), date(2030, 8, 31), true), date(2024, 11, 15),
                Redemption.atPar(date(2030, 8, 31)), 0.035, 102.604912184888);
    }

    @Test
    @DisplayName("(a) and (b) in a short first period: 3% dated 2024-05-20, first coupon 2024-09-01, at issue")
    void testShortFirstAtIssue() {
        // (b) counts A from the regular grid's 2024-03-01: A = 79, a full first coupon, at 3.4%. (a) counts from
        // the dated date, so no accrued interest is paid at issue.
        final CouponTerms terms = new CouponTerms(0.03, 2, date(2024, 5, 20), date(2024, 9, 1), date(2031, 3, 1),
                date(2031, 3, 1), false);

        assertWorked(terms, date(2024, 5, 20), Redemption.atPar(date(2031, 3, 1)), 0.034, 97.592719874548);
        assertThat(MSRB.accruedInterest(terms, date(2024, 5, 20))).isZero();
    }

    @Test
    @DisplayName("R-22, a long first period, priced as SSCM prices one: 4% dated 2024-01-10, first coupon 2024-09-01")
    void testLongFirst() {
        // G-33 has no rule for a long first period; Excel ODDFPRICE's long formula with G-33(e)'s days, NL by (e).
        final CouponTerms terms = new CouponTerms(0.04, 2, date(2024, 1, 10), date(2024, 9, 1), date(2034, 9, 1),
                date(2034, 9, 1), false);

        assertWorked(terms, date(2024, 2, 15), Redemption.atPar(date(2034, 9, 1)), 0.037, 102.590217457219);
        // (a): from the dated date, 35 days.
        assertThat(MSRB.accruedInterest(terms, date(2024, 2, 15))).isCloseTo(0.388888888889, within(WORKED));
    }

    @Test
    @DisplayName("R-22, an odd last period, priced as SSCM prices one with G-33(e)'s days, in it and before it")
    void testOddLast() {
        // 4% last regular coupon 2028-09-01, due 2028-12-20, at 4.6%: in the period, Excel ODDLYIELD's formula solved
        // for the price (DC = 109, A = 34, NL = 180 by (e)); before it, F-006 R-07's rule (the design's own).
        final CouponTerms terms = new CouponTerms(0.04, 2, date(2020, 3, 1), date(2020, 3, 1), date(2028, 9, 1),
                date(2028, 12, 20), false);
        final Redemption maturity = Redemption.atPar(date(2028, 12, 20));

        assertWorked(terms, date(2028, 10, 5), maturity, 0.046, 99.872600541111);
        assertWorked(terms, date(2027, 5, 10), maturity, 0.046, 99.078137415900);
    }

    @Test
    @DisplayName("R-21, zeros: on the semiannual grid ending at the redemption date, with R = 0")
    void testZeroCoupon() {
        final CouponTerms terms = CouponTerms.zeroCoupon(date(2015, 8, 1), date(2040, 8, 1));

        // (b)(i)(B)(2): 100 / (1.0205)^(N - 1 + (E - A)/E), A = 79, N = 29.
        assertWorked(terms, date(2026, 4, 20), Redemption.atPar(date(2040, 8, 1)), 0.041, 56.013236742885);
        // (b)(i)(B)(1) in the last half-year.
        assertWorked(terms, date(2040, 4, 20), Redemption.atPar(date(2040, 8, 1)), 0.041, 98.862803144936);
        // Called off the coupon cycle at 61.25: the grid ends at 2031-06-15.
        assertWorked(terms, date(2026, 4, 20), new Redemption(date(2031, 6, 15), 61.25), 0.041, 49.691618077456);
        assertThat(MSRB.accruedInterest(terms, date(2026, 4, 20))).isZero();
    }

    @Test
    @DisplayName("(b)(i)(A), interest at maturity: 3.25% dated 2024-07-01, due 2025-06-30, actual/365, at 2.9%")
    void testInterestAtMaturity() {
        // DIR = 364, A = 154, B = 365 (the issuer's basis, (e)(i)).
        final double price = MsrbConvention.interestAtMaturityPrice(100.0, 0.0325, 0.029, 154, 364, 365.0);

        assertThat(price).isCloseTo(100.175561701422, within(WORKED));
        assertThat(MsrbConvention.interestAtMaturityYield(100.0, 0.0325, 100.175561701422, 154, 364, 365.0))
                .isCloseTo(0.029, within(YIELD));
    }

    @Test
    @DisplayName("(c), a discounted security: 120 days at a 3.1% discount on 360 days, and its return")
    void testDiscounted() {
        // (c)(i)(A): 100 - 0.031 x 100 x 120/360.
        assertThat(MsrbConvention.discountedPrice(100.0, 0.031, 120, 360.0)).isCloseTo(98.966666666667,
                within(WORKED));
        // (c)(ii)(A): ((100 - 98.9666...)/98.9666...) x 360/120.
        assertThat(MsrbConvention.returnOnInvestment(100.0, 98.966666666667, 120, 360.0))
                .isCloseTo(0.0313236780, within(1e-9));
    }

    @Test
    @DisplayName("(d)(ii): prices truncate to three places, yields truncate to four and round to three, accrued"
            + " truncates to three and rounds to two")
    void testRounding() {
        // A computed 101.13 that a double holds as 101.12999999999998 truncates to 101.130, not 101.129.
        final double computed = 101.13 - 1e-14;
        assertThat(MsrbConvention.truncatedPrice(computed)).isEqualTo(101.130);
        assertThat(MsrbConvention.truncatedPrice(103.37444)).isEqualTo(103.374);
        // 3.65229% -> 3.6522 -> 3.652; 2.62070% -> 2.6207 -> 2.621; 1.15186% -> 1.1518 -> 1.152.
        assertThat(MsrbConvention.disclosedYieldPercent(0.0365229)).isEqualTo(3.652);
        assertThat(MsrbConvention.disclosedYieldPercent(0.0262070)).isEqualTo(2.621);
        assertThat(MsrbConvention.disclosedYieldPercent(0.0115186)).isEqualTo(1.152);
        // 1.472222... per 100 on 25,000 par: 368.0555... -> 368.055 -> 368.06.
        assertThat(MsrbConvention.disclosedAccrued(1.472222222222, 25_000.0)).isEqualTo(368.06);
    }

    private static void assertWorked(final CouponTerms terms, final LocalDate settle, final Redemption redemption,
            final double yield, final double expectedPrice) {
        assertThat(MSRB.priceFromYield(terms, settle, redemption, yield)).as("price at %s", settle)
                .isCloseTo(expectedPrice, within(WORKED));
        assertThat(MSRB.yieldFromPrice(terms, settle, redemption, expectedPrice)).as("yield at %s", settle)
                .isCloseTo(yield, within(YIELD));
    }
}
