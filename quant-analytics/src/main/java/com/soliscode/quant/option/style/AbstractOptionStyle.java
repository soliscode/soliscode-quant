package com.soliscode.quant.option.style;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.quant.core.builder.NestedAdder;
import com.soliscode.quant.core.builder.NestedBuilder;
import com.soliscode.quant.core.util.Preconditions;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.time.Dates;

/**
 * Implementation class for subclasses of the {@link OptionStyle} interface.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public abstract class AbstractOptionStyle implements OptionStyle {

    private final int noticeDays;

    /**
     * Fields constructor for subclasses of `AbstractOptionStyle`.
     *
     * @param noticeDaysArg the number of days of notice required before the option can be exercised.
     */
    protected AbstractOptionStyle(final int noticeDaysArg) {
        Preconditions.notNegative(noticeDaysArg);
        this.noticeDays = noticeDaysArg;
    }

    /**
     * Provides a hash code for this instance of AbstractOptionStyle.
     * @return the hash code for the object.
     */
    @Override
    public int hashCode() {
        return Objects.hash(noticeDays);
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
        return noticeDays == other.noticeDays;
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
    public LocalDate getEarliestExerciseDate(final LocalDate tradeDate) {
        return Dates.max(getInitialExerciseDate(), tradeDate.plusDays(noticeDays));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public LocalDate getLastNoticeDate() {
        return getExpirationDate().minusDays(noticeDays);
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
