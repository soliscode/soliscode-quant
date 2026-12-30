/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.termstructure;

import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.instrument.Instrument;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.quote.Quote;

/**
 * Base class for terms in term structure classes. Terms are "point" on the term structure containing
 * an instrument and a quote that indicates the value of that instrument. Each term represents a rate
 * at the redemption date for the instrument. The rates for each instrument need to be calculated and
 * normalized in order to produce a rate curve.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class AbstractTerm implements Term {

    private final Instrument<BondMarket> instrument;
    private final Quote quote;

    /**
     * Fields constructor for a term class.
     *
     * @param instrumentArg The instrument for the term.
     * @param quoteArg   The quote for the instrument.
     * @throws NullPointerException if the {@code instrument} or {@code quote} arguments are null.
     */
    public AbstractTerm(final Instrument<BondMarket> instrumentArg, final Quote quoteArg) {
        Preconditions.notNull(instrumentArg, "instrument");
        Preconditions.notNull(quoteArg, "quote");
        this.instrument = instrumentArg;
        this.quote = quoteArg;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Instrument<BondMarket> getInstrument() {
        return instrument;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Quote getQuote() {
        return quote;
    }
}
