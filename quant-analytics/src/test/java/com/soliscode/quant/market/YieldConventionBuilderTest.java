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

import com.soliscode.quant.calc.convention.MsrbConvention;
import com.soliscode.quant.calc.convention.StreetConvention;
import com.soliscode.quant.rate.InterestRateBases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/// Market builders carry a market's yield convention, and a different yield basis clears it (F-006 R-25).
@DisplayName("Tests for the yield convention in market builders")
class YieldConventionBuilderTest {

    @Test
    @DisplayName("A builder made from a market keeps its convention, and a change of call notice keeps it too")
    void testKept() {
        final BondMarket market = new BondMarket.Builder(Markets.US_MUNICIPAL_BOND_MARKET).build();

        assertThat(market.getYieldConvention()).contains(MsrbConvention.INSTANCE);
        assertThat(Markets.US_MUNICIPAL_BOND_MARKET.withCallNoticeDays(20).getYieldConvention())
                .contains(MsrbConvention.INSTANCE);
        assertThat(CustomBondMarket.builder(Markets.US_TREASURY_BOND_MARKET).build().getYieldConvention())
                .contains(StreetConvention.US_TREASURY);
    }

    @Test
    @DisplayName("withBasis, or a different yield basis, clears the convention; the same basis keeps it")
    void testCleared() {
        assertThat(Markets.US_MUNICIPAL_BOND_MARKET.withBasis(InterestRateBases.DEFAULT).getYieldConvention())
                .isEmpty();
        assertThat(new BondMarket.Builder(Markets.US_MUNICIPAL_BOND_MARKET)
                .setDefaultYieldBasis(InterestRateBases.US_MUNI_BOND).build().getYieldConvention())
                .contains(MsrbConvention.INSTANCE);
        assertThat(CustomBondMarket.builder(Markets.US_TREASURY_BOND_MARKET)
                .setDefaultYieldBasis(InterestRateBases.DEFAULT).build().getYieldConvention()).isEmpty();
    }

    @Test
    @DisplayName("A convention set on the builder is kept whatever basis is set after it, in either builder")
    void testExplicitConventionKept() {
        assertThat(new BondMarket.Builder().setYieldConvention(StreetConvention.US_CORPORATE)
                .setBasis(InterestRateBases.US_CORPORATE_BOND).build().getYieldConvention())
                .contains(StreetConvention.US_CORPORATE);
        assertThat(new BondMarket.Builder(Markets.US_MUNICIPAL_BOND_MARKET).setYieldConvention(MsrbConvention.INSTANCE)
                .setDefaultYieldBasis(InterestRateBases.DEFAULT).build().getYieldConvention())
                .contains(MsrbConvention.INSTANCE);
        assertThat(CustomBondMarket.builder().setYieldConvention(StreetConvention.US_CORPORATE)
                .setDefaultYieldBasis(InterestRateBases.DEFAULT).build().getYieldConvention())
                .contains(StreetConvention.US_CORPORATE);
    }

    @Test
    @DisplayName("A convention can be set, and is part of a market's equality")
    void testSetAndEquality() {
        final BondMarket withConvention = new BondMarket.Builder().setName("m")
                .setYieldConvention(StreetConvention.US_CORPORATE).build();
        final BondMarket without = new BondMarket.Builder().setName("m").build();

        assertThat(withConvention.getYieldConvention()).contains(StreetConvention.US_CORPORATE);
        assertThat(withConvention).isNotEqualTo(without);
        assertThat(withConvention.toString()).contains("StreetConvention[US corporate]");
        assertThatThrownBy(() -> new BondMarket.Builder().setYieldConvention(null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("yieldConvention");
    }
}
