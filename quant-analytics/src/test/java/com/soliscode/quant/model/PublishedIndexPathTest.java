/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.SortedMap;
import java.util.TreeMap;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.terms.Linkers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

/// The two index paths of the library (F-002 design section 2.4). The expected levels are worked by hand.
@DisplayName("A path of published index levels")
class PublishedIndexPathTest {

    private static final double EXACT = 1e-12;
    private static final Symbol<IndexPath> CPI = Symbol.of("TEST CPI", IndexPath.class);
    private static final YearMonth JANUARY = YearMonth.of(2025, 1);

    private static PublishedIndexPath year() {
        final Map<YearMonth, Double> levels = new TreeMap<>();
        for (int i = 0; i <= 12; i++) {
            levels.put(JANUARY.plusMonths(i), 100.0 + i);
        }
        return PublishedIndexPath.of(CPI, levels);
    }

    @Test
    @DisplayName("gives the month published, and nothing for another")
    void published() {
        final PublishedIndexPath path = year();

        assertThat(path.getLevel(YearMonth.of(2025, 4))).isEqualTo(103.0);
        assertThat(path.getLastPublishedMonth()).isEqualTo(YearMonth.of(2026, 1));
        assertThat(path.getAtDate(LocalDate.of(2025, 4, 30))).isEqualTo(103.0);
        assertThatExceptionOfType(MissingFactorException.class)
                .isThrownBy(() -> path.getLevel(YearMonth.of(2026, 2)))
                .withMessageContaining("TEST CPI").withMessageContaining("2026-02");
        assertThatExceptionOfType(MissingFactorException.class)
                .isThrownBy(() -> path.withAnnualGrowth(0.02).getLevel(YearMonth.of(2024, 12)));
    }

    @Test
    @DisplayName("grows from the last month published")
    void growth() {
        final PublishedIndexPath path = year().withAnnualGrowth(0.21);

        assertThat(path.getLevel(YearMonth.of(2026, 7))).isCloseTo(112.0 * 1.1, within(EXACT));
        assertThat(path.getLevel(YearMonth.of(2027, 1))).isCloseTo(112.0 * 1.21, within(EXACT));
        assertThat(path.getLastPublishedMonth()).isEqualTo(YearMonth.of(2026, 1));
    }

    @Test
    @DisplayName("keeps a gap in what was published")
    void gap() {
        final PublishedIndexPath quarterly = PublishedIndexPath.of(CPI, Map.of(YearMonth.of(2025, 3), 100.0,
                YearMonth.of(2025, 6), 101.0)).withAnnualGrowth(0.02);

        assertThatExceptionOfType(MissingFactorException.class)
                .isThrownBy(() -> quarterly.getLevel(YearMonth.of(2025, 5)));
    }

    @Test
    @DisplayName("estimates a month missed by the growth of the year before, and counts it as known")
    void estimate() {
        final PublishedIndexPath one = year().withEstimate(YearMonth.of(2026, 2));
        final PublishedIndexPath two = one.withEstimate(YearMonth.of(2026, 3));

        // 31 CFR 356 Appendix B, I.B.4, with the last level 112 and 100 a year before it.
        assertThat(one.getLevel(YearMonth.of(2026, 2))).isCloseTo(112.0 * Math.pow(1.12, 1.0 / 12.0), within(EXACT));
        assertThat(two.getLevel(YearMonth.of(2026, 3))).isCloseTo(112.0 * Math.pow(1.12, 2.0 / 12.0), within(EXACT));
        assertThat(two.getLastPublishedMonth()).isEqualTo(YearMonth.of(2026, 3));
        assertThat(one.withAnnualGrowth(0.21).getLevel(YearMonth.of(2026, 8)))
                .isCloseTo(112.0 * Math.pow(1.12, 1.0 / 12.0) * 1.1, within(EXACT));
    }

    @Test
    @DisplayName("refuses an estimate of a month it has, or that its rule cannot give")
    void refusedEstimate() {
        assertThatIllegalArgumentException().isThrownBy(() -> year().withEstimate(JANUARY))
                .withMessageStartingWith("month");
        assertThatIllegalArgumentException().isThrownBy(() -> year().withEstimate(JANUARY.minusMonths(1)))
                .withMessageStartingWith("month");
        assertThatIllegalArgumentException().isThrownBy(() -> year().withEstimate(YearMonth.of(2026, 2))
                .withEstimate(YearMonth.of(2026, 2))).withMessageStartingWith("month");
        assertThatIllegalArgumentException().isThrownBy(() -> PublishedIndexPath.of(CPI, Map.of(JANUARY, 100.0))
                .withEstimate(JANUARY.plusMonths(1))).withMessageStartingWith("month").withMessageContaining("2024-01");
    }

    @Test
    @DisplayName("refuses levels that are none, and a growth that leaves nothing")
    void refused() {
        assertThatIllegalArgumentException().isThrownBy(() -> PublishedIndexPath.of(CPI, Map.of()))
                .withMessageStartingWith("levels");
        assertThatIllegalArgumentException().isThrownBy(() -> PublishedIndexPath.of(CPI, Map.of(JANUARY, 0.0)))
                .withMessageStartingWith("levels");
        assertThatIllegalArgumentException().isThrownBy(() -> PublishedIndexPath.of(CPI,
                Map.of(JANUARY, Double.POSITIVE_INFINITY))).withMessageStartingWith("levels");
        assertThatIllegalArgumentException().isThrownBy(() -> year().withAnnualGrowth(-1.0))
                .withMessageStartingWith("annualGrowth");
        assertThatIllegalArgumentException().isThrownBy(() -> year().withAnnualGrowth(Double.POSITIVE_INFINITY))
                .withMessageStartingWith("annualGrowth");
        assertThatIllegalArgumentException().isThrownBy(() -> new PublishedIndexPath(CPI, year().levels(),
                new TreeMap<>(Map.of(JANUARY, 100.0)), OptionalDouble.empty())).withMessageStartingWith("estimates");
    }

    @Test
    @DisplayName("of days has each day's value, and its months end on their last day")
    void daily() {
        final Map<LocalDate, Double> values = new TreeMap<>();
        LocalDate.of(2025, 8, 20).datesUntil(LocalDate.of(2025, 9, 16))
                .forEach(date -> values.put(date, date.getDayOfMonth() + 1.0));
        final DailyIndexPath path = DailyIndexPath.of(CPI, values);

        assertThat(path.getAtDate(LocalDate.of(2025, 9, 15))).isEqualTo(16.0);
        assertThat(path.getLevel(YearMonth.of(2025, 8))).isEqualTo(32.0);
        assertThat(path.getLastPublishedMonth()).isEqualTo(YearMonth.of(2025, 8));
        assertThatExceptionOfType(MissingFactorException.class)
                .isThrownBy(() -> path.getAtDate(LocalDate.of(2025, 9, 16))).withMessageContaining("2025-09-16");
        assertThat(path.withAnnualGrowth(0.1).getAtDate(LocalDate.of(2026, 9, 15))).isCloseTo(17.6, within(EXACT));
        assertThat(path.withAnnualGrowth(0.1).getLastPublishedMonth()).isEqualTo(YearMonth.of(2025, 8));
        assertThatExceptionOfType(MissingFactorException.class)
                .isThrownBy(() -> path.withAnnualGrowth(0.1).getAtDate(LocalDate.of(2025, 8, 19)));
    }

    @Test
    @DisplayName("of part of one month has no complete month, and no level for the month before")
    void noCompleteMonth() {
        final Map<LocalDate, Double> values = new TreeMap<>();
        LocalDate.of(2025, 9, 1).datesUntil(LocalDate.of(2025, 9, 16)).forEach(date -> values.put(date, 8.0));
        final DailyIndexPath path = DailyIndexPath.of(CPI, values);

        assertThat(path.getLastPublishedMonth()).isEqualTo(YearMonth.of(2025, 8));
        assertThatExceptionOfType(MissingFactorException.class)
                .isThrownBy(() -> path.getLevel(YearMonth.of(2025, 8)));
    }

    @Test
    @DisplayName("of days refuses what the monthly one does")
    void dailyRefused() {
        final LocalDate day = LocalDate.of(2025, 9, 1);
        assertThatIllegalArgumentException().isThrownBy(() -> DailyIndexPath.of(CPI, Map.of()))
                .withMessageStartingWith("values");
        assertThatIllegalArgumentException().isThrownBy(() -> DailyIndexPath.of(CPI, Map.of(day, -1.0)))
                .withMessageStartingWith("values");
        assertThatIllegalArgumentException().isThrownBy(() -> DailyIndexPath.of(CPI, Map.of(day, 1.0))
                .withAnnualGrowth(-2.0)).withMessageStartingWith("annualGrowth");
    }

    @Test
    @DisplayName("is in order of date, whatever order the map given has")
    void reverseOrder() {
        final SortedMap<YearMonth, Double> months = new TreeMap<>(Comparator.reverseOrder());
        months.put(YearMonth.of(2026, 1), 100.0);
        months.put(YearMonth.of(2026, 2), 110.0);
        final PublishedIndexPath monthly = new PublishedIndexPath(Linkers.INDEX, months, new TreeMap<>(),
                OptionalDouble.of(0.0));
        final SortedMap<LocalDate, Double> days = new TreeMap<>(Comparator.reverseOrder());
        days.put(LocalDate.of(2026, 1, 31), 100.0);
        days.put(LocalDate.of(2026, 2, 28), 110.0);
        final DailyIndexPath daily = new DailyIndexPath(Linkers.INDEX, days, OptionalDouble.of(0.0));

        assertThat(monthly.getLastPublishedMonth()).isEqualTo(YearMonth.of(2026, 2));
        assertThat(monthly.getLevel(YearMonth.of(2026, 3))).isEqualTo(110.0);
        assertThat(daily.getLastPublishedMonth()).isEqualTo(YearMonth.of(2026, 2));
        assertThat(daily.getAtDate(LocalDate.of(2026, 3, 31))).isEqualTo(110.0);
    }

    @Test
    @DisplayName("refuses a growth that projects nothing, or without bound, naming it")
    void unusableProjection() {
        final PublishedIndexPath monthly = PublishedIndexPath.of(CPI, Map.of(YearMonth.of(2026, 1), 100.0));
        final DailyIndexPath daily = DailyIndexPath.of(CPI, Map.of(LocalDate.of(2026, 1, 31), 100.0));
        for (final double growth : new double[] {1e200, -1.0 + 1e-16}) {
            assertThatIllegalArgumentException().isThrownBy(() -> monthly.withAnnualGrowth(growth)
                    .getLevel(YearMonth.of(2056, 1))).withMessageStartingWith("annualGrowth");
            assertThatIllegalArgumentException().isThrownBy(() -> daily.withAnnualGrowth(growth)
                    .getAtDate(LocalDate.of(2056, 1, 31))).withMessageStartingWith("annualGrowth");
        }
    }
}
