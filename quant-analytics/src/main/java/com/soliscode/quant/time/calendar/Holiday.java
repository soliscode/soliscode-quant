package com.soliscode.quant.time.calendar;

import java.time.LocalDate;

/**
 * This interface defines the methods for a Holiday class. Each Holiday class contains the
 * logic for determining the date of a holiday for each year. It can be used to find the official
 * holiday and the observed holiday.
 *
 * Observed Dates
 * Observed dates are common when the holiday would otherwise fall on a weekend. For example,
 * New years day for the year 2023 (Jan 1st, 2023) falls on a Sunday, so the observed date would
 * be on the following Monday (Jan 2nd, 2023).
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
}
