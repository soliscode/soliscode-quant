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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/// The yield solver of the conventions (F-006 R-08): its bracket widens below −0.5 and above 1, it solves to 1e-10,
/// and a price it cannot reach throws [YieldNotFoundException].
@DisplayName("Tests for the conventions' yield solver")
class YieldSolverTest {

    private static final CouponTerms TERMS = CouponTerms.regular(0.05, 2, date(2020, 1, 15), date(2050, 1, 15),
            false);
    private static final Redemption MATURITY = Redemption.atPar(date(2050, 1, 15));

    /// The yield of the price at a yield is that yield, outside the first bracket [−0.5, 1] too.
    @ParameterizedTest(name = "yield {0}")
    @ValueSource(doubles = {-1.5, -0.8, -0.01, 0.0, 0.04, 0.9, 3.0, 6.0})
    void testRoundTrip(final double yield) {
        final double price = StreetConvention.US_CORPORATE.priceFromYield(TERMS, date(2024, 3, 10), MATURITY, yield);

        assertThat(StreetConvention.US_CORPORATE.yieldFromPrice(TERMS, date(2024, 3, 10), MATURITY, price))
                .isCloseTo(yield, within(1e-10));
    }

    @Test
    @DisplayName("The final period's closed form refuses a yield at or below -M, as the solver does")
    void testClosedFormBelowMinusM() {
        // 1000 clean with 115/180 of a period left would need Y/2 below -1.
        assertThatThrownBy(() -> StreetConvention.US_CORPORATE.yieldFromPrice(TERMS, date(2049, 9, 20), MATURITY,
                1000.0)).isInstanceOf(YieldNotFoundException.class).hasMessageContaining("-2");
    }

    @Test
    @DisplayName("Terms out of reach of the formulas are refused, and accrued interest after maturity")
    void testRefusals() {
        assertThatThrownBy(() -> CouponTerms.regular(0.05, 2, date(2020, 1, 15), date(2030, 1, 15), true))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("endOfMonth");
        assertThatThrownBy(() -> StreetConvention.US_CORPORATE.accruedInterest(TERMS, date(2050, 1, 15)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("maturity");
    }

    @Test
    @DisplayName("A zero is priced on a semiannual grid whatever frequency its terms carry")
    void testZeroIgnoresFrequency() {
        final CouponTerms quarterly = new CouponTerms(0.0, 4, date(2020, 1, 15), date(2030, 1, 15),
                date(2030, 1, 15), date(2030, 1, 15), false);
        final CouponTerms zero = CouponTerms.zeroCoupon(date(2020, 1, 15), date(2030, 1, 15));
        final Redemption redemption = Redemption.atPar(date(2030, 1, 15));

        assertThat(StreetConvention.US_CORPORATE.priceFromYield(quarterly, date(2024, 3, 10), redemption, 0.05))
                .isEqualTo(StreetConvention.US_CORPORATE.priceFromYield(zero, date(2024, 3, 10), redemption, 0.05));
    }

    @Test
    @DisplayName("A price no yield within the bracket's widening reaches throws, naming the price and the date")
    void testUnreachablePrice() {
        // Settled on a coupon date there is no accrued interest, so the clean price only nears 0 as the yield grows:
        // 1e-300 needs a yield far past the bracket's 30 doublings.
        assertThatThrownBy(() -> StreetConvention.US_CORPORATE.yieldFromPrice(TERMS, date(2024, 1, 15), MATURITY,
                1e-300)).isInstanceOf(YieldNotFoundException.class).hasMessageContaining("1.0E-300")
                .hasMessageContaining("2050-01-15");
    }
}
