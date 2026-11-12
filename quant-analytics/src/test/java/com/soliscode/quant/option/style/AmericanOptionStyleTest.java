package com.soliscode.quant.option.style;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedOptionEval;

import static com.soliscode.quant.TestDataUtils.d;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Tests for AmericanOptionStyle")
public class AmericanOptionStyleTest {

    @Test
    public void testConstructor() {
        AmericanOptionStyle style = new AmericanOptionStyle(d(2022, 9, 4), d(2032, 9, 4), 30);
        assertThat(style.getInitialExerciseDate()).isEqualTo(d(2022, 9, 4));
        assertThat(style.getExpirationDate()).isEqualTo(d(2032, 9, 4));
        assertThat(style.getNoticeDays()).isEqualTo(30);
    }

    @Test
    public void testConstructorFailure() {
        assertThrows(NullPointerException.class, () -> {
           new AmericanOptionStyle(null, d(2032, 9, 4), 30);
        });

        assertThrows(NullPointerException.class, () -> {
           new AmericanOptionStyle(d(2022, 9, 4), null, 30);
        });

        assertThrows(IllegalArgumentException.class, () -> {
           new AmericanOptionStyle(d(2022, 9, 4), d(2032, 9, 4), -5);
        });
    }

    @Test
    public void testToString() {
        AmericanOptionStyle style = new AmericanOptionStyle(d(2022, 9, 4), d(2032, 9, 4), 30);
        final String string = style.toString();
        assertThat(string).contains(AmericanOptionStyle.class.getSimpleName());
        assertThat(string).contains(d(2022, 9, 4).toString());
        assertThat(string).contains(d(2032, 9, 4).toString());
        assertThat(string).contains(Integer.toString(30));
    }

    public static Stream<Arguments> getExerciseDatesProvider() {
        return Stream.of(
            //           Initial Exercise Date  Expiration Date  Trade Date      Exercise Dates
            Arguments.of(d(2022, 9, 4),         d(2032, 9, 4),   d(2022, 5, 4),  List.of(d(2022, 9, 4))),
            Arguments.of(d(2022, 9, 4),         d(2032, 9, 4),   d(2022, 8, 16), List.of(d(2022, 9, 15))),
            Arguments.of(d(2022, 9, 4),         d(2032, 9, 4),   d(2026, 8, 16), List.of(d(2026, 9, 15))),
            Arguments.of(d(2022, 9, 4),         d(2032, 9, 4),   d(2032, 8, 5),  List.of(d(2032, 9, 4))),
            Arguments.of(d(2022, 9, 4),         d(2032, 9, 4),   d(2032, 8, 6),  Collections.emptyList())
        );
     }

    @ParameterizedTest(name = "initial = {0}, expiry = {1}, trade = {2}, expiration = {3}")
    @MethodSource("getExerciseDatesProvider")
    public void testGetExerciseDates(final LocalDate initialExerciseDate, final LocalDate expirationDate,
            final LocalDate tradeDate, final List<LocalDate> expectedExerciseDates) {
        AmericanOptionStyle style = new AmericanOptionStyle(initialExerciseDate, expirationDate, 30);
        List<LocalDate> actualExerciseDates = style.getExerciseDates(tradeDate);
        assertThat(actualExerciseDates).containsExactlyElementsOf(expectedExerciseDates);
    }

    public static Stream<Arguments> getEarliestExerciseInRangeProvider() {
        return Stream.of(
            //           Initial Date   Expiration Date  Trade Date
            //           Range Start,    Range End,     Exercise Dates
            Arguments.of(d(2022, 9, 4), d(2032, 9, 4),   d(2022, 5, 4),
                         d(2022, 3, 4),  d(2032, 9, 4), Optional.of(d(2022, 9, 4))),
            Arguments.of(d(2022, 9, 4), d(2032, 9, 4),   d(2021, 5, 4),
                         d(2022, 12, 4), d(2032, 9, 4), Optional.of(d(2022, 12, 4))),
            Arguments.of(d(2022, 9, 4), d(2032, 9, 4),   d(2032, 9, 5),
                         d(2022, 3, 4),  d(2028, 9, 4), Optional.empty())
        );
    }

    @ParameterizedTest(name = "initial = {0}, expiry = {1}, trade = {2}, range start = {3}, range end = {4}, "
            + "expiration = {5}")
    @MethodSource("getEarliestExerciseInRangeProvider")
    public void testGetEarliestExerciseInRange(final LocalDate initialExerciseDate, final LocalDate expirationDate,
            final LocalDate tradeDate, final LocalDate rangeStart, final LocalDate rangeEnd,
            final Optional<LocalDate> expectedExerciseDate) {

        AmericanOptionStyle style = new AmericanOptionStyle(initialExerciseDate, expirationDate, 30);
        Optional<LocalDate> actualExerciseDate = style.getEarliestExerciseInRange(tradeDate, rangeStart, rangeEnd);
        assertThat(actualExerciseDate).isEqualTo(expectedExerciseDate);
    }

    public static Stream<Arguments> getEvaluationsForModelTestData() {
        return Stream.of(
            //           Initial Date   Expiration Date  Trade Date      Model Dates
            //           EvalDates
            Arguments.of(d(2022, 9, 4), d(2032, 9, 4),   d(2022, 5, 4),  List.of(d(2022, 10, 15), d(2025, 11, 4)),
                         List.of(d(2022, 9, 4), d(2022, 10, 15), d(2025, 11, 4))),
            Arguments.of(d(2022, 9, 4), d(2032, 9, 4),   d(2022, 11, 1), List.of(d(2022, 10, 15), d(2025, 11, 4)),
                         List.of(d(2022, 12, 1), d(2025, 11, 4))),
            Arguments.of(d(2022, 9, 4), d(2032, 9, 4),   d(2025, 11, 5), List.of(d(2022, 10, 15), d(2025, 11, 4)),
                         List.of(d(2025, 12, 5))),
            Arguments.of(d(2022, 9, 4), d(2032, 9, 4),   d(2032, 9, 5),  List.of(d(2022, 10, 15), d(2033,  9, 6)),
                         Collections.emptyList()),
            // The expiration date is a model date, and is evaluated (#24).
            Arguments.of(d(2022, 9, 4), d(2032, 9, 4),   d(2032, 1, 4),  List.of(d(2032, 3, 4), d(2032, 9, 4)),
                         List.of(d(2032, 2, 3), d(2032, 3, 4), d(2032, 9, 4))),
            // Exercisable only on its expiration date, a model date: evaluated there, as getExerciseDates has it.
            Arguments.of(d(2032, 9, 4), d(2032, 9, 4),   d(2032, 1, 4),  List.of(d(2032, 3, 4), d(2032, 9, 4)),
                         List.of(d(2032, 9, 4))),
            // The notice pushes the earliest exercise date past the expiration: not evaluated.
            Arguments.of(d(2022, 9, 4), d(2032, 9, 4),   d(2032, 8, 20), List.of(d(2032, 9, 4)),
                         Collections.emptyList())
        );
    }

    @ParameterizedTest(name = "initial = {0}, expiry = {1}, trade = {2}, range start = {3}, range end = {4}, "
            + "evals = {5}")
    @MethodSource("getEvaluationsForModelTestData")
    public void testGetEvaluationsForModel(final LocalDate initialExerciseDate, final LocalDate expirationDate,
            final LocalDate tradeDate, final List<LocalDate> modelDates, final List<LocalDate> evalDates) {

        AmericanOptionStyle style = new AmericanOptionStyle(initialExerciseDate, expirationDate, 30);
        EmbeddedOption option = new EmbeddedFullCallOption(100.0, style, false);

        List<EmbeddedOptionEval> expectedEvals = evalDates.stream().map(d -> new EmbeddedOptionEval(d, option))
                .collect(Collectors.toList());
        List<EmbeddedOptionEval> actualEvals = style.getEvaluationsForModel(option, tradeDate, modelDates);
        Collections.sort(actualEvals);
        assertThat(actualEvals).containsExactlyElementsOf(expectedEvals);
    }

    // The bonds below settle on a fixed date. Without it they would settle today, by the builder's default, and
    // fail once today passes their 2030-05-01 maturity.
    @Nested
    public class BuilderTest {

        @Test
        public void testMinimalBuilder() {

            FixedCouponBond bond = FixedCouponBond.builder()
                .setMarket(Markets.defaultBondMarket().withCallNoticeDays(10))
                .setMaturityDate(d(2030, 5, 1))
                .setFirstSettleDate(d(2015, 5, 1))
                .setAnnualRate(0.03)
                .addFullCallOption()
                    .setAmericanOptionStyle()
                        .setInitialExerciseDate(d(2020, 5, 1))
                        .done()
                    .done()
                .build();

            EmbeddedOption option = bond.getOptions().get(0);
            OptionStyle exerciseStyle = option.getExerciseStyle();
            assertThat(exerciseStyle).isInstanceOf(AmericanOptionStyle.class);
            assertThat(exerciseStyle.getInitialExerciseDate()).isEqualTo(d(2020, 5, 1));
            assertThat(exerciseStyle.getExpirationDate()).isEqualTo(d(2030, 5, 1));
            assertThat(exerciseStyle.getNoticeDays()).isEqualTo(10);
        }

        @Test
        public void testMaximalBuilder() {

            FixedCouponBond bond = FixedCouponBond.builder()
                .setMarket(Markets.defaultBondMarket().withCallNoticeDays(10))
                .setMaturityDate(d(2030, 5, 1))
                .setFirstSettleDate(d(2015, 5, 1))
                .setAnnualRate(0.03)
                .addFullCallOption()
                    .setAmericanOptionStyle()
                        .setInitialExerciseDate(d(2020, 5, 1))
                        .setExpirationDate(d(2025, 5, 1))
                        .setNoticeDays(20)
                        .done()
                    .done()
                .build();

            EmbeddedOption option = bond.getOptions().get(0);
            OptionStyle exerciseStyle = option.getExerciseStyle();
            assertThat(exerciseStyle).isInstanceOf(AmericanOptionStyle.class);
            assertThat(exerciseStyle.getInitialExerciseDate()).isEqualTo(d(2020, 5, 1));
            assertThat(exerciseStyle.getExpirationDate()).isEqualTo(d(2025, 5, 1));
            assertThat(exerciseStyle.getNoticeDays()).isEqualTo(20);
        }

        @Test
        public void testFailOnMissingInitialExerciseDate() {
            assertThrows(IncompleteBuilderException.class, () -> {
                FixedCouponBond.builder()
                    .setMarket(Markets.defaultBondMarket().withCallNoticeDays(10))
                    .setMaturityDate(d(2030, 5, 1))
                    .setFirstSettleDate(d(2015, 5, 1))
                    .setAnnualRate(0.03)
                    .addFullCallOption()
                        .setAmericanOptionStyle()
                            .done()
                        .done()
                    .build();
            });
        }

        @Test
        public void testFailOnMissingExpirationAndMaturityDate() {
            assertThrows(IncompleteBuilderException.class, () -> {
                FixedCouponBond.builder()
                    .setAnnualRate(0.03)
                    .addFullCallOption()
                        .setAmericanOptionStyle()
                            .setInitialExerciseDate(d(2020, 5, 1))
                            .done()
                        .done()
                    .build();
            });
        }
    }
}
