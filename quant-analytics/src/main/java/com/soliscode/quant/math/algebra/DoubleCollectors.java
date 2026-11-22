/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.math.algebra;

import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collector;

/**
 * Utility class for working with {@link Double} objects in a stream.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class DoubleCollectors {

    private static final Collector<Double, ?, Double> SUM = new Sum();

    private DoubleCollectors() {
    }

    /**
     * Creates an instance of `Sum` with a zero value.
     * @return An instance of the sum collector.
     */
    public static Collector<Double, ?, Double> sum() {
        return SUM;
    }

    /**
     * A {@link Collector} that computes the sum of a stream of {@code Double} objects. Its container is a one-element
     * {@code double[]} holding the running sum.
     */
    public static class Sum implements Collector<Double, double[], Double> {

        /**
         * Creates a new {@code Sum}.
         */
        public Sum() {
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Supplier<double[]> supplier() {
            return () -> new double[] {0.0};
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public BiConsumer<double[], Double> accumulator() {
            return (sum, value) -> sum[0] += value;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public BinaryOperator<double[]> combiner() {
            return (x, y) -> {
                x[0] += y[0];
                return x;
            };
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Function<double[], Double> finisher() {
            return sum -> sum[0];
        }

        /**
         * {@inheritDoc}
         *
         * <p>None: the container is not safe to accumulate into from several threads at once, so a parallel stream
         * gives each thread its own and combines them.
         */
        @Override
        public Set<Characteristics> characteristics() {
            return Set.of();
        }
    }
}
