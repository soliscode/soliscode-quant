package com.soliscode.quant.option;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.aggregator.ArgumentsAccessor;
import org.junit.jupiter.params.aggregator.ArgumentsAggregator;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.TestDataUtils;
import com.soliscode.quant.option.style.AmericanOptionStyle;
import com.soliscode.quant.option.style.EuropeanOptionStyle;
import com.soliscode.quant.option.style.OptionStyle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

@DisplayName("Tests for EmbeddedOptionEval")
public class EmbeddedOptionEvalTest {

    private static Stream<Arguments> getArgsProvider()  {
        OptionStyle american1 = new AmericanOptionStyle(LocalDate.of(2020, 5, 17), LocalDate.of(2025, 5, 17), 0);
        OptionStyle european1 = new EuropeanOptionStyle(LocalDate.of(2025, 5, 17), 0);

        return Stream.of(
            Arguments.of(LocalDate.of(2020, 5, 17),
                    new EmbeddedFullCallOption(100.0, american1, false)),
            Arguments.of(LocalDate.of(2021, 5, 17),
                    new EmbeddedPutOption(100.0, american1, false)),
            Arguments.of(LocalDate.of(2020, 5, 17),
                    new EmbeddedFullCallOption(100.0, european1, false)),
            Arguments.of(LocalDate.of(2021, 5, 17),
                    new EmbeddedPutOption(100.0, european1, false))
        );
    }

    public static class EvalAggregator implements ArgumentsAggregator {
        @Override
        public Object aggregateArguments(final ArgumentsAccessor accessor, final ParameterContext context) {
            return new EmbeddedOptionEval(
                (LocalDate) accessor.get(0),
                (EmbeddedOption) accessor.get(1)
            );
        }
    }

    private static List<EmbeddedOptionEval> getConstructedObjects() {
        return TestDataUtils.getAggregatedArgs(EmbeddedOptionEval.class, new EvalAggregator(),
                getArgsProvider());
    }

    @ParameterizedTest
    @MethodSource("getArgsProvider")
    public void testConstructor(final LocalDate date, final EmbeddedOption option) {
        EmbeddedOptionEval eval = new EmbeddedOptionEval(date, option);
        assertThat(eval.getDate()).isEqualTo(date);
        assertThat(eval.getOption()).isEqualTo(option);
    }

    @Test
    public void testConstructorThrowsOnNullArguments() {
        final LocalDate date = LocalDate.of(2025, 5, 17);
        final OptionStyle european = new EuropeanOptionStyle(LocalDate.of(2025, 5, 17), 0);
        final EmbeddedOption option = new EmbeddedFullCallOption(100.0, european, false);

        assertThatNullPointerException().isThrownBy(() -> {
            new EmbeddedOptionEval(null, option);
        });

        assertThatNullPointerException().isThrownBy(() -> {
            new EmbeddedOptionEval(date, null);
        });
    }

    @Test
    public void testHashCode() {
        final Set<Integer> codes = new HashSet<>();
        for (final EmbeddedOptionEval eval : getConstructedObjects()) {
            int code = eval.hashCode();
            assertThat(codes).doesNotContain(code);
            codes.add(code);
        }
    }

    @Test
    public void testEquals() {
        List<EmbeddedOptionEval> evals = getConstructedObjects();
        for (final EmbeddedOptionEval eval : evals) {
            for (final EmbeddedOptionEval other : evals) {
                if (eval == other) {
                    assertThat(eval).isEqualTo(other);
                } else {
                    assertThat(eval).isNotEqualTo(other);
                }
            }
        }
    }

    @Test
    @SuppressWarnings("unlikely-arg-type")
    public void testEqualsFailsForDifferentTypes() {
        final LocalDate date = LocalDate.of(2025, 5, 17);
        final OptionStyle european = new EuropeanOptionStyle(LocalDate.of(2025, 5, 17), 0);
        final EmbeddedOption option = new EmbeddedFullCallOption(100.0, european, false);
        final EmbeddedOptionEval eval = new EmbeddedOptionEval(date, option);

        assertThat(eval.equals("An Eval")).isFalse();
    }

    @ParameterizedTest
    @MethodSource("getArgsProvider")
    public void testToString(final LocalDate date, final EmbeddedOption option) {
        EmbeddedOptionEval eval = new EmbeddedOptionEval(date, option);
        String string = eval.toString();
        assertThat(string).contains(date.toString());
        assertThat(string).contains(option.toString());
    }

    @Test
    public void testSortability() {
        OptionStyle european1 = new EuropeanOptionStyle(LocalDate.of(2025, 5, 17), 0);
        EmbeddedOption option = new EmbeddedFullCallOption(100.0, european1, false);

        List<EmbeddedOptionEval> evals = new ArrayList<>();
        evals.add(new EmbeddedOptionEval(LocalDate.of(2026, 5, 17), option));
        evals.add(new EmbeddedOptionEval(LocalDate.of(2027, 5, 17), option));
        evals.add(new EmbeddedOptionEval(LocalDate.of(2025, 5, 17), option));
        evals.add(new EmbeddedOptionEval(LocalDate.of(2024, 5, 17), option));

        Collections.sort(evals);
        assertThat(evals).isSorted();
    }
}
