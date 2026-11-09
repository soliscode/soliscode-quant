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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/// The street convention (SSCM, F-006 R-03 to R-10) against published results and worked figures.
///
/// Published: Microsoft's printed results for Excel's `PRICE`, `ODDFPRICE` and `ODDLYIELD`, whose formulas
/// implement SSCM's, to the two or five places printed; and 31 CFR 356 Appendix B II.A, where at issue on a coupon
/// date the street and auction conventions agree. Worked: each other figure is computed outside this code, with
/// Python's `decimal` module at 40 digits, from the formula named in the test as Microsoft or MSRB print it (task
/// #29's reference script); the bonds are described here and are no real issue's. Worked prices are held to 1e-9,
/// and yields solved back from them to 1e-10.
@DisplayName("Tests for StreetConvention, SSCM")
class StreetConventionTest {

    private static final double WORKED = 1e-9;
    private static final double YIELD = 1e-10;
    private static final StreetConvention CORPORATE = StreetConvention.US_CORPORATE;
    private static final StreetConvention TREASURY = StreetConvention.US_TREASURY;

    // --- Published results ------------------------------------------------------------------------------------

    @Test
    @DisplayName("Excel PRICE: 5.75% settled 2008-02-15, due 2017-11-15, at 6.5% on 30/360 is $94.63")
    void testMicrosoftPrice() {
        final CouponTerms terms = CouponTerms.regular(0.0575, 2, date(2007, 11, 15), date(2017, 11, 15), false);

        final double price = CORPORATE.priceFromYield(terms, date(2008, 2, 15), Redemption.atPar(date(2017, 11, 15)),
                0.065);

        assertThat(price).isCloseTo(94.63, within(0.005));
    }

    @Test
    @DisplayName("Excel ODDFPRICE: 7.85% issued 2008-10-15, first coupon 2009-03-01, at 6.25% on actual/actual is"
            + " $113.60")
    void testMicrosoftOddFirstPrice() {
        final CouponTerms terms = new CouponTerms(0.0785, 2, date(2008, 10, 15), date(2009, 3, 1), date(2021, 3, 1),
                date(2021, 3, 1), false);

        final double price = TREASURY.priceFromYield(terms, date(2008, 11, 11), Redemption.atPar(date(2021, 3, 1)),
                0.0625);

        assertThat(price).isCloseTo(113.60, within(0.005));
    }

    @Test
    @DisplayName("Excel ODDLYIELD: 3.75% last coupon 2007-12-24, due 2008-06-15, at 99.875 on 30/360 yields 0.04519")
    void testMicrosoftOddLastYield() {
        final CouponTerms terms = new CouponTerms(0.0375, 2, date(2006, 12, 24), date(2006, 12, 24),
                date(2007, 12, 24), date(2008, 6, 15), false);

        final double yield = CORPORATE.yieldFromPrice(terms, date(2008, 4, 20), Redemption.atPar(date(2008, 6, 15)),
                99.875);

        assertThat(yield).isCloseTo(0.04519, within(5e-6));
    }

    @Test
    @DisplayName("31 CFR 356 Appendix B II.A at issue on a coupon date, where the conventions agree: 99.057893")
    void testTreasuryAtIssueOnCouponDate() {
        final CouponTerms terms = CouponTerms.regular(0.0875, 2, date(1990, 5, 15), date(2020, 5, 15), false);

        final double price = TREASURY.priceFromYield(terms, date(1990, 5, 15), Redemption.atPar(date(2020, 5, 15)),
                0.0884);

        assertThat(price).isCloseTo(99.057893, within(1e-6));
    }

    // --- Worked figures ---------------------------------------------------------------------------------------

    @Test
    @DisplayName("R-03, more than one period: 5% corporate due 2030-01-15 settled 2024-03-10 at 4.25%")
    void testRegular() {
        // Excel PRICE, N > 1: A = 55 (2024-01-15 to 2024-03-10, 30/360), E = 180, DSC = 125, N = 12.
        assertWorked(CORPORATE, CouponTerms.regular(0.05, 2, date(2020, 1, 15), date(2030, 1, 15), false),
                date(2024, 3, 10), Redemption.atPar(date(2030, 1, 15)), 0.0425, 103.841528364433);
    }

    @Test
    @DisplayName("R-04, the final period: the same bond settled 2029-09-20 at 4.25%, simple interest")
    void testFinalPeriod() {
        // Excel PRICE, N <= 1: A = 65, E = 180, DSR = E - A = 115; T1 = 102.5, T2 = 1 + 0.02125 x 115/180.
        assertWorked(CORPORATE, CouponTerms.regular(0.05, 2, date(2020, 1, 15), date(2030, 1, 15), false),
                date(2029, 9, 20), Redemption.atPar(date(2030, 1, 15)), 0.0425, 100.224281932407);
    }

    @Test
    @DisplayName("R-05, odd short first: 6% dated 2024-02-10, first coupon 2024-06-15, settled 2024-03-05 at 5.1%")
    void testOddShortFirst() {
        // Excel ODDFPRICE, short: DFC = 125, A = 25, DSC = 100, E = 180, N = 12.
        final CouponTerms terms = new CouponTerms(0.06, 2, date(2024, 2, 10), date(2024, 6, 15), date(2029, 12, 15),
                date(2029, 12, 15), false);

        assertWorked(CORPORATE, terms, date(2024, 3, 5), Redemption.atPar(date(2029, 12, 15)), 0.051,
                104.458653240438);
        // A = 25 days of 180: 3 x 25/180.
        assertThat(CORPORATE.accruedInterest(terms, date(2024, 3, 5))).isCloseTo(0.416666666667, within(WORKED));
    }

    @Test
    @DisplayName("R-04 and R-05: a short first coupon that is also the last, settled in it, with simple interest")
    void testOddFirstThatIsFinal() {
        // 6% dated 2024-02-10, due with its only coupon 2024-06-15, settled 2024-03-05 at 5.1%. Excel's ODDFPRICE needs
        // maturity after the first coupon, so this is R-04 (the final period, simple interest) with R-05's prorated
        // coupon: P = (100 + 3 x 125/180) / (1 + (100/180) x 0.0255) - 3 x 25/180.
        final CouponTerms terms = new CouponTerms(0.06, 2, date(2024, 2, 10), date(2024, 6, 15), date(2024, 6, 15),
                date(2024, 6, 15), false);

        assertWorked(CORPORATE, terms, date(2024, 3, 5), Redemption.atPar(date(2024, 6, 15)), 0.051,
                100.240687482881);
    }

    @Test
    @DisplayName("R-06, odd long first: 6% dated 2023-11-20, first coupon 2024-06-15, settled in each quasi period")
    void testOddLongFirst() {
        // Excel ODDFPRICE, long: quasi periods 2023-06-15 to 2023-12-15 and 2023-12-15 to 2024-06-15; Nq = 1 for
        // 2023-12-01 and 0 for 2024-01-10.
        final CouponTerms terms = new CouponTerms(0.06, 2, date(2023, 11, 20), date(2024, 6, 15), date(2029, 12, 15),
                date(2029, 12, 15), false);
        final Redemption maturity = Redemption.atPar(date(2029, 12, 15));

        assertWorked(CORPORATE, terms, date(2023, 12, 1), maturity, 0.051, 104.619568926332);
        assertWorked(CORPORATE, terms, date(2024, 1, 10), maturity, 0.051, 104.542907975368);
    }

    @Test
    @DisplayName("R-07, odd last, settled in it: 4% last regular coupon 2028-09-01, due 2028-12-20, at 4.6%")
    void testOddLastInPeriod() {
        // Excel ODDLYIELD solved for the price: DC = 109, A = 34, DSC = 75, NL = 180.
        assertWorked(CORPORATE, oddLastBond(), date(2028, 10, 5), Redemption.atPar(date(2028, 12, 20)), 0.046,
                99.872600541111);
    }

    @Test
    @DisplayName("R-07, odd last, settled before it: the same bond settled 2027-05-10 at 4.6% (the design's rule)")
    void testOddLastBefore() {
        // No published formula covers this case (Excel's ODDLPRICE needs settlement in the odd period). The rule of
        // F-006 R-07: the final payment, 100 + 2 x 109/180, discounted over the periods to 2028-09-01 plus 109/180.
        assertWorked(CORPORATE, oddLastBond(), date(2027, 5, 10), Redemption.atPar(date(2028, 12, 20)), 0.046,
                99.078137415900);
    }

    @Test
    @DisplayName("R-02, a call between coupon dates: 5% callable 2027-04-01 at 101, settled 2025-06-20 at 3.9%")
    void testCallBetweenCouponDates() {
        // The design's rule (no source covers it): the call ends an odd last period from 2027-01-15, of 76/180.
        assertWorked(CORPORATE, CouponTerms.regular(0.05, 2, date(2020, 1, 15), date(2030, 1, 15), false),
                date(2025, 6, 20), new Redemption(date(2027, 4, 1), 101.0), 0.039, 102.810700001504);
    }

    @Test
    @DisplayName("R-09, end of month: 5% paying 28 February and 31 August, settled 2023-08-29, -30 and 2025-02-27")
    void testEndOfMonthCorporate() {
        // 30/360 with SF E.1's rule for a period starting on the last day of February: 2023-02-28 to 2023-08-29 is
        // 179 days, to 2023-08-30 is 180 (A = E, as on the coupon date: 30/360 counts the 30th and 31st alike).
        final CouponTerms terms = CouponTerms.regular(0.05, 2, date(2021, 8, 31), date(2031, 8, 31), true);
        final Redemption maturity = Redemption.atPar(date(2031, 8, 31));

        assertWorked(CORPORATE, terms, date(2023, 8, 29), maturity, 0.045, 103.328965629958);
        assertWorked(CORPORATE, terms, date(2023, 8, 30), maturity, 0.045, 103.328157826736);
        assertWorked(CORPORATE, terms, date(2025, 2, 27), maturity, 0.045, 102.793526929061);
        assertThat(CORPORATE.accruedInterest(terms, date(2023, 8, 30))).isCloseTo(2.5, within(WORKED));
    }

    @Test
    @DisplayName("R-09, not end of month: 5% paying 28 February and 28 August counts FINRA's 30 days a month")
    void testTwentyEighthNotEndOfMonth() {
        // FINRA 11620(b): "every period from a date in one month to the same date in the following month shall be
        // considered to be 30 days", so 2023-02-28 to 2023-08-27 is 179 days, not PSA's 177.
        final CouponTerms terms = CouponTerms.regular(0.05, 2, date(2021, 8, 28), date(2031, 8, 28), false);

        assertWorked(CORPORATE, terms, date(2023, 8, 27), Redemption.atPar(date(2031, 8, 28)), 0.045,
                103.328965629958);
        assertThat(CORPORATE.accruedInterest(terms, date(2023, 8, 27))).isCloseTo(2.486111111111, within(WORKED));
    }

    @Test
    @DisplayName("R-09, quarterly end of month: 4% paying the last day of each quarter's month, settled 2023-04-10")
    void testQuarterlyEndOfMonth() {
        // 2023-02-28 to 2023-04-10 is 40 days of E = 90 by SF E.1's rule (not ISDA's 42).
        assertWorked(CORPORATE, CouponTerms.regular(0.04, 4, date(2022, 5, 31), date(2027, 5, 31), true),
                date(2023, 4, 10), Redemption.atPar(date(2027, 5, 31)), 0.045, 98.120059796463);
    }

    @Test
    @DisplayName("R-09, Treasuries: 4.5% due 2033-05-15 settled 2024-07-22 at 4.3% on actual days")
    void testTreasuryFractionalPeriod() {
        // Excel PRICE on actual/actual: A = 68 (2024-05-15 to 2024-07-22), E = 184, N = 18.
        assertWorked(TREASURY, CouponTerms.regular(0.045, 2, date(2023, 5, 15), date(2033, 5, 15), false),
                date(2024, 7, 22), Redemption.atPar(date(2033, 5, 15)), 0.043, 101.449016289885);
    }

    @Test
    @DisplayName("Settlement on or after the redemption date, or before the dated date, is refused")
    void testRefusals() {
        final CouponTerms terms = CouponTerms.regular(0.05, 2, date(2020, 1, 15), date(2030, 1, 15), false);

        assertThatThrownBy(() -> CORPORATE.priceFromYield(terms, date(2030, 1, 15),
                Redemption.atPar(date(2030, 1, 15)), 0.04)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("settle");
        assertThatThrownBy(() -> CORPORATE.accruedInterest(terms, date(2019, 1, 1)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("dated date");
        assertThatThrownBy(() -> CORPORATE.yieldFromPrice(terms, date(2024, 1, 1),
                Redemption.atPar(date(2030, 1, 15)), -1.0)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("price");
    }

    private static CouponTerms oddLastBond() {
        return new CouponTerms(0.04, 2, date(2020, 3, 1), date(2020, 3, 1), date(2028, 9, 1), date(2028, 12, 20),
                false);
    }

    private static void assertWorked(final StreetConvention convention, final CouponTerms terms,
            final LocalDate settle, final Redemption redemption, final double yield, final double expectedPrice) {
        final double price = convention.priceFromYield(terms, settle, redemption, yield);
        assertThat(price).as("price at %s", settle).isCloseTo(expectedPrice, within(WORKED));
        assertThat(convention.yieldFromPrice(terms, settle, redemption, expectedPrice)).as("yield at %s", settle)
                .isCloseTo(yield, within(YIELD));
    }
}
