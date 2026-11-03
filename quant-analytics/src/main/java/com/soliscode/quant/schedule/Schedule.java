package com.soliscode.quant.schedule;

import java.time.LocalDate;
import java.util.List;

/**
 * Interface for a periodic date schedule class.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface Schedule {

    /**
     * Get all the end dates for the schedule periods in order.
     * @return the period end dates.
     */
    List<LocalDate> getDates();

    /**
     * Gets all the schedule periods in order.
     * @return the schedule periods.
     */
    List<SchedulePeriod> getPeriods();
}
