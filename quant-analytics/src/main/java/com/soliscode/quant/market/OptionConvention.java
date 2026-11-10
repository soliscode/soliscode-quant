package com.soliscode.quant.market;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedPartialCallOption;
import com.soliscode.quant.option.EmbeddedPutOption;
import com.soliscode.quant.option.ExerciseStrategy;

/**
 * Interface for classes that determine the market conventions and (i.e. exercise assumptions) for valuing embedded
 * options.
 * <p>
 * Predefined instances of this class for common and market-specific option conventions can be found in the class
 * {@link OptionConventions}.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface OptionConvention {

    /**
     * Determines if an option should be considered during valuation.
     *
     * @param option the embedded option to be considered.
     * @param allOptions the list of all the embedded options.
     * @return {@code true} if the option should be considered, or {@code false} if it should be ignored.
     */
    boolean includeOption(EmbeddedOption option, List<EmbeddedOption> allOptions);

    /**
     * Gets the exercise strategy that should be used when valuing the option based upon the market
     * convention. A convention built by {@link Builder} looks the strategy up by the nearest type registered for the
     * option in its class hierarchy ({@link CustomOptionConvention}).
     *
     * @param option the option to get the exercise strategy for.
     * @return the option exercise strategy.
     */
    ExerciseStrategy getStrategyForOption(EmbeddedOption option);

    /**
     * Gets all the options that should be considered based upon the market convention for a list of
     * embedded options: those it includes, and every certain redemption ({@link EmbeddedOption#isCertain()})
     * whatever it says, less those defeased.
     *
     * @param options the list of all embedded options for the instrument.
     * @return The options that should be considered.
     */
    default List<EmbeddedOption> includedOptions(final List<EmbeddedOption> options) {
        List<EmbeddedOption> remaining = options.stream()
                .filter(opt -> (opt.isCertain() || includeOption(opt, options)) && !opt.isDefeased())
                .collect(Collectors.toList());
        return remaining;
    }

    /**
     * Creates a new instance of the builder.
     * @return A new instance of the builder.
     */
    static Builder builder() {
        return new Builder();
    }

    /**
     * Creates a copy of a builder.
     * @param other the builder to copy.
     * @return A new instance of the builder.
     */
    static Builder builder(final Builder other) {
        return new Builder(other);
    }

    /**
     * Builder for {@code OptionConvention} objects. This builder should be used when an option convention
     * is required that is not already defined in the class {@link OptionConventions}.
     */
    class Builder implements com.soliscode.common.core.builder.Builder<Builder, OptionConvention> {

        private ExerciseStrategy defaultStrategy;
        private final Map<Class<? extends EmbeddedOption>, ExerciseStrategy> strategyByOption;

        /**
         * Default constructor for {@code OptionConvention.Builder}.
         */
        public Builder() {
            this.defaultStrategy = ExerciseStrategy.OPTIMAL;
            this.strategyByOption = new HashMap<>();
        }

        /**
         * Copy constructor for {@code OptionConvention.Builder}.
         *
         * @param other the builder to copy.
         */
        public Builder(final Builder other) {
            this.defaultStrategy = other.defaultStrategy;
            this.strategyByOption = new HashMap<>(other.strategyByOption);
        }

        /**
         * Sets the default option exercise strategy into the builder. This is the strategy that will be used when
         * evaluating an option that has no exercise strategy set explicitly.
         * <p>
         * The following code will create a strategy that will use a default exercise strategy for all
         * embedded options:
         * ```java
         *  OptionConvention convention = OptionConvention.Builder()
         *      .setDefaultStrategy(ExerciseStrategy.OPTIMAL)
         *      .build();
         * ```
         *
         * @param defaultStrategyArg the default strategy to use.
         * @return an instance of the builder.
         * @throws NullPointerException if the {@code defaultStrategyArg} argument is null.
         */
        public final Builder setDefaultStrategy(final ExerciseStrategy defaultStrategyArg) {
            Preconditions.notNull(defaultStrategyArg);
            this.defaultStrategy = defaultStrategyArg;
            return self();
        }

        /**
         * Sets the option exercise strategy for a specific option type. into the builder. Successive calls to this
         * method with the same option type will override the previously set value. A subclass of the type takes
         * this strategy too, unless a type nearer to it in its class hierarchy is set.
         * <p>
         * The following example will set an optimal call strategy for full call options and ignore all other options:
         * ```java
         *  OptionConvention convention = CustomOptionConvention.Builder()
         *      .setDefaultStrategy(ExerciseStrategy.NEVER)
         *      .setStrategy(EmbeddedFullCallOption.class, ExerciseStrategy.OPTIMAL)
         *      .build();
         * ```
         *
         * @param <T> the type of the embedded option.
         * @param optionType the {@link Class} object for the embedded option type.
         * @param strategy the option exercise strategy.
         * @return An instance of the builder.
         */
        public final <T extends EmbeddedOption> Builder setStrategy(final Class<T> optionType,
                final ExerciseStrategy strategy) {
            strategyByOption.put(Objects.requireNonNull(optionType, "optionType"),
                    Objects.requireNonNull(strategy, "strategy"));
            return self();
        }

        /**
         * Sets the option exercise strategy for full call options  into the builder. This is a convenience function
         * to set the strategy for options of type {@link EmbeddedFullCallOption}.
         * @param strategy the option exercise strategy.
         * @return An instance of the builder.
         */
        public final Builder setFullCallStrategy(final ExerciseStrategy strategy) {
            strategyByOption.put(EmbeddedFullCallOption.class, Objects.requireNonNull(strategy, "strategy"));
            return self();
        }

        /**
         * Sets the option exercise strategy for partial call options into the builder. This is a convenience function
         * to set the strategy for options of type {@link EmbeddedPartialCallOption}.
         * @param strategy the option exercise strategy.
         * @return An instance of the builder.
         */
        public final Builder setPartialCallStrategy(final ExerciseStrategy strategy) {
            strategyByOption.put(EmbeddedPartialCallOption.class, Objects.requireNonNull(strategy, "strategy"));
            return self();
        }

        /**
         * Sets the option exercise strategy for put options into the builder. This is a convenience function to set
         * the strategy for options of type {@link EmbeddedPutOption}.
         * @param strategy the option exercise strategy.
         * @return An instance of the builder.
         */
        public final Builder setPutStrategy(final ExerciseStrategy strategy) {
            strategyByOption.put(EmbeddedPutOption.class, Objects.requireNonNull(strategy, "strategy"));
            return self();
        }

        /**
         * Creates an instance of {@link CustomOptionConvention} based upon the values that have been set into the
         * builder.
         * @return An instance of {@code OptionConvention}.
         */
        @Override
        public final OptionConvention build() {
            return new CustomOptionConvention(strategyByOption, defaultStrategy);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Builder self() {
            return this;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Builder copy() {
            return new Builder(this);
        }
    }
 }
