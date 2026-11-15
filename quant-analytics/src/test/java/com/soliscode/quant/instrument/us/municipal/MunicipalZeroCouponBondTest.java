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
package com.soliscode.quant.instrument.us.municipal;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.instrument.ZeroCouponBond;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.style.BermudanOptionStyle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// `MunicipalZeroCouponBond`'s builder (T-0028). Until T-0028 its constructor called `setMarket`, which the same class
/// overrode to throw, so no municipal zero could be built, and it was declared to build a plain `ZeroCouponBond`.
@DisplayName("Tests for MunicipalZeroCouponBond's builder")
class MunicipalZeroCouponBondTest {

    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 15);
    private static final LocalDate MATURITY = SETTLE.plusYears(10);

    private static MunicipalZeroCouponBond.Builder builder() {
        return MunicipalZeroCouponBond.builder().setFirstSettleDate(SETTLE).setMaturityDate(MATURITY)
            .setOfferingYield(0.035);
    }

    @Test
    @DisplayName("The builder builds a municipal zero-coupon bond in the US municipal market")
    void buildsAMunicipalZeroInTheMunicipalMarket() {
        MunicipalZeroCouponBond bond = builder().build();

        assertSame(Markets.US_MUNICIPAL_BOND_MARKET, bond.getMarket());
        assertEquals(SETTLE, bond.getFirstSettleDate());
        assertEquals(MATURITY, bond.getMaturityDate());
        assertEquals(Markets.US_MUNICIPAL_BOND_MARKET.getDefaultPriceConvention(), bond.getPriceConvention());
    }

    @Test
    @DisplayName("Setting the municipal market again is allowed and any other market is refused")
    void anotherMarketIsRefused() {
        assertEquals(Markets.US_MUNICIPAL_BOND_MARKET,
            builder().setMarket(Markets.US_MUNICIPAL_BOND_MARKET).build().getMarket());
        assertThrows(UnsupportedOperationException.class,
            () -> builder().setMarket(Markets.DEFAULT_BOND_MARKET));
    }

    @Test
    @DisplayName("A bond without a first settle date is refused")
    void missingFirstSettleDateIsRefused() {
        IncompleteBuilderException e = assertThrows(IncompleteBuilderException.class,
            () -> MunicipalZeroCouponBond.builder().setMaturityDate(MATURITY).setOfferingYield(0.035).build());
        assertTrue(e.getMessage().contains("first settle date"), e.getMessage());
    }

    @Test
    @DisplayName("An option added to the builder after build() does not change the bond")
    void copiesItsOptions() {
        EmbeddedOption call = new EmbeddedFullCallOption(100.0,
            new BermudanOptionStyle(List.of(SETTLE.plusYears(5)), 0), false);
        MunicipalZeroCouponBond.Builder builder = builder().addOption(call);
        MunicipalZeroCouponBond bond = builder.build();

        builder.addOption(call);

        assertEquals(1, bond.getOptions().size());
    }

    @Test
    @DisplayName("The bond takes the yield basis of a zero-coupon bond in the municipal market (F-006 R-18)")
    void takesTheMunicipalZerosYieldBasis() {
        ZeroCouponBond zero = new ZeroCouponBond.BuilderBase().setMarket(Markets.US_MUNICIPAL_BOND_MARKET)
            .setFirstSettleDate(SETTLE).setMaturityDate(MATURITY).setOfferingYield(0.035).build();

        assertEquals(zero.getYieldBasis(), builder().build().getYieldBasis());
    }
}
