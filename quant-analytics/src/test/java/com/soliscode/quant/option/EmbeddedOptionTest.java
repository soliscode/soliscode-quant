package com.soliscode.quant.option;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.market.OptionConventions;
import com.soliscode.quant.option.style.AmericanOptionStyle;
import com.soliscode.quant.option.style.BermudanOptionStyle;
import com.soliscode.quant.option.style.EuropeanOptionStyle;
import com.soliscode.quant.option.style.OptionStyle;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Tests for EmbeddedOption")
public class EmbeddedOptionTest {

    private static List<EmbeddedOption> getOptionsList()  {
        final OptionStyle american1 = new AmericanOptionStyle(LocalDate.of(2020, 5, 17), LocalDate.of(2025, 5, 17), 0);
        final OptionStyle american2 = new AmericanOptionStyle(LocalDate.of(2020, 5, 18), LocalDate.of(2025, 5, 18), 0);
        final OptionStyle european1 = new EuropeanOptionStyle(LocalDate.of(2020, 8, 17), 0);
        final OptionStyle bermudan1 = new BermudanOptionStyle(
            List.of(
                LocalDate.of(2020, 6, 17),
                LocalDate.of(2021, 6, 18)
            ), 0);

        return List.of(
            new EmbeddedFullCallOption(100.0, american1, false),
            new EmbeddedPutOption(100.0, european1, false),
            new EmbeddedPartialCallOption(100.0, 10.0, bermudan1, false),
            new EmbeddedFullCallOption(100.0, american2, true)
        );
    }

    @Test
    public void testRemainingEvaluations() {
        List<EmbeddedOption> options = getOptionsList();
        List<EmbeddedOptionEval> evals = EmbeddedOption.remainingEvaluations(options, LocalDate.of(2020, 1, 17));

        assertThat(evals).isSorted();
        assertThat(evals).hasSize(4);

        assertThat(evals.get(0).getDate()).isEqualTo(LocalDate.of(2020, 5, 17));
        assertThat(evals.get(0).getOption()).isEqualTo(options.get(0));

        assertThat(evals.get(1).getDate()).isEqualTo(LocalDate.of(2020, 6, 17));
        assertThat(evals.get(1).getOption()).isEqualTo(options.get(2));

        assertThat(evals.get(2).getDate()).isEqualTo(LocalDate.of(2020, 8, 17));
        assertThat(evals.get(2).getOption()).isEqualTo(options.get(1));

        assertThat(evals.get(3).getDate()).isEqualTo(LocalDate.of(2021, 6, 18));
        assertThat(evals.get(3).getOption()).isEqualTo(options.get(2));
    }

    @Test
    public void testRemainingEvaluationsWithDateExclusions() {
        List<EmbeddedOption> options = getOptionsList();
        List<EmbeddedOptionEval> evals = EmbeddedOption.remainingEvaluations(options, LocalDate.of(2020, 7, 17));

        assertThat(evals).isSorted();
        assertThat(evals).hasSize(3);

        assertThat(evals.get(0).getDate()).isEqualTo(LocalDate.of(2020, 7, 17));
        assertThat(evals.get(0).getOption()).isEqualTo(options.get(0));

        assertThat(evals.get(1).getDate()).isEqualTo(LocalDate.of(2020, 8, 17));
        assertThat(evals.get(1).getOption()).isEqualTo(options.get(1));

        assertThat(evals.get(2).getDate()).isEqualTo(LocalDate.of(2021, 6, 18));
        assertThat(evals.get(2).getOption()).isEqualTo(options.get(2));
    }

    @Test
    public void testRemainingEvaluationsWithConventionExclusions() {
        final OptionConvention noPuts = OptionConvention.builder()
                .setDefaultStrategy(ExerciseStrategy.OPTIMAL)
                .setPutStrategy(ExerciseStrategy.NEVER)
                .build();

        final List<EmbeddedOption> options = getOptionsList();
        final List<EmbeddedOptionEval> evals = EmbeddedOption.remainingEvaluations(options, LocalDate.of(2020, 1, 17),
                noPuts);

        assertThat(evals).isSorted();
        assertThat(evals).hasSize(3);

        assertThat(evals.get(0).getDate()).isEqualTo(LocalDate.of(2020, 5, 17));
        assertThat(evals.get(0).getOption()).isEqualTo(options.get(0));

        assertThat(evals.get(1).getDate()).isEqualTo(LocalDate.of(2020, 6, 17));
        assertThat(evals.get(1).getOption()).isEqualTo(options.get(2));

        assertThat(evals.get(2).getDate()).isEqualTo(LocalDate.of(2021, 6, 18));
        assertThat(evals.get(2).getOption()).isEqualTo(options.get(2));
    }

    @Test
    public void testRemainingEvaluationsForEmptyOptionsList() {
        final List<EmbeddedOptionEval> evals = EmbeddedOption.remainingEvaluations(Collections.emptyList(),
                LocalDate.of(2020, 1, 1));
        assertThat(evals).isEmpty();
    }

    @Test
    public void testRemainingEvaluationsForModelForEmptyDates() {
        List<EmbeddedOption> options = getOptionsList();
        List<LocalDate> modelDates = List.of();
        List<EmbeddedOptionEval> evals = EmbeddedOption.remainingEvaluationsForModel(options, LocalDate.of(2020, 1, 17),
                OptionConventions.ALL_OPTIMAL, modelDates);

        assertThat(evals).isSorted();
        assertThat(evals).hasSize(4);
    }

    @Test
    public void testRemainingEvaluationsForModelForSingleDate() {
        List<EmbeddedOption> options = getOptionsList();
        List<LocalDate> modelDates = List.of(LocalDate.of(2020, 7, 17));
        List<EmbeddedOptionEval> evals = EmbeddedOption.remainingEvaluationsForModel(options, LocalDate.of(2020, 1, 17),
                OptionConventions.ALL_OPTIMAL, modelDates);

        assertThat(evals).isSorted();
        assertThat(evals).hasSize(5);
    }

    @Test
    public void testRemainingEvaluationsForModelWithConventionExclusions() {
        final OptionConvention noPuts = OptionConvention.builder()
                .setDefaultStrategy(ExerciseStrategy.OPTIMAL)
                .setPutStrategy(ExerciseStrategy.NEVER)
                .build();

        final List<EmbeddedOption> options = getOptionsList();
        List<LocalDate> modelDates = List.of(LocalDate.of(2020, 7, 17));
        final List<EmbeddedOptionEval> evals = EmbeddedOption.remainingEvaluationsForModel(options,
                LocalDate.of(2020, 1, 17), noPuts, modelDates);

        assertThat(evals).isSorted();
        assertThat(evals).hasSize(4);
    }

    /// Under `ALWAYS`, only the first option of its class is exercised. Options are values, so an option equal to the
    /// first counts as the first: before #5 the check was by identity, and an equal copy was left out.
    @Test
    @DisplayName("ALWAYS treats an option equal to the first of its class as the first")
    public void testAlwaysStrategyComparesOptionsByValue() {
        final OptionConvention alwaysCall = OptionConvention.builder()
                .setDefaultStrategy(ExerciseStrategy.NEVER)
                .setFullCallStrategy(ExerciseStrategy.ALWAYS)
                .build();
        final OptionStyle american = new AmericanOptionStyle(LocalDate.of(2020, 5, 17), LocalDate.of(2025, 5, 17), 0);
        final EmbeddedOption first = new EmbeddedFullCallOption(100.0, american, false);
        final EmbeddedOption copy = new EmbeddedFullCallOption(100.0, american, false);
        final EmbeddedOption later = new EmbeddedFullCallOption(101.0, american, false);
        final List<EmbeddedOption> options = List.of(first, later);

        assertThat(copy).isNotSameAs(first).isEqualTo(first);
        assertThat(alwaysCall.includeOption(copy, options)).isTrue();
        assertThat(alwaysCall.includeOption(later, options)).isFalse();
    }
}
