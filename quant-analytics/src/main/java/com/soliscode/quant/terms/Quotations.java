/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.util.Objects;
import java.util.Optional;

import com.soliscode.quant.pricing.YieldView;

/// The library's quotations.
public final class Quotations {

    /// A price for the bond's cash flows themselves, on its original notional.
    public static final Quotation NOMINAL = new Nominal();

    private Quotations() {
    }

    private record Nominal() implements Quotation {

        @Override
        public Optional<YieldView> view(final BondTerms terms, final LegCashflows cashflows) {
            Objects.requireNonNull(terms, "terms");
            Objects.requireNonNull(cashflows, "cashflows");
            return Optional.empty();
        }
    }
}
