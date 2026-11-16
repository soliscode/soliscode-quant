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

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/// [DateSeries]: date order, copies, the step lookup and the values it refuses (#33).
@DisplayName("Tests for DateSeries")
public class DateSeriesTest {

    private static final LocalDate JAN_1 = LocalDate.of(2024, 1, 1);
    private static final LocalDate JAN_11 = LocalDate.of(2024, 1, 11);
    private static final LocalDate JAN_31 = LocalDate.of(2024, 1, 31);

    private static DateSeries<String> series() {
        return DateSeries.<String>builder().add(JAN_31, "c").add(JAN_1, "a").add(JAN_11, "b").build();
    }

    @Test
    @DisplayName("the series holds its values in date order whatever order they were added in")
    void dateOrder() {
        DateSeries<String> series = series();
        assertThat(series.size()).isEqualTo(3);
        assertThat(series.dates()).containsExactly(JAN_1, JAN_11, JAN_31);
        assertThat(series.valueAt(0)).isEqualTo("a");
        assertThat(series.valueAt(2)).isEqualTo("c");
        assertThat(series.dateAt(1)).isEqualTo(JAN_11);
        assertThat(series.get(JAN_11)).isEqualTo("b");
        assertThat(series.get(JAN_11.plusDays(1))).isNull();
        assertThat(series.indexOf(JAN_31)).isEqualTo(2);
    }

    @Test
    @DisplayName("the step value is the value at the latest date on or before the date, refused before the first")
    void stepValue() {
        DateSeries<String> series = series();
        assertThat(series.stepValue(JAN_11.minusDays(1))).isEqualTo("a");
        assertThat(series.stepValue(JAN_11)).isEqualTo("b");
        assertThat(series.stepValue(JAN_31.plusDays(1))).isEqualTo("c");
        assertThat(series.floorIndex(JAN_31.minusDays(1))).isEqualTo(1);
        assertThatIllegalArgumentException().isThrownBy(() -> series.stepValue(JAN_1.minusDays(1)))
            .withMessageStartingWith("date: 2023-12-31");
        assertThatIllegalArgumentException().isThrownBy(() -> DateSeries.empty().stepValue(JAN_1))
            .withMessageStartingWith("date: ");
    }

    @Test
    @DisplayName("a built series does not change when its builder, or the map it was copied from, changes")
    void copiedOnConstruction() {
        DateSeries.Builder<List<String>> builder = DateSeries.builder();
        DateSeries<List<String>> built = builder.add(JAN_1, List.of("a")).build();
        builder.add(JAN_11, List.of("b"));
        assertThat(built.dates()).containsExactly(JAN_1);

        Map<LocalDate, String> values = new HashMap<>(Map.of(JAN_11, "b", JAN_1, "a"));
        DateSeries<String> copied = DateSeries.copyOf(values);
        values.put(JAN_1, "z");
        values.put(JAN_31, "c");
        assertThat(copied.dates()).containsExactly(JAN_1, JAN_11);
        assertThat(copied.get(JAN_1)).isEqualTo("a");
    }

    @Test
    @DisplayName("the series does not copy its values: it is as immutable as they are")
    void valuesAreNotCopied() {
        List<String> mutable = new ArrayList<>(List.of("a"));
        DateSeries<List<String>> series = DateSeries.<List<String>>builder().add(JAN_1, mutable).build();
        assertThat(series.valueAt(0)).isSameAs(mutable);
    }

    @Test
    @DisplayName("the builder refuses a second value at a date, and a null date or value")
    void refusals() {
        DateSeries.Builder<String> builder = DateSeries.<String>builder().add(JAN_1, "a");
        assertThatIllegalArgumentException().isThrownBy(() -> builder.add(JAN_1, "b"))
            .withMessage("date: a value was already added at 2024-01-01");
        assertThatNullPointerException().isThrownBy(() -> builder.add(null, "b")).withMessage("date");
        assertThatNullPointerException().isThrownBy(() -> builder.add(JAN_11, null)).withMessage("value");
        Map<LocalDate, String> withNull = new HashMap<>();
        withNull.put(JAN_1, null);
        assertThatNullPointerException().isThrownBy(() -> DateSeries.copyOf(withNull)).withMessage("value");
        assertThat(builder.copy().contains(JAN_1)).isTrue();
    }

    @Test
    @DisplayName("series with the same dates and values are equal")
    void equality() {
        assertThat(series()).isEqualTo(series()).hasSameHashCodeAs(series());
        assertThat(series()).isNotEqualTo(DateSeries.<String>builder().add(JAN_1, "a").build());
        assertThat(series()).hasToString("{2024-01-01=a, 2024-01-11=b, 2024-01-31=c}");
        assertThat(DateSeries.<String>builder().build().isEmpty()).isTrue();
    }
}
