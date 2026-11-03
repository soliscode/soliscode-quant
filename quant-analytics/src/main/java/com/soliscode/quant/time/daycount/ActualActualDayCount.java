package com.soliscode.quant.time.daycount;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import static com.soliscode.quant.time.Dates.firstDayOfYear;
import static com.soliscode.quant.time.Dates.lastDayOfYear;

/**
 * This convention calculates the actual number of days between coupon payment dates and divides it by the actual number
 * of days in the coupon period. This is considered the most accurate day count convention and is commonly used in the
 * US government bond market.
 */
public final class ActualActualDayCount implements DayCount {

    private static final String NAME = "Actual/Actual";

    /**
     * Default constructor. Instances of this class are stateless, so the static instance provided by
     * {@link DayCounts#ACTUAL_ACTUAL_ISDA} should be used instead.
     */
    public ActualActualDayCount() {
    }

    /**
     * {@inheritDoc}
     * This method will always return {@value ActualActualDayCount#NAME} for an instance of
     * {@code ActualActualDayCount}
     */
    @Override
    public String name() {
        return NAME;
    }

    /**
     * {@inheritDoc}
     * This method will always return {@value ActualActualDayCount#NAME} for an instance of
     * {@code ActualActualDayCount}
     */
    @Override
    public String toString() {
        return name();
    }

    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        if (firstDate.isAfter(secondDate)) {
            return -daysBetween(secondDate, firstDate);
        }
        return (int) ChronoUnit.DAYS.between(firstDate, secondDate);
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
        if (firstDate.isAfter(secondDate)) {
            return -yearFraction(secondDate, firstDate);
        }

        int firstYear = firstDate.getYear();
        int secondYear = secondDate.getYear();

        if (firstYear == secondYear) {
            return daysBetween(firstDate, secondDate) / (double) firstDate.lengthOfYear();
        } else {
            double wholeYears = (secondYear - firstYear - 1);
            double firstYearFraction = daysBetween(firstDate, lastDayOfYear(firstDate).plusDays(1))
                    / (double) firstDate.lengthOfYear();
            double lastYearFraction = daysBetween(firstDayOfYear(secondDate), secondDate)
                    / (double) secondDate.lengthOfYear();
            return wholeYears + firstYearFraction + lastYearFraction;
        }
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        return yearFraction(firstDate, secondDate);
    }
}
