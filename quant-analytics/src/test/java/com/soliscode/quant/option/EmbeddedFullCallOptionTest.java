package com.soliscode.quant.option;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.aggregator.AggregateWith;
import org.junit.jupiter.params.aggregator.ArgumentsAccessor;
import org.junit.jupiter.params.aggregator.ArgumentsAggregator;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.TestDataUtils;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.style.AmericanOptionStyle;
import com.soliscode.quant.option.style.BermudanOptionStyle;
import com.soliscode.quant.option.style.EuropeanOptionStyle;
import com.soliscode.quant.option.style.OptionStyle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Tests for EmbeddedFullCallOption")
public class EmbeddedFullCallOptionTest {

    /// The bonds in the builder tests settle on a fixed date. Without it they would settle today, by the
    /// builder's default, and fail once today passes their 2025-05-17 maturity.
    private static final LocalDate FIRST_SETTLE_DATE = LocalDate.of(2015, 5, 17);

    private static Stream<Arguments> getConstructorArgsProvider() {
        return TestDataUtils.productStream(
            List.of(0.0, 100.0, 98.0, 102.0),
            List.of(true, false),
            List.of(
                new AmericanOptionStyle(LocalDate.of(2020, 5, 17), LocalDate.of(2025, 5, 17), 0),
                new AmericanOptionStyle(LocalDate.of(2020, 5, 17), LocalDate.of(2025, 5, 17), 10),
                new EuropeanOptionStyle(LocalDate.of(2020, 5, 17), 0),
                new EuropeanOptionStyle(LocalDate.of(2020, 5, 17), 10),
                new BermudanOptionStyle(List.of(LocalDate.of(2020, 5, 17)), 0),
                new BermudanOptionStyle(List.of(LocalDate.of(2020, 5, 17)), 10)
            )
        );
    }

    public static class OptionAggregator implements ArgumentsAggregator {
        @Override
        public Object aggregateArguments(final ArgumentsAccessor accessor, final ParameterContext context) {
            return new EmbeddedFullCallOption(
                accessor.getDouble(0),
                (OptionStyle) accessor.get(2),
                accessor.getBoolean(1)
            );
        }
    }

    private static List<EmbeddedFullCallOption> getConstructedObjects() {
        return TestDataUtils.getAggregatedArgs(EmbeddedFullCallOption.class, new OptionAggregator(),
                getConstructorArgsProvider());
    }

    @ParameterizedTest
    @MethodSource("getConstructorArgsProvider")
    public void testConstructor(final double price, final boolean isDefeased, final OptionStyle style) {
        EmbeddedFullCallOption option = new EmbeddedFullCallOption(price, style, isDefeased);
        assertThat(option.getPrice()).isEqualTo(price);
        assertThat(option.getExerciseStyle()).isEqualTo(style);
        assertThat(option.isDefeased()).isEqualTo(isDefeased);
    }

    @Test
    public void testConstructorFailsOnNullArgument() {
        assertThatNullPointerException().isThrownBy(() -> {
            new EmbeddedFullCallOption(0.0, null, false);
        });
    }

    @Test
    public void testHashCode() {
        final Set<Integer> codes = new HashSet<>();
        for (final EmbeddedFullCallOption option : getConstructedObjects()) {
            int code = option.hashCode();
            assertThat(codes).doesNotContain(code);
            codes.add(code);
        }
    }

    @Test
    public void testEquals() {
        List<EmbeddedFullCallOption> options = getConstructedObjects();
        for (final EmbeddedFullCallOption option : options) {
            for (final EmbeddedFullCallOption other : options) {
                if (option == other) {
                    assertThat(option).isEqualTo(other);
                } else {
                    assertThat(option).isNotEqualTo(other);
                }
            }
        }
    }

    @Test
    @SuppressWarnings("unlikely-arg-type")
    public void testEqualsFailsForDifferentTypes() {
        EmbeddedFullCallOption option = new EmbeddedFullCallOption(100.0,
             new EuropeanOptionStyle(LocalDate.of(2020, 5, 17), 0), false);

        assertThat(option.equals("Not an Option")).isFalse();

        EmbeddedPartialCallOption otherCallOption = new EmbeddedPartialCallOption(100.0, 50.0,
            new EuropeanOptionStyle(LocalDate.of(2020, 5, 17), 0), false);
        assertThat(option.equals(otherCallOption)).isFalse();

        EmbeddedPutOption otherPutOption = new EmbeddedPutOption(100.0,
            new EuropeanOptionStyle(LocalDate.of(2020, 5, 17), 0), false);
        assertThat(option.equals(otherPutOption)).isFalse();
    }

    @ParameterizedTest
    @MethodSource("getConstructorArgsProvider")
    public void testToString(final double price, final boolean isDefeased, final OptionStyle style) {
        EmbeddedFullCallOption option = new EmbeddedFullCallOption(price, style, isDefeased);
        String string = option.toString();
        assertThat(string).contains(Double.toString(price));
        assertThat(string).contains(Boolean.toString(isDefeased));
        assertThat(string).contains(style.toString());
    }

    @ParameterizedTest
    @MethodSource("getConstructorArgsProvider")
    public void testIsFullRedemption(@AggregateWith(OptionAggregator.class) final EmbeddedFullCallOption option) {
        assertThat(option.isFullRedemption()).isTrue();
    }

    @ParameterizedTest
    @MethodSource("getConstructorArgsProvider")
    public void testIsPartialRedemption(@AggregateWith(OptionAggregator.class) final EmbeddedFullCallOption option) {
        assertThat(option.isPartialRedemption()).isFalse();
    }

    @Test
    public void testInHolderOption() {
        EmbeddedFullCallOption option = new EmbeddedFullCallOption(
                100.0,
                new EuropeanOptionStyle(LocalDate.of(2020, 5, 17), 0),
                false
        );
        final boolean isHolder = option.isHolderOption();
        assertThat(isHolder).isFalse();
    }

    @Test
    public void testIsIssuerOption() {
        EmbeddedFullCallOption option = new EmbeddedFullCallOption(
                100.0,
                new EuropeanOptionStyle(LocalDate.of(2020, 5, 17), 0),
                false
        );
        final boolean isIssuer = option.isIssuerOption();
        assertThat(isIssuer).isTrue();
    }

    @Test
    public void testGetScenarioFactorKeys() {
        EmbeddedFullCallOption option = new EmbeddedFullCallOption(100.0,
             new EuropeanOptionStyle(LocalDate.of(2020, 5, 17), 0), false);

        assertThat(option.getScenarioFactorKeys()).isEmpty();
    }

    private static Stream<Arguments> getExerciseArgsProvider()  {
        OptionStyle american1 = new AmericanOptionStyle(LocalDate.of(2020, 5, 17), LocalDate.of(2025, 5, 17), 0);

        return Stream.of(
            //           date,                      price, style,     pv,    strategy,
            //           original, current, exercised, cash, notional
            Arguments.of(LocalDate.of(2023, 5, 17), 100.0, american1, 102.0, ExerciseStrategy.OPTIMAL,
                         100.0,    100.0,   true,      100.0, 100.0),  // in-the-money call.
            Arguments.of(LocalDate.of(2023, 5, 17), 100.0, american1, 98.0,  ExerciseStrategy.OPTIMAL,
                         100.0,    100.0,   false,       0.0,   0.0),  // out-of-the-money call
            Arguments.of(LocalDate.of(2023, 5, 17), 101.0, american1, 102.0, ExerciseStrategy.OPTIMAL,
                         100.0,    100.0,   true,      101.0, 100.0),  // in-the-money premium call
            Arguments.of(LocalDate.of(2023, 5, 17), 101.0, american1, 100.5, ExerciseStrategy.OPTIMAL,
                         100.0,    100.0,   false,       0.0,   0.0),  // out-of-the-money premium call
            Arguments.of(LocalDate.of(2023, 5, 17), 100.0, american1, 102.0, ExerciseStrategy.NEVER,
                         100.0,    100.0,   false,       0.0,   0.0),  // in-the-money call, strategy=never
            Arguments.of(LocalDate.of(2023, 5, 17), 100.0, american1, 98.0,  ExerciseStrategy.ALWAYS,
                         100.0,    100.0,   true,      100.0, 100.0)   // out-of-the-money call, strategy=always
        );
    }

    @ParameterizedTest
    @MethodSource("getExerciseArgsProvider")
    public void testIsExercised(final LocalDate date, final double price, final OptionStyle style, final double pv,
            final ExerciseStrategy strategy, final double originalNotional, final double currentNotional,
            final boolean expectedIsExercised, final double cashAmount, final double notionalAmount) {

        EmbeddedFullCallOption option = new EmbeddedFullCallOption(price, style, false);
        boolean actualIsExercised = option.isExercised(pv, strategy, originalNotional, currentNotional,
                Scenario.empty());
        assertThat(actualIsExercised).isEqualTo(expectedIsExercised);

        EmbeddedFullCallOption defeasedOption = new EmbeddedFullCallOption(price, style, true);
        boolean defeasedIsExercised = defeasedOption.isExercised(pv, strategy, originalNotional, currentNotional,
                Scenario.empty());
        assertThat(defeasedIsExercised).isFalse();
    }

    @ParameterizedTest
    @MethodSource("getExerciseArgsProvider")
    public void testGetCashflowOnExercise(final LocalDate date, final double price, final OptionStyle style,
            final double pv, final ExerciseStrategy strategy, final double originalNotional,
            final double currentNotional, final boolean expectedIsExercised, final double cashAmount,
            final double notionalAmount) {

        final EmbeddedFullCallOption option = new EmbeddedFullCallOption(price, style, false);
        if (expectedIsExercised) {
            final Cashflow payment = option.getCashflowOnExercise(date, strategy, originalNotional, currentNotional,
                    Scenario.empty());
            assertThat(payment).isInstanceOf(FullPrincipalPayment.class);
            assertThat(payment.getDate()).isEqualTo(date);
            assertThat(payment.getCashAmount(Scenario.empty(), currentNotional)).isEqualTo(cashAmount);
            assertThat(payment.getNotionalAmount(Scenario.empty(), currentNotional)).isEqualTo(notionalAmount);
        }
    }

    @ParameterizedTest
    @MethodSource("getConstructorArgsProvider")
    public void testIsRemaining(final double price, final boolean isDefeased, final OptionStyle style) {
        EmbeddedFullCallOption option = new EmbeddedFullCallOption(price, style, isDefeased);

        final LocalDate lastNoticeDate = style.getLastNoticeDate();
        if (isDefeased) {
            assertThat(option.isRemaining(lastNoticeDate)).isFalse();
            assertThat(option.isRemaining(lastNoticeDate.plusDays(1))).isFalse();
        } else {
            assertThat(option.isRemaining(lastNoticeDate)).isTrue();
            assertThat(option.isRemaining(lastNoticeDate.plusDays(1))).isFalse();
        }
    }

    @ParameterizedTest(name = "initial = {0}, expiry = {1}, trade = {2}, expiration = {3}")
    @MethodSource("com.soliscode.quant.option.style.AmericanOptionStyleTest#getExerciseDatesProvider")
    public void testGetAmericanExerciseDates(final LocalDate initialExerciseDate, final LocalDate expirationDate,
            final LocalDate tradeDate, final List<LocalDate> expectedExerciseDates) {
        AmericanOptionStyle style = new AmericanOptionStyle(initialExerciseDate, expirationDate, 30);
        EmbeddedOption option = new EmbeddedFullCallOption(100.0, style, false);

        List<LocalDate> actualExerciseDates = option.getExerciseDates(tradeDate);
        assertThat(actualExerciseDates).containsExactlyElementsOf(expectedExerciseDates);
    }

    @ParameterizedTest(name = "initial = {0}, expiry = {1}, trade = {2}, expiration = {3}")
    @MethodSource("com.soliscode.quant.option.style.EuropeanOptionStyleTest#getExerciseDatesProvider")
    public void testGetEuropeanExerciseDates(final LocalDate expirationDate, final int noticeDays,
            final LocalDate tradeDate, final List<LocalDate> expectedExerciseDates) {
        EuropeanOptionStyle style = new EuropeanOptionStyle(expirationDate, noticeDays);
        EmbeddedOption option = new EmbeddedFullCallOption(100.0, style, false);

        List<LocalDate> actualExerciseDates = option.getExerciseDates(tradeDate);
        assertThat(actualExerciseDates).containsExactlyElementsOf(expectedExerciseDates);
    }

    @ParameterizedTest(name = "initial = {0}, expiry = {1}, trade = {2}, expiration = {3}")
    @MethodSource("com.soliscode.quant.option.style.BermudanOptionStyleTest#getExerciseDatesProvider")
    public void testGetExerciseDates(final List<LocalDate> exerciseDates, final int noticeDays,
            final LocalDate tradeDate, final List<LocalDate> expectedExerciseDates) {
        BermudanOptionStyle style = new BermudanOptionStyle(exerciseDates, noticeDays);
        EmbeddedOption option = new EmbeddedFullCallOption(100.0, style, false);

        List<LocalDate> actualExerciseDates = option.getExerciseDates(tradeDate);
        assertThat(actualExerciseDates).containsExactlyElementsOf(expectedExerciseDates);
    }

    @ParameterizedTest(name = "initial = {0}, expiry = {1}, trade = {2}, start = {3}, end = {4}, evals = {5}")
    @MethodSource("com.soliscode.quant.option.style.AmericanOptionStyleTest#getEvaluationsForModelTestData")
    public void testGetEvaluationsForModel(final LocalDate initialExerciseDate, final LocalDate expirationDate,
            final LocalDate tradeDate, final List<LocalDate> modelDates, final List<LocalDate> evalDates) {

        AmericanOptionStyle style = new AmericanOptionStyle(initialExerciseDate, expirationDate, 30);
        EmbeddedOption option = new EmbeddedFullCallOption(100.0, style, false);

        List<EmbeddedOptionEval> expectedEvals = evalDates.stream()
                .map(d -> new EmbeddedOptionEval(d, option))
                .collect(Collectors.toList());
        List<EmbeddedOptionEval> actualEvals = option.getEvaluationsForModel(tradeDate, modelDates);
        assertThat(actualEvals).containsExactlyElementsOf(expectedEvals);
    }

    @Test
    public void testMinimalBuilder() {
        FixedCouponBond bond = FixedCouponBond.builder()
                .setAnnualRate(0.05)
                .setMaturityDate(LocalDate.of(2025, 5, 17))
                .setFirstSettleDate(FIRST_SETTLE_DATE)
                .addFullCallOption()
                    .setAmericanOptionStyle()
                        .setInitialExerciseDate(LocalDate.of(2020, 5, 17))
                        .setNoticeDays(10)
                        .done()
                    .done()
                .build();

        EmbeddedFullCallOption option = (EmbeddedFullCallOption) bond.getOptions().get(0);
        assertThat(option.getPrice()).isEqualTo(100.0);
        assertThat(option.getExerciseStyle().getInitialExerciseDate()).isEqualTo(LocalDate.of(2020, 5, 17));
        assertThat(option.getExerciseStyle().getExpirationDate()).isEqualTo(LocalDate.of(2025, 5, 17));
        assertThat(option.getNoticeDays()).isEqualTo(10);
        assertThat(option.isDefeased()).isFalse();
    }

    @Test
    public void testMaximalBuilder() {

        double price = 102.0;
        boolean isDefeased = false;
        AmericanOptionStyle style = new AmericanOptionStyle(LocalDate.of(2020, 5, 17),
                LocalDate.of(2024, 5, 17), 10);

        FixedCouponBond bond = FixedCouponBond.builder()
                .setAnnualRate(0.05)
                .setMaturityDate(LocalDate.of(2025, 5, 17))
                .setFirstSettleDate(FIRST_SETTLE_DATE)
                .addFullCallOption()
                    .setPrice(price)
                    .setAmericanOptionStyle()
                        .setInitialExerciseDate(style.getInitialExerciseDate())
                        .setExpirationDate(style.getExpirationDate())
                        .setNoticeDays(style.getNoticeDays())
                        .done()
                    .setIsDefeased(isDefeased)
                    .done()
                .build();

        EmbeddedFullCallOption option = (EmbeddedFullCallOption) bond.getOptions().get(0);
        assertThat(option.getPrice()).isEqualTo(price);
        assertThat(option.getExerciseStyle()).isEqualTo(style);
        assertThat(option.isDefeased()).isEqualTo(isDefeased);
    }

    @Test
    public void testThrowsForIncompleteBuilder() {
        assertThrows(IncompleteBuilderException.class, () -> {
            FixedCouponBond.builder()
                .setAnnualRate(0.05)
                .setMaturityDate(LocalDate.of(2025, 5, 17))
                .setFirstSettleDate(FIRST_SETTLE_DATE)
                .addFullCallOption()
                    .done()
                .build();
        });
    }
}
