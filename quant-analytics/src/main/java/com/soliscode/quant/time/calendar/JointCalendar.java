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

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/// The union of holiday calendars: a date is a holiday if it is a holiday in any of them, and a business day only if
/// it is a business day in all of them. A payment that must settle in two markets uses the union of their
/// calendars. Make one with [Calendars#join(Calendar...)]. It covers the years all of its calendars cover, and for a
/// date in any other year [#isHoliday(LocalDate)] throws [YearNotCoveredException] naming the joint calendar.
///
/// Its weekend days and holidays are those of every calendar it joins, and its working weekend days those on which
/// every calendar it joins is open, so it is equal to any calendar with the same rules
/// ([AbstractCalendar#equals(Object)]). It answers [#isHoliday(LocalDate)] from the calendars themselves, so
/// that equality is exact only when each calendar joined decides its holidays by its weekend days and holidays, as
/// every calendar in the library does; a joined calendar that overrides `isHoliday` makes it the exception to the
/// rule in [AbstractCalendar] that such a calendar overrides `equals`.
/// A working weekend day on which a holiday falls is not one of its working weekend days, so a calendar that keeps
/// such a date in its set answers as it does and still compares unequal.
///
/// @author evanbergstrom
/// @since 0.1.1
public final class JointCalendar extends AbstractCalendar {

    private final List<Calendar> calendars;

    private final List<DayOfWeek> weekendDays;

    private final List<Holiday> holidays;

    private final YearRange coveredYears;

    private final Set<LocalDate> workingWeekendDays;

    /// Creates the union of the calendars given. A joint calendar among them is replaced by the calendars it joins,
    /// and a calendar given twice is kept once.
    ///
    /// @param calendarsArg the calendars to join, at least one, with at least one year all of them cover
    /// @throws IllegalArgumentException if no calendar is given, or the calendars share no year
    JointCalendar(final List<? extends Calendar> calendarsArg) {
        this(flatten(calendarsArg));
    }

    private JointCalendar(final Set<Calendar> flattened) {
        super(flattened.stream().map(Calendar::getName).collect(Collectors.joining(" + ")));
        this.calendars = List.copyOf(flattened);
        final Set<DayOfWeek> weekend = new LinkedHashSet<>();
        final Set<Holiday> all = new LinkedHashSet<>();
        for (final Calendar calendar : calendars) {
            weekend.addAll(calendar.getWeekendDays());
            all.addAll(calendar.getHolidays());
        }
        this.weekendDays = List.copyOf(weekend);
        this.holidays = List.copyOf(all);
        YearRange covered = YearRange.ALL;
        for (final Calendar calendar : calendars) {
            try {
                covered = covered.intersection(calendar.getCoveredYears());
            } catch (final IllegalArgumentException e) {
                throw new IllegalArgumentException("calendars cover no year in common: " + getName(), e);
            }
        }
        this.coveredYears = covered;
        final Set<LocalDate> working = new HashSet<>();
        for (final Calendar calendar : calendars) {
            for (final LocalDate date : calendar.getWorkingWeekendDays()) {
                if (covered.contains(date.getYear()) && isOpenInEach(date)) {
                    working.add(date);
                }
            }
        }
        this.workingWeekendDays = Set.copyOf(working);
    }

    private boolean isOpenInEach(final LocalDate date) {
        for (final Calendar calendar : calendars) {
            if (calendar.isHoliday(date)) {
                return false;
            }
        }
        return true;
    }

    private static Set<Calendar> flatten(final List<? extends Calendar> calendarsArg) {
        Objects.requireNonNull(calendarsArg, "calendars");
        if (calendarsArg.isEmpty()) {
            throw new IllegalArgumentException("calendars must not be empty");
        }
        final Set<Calendar> flattened = new LinkedHashSet<>();
        for (final Calendar calendar : calendarsArg) {
            Objects.requireNonNull(calendar, "calendars must not contain null");
            if (calendar instanceof JointCalendar joint) {
                flattened.addAll(joint.calendars);
            } else {
                flattened.add(calendar);
            }
        }
        return flattened;
    }

    /// Gets the calendars this one joins.
    ///
    /// @return the calendars, unmodifiable
    public List<Calendar> getCalendars() {
        return calendars;
    }

    /// {@inheritDoc}
    /// The holidays of every calendar joined.
    @Override
    public List<Holiday> getHolidays() {
        return holidays;
    }

    /// {@inheritDoc}
    /// The weekend days of every calendar joined.
    @Override
    public List<DayOfWeek> getWeekendDays() {
        return weekendDays;
    }

    /// {@inheritDoc}
    /// The working weekend days of the calendars joined, within the years they all cover, on which none of them is
    /// closed.
    @Override
    public Set<LocalDate> getWorkingWeekendDays() {
        return workingWeekendDays;
    }

    /// {@inheritDoc}
    /// The years all of the calendars joined cover.
    @Override
    public YearRange getCoveredYears() {
        return coveredYears;
    }

    /// {@inheritDoc}
    /// A date is a holiday if any calendar joined says it is, so a calendar that decides its holidays by more than
    /// its list of holidays is still followed.
    @Override
    public boolean isHoliday(final LocalDate date) {
        if (!coveredYears.contains(date.getYear())) {
            throw new YearNotCoveredException(getName(), date.getYear(), coveredYears);
        }
        for (final Calendar calendar : calendars) {
            if (calendar.isHoliday(date)) {
                return true;
            }
        }
        return false;
    }
}
