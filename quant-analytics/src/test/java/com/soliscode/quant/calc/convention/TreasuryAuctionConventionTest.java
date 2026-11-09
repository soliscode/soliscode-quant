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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// The Treasury's formulas for notes and bonds at issue or reopening, against the worked examples of 31 CFR Part 356,
/// Appendix B (2024 edition, govinfo.gov), Sections I.D and II.
///
/// Prices are printed to six places, and in II.D to II.G the Treasury rounds A and P + A to six places first, so a
/// price may differ from the printed one by a unit in the sixth place: the tolerance is 1e-6.
@DisplayName("Tests for TreasuryAuctionConvention, 31 CFR 356 Appendix B")
class TreasuryAuctionConventionTest {

    private static final double PRICE_TOLERANCE = 1e-6;

    /// I.D multiplies a daily interest decimal rounded to nine places by the days, so over at most 184 days its
    /// product may differ from the exact one by up to 184 × 5e-10, under 1e-7.
    private static final double DAILY_DECIMAL_TOLERANCE = 1e-7;
    private static final TreasuryAuctionConvention CONVENTION = TreasuryAuctionConvention.INSTANCE;

    /// Section II, the price per 100 from the yield. Each row: the paragraph; the coupon; the dated (original issue)
    /// date; the first regular coupon date; the maturity; whether the coupons fall on month ends; the settlement
    /// (issue or reopening) date; the yield; and the printed P.
    @ParameterizedTest(name = "II.{0}: P = {8}")
    @CsvSource({
        // A: 8 3/4% 30-year bond issued 1990-05-15, due 2020-05-15, at 8.84%.
        "A, 0.0875,  1990-05-15, 1990-05-15, 2020-05-15, false, 1990-05-15, 0.0884, 99.057893",
        // B: 8 1/2% 2-year note issued 1990-04-02, due 1992-03-31, paying September 30 and March 31, at 8.59%.
        "B, 0.085,   1990-04-02, 1990-09-30, 1992-03-31, true,  1990-04-02, 0.0859, 99.838183",
        // C: 8 1/2% 5-year 2-month note issued 1990-03-01, due 1995-05-15, first payment 1990-11-15, at 8.53%.
        "C, 0.085,   1990-03-01, 1990-11-15, 1995-05-15, false, 1990-03-01, 0.0853, 99.805118",
        // D: 9 1/2% 10-year note accruing from 1985-11-15, issued 1985-11-29, due 1995-11-15, at 9.54%.
        "D, 0.095,   1985-11-15, 1985-11-15, 1995-11-15, false, 1985-11-29, 0.0954, 99.730918",
        // E: 10 3/4% bond due 2005-08-15, issued 1985-07-02, first payment 1986-02-15, reopened 1985-11-04, at
        // 10.47%.
        "E, 0.1075,  1985-07-02, 1986-02-15, 2005-08-15, false, 1985-11-04, 0.1047, 102.214586",
        // F: 10 1/2% note due 1991-05-15, issued 1983-05-16, first payment 1983-11-15, reopened 1983-08-15, at
        // 10.53%.
        "F, 0.105,   1983-05-16, 1983-11-15, 1991-05-15, false, 1983-08-15, 0.1053, 99.777074",
        // G: 9 3/4% note due 1994-12-15, issued 1988-10-15, first payment 1989-06-15, reopened 1988-11-15, at
        // 9.79%.
        "G, 0.0975,  1988-10-15, 1989-06-15, 1994-12-15, false, 1988-11-15, 0.0979, 99.738045"
    })
    void testPriceFromYield(final String paragraph, final double rate, final LocalDate dated,
            final LocalDate firstRegular, final LocalDate maturity, final boolean endOfMonth, final LocalDate settle,
            final double yield, final double expectedPrice) {
        final CouponTerms terms = new CouponTerms(rate, 2, dated, firstRegular, maturity, maturity, endOfMonth);

        final double price = CONVENTION.priceFromYield(terms, settle, Redemption.atPar(maturity), yield);

        assertThat(price).as("II.%s", paragraph).isCloseTo(expectedPrice, within(PRICE_TOLERANCE));
    }

    /// Section II read backwards: the yield of each example's printed price is its yield, to the accuracy that a
    /// six-place price carries (a unit in the sixth place of the price moves the yield by less than 1e-6).
    @ParameterizedTest(name = "II.{0}: yield {7}")
    @CsvSource({
        "A, 0.0875, 1990-05-15, 1990-05-15, 2020-05-15, false, 1990-05-15, 0.0884, 99.057893",
        "B, 0.085,  1990-04-02, 1990-09-30, 1992-03-31, true,  1990-04-02, 0.0859, 99.838183",
        "C, 0.085,  1990-03-01, 1990-11-15, 1995-05-15, false, 1990-03-01, 0.0853, 99.805118",
        "G, 0.0975, 1988-10-15, 1989-06-15, 1994-12-15, false, 1988-11-15, 0.0979, 99.738045"
    })
    void testYieldFromPrice(final String paragraph, final double rate, final LocalDate dated,
            final LocalDate firstRegular, final LocalDate maturity, final boolean endOfMonth, final LocalDate settle,
            final double expectedYield, final double price) {
        final CouponTerms terms = new CouponTerms(rate, 2, dated, firstRegular, maturity, maturity, endOfMonth);

        final double yield = CONVENTION.yieldFromPrice(terms, settle, Redemption.atPar(maturity), price);

        assertThat(yield).as("II.%s", paragraph).isCloseTo(expectedYield, within(1e-6));
    }

    /// Section II's accrued interest A, printed to six places: II.D .367403, II.E 3.672798 (AI′ + AI over two
    /// half-years), II.F 2.596467, II.G .825820.
    @ParameterizedTest(name = "II.{0}: A = {6}")
    @CsvSource({
        "D, 0.095,  1985-11-15, 1985-11-15, 1995-11-15, 1985-11-29, 0.367403",
        "E, 0.1075, 1985-07-02, 1986-02-15, 2005-08-15, 1985-11-04, 3.672798",
        "F, 0.105,  1983-05-16, 1983-11-15, 1991-05-15, 1983-08-15, 2.596467",
        "G, 0.0975, 1988-10-15, 1989-06-15, 1994-12-15, 1988-11-15, 0.825820"
    })
    void testAccruedInterest(final String paragraph, final double rate, final LocalDate dated,
            final LocalDate firstRegular, final LocalDate maturity, final LocalDate settle,
            final double expectedAccrued) {
        final CouponTerms terms = new CouponTerms(rate, 2, dated, firstRegular, maturity, maturity, false);

        assertThat(CONVENTION.accruedInterest(terms, settle)).as("II.%s", paragraph)
                .isCloseTo(expectedAccrued, within(5e-7));
    }

    @Test
    @DisplayName("I.D(1): a 6 3/4% note reopened 2000-08-15 accrues $16.87500 per $1,000 over one half-year")
    void testAccruedOneHalfYear() {
        final CouponTerms terms = CouponTerms.regular(0.0675, 2, date(2000, 5, 15), date(2005, 5, 15), false);

        final double accrued = CONVENTION.accruedInterest(terms, date(2000, 8, 15));

        // $0.183423913 a day for 92 days of a 184-day half-year: $16.874999996 per $1,000.
        assertThat(accrued * 10.0).isCloseTo(16.874999996, within(DAILY_DECIMAL_TOLERANCE));
        assertThat(TreasuryAuctionConvention.roundedAccruedPer1000(accrued)).isEqualTo(16.87500);
    }

    @Test
    @DisplayName("I.D(2): a 10 3/4% bond reopened 1985-11-04 accrues $36.72798 per $1,000 over two half-years")
    void testAccruedTwoHalfYears() {
        final CouponTerms terms = new CouponTerms(0.1075, 2, date(1985, 7, 2), date(1986, 2, 15),
                date(2005, 8, 15), date(2005, 8, 15), false);

        final double accrued = CONVENTION.accruedInterest(terms, date(1985, 11, 4));

        // 44 days at $0.296961326 (181-day half-year) and 81 days at $0.292119565 (184-day half-year):
        // $36.727983109 per $1,000.
        assertThat(accrued * 10.0).isCloseTo(36.727983109, within(DAILY_DECIMAL_TOLERANCE));
        assertThat(TreasuryAuctionConvention.roundedAccruedPer1000(accrued)).isEqualTo(36.72798);
    }
}
