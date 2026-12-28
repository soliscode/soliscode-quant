/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time;

import java.time.Period;

import com.soliscode.common.core.util.Preconditions;

/**
 * An enumeration of the common frequencies. These can be used to describe any periodic event
 * like periodic interest payments or compounding frequencies.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public enum Frequency {

    /**
     * Annual Frequency, for events that happen once a year.
     */
    ANNUAL("Annual", Period.ofYears(1), 1, 1.0),

    /** Semiannual frequency, for events that happen twice a year. */
    SEMIANNUAL("Semiannual", Period.ofMonths(6), 2, 1.0 / 2),

    /** Quarterly frequency, for events that happen four times per year. */
    QUARTERLY("Quarterly", Period.ofMonths(3), 4, 1.0 / 4),

    /** Monthly frequency, for events that happen twelve times per year. */
    MONTHLY("Monthly", Period.ofMonths(1), 12, 1.0 / 12),

    /** Weekly frequency, for events that happen 52 times per year. */
    WEEKLY("Weekly", Period.ofWeeks(1), 52, 1.0 / 52),

    /** Daily frequency, for events that happen every day. */
    DAILY("Daily", Period.ofDays(1), 365, 1.0 / 365),

    /** frequency for events that happen once once at the end of a time period. */
    AT_MATURITY("AtMaturity", Period.ZERO, 0, 0.0);

    private final String name;
    private final Period period;
    private final double timesPerYear;
    private final double yearFraction;

    Frequency(final String nameArg, final Period periodArg, final double timesPerYearArg,
        final double yearFractionArg) {
        Preconditions.notNull(nameArg, "name");
        Preconditions.notNull(periodArg, "period");
        this.name = nameArg;
        this.period = periodArg;
        this.timesPerYear = timesPerYearArg;
        this.yearFraction = yearFractionArg;
    }

    /**
     * Converts the frequency value to a string.
     *
     * @return the name of the frequency value.
     */
    @Override
    public String toString() {
        return name;
    }

    /**
     * Gets the name of the currency value.
     *
     * @return the name of the frequency value.
     */
    public String getName() {
        return name;
    }

    /**
     * Gets the period of time associated with the frequency.
     *
     * @return the period of time for the frequency.
     */
    public Period getPeriod() {
        return period;
    }

    /**
     * Gets the number of times per year an event with this frequency would occur.
     *
     * @return the number of times per years.
     */
    public double getTimesPerYear() {
        return timesPerYear;
    }

    /**
     * Gets the portion of a year represented by the time period for the frequency.
     *
     * @return the year fraction for the frequency.
     */
    public double getYearFraction() {
        return yearFraction;
    }
}
