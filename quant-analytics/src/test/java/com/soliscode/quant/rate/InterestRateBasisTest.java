/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashSet;
import java.util.stream.Stream;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCount;
import com.soliscode.quant.time.daycount.DayCounts;

import static com.soliscode.quant.TestDataUtils.productStream;
import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Test the InterestRateBasis class")
class InterestRateBasisTest implements RateDataProvider {

    private static final double TOLERANCE = 0.000001;

    public static Stream<Arguments> basisArgumentProvider() {
        return productStream(DayCounts.VALUES, CompoundingMethod.VALUES, Arrays.asList(Frequency.values()));
    }

    @ParameterizedTest(name = "test constructor for day count: {0},  compounding: {1}, and frequency: {2}")
    @MethodSource("com.soliscode.quant.rate.InterestRateBasisTest#basisArgumentProvider")
    void testFieldConstructor(final DayCount dayCount, final Compounding compounding, final Frequency frequency) {
        InterestRateBasis basis = new InterestRateBasis(dayCount, compounding, frequency);
        assertEquals(dayCount, basis.getDayCount());
        assertEquals(compounding, basis.getCompounding());
        assertEquals(frequency, basis.getFrequency());
    }

    @Test
    void testEquals() {
        InterestRateBasis basis = new InterestRateBasis(DayCounts.THIRTY_360_ISDA, CompoundingMethod.PERIODIC,
                Frequency.SEMIANNUAL);
        assertEquals(basis,
                new InterestRateBasis(DayCounts.THIRTY_360_ISDA, CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL));

        assertNotEquals(basis,
                new InterestRateBasis(DayCounts.ACTUAL_ACTUAL_ISDA, CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL));
        assertNotEquals(basis,
                new InterestRateBasis(DayCounts.THIRTY_360_ISDA, CompoundingMethod.SIMPLE, Frequency.SEMIANNUAL));
        assertNotEquals(basis,
                new InterestRateBasis(DayCounts.THIRTY_360_ISDA, CompoundingMethod.PERIODIC, Frequency.ANNUAL));

        assertNotEquals(basis, new String("Not a InterestRateBasis"));
    }

    @Test
    @DisplayName("test hashCode() for day count: {0},  compounding: {1}, and frequency: {2}")
    void testHashCode() {
        HashSet<InterestRateBasis> bases = new HashSet<>();
        for (final Arguments args : basisArgumentProvider().toList()) {
            DayCount dayCount = (DayCount) args.get()[0];
            Compounding compounding = (Compounding) args.get()[1];
            Frequency frequency = (Frequency) args.get()[2];
            InterestRateBasis basis = new InterestRateBasis(dayCount, compounding, frequency);

            assertThat(bases).doesNotContain(basis);
            bases.add(basis);
            assertThat(bases).contains(basis);
        }
    }

    @ParameterizedTest(name = "test toString() for day count: {0},  compounding: {1}, and frequency: {2}")
    @MethodSource("com.soliscode.quant.rate.InterestRateBasisTest#basisArgumentProvider")
    void testToString(final DayCount dayCount, final Compounding compounding, final Frequency frequency) {
        String basisString = new InterestRateBasis(dayCount, compounding, frequency).toString();
        assertTrue(basisString.contains(dayCount.toString()),
                "\"" + basisString + "\" does not contain \"" + dayCount + "\"");
    }

    @DisplayName(" for the compoundFactorMethod")
    @Nested
    class CompoundFactorTest {

        @ParameterizedTest(name = "it uses the arguments correctly")
        @MethodSource("com.soliscode.quant.rate.InterestRateBasisTest#basisArgumentProvider")
        void testBasisUsesArgumentsCorrectly(final DayCount dayCount, final Compounding compounding,
                final Frequency frequency) {
            LocalDate firstDate = date(2006, 8, 31);
            LocalDate secondDate = date(2007, 2, 28);
            double rate = 1.5;
            InterestRateBasis basis = new InterestRateBasis(dayCount, compounding, frequency);
            double yearFraction = dayCount.yearFraction(firstDate, secondDate);

            assertEquals(compounding.compoundFactor(rate, yearFraction, frequency),
                    basis.compoundFactor(rate, date(2006, 8, 31), date(2007, 2, 28)), 0.001);
        }
    }

    public static Stream<Arguments> withFrequencyArgumentProvider() {
        return productStream(DayCounts.VALUES, CompoundingMethod.VALUES, Arrays.asList(Frequency.values()),
                Arrays.asList(Frequency.values()));
    }

    @ParameterizedTest(name = "test withFrequency for day count: {0},  compounding: {1}, and frequency: {2} -> {3}")
    @MethodSource("com.soliscode.quant.rate.InterestRateBasisTest#withFrequencyArgumentProvider")
    void testWithFrequency(final DayCount dayCount, final Compounding compounding, final Frequency oldFrequency,
            final Frequency newFrequency) {
        InterestRateBasis oldBasis = new InterestRateBasis(dayCount, compounding, oldFrequency);
        InterestRateBasis newBasis = oldBasis.withFrequency(newFrequency);

        assertEquals(dayCount, newBasis.getDayCount());
        assertEquals(compounding, newBasis.getCompounding());
        assertEquals(newFrequency, newBasis.getFrequency());
    }

    public static Stream<Arguments> withDayCountArgumentProvider() {
        return productStream(DayCounts.VALUES, DayCounts.VALUES, CompoundingMethod.VALUES,
                Arrays.asList(Frequency.values()));
    }

    @ParameterizedTest(name = "test withDayCount for day count: {0} -> {1}, compounding: {2}, and frequency {3}")
    @MethodSource("com.soliscode.quant.rate.InterestRateBasisTest#withDayCountArgumentProvider")
    void testWithDayCount(final DayCount oldDayCount, final DayCount newDayCount, final Compounding compounding,
            final Frequency frequency) {
        InterestRateBasis oldBasis = new InterestRateBasis(oldDayCount, compounding, frequency);
        InterestRateBasis newBasis = oldBasis.withDayCount(newDayCount);

        assertEquals(newDayCount, newBasis.getDayCount());
        assertEquals(compounding, newBasis.getCompounding());
        assertEquals(frequency, newBasis.getFrequency());
    }

    public static Stream<Arguments> withCompoundingArgumentProvider() {
        return productStream(DayCounts.VALUES, CompoundingMethod.VALUES, CompoundingMethod.VALUES,
                Arrays.asList(Frequency.values()));
    }

    @ParameterizedTest(name = "test withCompounding for day count: {0}, compounding: {1} -> {2}, and frequency {3}")
    @MethodSource("com.soliscode.quant.rate.InterestRateBasisTest#withCompoundingArgumentProvider")
    void testWithCompounding(final DayCount dayCount, final Compounding oldCompounding,
            final Compounding newCompounding, final Frequency frequency) {
        InterestRateBasis oldBasis = new InterestRateBasis(dayCount, oldCompounding, frequency);
        InterestRateBasis newBasis = oldBasis.withCompounding(newCompounding);

        assertEquals(dayCount, newBasis.getDayCount());
        assertEquals(newCompounding, newBasis.getCompounding());
        assertEquals(frequency, newBasis.getFrequency());
    }

    @ParameterizedTest(name = "{0}, {3}: compoundFactor[{1}, {2}] = {4}")
    @MethodSource("rateTestCaseProvider")
    public void testCompoundFactor(@ArgumentsToRateData final RateData data) {
        InterestRateBasis basis = new InterestRateBasis(DayCounts.DEFAULT, data.getCompounding(),
                data.getFrequency());
        assertThat(basis.compoundFactor(data.getRate(), data.getYears()))
                .isCloseTo(data.getCompoundFactor(), within(TOLERANCE));
    }

    @ParameterizedTest(name = "{0}, {3}, {2} years: compoundFactor[{1}, LocalDate, LocalDate] = {4}")
    @MethodSource("rateTestCaseProvider")
    public void testCompoundFactorForDates(@ArgumentsToRateData final RateData data) {
        InterestRateBasis basis = new InterestRateBasis(DayCounts.DEFAULT, data.getCompounding(),
                data.getFrequency());
        LocalDate currentDate = LocalDate.of(2023, 5, 1);
        LocalDate futureDate = DayCounts.DEFAULT.addYearFraction(currentDate, data.getYears());

        assertThat(basis.compoundFactor(data.getRate(), currentDate, futureDate))
                .isCloseTo(data.getCompoundFactor(), within(TOLERANCE));
    }

    @ParameterizedTest(name = "{0}, {3}: compoundFactor[{1}, {2}] = {4}")
    @MethodSource("rateTestCaseProvider")
    public void testCompoundFactorDerivatives(@ArgumentsToRateData final RateData data) {
        InterestRateBasis basis = new InterestRateBasis(DayCounts.DEFAULT, data.getCompounding(),
                data.getFrequency());
        DerivativeStructure rateD = new DSFactory(1, 2).variable(0, data.getRate());
        DerivativeStructure cfD = basis.compoundFactor(rateD, data.getYears());

        assertThat(cfD.getValue()).isCloseTo(data.getCompoundFactor(), within(TOLERANCE));
        assertThat(cfD.getPartialDerivative(1)).isCloseTo(data.getdCFdR(), within(TOLERANCE));
        assertThat(cfD.getPartialDerivative(2)).isCloseTo(data.getD2CFdR2(), within(TOLERANCE));
    }

    @ParameterizedTest(name = "{0}, {3}: compoundFactor[{1}, {2}] = {4}")
    @MethodSource("rateTestCaseProvider")
    public void testCompoundFactorDerivativesForDates(@ArgumentsToRateData final RateData data) {
        InterestRateBasis basis = new InterestRateBasis(DayCounts.DEFAULT, data.getCompounding(),
                data.getFrequency());
        LocalDate currentDate = LocalDate.of(2023, 5, 1);
        LocalDate futureDate = DayCounts.DEFAULT.addYearFraction(currentDate, data.getYears());

        DerivativeStructure rateD = new DSFactory(1, 2).variable(0, data.getRate());
        DerivativeStructure cfD = basis.compoundFactor(rateD, currentDate, futureDate);

        assertThat(cfD.getValue()).isCloseTo(data.getCompoundFactor(), within(TOLERANCE));
        assertThat(cfD.getPartialDerivative(1)).isCloseTo(data.getdCFdR(), within(TOLERANCE));
        assertThat(cfD.getPartialDerivative(2)).isCloseTo(data.getD2CFdR2(), within(TOLERANCE));
    }

    @ParameterizedTest(name = "{0}, {3}: accrualFactor[{1}, {2}] = {4}")
    @MethodSource("rateTestCaseProvider")
    public void testAccrualFactor(@ArgumentsToRateData final RateData data) {
        InterestRateBasis basis = new InterestRateBasis(DayCounts.DEFAULT, data.getCompounding(),
                data.getFrequency());
        assertThat(basis.accrualFactor(data.getRate(), data.getYears()))
                .isCloseTo(data.getAccrualFactor(), within(TOLERANCE));
    }

    @ParameterizedTest(name = "{0}, {3}, {2} years: accrualFactor[{1}, LocalDate, LocalDate] = {4}")
    @MethodSource("rateTestCaseProvider")
    public void testAccrualFactorForDates(@ArgumentsToRateData final RateData data) {
        InterestRateBasis basis = new InterestRateBasis(DayCounts.DEFAULT, data.getCompounding(),
                data.getFrequency());
        LocalDate currentDate = LocalDate.of(2023, 5, 1);
        LocalDate futureDate = DayCounts.DEFAULT.addYearFraction(currentDate, data.getYears());

        assertThat(basis.accrualFactor(data.getRate(), currentDate, futureDate))
                .isCloseTo(data.getAccrualFactor(), within(TOLERANCE));
    }

    @ParameterizedTest(name = "{0}, {3}: accrualFactor[{1}, {2}] = {4}")
    @MethodSource("rateTestCaseProvider")
    public void testAccrualFactorDerivatives(@ArgumentsToRateData final RateData data) {
        InterestRateBasis basis = new InterestRateBasis(DayCounts.DEFAULT, data.getCompounding(),
                data.getFrequency());
        DerivativeStructure rateD = new DSFactory(1, 2).variable(0, data.getRate());
        DerivativeStructure afD = basis.accrualFactor(rateD, data.getYears());

        assertThat(afD.getValue()).isCloseTo(data.getAccrualFactor(), within(TOLERANCE));
        assertThat(afD.getPartialDerivative(1)).isCloseTo(data.getdAFdR(), within(TOLERANCE));
        assertThat(afD.getPartialDerivative(2)).isCloseTo(data.getd2AFdR2(), within(TOLERANCE));
    }

    @ParameterizedTest(name = "{0}, {3} accrualFactor[{1}, {2}] = {4}")
    @MethodSource("rateTestCaseProvider")
    public void testAccrualFactorDerivativesForDates(@ArgumentsToRateData final RateData data) {
        InterestRateBasis basis = new InterestRateBasis(DayCounts.DEFAULT, data.getCompounding(),
                data.getFrequency());
        LocalDate currentDate = LocalDate.of(2023, 5, 1);
        LocalDate futureDate = DayCounts.DEFAULT.addYearFraction(currentDate, data.getYears());

        DerivativeStructure rateD = new DSFactory(1, 2).variable(0, data.getRate());
        DerivativeStructure afD = basis.accrualFactor(rateD, currentDate, futureDate);

        assertThat(afD.getValue()).isCloseTo(data.getAccrualFactor(), within(TOLERANCE));
        assertThat(afD.getPartialDerivative(1)).isCloseTo(data.getdAFdR(), within(TOLERANCE));
        assertThat(afD.getPartialDerivative(2)).isCloseTo(data.getd2AFdR2(), within(TOLERANCE));
    }

    @ParameterizedTest(name = "{0}, {3}: discountFactor[{1}, {2}] = {4}")
    @MethodSource("rateTestCaseProvider")
    public void testDiscountFactor(@ArgumentsToRateData final RateData data) {
        InterestRateBasis basis = new InterestRateBasis(DayCounts.DEFAULT, data.getCompounding(),
                data.getFrequency());
        assertThat(basis.discountFactor(data.getRate(), data.getYears()))
                .isCloseTo(data.getDiscountFactor(), within(TOLERANCE));
    }

    @ParameterizedTest(name = "{0}, {3}, {2} years: accrualFactor[{1}, LocalDate, LocalDate] = {4}")
    @MethodSource("rateTestCaseProvider")
    public void testDiscountFactorForDates(@ArgumentsToRateData final RateData data) {
        InterestRateBasis basis = new InterestRateBasis(DayCounts.DEFAULT, data.getCompounding(),
                data.getFrequency());
        LocalDate currentDate = LocalDate.of(2023, 5, 1);
        LocalDate futureDate = DayCounts.DEFAULT.addYearFraction(currentDate, data.getYears());

        assertThat(basis.discountFactor(data.getRate(), currentDate, futureDate))
                .isCloseTo(data.getDiscountFactor(), within(TOLERANCE));
    }

    @ParameterizedTest(name = "{0}, {3}: accrualFactor[{1}, {2}] = {4}")
    @MethodSource("rateTestCaseProvider")
    public void testDiscountFactorDerivatives(@ArgumentsToRateData final RateData data) {
        InterestRateBasis basis = new InterestRateBasis(DayCounts.DEFAULT, data.getCompounding(),
                data.getFrequency());
        DerivativeStructure rateD = new DSFactory(1, 2).variable(0, data.getRate());
        DerivativeStructure afD = basis.discountFactor(rateD, data.getYears());

        assertThat(afD.getValue()).isCloseTo(data.getDiscountFactor(), within(TOLERANCE));
        assertThat(afD.getPartialDerivative(1)).isCloseTo(data.getdDFdR(), within(TOLERANCE));
        assertThat(afD.getPartialDerivative(2)).isCloseTo(data.getD2DFdR2(), within(TOLERANCE));
    }

    @ParameterizedTest(name = "{0}, {3} accrualFactor[{1}, {2}] = {4}")
    @MethodSource("rateTestCaseProvider")
    public void testDiscountFactorDerivativesForDates(@ArgumentsToRateData final RateData data) {
        InterestRateBasis basis = new InterestRateBasis(DayCounts.DEFAULT, data.getCompounding(),
                data.getFrequency());
        LocalDate currentDate = LocalDate.of(2023, 5, 1);
        LocalDate futureDate = DayCounts.DEFAULT.addYearFraction(currentDate, data.getYears());

        DerivativeStructure rateD = new DSFactory(1, 2).variable(0, data.getRate());
        DerivativeStructure afD = basis.discountFactor(rateD, currentDate, futureDate);

        assertThat(afD.getValue()).isCloseTo(data.getDiscountFactor(), within(TOLERANCE));
        assertThat(afD.getPartialDerivative(1)).isCloseTo(data.getdDFdR(), within(TOLERANCE));
        assertThat(afD.getPartialDerivative(2)).isCloseTo(data.getD2DFdR2(), within(TOLERANCE));
    }

    @ParameterizedTest(name = "{0}, {4}: compoundFactor[{1}, {2}] = {3}")
    @MethodSource("invertibleRateTestCaseProvider")
    public void testImpliedRate(@ArgumentsToRateData final RateData data) {
        InterestRateBasis basis = new InterestRateBasis(DayCounts.DEFAULT, data.getCompounding(),
                data.getFrequency());
        assertThat(basis.impliedRate(data.getCompoundFactor(), data.getYears()))
                .isCloseTo(data.getRate(), within(TOLERANCE));
    }

    @ParameterizedTest(name = "{0}, {4}, {2} years: compoundFactor[{1}, LocalDate, LocalDate] = {3}")
    @MethodSource("invertibleRateTestCaseProvider")
    public void testImpliedRateForDates(@ArgumentsToRateData final RateData data) {
        InterestRateBasis basis = new InterestRateBasis(DayCounts.DEFAULT, data.getCompounding(),
                data.getFrequency());
        LocalDate currentDate = LocalDate.of(2023, 5, 1);
        LocalDate futureDate = DayCounts.DEFAULT.addYearFraction(currentDate, data.getYears());

        assertThat(basis.impliedRate(data.getCompoundFactor(), currentDate, futureDate))
                .isCloseTo(data.getRate(), within(TOLERANCE));
    }
}
