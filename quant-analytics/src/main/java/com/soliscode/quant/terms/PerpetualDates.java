/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.schedule.StubConvention;
import com.soliscode.quant.time.calendar.WeekendsBeyondCoverage;

/// How far the coupons of a perpetual leg are made, and what repeats after them (F-002 design section 6).
///
/// The last cycle is the least common multiple of the coupons' period and four years, so it holds whole periods and
/// whole leap cycles. It ends at the horizon: the first regular date on or after 1 January 2190, or on or after 50
/// years past the last date the leg changes, if that is later. A cycle of more than 50 years is made whole after 1
/// January 2140, or after 50 years past that last date.
///
/// @param horizon         the last coupon's scheduled date, before any adjustment.
/// @param couponsPerCycle the number of coupons in the cycle that ends there.
/// @param segments        the leg's segments with their dates counted forward, and their calendars going on with
///                        weekends in the years they do not cover.
record PerpetualDates(LocalDate horizon, int couponsPerCycle, List<CouponSegment> segments) {

    private static final LocalDate EARLIEST_HORIZON = LocalDate.of(2190, 1, 1);
    // The earliest start of a cycle of more than 50 years; a shorter one starts after it too.
    private static final LocalDate EARLIEST_LONG_CYCLE = LocalDate.of(2140, 1, 1);
    private static final int LEAP_CYCLE_MONTHS = 48;
    private static final int DAYS_IN_LEAP_CYCLE = 1461;
    private static final int MONTHS_IN_YEAR = 12;
    // The months made after the last change, and the longest cycle that one move takes past a century year.
    private static final int FIFTY_YEARS_MONTHS = 600;
    private static final int LAST_YEAR = 9999;

    /// Finds the dates of a perpetual leg.
    ///
    /// @throws IllegalArgumentException naming the part of the leg that cannot repeat without end.
    static PerpetualDates of(final LocalDate startDate, final List<CouponSegment> given,
            final List<EmbeddedOption> options) {
        for (final CouponSegment segment : given) {
            segment.schedule().lastRegularDate().ifPresent(date -> {
                throw new IllegalArgumentException("lastRegularDate: a perpetual leg has no last period to be "
                        + "irregular, and the segment from " + segment.startDate() + " has " + date);
            });
        }
        final CouponSegment last = given.getLast();
        final int months = monthsOf(last);
        final long cycle = (long) months / gcd(months, LEAP_CYCLE_MONTHS) * LEAP_CYCLE_MONTHS;
        final Change change = lastChange(startDate, given, options);
        // A cycle of more than 50 years has an earliest start of its own, to leave dates to settle on before it.
        final boolean isLong = cycle > FIFTY_YEARS_MONTHS;
        final LocalDate earliest = isLong ? EARLIEST_LONG_CYCLE : EARLIEST_HORIZON;
        final long more = isLong ? cycle : 0;
        // With a period more to the next regular date, and a cycle more past a century year.
        final int fiftyOn = change.date().getYear() + FIFTY_YEARS_MONTHS / MONTHS_IN_YEAR;
        final long lastYear = Math.max(fiftyOn, earliest.getYear()) + (more + months + cycle) / MONTHS_IN_YEAR + 1;
        if (lastYear > LAST_YEAR) {
            throw new IllegalArgumentException(change.name() + ": the coupons of a perpetual leg that changes last on "
                    + change.date() + " and has a period of " + months + " months are made to the year " + lastYear
                    + ", and can not be past " + LAST_YEAR);
        }
        final LocalDate settled = change.date().plusMonths(FIFTY_YEARS_MONTHS);
        final LocalDate wanted = (settled.isAfter(earliest) ? settled : earliest).plusMonths(more);
        final List<CouponSegment> segments = given.stream().map(PerpetualDates::forward).toList();
        final int coupons = Math.toIntExact(cycle / months);
        return new PerpetualDates(horizon(segments.getLast(), wanted, cycle, coupons), coupons, segments);
    }

    /// The whole months of the last segment's period, refused where its coupons cannot repeat.
    private static int monthsOf(final CouponSegment last) {
        if (last.coupon().timing() != CouponTiming.PERIODIC) {
            throw new IllegalArgumentException("coupons: the last segment of a perpetual leg, from " + last.startDate()
                    + ", must pay each period, or nothing follows it");
        }
        final Period period = last.schedule().period();
        if (period.get(ChronoUnit.DAYS) != 0 || period.toTotalMonths() > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("schedule: the last segment of a perpetual leg must have a period in "
                    + "months, not " + period + ": periods in days need not be equal, so no cycle of them repeats");
        }
        return Math.toIntExact(period.toTotalMonths());
    }

    /// The last date on which the leg, or an option on it, changes.
    private static Change lastChange(final LocalDate startDate, final List<CouponSegment> segments,
            final List<EmbeddedOption> options) {
        final CouponSegment last = segments.getLast();
        final LocalDate repeatsFrom = last.coupon().repeatsFrom().orElseThrow(() -> new IllegalArgumentException(
                "coupon: the last coupon of a perpetual leg must say from when it repeats, and this one does not: "
                        + last.coupon()));
        final List<Change> changes = new ArrayList<>();
        changes.add(new Change("startDate", startDate));
        changes.add(new Change("coupons", last.startDate()));
        changes.add(new Change("coupon", repeatsFrom));
        last.schedule().firstRegularDate().ifPresent(date -> changes.add(new Change("firstRegularDate", date)));
        last.schedule().exCoupon().ifPresent(rule -> rule.replacements().keySet()
                .forEach(date -> changes.add(new Change("exCoupon", date))));
        options.forEach(option -> changes.add(new Change("options", option.getExpirationDate())));
        Change latest = changes.getFirst();
        for (final Change change : changes) {
            latest = change.date().isAfter(latest.date()) ? change : latest;
        }
        return latest;
    }

    /// A segment with its dates counted forward, and calendars that have an answer for every year.
    private static CouponSegment forward(final CouponSegment segment) {
        final ScheduleTerms schedule = segment.schedule();
        final Optional<ExCouponRule> exCoupon = schedule.exCoupon().map(rule -> rule.toBuilder()
                .setCalendar(new WeekendsBeyondCoverage(rule.calendar())).build());
        return new CouponSegment(segment.startDate(), segment.coupon(), schedule.toBuilder()
                .setStub(StubConvention.SHORT_FINAL)
                .setCalendar(new WeekendsBeyondCoverage(schedule.calendar()))
                .setExCoupon(exCoupon).build());
    }

    /// The first regular date on or after the one wanted, or one cycle later where the cycle that ends on it would
    /// hold a day too few.
    private static LocalDate horizon(final CouponSegment last, final LocalDate wanted, final long cycle,
            final int coupons) {
        final List<SchedulePeriod> periods;
        try {
            periods = last.schedule().schedule(last.startDate(),
                    wanted.plusMonths(cycle + last.schedule().period().toTotalMonths() + 1)).getPeriods();
        } catch (final IllegalArgumentException e) {
            throw new IllegalArgumentException("schedule: the segment from " + last.startDate() + ", with no maturity: "
                    + e.getMessage(), e);
        }
        int index = 0;
        while (periods.get(index).getEndDate().isBefore(wanted)) {
            index++;
        }
        final LocalDate end = periods.get(index).getEndDate();
        final LocalDate start = periods.get(index - coupons + 1).getStartDate();
        return cycle <= FIFTY_YEARS_MONTHS && lacksLeapDay(start, end, cycle)
                ? periods.get(index + coupons).getEndDate() : end;
    }

    /// Whether a cycle holds a day less than its four-year cycles have, as one does that spans the end of February of a
    /// year that the four-year rule makes a leap year and the century rule does not. One of month ends that ends on 28
    /// February of such a year does too.
    private static boolean lacksLeapDay(final LocalDate start, final LocalDate end, final long cycle) {
        return ChronoUnit.DAYS.between(start, end) < cycle / LEAP_CYCLE_MONTHS * DAYS_IN_LEAP_CYCLE;
    }

    private static int gcd(final int first, final int second) {
        return second == 0 ? first : gcd(second, first % second);
    }

    /// A date on which something of the leg changes, and what.
    private record Change(String name, LocalDate date) {
    }
}
