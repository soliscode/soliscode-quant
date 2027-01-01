/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model;

import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.Comparator;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.SortedMap;
import java.util.TreeMap;

import org.jspecify.annotations.Nullable;

/// The published levels of a monthly index, with a constant growth after them if the caller gives one (F-002 design
/// section 2.4). A quarterly index has the level of each quarter under the quarter's last month.
///
/// A month that has no level is a [MissingFactorException]: one after the last known where no growth is given, and one
/// left out before it.
///
/// @param index        the symbol of the index, which an exception for a missing month names.
/// @param levels       the levels published, by the month each is for.
/// @param estimates    the levels of months that the publisher missed ([#withEstimate(YearMonth)]). They count as
///                     known.
/// @param annualGrowth the growth a year after the last known month, as a decimal, or empty for no projection.
public record PublishedIndexPath(Symbol<IndexPath> index, SortedMap<YearMonth, Double> levels,
        SortedMap<YearMonth, Double> estimates, OptionalDouble annualGrowth) implements IndexPath {

    private static final int MONTHS = 12;

    /// Checks the parts, and copies the maps in order of month, whatever order they have.
    ///
    /// @param index        the symbol of the index.
    /// @param levels       the levels published, by month.
    /// @param estimates    the levels of months that the publisher missed.
    /// @param annualGrowth the growth a year after the last known month, or empty.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `levels` if there are none or one is not positive and finite,
    ///         `estimates` if one is not or is of a month that has been published, or `annualGrowth` if it is not
    ///         finite and above -1.
    public PublishedIndexPath {
        Objects.requireNonNull(index, "index");
        levels = copy(levels, "levels");
        estimates = copy(estimates, "estimates");
        Objects.requireNonNull(annualGrowth, "annualGrowth");
        if (levels.isEmpty()) {
            throw new IllegalArgumentException("levels must hold at least one month");
        }
        for (final YearMonth month : estimates.keySet()) {
            if (levels.containsKey(month)) {
                throw new IllegalArgumentException("estimates: the level of " + month + " is published");
            }
        }
        requireGrowth(annualGrowth);
    }

    /// Returns the path of the levels published, with no projection after them.
    ///
    /// @param index  the symbol of the index.
    /// @param levels the levels, by the month each is for.
    /// @return the path.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `levels` if there are none, or one is not positive and finite.
    public static PublishedIndexPath of(final Symbol<IndexPath> index, final Map<YearMonth, Double> levels) {
        return new PublishedIndexPath(index, new TreeMap<>(Objects.requireNonNull(levels, "levels")), new TreeMap<>(),
                OptionalDouble.empty());
    }

    /// Returns this path with a constant growth after the last known month: the level n months after it is its level
    /// times (1 + g)^(n/12).
    ///
    /// @param growth the growth a year, as a decimal: 0.02 is 2%.
    /// @return the path.
    /// @throws IllegalArgumentException naming `annualGrowth` if it is not finite and above -1.
    public PublishedIndexPath withAnnualGrowth(final double growth) {
        return new PublishedIndexPath(index, levels, estimates, OptionalDouble.of(growth));
    }

    /// Returns this path with the level of a month that the publisher missed, by the rule that the United States,
    /// Germany and Italy have for it (31 CFR 356 Appendix B, I.B.4): with M the month and N the months to it from the
    /// last published before it, I(M-N) times [I(M-N)/I(M-N-12)]^(N/12). It is never based on another estimate. It
    /// stands once made, as the rule says, so a level published later is not used.
    ///
    /// @param month the month missed.
    /// @return the path.
    /// @throws NullPointerException if `month` is `null`.
    /// @throws IllegalArgumentException naming `month` if it has a level already, or the rule needs the level of a
    ///         month that was not published.
    public PublishedIndexPath withEstimate(final YearMonth month) {
        Objects.requireNonNull(month, "month");
        if (levels.containsKey(month) || estimates.containsKey(month)) {
            throw new IllegalArgumentException("month: " + month + " has a level already");
        }
        final SortedMap<YearMonth, Double> before = levels.headMap(month);
        if (before.isEmpty()) {
            throw new IllegalArgumentException("month: no level is published before " + month);
        }
        final YearMonth last = before.lastKey();
        final Double yearBefore = levels.get(last.minusMonths(MONTHS));
        if (yearBefore == null) {
            throw new IllegalArgumentException("month: the estimate of " + month + " needs the level of "
                    + last.minusMonths(MONTHS) + ", which is not published");
        }
        final double level = getLevel(last);
        final TreeMap<YearMonth, Double> more = new TreeMap<>(estimates);
        more.put(month, level * Math.pow(level / yearBefore, ChronoUnit.MONTHS.between(last, month) / (double) MONTHS));
        return new PublishedIndexPath(index, levels, more, annualGrowth);
    }

    /// Returns the level of a month.
    ///
    /// @param month the month.
    /// @return the level, positive and finite.
    /// @throws MissingFactorException if the month has no level.
    /// @throws IllegalArgumentException naming `annualGrowth` if it projects a level that is 0 or infinite.
    @Override
    public double getLevel(final YearMonth month) {
        final Double known = known(month);
        if (known != null) {
            return known;
        }
        final YearMonth last = getLastPublishedMonth();
        if (annualGrowth.isEmpty() || !month.isAfter(last)) {
            throw new MissingFactorException(index, "it has no level for " + month);
        }
        final double lastLevel = Objects.requireNonNull(known(last));
        final double level = lastLevel * Math.pow(1.0 + annualGrowth.getAsDouble(),
                ChronoUnit.MONTHS.between(last, month) / (double) MONTHS);
        requireLevel(level, month, "annualGrowth");
        return level;
    }

    /// Returns the last month whose level is known: published, or estimated by the publisher's rule.
    ///
    /// @return the month.
    @Override
    public YearMonth getLastPublishedMonth() {
        final YearMonth published = levels.lastKey();
        return estimates.isEmpty() || estimates.lastKey().isBefore(published) ? published : estimates.lastKey();
    }

    private @Nullable Double known(final YearMonth month) {
        final Double published = levels.get(month);
        return published != null ? published : estimates.get(month);
    }

    private static SortedMap<YearMonth, Double> copy(final SortedMap<YearMonth, Double> given, final String name) {
        // A new TreeMap of a SortedMap would keep its order, which may not be that of the dates.
        final TreeMap<YearMonth, Double> copy = new TreeMap<>(Comparator.naturalOrder());
        copy.putAll(Objects.requireNonNull(given, name));
        copy.forEach((month, level) -> requireLevel(level, month, name));
        return Collections.unmodifiableSortedMap(copy);
    }

    /// Refuses a level that is not positive and finite.
    static void requireLevel(final double level, final Object date, final String name) {
        if (!(level > 0.0) || Double.isInfinite(level)) {
            throw new IllegalArgumentException(name + ": the level of " + date + " must be positive and finite: "
                    + level);
        }
    }

    /// Refuses a growth that leaves nothing, or is no number.
    static void requireGrowth(final OptionalDouble annualGrowth) {
        if (annualGrowth.isPresent()
                && (!(annualGrowth.getAsDouble() > -1.0) || Double.isInfinite(annualGrowth.getAsDouble()))) {
            throw new IllegalArgumentException("annualGrowth must be finite and above -1: "
                    + annualGrowth.getAsDouble());
        }
    }
}
