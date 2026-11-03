package com.soliscode.quant.market;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedPartialCallOption;
import com.soliscode.quant.option.EmbeddedPutOption;
import com.soliscode.quant.option.ExerciseStrategy;
import com.soliscode.quant.option.style.AmericanOptionStyle;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Tests for OptionConvention.Builder")
public class OptionConventionBuilderTest {
    private AmericanOptionStyle exerciseStyle = new AmericanOptionStyle(LocalDate.now(), LocalDate.now(), 0);

    private EmbeddedOption fullCallOption = new EmbeddedFullCallOption(100.0, exerciseStyle, false);
    private EmbeddedOption partialCallOption = new EmbeddedPartialCallOption(100.0, 50.0, exerciseStyle, false);
    private EmbeddedPutOption putOption = new EmbeddedPutOption(100.0, exerciseStyle, false);


    @Test
    public void testMinimalBuilder() {
        OptionConvention minimal = OptionConvention.builder().build();
        assertEquals(ExerciseStrategy.OPTIMAL, minimal.getStrategyForOption(fullCallOption));
        assertEquals(ExerciseStrategy.OPTIMAL, minimal.getStrategyForOption(partialCallOption));
        assertEquals(ExerciseStrategy.OPTIMAL, minimal.getStrategyForOption(putOption));
    }

    @Test
    public void testSetDefaultStrategy() {
        OptionConvention convention = OptionConvention.builder()
            .setDefaultStrategy(ExerciseStrategy.NEVER)
            .build();

        assertEquals(ExerciseStrategy.NEVER, convention.getStrategyForOption(fullCallOption));
        assertEquals(ExerciseStrategy.NEVER, convention.getStrategyForOption(partialCallOption));
        assertEquals(ExerciseStrategy.NEVER, convention.getStrategyForOption(putOption));
    }

    @Test
    public void testSetStrategy() {
        OptionConvention convention = OptionConvention.builder()
            .setStrategy(EmbeddedPartialCallOption.class, ExerciseStrategy.ALWAYS)
            .build();

        assertEquals(ExerciseStrategy.OPTIMAL, convention.getStrategyForOption(fullCallOption));
        assertEquals(ExerciseStrategy.ALWAYS, convention.getStrategyForOption(partialCallOption));
        assertEquals(ExerciseStrategy.OPTIMAL, convention.getStrategyForOption(putOption));
    }

    @Test
    public void testSetFullCallStrategy() {
        OptionConvention convention = OptionConvention.builder()
            .setFullCallStrategy(ExerciseStrategy.ALWAYS)
            .build();

        assertEquals(ExerciseStrategy.ALWAYS, convention.getStrategyForOption(fullCallOption));
        assertEquals(ExerciseStrategy.OPTIMAL, convention.getStrategyForOption(partialCallOption));
        assertEquals(ExerciseStrategy.OPTIMAL, convention.getStrategyForOption(putOption));
    }

    @Test
    public void testSetPartialCallStrategy() {
        OptionConvention convention = OptionConvention.builder()
            .setPartialCallStrategy(ExerciseStrategy.ALWAYS)
            .build();

        assertEquals(ExerciseStrategy.OPTIMAL, convention.getStrategyForOption(fullCallOption));
        assertEquals(ExerciseStrategy.ALWAYS, convention.getStrategyForOption(partialCallOption));
        assertEquals(ExerciseStrategy.OPTIMAL, convention.getStrategyForOption(putOption));
    }

    @Test
    public void testSetPutStrategy() {
        OptionConvention convention = OptionConvention.builder()
            .setPutStrategy(ExerciseStrategy.ALWAYS)
            .build();

        assertEquals(ExerciseStrategy.OPTIMAL, convention.getStrategyForOption(fullCallOption));
        assertEquals(ExerciseStrategy.OPTIMAL, convention.getStrategyForOption(partialCallOption));
        assertEquals(ExerciseStrategy.ALWAYS, convention.getStrategyForOption(putOption));
    }

    @Test
    public void testBuilderCopy() {
        OptionConvention.Builder builder = OptionConvention.builder()
            .setFullCallStrategy(ExerciseStrategy.OPTIMAL)
            .setPartialCallStrategy(ExerciseStrategy.ALWAYS)
            .setPutStrategy(ExerciseStrategy.NEVER);

        OptionConvention convention1 = builder.copy().build();

        assertEquals(ExerciseStrategy.OPTIMAL, convention1.getStrategyForOption(fullCallOption));
        assertEquals(ExerciseStrategy.ALWAYS, convention1.getStrategyForOption(partialCallOption));
        assertEquals(ExerciseStrategy.NEVER, convention1.getStrategyForOption(putOption));

        OptionConvention convention2 = OptionConvention.builder(builder).build();

        assertEquals(ExerciseStrategy.OPTIMAL, convention2.getStrategyForOption(fullCallOption));
        assertEquals(ExerciseStrategy.ALWAYS, convention2.getStrategyForOption(partialCallOption));
        assertEquals(ExerciseStrategy.NEVER, convention2.getStrategyForOption(putOption));
    }
}
