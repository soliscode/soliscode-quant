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
package com.soliscode.quant.market.us;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.OptionConventions;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;

/// The U.S. corporate and agency markets' defaults (F-006 design section 4), and which market convention each US
/// market has. The conventions' values are tested in `MarketConventionTest`.
@DisplayName("Tests for the U.S. corporate and agency bond markets")
class USCorporateBondMarketTest {

    @Test
    @DisplayName("The corporate market's defaults: SIFMA, T+1, 30/360 semiannual, 30 days' notice, street convention")
    void testCorporateDefaults() {
        final BondMarket market = Markets.US_CORPORATE_BOND_MARKET;

        assertThat(market.getDefaultCalendar()).isEqualTo(Calendars.SIFMA_US);
        assertThat(market.getDefaultSettleDelay()).isEqualTo(1);
        assertThat(market.getDefaultYieldBasis()).isEqualTo(InterestRateBases.US_CORPORATE_BOND);
        assertThat(market.getDefaultYieldBasis().getDayCount()).isEqualTo(DayCounts.THIRTY_360_ISDA);
        // The coupon basis is the yield basis's day count and frequency with SIMPLE compounding (F-006 design 10.1;
        // ICMA Rule 251.1, SSCM and MSRB Rule G-33's coupon of 100 R/M); the yield basis stays PERIODIC.
        assertThat(market.getDefaultCouponRateBasis()).isEqualTo(InterestRateBases.US_CORPORATE_COUPON);
        assertThat(market.getDefaultCouponRateBasis().getCompounding()).isEqualTo(CompoundingMethod.SIMPLE);
        assertThat(market.getDefaultCouponRateBasis().getDayCount())
            .isEqualTo(InterestRateBases.US_CORPORATE_BOND.getDayCount());
        assertThat(market.getDefaultCouponRateBasis().getFrequency())
            .isEqualTo(InterestRateBases.US_CORPORATE_BOND.getFrequency());
        assertThat(market.getDefaultCallNoticeDays()).isEqualTo(30);
        assertThat(market.getDefaultDateAdjustment()).isEqualTo(DateAdjustments.FOLLOWING);
        assertThat(market.getDefaultRollConvention()).isEqualTo(RollConventions.DEFAULT);
        assertThat(market.getDefaultOptionConvention()).isEqualTo(OptionConventions.ONLY_OPTIMAL_CALLS);
        assertThat(market.getDefaultPriceConvention()).isEqualTo(PriceConvention.CLEAN_PRICE);
        assertThat(market.getMarketConvention()).isEqualTo(USCorporateBondMarket.MARKET_CONVENTION);
    }

    @Test
    @DisplayName("The agency market has the corporate market's defaults under its own name")
    void testAgencyDefaults() {
        final BondMarket agency = Markets.US_AGENCY_BOND_MARKET;

        assertThat(agency.getName()).isEqualTo("U.S. Agency Bond Market");
        assertThat(agency.getMarketConvention()).isEqualTo(USCorporateBondMarket.MARKET_CONVENTION);
        assertThat(agency.getDefaultYieldBasis()).isEqualTo(InterestRateBases.US_CORPORATE_BOND);
        assertThat(agency).isNotEqualTo(Markets.US_CORPORATE_BOND_MARKET);
        assertThat(agency).isEqualTo(new USAgencyBondMarket());
    }

    @Test
    @DisplayName("Each US market has its own market convention; the default market has the default one")
    void testConventions() {
        assertThat(Markets.US_TREASURY_BOND_MARKET.getMarketConvention())
            .isEqualTo(USTreasuryBondMarket.MARKET_CONVENTION);
        assertThat(Markets.US_MUNICIPAL_BOND_MARKET.getMarketConvention())
            .isEqualTo(USMunicipalBondMarket.MARKET_CONVENTION);
        assertThat(Markets.DEFAULT_BOND_MARKET.getMarketConvention()).isEqualTo(MarketConvention.DEFAULT);
        assertThat(USTreasuryBondMarket.MARKET_CONVENTION).isNotEqualTo(USMunicipalBondMarket.MARKET_CONVENTION)
            .isNotEqualTo(USCorporateBondMarket.MARKET_CONVENTION).isNotEqualTo(MarketConvention.DEFAULT);
    }
}
