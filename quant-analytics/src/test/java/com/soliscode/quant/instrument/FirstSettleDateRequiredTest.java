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
package com.soliscode.quant.instrument;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.termstructure.YieldTermStructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// A bond's first settle date is required (T-0028, the user's decision): until T-0028 a builder without one took
/// today's date from the system clock, so the same code built a different bond on each day it ran.
@DisplayName("A bond is not built without a first settle date")
class FirstSettleDateRequiredTest {

    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 15);
    private static final LocalDate MATURITY = SETTLE.plusYears(1);

    private static void assertMissingFirstSettleDate(final IncompleteBuilderException e) {
        assertTrue(e.getMessage().contains("first settle date"), e.getMessage());
    }

    @Test
    @DisplayName("A zero-coupon bond without a first settle date is refused")
    void zeroCouponBondRequiresIt() {
        assertMissingFirstSettleDate(assertThrows(IncompleteBuilderException.class,
            () -> new ZeroCouponBond.BuilderBase().setMaturityDate(MATURITY).setOfferingYield(0.04).build()));
    }

    @Test
    @DisplayName("An interest-at-maturity bond without a first settle date is refused")
    void interestAtMaturityBondRequiresIt() {
        assertMissingFirstSettleDate(assertThrows(IncompleteBuilderException.class,
            () -> InterestAtMaturityBond.newBuilder().setMaturityDate(MATURITY).setAnnualRate(0.04)
                .setOfferingYield(0.04).build()));
    }

    @Test
    @DisplayName("A yield term structure's fixed-coupon term needs the base date, its bond's first settle date")
    void fixedCouponTermRequiresTheBaseDate() {
        IncompleteBuilderException e = assertThrows(IncompleteBuilderException.class,
            () -> new YieldTermStructure.Builder().addFixedCouponTerm(MATURITY, 0.04, Quote.ofYield(0.04, SETTLE)));
        assertTrue(e.getMessage().contains("base date"), e.getMessage());

        YieldTermStructure structure = new YieldTermStructure.Builder().setBaseDate(SETTLE)
            .addFixedCouponTerm(MATURITY, 0.04, Quote.ofYield(0.04, SETTLE)).build();
        assertEquals(SETTLE, structure.getTerms().get(MATURITY).getInstrument().getFirstSettleDate());
    }
}
