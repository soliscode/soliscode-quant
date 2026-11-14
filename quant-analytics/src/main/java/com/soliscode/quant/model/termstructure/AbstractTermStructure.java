package com.soliscode.quant.model.termstructure;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.common.collection.series.ParallelArraySeries;
import com.soliscode.common.collection.series.Series;
import com.soliscode.common.core.util.Preconditions;

/**
 * A base class for classes that implement the {@link TermStructure} interface that assists in
 * implementation.
 *
 * @param <T> The type of the term for the term structure.
 * @author evanbergstrom
 * @since 1.0.0
 */
public class AbstractTermStructure<T extends Term> implements TermStructure<T> {

    private final LocalDate baseDate;
    private final Series<LocalDate, T> terms;

    /**
     * Fields constructor for subclasses of {@code AbstractTermStructure}.
     *
     * @param baseDateArg the base date for the term structure. The number of years to each term will be computed
     *                 from the base date.
     * @param termsArg the instruments in the term structure.
     * @throws NullPointerException if the {@code baseDateArg} or {@code termsArg} arguments are null.
     * @throws IllegalArgumentException if the terms are not in ascending date order (a descending view, or a
     *         series with a comparator other than the natural order).
     */
    protected AbstractTermStructure(final LocalDate baseDateArg, final Series<LocalDate, T> termsArg) {
        Preconditions.notNull(baseDateArg, termsArg);
        if (termsArg.comparator() != null && !Comparator.naturalOrder().equals(termsArg.comparator())) {
            throw new IllegalArgumentException("termsArg: the terms must be in ascending date order");
        }
        this.baseDate = baseDateArg;
        this.terms = termsArg;
    }

    /**
     * Gets the base date for the term structure.
     *
     * @return the base date.
     */
    @Override
    public LocalDate getBaseDate() {
        return baseDate;
    }

    /**
     * Gets the terms for the term structure.
     *
     * @return the terms for the term structure.
     */
    @Override
    public Series<LocalDate, T> getTerms() {
       return terms;
    }

    /**
     * A base class for builder of subclasses of {@code AbstractTermStructure}.
     *
     * @param <T> The type of term for the points in the term structure.
     * @param <B> The concrete builder class that is a subclass of this one.
     * @param <C> The concrete subclass of term structure to build.
     */
    public abstract static class Builder<T extends Term, B extends Builder<T, B, C>, C extends AbstractTermStructure<T>>
            implements com.soliscode.common.core.builder.Builder<B, C> {

        private Optional<LocalDate> baseDateOption;
        private final Series<LocalDate, T> terms;

        /**
         * Default constructor.
         */
        protected Builder() {
            this.baseDateOption = Optional.empty();
            this.terms = new ParallelArraySeries<>();
        }

        /**
         * Copy constructor.
         * @param other an instance of the builder.
         */
        protected Builder(final Builder<T, B, C> other) {
            this.baseDateOption = other.baseDateOption;
            this.terms = new ParallelArraySeries<>(other.terms);
        }

        /**
         * Sets the base date for the term structure.
         *
         * @param baseDate the base date for the term structure.
         * @return An instance of the builder.
         * @throws NullPointerException if {@code baseDate} is {@code null}
         */
        public B setBaseDate(final LocalDate baseDate) {
            this.baseDateOption = Optional.of(baseDate);
            return self();
        }

        /**
         * Gets the base date for the term structure that was set into the builder if one exists.  If it has not
         * been set it will return {@code Optional.empty()}.
         *
         * @return An {@code Optional} containing the base date if it has been set, {@code Optional.empty()} if
         *         it has not.
         */
        protected Optional<LocalDate> getBaseDate() {
            return baseDateOption;
        }

        /**
         * Adds a term to the term structure. The term will be inserted into the term structure in date order.
         *
         * @param  date the date for the term.
         * @param  term The term to add.
         * @return An instance of the builder.
         * @throws NullPointerException if the {@code date} or {@code term} parameters are null.
         * @throws IllegalArgumentException if a term was already added at {@code date}.
         */
        protected B addTerm(final LocalDate date, final T term) {
            Objects.requireNonNull(date);
            Objects.requireNonNull(term);
            if (terms.putIfAbsent(date, term) != null) {
                throw new IllegalArgumentException("date: a term was already added at " + date);
            }
            return self();
        }

        /**
         * Gets the terms for the term structure.
         *
         * @return a {@link Series} of the terms, by date, for the term structure.
         */
        protected Series<LocalDate, T> getTerms() {
            return terms;
        }
    }
}
