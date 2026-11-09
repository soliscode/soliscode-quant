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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.Calendars;

import static org.assertj.core.api.Assertions.assertThat;

/// `equals` and `hashCode` of [AbstractMarket] agree, as the `Object` contract requires: equal markets have equal hash
/// codes. Until #25 the hash code included the calendar and `equals` did not, so two markets that differ only in
/// their calendar were equal with different hash codes.
@DisplayName("Tests for AbstractMarket equals and hashCode")
public class AbstractMarketTest {

    private static final class TestMarket extends AbstractMarket {

        private final Calendar calendar;
        private final int settleDelay;

        TestMarket(final String name, final Calendar calendarArg, final int settleDelayArg) {
            super(name);
            this.calendar = calendarArg;
            this.settleDelay = settleDelayArg;
        }

        @Override
        public Calendar getDefaultCalendar() {
            return calendar;
        }

        @Override
        public int getDefaultSettleDelay() {
            return settleDelay;
        }
    }

    @Test
    @DisplayName("markets with the same name, calendar and settle delay are equal, with equal hash codes")
    void equalMarketsHaveEqualHashCodes() {
        TestMarket one = new TestMarket("Test", Calendars.WEEKENDS_ONLY, 1);
        TestMarket other = new TestMarket("Test", Calendars.WEEKENDS_ONLY, 1);
        assertThat(one).isEqualTo(other);
        assertThat(one.hashCode()).isEqualTo(other.hashCode());
    }

    @Test
    @DisplayName("markets that differ only in their calendar are not equal")
    void marketsWithDifferentCalendarsAreNotEqual() {
        TestMarket weekends = new TestMarket("Test", Calendars.WEEKENDS_ONLY, 1);
        TestMarket sifma = new TestMarket("Test", Calendars.SIFMA_US, 1);
        assertThat(weekends).isNotEqualTo(sifma);
        assertThat(sifma).isNotEqualTo(weekends);
    }

    @Test
    @DisplayName("a plain market and a bond market are not equal in either order, though they share name, calendar "
        + "and settle delay")
    void plainAndBondMarketsAreNotEqual() {
        // The default market and a custom bond market made from the default bond market are both named "Default",
        // on the weekends-only calendar, T+1. Until #25 the plain market equalled the bond market, but not the
        // reverse, with different hash codes.
        Market plain = Markets.DEFAULT_MARKET;
        BondMarket bond = Markets.DEFAULT_BOND_MARKET.withBasis(InterestRateBases.US_CORPORATE_BOND);
        assertThat(plain).isNotEqualTo(bond);
        assertThat(bond).isNotEqualTo(plain);
    }

    @Test
    @DisplayName("the default market and the default bond market stay equal, with equal hash codes")
    void defaultMarketsStayEqual() {
        // DefaultBondMarket extends DefaultMarket, adding nothing to equals or hashCode, so the two share one entry
        // in each of the registries in Symbols.
        assertThat(Markets.DEFAULT_MARKET).isEqualTo(Markets.DEFAULT_BOND_MARKET);
        assertThat(Markets.DEFAULT_BOND_MARKET).isEqualTo(Markets.DEFAULT_MARKET);
        assertThat(Markets.DEFAULT_MARKET.hashCode()).isEqualTo(Markets.DEFAULT_BOND_MARKET.hashCode());
    }

    @Test
    @DisplayName("markets that differ only in their settle delay or name are not equal")
    void marketsWithDifferentDelaysOrNamesAreNotEqual() {
        TestMarket market = new TestMarket("Test", Calendars.WEEKENDS_ONLY, 1);
        assertThat(market).isNotEqualTo(new TestMarket("Test", Calendars.WEEKENDS_ONLY, 2));
        assertThat(market).isNotEqualTo(new TestMarket("Other", Calendars.WEEKENDS_ONLY, 1));
    }
}
