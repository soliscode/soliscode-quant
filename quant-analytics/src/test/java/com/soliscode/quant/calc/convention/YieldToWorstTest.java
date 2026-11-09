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
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedPartialCallOption;
import com.soliscode.quant.option.EmbeddedPrerefunding;
import com.soliscode.quant.option.style.AmericanOptionStyle;
import com.soliscode.quant.option.style.EuropeanOptionStyle;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// The price and yield to the lower of call and maturity (F-006 R-16, R-23), MSRB Rule G-15(a)(i)(A)(5)(c), on a
/// municipal bond described here: 5%, dated 2016-04-01, due 2031-04-01, traded 2024-06-12 and settled 2024-06-14.
///
/// Each price is G-33(b)(i)(B) to one redemption, computed outside this code with Python's `decimal` module at 40
/// digits (task #29's reference script); the test checks which redemption is chosen and its price, to 1e-9.
@DisplayName("Tests for YieldToWorst, MSRB Rule G-15")
class YieldToWorstTest {

    private static final double WORKED = 1e-9;
    private static final LocalDate TRADE = date(2024, 6, 12);
    private static final LocalDate SETTLE = date(2024, 6, 14);
    private static final LocalDate MATURITY = date(2031, 4, 1);
    private static final CouponTerms TERMS = CouponTerms.regular(0.05, 2, date(2016, 4, 1), MATURITY, false);
    private static final MsrbConvention MSRB = MsrbConvention.INSTANCE;

    @Test
    @DisplayName("A premium bond is priced to its call: at 3.2%, 103.114771 to 2026-04-01 against 110.913061")
    void testPremiumToCall() {
        final YieldResult result = priceToWorst(List.of(call(date(2026, 4, 1), 100.0, false)), 0.032);

        assertThat(result.redemption()).isEqualTo(new Redemption(date(2026, 4, 1), 100.0));
        assertThat(result.price()).isCloseTo(103.114771144841, within(WORKED));
    }

    @Test
    @DisplayName("A discount bond is priced to maturity: at 6%, 94.475948 against 98.311136 to the call")
    void testDiscountToMaturity() {
        final YieldResult result = priceToWorst(List.of(call(date(2026, 4, 1), 100.0, false)), 0.06);

        assertThat(result.redemption()).isEqualTo(Redemption.atPar(MATURITY));
        assertThat(result.price()).isCloseTo(94.475947648865, within(WORKED));
    }

    @Test
    @DisplayName("Declining premium calls: the lowest price, 105.003854 to 2026-04-01 at 102 (c)(iv)(A)")
    void testDecliningPremiums() {
        // 2026-04-01 at 102: 105.003854; 2027-04-01 at 101: 105.690021; 2028-04-01 at 100: 106.383339; maturity
        // 110.913061.
        final YieldResult result = priceToWorst(decliningCalls(), 0.032);

        assertThat(result.redemption()).isEqualTo(new Redemption(date(2026, 4, 1), 102.0));
        assertThat(result.price()).isCloseTo(105.003853734389, within(WORKED));
    }

    @Test
    @DisplayName("The lowest yield from a price: at 104, 3.760258% to 2026-04-01 at 102")
    void testLowestYieldFromPrice() {
        // To 2026 at 102: .0376026; 2027 at 101: .0381866; 2028 at 100: .0385585; maturity: .0431366.
        final List<Redemption> candidates = YieldToWorst.candidates(MATURITY, decliningCalls(), 100.0,
                TRADE, SETTLE);

        final YieldResult result = YieldToWorst.yieldFromPrice(MSRB, TERMS, candidates, SETTLE, 104.0);

        assertThat(result.redemption()).isEqualTo(new Redemption(date(2026, 4, 1), 102.0));
        assertThat(result.yieldRate()).isCloseTo(0.037602581242, within(1e-10));
    }

    @Test
    @DisplayName("A pre-refunded bond is priced only to its pre-refunding: 104.774995 to 2027-04-01 at 100 (c)(iv)(E)")
    void testPrerefunded() {
        final List<Redemption> candidates = YieldToWorst.candidates(MATURITY,
                List.of(call(date(2026, 4, 1), 100.0, false), new EmbeddedPrerefunding(date(2027, 4, 1), 100.0)),
                100.0, TRADE, SETTLE);

        assertThat(candidates).containsExactly(new Redemption(date(2027, 4, 1), 100.0));
        assertThat(YieldToWorst.priceFromYield(MSRB, TERMS, candidates, SETTLE, 0.032).price())
                .isCloseTo(104.774994699113, within(WORKED));
    }

    @Test
    @DisplayName("A defeased call and a partial call are not candidates (c)(ii)")
    void testDefeasedAndPartialCallsIgnored() {
        final List<EmbeddedOption> options = List.of(call(date(2026, 4, 1), 100.0, true),
                new EmbeddedPartialCallOption(100.0, 25.0, new EuropeanOptionStyle(date(2027, 4, 1), 0), false));

        assertThat(YieldToWorst.candidates(MATURITY, options, 100.0, TRADE, SETTLE))
                .containsExactly(Redemption.atPar(MATURITY));
    }

    @Test
    @DisplayName("A continuously callable bond: notice the day after the trade, 30 days, so 2024-07-13 (c)(iv)(B)")
    void testContinuouslyCallable() {
        final List<EmbeddedOption> options = List.of(new EmbeddedFullCallOption(100.0,
                new AmericanOptionStyle(date(2020, 1, 1), MATURITY, 30), false));

        final YieldResult result = priceToWorst(options, 0.032);

        // 2024-07-13 is off the coupon cycle, so it ends an odd final period from 2024-04-01 (R-02, R-22): Excel
        // ODDLYIELD's formula solved for the price, with G-33(e)'s days.
        assertThat(result.redemption()).isEqualTo(Redemption.atPar(date(2024, 7, 13)));
        assertThat(result.price()).isCloseTo(100.142020322921, within(WORKED));
    }

    @Test
    @DisplayName("Maturity alone gives the yield to maturity SEC Rule 10b-10(a)(5)(ii) asks for")
    void testMaturityOnly() {
        final YieldResult result = YieldToWorst.yieldFromPrice(MSRB, TERMS, YieldToWorst.maturityOnly(MATURITY),
                SETTLE, 104.0);

        assertThat(result.yieldRate()).isCloseTo(0.043136612361, within(1e-10));
    }

    private static YieldResult priceToWorst(final List<EmbeddedOption> options, final double yield) {
        final List<Redemption> candidates = YieldToWorst.candidates(MATURITY, options, 100.0, TRADE, SETTLE);
        return YieldToWorst.priceFromYield(MSRB, TERMS, candidates, SETTLE, yield);
    }

    private static List<EmbeddedOption> decliningCalls() {
        return List.of(call(date(2026, 4, 1), 102.0, false), call(date(2027, 4, 1), 101.0, false),
                call(date(2028, 4, 1), 100.0, false));
    }

    private static EmbeddedOption call(final LocalDate date, final double price, final boolean defeased) {
        return new EmbeddedFullCallOption(price, new EuropeanOptionStyle(date, 30), defeased);
    }
}
