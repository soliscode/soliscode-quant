package com.soliscode.quant.model;

import com.soliscode.quant.market.Symbol;

/**
 * Exception thrown when a calculation needs a market factor that is missing from the scenario.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class MissingFactorException extends RuntimeException {

    /** The missing factor key. */
    private final Symbol<?> factorKey;

    /**
     * Constructor on the missing key.
     *
     * @param factorKey the missing factor key.
     */
    public MissingFactorException(final Symbol<?> factorKey) {
        super("Missing market factor [" + factorKey.getKey() + "] of type " + factorKey.getClass().getSimpleName());
        this.factorKey = factorKey;
    }

    /**
     * Constructor on the missing key and an additional message.
     *
     * @param factorKey the missing factor key.
     * @param message the additional message.
    */
    public MissingFactorException(final Symbol<?> factorKey, final String message) {
        super("Missing market factor [" + factorKey.getKey() + "] of type " + factorKey.getClass().getSimpleName()
             + ":" + message);
        this.factorKey = factorKey;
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
