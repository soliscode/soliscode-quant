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

package com.soliscode.quant.market;

import java.time.LocalDate;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.market.quote.PriceQuote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/// Settlement moves forward in business days on the market's calendar (T-0042). Regular-way settlement is "the
/// first business day after the date of the contract" in US securities (SEC Rule 15c6-1(a), as amended in 2023,
/// with compliance from 28 May 2024), and in municipal securities (MSRB Rules G-12(b) and G-15(b), as amended effective
/// 28 May 2024).
///
/// The SIFMA dates are from SIFMA's 2024 US holiday recommendations: full closes on Thursday 4 July (Independence
/// Day) and Monday 2 September (Labor Day). The weekends-only calendar closes only on Saturdays and Sundays.
@DisplayName("Tests for Market.getSettleDate")
class MarketSettleDateTest {

    private static final LocalDate FRIDAY = LocalDate.of(2024, 6, 7);
    private static final LocalDate MONDAY = LocalDate.of(2024, 6, 10);
    private static final LocalDate DAY_BEFORE_JULY_4 = LocalDate.of(2024, 7, 3);
    private static final LocalDate DAY_AFTER_JULY_4 = LocalDate.of(2024, 7, 5);
    private static final LocalDate FRIDAY_BEFORE_LABOR_DAY = LocalDate.of(2024, 8, 30);
    private static final LocalDate TUESDAY_AFTER_LABOR_DAY = LocalDate.of(2024, 9, 3);

    /// Each market, a trade date and its T+1 settle date: across a weekend, a holiday, and both.
    static Stream<Arguments> tPlusOne() {
        return Stream.of(
            Arguments.of(Markets.DEFAULT_MARKET, FRIDAY, MONDAY),
            Arguments.of(Markets.DEFAULT_BOND_MARKET, FRIDAY, MONDAY),
            Arguments.of(Markets.DEFAULT_MARKET, DAY_BEFORE_JULY_4, LocalDate.of(2024, 7, 4)),
            Arguments.of(Markets.US_TREASURY_BOND_MARKET, FRIDAY, MONDAY),
            Arguments.of(Markets.US_TREASURY_BOND_MARKET, DAY_BEFORE_JULY_4, DAY_AFTER_JULY_4),
            Arguments.of(Markets.US_TREASURY_BOND_MARKET, FRIDAY_BEFORE_LABOR_DAY, TUESDAY_AFTER_LABOR_DAY),
            Arguments.of(Markets.US_MUNICIPAL_BOND_MARKET, FRIDAY, MONDAY),
            Arguments.of(Markets.US_MUNICIPAL_BOND_MARKET, DAY_BEFORE_JULY_4, DAY_AFTER_JULY_4),
            Arguments.of(Markets.US_MUNICIPAL_BOND_MARKET, FRIDAY_BEFORE_LABOR_DAY, TUESDAY_AFTER_LABOR_DAY),
            Arguments.of(Markets.US_CORPORATE_BOND_MARKET, DAY_BEFORE_JULY_4, DAY_AFTER_JULY_4),
            Arguments.of(Markets.US_CORPORATE_BOND_MARKET, FRIDAY_BEFORE_LABOR_DAY, TUESDAY_AFTER_LABOR_DAY),
            Arguments.of(Markets.US_AGENCY_BOND_MARKET, FRIDAY_BEFORE_LABOR_DAY, TUESDAY_AFTER_LABOR_DAY));
    }

    @ParameterizedTest(name = "{0}: traded {1}, settles {2}")
    @MethodSource("tPlusOne")
    @DisplayName("the market's default delay settles T+1 in business days")
    void defaultDelaySettlesInBusinessDays(final Market market, final LocalDate tradeDate, final LocalDate settle) {
        assertThat(market.getDefaultSettleDelay()).isEqualTo(1);
        assertThat(market.getSettleDate(tradeDate)).isEqualTo(settle);
    }

    @ParameterizedTest(name = "{0}: traded {1}, settles {2}")
    @MethodSource("tPlusOne")
    @DisplayName("an explicit delay of one settles on the same business day as the default delay")
    void explicitDelaySettlesInBusinessDays(final Market market, final LocalDate tradeDate, final LocalDate settle) {
        assertThat(market.getSettleDate(tradeDate, 1)).isEqualTo(settle);
    }

    @ParameterizedTest(name = "{0}: traded {1}, settles {2}")
    @MethodSource("tPlusOne")
    @DisplayName("a quote with an explicit delay settles where a quote with the market's default delay does")
    void quotesSettleAlikeWithExplicitAndDefaultDelay(final Market market, final LocalDate tradeDate,
            final LocalDate settle) {
        PriceQuote byDefault = PriceQuote.builder().setPrice(99.0).setTradeDate(tradeDate).setMarket(market).build();
        PriceQuote explicit = PriceQuote.builder().setPrice(99.0).setTradeDate(tradeDate).setMarket(market)
            .setSettleDelay(market.getDefaultSettleDelay()).build();
        assertThat(byDefault.getSettleDate()).isEqualTo(settle);
        assertThat(explicit.getSettleDate()).isEqualTo(settle);
    }

    @Test
    @DisplayName("a delay of more than one counts each business day, skipping weekends and holidays")
    void longerDelayCountsBusinessDays() {
        // Wednesday 3 July 2024, T+3 on the SIFMA calendar: Friday 5, Monday 8, Tuesday 9 July.
        assertThat(Markets.US_TREASURY_BOND_MARKET.getSettleDate(DAY_BEFORE_JULY_4, 3))
            .isEqualTo(LocalDate.of(2024, 7, 9));
        // On the weekends-only calendar the holiday is a business day: Thursday 4, Friday 5, Monday 8 July.
        assertThat(Markets.DEFAULT_MARKET.getSettleDate(DAY_BEFORE_JULY_4, 3)).isEqualTo(LocalDate.of(2024, 7, 8));
    }

    @Test
    @DisplayName("a delay of zero settles on the trade date")
    void zeroDelaySettlesOnTheTradeDate() {
        assertThat(Markets.US_TREASURY_BOND_MARKET.getSettleDate(FRIDAY, 0)).isEqualTo(FRIDAY);
    }

    @Test
    @DisplayName("a negative delay is refused, naming the argument")
    void negativeDelayIsRefused() {
        assertThatIllegalArgumentException()
            .isThrownBy(() -> Markets.DEFAULT_MARKET.getSettleDate(FRIDAY, -1))
            .withMessageContaining("settleDelay");
    }

    @Test
    @DisplayName("a bond market with a negative default delay is refused when built, naming the argument")
    void negativeDefaultDelayIsRefusedWhenBuilt() {
        assertThatIllegalArgumentException()
            .isThrownBy(() -> new BondMarket.Builder(Markets.DEFAULT_BOND_MARKET)
                .setDefaultSettlementDateOffset(-1).build())
            .withMessageContaining("defaultSettleDelay");
        assertThatIllegalArgumentException()
            .isThrownBy(() -> CustomBondMarket.builder(Markets.US_TREASURY_BOND_MARKET)
                .setDefaultSettleDelay(-1).build())
            .withMessageContaining("defaultSettleDelay");
    }
}
