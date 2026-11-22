/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar;

import java.util.Collections;
import java.util.List;

/**
 * A calendar that does not include any days as holidays. No holidays are part of this calendar, only the
 * standard weekend days (i.e. Saturday and Sunday) are considered holidays.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class WeekendsOnlyCalendar extends AbstractCalendar {

    /**
     * Creates a holiday calendar with only weekend days as holidays.
     */
    public WeekendsOnlyCalendar() {
        super("Weekends Only");
    }

    /**
     * {@inheritDoc}
     * This calendar does not include any non-weekend days as holidays. This method
     * will return an empty list.
     */
    @Override
    public List<Holiday> getHolidays() {
        return Collections.emptyList();
    }
}
