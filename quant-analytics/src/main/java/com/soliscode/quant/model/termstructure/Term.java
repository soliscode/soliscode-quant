/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.termstructure;

import com.soliscode.quant.instrument.Instrument;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.quote.Quote;

/**
 * interface for terms in term structure classes. Terms are "point" on the term structure containing
 * an instrument and a quote that indicates the value of that instrument. Each term represents a rate
 * at the redemption date for the instrument. The rates for each instrument need to be calculated and
 * normalized in order to produce a rate curve.
  *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface Term {

    /**
     * Gets the instrument for the term.
     *
     * @return the instrument for the term.
     */
    Instrument<BondMarket> getInstrument();

    /**
     * Gets the quote for the instrument.
     *
     * @return the quote for the instrument.
     */
    Quote getQuote();
}
