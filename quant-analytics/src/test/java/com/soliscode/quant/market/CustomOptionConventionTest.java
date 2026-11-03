package com.soliscode.quant.market;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedPutOption;
import com.soliscode.quant.option.ExerciseStrategy;
import com.soliscode.quant.option.style.AmericanOptionStyle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Tests for CustomOptionsConvention")
public class CustomOptionConventionTest {

    @ParameterizedTest
    @EnumSource(ExerciseStrategy.class)
    public void testIncludedOptionForFullCallOption(final ExerciseStrategy strategy) {
        AmericanOptionStyle exerciseStyle = new AmericanOptionStyle(LocalDate.now(), LocalDate.now(), 0);
        EmbeddedFullCallOption option = new EmbeddedFullCallOption(100.0, exerciseStyle, false);

        CustomOptionConvention convention = new CustomOptionConvention(Map.of(option.getClass(), strategy),
            ExerciseStrategy.NEVER);

        boolean isIncluded = strategy.isAlways() || strategy.isOptimal();
        assertEquals(isIncluded, convention.includeOption(option, List.of(option)));
    }

    @ParameterizedTest
    @EnumSource(ExerciseStrategy.class)
    public void testIncludedOptionForFirstOrSecondOption(final ExerciseStrategy strategy) {
        AmericanOptionStyle exerciseStyle = new AmericanOptionStyle(LocalDate.now(), LocalDate.now(), 0);
        EmbeddedFullCallOption option1 = new EmbeddedFullCallOption(105.0, exerciseStyle, false);
        EmbeddedFullCallOption option2 = new EmbeddedFullCallOption(100.0, exerciseStyle, false);

        CustomOptionConvention convention = new CustomOptionConvention(Map.of(option1.getClass(), strategy),
            ExerciseStrategy.NEVER);

        boolean isFirstIncluded = strategy.isAlways() || strategy.isOptimal();
        boolean isSecondIncluded = strategy.isOptimal();

        assertEquals(isFirstIncluded, convention.includeOption(option1, List.of(option1, option2)));
        assertEquals(isSecondIncluded, convention.includeOption(option2, List.of(option1, option2)));
        assertEquals(strategy.isOptimal(), convention.includeOption(option2, Collections.emptyList()));
    }

    @ParameterizedTest
    @EnumSource(ExerciseStrategy.class)
    public void testIncludedOptionForPutOption(final ExerciseStrategy strategy) {
        AmericanOptionStyle exerciseStyle = new AmericanOptionStyle(LocalDate.now(), LocalDate.now(), 0);
        EmbeddedPutOption option = new EmbeddedPutOption(100.0, exerciseStyle, false);

        CustomOptionConvention convention = new CustomOptionConvention(Map.of(option.getClass(), strategy),
            ExerciseStrategy.NEVER);

        boolean isIncluded = strategy.isAlways() || strategy.isOptimal();
        assertEquals(isIncluded, convention.includeOption(option, List.of(option)));
    }

    @Test
    public void testIncludedOptions() {
        AmericanOptionStyle exerciseStyle = new AmericanOptionStyle(LocalDate.now(), LocalDate.now(), 0);

        EmbeddedFullCallOption option1 = new EmbeddedFullCallOption(100.0, exerciseStyle, false);
        EmbeddedPutOption option2 = new EmbeddedPutOption(100.0, exerciseStyle, false);
        EmbeddedOption defeasedOption = new EmbeddedFullCallOption(100.0, exerciseStyle, true);
        List<EmbeddedOption> options = List.of(option1, option2, defeasedOption);

        OptionConvention convention1 = OptionConvention.builder()
            .setFullCallStrategy(ExerciseStrategy.OPTIMAL)
            .setDefaultStrategy(ExerciseStrategy.NEVER)
            .build();

        assertEquals(1, convention1.includedOptions(options).size());
        assertTrue(convention1.includedOptions(options).contains(option1));

        OptionConvention convention2 = OptionConvention.builder()
            .setPutStrategy(ExerciseStrategy.OPTIMAL)
            .setDefaultStrategy(ExerciseStrategy.NEVER)
            .build();

        assertEquals(1, convention2.includedOptions(options).size());
        assertTrue(convention2.includedOptions(options).contains(option2));

    }
}
