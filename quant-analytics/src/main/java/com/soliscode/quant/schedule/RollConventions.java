/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.schedule;

import java.time.LocalDate;

/**
 * Utility class containing instances of {@link RollConvention}.
 *
 * <p>The end-of-month rule: a schedule whose anchor is the last day of a month has every regular date on the last day
 * of its month. US Treasury notes and bonds that mature at a month end pay interest on the "last calendar day" of the
 * month (Treasury offering announcements, for example the 5-year note V-2030, CUSIP 91282CMQ1, February 20, 2025:
 * "Interest Payment Dates: Last calendar day of August and February"). The rule is applied to the unadjusted date,
 * before the business-day adjustment, as in OpenGamma Strata's {@code RollConventions.EOM}; QuantLib's
 * {@code endOfMonth} flag differs, moving the date to the last business day of the month.</p>
 *
 * @author evanbergstrom
 * @since 1.0.0
*/
public final class RollConventions {

    /**
     * Roll convention that keeps the day of the month of the schedule's anchor, or the month's last day where the
     * month is shorter.
     */
    public static final RollConvention NONE = new RollConvention() {

        @Override
        public String getName() {
            return "None";
        }

        @Override
        public LocalDate adjust(final LocalDate date, final boolean isEndOfMonth) {
            return date;
        }

        @Override
        public String toString() {
            return getName();
        }
    };

    /**
     * Roll convention for rolling dates to the last day of the month when the schedule's anchor is the last day of its
     * month. Otherwise it is {@link #NONE}.
     */
    public static final RollConvention END_OF_MONTH = new RollConvention() {

        @Override
        public String getName() {
            return "End of Month";
        }

        @Override
        public LocalDate adjust(final LocalDate date, final boolean isEndOfMonth) {
            if (isEndOfMonth) {
                return date.withDayOfMonth(date.lengthOfMonth());
            } else {
                return date;
            }
        }

        @Override
        public String toString() {
            return getName();
        }
    };

    /**
     * The roll convention used wherever one has not been specified: {@link #END_OF_MONTH}. The schedule builder and
     * every bond market use it.
     */
    public static final RollConvention DEFAULT = END_OF_MONTH;

    private static final int LAST_DAY = 31;

    private RollConventions() {
    }

    /**
     * Gets the roll convention for a roll day: every regular date falls on that day of its month, or on the month's
     * last day where the month is shorter. A bond maturing on 28 February with coupons on the 30th of August, say,
     * has the roll day 30. Roll day 31 puts every date at the end of its month.
     *
     * @param day The roll day, from 1 to 31.
     * @return The roll convention for the day.
     * @throws IllegalArgumentException if {@code day} is not from 1 to 31.
     */
    public static RollConvention dayOfMonth(final int day) {
        if (day < 1 || day > LAST_DAY) {
            throw new IllegalArgumentException("day " + day + " must be from 1 to 31");
        }
        return new DayOfMonth(day);
    }

    /**
     * The roll convention for a roll day.
     *
     * @param day the roll day, from 1 to 31.
     */
    private record DayOfMonth(int day) implements RollConvention {

        @Override
        public String getName() {
            return "Day " + day;
        }

        @Override
        public LocalDate adjust(final LocalDate date, final boolean isEndOfMonth) {
            return date.withDayOfMonth(Math.min(day, date.lengthOfMonth()));
        }

        @Override
        public String toString() {
            return getName();
        }
    }
}
