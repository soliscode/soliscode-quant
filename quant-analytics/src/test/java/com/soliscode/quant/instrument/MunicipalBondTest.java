/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.option.BermudanOptionStyle;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.terms.catalog.BondTypes;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/// Municipal notes and zeros built from their types, as `MunicipalNote` and `MunicipalZeroCouponBond` were before #94.
@DisplayName("US municipal notes and zero-coupon bonds")
class MunicipalBondTest {

    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 15);
    private static final LocalDate MATURITY = SETTLE.plusYears(10);

    private static Bond.Builder note() {
        return Bond.builder(BondTypes.US_MUNICIPAL_NOTE).setFirstSettleDate(SETTLE)
                .setMaturityDate(SETTLE.plusYears(1)).setInterestAtMaturity(0.03);
    }

    private static Bond.Builder zero() {
        return Bond.builder(BondTypes.US_MUNICIPAL_ZERO).setFirstSettleDate(SETTLE).setMaturityDate(MATURITY)
                .setOfferingYield(0.035);
    }

    @Test
    @DisplayName("without a first settle date they are refused")
    void firstSettleDateIsRequired() {
        assertThatExceptionOfType(IncompleteBuilderException.class)
                .isThrownBy(() -> Bond.builder(BondTypes.US_MUNICIPAL_NOTE).setMaturityDate(MATURITY)
                        .setInterestAtMaturity(0.03).build())
                .withMessageContaining("first settle date");
        assertThatExceptionOfType(IncompleteBuilderException.class)
                .isThrownBy(() -> Bond.builder(BondTypes.US_MUNICIPAL_ZERO).setMaturityDate(MATURITY)
                        .setOfferingYield(0.035).build())
                .withMessageContaining("first settle date");
    }

    @Test
    @DisplayName("a note's yield day count is the one set for it, not its accrual day count")
    void yieldDayCountIsTheOneSet() {
        final Bond note = note().setMaturityInterestDayCount(DayCounts.THIRTY_360_ISDA)
                .setYieldDayCount(DayCounts.ACTUAL_365_FIXED).build();

        assertThat(note.getYieldBasis().getDayCount()).isEqualTo(DayCounts.ACTUAL_365_FIXED);
    }

    @Test
    @DisplayName("a note's offering yield is its rate unless one is set")
    void offeringYieldIsTheRate() {
        assertThat(note().build().getOfferingYield()).isEqualTo(0.03);
        assertThat(note().setOfferingYield(0.031).build().getOfferingYield()).isEqualTo(0.031);
    }

    @Test
    @DisplayName("a zero is a bond of the municipal market")
    void zeroIsOfTheMunicipalMarket() {
        final Bond zero = zero().build();

        assertThat(zero.getMarket()).isSameAs(Markets.US_MUNICIPAL_BOND_MARKET);
        assertThat(zero.getFirstSettleDate()).isEqualTo(SETTLE);
        assertThat(zero.getMaturityDate()).isEqualTo(MATURITY);
        assertThat(zero.getPriceConvention())
                .isEqualTo(Markets.US_MUNICIPAL_BOND_MARKET.getDefaultPriceConvention());
    }

    @Test
    @DisplayName("a zero takes the yield basis of any zero in the municipal market (F-006 R-18)")
    void takesTheMunicipalZerosYieldBasis() {
        final Bond plain = Bond.builder().setMarket(Markets.US_MUNICIPAL_BOND_MARKET).setFirstSettleDate(SETTLE)
                .setMaturityDate(MATURITY).setOfferingYield(0.035).build();

        assertThat(zero().build().getYieldBasis()).isEqualTo(plain.getYieldBasis());
    }

    @Test
    @DisplayName("another market is accepted, and its conventions take the place of the municipal market's")
    void anotherMarketIsAccepted() {
        for (final Bond.Builder builder : List.of(note(), zero())) {
            final Bond moved = builder.setMarket(Markets.US_CORPORATE_BOND_MARKET).build();

            assertThat(moved.getMarket()).isSameAs(Markets.US_CORPORATE_BOND_MARKET);
            assertThat(moved.getCalendar()).isEqualTo(Markets.US_CORPORATE_BOND_MARKET.getDefaultCalendar());
        }
    }

    @Test
    @DisplayName("an option added to the builder after build() does not change the bond")
    void copiesItsOptions() {
        final EmbeddedOption call = new EmbeddedFullCallOption(100.0,
                new BermudanOptionStyle(List.of(SETTLE.plusYears(5)), 0), false);
        final Bond.Builder builder = zero().addOption(call);
        final Bond bond = builder.build();

        builder.addOption(call);

        assertThat(bond.getOptions()).hasSize(1);
    }
}
