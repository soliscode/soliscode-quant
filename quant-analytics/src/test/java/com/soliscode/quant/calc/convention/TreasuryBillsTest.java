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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/// Treasury bill prices and yields against 31 CFR Part 356, Appendix B, Section VI (2024 edition, govinfo.gov).
///
/// Prices are printed to six places (tolerance 1e-6). Rates are printed to three places in percent, and VI.D.1
/// rounds an intermediate to four significant figures before its last step, so rates are held to 5e-6 in decimal,
/// half a unit of the printed percentage's last place.
@DisplayName("Tests for TreasuryBills, 31 CFR 356 Appendix B Section VI")
class TreasuryBillsTest {

    private static final double PRICE_TOLERANCE = 1e-6;
    private static final double RATE_TOLERANCE = 5e-6;

    @Test
    @DisplayName("VI.A: a 90-day bill at a 7.610% discount rate costs 98.097500")
    void testPriceFromDiscountRate() {
        assertThat(TreasuryBills.priceFromDiscountRate(0.07610, 90)).isCloseTo(98.097500, within(PRICE_TOLERANCE));
    }

    @Test
    @DisplayName("VI.C: a 182-day bill at 95.934567 has a discount rate of .080415158, 8.042%")
    void testDiscountRateFromPrice() {
        final double rate = TreasuryBills.discountRateFromPrice(95.934567, 182);

        assertThat(rate).isCloseTo(0.080415158, within(1e-9));
        assertThat(rate).isCloseTo(0.08042, within(RATE_TOLERANCE));
    }

    @Test
    @DisplayName("VI.D.1: a 20-day bill at 99.559444 has an investment rate of 8.076%")
    void testInvestmentRateNotMoreThanHalfYear() {
        final double rate = TreasuryBills.investmentRate(99.559444, 20, 365);

        // VI.D.1 rounds (100 - P)/P to .004425 and prints .080756; unrounded, ((100 - P)/P)(y/r) is
        // .0807572509 (computed with Python's decimal module, 30 digits).
        assertThat(rate).isCloseTo(0.0807572509, within(1e-10));
        assertThat(rate).isCloseTo(0.080756, within(RATE_TOLERANCE));
        assertThat(rate).isCloseTo(0.08076, within(RATE_TOLERANCE));
    }

    @Test
    @DisplayName("VI.D.2: a 364-day bill at 92.265000 has an investment rate of .082373244, 8.237%")
    void testInvestmentRateMoreThanHalfYear() {
        final double rate = TreasuryBills.investmentRate(92.265000, 364, 365);

        assertThat(rate).isCloseTo(0.082373244, within(1e-9));
        assertThat(rate).isCloseTo(0.08237, within(RATE_TOLERANCE));
    }

    /// The price from the investment rate inverts the rate, on both sides of the half-year: r = 182 and 183 with
    /// y = 365 (183 is more than half a year) and with y = 366 (183 is exactly half, where both formulas agree).
    @ParameterizedTest(name = "r = {0}, y = {1}")
    @CsvSource({"182, 365", "183, 365", "182, 366", "183, 366", "364, 365", "364, 366"})
    void testInvestmentRateRoundTrip(final int days, final int daysInYear) {
        final double price = 97.5;

        final double rate = TreasuryBills.investmentRate(price, days, daysInYear);

        assertThat(TreasuryBills.priceFromInvestmentRate(rate, days, daysInYear)).isCloseTo(price, within(1e-10));
    }

    @Test
    @DisplayName("VI.D.2's formula equals VI.D.1's at exactly half a year, r = y/2")
    void testFormulasAgreeAtHalfYear() {
        // At r = 183 and y = 366, a = r/(2y) - 0.25 = 0 and P[1 + (r - y/2)(i/y)](1 + i/2) = 100 is P(1 + i/2) = 100,
        // whose root is VI.D.1's ((100 - P)/P)(y/r) with y/r = 2.
        final double price = 97.5;

        assertThat(TreasuryBills.investmentRate(price, 183, 366)).isCloseTo((100.0 - price) / price * 2.0,
                within(1e-15));
    }

    @Test
    @DisplayName("The money-market yield is simple interest on an actual/360 basis")
    void testMoneyMarketYield() {
        // (100 - 98.0975)/98.0975 x 360/90 = .0775758811 (Python's decimal module, 30 digits).
        assertThat(TreasuryBills.moneyMarketYield(98.0975, 90)).isCloseTo(0.0775758811, within(1e-10));
    }

    /// VI.D's y: 365, or 366 when the year from the issue date contains a 29 February. Its own examples are the
    /// first two rows; an issue on 29 February itself has y = 366.
    @ParameterizedTest(name = "issued {0}: y = {1}")
    @CsvSource({"2019-02-28, 365", "2019-03-01, 366", "2024-02-29, 366", "2024-03-01, 365", "2023-03-01, 366",
        "2023-02-28, 365"})
    void testDaysInYear(final LocalDate issue, final int expected) {
        assertThat(TreasuryBills.daysInYear(issue)).isEqualTo(expected);
    }

    @Test
    @DisplayName("Days that are not positive and prices that are not positive are refused, naming the argument")
    void testRefusals() {
        assertThatThrownBy(() -> TreasuryBills.priceFromDiscountRate(0.05, 0))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("days");
        assertThatThrownBy(() -> TreasuryBills.investmentRate(-1.0, 90, 365))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("price");
        assertThatThrownBy(() -> TreasuryBills.investmentRate(99.0, 90, 360))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("daysInYear");
        assertThatThrownBy(() -> TreasuryBills.daysInYear(null)).isInstanceOf(NullPointerException.class);
    }
}
