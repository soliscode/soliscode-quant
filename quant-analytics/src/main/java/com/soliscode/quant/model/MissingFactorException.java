/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model;

import java.time.LocalDate;
import java.util.NoSuchElementException;

/**
 * Exception thrown when a calculation needs a market factor that is missing from the scenario, by
 * {@link Scenario#requireFactor(Symbol)}. It is a {@link NoSuchElementException}, which that method threw before
 * T-0056, so a caller who catches that still catches it.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class MissingFactorException extends NoSuchElementException {

    /** The missing factor key. */
    private final Symbol<?> factorKey;

    /**
     * Constructor on the missing key.
     *
     * @param factorKeyArg the missing factor key.
     */
    public MissingFactorException(final Symbol<?> factorKeyArg) {
        super("Missing market factor [" + factorKeyArg.getKey() + "] of type "
                + factorKeyArg.getValueClass().getSimpleName());
        this.factorKey = factorKeyArg;
    }

    /**
     * Constructor on the missing key and an additional message.
     *
     * @param factorKeyArg the missing factor key.
     * @param message the additional message.
    */
    public MissingFactorException(final Symbol<?> factorKeyArg, final String message) {
        super("Missing market factor [" + factorKeyArg.getKey() + "] of type "
                + factorKeyArg.getValueClass().getSimpleName() + ": " + message);
        this.factorKey = factorKeyArg;
    }

    /**
     * Constructor on the key of a factor that has no value for a date, a rate that was not fixed for example.
     *
     * @param factorKeyArg the key of the factor.
     * @param date the date it has no value for.
     */
    public MissingFactorException(final Symbol<?> factorKeyArg, final LocalDate date) {
        this(factorKeyArg, "it has no value for " + date);
    }

    /**
     * Gets the factor key that is missing.
     *
     * @return the missing factor key.
     */
    public Symbol<?> getFactorKey() {
        return factorKey;
    }
}
