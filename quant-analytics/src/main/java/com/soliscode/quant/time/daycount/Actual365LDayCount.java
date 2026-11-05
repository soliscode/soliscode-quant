/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.time.daycount;

import java.time.LocalDate;
import java.time.Month;
import java.util.Objects;

/// The Actual/365L day count (also called Actual/365 Leap Year): the actual days in the period divided by 365, or
/// by 366 in the leap-year cases below.
///
/// Sources:
/// - ICMA Rule Book, Rule 251.1(i): for floating rate notes, the number of days in the year is "360 days (or actual
///   number of days in the calendar year in which any coupon payment falls in the case of a Euro-sterling issue)".
///   So a period is divided by 366 if the coupon payment date at its end falls in a leap year, and by 365 if not.
/// - OpenGamma, *Interest Rate Instruments and Market Conventions Guide*, edition 2.0 (2013), section 3.9, for
///   annual coupons, which Rule 251 does not cover: "366 if 29 February is between d1 (exclusive) to d3
///   (inclusive) and 365 otherwise", d3 being the coupon date. No ICMA text gives this extension.
///
/// The reference period is the coupon period: its end is the coupon date that decides the denominator, so interest
/// accrued to a settlement date is divided as the whole coupon is, and the coupon frequency is annual if the
/// reference period is a year or longer, rounded to the nearest month. [#yearFraction(LocalDate, LocalDate)] takes
/// the period itself as its reference period.
///
/// A stub's reference period ends on a notional coupon date, which may fall in another year than the stub is paid
/// (a long final period from 2023-06-15, paid on 2024-03-15, against the regular period to 2023-12-15). The
/// five-argument [#yearFraction(LocalDate, LocalDate, LocalDate, LocalDate, LocalDate)] takes the coupon date from
/// its payment date, 366 there, and coupons use it; the four-argument form takes it from the reference period's
/// end.
///
/// Instances have no state; use [DayCounts#ACTUAL_365_L].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class Actual365LDayCount extends AbstractDayCount {

    private static final int MONTHS_IN_YEAR = 12;

    /// Creates an Actual/365L day count. [DayCounts#ACTUAL_365_L] is the shared instance.
    public Actual365LDayCount() {
        super("Actual/365L");
    }

    @Override
    public int daysBetween(final LocalDate firstDate, final LocalDate secondDate) {
        return actualDays(firstDate, secondDate);
    }

    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate) {
        if (firstDate.isAfter(secondDate)) {
            return -yearFraction(secondDate, firstDate);
        }
        if (firstDate.equals(secondDate)) {
            return 0.0;
        }
        return yearFraction(firstDate, secondDate, firstDate, secondDate);
    }

    /// {@inheritDoc}
    ///
    /// @throws IllegalArgumentException if the reference period does not end after it starts
    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        Objects.requireNonNull(refPeriodStart, "refPeriodStart");
        Objects.requireNonNull(refPeriodEnd, "refPeriodEnd");
        if (!refPeriodEnd.isAfter(refPeriodStart)) {
            throw new IllegalArgumentException("refPeriodEnd " + refPeriodEnd + " must be after refPeriodStart "
                + refPeriodStart);
        }
        if (firstDate.isAfter(secondDate)) {
            return -yearFraction(secondDate, firstDate, refPeriodStart, refPeriodEnd);
        }
        return yearFraction(firstDate, secondDate, refPeriodStart, refPeriodEnd, refPeriodEnd);
    }

    /// {@inheritDoc}
    ///
    /// The denominator is 366 if `paymentDate` falls in a leap year, or, for an annual coupon, if 29 February falls
    /// after `firstDate` and on or before `paymentDate`; 365 otherwise.
    ///
    /// @throws IllegalArgumentException if the reference period does not end after it starts
    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd, final LocalDate paymentDate) {
        Objects.requireNonNull(refPeriodStart, "refPeriodStart");
        Objects.requireNonNull(refPeriodEnd, "refPeriodEnd");
        Objects.requireNonNull(paymentDate, "paymentDate");
        if (!refPeriodEnd.isAfter(refPeriodStart)) {
            throw new IllegalArgumentException("refPeriodEnd " + refPeriodEnd + " must be after refPeriodStart "
                + refPeriodStart);
        }
        if (firstDate.isAfter(secondDate)) {
            return -yearFraction(secondDate, firstDate, refPeriodStart, refPeriodEnd, paymentDate);
        }
        // The coupon date is the payment date, which accrual to a settlement date does not reach.
        final boolean annual = isAnnual(refPeriodStart, refPeriodEnd);
        final boolean leap = annual ? containsLeapDay(firstDate, paymentDate) : paymentDate.isLeapYear();
        return actualDays(firstDate, secondDate) / (leap ? 366.0 : 365.0);
    }

    private static boolean isAnnual(final LocalDate start, final LocalDate end) {
        return roundedMonths(start, end) >= MONTHS_IN_YEAR;
    }

    /// Whether a 29 February falls after `start` and on or before `end`.
    private static boolean containsLeapDay(final LocalDate start, final LocalDate end) {
        for (int year = start.getYear(); year <= end.getYear(); year++) {
            if (LocalDate.of(year, 1, 1).isLeapYear()) {
                final LocalDate leapDay = LocalDate.of(year, Month.FEBRUARY, 29);
                if (leapDay.isAfter(start) && !leapDay.isAfter(end)) {
                    return true;
                }
            }
        }
        return false;
    }
}
