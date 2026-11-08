package com.soliscode.quant.option.style;

import java.time.LocalDate;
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
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedOptionEval;

import static com.soliscode.quant.TestDataUtils.d;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Tests for EuropeanOptionStyle")
public class EuropeanOptionStyleTest {
    @Test
    public void testConstructor() {
        EuropeanOptionStyle style = new EuropeanOptionStyle(d(2022, 9, 4), 30);
        assertThat(style.getInitialExerciseDate()).isEqualTo(d(2022, 9, 4));
        assertThat(style.getExpirationDate()).isEqualTo(d(2022, 9, 4));
        assertThat(style.getNoticeDays()).isEqualTo(30);
    }

    @Test
    public void testConstructorFailure() {
        assertThrows(NullPointerException.class, () -> {
           new EuropeanOptionStyle(null, 30);
        });

        assertThrows(IllegalArgumentException.class, () -> {
           new EuropeanOptionStyle(d(2022, 9, 4), -5);
        });
    }

    @Test
    public void testToString() {
        EuropeanOptionStyle style = new EuropeanOptionStyle(d(2022, 9, 4), 30);
        final String string = style.toString();
        assertThat(string).contains(EuropeanOptionStyle.class.getSimpleName());
        assertThat(string).contains(d(2022, 9, 4).toString());
        assertThat(string).contains(Integer.toString(30));
    }

    public static Stream<Arguments> getExerciseDatesProvider() {
        return Stream.of(
            //           Expiration Date Notice, Trade Date      Exercise Dates
            Arguments.of(d(2022, 9, 4),  0,      d(2022, 5, 4),  List.of(d(2022, 9, 4))),
            Arguments.of(d(2022, 9, 4),  0,      d(2022, 9, 4),  Collections.emptyList()),
            Arguments.of(d(2022, 9, 4),  0,      d(2032, 9, 5),  Collections.emptyList()),
            Arguments.of(d(2022, 9, 4),  5,      d(2022, 5, 4),  List.of(d(2022, 9, 4))),
            Arguments.of(d(2022, 9, 10), 5,      d(2022, 9, 5),  List.of(d(2022, 9, 10))),
            Arguments.of(d(2022, 9, 10), 5,      d(2022, 9, 6),  Collections.emptyList()),
            Arguments.of(d(2022, 9, 10), 0,      d(2022, 9, 11), Collections.emptyList())
        );
     }

    @ParameterizedTest(name = "initial = {0}, trade = {1}, expiration = {2}")
    @MethodSource("getExerciseDatesProvider")
    public void testGetExerciseDates(final LocalDate expirationDate, final int noticeDays, final LocalDate tradeDate,
            final List<LocalDate> expectedExerciseDates) {
        EuropeanOptionStyle style = new EuropeanOptionStyle(expirationDate, noticeDays);
        List<LocalDate> actualExerciseDates = style.getExerciseDates(tradeDate);
        assertThat(actualExerciseDates).containsExactlyElementsOf(expectedExerciseDates);
    }

    public static Stream<Arguments> getEvaluationsForModelTestData() {
        return Stream.of(
            //           Expiration Date  Notice, Trade Date       Model Dates
            //           EvalDates
            Arguments.of(d(2022, 9, 10),  0,      d(2022, 9,  9),  List.of(d(2022, 10, 15), d(2025, 11, 4)),
                         List.of(d(2022, 9, 10))),
            Arguments.of(d(2022, 9, 10),  5,      d(2022, 9,  5),  List.of(d(2022, 10, 15), d(2025, 11, 4)),
                         List.of(d(2022, 9, 10))),
            Arguments.of(d(2022, 9, 10),  0,      d(2022, 9,  11), List.of(d(2022, 10, 15), d(2025, 11, 4)),
                         Collections.emptyList()),
            Arguments.of(d(2022, 9, 10),  5,      d(2022, 9,  6),  List.of(d(2022, 10, 15), d(2025, 11, 4)),
                         Collections.emptyList())
        );
    }

    @ParameterizedTest(name = "expiry = {0}, notice = {1}, trade = {2}, range start = {3}, range end = {4}, "
            + "evals = {5}")
    @MethodSource("getEvaluationsForModelTestData")
    public void testGetEvaluationsForModel(final LocalDate expirationDate, final int noticeDays,
            final LocalDate tradeDate, final List<LocalDate> modelDates, final List<LocalDate> evalDates) {

        EuropeanOptionStyle style = new EuropeanOptionStyle(expirationDate, noticeDays);
        EmbeddedOption option = new EmbeddedFullCallOption(100.0, style, false);

        List<EmbeddedOptionEval> expectedEvals = evalDates.stream().map(d -> new EmbeddedOptionEval(d, option))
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

            FixedCouponBond bond = FixedCouponBond.builder()
                .setMarket(Markets.defaultBondMarket().withCallNoticeDays(10))
                .setMaturityDate(d(2030, 5, 1))
                .setFirstSettleDate(d(2015, 5, 1))
                .setAnnualRate(0.03)
                .addFullCallOption()
                    .setEuropeanOptionStyle()
                        .setExpirationDate(d(2020, 5, 1))
                        .done()
                    .done()
                .build();

            EmbeddedOption option = bond.getOptions().get(0);
            OptionStyle exerciseStyle = option.getExerciseStyle();
            assertThat(exerciseStyle).isInstanceOf(EuropeanOptionStyle.class);
            assertThat(exerciseStyle.getInitialExerciseDate()).isEqualTo(d(2020, 5, 1));
            assertThat(exerciseStyle.getExpirationDate()).isEqualTo(d(2020, 5, 1));
            assertThat(exerciseStyle.getNoticeDays()).isEqualTo(10);
        }

        @Test
        @DisplayName("Test builder with all fields set")
        public void testMaximalBuilder() {

            FixedCouponBond bond = FixedCouponBond.builder()
                .setMarket(Markets.defaultBondMarket().withCallNoticeDays(10))
                .setMaturityDate(d(2030, 5, 1))
                .setFirstSettleDate(d(2015, 5, 1))
                .setAnnualRate(0.03)
                .addFullCallOption()
                    .setEuropeanOptionStyle()
                        .setExpirationDate(d(2025, 5, 1))
                        .setNoticeDays(20)
                        .done()
                    .done()
                .build();

            EmbeddedOption option = bond.getOptions().get(0);
            OptionStyle exerciseStyle = option.getExerciseStyle();
            assertThat(exerciseStyle).isInstanceOf(EuropeanOptionStyle.class);
            assertThat(exerciseStyle.getInitialExerciseDate()).isEqualTo(d(2025, 5, 1));
            assertThat(exerciseStyle.getExpirationDate()).isEqualTo(d(2025, 5, 1));
            assertThat(exerciseStyle.getNoticeDays()).isEqualTo(20);
        }

        @Test
        public void testFailOnMissingExpirationAndMaturityDate() {
            assertThrows(IncompleteBuilderException.class, () -> {
                FixedCouponBond.builder()
                    .setAnnualRate(0.03)
                    .addFullCallOption()
                        .setEuropeanOptionStyle()
                            .done()
                        .done()
                    .build();
            });
        }

    }
}
