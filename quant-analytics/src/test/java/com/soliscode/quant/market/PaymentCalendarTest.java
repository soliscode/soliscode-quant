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

import com.soliscode.quant.time.calendar.Calendars;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.junit.jupiter.api.Assertions.assertEquals;

/// A bond market's payment calendar: the US Treasury market pays on the Federal Reserve's business days (31 CFR
/// 356.30(a)), and markets made from it keep that calendar.
@DisplayName("a bond market's payment calendar")
class PaymentCalendarTest {

    @Test
    @DisplayName("is the default calendar unless the market has its own")
    void testDefaults() {
        assertEquals(Calendars.US_FEDERAL_RESERVE, Markets.US_TREASURY_BOND_MARKET.getDefaultPaymentCalendar());
        assertEquals(Calendars.SIFMA_US, Markets.US_MUNICIPAL_BOND_MARKET.getDefaultPaymentCalendar());
        assertEquals(Markets.DEFAULT_BOND_MARKET.getDefaultCalendar(),
            Markets.DEFAULT_BOND_MARKET.getDefaultPaymentCalendar());
        BondMarket built = BondMarket.builder().setDefaultCalendar(Calendars.SIFMA_US).build();
        assertEquals(Calendars.SIFMA_US, built.getDefaultPaymentCalendar());
    }

    @Test
    @DisplayName("is kept by markets made from the Treasury market")
    void testCopiesOfTheTreasuryMarket() {
        BondMarket treasury = Markets.US_TREASURY_BOND_MARKET;
        assertEquals(Calendars.US_FEDERAL_RESERVE, treasury.withCallNoticeDays(30).getDefaultPaymentCalendar());
        assertEquals(Calendars.US_FEDERAL_RESERVE,
            treasury.withBasis(treasury.getDefaultYieldBasis()).getDefaultPaymentCalendar());
        assertEquals(Calendars.US_FEDERAL_RESERVE,
            CustomBondMarket.builder(treasury).build().getDefaultPaymentCalendar());
        assertEquals(Calendars.US_FEDERAL_RESERVE,
            CustomBondMarket.builder(CustomBondMarket.builder(treasury)).build().getDefaultPaymentCalendar());
    }

    @Test
    @DisplayName("follows a new default calendar when the market copied had no payment calendar of its own")
    void testFollowsTheCalendar() {
        BondMarket market = new BondMarket.Builder(Markets.US_MUNICIPAL_BOND_MARKET)
            .setDefaultCalendar(Calendars.WEEKENDS_ONLY).build();
        CustomBondMarket custom = CustomBondMarket.builder(Markets.US_MUNICIPAL_BOND_MARKET)
            .setDefaultCalendar(Calendars.WEEKENDS_ONLY).build();

        assertEquals(Calendars.WEEKENDS_ONLY, market.getDefaultPaymentCalendar());
        assertEquals(Calendars.WEEKENDS_ONLY, custom.getDefaultPaymentCalendar());
    }

    @Test
    @DisplayName("can be set, and makes markets unequal")
    void testSetAndEquals() {
        CustomBondMarket.Builder builder = CustomBondMarket.builder().setName("m");
        CustomBondMarket plain = builder.build();
        CustomBondMarket fed = builder.copy().setDefaultPaymentCalendar(Calendars.US_FEDERAL_RESERVE).build();
        BondMarket viaInterface = BondMarket.builder().setName("n")
            .setDefaultPaymentCalendar(Calendars.US_FEDERAL_RESERVE).build();

        assertEquals(Calendars.US_FEDERAL_RESERVE, fed.getDefaultPaymentCalendar());
        assertEquals(Calendars.US_FEDERAL_RESERVE, viaInterface.getDefaultPaymentCalendar());
        assertThat(fed).isNotEqualTo(plain);
        assertThat(fed.toString()).contains("defaultPaymentCalendar");
        assertThatNullPointerException().isThrownBy(() -> builder.setDefaultPaymentCalendar(null))
            .withMessage("defaultPaymentCalendar");
        assertThatNullPointerException().isThrownBy(() -> BondMarket.builder().setDefaultPaymentCalendar(null))
            .withMessage("defaultPaymentCalendar");
    }
}
