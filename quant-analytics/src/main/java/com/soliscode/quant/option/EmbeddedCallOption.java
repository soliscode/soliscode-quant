/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

import java.util.Optional;

import com.soliscode.common.core.builder.NestedAdder;
import com.soliscode.common.core.util.Preconditions;

/**
 * This is a base class for all embedded call option classes. In addition to the standard options
 * fields, it adds the call price of the option.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public abstract class EmbeddedCallOption extends EmbeddedOption {

    private final double price;

    /**
     * Fields constructor for {@code EmbeddedCallOption} objects.
     *
     * @param priceArg       The price paid by the issuer to the holder of the instrument.
     * @param exerciseStyle  The exercise style to use when determining exercise and any resulting payments.
     * @param isDefeased     {@code true} if the call has been defeased and can no longer be exercised.
     * @throws IllegalArgumentException if {@code price} is negative or NaN.
     */
    protected EmbeddedCallOption(final double priceArg, final OptionStyle exerciseStyle, final boolean isDefeased) {
        super(exerciseStyle, isDefeased);
        this.price = Preconditions.notNegative(priceArg, "price");
    }

    /**
     * The hash code for all subclasses of `EmbeddedCallOption` will be based on the 'exercise style', 'is defeased',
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
     * The equality comparison for all subclasses of `EmbeddedCallOption` will be based on the 'exercise style',
     * 'is defeased', and 'price' fields.
     *
     * @return `true` if the arguments are equal to each other and `false` otherwise.
     */
    @Override
    public boolean equals(final Object obj) {
        if (!super.equals(obj)) {
            return false;
        }
        if (!(obj instanceof EmbeddedCallOption other)) {
            return false;
        }
        return Double.doubleToLongBits(price) == Double.doubleToLongBits(other.price);
    }

    /**
     * Used to get get the exercise price of the option. This is the price that it will be paid to the holder of the
     * security by the issuer when the options is exercised.
     *
     * @return The exercise price of the option.
     */
    public double getPrice() {
        return price;
    }

    /**
     * {@inheritDoc}
     * For call options, this will return {@code true}.
     */
    @Override
    public boolean isIssuerOption() {
        return true;
    }

    /**
     * {@inheritDoc}
     * For call options, this will return {@code false}.
     */
    @Override
    public boolean isHolderOption() {
        return false;
    }

    /**
     * This abstract builder class is used by subclasses of {@code EmbeddedCallOption} to help implement their builder
     * classes.
     *
     * @param <P> The type for the builder for the parent (bond) object that this will build a call option for.
     * @param <B> The type of the builder for the call option object.
     * @param <C> The type of the call option object.
     */
    protected abstract static class Builder<P extends OptionHostBuilder,
                                         B extends EmbeddedOption.Builder<P, B, C>,
                                         C extends EmbeddedCallOption>
            extends EmbeddedOption.Builder<P, B, C> {

        private Optional<Double> priceOption = Optional.empty();

        /**
         * This constructor for the call option builder. This constructor must be called in all subclasses.
         *
         * @param parent The nested added object that will add the {@code EmbeddedCallOption} object this builder
         * produces to the parent builder
         */
        protected Builder(final NestedAdder<P, C> parent) {
            super(parent);
        }

        /**
         * Sets the price for the option. This is the cost to the holder for exercising the option. If this not set, it
         * will be equal to the size of the bond's original notional. In order for the original notional to be used as
         * the default, it must be set into the parent builder before the options is added, as in the example below:
         * ```java
         *      Bond bond = Bond.builder()
         *          .setMaturityDate(LocalDate.of(2033,3,1))
         *          .setOriginalNotional(100.0)
         *          .addFullCallOption()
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
        public B setPrice(final double price) {
            Preconditions.notNegative(price, "price");
            this.priceOption = Optional.of(price);
            return self();
        }

        /**
         * Gets the price if it has been set into the builder.
         *
         * @return an {@link Optional} containing the price if it has been set into the builder,
         *         {@code Optional.empty()} if it has not.
         */
        public Optional<Double> getPrice() {
            return priceOption;
        }
    }
}
