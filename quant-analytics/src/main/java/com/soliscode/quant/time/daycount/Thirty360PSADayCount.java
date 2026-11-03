package com.soliscode.quant.time.daycount;

import java.time.LocalDate;

import static com.soliscode.quant.time.Dates.isLastDayOfMonth;

/**
 * The 30/360 day count convention as defined by Public Securities Association (PSA).
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class Thirty360PSADayCount implements DayCount {

    private static final String NAME = "30/360 ISDA";

    private static final int DAYS_IN_YEAR = 360;
    private static final int DAYS_IN_MONTH = 30;

    /**
     * Creates a new {@code Thirty360PSADayCount}.
     */
    public Thirty360PSADayCount() {
    }

    /**
     * {@inheritDoc}
     * @return {@value NAME}
     */
    @Override
    public String name() {
        return NAME;
    }

    @Override
    public boolean equals(final Object obj) {
        return obj instanceof Thirty360PSADayCount;
    }

    /**
     * Returns a hash code based upon the name of the day count convention.
     * @return A hash code based upon the name.
     */
    @Override
    public int hashCode() {
        return name().hashCode();
    }

    @Override
    public String toString() {
        return name();
    }

    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        if (firstDate.isAfter(secondDate)) {
            return -1 * daysBetween(secondDate, firstDate);
        }

        int firstDay = firstDate.getDayOfMonth();
        int firstMonth = firstDate.getMonthValue();
        int firstYear = firstDate.getYear();

        int secondDay = secondDate.getDayOfMonth();
        int secondMonth = secondDate.getMonthValue();
        int secondYear = secondDate.getYear();

        if (isLastDayOfMonth(firstDate)) {
            firstDay = DAYS_IN_MONTH;
        }
        if (isLastDayOfMonth(secondDate)) {
            secondDay = DAYS_IN_MONTH;
        }
        return DAYS_IN_YEAR * (secondYear - firstYear)
                + DAYS_IN_MONTH * (secondMonth - firstMonth)
                + (secondDay - firstDay);
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
        return daysBetween(firstDate, secondDate) / (double) DAYS_IN_YEAR;
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        return daysBetween(firstDate, secondDate) / (double) DAYS_IN_YEAR;
    }
}
