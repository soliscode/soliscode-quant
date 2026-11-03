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
     * @param factorKeyArg the missing factor key.
     */
    public MissingFactorException(final Symbol<?> factorKeyArg) {
        super("Missing market factor [" + factorKeyArg.getKey() + "] of type "
                + factorKeyArg.getClass().getSimpleName());
        this.factorKey = factorKeyArg;
    }

    /**
     * Constructor on the missing key and an additional message.
     *
     * @param factorKeyArg the missing factor key.
     * @param message the additional message.
    */
    public MissingFactorException(final Symbol<?> factorKeyArg, final String message) {
        super("Missing market factor [" + factorKeyArg.getKey() + "] of type " + factorKeyArg.getClass().getSimpleName()
             + ":" + message);
        this.factorKey = factorKeyArg;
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
