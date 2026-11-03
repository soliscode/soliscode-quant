package com.soliscode.quant.schedule;

import java.time.LocalDate;

/**
 * Utility class containing instances of {@link RollConvention}.
 *
 * @author evanbergstrom
 * @since 1.0.0
*/
public final class RollConventions {

    private RollConventions() {
    }

    /**
     * Roll convention for performing no business date roll.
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
     * Roll convention for rolling dates to the last day of the month.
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
     * The roll convention to use when one has not been specified.
     */
     public static final RollConvention DEFAULT = END_OF_MONTH;
}
