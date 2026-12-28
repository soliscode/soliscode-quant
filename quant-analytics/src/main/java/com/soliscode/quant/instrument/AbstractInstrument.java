/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.util.Optional;

import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.time.calendar.Calendar;

/**
 * This is the implementation base class for instrument calculators. It provides the
 * implementation for the methods defined in the {@link Instrument} interface.
 *
 * @param <M> The type of market the instrument trades on.
 * @author evanbergstrom
 * @since 1.0.0
 */
public abstract class AbstractInstrument<M extends Market> implements Instrument<M> {

    private final M market;
    private final Calendar calendar;

    /**
     * Fields constructor for {@code AbstractInstrument} to be called by subclasses.
     *
     * @param marketArg             The market the instrument trades in.
     * @param calendarArg           The holiday calendar used to find business days.
     * @throws NullPointerException If the {@code market} or {@code calendar} arguments are {@code null}.
     */
    protected AbstractInstrument(final M marketArg, final Calendar calendarArg) {
        Preconditions.notNull(marketArg, "market");
        Preconditions.notNull(calendarArg, "calendar");
        this.market = marketArg;
        this.calendar = calendarArg;
    }

    /**
     * Copy constructor. All subclasses are immutable, so this constructor will be sued to create copies
     * of objects with certain fields overridden.
     * @param other An instance to copy.
     */
    protected AbstractInstrument(final AbstractInstrument<M> other) {
        this.market = other.market;
        this.calendar = other.calendar;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public M getMarket() {
        return market;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Calendar getCalendar() {
        return calendar;
    }

    /**
     * This is the base class for Builder classes for subclasses of {@code AbstractInstrument}. It handles
     * copy semantics and setter methods for the fields of {@code Instrument}.
     *
     * @param <B> The most derived builder class that instances will be created of.
     * @param <M> The type of market the instrument trades on.
     * @param <I> The instrument class that is created by this builder.
     * @see com.soliscode.common.core.builder.Builder
     */
    public abstract static class Builder<B extends Instrument.Builder<B, M, I>, M extends Market,
            I extends Instrument<M>> implements Instrument.Builder<B, M, I> {

        private Optional<M> marketOption;
        private Optional<Calendar> calendarOption;

        /**
         * Create a builder with no field values set. Some mandatory fields must be set in order
         * to successfully build a bond, depending on the type of bond builder.
         */
        protected Builder() {
            this.marketOption = Optional.empty();
            this.calendarOption = Optional.empty();
        }

        /**
         * Construct a builder from another builder. All the fields that were set on the first
         * builder will be set in the new builder.
         *
         * @param other A builder to copy the state of.
         * @throws NullPointerException if the {@code other} argument is null;
         */
        protected Builder(final Builder<B, M, I> other) {
            this.marketOption = other.marketOption;
            this.calendarOption = other.calendarOption;
        }

        /**
         *  Create a builder initialized with the field values of the bond passed as an argument. Since
         *  bond objects are immutable, there is no point in using a copy constructor. This should be used
         *  where a copy of a bond is needed with some modifications.
         *
         *  @param instrument The bond to copy the field values from.
         *  @throws NullPointerException if the {@code instrument} argument is null.
         */
        protected Builder(final Instrument<M> instrument) {
            this.marketOption = Optional.of(instrument.getMarket());
            this.calendarOption = Optional.of(instrument.getCalendar());
        }

        /**
         * Creates a builder and sets the default values from a specification.
         *
         * @param spec The specification that sets the default values.
         */
        protected Builder(final InstrumentSpec<B, M, I> spec) {
            this();
            spec.setDefaults(self());
        }

        /**
         * {@inheritDoc}
         * @throws NullPointerException if the {@code calendar} argument is null.
         */
        @Override
        public B setHolidayCalendar(final Calendar calendar) {
            this.calendarOption = Optional.of(calendar);
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<Calendar> getHolidayCalendar() {
            return calendarOption;
        }

        /**
         * {@inheritDoc}
         * @throws NullPointerException if the {@code market} argument is null.
         */
        @Override
        public B setMarket(final M market) {
            marketOption = Optional.of(market);
            setHolidayCalendar(market.getDefaultCalendar());
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<M> getMarket() {
            return marketOption;
        }
    }
}
