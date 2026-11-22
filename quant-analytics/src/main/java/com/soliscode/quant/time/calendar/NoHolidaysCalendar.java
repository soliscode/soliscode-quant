/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar;

import java.time.DayOfWeek;
import java.util.Collections;
import java.util.List;

/**
 * A calendar that does not include any days as holidays. No holidays are
 * part of this calendar and no weekend days are considered holidays.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class NoHolidaysCalendar extends AbstractCalendar {

    /**
     * Creates a holiday calendar with not holidays.
     */
    public NoHolidaysCalendar() {
        super("No Holidays");
    }

    /**
     * {@inheritDoc}
     * This calendar does not include any weekend days as holidays. This method
     * will return an empty list.
     */
    @Override
    public List<DayOfWeek> getWeekendDays() {
        return Collections.emptyList();
    }

    /**
     * {@inheritDoc}
     * This calendar does not include any days as holidays. This method
     * will return an empty list.
     */
    @Override
    public List<Holiday> getHolidays() {
        return Collections.emptyList();
    }
}
