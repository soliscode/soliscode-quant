/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

import java.time.LocalDate;
import java.util.Optional;

import com.soliscode.common.core.builder.NestedAdder;
import com.soliscode.common.core.builder.NestedBuilder;
import com.soliscode.quant.time.Dates;

/**
 * Implementation class for subclasses of the {@link OptionStyle} interface.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public abstract class AbstractOptionStyle implements OptionStyle {

    private final int noticeDays;
    private final int noticeAfterTradeDays;
    private final boolean noticeAfterTradeDaysGiven;

    /**
     * Fields constructor for subclasses of `AbstractOptionStyle`, with no days of notice after trade: none are given,
     * so the bond gives the style its market's (F-006 design 10.5).
     *
     * @param noticeDaysArg the number of days of notice required before the option can be exercised.
     */
    protected AbstractOptionStyle(final int noticeDaysArg) {
        this(noticeDaysArg, 0, false);
    }

    /**
     * Fields constructor for subclasses of `AbstractOptionStyle`, with days of notice after trade given: they are
     * the caller's setting, zero included, and the bond keeps them over its market's (F-006 design 10.5).
     *
     * @param noticeDaysArg           the number of days of notice required before the option can be exercised.
     * @param noticeAfterTradeDaysArg the number of days after the trade date before notice can first be given (F-006
     *                                requirements D-6).
     * @throws IllegalArgumentException if `noticeDaysArg` or `noticeAfterTradeDaysArg` is negative.
     */
    protected AbstractOptionStyle(final int noticeDaysArg, final int noticeAfterTradeDaysArg) {
        this(noticeDaysArg, noticeAfterTradeDaysArg, true);
    }

    /**
     * Fields constructor for subclasses of `AbstractOptionStyle`, saying whether the days of notice after trade are
     * given (F-006 design 10.5): given, they are the caller's setting, zero included, and the bond keeps them; not
     * given, the bond gives the style its market's days.
     *
     * @param noticeDaysArg                the number of days of notice required before the option can be exercised.
     * @param noticeAfterTradeDaysArg      the number of days after the trade date before notice can first be given
     *                                     (F-006 requirements D-6).
     * @param noticeAfterTradeDaysGivenArg whether the days of notice after trade are given.
     * @throws IllegalArgumentException if `noticeDaysArg` or `noticeAfterTradeDaysArg` is negative.
     */
    protected AbstractOptionStyle(final int noticeDaysArg, final int noticeAfterTradeDaysArg,
            final boolean noticeAfterTradeDaysGivenArg) {
        this.noticeDays = nonNegative(noticeDaysArg, "noticeDays");
        this.noticeAfterTradeDays = nonNegative(noticeAfterTradeDaysArg, "noticeAfterTradeDays");
        this.noticeAfterTradeDaysGiven = noticeAfterTradeDaysGivenArg;
    }

    /// Refuses a negative number of days, naming the argument.
    static int nonNegative(final int days, final String name) {
        if (days < 0) {
            throw new IllegalArgumentException(name + " must not be negative: " + days);
        }
        return days;
    }

    /**
     * Provides a hash code for this instance of AbstractOptionStyle.
     * @return the hash code for the object.
     */
    @Override
    public int hashCode() {
        return Integer.hashCode(noticeDays) + 31 * noticeAfterTradeDays
                + 961 * Boolean.hashCode(noticeAfterTradeDaysGiven);
    }

    /**
     * Checks if the object is an instance of AbstractOptionStyle that is equal to this one.
     * @param obj The object to compare
     * @return {@code true} if the object is an instance if {@code AbstractOptionStyle} and has fields that are equal,
     * {@code false} if it is not.
     */
    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof AbstractOptionStyle other)) {
            return false;
        }
        return noticeDays == other.noticeDays && noticeAfterTradeDays == other.noticeAfterTradeDays
                && noticeAfterTradeDaysGiven == other.noticeAfterTradeDaysGiven;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getNoticeDays() {
        return noticeDays;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getNoticeAfterTradeDays() {
        return noticeAfterTradeDays;
    }

    /**
     * {@inheritDoc}
     * It is held by the style: set by the constructors and the builders' setter that take days of notice after
     * trade, and by {@link #withNoticeAfterTradeDays}; unset where none are given and by
     * {@link #withMarketNoticeAfterTradeDays}.
     */
    @Override
    public boolean isNoticeAfterTradeDaysGiven() {
        return noticeAfterTradeDaysGiven;
    }

    /**
     * {@inheritDoc}
     * It is the later of the initial exercise date and the trade date plus the days of notice after trade plus the
     * notice days.
     */
    @Override
    public LocalDate getEarliestExerciseDate(final LocalDate tradeDate) {
        return Dates.max(getInitialExerciseDate(), tradeDate.plusDays((long) noticeAfterTradeDays + noticeDays));
    }

    /**
     * {@inheritDoc}
     * It is the expiration date less the notice days and the days of notice after trade.
     */
    @Override
    public LocalDate getLastNoticeDate() {
        return getExpirationDate().minusDays((long) noticeDays + noticeAfterTradeDays);
    }

    /**
     * Implementation class for builders for subclasses of the {@link OptionStyle} interface.
     *
     * @param <P> The class of the parent builder.
     * @param <B> The builder class.
     * @param <C> The class of the object being built.
     * @author evanbergstrom
     * @since 1.0.0
     */
    protected abstract static class Builder<P extends EmbeddedOption.Builder<?, ?, ?>,
                                            B extends Builder<P, B, C>,
                                            C extends OptionStyle>
            extends NestedBuilder<P, B, C> {

        private Optional<Integer> noticeDaysOption;
        private int noticeAfterTradeDays;
        private boolean noticeAfterTradeDaysGiven;

        /**
         * Constructor for subclasses of {@code OptionStyle.Builder}.
         *
         * @param adder The nested adder to use to ass instances of option style to the embedded bond.
         */
        protected Builder(final NestedAdder<P, C> adder) {
            super(adder);
            noticeDaysOption = Optional.empty();
        }

        /**
         * Set the number of notice days required before the option is exercised.
         *
         * @param noticeDays The number of days of notice before an option can be exercised.
         * @return An instance of the builder.
         */
        public final B setNoticeDays(final int noticeDays) {
            noticeDaysOption = Optional.of(noticeDays);
            return self();
        }

        /**
         * Sets the days of notice after trade: the number of days after the trade date before notice of exercise can
         * first be given (F-006 requirements D-6). It is zero unless set. Set, zero included, the days are given:
         * the bond keeps them over its market's (F-006 design 10.5).
         *
         * @param noticeAfterTradeDaysArg the days of notice after trade.
         * @return An instance of the builder.
         * @throws IllegalArgumentException if `noticeAfterTradeDaysArg` is negative.
         */
        public final B setNoticeAfterTradeDays(final int noticeAfterTradeDaysArg) {
            this.noticeAfterTradeDays = nonNegative(noticeAfterTradeDaysArg, "noticeAfterTradeDays");
            this.noticeAfterTradeDaysGiven = true;
            return self();
        }

        /**
         * Gets the days of notice after trade set into the builder, zero if none was set.
         *
         * @return the days of notice after trade.
         */
        protected int getNoticeAfterTradeDays() {
            return noticeAfterTradeDays;
        }

        /**
         * Whether the days of notice after trade were set into the builder (F-006 design 10.5).
         *
         * @return `true` if they were set, zero included; `false` if not.
         */
        protected boolean isNoticeAfterTradeDaysGiven() {
            return noticeAfterTradeDaysGiven;
        }

        /**
         * Gets the number of days of notice that was set into the builder, if any.
         *
         * @return an {@link Optional} containing the number of days of notice if it has been set into the builder,
         *         {@code Optional.empty()} if it has not.
         */
        protected Optional<Integer> getNoticeDays() {
            return noticeDaysOption;
        }
    }
}
