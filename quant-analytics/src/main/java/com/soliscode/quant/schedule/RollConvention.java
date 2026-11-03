package com.soliscode.quant.schedule;

import java.time.LocalDate;

/**
 * The interface for all classes that implement date roll methodologies that determine how to
 * treat periodic dates that fall at month end.
 */
public interface RollConvention {

    /**
     * Gets the name of the date roll convention.
     * @return The name of the roll convention.
     */
    String  getName();

    /**
     * Adjusts the date based upon the date roll convention if the date is at the end of the month.
     * @param date          The date to adjust.
     * @param isEndOfMonth  A flag indicating if the date is the end of the month.
     * @return The adjusted date.
     */
    LocalDate adjust(LocalDate date, boolean isEndOfMonth);
}
