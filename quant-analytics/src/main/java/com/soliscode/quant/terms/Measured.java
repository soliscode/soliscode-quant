/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.util.function.Supplier;

import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.rate.PeriodicCompounding;
import com.soliscode.quant.rate.SimpleFractionCompounding;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.calendar.YearNotCoveredException;
import com.soliscode.quant.time.daycount.DayCount;

/// Measures coupon periods, and names the part of the terms that cannot.
final class Measured {

    private Measured() {
    }

    /// Returns what is measured over a period, or refuses it, naming the part. A year that a calendar does not cover is
    /// refused as it is.
    static <T> T by(final String part, final SchedulePeriod period, final Supplier<T> measure) {
        try {
            return measure.get();
        } catch (final YearNotCoveredException e) {
            throw e;
        } catch (final IllegalArgumentException e) {
            throw new IllegalArgumentException(part + ": the coupon from " + period.getStartDate() + " to "
                    + period.getEndDate() + ": " + e.getMessage(), e);
        }
    }

    /// Returns the years in a period by a day count, against its reference period, as a coupon's accrued interest
    /// counts them. A number that is not finite is refused, naming the part.
    static double years(final String part, final SchedulePeriod period, final DayCount dayCount) {
        final double years = by(part, period, () -> dayCount.yearFraction(period.getStartDate(), period.getEndDate(),
                period.getRefStartDate(), period.getRefEndDate(), period.getEndDate()));
        if (!Double.isFinite(years)) {
            throw new IllegalArgumentException(part + ": the coupon from " + period.getStartDate() + " to "
                    + period.getEndDate() + " has " + years + " years");
        }
        return years;
    }

    /// Refuses a basis whose method compounds as often as its frequency says, where that is no times a year: its
    /// interest would be nothing, or not a number.
    static void checkFrequency(final String part, final InterestRateBasis basis) {
        final Compounding compounding = basis.getCompounding();
        if ((compounding instanceof PeriodicCompounding || compounding instanceof SimpleFractionCompounding)
                && !(basis.getFrequency().getTimesPerYear() > 0.0)) {
            throw new IllegalArgumentException(part + ": " + compounding + " compounding needs a frequency of at least "
                    + "once a year, not " + basis.getFrequency());
        }
    }

    /// Refuses a rate that cannot compound over every part of a period, naming the part it is. The payment at the end
    /// may have an amount where the interest accrued on the way to it has none.
    static void checkCompounds(final String part, final double rate, final InterestRateBasis basis,
            final SchedulePeriod period) {
        if (!basis.allowsRate(rate, years("basis", period, basis.getDayCount()))) {
            throw new IllegalArgumentException(part + ": " + rate + " takes the notional to nothing or beyond when it "
                    + "is compounded from " + period.getStartDate() + " to " + period.getEndDate());
        }
    }

    /// Whether a basis is of simple interest, whose interest is the rate times the time.
    static boolean isSimple(final InterestRateBasis basis) {
        return basis.getCompounding().equals(CompoundingMethod.SIMPLE);
    }
}
