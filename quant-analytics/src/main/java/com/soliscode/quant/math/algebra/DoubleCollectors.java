package com.soliscode.quant.math.algebra;

import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collector;

import org.apache.commons.lang3.mutable.MutableDouble;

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
     * A {@link Collector} that computes the sum of a stream of {@code Double} objects.
     */
    public static class Sum implements Collector<Double, MutableDouble, Double> {

        /**
         * Creates a new {@code Sum}.
         */
        public Sum() {
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Supplier<MutableDouble> supplier() {
            return () -> new MutableDouble(0.0);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public BiConsumer<MutableDouble, Double> accumulator() {
            return MutableDouble::add;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public BinaryOperator<MutableDouble> combiner() {
            return (x, y) -> {
                x.add(y.getValue());
                return x;
            };
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Function<MutableDouble, Double> finisher() {
            return MutableDouble::getValue;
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
