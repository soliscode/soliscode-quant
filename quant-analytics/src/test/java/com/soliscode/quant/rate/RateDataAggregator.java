/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.params.aggregator.ArgumentsAccessor;
import org.junit.jupiter.params.aggregator.ArgumentsAggregationException;
import org.junit.jupiter.params.aggregator.ArgumentsAggregator;

import com.soliscode.quant.time.Frequency;

/**
 * Custom aggregator for rate data or use in unit tests.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class RateDataAggregator implements ArgumentsAggregator {

    /**
     * Creates {@link RateData} instance from the arguments for the test.
     *
     * @param accessor the non-custom argument accessor.
     * @param context the parameter context.
     */
    @Override
    public Object aggregateArguments(final ArgumentsAccessor accessor, final ParameterContext context)
            throws ArgumentsAggregationException {
        int i = 0;
        return new RateData(
                accessor.get(i++, Compounding.class),
                accessor.getDouble(i++),
                accessor.getDouble(i++),
                accessor.get(i++, Frequency.class),
                accessor.getDouble(i++),
                accessor.getDouble(i++),
                accessor.getDouble(i++),
                accessor.getDouble(i++),
                accessor.getDouble(i++),
                accessor.getDouble(i++)
        );
    }
}
