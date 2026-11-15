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

import static org.junit.jupiter.api.Assertions.assertEquals;

/// The offering price `InterestAtMaturityBond`'s builder gives the bond (#60): the price the caller set, else the
/// original notional, as the other bond builders do, and never the offering yield.
@DisplayName("InterestAtMaturityBond's builder takes the offering price it is given")
class InterestAtMaturityBondBuilderTest {

    private static final LocalDate ISSUE = LocalDate.of(2026, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2027, 1, 15);

    /// A 4% one-year note offered at a 4% yield, with nothing else set.
    private static InterestAtMaturityBond.BuilderBase note() {
        return InterestAtMaturityBond.newBuilder()
            .setFirstSettleDate(ISSUE)
            .setMaturityDate(MATURITY)
            .setAnnualRate(0.04)
            .setOfferingYield(0.04);
    }

    @Test
    @DisplayName("an offering price the caller set is the bond's")
    void setOfferingPrice() {
        InterestAtMaturityBond bond = note().setOfferingPrice(99.5).build();

        assertEquals(99.5, bond.getOfferingPrice());
        assertEquals(0.04, bond.getOfferingYield());
    }

    @Test
    @DisplayName("with no offering price set, the bond's is its original notional")
    void defaultOfferingPrice() {
        assertEquals(100.0, note().build().getOfferingPrice());
        assertEquals(1000.0, note().setOriginalNotional(1000.0).build().getOfferingPrice());
    }

    @Test
    @DisplayName("a builder made from a bond keeps the bond's offering price")
    void builderFromBond() {
        InterestAtMaturityBond bond = note().setOfferingPrice(99.5).build();

        assertEquals(99.5, InterestAtMaturityBond.newBuilder(bond).build().getOfferingPrice());
    }
}
