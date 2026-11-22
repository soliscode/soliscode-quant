/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument.spec;

import java.lang.reflect.Modifier;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.instrument.DefaultFixedCouponBondSpec;
import com.soliscode.quant.instrument.FixedCouponBondSpec;
import com.soliscode.quant.instrument.spec.us.municipal.MunicipalFixedCouponBondSpec;

import static org.assertj.core.api.Assertions.assertThat;

/// `BondSpecs` may be extended (#44, L15): a library adds its own specifications in a subclass, beside the library's.
@DisplayName("BondSpecs")
class BondSpecsTest {

    /// A holder of specifications of its own, which also inherits the library's.
    private static final class MoreBondSpecs extends BondSpecs {
        static final FixedCouponBondSpec MUNICIPAL_AGAIN = MunicipalFixedCouponBondSpec.getInstance();

        private MoreBondSpecs() {
        }
    }

    @Test
    @DisplayName("may be subclassed, the subclass holding its own specifications beside the library's")
    void subclass() {
        assertThat(Modifier.isFinal(BondSpecs.class.getModifiers())).isFalse();
        assertThat(MoreBondSpecs.MUNICIPAL_AGAIN).isSameAs(BondSpecs.MUNICIPAL_FIXED_COUPON_BOND);
        assertThat(MoreBondSpecs.DEFAULT_FIXED_COUPON_BOND).isSameAs(DefaultFixedCouponBondSpec.getInstance());
    }

    @Test
    @DisplayName("has only a protected constructor, so only a subclass makes one")
    void protectedConstructor() throws NoSuchMethodException {
        assertThat(BondSpecs.class.getDeclaredConstructors()).hasSize(1);
        assertThat(Modifier.isProtected(BondSpecs.class.getDeclaredConstructor().getModifiers())).isTrue();
    }
}
