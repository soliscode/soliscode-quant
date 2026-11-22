/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.params.aggregator.ArgumentsAccessor;
import org.junit.jupiter.params.aggregator.ArgumentsAggregator;
import org.junit.jupiter.params.aggregator.DefaultArgumentsAccessor;
import org.junit.jupiter.params.provider.Arguments;

public final class TestDataUtils {

    private TestDataUtils() {
    }

    /**
     * Concise date builder for input tables.
     * @param year  the year to represent.
     * @param month  the month-of-year to represent, from 1 (January) to 12 (December)
     * @param dayOfMonth the day-of-month to represent, from 1 to 31.
     * @return a date instance.
     */
    public static LocalDate d(final int year, final int month, final int dayOfMonth) {
        return LocalDate.of(year, month, dayOfMonth);
    }

    /**
     * Construct a stream of arguments for a parameterized test that is the cartesian product of the elements of two
     * lists.
     *
     * @param <A>   type of the arguments from the first list.
     * @param <B>   type of the arguments from the second list.
     * @param list1 The first list of arguments.
     * @param list2 The second list of arguments.
     * @return A stream of arguments for the parameterized test.
     */
    public static <A, B> Stream<Arguments> productStream(final List<A> list1, final List<B> list2) {
        return list1.stream().flatMap(e1 -> list2.stream().map(e2 -> Arguments.of(e1, e2)));
    }

    /**
     * Construct a stream of arguments for a parameterized test that is the cartesian product of the elements of three
     * lists.
     *
     * @param <A>   type of the arguments from the first list.
     * @param <B>   type of the arguments from the second list.
     * @param <C>   type of the arguments from the third list.
     * @param list1 The first list of arguments.
     * @param list2 The second list of arguments.
     * @param list3 The third list of arguments.
     * @return A stream of arguments for the parameterized test.
     */
    public static <A, B, C> Stream<Arguments> productStream(final List<A> list1, final List<B> list2,
            final List<C> list3) {
        return list1.stream()
            .flatMap(e1 -> list2.stream()
                .flatMap(e2 -> list3.stream()
                    .map(e3 -> Arguments.of(e1, e2, e3))));
    }

    /**
     * Construct a stream of arguments for a parameterized test that is the cartesian product of the elements of three
     * lists.
     *
     * @param <A>   type of the arguments from the first list.
     * @param <B>   type of the arguments from the second list.
     * @param <C>   type of the arguments from the third list.
     * @param <D>   type of the arguments from the fourth list.
     * @param list1 The first list of arguments.
     * @param list2 The second list of arguments.
     * @param list3 The third list of arguments.
     * @param list4 The fourth list of arguments.
     * @return A stream of arguments for the parameterized test.
     */
    public static <A, B, C, D> Stream<Arguments> productStream(final List<A> list1, final List<B> list2,
            final List<C> list3, final List<D> list4) {
        return list1.stream()
            .flatMap(e1 -> list2.stream()
                .flatMap(e2 -> list3.stream()
                    .flatMap(e3 -> list4.stream()
                        .map(e4 -> Arguments.of(e1, e2, e3, e4)))));
    }

    private static class SimpleParameterContext implements ParameterContext {

        private Parameter parameter;

        SimpleParameterContext(final Parameter parameterArg) {
            this.parameter = parameterArg;
        }

        @Override
        public Parameter getParameter() {
            return parameter;
        }

        @Override
        public int getIndex() {
            return 0;
        }

        @Override
        public Optional<Object> getTarget() {
            return Optional.empty();
        }
    }

    @SuppressWarnings("unchecked")
    public static <T> List<T> getAggregatedArgs(final Class<T> type, final ArgumentsAggregator aggregator,
            final Stream<Arguments> arguments) {
        try {
            Method method = TestDataUtils.class.getMethod("getAggregatedArgs", Class.class,
                    ArgumentsAggregator.class, Stream.class);

            return arguments.map((args) -> {
                Parameter param = method.getParameters()[0];
                ParameterContext context = new SimpleParameterContext(param);
                ArgumentsAccessor accessor = DefaultArgumentsAccessor.create(1,
                        TestDataUtils.class.getClassLoader(), args.get());
                return (T) aggregator.aggregateArguments(accessor, context);
            }).collect(Collectors.toList());
        } catch (final NoSuchMethodException e) {
            throw new RuntimeException("internal error", e);
        } catch (final SecurityException e) {
            throw new RuntimeException("internal error", e);
        }
    }
}
