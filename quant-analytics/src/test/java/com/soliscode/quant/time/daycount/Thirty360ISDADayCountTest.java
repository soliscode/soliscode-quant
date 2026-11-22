/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.daycount;

import java.time.LocalDate;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Test for Thirty360ISDADayCount")
public final class Thirty360ISDADayCountTest {

    // Many of these test cases are taken from calculation examples found at
    // https://www.isda.org/2008/12/22/30-360-day-count-conventions/

    /** The singleton day counter instance to use for the tests. */
    private DayCount counter = DayCounts.THIRTY_360_ISDA;

    /** The tolerance to use for the year fraction in the tests. */
    private double tol = 0.00000001;

    public static Stream<Arguments> dateRangeProviderNoFebruaryEndDates() {
        return Stream.of(
                // ------- | Start Date ----- | EndDate -------- | Days|YearFraction |
                Arguments.of(date(2006, 8, 20), date(2007, 2, 20), 180, 0.5),
                Arguments.of(date(2007, 2, 20), date(2007, 8, 20), 180, 0.5),
                Arguments.of(date(2007, 8, 20), date(2008, 2, 20), 180, 0.5),
                Arguments.of(date(2008, 2, 20), date(2008, 8, 20), 180, 0.5),
                Arguments.of(date(2008, 8, 20), date(2009, 2, 20), 180, 0.5),
                Arguments.of(date(2009, 2, 20), date(2009, 8, 20), 180, 0.5));
    }

    public static Stream<Arguments> dateRangeProviderWithoutFebruaryEndDates() {
        return Stream.of(
                // ------- | Start Date ----- | EndDate -------- | Days|YearFraction |
                Arguments.of(date(2006, 8, 31), date(2007, 2, 28), 178, 0.49444444),
                Arguments.of(date(2007, 2, 28), date(2007, 8, 31), 183, 0.50833333),
                Arguments.of(date(2007, 8, 31), date(2008, 2, 29), 179, 0.49722222),
                Arguments.of(date(2008, 2, 29), date(2008, 8, 31), 182, 0.50555555),
                Arguments.of(date(2008, 8, 31), date(2009, 2, 28), 178, 0.49444444),
                Arguments.of(date(2009, 2, 28), date(2009, 8, 31), 183, 0.50833333));
    }

    public static Stream<Arguments> dateRangeProviderForMiscellaneousDates() {
        return Stream.of(
                // ------- | Start Date ----- | EndDate -------- | Days|YearFraction |
                Arguments.of(date(2006, 1, 31), date(2006, 2, 28), 28, 0.07777777),
                Arguments.of(date(2006, 1, 30), date(2006, 2, 28), 28, 0.07777777),
                Arguments.of(date(2006, 2, 28), date(2006, 3, 3), 5, 0.01388888),
                Arguments.of(date(2006, 2, 14), date(2006, 2, 28), 14, 0.03888888),
                Arguments.of(date(2006, 9, 30), date(2006, 10, 31), 30, 0.08333333),
                Arguments.of(date(2006, 10, 31), date(2006, 11, 28), 28, 0.07777777),
                Arguments.of(date(2007, 8, 31), date(2008, 2, 28), 178, 0.49444444),
                Arguments.of(date(2008, 2, 28), date(2008, 8, 28), 180, 0.50000000),
                Arguments.of(date(2008, 2, 28), date(2008, 8, 30), 182, 0.50555555),
                Arguments.of(date(2008, 2, 28), date(2008, 8, 31), 183, 0.50833333),
                Arguments.of(date(2007, 2, 26), date(2008, 2, 28), 362, 1.00555555),
                Arguments.of(date(2007, 2, 26), date(2008, 2, 29), 363, 1.00833333),
                Arguments.of(date(2008, 2, 29), date(2009, 2, 28), 359, 0.99722222),
                Arguments.of(date(2008, 2, 28), date(2008, 3, 30), 32, 0.08888888),
                Arguments.of(date(2008, 2, 28), date(2008, 3, 31), 33, 0.09166666));
    }

    @Test
    @DisplayName("Test hash code generation")
    public void testHashCode() {
        assertThat(counter.hashCode()).isEqualTo(counter.hashCode());
        assertThat(counter.hashCode()).isNotEqualTo(DayCounts.ACTUAL_ACTUAL_ISDA.hashCode());
        assertThat(counter.hashCode()).isNotEqualTo(DayCounts.THIRTY_360_PSA.hashCode());
    }

    @DisplayName("handles date ranges that do not include the last day of February")
    @ParameterizedTest(name = "for calculation period [{0},{1}")
    @MethodSource("dateRangeProviderNoFebruaryEndDates")
    public void testDaysBetweenWithNoEndOfFebruaryDates(final LocalDate firstDate, final LocalDate secondDate,
            final int days, final double yearFraction) {
        assertEquals(days, counter.daysBetween(firstDate, secondDate), tol);
        assertEquals(-days, counter.daysBetween(secondDate, firstDate), tol);
    }

    @DisplayName("handles date ranges that do include the last day of February")
    @ParameterizedTest(name = "for calculation period [{0},{1}]")
    @MethodSource("dateRangeProviderWithoutFebruaryEndDates")
    public void testDaysBetweenDatesIncludingFebruaryDates(final LocalDate firstDate, final LocalDate secondDate,
            final int days, final double yearFraction) {
        assertEquals(days, counter.daysBetween(firstDate, secondDate), tol);
        assertEquals(-days, counter.daysBetween(secondDate, firstDate), tol);
    }

    @DisplayName("handles date ranges that do include various miscellaneous dates")
    @ParameterizedTest(name = "for calculation period [{0},{1}]")
    @MethodSource("dateRangeProviderForMiscellaneousDates")
    public void testDaysBetweenDatesForMiscellaneousDates(final LocalDate firstDate, final LocalDate secondDate,
            final int days, final double yearFraction) {
        assertEquals(days, counter.daysBetween(firstDate, secondDate), tol);
        assertEquals(-days, counter.daysBetween(secondDate, firstDate), tol);
    }

    @DisplayName("handles date ranges that do not include the last day of February")
    @ParameterizedTest(name = "for calculation period [{0},{1}]")
    @MethodSource("dateRangeProviderNoFebruaryEndDates")
    void tesdtYearFractionWithoutEndOfFebruaryDates(final LocalDate firstDate, final LocalDate secondDate,
            final int days, final double yearFraction) {
        assertEquals(yearFraction, counter.yearFraction(firstDate, secondDate), tol);
        assertEquals(yearFraction, counter.yearFraction(firstDate, secondDate, firstDate, secondDate), tol);
    }

    @DisplayName("handles date ranges that do include the last day of February")
    @ParameterizedTest(name = "for calculation period [{0},{1}]")
    @MethodSource("dateRangeProviderWithoutFebruaryEndDates")
    void tesdtYearFractionWithEndOfFebruaryDates(final LocalDate firstDate, final LocalDate secondDate, final int days,
            final double yearFraction) {
        assertEquals(yearFraction, counter.yearFraction(firstDate, secondDate), tol);
        assertEquals(yearFraction, counter.yearFraction(firstDate, secondDate, firstDate, secondDate), tol);
    }

    @DisplayName("handles date ranges that do include various miscellaneous dates")
    @ParameterizedTest(name = "for calculation period [{0},{1}]")
    @MethodSource("dateRangeProviderForMiscellaneousDates")
    public void testYearFractionDatesForMiscellaneousDates(final LocalDate firstDate, final LocalDate secondDate,
            final int days, final double yearFraction) {
        assertEquals(yearFraction, counter.yearFraction(firstDate, secondDate), tol);
        assertEquals(yearFraction, counter.yearFraction(firstDate, secondDate, firstDate, secondDate), tol);
    }

    @ParameterizedTest(name = " {0} + {3} = {1}")
    @MethodSource("dateRangeProviderNoFebruaryEndDates")
    public void testAddYearFractionForNoFebruaryEndDates(final LocalDate firstDate, final LocalDate secondDate,
            final int days, final double yearFraction) {
        assertThat(counter.addYearFraction(firstDate, yearFraction)).isEqualTo(secondDate);
    }

    // it should "always return exact period lengths for a regular periodic cashflow
    // schedule" in {
    // val bond = MunicipalFixedCouponBond.builder
    // .firstSettleDate(LocalDate.of(2020,4,1))
    // .maturityDate(LocalDate.of(2024,4,1))
    // .couponRate(0.05)
    // .build

    // val counter = DayCounter.Thirty360
    // val regularPeriodYears = bond.couponFrequency.yearFraction
    // val cashflows = bond.cashflows.allCoupons
    // cashflows.foreach( cp => {
    // val periodYears = counter.yearFraction(cp.accrualStartDate,
    // cp.accrualEndDate)
    // assert(periodYears === regularPeriodYears +- 0.000001)

    // // It seems like this property does not hold for the 30/360 day count
    // convention
    // if (false) {
    // for (d <- cp.accrualStartDate.datesUntil(cp.accrualEndDate).toScala(Sequence) ) {
    // val firstSegmentYears = counter.yearFraction(cp.accrualStartDate, d)
    // val secondSegmentYears = counter.yearFraction(d, cp.accrualEndDate)
    // assert(firstSegmentYears + secondSegmentYears === regularPeriodYears +-
    // 0.000001, s" for $d in [${cp.accrualStartDate}, ${cp.accrualEndDate}]")
    // }
    // }
    // })
    // }
}
