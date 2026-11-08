package com.soliscode.quant.option;

import java.util.List;
import java.util.Optional;

import com.soliscode.common.core.builder.NestedAdder;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.market.OptionConventions;

/**
 * A mix-in lass to allow builder for bond classes to include support for embedded options.
 *
 * @param <B> The builder class for the {@code Bond} class.
 * @param <I> The bond class.
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface WithOptionsBuilder<B extends Bond.Builder<B, I>, I extends Bond> {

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
     * Sets the convention used to determine how to handle embedded options during calculation. Some possible
     * values for the option convention can be found in
     * {@link OptionConventions OptionConventions}
     *
     * @param convention The convention used to determine how to handle embedded options during calculation.
     * @return An instance of the builder.
     */
    B setOptionConvention(OptionConvention convention);

    /**
     * Gets the option convention used to determine how to handle embedded option during calculations if it has
     * been set into the builder.
     *
     * @return an {@code Optional} containing the option convention if it has been set into the builder
     *         and {@code Optional.empty()} if it has not.
     */
    Optional<OptionConvention> getOptionConvention();

    /**
     * Gets this builder instance by its concrete type.
     * @return An instance of this builder.
     */
    B self();
}
