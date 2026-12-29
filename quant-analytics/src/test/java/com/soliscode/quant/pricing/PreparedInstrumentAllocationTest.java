/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.lang.management.ManagementFactory;
import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.Scenario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/// No allocation on the primitive path (F-001 requirements R-38, design section 14): for a 30-year semiannual bullet
/// in the US Treasury market, prepared once under the default solver settings, 10,000 calls each of `priceFromYield`
/// and `yieldFromPrice`, after 10,000 to warm the path, allocate fewer than 1,024 bytes, measured by the thread's
/// allocation counter as `DoubleDateSeriesTest` measures it (#33). Skipped where the JVM does not measure a thread's
/// allocation.
@DisplayName("The primitive path's allocation")
class PreparedInstrumentAllocationTest {

    private static final int CALLS = 10_000;

    @Test
    @DisplayName("10,000 calls of priceFromYield and of yieldFromPrice allocate fewer than 1,024 bytes")
    void allocatesNothing() {
        final FixedCouponBond bond = treasury();
        assertAllocatesNothing(bond);
    }

    @Test
    @DisplayName("nor do they with a yield view, in a unit and with an accrued interest of its own")
    void allocatesNothingWithAView() {
        final FixedCouponBond bond = treasury();
        assertAllocatesNothing(CashflowInstrument.builder(bond.getCashflows(), bond.getMarket(), bond.getYieldBasis(),
                bond.getPriceConvention())
                .setYieldView((settle, scenario) -> YieldFlows.of(bond.getCashflows(), 1.0).withUnit(1.25)).build());
    }

    private static FixedCouponBond treasury() {
        return FixedCouponBond.builder()
                .setMarket(Markets.US_TREASURY_BOND_MARKET)
                .setFirstSettleDate(LocalDate.of(2025, 2, 15))
                .setMaturityDate(LocalDate.of(2055, 2, 15))
                .setAnnualRate(0.045)
                .build();
    }

    private static void assertAllocatesNothing(final Priceable bond) {
        final LocalDate trade = LocalDate.of(2025, 6, 2);
        final LocalDate settle = Quote.ofPrice(100.0, trade, bond.getMarket()).getSettleDate();
        final PreparedInstrument prepared = PricingEngine.of(PricingContext.builder(Scenario.empty()).build())
                .prepare(bond, trade, settle);
        final com.sun.management.ThreadMXBean threads =
                (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        assumeTrue(threads.isThreadAllocatedMemorySupported() && threads.isThreadAllocatedMemoryEnabled(),
                "the JVM measures each thread's allocation");
        double sum = calls(prepared);
        final long before = threads.getCurrentThreadAllocatedBytes();
        sum += calls(prepared);
        final long allocated = threads.getCurrentThreadAllocatedBytes() - before;
        // 20,000 calls. A boxed Double, a lambda or a derivative array for each would be hundreds of kilobytes; the
        // bound leaves room for the measurement itself.
        assertThat(allocated).isLessThan(1_024L);
        assertThat(sum).isPositive();
    }

    private static double calls(final PreparedInstrument prepared) {
        double sum = 0.0;
        for (int i = 0; i < CALLS; i++) {
            final double yield = 0.03 + 0.00001 * (i % 1000);
            final double price = prepared.priceFromYield(yield);
            sum += price + prepared.yieldFromPrice(price);
        }
        return sum;
    }
}
