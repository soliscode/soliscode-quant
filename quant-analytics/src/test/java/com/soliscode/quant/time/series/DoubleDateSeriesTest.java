/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */


package com.soliscode.quant.time.series;

import java.lang.management.ManagementFactory;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/// [DoubleDateSeries]: date order, copies, the step and linear lookups, and the values it refuses (#33).
///
/// The expected values are worked by hand. The series holds 2% on 1 January 2024, 3% on 11 January and 5% on
/// 31 January, so the linear value on 6 January is 2% + 5/10 of (3% − 2%) = 2.5%, and on 16 January 3% + 5/20 of
/// (5% − 3%) = 3.5%.
@DisplayName("Tests for DoubleDateSeries")
public class DoubleDateSeriesTest {

    private static final double TOLERANCE = 1e-15;

    private static final LocalDate JAN_1 = LocalDate.of(2024, 1, 1);
    private static final LocalDate JAN_11 = LocalDate.of(2024, 1, 11);
    private static final LocalDate JAN_31 = LocalDate.of(2024, 1, 31);

    private static DoubleDateSeries series() {
        // Added out of order: the series holds them in date order.
        return DoubleDateSeries.builder().add(JAN_31, 0.05).add(JAN_1, 0.02).add(JAN_11, 0.03).build();
    }

    @Test
    @DisplayName("the series holds its values in date order whatever order they were added in")
    void dateOrder() {
        DoubleDateSeries series = series();
        assertThat(series.size()).isEqualTo(3);
        assertThat(series.dates()).containsExactly(JAN_1, JAN_11, JAN_31);
        assertThat(series.valueAt(0)).isEqualTo(0.02);
        assertThat(series.valueAt(1)).isEqualTo(0.03);
        assertThat(series.valueAt(2)).isEqualTo(0.05);
        assertThat(series.dateAt(2)).isEqualTo(JAN_31);
        assertThat(series.indexOf(JAN_11)).isEqualTo(1);
        assertThat(series.indexOf(JAN_11.plusDays(1))).isEqualTo(-1);
    }

    @Test
    @DisplayName("the step value is the value at the latest date on or before the date, refused before the first")
    void stepValue() {
        DoubleDateSeries series = series();
        assertThat(series.stepValue(JAN_1)).isEqualTo(0.02);
        assertThat(series.stepValue(JAN_11.minusDays(1))).isEqualTo(0.02);
        assertThat(series.stepValue(JAN_11)).isEqualTo(0.03);
        assertThat(series.stepValue(JAN_31.plusYears(1))).isEqualTo(0.05);
        assertThat(series.floorIndex(JAN_1.minusDays(1))).isEqualTo(-1);
        assertThatIllegalArgumentException().isThrownBy(() -> series.stepValue(JAN_1.minusDays(1)))
            .withMessageStartingWith("date: 2023-12-31");
        assertThatIllegalArgumentException().isThrownBy(() -> DoubleDateSeries.empty().stepValue(JAN_1))
            .withMessageStartingWith("date: ");
    }

    @Test
    @DisplayName("the linear value interpolates in days between the bracketing dates, refused outside them")
    void linearValue() {
        DoubleDateSeries series = series();
        assertThat(series.linearValue(JAN_11)).isEqualTo(0.03);
        assertThat(series.linearValue(LocalDate.of(2024, 1, 6))).isCloseTo(0.025, within(TOLERANCE));
        assertThat(series.linearValue(LocalDate.of(2024, 1, 16))).isCloseTo(0.035, within(TOLERANCE));
        assertThatIllegalArgumentException().isThrownBy(() -> series.linearValue(JAN_1.minusDays(1)))
            .withMessageStartingWith("date: ");
        assertThatIllegalArgumentException().isThrownBy(() -> series.linearValue(JAN_31.plusDays(1)))
            .withMessageStartingWith("date: ");
    }

    @Test
    @DisplayName("a built series does not change when its builder, or the map it was copied from, changes")
    void copiedOnConstruction() {
        DoubleDateSeries.Builder builder = DoubleDateSeries.builder().add(JAN_1, 0.02);
        DoubleDateSeries built = builder.build();
        DoubleDateSeries.Builder copy = builder.copy().add(JAN_31, 0.05);
        builder.add(JAN_11, 0.03);
        assertThat(built.dates()).containsExactly(JAN_1);
        assertThat(copy.build().dates()).containsExactly(JAN_1, JAN_31);
        assertThat(builder.build().dates()).containsExactly(JAN_1, JAN_11);

        Map<LocalDate, Double> values = new TreeMap<>(Comparator.reverseOrder());
        values.put(JAN_1, 0.02);
        values.put(JAN_11, 0.03);
        DoubleDateSeries copied = DoubleDateSeries.copyOf(values);
        values.put(JAN_11, 0.99);
        values.put(JAN_31, 0.05);
        assertThat(copied.dates()).containsExactly(JAN_1, JAN_11);
        assertThat(copied.stepValue(JAN_31)).isEqualTo(0.03);
    }

    @Test
    @DisplayName("the builder refuses a second value at a date, a value that is not finite, and a null date")
    void refusals() {
        DoubleDateSeries.Builder builder = DoubleDateSeries.builder().add(JAN_1, 0.02);
        assertThatIllegalArgumentException().isThrownBy(() -> builder.add(JAN_1, 0.03))
            .withMessage("date: a value was already added at 2024-01-01");
        assertThatIllegalArgumentException().isThrownBy(() -> builder.add(JAN_11, Double.NaN))
            .withMessageStartingWith("value: NaN");
        assertThatIllegalArgumentException().isThrownBy(() -> builder.add(JAN_11, Double.POSITIVE_INFINITY))
            .withMessageStartingWith("value: Infinity");
        assertThatNullPointerException().isThrownBy(() -> builder.add(null, 0.02)).withMessage("date");
        assertThat(builder.contains(JAN_1)).isTrue();
        assertThat(builder.contains(JAN_11)).isFalse();
    }

    @Test
    @DisplayName("series with the same dates and values are equal, and an empty one is empty")
    void equalityAndEmpty() {
        assertThat(series()).isEqualTo(series()).hasSameHashCodeAs(series());
        assertThat(series()).isNotEqualTo(DoubleDateSeries.builder().add(JAN_1, 0.02).build());
        assertThat(series()).hasToString("{2024-01-01=0.02, 2024-01-11=0.03, 2024-01-31=0.05}");
        assertThat(DoubleDateSeries.empty().isEmpty()).isTrue();
        assertThat(DoubleDateSeries.builder().build()).isEqualTo(DoubleDateSeries.empty());
        assertThat(series().isEmpty()).isFalse();
    }

    @Test
    @DisplayName("a lookup allocates nothing")
    void lookupAllocatesNothing() {
        DoubleDateSeries series = series();
        LocalDate[] dates = new LocalDate[31];
        for (int i = 0; i < dates.length; i++) {
            dates[i] = JAN_1.plusDays(i);
        }
        com.sun.management.ThreadMXBean threads = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        assumeTrue(threads.isThreadAllocatedMemorySupported() && threads.isThreadAllocatedMemoryEnabled(),
            "the JVM measures each thread's allocation");
        double sum = lookups(series, dates);
        long before = threads.getCurrentThreadAllocatedBytes();
        sum += lookups(series, dates);
        long allocated = threads.getCurrentThreadAllocatedBytes() - before;
        // 200,000 lookups. A boxed Double or a mapped view for each would be more than a megabyte; the bound leaves
        // room for the measurement itself.
        assertThat(allocated).isLessThan(1_024L);
        assertThat(sum).isPositive();
    }

    private static double lookups(final DoubleDateSeries series, final LocalDate[] dates) {
        double sum = 0.0;
        for (int i = 0; i < 100_000; i++) {
            sum += series.stepValue(dates[i % dates.length]) + series.linearValue(dates[i % dates.length]);
        }
        return sum;
    }
}
