/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market.quote;

/**
 * Exception thrown when a calculation method is called for a quote type that it does not support. Since
 * {@link Quote} is sealed and the library's calculations handle each of its types, no library method throws it.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class QuoteTypeNotSupported extends RuntimeException {

    /**
     * Default constructor. This will have no message about the missing fields.
     */
    public QuoteTypeNotSupported() {
        super();
    }

    /**
     * Fields constructor. This will have a message about the missing fields.
     * @param message The message for the exception.
     */
    public QuoteTypeNotSupported(final String message) {
        super(message);
    }

    /**
     * Constructor on an unsupported quote.
     * @param quote The quote that is not supported.
     */
    public QuoteTypeNotSupported(final Quote quote) {
        super("Quote type not supported: " + quote.toString());
    }
}
