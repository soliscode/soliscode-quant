/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.math.algebra;

import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collector;

import org.hipparchus.analysis.differentiation.DerivativeStructure;

/**
 * Utility class for working with {@link DerivativeStructure} objects in a stream.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class DerivativeStructureCollectors {

    private DerivativeStructureCollectors() {
    }

    /**
     * Creates an instance of `Sum` with a zero value.
     * @param zero the zero value to initialize the sum with.
     * @return An instance of the sum collector.
     */
    public static Collector<DerivativeStructure, ?, DerivativeStructure> sum(final DerivativeStructure zero) {
        return new Sum(zero);
    }

    /**
     * A {@link Collector} that computes the sum of a stream of `DerivativeStructure` objects.
     */
    public static final class Sum
            implements Collector<DerivativeStructure, AtomicReference<DerivativeStructure>, DerivativeStructure> {

        private final DerivativeStructure zero;

        /**
         * Create an instance of `Sum` with an initial value of zero. The zero value must be passed in so that the
         * resulting sum has the desired structure.
         * @param zeroArg  the initial zero value.
         */
        public Sum(final DerivativeStructure zeroArg) {
            this.zero = zeroArg;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Supplier<AtomicReference<DerivativeStructure>> supplier() {
            return () -> new AtomicReference<>(zero);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public BiConsumer<AtomicReference<DerivativeStructure>, DerivativeStructure> accumulator() {
            return (t, u) -> t.accumulateAndGet(u, DerivativeStructure::add);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public BinaryOperator<AtomicReference<DerivativeStructure>> combiner() {
            return (x, y) -> {
                x.accumulateAndGet(y.get(), DerivativeStructure::add);
                return x;
            };
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Function<AtomicReference<DerivativeStructure>, DerivativeStructure> finisher() {
            return AtomicReference::get;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Set<Characteristics> characteristics() {
            return Set.of(Characteristics.CONCURRENT);
        }
    }
}
