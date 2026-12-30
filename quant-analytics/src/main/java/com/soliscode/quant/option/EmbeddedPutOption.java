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
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.model.Scenario;

/**
 * This class models a embedded put option that when exercised fully redeems the instrument.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class EmbeddedPutOption extends EmbeddedOption {

    private final double price;

    /**
     * The fields constructor for {@code EmbeddedPutOption} objects. This class provides a builder to use to
     * add instances to a bond that should be used in most cases instead of this constructor.
     * ```java
     *      Bond bond = Bond.builder()
     *          ...
     *          .addPutOption()
     *              .setPrice(102.0)
     *              .setAmericanOptionStyle()
     *                  .setInitialExerciseDate(LocalDate.of(2023.6.1))
     *                  .setExpirationDate(LocalDate.of(2025,6,1))
     *              .done()
     *          .done()
     * ```
     *
     * @param priceArg       The price paid by the issuer to the holder of the instrument.
     * @param exerciseStyle  The exercise style to use when determining exercise and any resulting payments.
     *                       exercised.
     * @param isDefeased     {@code true} the call is still exercisable, {@code false} if it has been defeased.
     * @throws IllegalArgumentException if {@code price} is negative or NaN.
     */
    public EmbeddedPutOption(final double priceArg, final OptionStyle exerciseStyle, final boolean isDefeased) {
        super(exerciseStyle, isDefeased);
        this.price = Preconditions.notNegative(priceArg, "price");
    }

    /**
     * The hash code for all instances of `EmbeddedPutOption` will be based on the 'exercise style', 'is defeased',
     * and 'price' fields.
     *
     * @return the hash code.
     */
    @Override
    public int hashCode() {
        final int prime = 31;
        int result = super.hashCode();
        result = prime * result + Double.hashCode(price);
        return result;
    }

    /**
     * The equality comparison for all instances of `EmbeddedPutOption` will be based on the 'exercise style',
     * 'is defeased', and 'price' fields.
     *
     * @return `true` if the arguments are equal to each other and `false` otherwise.
     */
    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (!super.equals(obj)) {
            return false;
        }
        if (!(obj instanceof EmbeddedPutOption other)) {
            return false;
        }
        return Double.doubleToLongBits(price) == Double.doubleToLongBits(other.price);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected EmbeddedPutOption withExerciseStyle(final OptionStyle exerciseStyleArg) {
        return new EmbeddedPutOption(price, exerciseStyleArg, isDefeased());
    }

    /**
     * Gets a string representation of a {@code EmbeddedFullCallOption} object.
     * @return a string representation of the object.
     */
    @Override
    public String toString() {
        return EmbeddedPutOption.class.getSimpleName() + " [price=" + getPrice() + ", exercise="
                + getExerciseStyle() + ", isDefeased=" + isDefeased() + "]";
    }

    /**
     * Returns the price paid by the issuer to the holder of the instrument when the option is exercised.
     *
     * @return The exercise price.
     */
    public double getPrice() {
        return price;
    }

    /**
     * {@inheritDoc}
     * Put options are always full redemptions, so this method will return {@code true}.
     * @return {@code true} for all put options.
     */
    @Override
    public final boolean isFullRedemption() {
        return true;
    }

    /**
     * {@inheritDoc}
     * For put options, this will return {@code false}.
     */
    @Override
    public final boolean isIssuerOption() {
        return false;
    }

    /**
     * {@inheritDoc}
     * For put options, this will return {@code true}.
     */
    @Override
    public final boolean isHolderOption() {
        return true;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final boolean isExercised(final double presentValue, final ExerciseStrategy strategy,
            final double originalNotional, final double currentNotional, final Scenario scenario) {
        if (isDefeased()) {
            return false;
        } else if (strategy.isOptimal()) {
            double paymentAmount = getPrice() * currentNotional / originalNotional;
            return presentValue < paymentAmount;
        } else {
            return strategy.isAlways();
        }
    }

    /**
     * {@inheritDoc}
     * <p>
     * A put is exercised by the value only under an {@code OPTIMAL} policy; under {@code NEVER} or {@code ALWAYS} its
     * answer does not depend on the value. Its {@link #isExercised} is final, so this holds for any subclass (F-007
     * requirements R-20).
     */
    @Override
    public boolean isExerciseRateDependent(final ExerciseStrategy strategy) {
        return super.isExerciseRateDependent(strategy) && strategy.isOptimal();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final Cashflow getCashflowOnExercise(final LocalDate exerciseDate, final ExerciseStrategy strategy,
            final double originalNotional, final double currentNotional, final Scenario scenario) {
        return new FullPrincipalPayment(exerciseDate, getPrice(), originalNotional);
    }

    /**
     * This builder is used by the instrument builder to add embedded put options.
     *
     * @param <P> The instrument builder class.
     */
    public static class Builder<P extends OptionHostBuilder>
            extends EmbeddedOption.Builder<P, Builder<P>, EmbeddedPutOption> {

        private Optional<Double> priceOption = Optional.empty();

        /**
         * This constructor is used by the instrument builder class to provide an option builder.
         * @param adder The adder instance that will be used to add the option to the bond builder.
         */
        public Builder(final NestedAdder<P, EmbeddedPutOption> adder) {
            super(adder);
        }

        /**
         * Sets the price for the option. This is the cost to the holder for when the option is exercised. If this not
         * set, it will be equal to the size of the bond's original notional. In order for the original notional to be
         * used as the default, it must be set into the parent builder before the options is added, as in the example
         * below:
         * ```java
         *      Bond bond = Bond.builder()
         *          .setMaturityDate(LocalDate.of(2033,3,1))
         *          .setOriginalNotional(100.0)
         *          .addPutOption()
         *              .setStartDate(LocalDate.of(2023,3,1))
         *              .done()
         *          .build();
         * ```
         * If the option price is not set and the original notional of the bond is not set, the option price will be
         * set to the default value of 100.0.
         *
         * @param price The exercise price of the call option.
         * @return The builder instance.
         * @throws IllegalArgumentException if {@code price} is negative or NaN.
         */
        public final Builder<P> setPrice(final double price) {
            Preconditions.notNegative(price, "price");
            priceOption = Optional.of(price);
            return self();
        }

        /**
         * This method will usually be called by the instrument builder to create the embedded
         * option to add when the {@code done} function is called on the instrument builder.
         * @return a new instance of {@code EmbeddedPutOption}
         */
        @Override
        public final EmbeddedPutOption build() {
            P parent = getAdder().getParent();
            double price = priceOption.orElseGet(() -> defaultNotional(parent));
            boolean isDefeased = getIsDefeased().orElse(false);

            OptionStyle exerciseStyle = getExerciseStyle()
                    .orElseThrow(() -> new IncompleteBuilderException("Must have an option style"));

            EmbeddedPutOption newOption = new EmbeddedPutOption(price, exerciseStyle, isDefeased);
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
