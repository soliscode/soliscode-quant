/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.option.BermudanOptionStyle;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// A built bond holds a copy of its builder's options (T-0028): an option added to the builder after `build()` does
/// not reach the bond, and the bond's list cannot be changed.
@DisplayName("A built bond copies its builder's options")
class BuiltBondOptionsTest {

    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 15);
    private static final LocalDate MATURITY = SETTLE.plusYears(4);

    private static EmbeddedOption callAt(final int year) {
        return new EmbeddedFullCallOption(100.0, new BermudanOptionStyle(List.of(SETTLE.plusYears(year)), 0), false);
    }

    @Test
    @DisplayName("An option added to a fixed-coupon bond's builder after build() does not change the bond")
    void fixedCouponBondCopiesItsOptions() {
        FixedCouponBond.Builder builder = FixedCouponBond.builder().setFirstSettleDate(SETTLE)
            .setMaturityDate(MATURITY).setAnnualRate(0.05).addOption(callAt(1));
        FixedCouponBond bond = builder.build();

        builder.addOption(callAt(2));

        assertEquals(1, bond.getOptions().size());
        assertThrows(UnsupportedOperationException.class, () -> bond.getOptions().add(callAt(3)));
    }

    @Test
    @DisplayName("An option added to a zero-coupon bond's builder after build() does not change the bond")
    void zeroCouponBondCopiesItsOptions() {
        ZeroCouponBond.BuilderBase builder = new ZeroCouponBond.BuilderBase().setFirstSettleDate(SETTLE)
            .setMaturityDate(MATURITY).setOfferingYield(0.04).addOption(callAt(1));
        ZeroCouponBond bond = builder.build();

        builder.addOption(callAt(2));

        assertEquals(1, bond.getOptions().size());
        assertThrows(UnsupportedOperationException.class, () -> bond.getOptions().add(callAt(3)));
    }
}
