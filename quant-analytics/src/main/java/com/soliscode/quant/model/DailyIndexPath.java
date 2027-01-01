/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.SortedMap;
import java.util.TreeMap;

/// The published values of a unit of account that has one each day, such as Mexico's UDI, with a constant growth after
/// them if the caller gives one (F-002 design section 2.4).
///
/// A day that has no value is a [MissingFactorException]: one after the last published where no growth is given, and
/// one left out before it.
///
/// @param index        the symbol of the unit, which an exception for a missing day names.
/// @param values       the values published, by day.
/// @param annualGrowth the growth a year after the last day published, as a decimal, or empty for no projection.
public record DailyIndexPath(Symbol<IndexPath> index, SortedMap<LocalDate, Double> values,
        OptionalDouble annualGrowth) implements IndexPath {

    private static final double DAYS_IN_YEAR = 365.0;

    /// Checks the parts, and copies the map in order of day, whatever order it has.
    ///
    /// @param index        the symbol of the unit.
    /// @param values       the values published, by day.
    /// @param annualGrowth the growth a year after the last day published, or empty.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `values` if there are none or one is not positive and finite, or
    ///         `annualGrowth` if it is not finite and above -1.
    public DailyIndexPath {
        Objects.requireNonNull(index, "index");
        final TreeMap<LocalDate, Double> copy = new TreeMap<>(Comparator.naturalOrder());
        copy.putAll(Objects.requireNonNull(values, "values"));
        Objects.requireNonNull(annualGrowth, "annualGrowth");
        if (copy.isEmpty()) {
            throw new IllegalArgumentException("values must hold at least one day");
        }
        copy.forEach((date, value) -> PublishedIndexPath.requireLevel(value, date, "values"));
        PublishedIndexPath.requireGrowth(annualGrowth);
        values = Collections.unmodifiableSortedMap(copy);
    }

    /// Returns the path of the values published, with no projection after them.
    ///
    /// @param index  the symbol of the unit.
    /// @param values the values, by day.
    /// @return the path.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `values` if there are none, or one is not positive and finite.
    public static DailyIndexPath of(final Symbol<IndexPath> index, final Map<LocalDate, Double> values) {
        return new DailyIndexPath(index, new TreeMap<>(Objects.requireNonNull(values, "values")),
                OptionalDouble.empty());
    }

    /// Returns this path with a constant growth after the last day published: the value n days after it is its value
    /// times (1 + g)^(n/365).
    ///
    /// @param growth the growth a year, as a decimal: 0.04 is 4%.
    /// @return the path.
    /// @throws IllegalArgumentException naming `annualGrowth` if it is not finite and above -1.
    public DailyIndexPath withAnnualGrowth(final double growth) {
        return new DailyIndexPath(index, values, OptionalDouble.of(growth));
    }

    /// Returns the value of a day.
    ///
    /// @param date the day.
    /// @return the value, positive and finite.
    /// @throws MissingFactorException if the day has no value.
    /// @throws IllegalArgumentException naming `annualGrowth` if it projects a value that is 0 or infinite.
    @Override
    public Double getAtDate(final LocalDate date) {
        final Double published = values.get(date);
        if (published != null) {
            return published;
        }
        final LocalDate last = values.lastKey();
        if (annualGrowth.isEmpty() || !date.isAfter(last)) {
            throw new MissingFactorException(index, date);
        }
        final double value = Objects.requireNonNull(values.get(last)) * Math.pow(1.0 + annualGrowth.getAsDouble(),
                ChronoUnit.DAYS.between(last, date) / DAYS_IN_YEAR);
        PublishedIndexPath.requireLevel(value, date, "annualGrowth");
        return value;
    }

    /// Returns the value on the month's last day.
    ///
    /// @param month the month.
    /// @return the value.
    /// @throws MissingFactorException if the path has none for that day.
    @Override
    public double getLevel(final YearMonth month) {
        return getAtDate(month.atEndOfMonth());
    }

    /// Returns the last month whose last day is published. Where no month's is, it is the month before the first day
    /// published, so that no month counts as complete.
    ///
    /// @return the month.
    @Override
    public YearMonth getLastPublishedMonth() {
        for (final LocalDate date : values.reversed().keySet()) {
            final YearMonth month = YearMonth.from(date);
            if (date.equals(month.atEndOfMonth())) {
                return month;
            }
        }
        return YearMonth.from(values.firstKey()).minusMonths(1);
    }
}
