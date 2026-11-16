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
import java.util.Objects;

/// The Actual/365 (Canadian Bond) day count, by which Canadian bonds accrue interest: a part of a coupon period
/// shorter than 365/F days is its actual days over 365, and a longer one is a whole period, 1/F, less the days left
/// in the period over 365, for F coupons a year.
///
/// Source: Investment Industry Association of Canada (IIAC), *Canadian Conventions in Fixed Income Markets: A
/// Reference Document of Fixed Income Securities Formulas and Practices*, release 1.3:
/// - Section 2.2.2: the convention "considers a year to have 365 days, while the length of a coupon period is
///   represented by 365 divided by the number of coupon periods in a year … (i) If the number of days of interest
///   accrual is less than the actual number of days in the coupon period: Fraction = Days&middot;f/365 … (ii) If the
///   number of days of interest accrual exceeds 365/f, or 182.5 days for a semi-annual pay bond: Fraction = 1 &minus;
///   DaysRemainingInPeriod&middot;f/365". These are fractions of a coupon period; a year fraction is 1/F of each.
/// - Section 6.1, the accrued interest at settlement: "If DCS &lt; 365/frequency, then
///   AI = 100&middot;CPN&middot;DCS/365. Otherwise (i.e., DCS &gt; 365/f):
///   AI = 100&middot;CPN&middot;(1/f &minus; (DCC &minus; DCS)/365)", DCS being the days accrued and DCC the days of
///   the coupon period. So the test is against 365/F itself, 182.5 days for a
///   semiannual bond. QuantLib's `Actual365Fixed::Canadian` compares with 365/F in whole days (182), which gives the
///   second formula at 182 days; this class follows the IIAC.
/// - Section 6.3: a long coupon period is the sum over its quasi-coupon periods.
///
/// A whole coupon period is 1/F, the coupon being the annual rate over F (section 4.5.2's long first coupon of two
/// quasi-coupon periods, 4.986301370 on a 5% coupon, counts its whole period of 182 days as one half). Section 6.1's
/// test alone would give a whole period shorter than 365/F (182 days, from 15 January to 15 July in a leap year)
/// its days over 365 instead.
///
/// [#yearFraction(LocalDate, LocalDate, LocalDate, LocalDate)] takes the regular coupon period, from which F comes,
/// and sums the rule over the regular periods an irregular period falls in, as Actual/Actual (ICMA) does
/// ([ActualActualICMADayCount], "The reference period"). [#yearFraction(LocalDate, LocalDate)] has no coupon
/// period, so it measures against annual periods starting on the first date.
///
/// Instances have no state; use [DayCounts#ACTUAL_365_CANADIAN].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class Actual365CanadianDayCount extends AbstractDayCount {

    private static final int MONTHS_IN_YEAR = 12;

    private static final double DAYS_IN_YEAR = 365.0;

    /// Creates an Actual/365 (Canadian Bond) day count. [DayCounts#ACTUAL_365_CANADIAN] is the shared instance.
    public Actual365CanadianDayCount() {
        super("Actual/365 (Canadian Bond)");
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
        return yearFraction(firstDate, secondDate, firstDate, firstDate.plusYears(1));
    }

    /// {@inheritDoc}
    ///
    /// The reference period gives F and the regular periods an irregular period is measured against, as the class
    /// description says.
    ///
    /// @throws IllegalArgumentException if the reference period does not end after it starts, or is not a whole
    ///      number of coupon periods a year (1, 2, 3, 4, 6 or 12 months, rounded to the nearest month)
    @Override
    public double yearFraction(final LocalDate firstDate, final LocalDate secondDate, final LocalDate refPeriodStart,
            final LocalDate refPeriodEnd) {
        Objects.requireNonNull(firstDate, "firstDate");
        Objects.requireNonNull(secondDate, "secondDate");
        final int months = RegularPeriods.months(refPeriodStart, refPeriodEnd);
        if (months > MONTHS_IN_YEAR || MONTHS_IN_YEAR % months != 0) {
            throw new IllegalArgumentException("the reference period " + refPeriodStart + " to " + refPeriodEnd
                + " is " + months + " months, which is not a whole number of coupon periods a year");
        }
        return RegularPeriods.yearFraction(firstDate, secondDate, refPeriodStart, refPeriodEnd,
            Actual365CanadianDayCount::periodFraction);
    }

    /// The year fraction of the part of a regular period from `from` to `to`, by IIAC sections 2.2.2 and 6.1.
    private static double periodFraction(final LocalDate from, final LocalDate to, final LocalDate start,
            final LocalDate end, final double periodsPerYear) {
        final int days = actualDays(from, to);
        final int periodDays = actualDays(start, end);
        if (days == periodDays) {
            return 1.0 / periodsPerYear;
        }
        if (days < DAYS_IN_YEAR / periodsPerYear) {
            return days / DAYS_IN_YEAR;
        }
        return 1.0 / periodsPerYear - (periodDays - days) / DAYS_IN_YEAR;
    }
}
