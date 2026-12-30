/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

import java.util.List;

import com.soliscode.common.core.builder.NestedAdder;

/**
 * A mix-in lass to allow builder for bond classes to include support for embedded options.
 *
 * @param <B> The builder class for the {@code Bond} class, or for another instrument with embedded options.
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface WithOptionsBuilder<B extends OptionHostBuilder> {

    /**
     * Creates a nested builder for an {@code EmbeddedFullCallOption}.
     * @return an instance of {@link EmbeddedFullCallOption.Builder}.
     */
    default EmbeddedFullCallOption.Builder<B> addFullCallOption() {
        NestedAdder<B, EmbeddedFullCallOption> adder = new NestedAdder<>(self(), this::addOption);
        return new EmbeddedFullCallOption.Builder<>(adder);
    }

    /**
     * Creates a nested builder for an {@code EmbeddedPartialCallOption}.
     * @return an instance of {@link EmbeddedPartialCallOption.Builder}.
     */
    default EmbeddedPartialCallOption.Builder<B> addPartialCallOption() {
        NestedAdder<B, EmbeddedPartialCallOption> adder = new NestedAdder<>(self(), this::addOption);
        return new EmbeddedPartialCallOption.Builder<>(adder);
    }

    /**
     * Creates a nested builder for an {@code EmbeddedPutOption}.
     * @return an instance of {@link EmbeddedPutOption.Builder}.
     */
    default EmbeddedPutOption.Builder<B> addPutOption() {
        NestedAdder<B, EmbeddedPutOption> adder = new NestedAdder<>(self(), this::addOption);
        return new EmbeddedPutOption.Builder<>(adder);
    }

    /// Returns a builder of the issuer's right to meet scheduled repayments by delivering bonds.
    ///
    /// @return the option's builder.
    default EmbeddedDeliveryOption.Builder<B> addDeliveryOption() {
        return new EmbeddedDeliveryOption.Builder<>(new NestedAdder<>(self(), this::addOption));
    }

    /// Returns a builder of the issuer's right to redeem more than a sinking fund's scheduled payments.
    ///
    /// @return the option's builder.
    default EmbeddedSinkingOption.Builder<B> addSinkingOption() {
        return new EmbeddedSinkingOption.Builder<>(new NestedAdder<>(self(), this::addOption));
    }

    /**
     * Used by the bond builder to add the constructed option to the bond builder.
     * @param newOption The option to add.
     * @return An instance of the builder.
     */
    B addOption(EmbeddedOption newOption);

    /**
     * Gets the embedded options for the bond that have been set into the builder.
     *
     * @return the embedded options for the bond.
     */
    List<EmbeddedOption> getOptions();

    /**
     * Gets this builder instance by its concrete type.
     * @return An instance of this builder.
     */
    B self();
}
