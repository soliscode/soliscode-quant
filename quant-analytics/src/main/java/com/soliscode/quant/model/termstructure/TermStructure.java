/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.termstructure;

import java.time.LocalDate;

import com.soliscode.quant.time.series.DateSeries;

/**
 * Interface for term structure classes. A term structure represents the relationship between the interest rates or
 * yields of financial instruments and their respective maturities or time to expiration. It provides a graphical
 * representation or mathematical model of how interest rates vary across different time horizons.
 * <p>
 * The term structure will be a series of instruments, one at each date. The date will correspond to the expected
 * redemption date for the instrument. There will also be a quote for each instrument that is used to value the
 * instrument and calculate an associated rate.
 * <p>
 * The instruments in the term structure may not have the same characteristics (beyond redemption date). They may
 * have different structure, interest rates, or interest rate basis, I order to use the rates represented by the
 * term structure, they will need to be normalized.
 *
 * @param <T> The type of the term objects.
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface TermStructure<T extends Term> {

    /**
     * Get the base date for the term structure. This will normally be the date on which the quotes for the
     * instruments were obtained. It is possible for some less liquid markets that some or all the market quotes
     * will be for days prior to the base date.
     *
     * @return the base date for the term structure.
     */
    LocalDate getBaseDate();

    /**
     * Get the terms for the term structure.
     *
     * @return the terms for the term structure, in date order.
     */
    DateSeries<T> getTerms();

}
