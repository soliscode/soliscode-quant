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
package com.soliscode.quant.time.calendar;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;
import java.time.MonthDay;
import java.time.Year;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/// Holidays made from a date, a weekday, a table or other holidays: the rules that more than one calendar uses,
/// written once. A holiday made here is a value: two made from equal parts in the same way are equal, so calendars
/// built from them compare equal ([AbstractCalendar#equals(Object)]).
///
/// The holidays made from others take one of two kinds. The filtering ones ([#startingIn(Holiday, int)],
/// [#endingIn(Holiday, int)], [#exceptIn(Holiday, Set)]) keep every date of the holiday in the years they keep, a
/// table's or a group's included. The moving ones ([#observedSundayToMonday(Holiday)],
/// [#observedWeekendToMonday(Holiday)], [#observedNearestWeekday(Holiday)]) and [#substituted(String, Set, Set)] move
/// one date a year, and refuse a holiday of several dates ([Holiday#hasSeveralDates()]).
///
/// A holiday answers outside the years it covers and in a year it does not exist: [Holiday#existsInYear(int)] is
/// `false` there and [Holiday#observedDatesIn(int)] empty. Its `dateForYear` and `observedDateForYear` throw
/// `IllegalArgumentException` for a year in which it does not exist.
///
/// @author evanbergstrom
/// @since 0.1.1
public final class Holidays {

    /// The ordinal that [#nthDayOfWeek(String, Month, int, DayOfWeek)] takes for the last such day of the month.
    public static final int LAST = -1;

    private static final int MAX_ORDINAL = 5;

    private static final int DAYS_IN_WEEK = 7;

    private Holidays() {
    }

    /// The same date each year, not moved at a weekend.
    ///
    /// @param name the holiday's name
    /// @param month the month
    /// @param day the day of the month; 29 February exists only in leap years
    /// @return the holiday
    /// @throws IllegalArgumentException if the month never has the day (30 February)
    public static Holiday fixed(final String name, final Month month, final int day) {
        return new Fixed(Objects.requireNonNull(name, "name"), monthDay(month, day));
    }

    /// The first to fifth, or the last ([#LAST]), such day of the week in a month: the fourth Thursday of November,
    /// the last Monday of May. In a year whose month has no fifth such day, a fifth has no date.
    ///
    /// @param name the holiday's name
    /// @param month the month
    /// @param ordinal 1 to 5, or [#LAST]
    /// @param dayOfWeek the day of the week
    /// @return the holiday
    /// @throws IllegalArgumentException if `ordinal` is not 1 to 5 or [#LAST]
    public static Holiday nthDayOfWeek(final String name, final Month month, final int ordinal,
            final DayOfWeek dayOfWeek) {
        if (ordinal != LAST && (ordinal < 1 || ordinal > MAX_ORDINAL)) {
            throw new IllegalArgumentException("ordinal must be 1 to 5, or -1 for the last: " + ordinal);
        }
        return new NthDayOfWeek(Objects.requireNonNull(name, "name"), Objects.requireNonNull(month, "month"),
            ordinal, Objects.requireNonNull(dayOfWeek, "dayOfWeek"));
    }

    /// The first such day of the week on or after a date: Sweden's Midsummer Eve, the Friday on or after 19 June.
    /// The date of 29 February is 28 February in a year that is not a leap year.
    ///
    /// @param name the holiday's name
    /// @param month the month of the date
    /// @param day the day of the month of the date
    /// @param dayOfWeek the day of the week
    /// @return the holiday
    /// @throws IllegalArgumentException if the month never has the day
    public static Holiday dayOfWeekOnOrAfter(final String name, final Month month, final int day,
            final DayOfWeek dayOfWeek) {
        return new DayOfWeekNear(Objects.requireNonNull(name, "name"), monthDay(month, day),
            Objects.requireNonNull(dayOfWeek, "dayOfWeek"), true);
    }

    /// The last such day of the week on or before a date: Victoria Day, the Monday on or before 24 May. The date of
    /// 29 February is 28 February in a year that is not a leap year.
    ///
    /// @param name the holiday's name
    /// @param month the month of the date
    /// @param day the day of the month of the date
    /// @param dayOfWeek the day of the week
    /// @return the holiday
    /// @throws IllegalArgumentException if the month never has the day
    public static Holiday dayOfWeekOnOrBefore(final String name, final Month month, final int day,
            final DayOfWeek dayOfWeek) {
        return new DayOfWeekNear(Objects.requireNonNull(name, "name"), monthDay(month, day),
            Objects.requireNonNull(dayOfWeek, "dayOfWeek"), false);
    }

    /// The holiday from a later first year: it exists in a year only if `holiday` does and the year is
    /// `startYear` or later. A market that first closed for a holiday after it became law uses it.
    ///
    /// @param holiday the holiday
    /// @param startYear the first year it is kept
    /// @return the holiday from `startYear`
    public static Holiday startingIn(final Holiday holiday, final int startYear) {
        return new Filtered(Objects.requireNonNull(holiday, "holiday"), startYear, LocalDate.MAX.getYear(), Set.of());
    }

    /// The holiday until a last year: it exists in a year only if `holiday` does and the year is `lastYear` or
    /// earlier. A holiday that is abolished uses it.
    ///
    /// @param holiday the holiday
    /// @param lastYear the last year it is kept
    /// @return the holiday until `lastYear`
    public static Holiday endingIn(final Holiday holiday, final int lastYear) {
        return new Filtered(Objects.requireNonNull(holiday, "holiday"), LocalDate.MIN.getYear(), lastYear, Set.of());
    }

    /// The holiday in every year it exists except the given ones, in which it is a business day.
    ///
    /// @param holiday the holiday
    /// @param years the years in which it is not kept
    /// @return the holiday without those years
    public static Holiday exceptIn(final Holiday holiday, final Set<Integer> years) {
        return new Filtered(Objects.requireNonNull(holiday, "holiday"), LocalDate.MIN.getYear(),
            LocalDate.MAX.getYear(), Set.copyOf(Objects.requireNonNull(years, "years")));
    }

    /// The holiday observed on the following Monday when it falls on a Sunday, and on its own date otherwise. A
    /// holiday on a Saturday is not moved, so no weekday is lost for it: the rule of the Federal Reserve Banks.
    ///
    /// @param holiday the holiday, of one date a year, whose own date ([Holiday#dateForYear(int)]) is the one moved
    /// @return the holiday observed by that rule
    /// @throws IllegalArgumentException if the holiday has several dates a year
    public static Holiday observedSundayToMonday(final Holiday holiday) {
        return new Moved(oneDate(holiday), Move.SUNDAY_TO_MONDAY);
    }

    /// The holiday observed on the following Monday when it falls on a Saturday or a Sunday, and on its own date
    /// otherwise.
    ///
    /// @param holiday the holiday, of one date a year, whose own date ([Holiday#dateForYear(int)]) is the one moved
    /// @return the holiday observed by that rule
    /// @throws IllegalArgumentException if the holiday has several dates a year
    public static Holiday observedWeekendToMonday(final Holiday holiday) {
        return new Moved(oneDate(holiday), Move.WEEKEND_TO_MONDAY);
    }

    /// The holiday observed on the Friday before when it falls on a Saturday, on the Monday after when it falls on
    /// a Sunday, and on its own date otherwise.
    ///
    /// @param holiday the holiday, of one date a year, whose own date ([Holiday#dateForYear(int)]) is the one moved
    /// @return the holiday observed by that rule
    /// @throws IllegalArgumentException if the holiday has several dates a year
    public static Holiday observedNearestWeekday(final Holiday holiday) {
        return new Moved(oneDate(holiday), Move.NEAREST_WEEKDAY);
    }

    /// A group of holidays whose substitutes depend on each other: Christmas and Boxing Day in London, whose
    /// substitutes for a weekend fall on the 27th and 28th. For each year, the members' own dates
    /// ([Holiday#dateForYear(int)], in the years either side too, where each exists) are taken in date order, and
    /// members on the same date are one date. Each date that falls on a day of `movedFrom` is observed on the first
    /// later day that is neither a day of `movedFrom` nor one of the group's dates, its members' or a substitute
    /// already given. The group is observed on each date that results: a date not moved, and each substitute.
    /// It covers the years its members all cover, and has no date outside them. Its own dates in a year
    /// ([Holiday#existsInYear(int)], [Holiday#dateForYear(int)]) are its members' dates of that year; its observed
    /// dates ([Holiday#observedDatesIn(int)]) are those that fall in the year, a substitute for a date of the year
    /// before among them.
    ///
    /// @param name the group's name
    /// @param movedFrom the days of the week from which a holiday is moved; not every day
    /// @param holidays the members, each of one date a year
    /// @return the group, a holiday of several dates a year
    /// @throws IllegalArgumentException if `holidays` is empty, a member has several dates a year, the members share
    ///     no year, or `movedFrom` holds every day of the week
    public static Holiday substituted(final String name, final Set<DayOfWeek> movedFrom,
            final Set<? extends Holiday> holidays) {
        Objects.requireNonNull(name, "name");
        final Set<DayOfWeek> moved = Set.copyOf(Objects.requireNonNull(movedFrom, "movedFrom"));
        if (moved.size() == DAYS_IN_WEEK) {
            throw new IllegalArgumentException("movedFrom must leave a day of the week to move to: " + moved);
        }
        final Set<Holiday> members = Set.copyOf(Objects.requireNonNull(holidays, "holidays"));
        if (members.isEmpty()) {
            throw new IllegalArgumentException("holidays must not be empty");
        }
        YearRange covered = YearRange.ALL;
        for (final Holiday member : members) {
            oneDate(member);
            covered = covered.intersection(member.getCoveredYears());
        }
        return new Substituted(name, moved, members);
    }

    /// A table of each year's holidays, as the observed dates its source publishes (`2024-02-12`), substitutes
    /// included: lunar and Islamic holidays, holidays a government sets each year. It covers `years`, and has no
    /// date outside them.
    ///
    /// @param name the table's name
    /// @param years the years the table covers
    /// @param isoDates the dates, in ISO form
    /// @return the table, a holiday of several dates a year
    /// @throws IllegalArgumentException if no date is given, or a date does not parse, falls outside `years` or is
    ///     given twice
    public static Holiday published(final String name, final YearRange years, final String... isoDates) {
        Objects.requireNonNull(years, "years");
        return new Table(Objects.requireNonNull(name, "name"), years, dates(years, isoDates));
    }

    /// A record of one-off days, as the dates its source publishes: a jubilee, a state funeral, a day of mourning. It
    /// covers every year, since no calendar knows the one-off days to come: a year with no date listed has none.
    ///
    /// @param name the record's name
    /// @param isoDates the dates, in ISO form
    /// @return the record, a holiday of several dates a year
    /// @throws IllegalArgumentException if no date is given, or a date does not parse or is given twice
    public static Holiday oneOff(final String name, final String... isoDates) {
        return new Table(Objects.requireNonNull(name, "name"), YearRange.ALL, dates(YearRange.ALL, isoDates));
    }

    /// One holiday before a year and another from it: a published table followed by the rules that project it.
    /// It covers from the first year `earlier` covers to the last year `later` covers.
    ///
    /// @param earlier the holiday before `year`
    /// @param year the first year of `later`
    /// @param later the holiday from `year`
    /// @return the two joined at `year`
    /// @throws IllegalArgumentException if `earlier` does not cover the year before `year`, or `later` does not
    ///     cover `year`
    public static Holiday replacedFrom(final Holiday earlier, final int year, final Holiday later) {
        Objects.requireNonNull(earlier, "earlier");
        Objects.requireNonNull(later, "later");
        if (!earlier.getCoveredYears().contains(year - 1)) {
            throw new IllegalArgumentException("earlier must cover " + (year - 1) + ": it covers "
                + earlier.getCoveredYears());
        }
        if (!later.getCoveredYears().contains(year)) {
            throw new IllegalArgumentException("later must cover " + year + ": it covers " + later.getCoveredYears());
        }
        return new ReplacedFrom(earlier, year, later);
    }

    private static MonthDay monthDay(final Month month, final int day) {
        Objects.requireNonNull(month, "month");
        try {
            return MonthDay.of(month, day);
        } catch (final DateTimeException e) {
            throw new IllegalArgumentException("day " + day + " is not a day of " + month, e);
        }
    }

    private static Holiday oneDate(final Holiday holiday) {
        Objects.requireNonNull(holiday, "holiday");
        if (holiday.hasSeveralDates()) {
            throw new IllegalArgumentException("holiday must have one date a year: " + holiday.getName());
        }
        return holiday;
    }

    private static Set<LocalDate> dates(final YearRange years, final String... isoDates) {
        Objects.requireNonNull(isoDates, "isoDates");
        if (isoDates.length == 0) {
            throw new IllegalArgumentException("isoDates must not be empty");
        }
        final Set<LocalDate> dates = new HashSet<>();
        for (final String iso : isoDates) {
            final LocalDate date;
            try {
                date = LocalDate.parse(Objects.requireNonNull(iso, "isoDates must not contain null"));
            } catch (final DateTimeParseException e) {
                throw new IllegalArgumentException("isoDates: not a date: " + iso, e);
            }
            if (!years.contains(date.getYear())) {
                throw new IllegalArgumentException("isoDates: " + iso + " is outside the years " + years);
            }
            if (!dates.add(date)) {
                throw new IllegalArgumentException("isoDates: " + iso + " is given twice");
            }
        }
        return Set.copyOf(dates);
    }

    /// Whether `date` is the observed date of `holiday` in its own year or the year either side, in a year it covers:
    /// as [Holiday#observedDatesIn(int)] has none outside them.
    private static boolean isObservedOn(final Holiday holiday, final LocalDate date) {
        if (!holiday.getCoveredYears().contains(date.getYear())) {
            return false;
        }
        final int first = Math.max(date.getYear() - 1, LocalDate.MIN.getYear());
        final int last = Math.min(date.getYear() + 1, LocalDate.MAX.getYear());
        for (int year = first; year <= last; year++) {
            if (holiday.existsInYear(year) && holiday.observedDateForYear(year).equals(date)) {
                return true;
            }
        }
        return false;
    }

    private static void requireExists(final Holiday holiday, final int year) {
        if (!holiday.existsInYear(year)) {
            throw new IllegalArgumentException(holiday.getName() + " is not a holiday in " + year);
        }
    }

    private static LocalDate first(final Holiday holiday, final Set<LocalDate> dates, final int year) {
        if (dates.isEmpty()) {
            throw new IllegalArgumentException(holiday.getName() + " is not a holiday in " + year);
        }
        return new TreeSet<>(dates).first();
    }

    /// See [#fixed(String, Month, int)].
    private record Fixed(String name, MonthDay monthDay) implements Holiday {

        @Override
        public String getName() {
            return name;
        }

        @Override
        public boolean existsInYear(final int year) {
            return getCoveredYears().contains(year) && monthDay.isValidYear(year);
        }

        @Override
        public boolean isHoliday(final LocalDate date) {
            return MonthDay.from(date).equals(monthDay);
        }

        @Override
        public LocalDate dateForYear(final int year) {
            requireExists(this, year);
            return monthDay.atYear(year);
        }
    }

    /// See [#nthDayOfWeek(String, Month, int, DayOfWeek)].
    private record NthDayOfWeek(String name, Month month, int ordinal, DayOfWeek dayOfWeek) implements Holiday {

        @Override
        public String getName() {
            return name;
        }

        /// A month has every day of the week four times, and some a fifth: the fifth exists when it is in the month.
        /// The day is worked out within the month, never as a date past it, which `LocalDate.MAX`'s year has none of.
        @Override
        public boolean existsInYear(final int year) {
            return getCoveredYears().contains(year)
                && (ordinal == LAST || dayOfMonth(year) <= month.length(Year.isLeap(year)));
        }

        @Override
        public boolean isHoliday(final LocalDate date) {
            return existsInYear(date.getYear()) && date(date.getYear()).equals(date);
        }

        @Override
        public LocalDate dateForYear(final int year) {
            requireExists(this, year);
            return date(year);
        }

        /// The date in a year the holiday exists in.
        private LocalDate date(final int year) {
            if (ordinal == LAST) {
                return LocalDate.of(year, month, 1).with(TemporalAdjusters.lastInMonth(dayOfWeek));
            }
            return LocalDate.of(year, month, dayOfMonth(year));
        }

        /// The day of the month of the `ordinal`th such day, past the month's last day when it has no such day.
        private int dayOfMonth(final int year) {
            return LocalDate.of(year, month, 1).with(TemporalAdjusters.firstInMonth(dayOfWeek)).getDayOfMonth()
                + DAYS_IN_WEEK * (ordinal - 1);
        }
    }

    /// See [#dayOfWeekOnOrAfter(String, Month, int, DayOfWeek)] and
    /// [#dayOfWeekOnOrBefore(String, Month, int, DayOfWeek)].
    private record DayOfWeekNear(String name, MonthDay monthDay, DayOfWeek dayOfWeek, boolean after)
            implements Holiday {

        @Override
        public String getName() {
            return name;
        }

        /// The date of its own year, or of the year either side for a rule that crosses the year's end.
        @Override
        public boolean isHoliday(final LocalDate date) {
            final int first = Math.max(date.getYear() - 1, LocalDate.MIN.getYear());
            final int last = Math.min(date.getYear() + 1, LocalDate.MAX.getYear());
            for (int year = first; year <= last; year++) {
                if (existsInYear(year) && dateForYear(year).equals(date)) {
                    return true;
                }
            }
            return false;
        }

        /// Every year but one whose date would fall outside `LocalDate`'s range: the Monday on or after 31 December
        /// of its last year, when that is not a Monday.
        @Override
        public boolean existsInYear(final int year) {
            if (!getCoveredYears().contains(year)) {
                return false;
            }
            final long epochDay = monthDay.atYear(year).toEpochDay() + daysToDate(year);
            return epochDay >= LocalDate.MIN.toEpochDay() && epochDay <= LocalDate.MAX.toEpochDay();
        }

        @Override
        public LocalDate dateForYear(final int year) {
            requireExists(this, year);
            return monthDay.atYear(year).plusDays(daysToDate(year));
        }

        /// The days from the month and day to the date: forward to the day of the week, or back to it.
        private int daysToDate(final int year) {
            final int from = monthDay.atYear(year).getDayOfWeek().getValue();
            return after ? Math.floorMod(dayOfWeek.getValue() - from, DAYS_IN_WEEK)
                : -Math.floorMod(from - dayOfWeek.getValue(), DAYS_IN_WEEK);
        }
    }

    /// See [#startingIn(Holiday, int)], [#endingIn(Holiday, int)] and [#exceptIn(Holiday, Set)]: the holiday in the
    /// years from `first` to `last` that are not `except`.
    private record Filtered(Holiday holiday, int first, int last, Set<Integer> except) implements Holiday {

        private boolean kept(final int year) {
            return year >= first && year <= last && !except.contains(year);
        }

        @Override
        public String getName() {
            return holiday.getName();
        }

        @Override
        public YearRange getCoveredYears() {
            return holiday.getCoveredYears();
        }

        @Override
        public boolean hasSeveralDates() {
            return holiday.hasSeveralDates();
        }

        @Override
        public boolean existsInYear(final int year) {
            return kept(year) && holiday.existsInYear(year);
        }

        @Override
        public boolean isHoliday(final LocalDate date) {
            return kept(date.getYear()) && holiday.isHoliday(date);
        }

        @Override
        public boolean isObserved(final LocalDate date) {
            if (holiday.hasSeveralDates()) {
                return kept(date.getYear()) && holiday.isObserved(date);
            }
            return isObservedOn(this, date);
        }

        @Override
        public LocalDate dateForYear(final int year) {
            requireExists(this, year);
            return holiday.dateForYear(year);
        }

        /// The first observed date: for a holiday of several dates, the first of those kept, which may be a
        /// substitute in a year of no date of its own (a group's Saturday 31 December observed on 2 January).
        @Override
        public LocalDate observedDateForYear(final int year) {
            if (holiday.hasSeveralDates()) {
                return Holidays.first(this, observedDatesIn(year), year);
            }
            requireExists(this, year);
            return holiday.observedDateForYear(year);
        }

        @Override
        public Set<LocalDate> observedDatesIn(final int year) {
            if (holiday.hasSeveralDates()) {
                return kept(year) ? holiday.observedDatesIn(year) : Set.of();
            }
            return Holiday.super.observedDatesIn(year);
        }
    }

    /// How [Moved] moves a date at a weekend.
    private enum Move {
        SUNDAY_TO_MONDAY, WEEKEND_TO_MONDAY, NEAREST_WEEKDAY
    }

    /// See [#observedSundayToMonday(Holiday)], [#observedWeekendToMonday(Holiday)] and
    /// [#observedNearestWeekday(Holiday)].
    private record Moved(Holiday holiday, Move move) implements Holiday {

        @Override
        public String getName() {
            return holiday.getName();
        }

        @Override
        public YearRange getCoveredYears() {
            return holiday.getCoveredYears();
        }

        @Override
        public boolean existsInYear(final int year) {
            return holiday.existsInYear(year);
        }

        @Override
        public boolean isHoliday(final LocalDate date) {
            return holiday.isHoliday(date);
        }

        @Override
        public boolean isObserved(final LocalDate date) {
            return isObservedOn(this, date);
        }

        @Override
        public LocalDate dateForYear(final int year) {
            return holiday.dateForYear(year);
        }

        @Override
        public LocalDate observedDateForYear(final int year) {
            final LocalDate date = holiday.dateForYear(year);
            return switch (date.getDayOfWeek()) {
                case SATURDAY -> switch (move) {
                    case SUNDAY_TO_MONDAY -> date;
                    case WEEKEND_TO_MONDAY -> date.plusDays(2);
                    case NEAREST_WEEKDAY -> date.minusDays(1);
                };
                case SUNDAY -> date.plusDays(1);
                default -> date;
            };
        }
    }

    /// See [#substituted(String, Set, Set)].
    private record Substituted(String name, Set<DayOfWeek> movedFrom, Set<Holiday> members) implements Holiday {

        @Override
        public String getName() {
            return name;
        }

        @Override
        public YearRange getCoveredYears() {
            YearRange covered = YearRange.ALL;
            for (final Holiday member : members) {
                covered = covered.intersection(member.getCoveredYears());
            }
            return covered;
        }

        @Override
        public boolean hasSeveralDates() {
            return true;
        }

        /// Whether a member has its own date in the year. A year whose only observed date is a substitute for a date
        /// of the year before (a Saturday 31 December observed on 2 January) has none of its own: that substitute is
        /// in [#observedDatesIn(int)].
        @Override
        public boolean existsInYear(final int year) {
            return !ownDatesIn(year).isEmpty();
        }

        @Override
        public boolean isHoliday(final LocalDate date) {
            return ownDatesIn(date.getYear()).contains(date);
        }
        @Override
        public boolean isObserved(final LocalDate date) {
            return observedDatesIn(date.getYear()).contains(date);
        }

        @Override
        public LocalDate dateForYear(final int year) {
            return first(this, ownDatesIn(year), year);
        }

        /// The members' own dates that fall in a covered year, from their rules of the year and the years either
        /// side: a member's rule of one year can give a date in the next (the Monday on or after 31 December).
        private Set<LocalDate> ownDatesIn(final int year) {
            if (!getCoveredYears().contains(year)) {
                return Set.of();
            }
            final Set<LocalDate> own = new HashSet<>();
            final int firstYear = Math.max(year - 1, LocalDate.MIN.getYear());
            final int lastYear = Math.min(year + 1, LocalDate.MAX.getYear());
            for (int y = firstYear; y <= lastYear; y++) {
                for (final Holiday member : members) {
                    if (member.existsInYear(y)) {
                        final LocalDate date = member.dateForYear(y);
                        if (date.getYear() == year) {
                            own.add(date);
                        }
                    }
                }
            }
            return own;
        }

        @Override
        public LocalDate observedDateForYear(final int year) {
            return first(this, observedDatesIn(year), year);
        }

        /// The observed dates in a covered year, from the members' own dates of the year and the years either side,
        /// whatever years those cover: the substitutes of a covered year depend on them.
        @Override
        public Set<LocalDate> observedDatesIn(final int year) {
            if (!getCoveredYears().contains(year)) {
                return Set.of();
            }
            final TreeSet<LocalDate> own = new TreeSet<>();
            final int firstYear = Math.max(year - 1, LocalDate.MIN.getYear());
            final int lastYear = Math.min(year + 1, LocalDate.MAX.getYear());
            for (int y = firstYear; y <= lastYear; y++) {
                for (final Holiday member : members) {
                    if (member.existsInYear(y)) {
                        own.add(member.dateForYear(y));
                    }
                }
            }
            final Set<LocalDate> taken = new HashSet<>(own);
            final List<LocalDate> observed = new ArrayList<>();
            for (final LocalDate date : own) {
                if (movedFrom.contains(date.getDayOfWeek())) {
                    LocalDate substitute = date.plusDays(1);
                    while (movedFrom.contains(substitute.getDayOfWeek()) || taken.contains(substitute)) {
                        substitute = substitute.plusDays(1);
                    }
                    taken.add(substitute);
                    observed.add(substitute);
                } else {
                    observed.add(date);
                }
            }
            final Set<LocalDate> inYear = new HashSet<>();
            for (final LocalDate date : observed) {
                if (date.getYear() == year) {
                    inYear.add(date);
                }
            }
            return Set.copyOf(inYear);
        }
    }

    /// See [#published(String, YearRange, String...)] and [#oneOff(String, String...)].
    private record Table(String name, YearRange years, Set<LocalDate> dates) implements Holiday {

        @Override
        public String getName() {
            return name;
        }

        @Override
        public YearRange getCoveredYears() {
            return years;
        }

        @Override
        public boolean hasSeveralDates() {
            return true;
        }

        @Override
        public boolean existsInYear(final int year) {
            return !observedDatesIn(year).isEmpty();
        }

        @Override
        public boolean isHoliday(final LocalDate date) {
            return dates.contains(date);
        }

        @Override
        public boolean isObserved(final LocalDate date) {
            return dates.contains(date);
        }

        @Override
        public LocalDate dateForYear(final int year) {
            return first(this, observedDatesIn(year), year);
        }

        @Override
        public LocalDate observedDateForYear(final int year) {
            return dateForYear(year);
        }

        @Override
        public Set<LocalDate> observedDatesIn(final int year) {
            final Set<LocalDate> inYear = new HashSet<>();
            for (final LocalDate date : dates) {
                if (date.getYear() == year) {
                    inYear.add(date);
                }
            }
            return Set.copyOf(inYear);
        }
    }

    /// See [#replacedFrom(Holiday, int, Holiday)].
    private record ReplacedFrom(Holiday earlier, int year, Holiday later) implements Holiday {

        private Holiday in(final int y) {
            return y < year ? earlier : later;
        }

        @Override
        public String getName() {
            return later.getName();
        }

        @Override
        public YearRange getCoveredYears() {
            return new YearRange(earlier.getCoveredYears().first(), later.getCoveredYears().last());
        }

        @Override
        public boolean hasSeveralDates() {
            return earlier.hasSeveralDates() || later.hasSeveralDates();
        }

        @Override
        public boolean existsInYear(final int y) {
            return in(y).existsInYear(y);
        }

        @Override
        public boolean isHoliday(final LocalDate date) {
            return in(date.getYear()).isHoliday(date);
        }

        @Override
        public boolean isObserved(final LocalDate date) {
            if (hasSeveralDates()) {
                return observedDatesIn(date.getYear()).contains(date);
            }
            return isObservedOn(this, date);
        }

        @Override
        public LocalDate dateForYear(final int y) {
            return in(y).dateForYear(y);
        }

        @Override
        public LocalDate observedDateForYear(final int y) {
            return in(y).observedDateForYear(y);
        }

        /// A holiday of one date a year is observed by the rule of the year it belongs to, so a date observed across
        /// the year `year` begins comes from the rule of its own year. A holiday of several dates a year gives the
        /// dates in a year from the holiday of that year.
        @Override
        public Set<LocalDate> observedDatesIn(final int y) {
            if (hasSeveralDates()) {
                return in(y).observedDatesIn(y);
            }
            return Holiday.super.observedDatesIn(y);
        }
    }
}
