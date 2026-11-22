/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

/**
 * This interface defines the methods for a Holiday class. Each Holiday class contains the
 * logic for determining the date of a holiday for each year. It can be used to find the official
 * holiday and the observed holiday.
 *
 * Observed Dates
 * Observed dates are common when the holiday would otherwise fall on a weekend. For example,
 * New years day for the year 2023 (Jan 1st, 2023) falls on a Sunday, so the observed date would
 * be on the following Monday (Jan 2nd, 2023).
 *
 * <p>Several dates a year
 * A table of dates, or a group of holidays substituted together, is one holiday with several dates a year
 * ({@link #hasSeveralDates()}). For such a holiday {@link #existsInYear(int)} says whether it has a date of its own
 * in the year (for a group, a member's date), {@link #isHoliday(LocalDate)} whether a date is one of its own dates,
 * {@link #isObserved(LocalDate)} whether it is one of its observed dates (for a group, after substitution), and
 * {@link #dateForYear(int)} and {@link #observedDateForYear(int)} give the first of them;
 * {@link #observedDatesIn(int)} gives them all.
 *
 * <p>Years covered
 * A holiday's rule or table holds in the years {@link #getCoveredYears()} gives. Outside them, {@code existsInYear},
 * {@code isHoliday} and {@code isObserved} answer {@code false} and {@code observedDatesIn} an empty set; it is the
 * calendar that refuses a year it does not cover ({@link YearNotCoveredException}). In a covered year in which it
 * does not exist, {@code existsInYear} and {@code isHoliday} answer {@code false}, and {@code observedDatesIn} holds
 * only a date of the year either side observed in it (a Saturday 31 December observed on 2 January).
 */
public interface Holiday {

    /**
     * returns the name of the holiday. This name will be unique across all holiday classes.
     * @return The name of the holiday.
     */
    String getName();

    /**
     * This method determines if a given day is the day the holiday falls on.
     * @param date The date being tested
     * @return returns true if the date is the holiday.
     */
    boolean isHoliday(LocalDate date);

    /**
     * Determines if this holiday existed in a year.
     * @param year the year.
     * @return 'true' if the holiday existed in the year, 'false' if it did not.
     */
    default boolean existsInYear(final int year) {
        return true;
    }

    /**
     * This method returns the date of the holiday for a given year.
     * @param year The year to find the holiday for.
     * @return The date of the holiday for the given year.
     */
    LocalDate dateForYear(int year);

    /**
     * This method determines if a given day is the day the holiday is observed on.
     * @param date The date being tested
     * @return returns true if the date is the observed date for the holiday.
     */
    default boolean isObserved(final LocalDate date) {
        return isHoliday(date);
    }

    /**
     * This method returns the observed date of the holiday for a given year.
     * @param year The year to find the holiday for.
     * @return The observed date of the holiday for the given year.
     */
    default LocalDate observedDateForYear(final int year) {
        return dateForYear(year);
    }

    /**
     * The years in which this holiday's rule or table holds. A holiday that exists only from some year still covers
     * the years before it: its rule says it does not exist then.
     * @return the years covered; every year by default
     */
    default YearRange getCoveredYears() {
        return YearRange.ALL;
    }

    /**
     * Whether this holiday may have more than one date a year: a table of dates, or a group of holidays. A holiday
     * that moves a date, such as {@link Holidays#observedSundayToMonday(Holiday)}, refuses one that does.
     * @return {@code true} if the holiday may have several dates a year; {@code false} by default
     */
    default boolean hasSeveralDates() {
        return false;
    }

    /**
     * The dates in a year on which this holiday is observed, including a holiday of the year before or after that is
     * observed in this one (a Saturday January 1 observed on December 31). A holiday of several dates a year
     * overrides it.
     * @param year the year
     * @return the observed dates that fall in {@code year}, unmodifiable; empty if there are none
     */
    default Set<LocalDate> observedDatesIn(final int year) {
        if (!getCoveredYears().contains(year)) {
            return Set.of();
        }
        final Set<LocalDate> dates = new HashSet<>();
        final int first = Math.max(year - 1, LocalDate.MIN.getYear());
        final int last = Math.min(year + 1, LocalDate.MAX.getYear());
        for (int y = first; y <= last; y++) {
            if (existsInYear(y)) {
                final LocalDate observed = observedDateForYear(y);
                if (observed.getYear() == year) {
                    dates.add(observed);
                }
            }
        }
        return Set.copyOf(dates);
    }
}
