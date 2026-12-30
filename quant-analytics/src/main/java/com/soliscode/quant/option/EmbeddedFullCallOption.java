/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

import java.time.LocalDate;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.common.core.builder.NestedAdder;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.model.Scenario;

/**
 * This class models a embedded call option that when exercised fully redeems the instrument. This is the most common
 * embedded option for bonds.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class EmbeddedFullCallOption extends EmbeddedCallOption {

    /**
     * The fields constructor for a {@code EmbeddedFullCallOption} object. This class provides a builder to use to
     * add instances to a bond that should be used in most cases instead of this constructor.
     * ```
     *      Bond bond = Bond.builder()
     *          ...
     *          .addFullCallOption()
     *              .setPrice(102.0)
     *              .setStartDate(LocalDate.of(2023.6.1))
     *              .setEndDate(LocalDate.of(2025,6,1))
     *          .done()
     * ```
     *
     * @param price          The price paid by the issuer to the holder of the instrument.
     * @param exerciseStyle  The exercise style to use when determining exercise and any resulting payments.
     * @param isDefeased     {@code true} the call is still exercisable, {@code false} if it has been defeased.
     * @throws IllegalArgumentException if {@code price} is negative or NaN.
     */
    public EmbeddedFullCallOption(final double price, final OptionStyle exerciseStyle, final boolean isDefeased) {
        super(price, exerciseStyle, isDefeased);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        return super.hashCode();
    }

    /**
     * The equality comparison for all instances of `EmbeddedFullCallOption` will be based on the 'exercise style',
     * 'is defeased', and 'price' fields.
     *
     * @return `true` if the arguments are equal to each other and `false` otherwise.
     */
    @Override
    public boolean equals(final Object obj) {
        if (!super.equals(obj)) {
            return false;
        }
        // A certain redemption (a pre-refunding, a mandatory tender) is a full call that is always exercised: it never
        // equals a call that is a choice, on both sides; each certain kind refines this to its own type.
        return obj instanceof EmbeddedFullCallOption other && isCertain() == other.isCertain();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected EmbeddedFullCallOption withExerciseStyle(final OptionStyle exerciseStyleArg) {
        return new EmbeddedFullCallOption(getPrice(), exerciseStyleArg, isDefeased());
    }

    /**
     * Gets a string representation of a {@code EmbeddedFullCallOption} object.
     * @return a string representation of the object.
     */
    @Override
    public String toString() {
        return EmbeddedFullCallOption.class.getSimpleName() + " [price=" + getPrice() + ", exercise="
                + getExerciseStyle() + ", isDefeased=" + isDefeased() + "]";
    }

    /**
     * {@inheritDoc}
     * Full call options are always full redemptions, so this method will return {@code true}.
     * @return {@code true} for all full call options.
     */
    @Override
    public boolean isFullRedemption() {
        return true;
    }

    /**
     * {@inheritDoc}
     * <p>
     * This method only needs the present value and remaining notional to determine if the options will be
     * exercised, so the {@code Scenario} argument will not be used. This is a full redemption option, so
     * the {@link PartialExercisePortion} part of the {@code ExerciseStrategy} will also not be used
     */
    @Override
    public boolean isExercised(final double presentValue, final ExerciseStrategy strategy,
            final double originalNotional, final double currentNotional, final Scenario scenario) {
        if (isDefeased()) {
            return false;
        } else if (strategy.isAlways()) {
            return true;
        } else if (strategy.isOptimal()) {
            double callPaymentAmount = getPrice() * currentNotional / originalNotional;
            return presentValue > callPaymentAmount;
        } else {
            return false;
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * The library's {@code EmbeddedFullCallOption} is exercised by the value only under an {@code OPTIMAL} policy;
     * under {@code NEVER} or {@code ALWAYS} its answer does not depend on the value. A subclass may override
     * {@link #isExercised}, so it keeps the conservative default unless it overrides this method too (F-007
     * requirements R-20, D-7). A certain subclass, such as a pre-refunding or a mandatory tender, is exercised on its
     * date, and the default says it does not depend on rates.
     */
    @Override
    public boolean isExerciseRateDependent(final ExerciseStrategy strategy) {
        final boolean dependent = super.isExerciseRateDependent(strategy);
        return getClass() == EmbeddedFullCallOption.class ? dependent && strategy.isOptimal() : dependent;
    }

    /**
     * {@inheritDoc}
     * <p>
     * This method only needs the remaining notional to determine the cashflow when the option is exercised,
     * so the {@code Scenario} argument will not be used. This is a full redemption option, so the
     * {@link PartialExercisePortion} part of the {@code ExerciseStrategy} will also not be used
     */
    @Override
    public Cashflow getCashflowOnExercise(final LocalDate exerciseDate, final ExerciseStrategy strategy,
            final double originalNotional, final double currentNotional, final Scenario scenario) {
        return new FullPrincipalPayment(exerciseDate, getPrice(), originalNotional);
    }

    /**
     * This builder is used by the instrument builder to add embedded full call options.
     *
     * @param <P> The instrument builder class.
     */
    public static class Builder<P extends OptionHostBuilder>
                extends EmbeddedCallOption.Builder<P, Builder<P>, EmbeddedFullCallOption> {

        /**
         * This constructor is used by the instrument builder class to provide n option builder.
         * @param adder The adder instance that will be used to add the option to the bond builder.
         */
        public Builder(final NestedAdder<P, EmbeddedFullCallOption> adder) {
            super(adder);
        }

        /**
         * This method will usually be called by the instrument builder to create the embedded
         * option to add when the {@code done} function is called on the instrument builder.
         * @return a new instance of {@code EmbeddedFullCallOption}
         */
        @Override
        public EmbeddedFullCallOption build() {
            P parent = getAdder().getParent();

            OptionStyle exerciseStyle = getExerciseStyle()
                    .orElseThrow(() -> new IncompleteBuilderException("Must have an option style"));

            double price = getPrice().orElseGet(() -> defaultNotional(parent));

            boolean isDefeased = getIsDefeased().orElse(false);

            EmbeddedFullCallOption newOption = new EmbeddedFullCallOption(price, exerciseStyle, isDefeased);
            return newOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Builder<P> self() {
            return this;
        }
    }

}
