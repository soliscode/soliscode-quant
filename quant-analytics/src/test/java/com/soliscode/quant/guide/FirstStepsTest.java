/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.guide;

import java.time.LocalDate;
import java.util.Locale;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.Scenario;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// The code of the user guide's tutorial, `docs/user-guide/getting-started/first-steps.md`, step by step: each
/// statement is the page's, and each assertion checks the line the page says you see. The figures are 31 CFR Part
/// 356, Appendix B, Section II, Example A: an 8 3/4% Treasury bond issued 15 May 1990, due 15 May 2020, at a yield
/// of 8.84%, has a price of 99.057893 per 100 (`TreasuryAppendixBTest` holds the same example to more places).
/// Comparing the printed lines holds the price to half a unit in its sixth place, as Appendix B rounds it, and the
/// yield to half a unit in the fourth place of its percent; the format is `Locale.ROOT`'s, whatever the machine's.
@DisplayName("The user guide's first steps")
class FirstStepsTest {

    @Test
    @DisplayName("prices the Appendix B bond from its yield, and solves the yield back from that price")
    void priceAndYield() {
        // Step 1: the bond.
        final FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(Markets.US_TREASURY_BOND_MARKET)
            .setFirstSettleDate(LocalDate.of(1990, 5, 15))
            .setMaturityDate(LocalDate.of(2020, 5, 15))
            .setAnnualRate(0.0875)
            .build();
        final String step1 = String.format(Locale.ROOT, "%s to %s", bond.getFirstSettleDate(), bond.getMaturityDate());
        assertEquals("1990-05-15 to 2020-05-15", step1);

        // Step 2: the price from a yield of 8.84%, traded on 14 May 1990, settling a business day later.
        final Quote yieldQuote = Quote.ofYield(0.0884, LocalDate.of(1990, 5, 14), Markets.US_TREASURY_BOND_MARKET);
        final double price = bond.priceFromQuote(yieldQuote, Scenario.empty());
        final String step2 = String.format(Locale.ROOT, "settles %s, price %.6f", yieldQuote.getSettleDate(), price);
        assertEquals("settles 1990-05-15, price 99.057893", step2);

        // Step 3: the yield back from that price.
        final Quote priceQuote = Quote.ofPrice(99.057893, LocalDate.of(1990, 5, 14),
            Markets.US_TREASURY_BOND_MARKET);
        final double yield = bond.yieldFromQuote(priceQuote, Scenario.empty());
        final String step3 = String.format(Locale.ROOT, "yield %.4f%%", yield * 100);
        assertEquals("yield 8.8400%", step3);
    }
}
