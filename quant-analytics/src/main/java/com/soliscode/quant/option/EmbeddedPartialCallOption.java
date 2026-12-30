/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

import java.time.LocalDate;
import java.util.Optional;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.common.core.builder.NestedAdder;
import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.model.Scenario;

/**
 * This class models a embedded partial call option that when exercise partially redeems the instrument.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class EmbeddedPartialCallOption extends EmbeddedCallOption {

    private final double notionalAmount;

    /**
     * The fields constructor for a {@code EmbeddedPartialCallOption} object. This class provides a builder to use to
     * add instances to a bond that should be used in most cases instead of this constructor.
     * ```java
     *      Bond bond = Bond.builder()
     *          ...
     *          .addPartialCallOption()
     *              .setPrice(102.0)
     *              .setStartDate(LocalDate.of(2023.6.1))
     *              .setEndDate(LocalDate.of(2025,6,1))
     *          `   .setNotionalAmount(20.0)
     *          .done()
     * ```
     * @param price          The price paid by the issuer to the holder of the instrument.
     * @param notionalAmountArg The notional amount of the bond that will be redeemed, as a size where the bond's
     *                          notional is negative.
     * @param exerciseStyle  The exercise style to use when determining exercise and any resulting payments.
     * @param isDefeased     {@code true} the call is still exercisable, {@code false} if it has been defeased.
     * @throws IllegalArgumentException if {@code price} or {@code notionalAmountArg} is negative or NaN.
     */
    public EmbeddedPartialCallOption(final double price, final double notionalAmountArg,
            final OptionStyle exerciseStyle,
            final boolean isDefeased) {

        super(price, exerciseStyle, isDefeased);
        this.notionalAmount = Preconditions.notNegative(notionalAmountArg, "notionalAmount");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (!super.equals(obj)) {
            return false;
        }
        if (!(obj instanceof EmbeddedPartialCallOption other)) {
            return false;
        }
        return Double.doubleToLongBits(notionalAmount) == Double.doubleToLongBits(other.notionalAmount);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int hashCode() {
        final int prime = 31;
        int result = super.hashCode();
        result = prime * result + Double.hashCode(notionalAmount);
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected EmbeddedPartialCallOption withExerciseStyle(final OptionStyle exerciseStyleArg) {
        return new EmbeddedPartialCallOption(getPrice(), notionalAmount, exerciseStyleArg, isDefeased());
    }

    /**
     * Gets a string representation of a {@code EmbeddedPartialCallOption} object.
     * @return a string representation of the object.
     */
    @Override
    public String toString() {
        return  EmbeddedPartialCallOption.class.getSimpleName() + " [price=" + getPrice() + ", notional="
                + notionalAmount + ", exercise=" + getExerciseStyle() + ", isDefeased=" + isDefeased() + "]";
    }

    @Override
    public final boolean isFullRedemption() {
        return false;
    }

    /**
     * Gets the notional amount of the bond that will be redeemed when the option is exercised.
     * @return the amount
     */
    public double getNotionalAmount() {
        return notionalAmount;
    }

    /**
     * {@inheritDoc}
     * <p>
     * This method only needs the present value and remaining notional to determine if the options will be
     * exercised, so the {@code Scenario} argument will not be used.
     */
    @Override
    public boolean isExercised(final double presentValue, final ExerciseStrategy strategy,
            final double originalNotional, final double currentNotional, final Scenario scenario) {

        if (isDefeased()) {
            return false;
        } else if (strategy.isOptimal()) {
            double callPaymentAmount = getPrice() * currentNotional / originalNotional;
            return presentValue > callPaymentAmount;
        } else {
            return strategy.isAlways();
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * The library's {@code EmbeddedPartialCallOption} is exercised by the value only under an {@code OPTIMAL} policy;
     * under {@code NEVER} or {@code ALWAYS} its answer does not depend on the value. A subclass may override
     * {@link #isExercised}, so it keeps the conservative default unless it overrides this method too (F-007
     * requirements R-20, D-7).
     */
    @Override
    public boolean isExerciseRateDependent(final ExerciseStrategy strategy) {
        final boolean dependent = super.isExerciseRateDependent(strategy);
        return getClass() == EmbeddedPartialCallOption.class ? dependent && strategy.isOptimal() : dependent;
    }

    /**
     * {@inheritDoc}
     * <p>
     * This method only needs the remaining notional to determine the cashflow when the option is exercised,
     * so the {@code Scenario} argument will not be used.
     */
    @Override
    public final Cashflow getCashflowOnExercise(final LocalDate exerciseDate, final ExerciseStrategy strategy,
            final double originalNotional, final double remainingNotional, final Scenario scenario) {

        double redeemedAmount = strategy.getPartialPortion().exerciseAmount(notionalAmount, remainingNotional);
        double callPaymentAmount = getPrice() * redeemedAmount / originalNotional;
        return new PartialPrincipalPayment(exerciseDate, callPaymentAmount, redeemedAmount);
    }



    /**
     * This builder is used by the instrument builder to add embedded partial call options.
     *
     * @param <P> The parent instrument builder class.
     */
    public static class Builder<P extends OptionHostBuilder>
            extends EmbeddedCallOption.Builder<P, Builder<P>, EmbeddedPartialCallOption> {

        private Optional<Double> amountOption = Optional.empty();

        /**
         * This constructor is used by the instrument builder class to provide an option builder.
         * @param adder The adder instance that will be used to add the option to the bond builder.
         */
        public Builder(final NestedAdder<P, EmbeddedPartialCallOption> adder) {
            super(adder);
        }

        /**
         * Sets the notional amount that will be redeemed when this option is exercised into the builder.
         * ```java
         *      Bond bond = Bond.builder()
         *          // ...
         *          .addOption()
         *              .setNotionalAmount(20.0)
         *              // ...
         *          .build();
         * ```
         * The default value of the notional amount is the size of the bond's original notional, or where that
         * is not set {@value EmbeddedOption.Builder#DEFAULT_ORIGINAL_NOTIONAL}.
         *
         * @param notionalAmount The notional amount to be redeemed.
         * @return An instance if the builder.
         * @throws IllegalArgumentException if {@code notionalAmount} is negative or NaN.
         */
        public final Builder<P> setNotionalAmount(final double notionalAmount) {
            Preconditions.notNegative(notionalAmount, "notionalAmount");
            amountOption = Optional.of(notionalAmount);
            return self();
        }

        /**
         * This method will usually be called by the instrument builder to create the embedded
         * option to add when the {@code done} function is called on the instrument builder.
         * @return a new instance of {@code EmbeddedPartialCallOption}
         */
        @Override
        public final EmbeddedPartialCallOption build() {
            P parent = getAdder().getParent();
            double price = getPrice().orElseGet(() -> defaultNotional(parent));
            double amount = amountOption.orElseGet(() -> defaultNotional(parent));

            OptionStyle exerciseStyle = getExerciseStyle()
                    .orElseThrow(() -> new IncompleteBuilderException("Must have an option style"));

            boolean isDefeased = getIsDefeased().orElse(false);

            EmbeddedPartialCallOption newOption = new EmbeddedPartialCallOption(price, amount,
                    exerciseStyle, isDefeased);
            return newOption;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final Builder<P> self() {
            return this;
        }
    }
}
