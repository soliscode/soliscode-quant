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

/**
 * With European options, the holder can only exercise the option at the expiration date specified in the contract.
 * In other words, European options can only be exercised on a single fixed date, which is typically the expiration
 * date. Every European option has a specific expiration date, which is the date when the option contract ends. On
 * this date, the option holder must decide whether to exercise the option or let it expire worthless.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class EuropeanOptionStyle extends AbstractOptionStyle {

    private final LocalDate expirationDate;

    /**
     * Creates an instance of `EuropeanOptionStyle`.
     * @param expirationDateArg The date that the option expires.
     * @param noticeDays The number of days of notice before exercising the option.
     */
    public EuropeanOptionStyle(final LocalDate expirationDateArg, final int noticeDays) {
        this(expirationDateArg, noticeDays, 0, false);
    }

    /**
     * Creates an instance of `EuropeanOptionStyle` with days of notice after trade.
     *
     * @param expirationDateArg The date that the option expires.
     * @param noticeDays The number of days of notice before exercising the option.
     * @param noticeAfterTradeDays The number of days after the trade date before notice can first be given.
     * @throws IllegalArgumentException if `noticeDays` or `noticeAfterTradeDays` is negative.
     */
    public EuropeanOptionStyle(final LocalDate expirationDateArg, final int noticeDays,
            final int noticeAfterTradeDays) {
        this(expirationDateArg, noticeDays, noticeAfterTradeDays, true);
    }

    /**
     * Creates an instance of `EuropeanOptionStyle`, saying whether the days of notice after trade are given (F-006
     * design 10.5).
     */
    private EuropeanOptionStyle(final LocalDate expirationDateArg, final int noticeDays,
            final int noticeAfterTradeDays, final boolean noticeAfterTradeDaysGiven) {
        super(noticeDays, noticeAfterTradeDays, noticeAfterTradeDaysGiven);
        Preconditions.notNull(expirationDateArg);
        this.expirationDate = expirationDateArg;
    }

    /**
     * Provides a hash code for this instance of EuropeanOptionStyle.
     * @return the hash code for the object.
     */
    @Override
    public int hashCode() {
        final int prime = 31;
        int result = super.hashCode();
        result = prime * result + Objects.hashCode(expirationDate);
        return result;
    }

    /**
     * Checks if the object is an instance of EuropeanOptionStyle that is equal to this one.
     * @param obj The object to compare
     * @return {@code true} if the object is an instance if {@code EuropeanOptionStyle} and has fields that are equal,
     * {@code false} if it is not.
     */
    @Override
    public boolean equals(final Object obj) {
        if (!super.equals(obj)) {
            return false;
        }
        if (!(obj instanceof EuropeanOptionStyle other)) {
            return false;
        }
        return Objects.equals(expirationDate, other.expirationDate);
    }

    /**
     * Gets a string representation of a {@code EuropeanOptionStyle} object.
     * @return a string representation of the object.
     */
    @Override
    public String toString() {
        return "EuropeanOptionStyle [expirationDate=" + expirationDate + ", noticeDays=" + getNoticeDays()
                + ", noticeAfterTradeDays=" + getNoticeAfterTradeDays()
                + (isNoticeAfterTradeDaysGiven() ? " (given)" : "") + "]";
    }

    /**
     * {@inheritDoc}
     * The days are given (F-006 design 10.5).
     */
    @Override
    public EuropeanOptionStyle withNoticeAfterTradeDays(final int noticeAfterTradeDays) {
        return noticeAfterTradeDays == getNoticeAfterTradeDays() && isNoticeAfterTradeDaysGiven() ? this
                : new EuropeanOptionStyle(expirationDate, getNoticeDays(), noticeAfterTradeDays, true);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EuropeanOptionStyle withMarketNoticeAfterTradeDays(final int noticeAfterTradeDays) {
        return noticeAfterTradeDays == getNoticeAfterTradeDays() && !isNoticeAfterTradeDaysGiven() ? this
                : new EuropeanOptionStyle(expirationDate, getNoticeDays(), noticeAfterTradeDays, false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public LocalDate getInitialExerciseDate() {
        return expirationDate;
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
     * For European options, the only exercise date will be the expiration date if the trade
     * date is not after the last notice date before expiration, otherwise there will be no
     * exercise dates.
     *
     * @return a list containing only the expiration date if the trade date is not after the last notice date, an
     *         empty list if it is.
     */
    @Override
    public List<LocalDate> getExerciseDates(final LocalDate tradeDate) {
        final LocalDate lastNoticeDate = getLastNoticeDate();
        if (!tradeDate.isAfter(lastNoticeDate)
                && tradeDate.isBefore(expirationDate)) {
            return Collections.singletonList(getInitialExerciseDate());
        } else {
            return Collections.emptyList();
        }
    }

    /**
     * {@inheritDoc}
     * For European options, the only exercise date will be the expiration date if the trade
     * date is not after the last notice date before expiration, otherwise there will be no
     * exercise dates.
     */
    @Override
    public List<EmbeddedOptionEval> getEvaluationsForModel(final EmbeddedOption option, final LocalDate tradeDate,
            final List<LocalDate> modelDates) {
        List<EmbeddedOptionEval> evaluations = getExerciseDates(tradeDate).stream()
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
            extends AbstractOptionStyle.Builder<P, Builder<P>, EuropeanOptionStyle> {

        private Optional<LocalDate> expirationDateOption;

        /**
         * This constructor is used by the instrument builder class to provide n option builder.
         * @param adder The adder instance that will be used to add the option to the bond builder.
         */
        public Builder(final NestedAdder<P, EuropeanOptionStyle> adder) {
            super(adder);
            expirationDateOption = Optional.empty();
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
        public EuropeanOptionStyle build() {
            LocalDate expirationDate = expirationDateOption.orElseThrow(() ->
                new IncompleteBuilderException("Must have an endDate")
            );

            BondMarket market = getAdder().getParent().getMarket().orElse(Markets.DEFAULT_BOND_MARKET);
            int noticeDays = getNoticeDays().orElseGet(market::getDefaultCallNoticeDays);

            return new EuropeanOptionStyle(expirationDate, noticeDays, getNoticeAfterTradeDays(),
                    isNoticeAfterTradeDaysGiven());
        }
    }
}
