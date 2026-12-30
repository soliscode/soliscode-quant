/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.catalog.Markets;

import static com.soliscode.quant.TestDataUtils.d;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Tests for AmericanOptionStyle")
public class BermudanOptionStyleTest {

    @Test
    public void testConstructor() {
        List<LocalDate> exerciseDates = List.of(d(2022, 9, 10), d(2023, 9, 10), d(2024, 9, 10));
        BermudanOptionStyle style = new BermudanOptionStyle(exerciseDates, 30);
        assertThat(style.getInitialExerciseDate()).isEqualTo(d(2022, 9, 10));
        assertThat(style.getExpirationDate()).isEqualTo(d(2024, 9, 10));
        assertThat(style.getNoticeDays()).isEqualTo(30);
        assertThat(style.getExerciseDates(d(2021, 9, 10))).containsExactlyElementsOf(exerciseDates);
    }

    @Test
    public void testConstructorFailure() {
        assertThrows(NullPointerException.class, () -> {
           new BermudanOptionStyle(null, 30);
        });

        assertThrows(IllegalArgumentException.class, () -> {
           new BermudanOptionStyle(Collections.emptyList(), -5);
        });

        assertThrows(IllegalArgumentException.class, () -> {
           new BermudanOptionStyle(List.of(LocalDate.of(2022, 9, 10)), -5);
        });
    }

    @Test
    public void testToString() {
        List<LocalDate> exerciseDates = List.of(LocalDate.of(2022, 9, 10), LocalDate.of(2023, 9, 10),
                LocalDate.of(2024, 9, 10));
        BermudanOptionStyle style = new BermudanOptionStyle(exerciseDates, 30);
        final String string = style.toString();
        assertThat(string).contains(BermudanOptionStyle.class.getSimpleName());
        assertThat(string).contains(d(2022, 9, 10).toString());
        assertThat(string).contains(d(2023, 9, 10).toString());
        assertThat(string).contains(d(2024, 9, 10).toString());
        assertThat(string).contains(Integer.toString(30));
    }

    public static Stream<Arguments> getExerciseDatesProvider() {
        return Stream.of(
            //           Exercise Dates                                          Notice  Trade Date
            //           Expected Exercise Dates
            Arguments.of(List.of(d(2022, 9, 10), d(2023, 9, 10), d(2024, 9, 10)), 0,      d(2022, 9, 9),
                         List.of(d(2022, 9, 10), d(2023, 9, 10), d(2024, 9, 10))),
            Arguments.of(List.of(d(2022, 9, 10), d(2023, 9, 10), d(2024, 9, 10)), 0,      d(2022, 9, 10),
                         List.of(d(2023, 9, 10), d(2024, 9, 10))),
            Arguments.of(List.of(d(2022, 9, 10), d(2023, 9, 10), d(2024, 9, 10)), 0,      d(2024, 9, 11),
                         Collections.emptyList())
        );
     }

    @ParameterizedTest(name = "initial = {0}, expiry = {1}, trade = {2}, expiration = {3}")
    @MethodSource("getExerciseDatesProvider")
    public void testGetExerciseDates(final List<LocalDate> exerciseDates, final int noticeDays,
            final LocalDate tradeDate, final List<LocalDate> expectedExerciseDates) {
        BermudanOptionStyle style = new BermudanOptionStyle(exerciseDates, noticeDays);
        List<LocalDate> actualExerciseDates = style.getExerciseDates(tradeDate);
        assertThat(actualExerciseDates).containsExactlyElementsOf(expectedExerciseDates);
    }

    public static Stream<Arguments> getEvaluationsForModelTestData() {
        return Stream.of(
            //           Exercise Dates                                         Notice, Trade Date
            //           Model Dates
            //           EvalDates
            Arguments.of(List.of(d(2022, 9, 10), d(2023, 9, 10), d(2024, 9, 10)), 0,      d(2022, 9,  9),
                         List.of(d(2023, 5, 1), d(2024, 5, 1)),
                         List.of(d(2022, 9, 10), d(2023, 9, 10), d(2024, 9, 10))),
            Arguments.of(List.of(d(2022, 9, 10), d(2023, 9, 10), d(2024, 9, 10)), 0,      d(2022, 9,  10),
                         List.of(d(2023, 5, 1), d(2024, 5, 1)),
                         List.of(d(2023, 9, 10), d(2024, 9, 10))),
            Arguments.of(List.of(d(2022, 9, 10), d(2023, 9, 10), d(2024, 9, 10)), 0,      d(2024, 9,  11),
                         List.of(d(2024, 9, 11), d(2024, 5, 1)),
                         Collections.emptyList())
        );
    }

    @ParameterizedTest(name = "expiry = {0}, notice = {1}, trade = {2}, range start = {3}, range end = {4}, "
            + "evals = {5}")
    @MethodSource("getEvaluationsForModelTestData")
    public void testGetEvaluationsForModel(final List<LocalDate> exerciseDates, final int noticeDays,
            final LocalDate tradeDate, final List<LocalDate> modelDates, final List<LocalDate> expectedExerciseDates) {

        BermudanOptionStyle style = new BermudanOptionStyle(exerciseDates, noticeDays);
        EmbeddedOption option = new EmbeddedFullCallOption(100.0, style, false);

        List<EmbeddedOptionEval> expectedEvals = expectedExerciseDates.stream()
                .map(d -> new EmbeddedOptionEval(d, option))
                .collect(Collectors.toList());

        List<EmbeddedOptionEval> actualEvals = style.getEvaluationsForModel(option, tradeDate, modelDates);
        assertThat(actualEvals).containsExactlyElementsOf(expectedEvals);
    }

    // The bonds below settle on a fixed date. Without it they would settle today, by the builder's default, and
    // fail once today passes their 2030-05-01 maturity.
    @Nested
    public class BuilderTest {

        @Test
        @DisplayName("Test builder with only required fields set")
        public void testMinimalBuilder() {

            Bond bond = Bond.builder()
                .setMarket(Markets.defaultBondMarket().withCallNoticeDays(10))
                .setMaturityDate(d(2030, 5, 1))
                .setFirstSettleDate(d(2015, 5, 1))
                .setAnnualRate(0.03)
                .addFullCallOption()
                    .setBermudanOptionStyle()
                        .addExerciseDate(d(2022, 9, 10))
                        .addExerciseDate(d(2023, 9, 10))
                        .done()
                    .done()
                .build();

            EmbeddedOption option = bond.getOptions().get(0);
            OptionStyle exerciseStyle = option.getExerciseStyle();
            assertThat(exerciseStyle).isInstanceOf(BermudanOptionStyle.class);
            assertThat(exerciseStyle.getInitialExerciseDate()).isEqualTo(d(2022, 9, 10));
            assertThat(exerciseStyle.getExpirationDate()).isEqualTo(d(2023, 9, 10));
            assertThat(exerciseStyle.getNoticeDays()).isEqualTo(10);
            assertThat(exerciseStyle.getExerciseDates(d(2021, 9, 10)))
                    .containsExactlyElementsOf(List.of(d(2022, 9, 10), d(2023, 9, 10)));
        }

        @Test
        @DisplayName("Test builder with all fields set")
        public void testMaximalBuilder() {

            Bond bond = Bond.builder()
                .setMarket(Markets.defaultBondMarket().withCallNoticeDays(10))
                .setMaturityDate(d(2030, 5, 1))
                .setFirstSettleDate(d(2015, 5, 1))
                .setAnnualRate(0.03)
                .addFullCallOption()
                    .setBermudanOptionStyle()
                        .addExerciseDate(d(2022, 9, 10))
                        .addExerciseDate(d(2023, 9, 10))
                        .setNoticeDays(20)
                        .done()
                    .done()
                .build();

            EmbeddedOption option = bond.getOptions().get(0);
            OptionStyle exerciseStyle = option.getExerciseStyle();
            assertThat(exerciseStyle).isInstanceOf(BermudanOptionStyle.class);
            assertThat(exerciseStyle.getInitialExerciseDate()).isEqualTo(d(2022, 9, 10));
            assertThat(exerciseStyle.getExpirationDate()).isEqualTo(d(2023, 9, 10));
            assertThat(exerciseStyle.getNoticeDays()).isEqualTo(20);
            assertThat(exerciseStyle.getExerciseDates(d(2021, 9, 10)))
                    .containsExactlyElementsOf(List.of(d(2022, 9, 10), d(2023, 9, 10)));
        }

        @Test
        public void testFailOnMissingExpirationAndMaturityDate() {
            assertThrows(IncompleteBuilderException.class, () -> {
                Bond.builder()
                    .setAnnualRate(0.03)
                    .addFullCallOption()
                        .setBermudanOptionStyle()
                            .done()
                        .done()
                    .build();
            });
        }
    }

    @Test
    @DisplayName("The exercise dates are copied, and those past are among them")
    void exerciseDatesAreCopied() {
        final List<LocalDate> dates = new ArrayList<>(List.of(LocalDate.of(2024, 1, 15), LocalDate.of(2030, 1, 15)));
        final BermudanOptionStyle style = new BermudanOptionStyle(dates, 0);
        dates.clear();

        assertEquals(List.of(LocalDate.of(2024, 1, 15), LocalDate.of(2030, 1, 15)), style.getExerciseDates());
    }
}
