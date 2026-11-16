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
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

import org.jspecify.annotations.Nullable;

/// An immutable series of values by date, in ascending date order with at most one value at each date. Its values
/// are of any type; for `double` values, [DoubleDateSeries] holds them as primitives.
///
/// The dates are held as sorted epoch days in a `long[]` and the values in an array, both copied when the series is
/// built, so nothing given to the builder or to [#copyOf(Map)] can add, remove or replace a value afterwards. The
/// series is as immutable as its values: it does not copy the values themselves. A lookup by date is a binary search
/// over the epoch days and allocates nothing.
///
/// @param <T> the type of the values.
public final class DateSeries<T> {

    private static final DateSeries<?> EMPTY = new DateSeries<>(new long[0], new Object[0]);

    private final long[] days;
    private final Object[] values;

    private DateSeries(final long[] daysArg, final Object[] valuesArg) {
        this.days = daysArg;
        this.values = valuesArg;
    }

    /// The empty series.
    ///
    /// @param <T> the type of the values.
    /// @return a series with no values.
    @SuppressWarnings("unchecked") // the empty series holds no value of any type
    public static <T> DateSeries<T> empty() {
        return (DateSeries<T>) EMPTY;
    }

    /// A series holding a copy of the values of a map, in date order whatever the map's order.
    ///
    /// @param <T> the type of the values.
    /// @param values the values by date.
    /// @return the series.
    /// @throws NullPointerException if `values`, one of its dates or one of its values is null.
    public static <T> DateSeries<T> copyOf(final Map<LocalDate, ? extends T> values) {
        Objects.requireNonNull(values, "values");
        final Builder<T> builder = builder();
        for (final Map.Entry<LocalDate, ? extends T> entry : values.entrySet()) {
            builder.add(entry.getKey(), entry.getValue());
        }
        return builder.build();
    }

    /// A builder for a series.
    ///
    /// @param <T> the type of the values.
    /// @return a new, empty builder.
    public static <T> Builder<T> builder() {
        return new Builder<>();
    }

    /// The number of values in the series.
    ///
    /// @return the number of values.
    public int size() {
        return days.length;
    }

    /// Whether the series has no values.
    ///
    /// @return `true` if the series is empty.
    public boolean isEmpty() {
        return days.length == 0;
    }

    /// The date at an index, in ascending date order.
    ///
    /// @param index the index, from `0` to `size() - 1`.
    /// @return the date.
    /// @throws IndexOutOfBoundsException if `index` is out of range.
    public LocalDate dateAt(final int index) {
        return LocalDate.ofEpochDay(days[Objects.checkIndex(index, days.length)]);
    }

    /// The value at an index, in ascending date order.
    ///
    /// @param index the index, from `0` to `size() - 1`.
    /// @return the value.
    /// @throws IndexOutOfBoundsException if `index` is out of range.
    @SuppressWarnings("unchecked") // the builder stores only values of type T
    public T valueAt(final int index) {
        return (T) values[Objects.checkIndex(index, values.length)];
    }

    /// The dates of the series, in ascending order.
    ///
    /// @return an unmodifiable list of the dates.
    public List<LocalDate> dates() {
        final LocalDate[] dates = new LocalDate[days.length];
        for (int i = 0; i < days.length; i++) {
            dates[i] = LocalDate.ofEpochDay(days[i]);
        }
        return List.of(dates);
    }

    /// The index of a date in the series.
    ///
    /// @param date the date.
    /// @return its index, or `-1` if the series has no value at `date`.
    public int indexOf(final LocalDate date) {
        return EpochDays.indexOf(days, date);
    }

    /// The index of the latest date on or before a date.
    ///
    /// @param date the date.
    /// @return the index, or `-1` if the series is empty or every date in it is after `date`.
    public int floorIndex(final LocalDate date) {
        return EpochDays.floorIndex(days, date);
    }

    /// The value at a date.
    ///
    /// @param date the date.
    /// @return the value, or `null` if the series has no value at `date`.
    public @Nullable T get(final LocalDate date) {
        final int index = EpochDays.indexOf(days, date);
        return index < 0 ? null : valueAt(index);
    }

    /// The value at the latest date on or before a date: each value holds until the next.
    ///
    /// @param date the date.
    /// @return the value.
    /// @throws IllegalArgumentException if the series is empty or `date` is before its first date.
    public T stepValue(final LocalDate date) {
        final int index = EpochDays.floorIndex(days, date);
        if (index < 0) {
            throw new IllegalArgumentException("date: " + date + " is before the first date of the series, "
                + "or the series is empty");
        }
        return valueAt(index);
    }

    /// Two series are equal when they have the same dates and equal values at each.
    @Override
    public boolean equals(final @Nullable Object other) {
        return other instanceof DateSeries<?> series
            && Arrays.equals(days, series.days) && Arrays.equals(values, series.values);
    }

    @Override
    public int hashCode() {
        return 31 * Arrays.hashCode(days) + Arrays.hashCode(values);
    }

    @Override
    public String toString() {
        final StringBuilder text = new StringBuilder("{");
        for (int i = 0; i < days.length; i++) {
            text.append(i == 0 ? "" : ", ").append(LocalDate.ofEpochDay(days[i])).append('=').append(values[i]);
        }
        return text.append('}').toString();
    }

    /// A builder for a [DateSeries]. The values may be added in any order; the series holds them in date order. A
    /// builder is mutable and not safe for use from several threads; the series it builds is immutable.
    ///
    /// @param <T> the type of the values.
    public static final class Builder<T> {

        private final TreeMap<LocalDate, T> values;

        private Builder() {
            this.values = new TreeMap<>();
        }

        private Builder(final Builder<T> other) {
            this.values = new TreeMap<>(other.values);
        }

        /// Adds a value at a date.
        ///
        /// @param date the date.
        /// @param value the value.
        /// @return this builder.
        /// @throws NullPointerException if `date` or `value` is null.
        /// @throws IllegalArgumentException if a value was already added at `date`.
        public Builder<T> add(final LocalDate date, final T value) {
            Objects.requireNonNull(date, "date");
            Objects.requireNonNull(value, "value");
            if (values.putIfAbsent(date, value) != null) {
                throw EpochDays.duplicate(date);
            }
            return this;
        }

        /// Whether a value has been added at a date.
        ///
        /// @param date the date.
        /// @return `true` if the builder has a value at `date`.
        public boolean contains(final LocalDate date) {
            return values.containsKey(date);
        }

        /// A copy of this builder, which later changes to either do not reach.
        ///
        /// @return the copy.
        public Builder<T> copy() {
            return new Builder<>(this);
        }

        /// Builds the series from a copy of the values added so far.
        ///
        /// @return the series.
        public DateSeries<T> build() {
            if (values.isEmpty()) {
                return empty();
            }
            final long[] days = new long[values.size()];
            final Object[] array = new Object[values.size()];
            int i = 0;
            for (final Map.Entry<LocalDate, T> entry : values.entrySet()) {
                days[i] = entry.getKey().toEpochDay();
                array[i++] = entry.getValue();
            }
            return new DateSeries<>(days, array);
        }
    }
}
