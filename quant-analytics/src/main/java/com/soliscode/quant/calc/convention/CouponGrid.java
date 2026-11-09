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
package com.soliscode.quant.calc.convention;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/// The coupon and quasi-coupon dates of a bond (F-006 R-01): every 12/M months from an anchor, forward and back, on
/// the month's last day for an end-of-month bond. Each date is counted from the anchor in one step, so dates do not
/// drift after a short month. A coupon bond's anchor is its last regular date; a zero's is the date it is priced to.
final class CouponGrid {

    private final LocalDate anchor;
    private final int monthsPerPeriod;
    private final boolean endOfMonth;

    /// A grid through an anchor date.
    ///
    /// @param anchorArg      a date of the grid
    /// @param monthsArg      the months between dates, 12/M
    /// @param endOfMonthArg  whether the dates are month ends
    CouponGrid(final LocalDate anchorArg, final int monthsArg, final boolean endOfMonthArg) {
        this.anchor = anchorArg;
        this.monthsPerPeriod = monthsArg;
        this.endOfMonth = endOfMonthArg;
    }

    /// The grid of a coupon bond, through its last regular date.
    ///
    /// @param terms the bond's terms
    /// @return the grid
    /// @throws IllegalArgumentException if the first regular date is not on the grid
    static CouponGrid of(final CouponTerms terms) {
        final CouponGrid grid = new CouponGrid(terms.lastRegularDate(), 12 / terms.paymentsPerYear(),
                terms.endOfMonth());
        if (!grid.isOnGrid(terms.firstRegularDate())) {
            throw new IllegalArgumentException("firstRegularDate " + terms.firstRegularDate()
                    + " is not a whole number of periods before lastRegularDate " + terms.lastRegularDate());
        }
        return grid;
    }

    /// The date `k` periods after the anchor (before it for a negative `k`).
    ///
    /// @param k the number of periods
    /// @return the grid date
    LocalDate date(final int k) {
        final LocalDate date = anchor.plusMonths((long) k * monthsPerPeriod);
        return endOfMonth ? date.withDayOfMonth(date.lengthOfMonth()) : date;
    }

    /// The index of the last grid date on or before `date`.
    ///
    /// @param date a date
    /// @return `k` with `date(k) <= date < date(k + 1)`
    int indexOnOrBefore(final LocalDate date) {
        int k = (int) Math.floorDiv(ChronoUnit.MONTHS.between(anchor, date), monthsPerPeriod);
        while (date(k).isAfter(date)) {
            k--;
        }
        while (!date(k + 1).isAfter(date)) {
            k++;
        }
        return k;
    }

    /// Whether `date` is a grid date.
    ///
    /// @param date a date
    /// @return `true` if it is
    boolean isOnGrid(final LocalDate date) {
        return date(indexOnOrBefore(date)).equals(date);
    }

    /// The sum over the grid periods that `[from, to]` touches of the days of the period inside `[from, to]` divided
    /// by the period's length: Σ DC_i/NL_i of Microsoft's `ODDFPRICE` and `ODDLYIELD`. For a whole regular period it
    /// is 1.
    ///
    /// @param from            the start
    /// @param to              the end, not before `from`
    /// @param basis           how days are counted
    /// @param paymentsPerYear M
    /// @return the sum, 0 if `from` equals `to`
    double periods(final LocalDate from, final LocalDate to, final DayBasis basis, final int paymentsPerYear) {
        double sum = 0.0;
        int k = indexOnOrBefore(from);
        while (date(k).isBefore(to)) {
            final LocalDate start = date(k);
            final LocalDate end = date(k + 1);
            final LocalDate a = start.isBefore(from) ? from : start;
            final LocalDate b = end.isAfter(to) ? to : end;
            if (a.isBefore(b)) {
                final double length = basis.periodLength(start, end, endOfMonth, paymentsPerYear);
                sum += isWhole(start, end, a, b) ? 1.0 : basis.days(a, b, endOfMonth) / length;
            }
            k++;
        }
        return sum;
    }

    /// Whether the end of month rule applies to this grid.
    ///
    /// @return `true` for an end-of-month grid
    boolean isEndOfMonth() {
        return endOfMonth;
    }

    private static boolean isWhole(final LocalDate start, final LocalDate end, final LocalDate a, final LocalDate b) {
        return a.equals(start) && b.equals(end);
    }
}
