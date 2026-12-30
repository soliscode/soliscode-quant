/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.termstructure;

import com.soliscode.quant.instrument.Instrument;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.quote.Quote;

/**
 * Represents a term (instrument and quote) for a yield term structure.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class YieldTerm extends AbstractTerm {

    /**
     * Fields constructor for a {@code YieldTerm}.
     *
     * @param instrument the instrument for the term.
     * @param quote the quote for the instrument.
     */
    public YieldTerm(final Instrument<BondMarket> instrument, final Quote quote) {
        super(instrument, quote);
    }
}
