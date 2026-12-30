/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.common.core.builder.NestedAdder;
import com.soliscode.common.core.util.Preconditions;

/**
 * Bermudan options allow the holder to exercise the option at specific predefined dates before the option's
 * expiration, similar to American-style options. However, they cannot be exercised at any time, like American
 * options. Instead, they can only be exercised on certain predetermined dates, which are typically specified in the
 * option contract.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class BermudanOptionStyle extends AbstractOptionStyle {

    private final List<LocalDate> exerciseDates;

    /**
     * Creates an instance of `BermudanOptionStyle`.
     *
     * @param exerciseDatesArg  The dates the option can be exercised.
     * @param noticeDays The number of days of notice that must be given before option exercise.
     */
    public BermudanOptionStyle(final List<LocalDate> exerciseDatesArg, final int noticeDays) {
        this(exerciseDatesArg, noticeDays, 0, false);
    }

    /**
     * Creates an instance of `BermudanOptionStyle` with days of notice after trade.
     *
     * @param exerciseDatesArg  The dates the option can be exercised.
     * @param noticeDays The number of days of notice that must be given before option exercise.
     * @param noticeAfterTradeDays The number of days after the trade date before notice can first be given.
     * @throws IllegalArgumentException if `noticeDays` or `noticeAfterTradeDays` is negative.
     */
    public BermudanOptionStyle(final List<LocalDate> exerciseDatesArg, final int noticeDays,
            final int noticeAfterTradeDays) {
        this(exerciseDatesArg, noticeDays, noticeAfterTradeDays, true);
    }

    /**
     * Creates an instance of `BermudanOptionStyle`, saying whether the days of notice after trade are given (F-006
     * design 10.5).
     */
    private BermudanOptionStyle(final List<LocalDate> exerciseDatesArg, final int noticeDays,
            final int noticeAfterTradeDays, final boolean noticeAfterTradeDaysGiven) {
        super(noticeDays, noticeAfterTradeDays, noticeAfterTradeDaysGiven);
        Preconditions.notEmpty(exerciseDatesArg, "exerciseDates");
        this.exerciseDates = List.copyOf(exerciseDatesArg);
    }

    /// Returns a style as one of dates in strictly increasing order, for an option tied to the dates of a schedule.
    static BermudanOptionStyle ordered(final OptionStyle style) {
        if (!(Objects.requireNonNull(style, "exerciseStyle") instanceof BermudanOptionStyle bermudan)) {
            throw new IllegalArgumentException("exerciseStyle: the option is tied to given dates, so it needs a "
                    + "BermudanOptionStyle, not " + style);
        }
        final List<LocalDate> dates = bermudan.exerciseDates;
        for (int i = 1; i < dates.size(); i++) {
            if (!dates.get(i - 1).isBefore(dates.get(i))) {
                throw new IllegalArgumentException("dates: they must be in strictly increasing order: "
                        + dates.get(i - 1) + " then " + dates.get(i));
            }
        }
        return bermudan;
    }

    /// Returns every date on which the option can be exercised, those past among them.
    ///
    /// @return the dates, unmodifiable.
    public List<LocalDate> getExerciseDates() {
        return exerciseDates;
    }

    /**
     * Provides a hash code for this instance of BermudanOptionStyle.
     * @return the hash code for the object.
     */
    @Override
    public int hashCode() {
        final int prime = 31;
        int result = super.hashCode();
        result = prime * result + Objects.hashCode(exerciseDates);
        return result;
    }

    /**
     * Checks if the object is an instance of BermudanOptionStyle that is equal to this one.
     * @param obj The object to compare
     * @return {@code true} if the object is an instance if {@code BermudanOptionStyle} and has fields that are equal,
     * {@code false} if it is not.
     */
    @Override
    public boolean equals(final Object obj) {
        if (!super.equals(obj)) {
            return false;
        }
        if (!(obj instanceof BermudanOptionStyle other)) {
            return false;
        }
        return Objects.equals(exerciseDates, other.exerciseDates);
    }

    /**
     * Gets a string representation of a {@code EuropeanOptionStyle} object.
     * @return a string representation of the object.
     */
    @Override
    public String toString() {
        return "BermudanOptionStyle [exerciseDates=" + exerciseDates + ", noticeDays=" + getNoticeDays()
                + ", noticeAfterTradeDays=" + getNoticeAfterTradeDays()
                + (isNoticeAfterTradeDaysGiven() ? " (given)" : "") + "]";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public LocalDate getInitialExerciseDate() {
        return exerciseDates.get(0);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public LocalDate getExpirationDate() {
        return exerciseDates.get(exerciseDates.size() - 1);
    }

    /**
     * {@inheritDoc}
     * The days are given (F-006 design 10.5).
     */
    @Override
    public BermudanOptionStyle withNoticeAfterTradeDays(final int noticeAfterTradeDays) {
        return noticeAfterTradeDays == getNoticeAfterTradeDays() && isNoticeAfterTradeDaysGiven() ? this
                : new BermudanOptionStyle(exerciseDates, getNoticeDays(), noticeAfterTradeDays, true);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public BermudanOptionStyle withMarketNoticeAfterTradeDays(final int noticeAfterTradeDays) {
        return noticeAfterTradeDays == getNoticeAfterTradeDays() && !isNoticeAfterTradeDaysGiven() ? this
                : new BermudanOptionStyle(exerciseDates, getNoticeDays(), noticeAfterTradeDays, false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<LocalDate> getExerciseDates(final LocalDate tradeDate) {
        final LocalDate earliestExerciseDate = getEarliestExerciseDate(tradeDate);
        final List<LocalDate> remainingExerciseDates = exerciseDates.stream()
            .filter(exerciseDate -> !exerciseDate.isBefore(earliestExerciseDate) && !tradeDate.isEqual(exerciseDate))
            .collect(Collectors.toList());
        return remainingExerciseDates;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<EmbeddedOptionEval> getEvaluationsForModel(final EmbeddedOption option, final LocalDate tradeDate,
            final List<LocalDate> modelDates) {
        final List<LocalDate> remainingExerciseDates = getExerciseDates(tradeDate);
        final List<EmbeddedOptionEval> evaluations = remainingExerciseDates.stream()
                .map(d -> new EmbeddedOptionEval(d, option))
                .collect(Collectors.toList());
        return evaluations;
    }

    /**
     * This builder is used by the embedded option builder to set European options exercise style.
     *
     * @param <P> The embedded option builder class.
     */
    public static class Builder<P extends EmbeddedOption.Builder<?, ?, ?>>
            extends AbstractOptionStyle.Builder<P, Builder<P>, BermudanOptionStyle> {

        private final List<LocalDate> exerciseDates;

        /**
         * This constructor is used by the instrument builder class to provide n option builder.
         * @param adder The adder instance that will be used to add the option to the bond builder.
         */
        public Builder(final NestedAdder<P, BermudanOptionStyle> adder) {
            super(adder);
            this.exerciseDates = new ArrayList<>();
        }

        /**
         * Adds a date that the option can be exercised to the builder.
         *
         * @param exerciseDate A date that the option can be exercised.
         * @return an instance of the builder.
         */
        public Builder<P> addExerciseDate(final LocalDate exerciseDate) {
            exerciseDates.add(exerciseDate);
            return this;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Builder<P> self() {
            return this;
        }

        /**
         * This method will usually be called by the embedded option builder to create the option
         * style to add when the {@code done} function is called on the option builder.
         * @return a new instance of {@code AmericanOptionStyle}
         */
        @Override
        public BermudanOptionStyle build() {
            if (exerciseDates.isEmpty()) {
                throw new IncompleteBuilderException("Must have at least one exercise date.");
            }

            int noticeDays = getNoticeDays().orElseGet(getAdder().getParent()::getDefaultCallNoticeDays);

            return new BermudanOptionStyle(List.copyOf(exerciseDates), noticeDays, getNoticeAfterTradeDays(),
                    isNoticeAfterTradeDaysGiven());
        }
    }

}
