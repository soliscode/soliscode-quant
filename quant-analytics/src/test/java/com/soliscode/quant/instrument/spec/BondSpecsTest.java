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
package com.soliscode.quant.instrument.spec;

import java.lang.reflect.Modifier;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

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
