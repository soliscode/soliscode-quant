/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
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
