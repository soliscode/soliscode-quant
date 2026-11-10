package com.soliscode.quant.market;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.ExercisePolicy;
import com.soliscode.quant.option.ExerciseStrategy;

/**
 * Allows the construction of a custom option convention. This calls allows the specification of the option
 * exercise strategy for each embedded option type, as well as allowing a default strategy to simplify
 * construction and handle unanticipated option type.
 * <p>
 * <b>Lookup by type</b> (F-006 design section 3.5). An option takes the strategy of the nearest type registered for
 * it in its class hierarchy: its own class if that is registered, else its superclass's, and so on up to
 * {@link EmbeddedOption}; the default strategy if none is registered. So a subclass of a registered type takes that
 * type's strategy. The {@link ExercisePolicy#ALWAYS} rule, that only the first option of a type is considered,
 * applies per type: the first in the list, among the options that are not certain redemptions, whose nearest
 * registered type (or, with none, whose class) is the option's. Certain redemptions
 * ({@link EmbeddedOption#isCertain()}) are included by the walk whatever this convention says.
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
        this.strategyByOption = Collections.unmodifiableMap(
                new HashMap<>(Objects.requireNonNull(strategyByOptionArg, "strategyByOption")));
        this.defaultStrategy = Objects.requireNonNull(defaultStrategyArg, "defaultStrategy");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final boolean includeOption(final EmbeddedOption option, final List<EmbeddedOption> allOptions) {
        ExercisePolicy policy = getStrategyForOption(option).getPolicy();
        return switch (policy) {
            case OPTIMAL -> true;
            case ALWAYS -> {
                final Class<?> type = typeKey(option);
                Optional<EmbeddedOption> firstOption = allOptions.stream()
                        .filter(opt -> !opt.isCertain() && typeKey(opt).equals(type)).findFirst();
                yield firstOption.isPresent() && firstOption.get().equals(option);
            }
            case NEVER -> false;
        };
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ExerciseStrategy getStrategyForOption(final EmbeddedOption option) {
        final Class<?> registered = registeredType(option);
        if (registered == null) {
            return defaultStrategy;
        }
        return Objects.requireNonNull(strategyByOption.get(registered));
    }

    /// The nearest type registered for an option in its class hierarchy, or `null` if none is.
    private @Nullable Class<?> registeredType(final EmbeddedOption option) {
        for (Class<?> type = option.getClass(); type != null; type = type.getSuperclass()) {
            if (strategyByOption.containsKey(type)) {
                return type;
            }
        }
        return null;
    }

    /// The type an option is counted under by the first-option rule: its nearest registered type, else its class.
    private Class<?> typeKey(final EmbeddedOption option) {
        final Class<?> registered = registeredType(option);
        return registered != null ? registered : option.getClass();
    }
}
