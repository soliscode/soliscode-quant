package com.soliscode.quant.market;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.ExercisePolicy;
import com.soliscode.quant.option.ExerciseStrategy;

/**
 * Allows the construction of a custom option convention. This calls allows the specification of the option
 * exercise strategy for each embedded option type, as well as allowing a default strategy to simplify
 * construction and handle unanticipated option type.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class CustomOptionConvention implements OptionConvention {

    private final ExerciseStrategy defaultStrategy;
    private final Map<Class<? extends EmbeddedOption>, ExerciseStrategy> strategyByOption;

    /**
     * Field constructor for {@code CustomOptionConvention} objects. Consider using the
     * {@link OptionConvention.Builder} class instead of calling this constructor.
     *
     * @param strategyByOptionArg a map of the option exercise strategies by option type.
     * @param defaultStrategyArg the default option strategy if none is in the map for an option type.
     */
    public CustomOptionConvention(final Map<Class<? extends EmbeddedOption>, ExerciseStrategy> strategyByOptionArg,
            final ExerciseStrategy defaultStrategyArg) {
        this.strategyByOption = strategyByOptionArg;
        this.defaultStrategy = defaultStrategyArg;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final boolean includeOption(final EmbeddedOption option, final List<EmbeddedOption> allOptions) {
        ExercisePolicy policy = getStrategyForOption(option).getPolicy();
        switch (policy) {
        case OPTIMAL:
            return true;
        case ALWAYS:
            Optional<EmbeddedOption> firstOption = allOptions.stream()
                    .filter((opt) -> option.getClass().isInstance(opt)).findFirst();
            boolean isFirstOption = firstOption.isPresent() && firstOption.get() == option;
            return isFirstOption;
        default:
            return false;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ExerciseStrategy getStrategyForOption(final EmbeddedOption option) {
        return strategyByOption.getOrDefault(option.getClass(), defaultStrategy);
    }
}
