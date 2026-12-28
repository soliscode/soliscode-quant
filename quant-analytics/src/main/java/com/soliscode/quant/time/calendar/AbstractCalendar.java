/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.jspecify.annotations.Nullable;

import com.soliscode.common.core.util.Preconditions;

/**
 * This is the base class for most holiday calendars. Subclasses only need to define a list of
 * holidays and the rest of the implementation will be provided by this class and the
 * {@link Calendar} interface.
 * <p>
 * Holiday lookups use an index of each year's observed holiday dates, built the first time a date in that year is
 * looked up and kept for the life of the calendar. The index is safe to share between threads: a year's dates are
 * built in full before they are published, and two threads that build the same year at once build equal sets.
 * <p>
 * A calendar covers the years all of its holidays cover ({@link Holiday#getCoveredYears()}), within the years its
 * sources give ({@link #AbstractCalendar(String, YearRange)}). For a date in any other year
 * {@link #isHoliday(LocalDate)} throws {@link YearNotCoveredException}, weekend days included: the calendar does not
 * know that year.
 * <p>
 * A subclass may name working weekend days ({@link #getWorkingWeekendDays()}): dates on its weekend days that are
 * business days unless a holiday falls on them. Each must fall on one of its weekend days and in the years it covers;
 * otherwise {@link #isHoliday(LocalDate)} throws {@link IllegalStateException} for every year it builds.
 * <p>
 * Two calendars are equal when they have the same rules: the same weekend days, the same working weekend days, the
 * same holidays and the same years covered, whatever their names or classes. The holidays and working weekend days a
 * subclass returns must therefore not change, and a subclass that decides holidays by more than these (an override
 * of {@link #isHoliday(LocalDate)}) must override {@code equals} and {@code hashCode} to match. The library's
 * holidays are values: each holiday class is equal to every instance of itself.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public abstract class AbstractCalendar implements Calendar {

    /** A list of weekend days that are considered holidays. */
    private static final List<DayOfWeek> STANDARD_WEEKEND_DAYS = List.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY);

    /** The observed holiday dates of each year looked up so far, by year. */
    private final ConcurrentMap<Integer, Set<LocalDate>> holidayIndex = new ConcurrentHashMap<>();

    private final String name;

    /** The years the calendar's sources give, before its holidays' years are taken into account. */
    private final YearRange years;

    /**
     * Default constructor used by subclasses of {@code AbstractCalendar}. The calendar covers the years its holidays
     * cover.
     * @param nameArg The name of the calendar.
     */
    public AbstractCalendar(final String nameArg) {
        this(nameArg, YearRange.ALL);
    }

    /**
     * Constructor for a calendar whose sources give its rules only for some years. It covers the years in
     * {@code yearsArg} that all of its holidays cover.
     * @param nameArg The name of the calendar.
     * @param yearsArg The years the calendar's sources give.
     */
    protected AbstractCalendar(final String nameArg, final YearRange yearsArg) {
        Preconditions.notNull(nameArg, "name");
        this.name = nameArg;
        this.years = Objects.requireNonNull(yearsArg, "years");
    }

    /**
     * Provides a hash code for this object, from its weekend days and holidays.
     * @return the hash code.
     */
    @Override
    public int hashCode() {
        return Objects.hash(Set.copyOf(getWeekendDays()), getWorkingWeekendDays(), Set.copyOf(getHolidays()),
            getCoveredYears());
    }

    /**
     * Checks if the object is a holiday calendar with the same rules as this one: the same weekend days, the same
     * working weekend days, the same holidays, in any order, and the same years covered. The names are not compared.
     * @param obj The object to compare
     * @return {@code true} if the objects are equal, {@code false} if they are not.
     */
    @Override
    public boolean equals(final @Nullable Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof AbstractCalendar other)) {
            return false;
        }
        return Set.copyOf(getWeekendDays()).equals(Set.copyOf(other.getWeekendDays()))
            && getWorkingWeekendDays().equals(other.getWorkingWeekendDays())
            && Set.copyOf(getHolidays()).equals(Set.copyOf(other.getHolidays()))
            && getCoveredYears().equals(other.getCoveredYears());
    }

    /**
     * Gets the string representation of the holiday calendar object.
     *
     * @return the string representation if the object.
     */
    @Override
    public String toString() {
        return getClass().getSimpleName() + " [name=" + name + "]";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getName() {
        return name;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<DayOfWeek> getWeekendDays() {
        return STANDARD_WEEKEND_DAYS;
    }

    /**
     * {@inheritDoc}
     * The years given to the constructor that all of the calendar's holidays cover.
     * @throws IllegalStateException if they share no year
     */
    @Override
    public YearRange getCoveredYears() {
        YearRange covered = years;
        for (final Holiday holiday : getHolidays()) {
            try {
                covered = covered.intersection(holiday.getCoveredYears());
            } catch (final IllegalArgumentException e) {
                throw new IllegalStateException(name + ": its holidays and years share no year", e);
            }
        }
        return covered;
    }

    /**
     * {@inheritDoc}
     * A holiday, or a weekend day that is not a working weekend day.
     * @throws IllegalStateException if a working weekend day is not on a weekend day or not in the years covered
     */
    @Override
    public boolean isHoliday(final LocalDate date) {
        final Set<LocalDate> dates = holidayIndex.computeIfAbsent(date.getYear(), this::observedDatesInYear);
        return dates.contains(date) || (isWeekendDay(date) && !getWorkingWeekendDays().contains(date));
    }

    /**
     * The observed dates of the holidays that fall in a year, which must be one the calendar covers.
     */
    private Set<LocalDate> observedDatesInYear(final int year) {
        final YearRange covered = getCoveredYears();
        if (!covered.contains(year)) {
            throw new YearNotCoveredException(name, year, covered);
        }
        for (final LocalDate working : getWorkingWeekendDays()) {
            if (!isWeekendDay(working) || !covered.contains(working.getYear())) {
                throw new IllegalStateException(name + ": a working weekend day must fall on a weekend day in "
                    + covered + ": " + working);
            }
        }
        final Set<LocalDate> dates = new HashSet<>();
        for (final Holiday holiday : getHolidays()) {
            dates.addAll(holiday.observedDatesIn(year));
        }
        return Set.copyOf(dates);
    }
}
