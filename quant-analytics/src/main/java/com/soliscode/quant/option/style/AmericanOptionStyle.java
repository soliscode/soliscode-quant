package com.soliscode.quant.option.style;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.common.core.builder.NestedAdder;
import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedOptionEval;
import com.soliscode.quant.time.Dates;

/**
 * American options can be exercised at any time prior to expiration.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class AmericanOptionStyle extends AbstractOptionStyle {

    private final LocalDate initialExerciseDate;
    private final LocalDate expirationDate;

    /**
     * Field constructor for instances of {@code AmericanOptionStyle}.
     *
     * @param initialExerciseDateArg The first date the option can be exercised.
     * @param expirationDateArg The last date the option can be exercised.
     * @param noticeDays The number of days of notice required before exercise of the option.
     */
    public AmericanOptionStyle(final LocalDate initialExerciseDateArg, final LocalDate expirationDateArg,
            final int noticeDays) {
        this(initialExerciseDateArg, expirationDateArg, noticeDays, 0, false);
    }

    /**
     * Field constructor for instances of {@code AmericanOptionStyle} with days of notice after trade.
     *
     * @param initialExerciseDateArg The first date the option can be exercised.
     * @param expirationDateArg The last date the option can be exercised.
     * @param noticeDays The number of days of notice required before exercise of the option.
     * @param noticeAfterTradeDays The number of days after the trade date before notice can first be given.
     * @throws IllegalArgumentException if `noticeDays` or `noticeAfterTradeDays` is negative.
     */
    public AmericanOptionStyle(final LocalDate initialExerciseDateArg, final LocalDate expirationDateArg,
            final int noticeDays, final int noticeAfterTradeDays) {
        this(initialExerciseDateArg, expirationDateArg, noticeDays, noticeAfterTradeDays, true);
    }

    /**
     * Creates an instance of `AmericanOptionStyle`, saying whether the days of notice after trade are given (F-006
     * design 10.5).
     */
    private AmericanOptionStyle(final LocalDate initialExerciseDateArg, final LocalDate expirationDateArg,
            final int noticeDays, final int noticeAfterTradeDays, final boolean noticeAfterTradeDaysGiven) {
        super(noticeDays, noticeAfterTradeDays, noticeAfterTradeDaysGiven);
        Preconditions.notNull(initialExerciseDateArg, expirationDateArg);
        this.initialExerciseDate = initialExerciseDateArg;
        this.expirationDate = expirationDateArg;
    }

    /**
     * Provides a hash code for this instance of AmericanOptionStyle.
     * @return the hash code for the object.
     */
    @Override
    public int hashCode() {
        final int prime = 31;
        int result = super.hashCode();
        result = prime * result + Objects.hash(initialExerciseDate, expirationDate);
        return result;
    }

    /**
     * Checks if the object is an instance of AmericanOptionStyle that is equal to this one.
     * @param obj The object to compare
     * @return {@code true} if the object is an instance if {@code AmericanOptionStyle} and has fields that are equal,
     * {@code false} if it is not.
     */
    @Override
    public boolean equals(final Object obj) {
        if (!super.equals(obj)) {
            return false;
        }
        if (!(obj instanceof AmericanOptionStyle other)) {
            return false;
        }
        return Objects.equals(initialExerciseDate, other.initialExerciseDate)
                && Objects.equals(expirationDate, other.expirationDate);
    }

    /**
     * Gets a string representation of a {@code AmericanOptionStyle} object.
     * @return a string representation of the object.
     */
    @Override
    public String toString() {
        return "AmericanOptionStyle [initialExerciseDate=" + initialExerciseDate + ", expirationDate=" + expirationDate
                + ", noticeDays=" + getNoticeDays() + ", noticeAfterTradeDays=" + getNoticeAfterTradeDays()
                + (isNoticeAfterTradeDaysGiven() ? " (given)" : "") + "]";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public LocalDate getInitialExerciseDate() {
        return initialExerciseDate;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public LocalDate getExpirationDate() {
        return expirationDate;
    }

    /**
     * {@inheritDoc}
     * The days are given (F-006 design 10.5).
     */
    @Override
    public AmericanOptionStyle withNoticeAfterTradeDays(final int noticeAfterTradeDays) {
        return noticeAfterTradeDays == getNoticeAfterTradeDays() && isNoticeAfterTradeDaysGiven() ? this
                : new AmericanOptionStyle(initialExerciseDate, expirationDate, getNoticeDays(), noticeAfterTradeDays,
                        true);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AmericanOptionStyle withMarketNoticeAfterTradeDays(final int noticeAfterTradeDays) {
        return noticeAfterTradeDays == getNoticeAfterTradeDays() && !isNoticeAfterTradeDaysGiven() ? this
                : new AmericanOptionStyle(initialExerciseDate, expirationDate, getNoticeDays(), noticeAfterTradeDays,
                        false);
    }

    /**
     * Gets the dates the option can be exercised that should be considered when computing the present value of
     * the option.
     *
     * @param tradeDate   The trade date.
     * @return A list of exercise dates.
     */
    @Override
    public List<LocalDate> getExerciseDates(final LocalDate tradeDate) {
        final LocalDate earliestNoticeDate = getEarliestExerciseDate(tradeDate);
        if (earliestNoticeDate.isAfter(expirationDate)) {
            return Collections.emptyList();
        } else {
            final LocalDate firstExerciseDate = Dates.max(earliestNoticeDate, getInitialExerciseDate());
            return Collections.singletonList(firstExerciseDate);
        }
    }

    /**
     * Gets the earliest possible exercise date in the date range, if one exists. This will take into account the
     * notice period and the trade date when computing the earliest exercise date.
     *
     * @param tradeDate         the trade date.
     * @param rangeStartDate    the start of the date range to find the exercise date in.
     * @param rangeEndDate      the end of the date range to find the exercise date in.
     * @return an `Optional` with the earliest exercise date ids one exists in the range, `Optional.empty()`
     *         if it does not.
     */
    public Optional<LocalDate> getEarliestExerciseInRange(final LocalDate tradeDate, final LocalDate rangeStartDate,
            final LocalDate rangeEndDate) {
        final LocalDate earliestNoticeDate = getEarliestExerciseDate(tradeDate);
        final LocalDate firstExerciseDate = Dates.max(earliestNoticeDate, getInitialExerciseDate());

        if (!firstExerciseDate.isAfter(rangeStartDate)) {
            return Optional.of(rangeStartDate);
        } else if (firstExerciseDate.isBefore(rangeEndDate)) {
            return Optional.of(firstExerciseDate);
        } else {
            return Optional.empty();
        }
    }

    /**
     * {@inheritDoc}
     * Because American options can be exercised at any time until they expire, the list of evaluations will
     * include all the model dates from the earliest exercise date (including the notice period) to the expiration
     * date, both included, and the earliest exercise date itself, as {@link #getExerciseDates} has it: an option
     * whose earliest exercise date is its expiration date is evaluated on that date, and one whose earliest
     * exercise date is after it is not evaluated (F-007 requirements R-15, #24).
     */
    @Override
    public List<EmbeddedOptionEval> getEvaluationsForModel(final EmbeddedOption option, final LocalDate tradeDate,
            final List<LocalDate> modelDates) {

        if (!tradeDate.isBefore(expirationDate)) {
            return Collections.emptyList();
        }

        final LocalDate earliestExerciseDate = getEarliestExerciseDate(tradeDate);
        if (earliestExerciseDate.isAfter(expirationDate)) {
            return Collections.emptyList();
        }
        final List<EmbeddedOptionEval> evaluations = modelDates.stream()
            .filter(d -> !d.isBefore(earliestExerciseDate) && !d.isAfter(expirationDate))
            .map(d -> new EmbeddedOptionEval(d, option))
            .collect(Collectors.toList());

        if (!modelDates.contains(earliestExerciseDate)) {
            evaluations.add(new EmbeddedOptionEval(earliestExerciseDate, option));
        }

        Collections.sort(evaluations);
        return evaluations;
    }

    /**
     * This builder is used by the embedded option builder to set American options exercise style.
     *
     * @param <P> The embedded option builder class.
     */
    public static class Builder<P extends EmbeddedOption.Builder<?, ?, ?>>
            extends AbstractOptionStyle.Builder<P, Builder<P>, AmericanOptionStyle> {

        private Optional<LocalDate> initialExerciseDateOption;
        private Optional<LocalDate> expirationDateOption;

        /**
         * This constructor is used by the instrument builder class to provide n option builder.
         * @param adder The adder instance that will be used to add the option to the bond builder.
         */
        public Builder(final NestedAdder<P, AmericanOptionStyle> adder) {
            super(adder);
            initialExerciseDateOption = Optional.empty();
            expirationDateOption = Optional.empty();
        }

        /**
         * Sets the first date on which the option can be exercised.
         *
         * @param initialExerciseDate the initial exercise date to set
         * @return an instance of the builder.
         */
        public Builder<P> setInitialExerciseDate(final LocalDate initialExerciseDate) {
            this.initialExerciseDateOption = Optional.of(initialExerciseDate);
            return this;
        }

        /**
         * Sets the expiration date for the option.
         *
         * @param expirationDate the expiration date for the option.
         * @return an instance of the builder.
         */
        public Builder<P> setExpirationDate(final LocalDate expirationDate) {
            this.expirationDateOption = Optional.of(expirationDate);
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
        public AmericanOptionStyle build() {
            P parent = getAdder().getParent();
            BondMarket market = parent.getMarket().orElse(Markets.DEFAULT_BOND_MARKET);

            LocalDate initialExerciseDate = initialExerciseDateOption.orElseThrow(() ->
                new IncompleteBuilderException("Must have an initial exercise date")
            );

            LocalDate expirationDate = expirationDateOption.orElseGet(() -> parent.getMaturityDate().orElseThrow(() ->
                new IncompleteBuilderException("Must have an expiration date or a maturity date")
            ));

            int noticeDays = getNoticeDays().orElseGet(market::getDefaultCallNoticeDays);

            return new AmericanOptionStyle(initialExerciseDate, expirationDate, noticeDays, getNoticeAfterTradeDays(),
                    isNoticeAfterTradeDaysGiven());
        }
    }
}
