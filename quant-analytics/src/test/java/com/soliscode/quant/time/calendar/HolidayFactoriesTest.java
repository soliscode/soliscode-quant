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
import java.time.Month;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.calendar.us.USHolidays;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.SATURDAY;
import static java.time.DayOfWeek.SUNDAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/// The shared rules of `Holidays` (F-008 R-05, R-08; design sections 3 and 4), each against dates a source publishes
/// or a calendar count shown in the test.
@DisplayName("Tests for the holidays Holidays makes")
class HolidayFactoriesTest {

    private static final Set<DayOfWeek> WEEKEND = Set.of(SATURDAY, SUNDAY);

    /// England and Wales: Christmas Day and Boxing Day, substituted together (Banking and Financial Dealings Act
    /// 1971, Sch. 1, and the royal proclamations).
    private static final Holiday CHRISTMAS = Holidays.substituted("Christmas", WEEKEND,
        Set.of(WesternHolidays.CHRISTMAS_DAY, WesternHolidays.BOXING_DAY));

    private static LocalDate date(final int year, final int month, final int day) {
        return LocalDate.of(year, month, day);
    }

    @Test
    @DisplayName("fixed: the same date each year, refusing a day the month never has")
    void fixed() {
        final Holiday leap = Holidays.fixed("Leap Day", Month.FEBRUARY, 29);
        assertThat(leap.existsInYear(2024)).isTrue();
        assertThat(leap.existsInYear(2025)).isFalse();
        assertThat(leap.observedDatesIn(2025)).isEmpty();
        assertThat(leap.dateForYear(2024)).isEqualTo(date(2024, 2, 29));
        assertThatIllegalArgumentException().isThrownBy(() -> leap.dateForYear(2025));
        assertThatIllegalArgumentException().isThrownBy(() -> Holidays.fixed("x", Month.FEBRUARY, 30))
            .withMessageContaining("day 30");
        assertThat(WesternHolidays.LABOUR_DAY.isHoliday(date(2024, 5, 1))).isTrue();
        assertThat(Holidays.fixed("Labour Day", Month.MAY, 1)).isEqualTo(WesternHolidays.LABOUR_DAY);
    }

    @Test
    @DisplayName("nthDayOfWeek: the nth or last such day of the month")
    void nthDayOfWeek() {
        // Thanksgiving, the fourth Thursday of November (5 U.S.C. 6103(a)): 28 November 2024 (OPM's 2024 list).
        assertThat(Holidays.nthDayOfWeek("Thanksgiving", Month.NOVEMBER, 4, DayOfWeek.THURSDAY).dateForYear(2024))
            .isEqualTo(date(2024, 11, 28));
        // The first and last Mondays of May, England and Wales' early May and spring bank holidays: 6 and 27 May
        // 2024 (gov.uk, bank-holidays.json).
        assertThat(Holidays.nthDayOfWeek("Early May", Month.MAY, 1, MONDAY).dateForYear(2024))
            .isEqualTo(date(2024, 5, 6));
        assertThat(Holidays.nthDayOfWeek("Spring", Month.MAY, Holidays.LAST, MONDAY).dateForYear(2024))
            .isEqualTo(date(2024, 5, 27));
        // May 2024's Mondays are the 6th, 13th, 20th and 27th, so it has no fifth; September 2024's fifth is the 30th.
        final Holiday fifth = Holidays.nthDayOfWeek("Fifth Monday", Month.MAY, 5, MONDAY);
        assertThat(fifth.existsInYear(2024)).isFalse();
        assertThat(fifth.isHoliday(date(2024, 6, 3))).isFalse();
        assertThat(Holidays.nthDayOfWeek("Fifth Monday", Month.SEPTEMBER, 5, MONDAY).dateForYear(2024))
            .isEqualTo(date(2024, 9, 30));
        // The last year of LocalDate has no year after it to step into: its December has a fifth Monday exactly when
        // its last Monday is after the 28th.
        final int lastYear = LocalDate.MAX.getYear();
        final Holiday fifthInDecember = Holidays.nthDayOfWeek("Fifth Monday", Month.DECEMBER, 5, MONDAY);
        assertThat(fifthInDecember.existsInYear(lastYear)).isEqualTo(LocalDate.of(lastYear, 12, 1)
            .with(TemporalAdjusters.lastInMonth(MONDAY)).getDayOfMonth() > 28);
        assertThat(fifthInDecember.isHoliday(LocalDate.MAX)).isEqualTo(LocalDate.MAX.getDayOfWeek() == MONDAY
            && LocalDate.MAX.getDayOfMonth() > 28);
        // A year outside LocalDate's range is not covered, so no rule exists in it, the last such day and a fixed
        // date included.
        assertThat(WesternHolidays.NEW_YEARS_DAY.existsInYear(lastYear + 1)).isFalse();
        assertThat(WesternHolidays.NEW_YEARS_DAY.existsInYear(LocalDate.MIN.getYear() - 1)).isFalse();
        final Holiday lastMonday = Holidays.nthDayOfWeek("Last Monday", Month.MAY, Holidays.LAST, MONDAY);
        assertThat(lastMonday.existsInYear(lastYear + 1)).isFalse();
        assertThat(fifthInDecember.existsInYear(lastYear + 1)).isFalse();
        assertThat(lastMonday.existsInYear(LocalDate.MIN.getYear() - 1)).isFalse();
        for (final int ordinal : new int[] {0, 6, -2}) {
            assertThatIllegalArgumentException()
                .isThrownBy(() -> Holidays.nthDayOfWeek("x", Month.MAY, ordinal, MONDAY))
                .withMessageContaining("ordinal");
        }
    }

    @Test
    @DisplayName("dayOfWeekOnOrAfter and OnOrBefore: the first such day either side of a date")
    void dayOfWeekNear() {
        // Victoria Day, the Monday before 25 May (Holidays Act, R.S.C. 1985, c. H-5, s. 2): 20 May 2024, 19 May 2025.
        final Holiday victoria = Holidays.dayOfWeekOnOrBefore("Victoria Day", Month.MAY, 24, MONDAY);
        assertThat(victoria.dateForYear(2024)).isEqualTo(date(2024, 5, 20));
        assertThat(victoria.dateForYear(2025)).isEqualTo(date(2025, 5, 19));
        // Midsummer Eve, the Friday from 19 to 25 June (Finance Sweden, Bank Holidays 2026): 19 June 2026; and
        // 21 June 2024, the Friday after Wednesday 19 June.
        final Holiday midsummer = Holidays.dayOfWeekOnOrAfter("Midsummer Eve", Month.JUNE, 19, DayOfWeek.FRIDAY);
        assertThat(midsummer.dateForYear(2026)).isEqualTo(date(2026, 6, 19));
        assertThat(midsummer.dateForYear(2024)).isEqualTo(date(2024, 6, 21));
        assertThat(midsummer.isHoliday(date(2024, 6, 21))).isTrue();
        assertThatIllegalArgumentException()
            .isThrownBy(() -> Holidays.dayOfWeekOnOrAfter("x", Month.APRIL, 31, MONDAY));
        // A rule that crosses the year's end: the Monday on or after Tuesday 30 December 2025 is 5 January 2026.
        final Holiday crossing = Holidays.dayOfWeekOnOrAfter("Crossing", Month.DECEMBER, 30, MONDAY);
        assertThat(crossing.isHoliday(date(2026, 1, 5))).isTrue();
        assertThat(crossing.observedDatesIn(2026)).contains(date(2026, 1, 5));
        // And back: the Monday on or before Friday 2 January 2026 is 29 December 2025.
        assertThat(Holidays.dayOfWeekOnOrBefore("Back", Month.JANUARY, 2, MONDAY).isHoliday(date(2025, 12, 29)))
            .isTrue();
    }

    @Test
    @DisplayName("endingIn: a holiday abolished after a year")
    void endingIn() {
        // Great Prayer Day, 26 days after Easter Sunday, last kept on 5 May 2023 (Lov nr 214 af 6 March 2023).
        final Holiday prayer = Holidays.endingIn(WesternHolidays.easter("Great Prayer Day", 26), 2023);
        assertThat(prayer.isObserved(date(2023, 5, 5))).isTrue();
        assertThat(prayer.isObserved(date(2022, 5, 13))).isTrue();
        assertThat(prayer.existsInYear(2024)).isFalse();
        assertThat(prayer.observedDatesIn(2024)).isEmpty();
        assertThat(prayer.getCoveredYears()).isEqualTo(WesternHolidays.EASTER_YEARS);
        assertThat(Holidays.startingIn(prayer, 2024).existsInYear(2023)).isFalse();
        assertThat(Holidays.startingIn(prayer, 2024).existsInYear(2024)).isFalse();
    }

    @Test
    @DisplayName("the moving rules: Saturday and Sunday to Monday, and to the nearest weekday")
    void moved() {
        // Australia Day on Sunday 26 January 2025 is observed on Monday the 27th in New South Wales
        // (Public Holidays Act 2010 (NSW)).
        assertThat(Holidays.observedWeekendToMonday(Holidays.fixed("Australia Day", Month.JANUARY, 26))
            .observedDateForYear(2025)).isEqualTo(date(2025, 1, 27));
        // Independence Day on Saturday 4 July 2026 is observed on Friday the 3rd (5 U.S.C. 6103(b); OPM's 2026 list).
        assertThat(Holidays.observedNearestWeekday(Holidays.fixed("Independence Day", Month.JULY, 4))
            .observedDateForYear(2026)).isEqualTo(date(2026, 7, 3));
        assertThat(Holidays.observedNearestWeekday(Holidays.fixed("Independence Day", Month.JULY, 4))
            .observedDatesIn(2026)).containsExactly(date(2026, 7, 3));
        assertThat(Holidays.observedSundayToMonday(USHolidays.CHRISTMAS_DAY).getCoveredYears())
            .isEqualTo(YearRange.ALL);
    }

    @Test
    @DisplayName("substituted: London's Christmas and Boxing Day, by gov.uk's lists for 2020 to 2022")
    void substitutedLondon() {
        // 2021: Christmas on Saturday moves to Monday 27 December; Boxing Day on Sunday to Tuesday the 28th, since
        // the 27th is taken. 2022: Boxing Day keeps Monday the 26th; Christmas, on Sunday, moves to Tuesday the
        // 27th. 2020: Christmas on Friday, Boxing Day on Saturday to Monday the 28th. (gov.uk, bank-holidays.json.)
        assertThat(CHRISTMAS.observedDatesIn(2021)).containsExactlyInAnyOrder(date(2021, 12, 27), date(2021, 12, 28));
        assertThat(CHRISTMAS.observedDatesIn(2022)).containsExactlyInAnyOrder(date(2022, 12, 26), date(2022, 12, 27));
        assertThat(CHRISTMAS.observedDatesIn(2020)).containsExactlyInAnyOrder(date(2020, 12, 25), date(2020, 12, 28));
        assertThat(CHRISTMAS.isObserved(date(2021, 12, 28))).isTrue();
        assertThat(CHRISTMAS.isObserved(date(2021, 12, 25))).isFalse();
        assertThat(CHRISTMAS.isHoliday(date(2021, 12, 25))).isTrue();
        assertThat(CHRISTMAS.dateForYear(2021)).isEqualTo(date(2021, 12, 25));
        assertThat(CHRISTMAS.observedDateForYear(2021)).isEqualTo(date(2021, 12, 27));
        assertThat(CHRISTMAS.hasSeveralDates()).isTrue();
        assertThat(CHRISTMAS).isEqualTo(Holidays.substituted("Christmas", WEEKEND,
            Set.of(WesternHolidays.BOXING_DAY, WesternHolidays.CHRISTMAS_DAY)));
    }

    @Test
    @DisplayName("substituted: New Zealand's 1 and 2 January")
    void substitutedNewYear() {
        // Employment New Zealand, public holiday dates for 2022 and 2023 (Holidays Act 2003): in 2022, Saturday 1
        // and Sunday 2 January are observed on Monday 3 and Tuesday 4; in 2023, Sunday 1 January moves past Monday
        // the 2nd, its own holiday, to Tuesday the 3rd.
        final Holiday newYear = Holidays.substituted("New Year", WEEKEND,
            Set.of(WesternHolidays.NEW_YEARS_DAY, Holidays.fixed("Day after New Year's Day", Month.JANUARY, 2)));
        assertThat(newYear.observedDatesIn(2022)).containsExactlyInAnyOrder(date(2022, 1, 3), date(2022, 1, 4));
        assertThat(newYear.observedDatesIn(2023)).containsExactlyInAnyOrder(date(2023, 1, 2), date(2023, 1, 3));
    }

    @Test
    @DisplayName("substituted: members on one date count once, and a member counts only in the years it exists")
    void substitutedMembers() {
        final Holiday twice = Holidays.substituted("Twice", WEEKEND,
            Set.of(WesternHolidays.CHRISTMAS_DAY, Holidays.fixed("Christmas again", Month.DECEMBER, 25)));
        // Wednesday 25 December 2024 is one date, not moved.
        assertThat(twice.observedDatesIn(2024)).containsExactly(date(2024, 12, 25));
        // Boxing Day only from 2022: in 2021 Christmas alone moves to Monday the 27th.
        final Holiday late = Holidays.substituted("Late", WEEKEND,
            Set.of(WesternHolidays.CHRISTMAS_DAY, Holidays.startingIn(WesternHolidays.BOXING_DAY, 2022)));
        assertThat(late.observedDatesIn(2021)).containsExactly(date(2021, 12, 27));
        assertThat(late.observedDatesIn(2022)).containsExactlyInAnyOrder(date(2022, 12, 26), date(2022, 12, 27));
        assertThat(Holidays.substituted("Easter", WEEKEND, Set.of(WesternHolidays.EASTER_MONDAY)).getCoveredYears())
            .isEqualTo(WesternHolidays.EASTER_YEARS);
    }

    @Test
    @DisplayName("substituted: a group has no date outside the years its members all cover")
    void substitutedCoveredYears() {
        // Good Friday covers the Easter table's years, 1901 to 2199; New Year's Day covers every year.
        final Holiday group = Holidays.substituted("Group", WEEKEND,
            Set.of(WesternHolidays.GOOD_FRIDAY, WesternHolidays.NEW_YEARS_DAY));
        assertThat(group.getCoveredYears()).isEqualTo(new YearRange(1901, 2199));
        // Easter 2199 is 14 April (Meeus's algorithm), so Good Friday is the 12th; 1 January 2199 is a Tuesday.
        assertThat(group.observedDatesIn(2199)).containsExactlyInAnyOrder(date(2199, 1, 1), date(2199, 4, 12));
        assertThat(group.existsInYear(2200)).isFalse();
        assertThat(group.observedDatesIn(2200)).isEmpty();
        assertThat(group.isHoliday(date(2200, 1, 1))).isFalse();
        assertThat(group.isObserved(date(2200, 1, 1))).isFalse();
        assertThatIllegalArgumentException().isThrownBy(() -> group.dateForYear(2200)).withMessageContaining("2200");
    }

    @Test
    @DisplayName("substituted: a year's own dates and its observed dates, across New Year")
    void substitutedAcrossNewYear() {
        // Saturday 31 December 2022 is observed on Monday 2 January 2023: 2023's observed dates hold that
        // substitute, and its own date is 31 December 2023.
        final Holiday eve = Holidays.substituted("Eve", WEEKEND, Set.of(WesternHolidays.NEW_YEARS_EVE));
        assertThat(eve.observedDatesIn(2023)).contains(date(2023, 1, 2));
        assertThat(eve.dateForYear(2023)).isEqualTo(date(2023, 12, 31));
        // A member ended in 2022 leaves the group no date of its own in 2023, though 2022's substitute is observed
        // in it.
        final Holiday memberEnded = Holidays.substituted("Eve to 2022", WEEKEND,
            Set.of(Holidays.endingIn(WesternHolidays.NEW_YEARS_EVE, 2022)));
        assertThat(memberEnded.dateForYear(2022)).isEqualTo(date(2022, 12, 31));
        assertThat(memberEnded.existsInYear(2023)).isFalse();
        assertThatIllegalArgumentException().isThrownBy(() -> memberEnded.dateForYear(2023))
            .withMessageContaining("2023");
        assertThat(memberEnded.observedDatesIn(2023)).containsExactly(date(2023, 1, 2));
        assertThat(memberEnded.isObserved(date(2023, 1, 2))).isTrue();
        // The filtering wrappers keep the observed dates of the years they keep (the user's decision, D-18): the
        // group ended in 2022 drops 2 January 2023; started in 2023, it keeps that substitute for 31 December 2022,
        // so Sunday 1 January 2023 is observed on Tuesday the 3rd; Sunday 31 December 2023 moves past Monday
        // 1 January 2024, its own holiday, to the 2nd.
        final Holiday ended = Holidays.endingIn(eve, 2022);
        assertThat(ended.dateForYear(2022)).isEqualTo(date(2022, 12, 31));
        assertThat(ended.existsInYear(2023)).isFalse();
        assertThat(ended.observedDatesIn(2023)).isEmpty();
        final Holiday started = Holidays.startingIn(Holidays.substituted("New Year", WEEKEND,
            Set.of(WesternHolidays.NEW_YEARS_EVE, WesternHolidays.NEW_YEARS_DAY)), 2023);
        assertThat(started.observedDatesIn(2023)).containsExactlyInAnyOrder(date(2023, 1, 2), date(2023, 1, 3));
        assertThat(started.observedDatesIn(2024)).containsExactlyInAnyOrder(date(2024, 1, 1), date(2024, 1, 2),
            date(2024, 12, 31));
        assertThat(started.observedDatesIn(2022)).isEmpty();
        assertThat(started.hasSeveralDates()).isTrue();
        // Under a filter, a year whose only observed date is a substitute still has a first observed date (Codex's
        // review of #62).
        final Holiday composed = Holidays.startingIn(
            Holidays.replacedFrom(memberEnded, 2024, WesternHolidays.NEW_YEARS_EVE), 2023);
        assertThat(composed.observedDatesIn(2023)).containsExactly(date(2023, 1, 2));
        assertThat(composed.observedDateForYear(2023)).isEqualTo(date(2023, 1, 2));
    }

    @Test
    @DisplayName("substituted: a member's own dates count in the year they fall in, not the year of their rule")
    void substitutedOwnDatesByYear() {
        // The Monday on or after 31 December: 1 January 2018 for 2017's rule, since 31 December 2017 is a Sunday;
        // Monday 31 December 2018; 6 January 2020 for 2019's rule, 31 December 2019 being a Tuesday; and 4 January
        // 2021 for 2020's, 31 December 2020 being a Thursday. So 2018 has two dates, 2019 none and 2020 one.
        final Holiday group = Holidays.substituted("Monday after", WEEKEND,
            Set.of(Holidays.dayOfWeekOnOrAfter("Monday after", Month.DECEMBER, 31, MONDAY)));
        assertThat(group.dateForYear(2018)).isEqualTo(date(2018, 1, 1));
        assertThat(group.isHoliday(date(2018, 12, 31))).isTrue();
        assertThat(group.existsInYear(2019)).isFalse();
        assertThatIllegalArgumentException().isThrownBy(() -> group.dateForYear(2019)).withMessageContaining("2019");
        assertThat(group.dateForYear(2020)).isEqualTo(date(2020, 1, 6));
        assertThat(group.isHoliday(date(2020, 1, 6))).isTrue();
        assertThat(group.isHoliday(date(2019, 12, 31))).isFalse();
        assertThat(group.observedDatesIn(2020)).containsExactly(date(2020, 1, 6));
        // In LocalDate's last years: the Monday on or after 31 December of the last year exists only if that day is
        // a Monday, and 1 January of the year before is a holiday only if it is a Monday, by java.time's weekdays.
        final int lastYear = LocalDate.MAX.getYear();
        final Holiday onOrAfter = Holidays.dayOfWeekOnOrAfter("Monday after", Month.DECEMBER, 31, MONDAY);
        assertThat(onOrAfter.existsInYear(lastYear)).isEqualTo(LocalDate.MAX.getDayOfWeek() == MONDAY);
        assertThat(onOrAfter.existsInYear(lastYear + 1)).isFalse();
        final LocalDate january = LocalDate.of(lastYear - 1, 1, 1);
        assertThat(group.isHoliday(january)).isEqualTo(january.getDayOfWeek() == MONDAY);
        assertThat(onOrAfter.isHoliday(january)).isEqualTo(january.getDayOfWeek() == MONDAY);
    }

    @Test
    @DisplayName("a moved holiday agrees with itself outside the years it covers")
    void movedAtTheCoveredYears() {
        // A holiday of 31 December covering only 2022, when 31 December was a Saturday: moved to Monday 2 January
        // 2023, a year it does not cover, so neither query gives that date (Codex's review of #62).
        final Holiday only2022 = new Holiday() {
            @Override
            public String getName() {
                return "Only 2022";
            }

            @Override
            public boolean isHoliday(final LocalDate date) {
                return date.equals(date(2022, 12, 31));
            }

            @Override
            public boolean existsInYear(final int year) {
                return year == 2022;
            }

            @Override
            public LocalDate dateForYear(final int year) {
                return date(2022, 12, 31);
            }

            @Override
            public YearRange getCoveredYears() {
                return new YearRange(2022, 2022);
            }
        };
        final Holiday moved = Holidays.observedWeekendToMonday(only2022);
        assertThat(moved.observedDatesIn(2023)).isEmpty();
        assertThat(moved.isObserved(date(2023, 1, 2))).isFalse();
        assertThat(moved.observedDatesIn(2022)).isEmpty();
        assertThat(moved.isObserved(date(2022, 12, 31))).isFalse();
    }

    @Test
    @DisplayName("substituted and the moving rules refuse a holiday of several dates, wrapped or not")
    void refusesSeveralDates() {
        final Holiday table = Holidays.published("Table", new YearRange(2024, 2024), "2024-02-12");
        final List<Holiday> several = List.of(table, CHRISTMAS, Holidays.exceptIn(table, Set.of(2023)),
            Holidays.oneOff("One-off", "2022-09-19"),
            Holidays.replacedFrom(table, 2025, WesternHolidays.CHRISTMAS_DAY));
        for (final Holiday holiday : several) {
            assertThat(holiday.hasSeveralDates()).isTrue();
            assertThatIllegalArgumentException().isThrownBy(() -> Holidays.observedSundayToMonday(holiday));
            assertThatIllegalArgumentException().isThrownBy(() -> Holidays.observedWeekendToMonday(holiday));
            assertThatIllegalArgumentException().isThrownBy(() -> Holidays.observedNearestWeekday(holiday));
            assertThatIllegalArgumentException()
                .isThrownBy(() -> Holidays.substituted("x", WEEKEND, Set.of(holiday)))
                .withMessageContaining("one date a year");
        }
        assertThatIllegalArgumentException().isThrownBy(() -> Holidays.substituted("x", WEEKEND, Set.of()));
        final Holiday far = new Holiday() {
            @Override
            public String getName() {
                return "Far";
            }

            @Override
            public boolean isHoliday(final LocalDate date) {
                return false;
            }

            @Override
            public LocalDate dateForYear(final int year) {
                return date(year, 7, 1);
            }

            @Override
            public YearRange getCoveredYears() {
                return new YearRange(2300, 2400);
            }
        };
        assertThatIllegalArgumentException()
            .isThrownBy(() -> Holidays.substituted("x", WEEKEND, Set.of(far, WesternHolidays.GOOD_FRIDAY)))
            .withMessageContaining("share no year");
        assertThatIllegalArgumentException().isThrownBy(() -> Holidays.substituted("x",
            Set.of(DayOfWeek.values()), Set.of(WesternHolidays.CHRISTMAS_DAY)));
    }

    @Test
    @DisplayName("the filtering rules keep every date of a group or table in the years they keep")
    void filteringKeepsEveryDate() {
        final Holiday except = Holidays.exceptIn(CHRISTMAS, Set.of(2020));
        assertThat(except.observedDatesIn(2021)).containsExactlyInAnyOrder(date(2021, 12, 27), date(2021, 12, 28));
        assertThat(except.observedDatesIn(2020)).isEmpty();
        assertThat(except.isObserved(date(2021, 12, 28))).isTrue();
        assertThat(except.isObserved(date(2020, 12, 28))).isFalse();
        final Holiday from = Holidays.startingIn(CHRISTMAS, 2021);
        assertThat(from.observedDatesIn(2021)).hasSize(2);
        assertThat(from.observedDatesIn(2020)).isEmpty();
        assertThat(from.hasSeveralDates()).isTrue();
        final Calendar calendar = new AbstractCalendar("London Christmas") {
            @Override
            public List<Holiday> getHolidays() {
                return List.of(except);
            }
        };
        assertThat(calendar.isHoliday(date(2021, 12, 28))).isTrue();
        assertThat(calendar.isHoliday(date(2020, 12, 28))).isFalse();
    }

    @Test
    @DisplayName("published: a table of observed dates, covering its years and refusing bad dates")
    void published() {
        // Hong Kong's Lunar New Year 2024: Saturday 10 February, and the third day, Monday 12 February, with
        // Tuesday 13 February in place of the second day, a Sunday (GovHK, General holidays for 2024).
        final Holiday lunar = Holidays.published("Lunar New Year", new YearRange(2024, 2024),
            "2024-02-10", "2024-02-12", "2024-02-13");
        assertThat(lunar.getCoveredYears()).isEqualTo(new YearRange(2024, 2024));
        assertThat(lunar.observedDatesIn(2024)).hasSize(3);
        assertThat(lunar.observedDatesIn(2025)).isEmpty();
        assertThat(lunar.existsInYear(2025)).isFalse();
        assertThat(lunar.isHoliday(date(2024, 2, 13))).isTrue();
        assertThat(lunar.isObserved(date(2024, 2, 11))).isFalse();
        assertThat(lunar.dateForYear(2024)).isEqualTo(date(2024, 2, 10));
        assertThatIllegalArgumentException().isThrownBy(() -> lunar.dateForYear(2025));
        final YearRange y2024 = new YearRange(2024, 2024);
        assertThatIllegalArgumentException().isThrownBy(() -> Holidays.published("x", y2024))
            .withMessageContaining("empty");
        assertThatIllegalArgumentException().isThrownBy(() -> Holidays.published("x", y2024, "2024-02-30"))
            .withMessageContaining("2024-02-30");
        assertThatIllegalArgumentException().isThrownBy(() -> Holidays.published("x", y2024, "2025-01-01"))
            .withMessageContaining("outside");
        assertThatIllegalArgumentException()
            .isThrownBy(() -> Holidays.published("x", y2024, "2024-01-01", "2024-01-01"))
            .withMessageContaining("twice");
        assertThat(Holidays.published("Lunar New Year", y2024, "2024-02-13", "2024-02-12", "2024-02-10"))
            .isEqualTo(lunar);
    }

    @Test
    @DisplayName("oneOff: a record of one-off days covers every year")
    void oneOff() {
        // The state funeral of Queen Elizabeth II, Monday 19 September 2022 (gov.uk, bank-holidays.json).
        final Holiday funeral = Holidays.oneOff("State funeral", "2022-09-19");
        assertThat(funeral.getCoveredYears()).isEqualTo(YearRange.ALL);
        assertThat(funeral.observedDatesIn(2022)).containsExactly(date(2022, 9, 19));
        assertThat(funeral.observedDatesIn(2050)).isEmpty();
        assertThatIllegalArgumentException().isThrownBy(() -> Holidays.oneOff("x", "not a date"));
    }

    @Test
    @DisplayName("replacedFrom: a table, then the rules from a year")
    void replacedFrom() {
        final Holiday table = Holidays.published("Table", new YearRange(2020, 2024), "2024-12-25", "2023-12-25");
        final Holiday joined = Holidays.replacedFrom(table, 2025, WesternHolidays.CHRISTMAS_DAY);
        assertThat(joined.getCoveredYears()).isEqualTo(new YearRange(2020, LocalDate.MAX.getYear()));
        assertThat(joined.observedDatesIn(2024)).containsExactly(date(2024, 12, 25));
        assertThat(joined.observedDatesIn(2030)).containsExactly(date(2030, 12, 25));
        assertThat(joined.observedDatesIn(2022)).isEmpty();
        assertThat(joined.isHoliday(date(2030, 12, 25))).isTrue();
        assertThat(joined.isObserved(date(2023, 12, 25))).isTrue();
        assertThatIllegalArgumentException()
            .isThrownBy(() -> Holidays.replacedFrom(table, 2026, WesternHolidays.CHRISTMAS_DAY))
            .withMessageContaining("2025");
        // Two holidays of one date a year: 2021's New Year's Day by the nearest weekday, 2022's moved to the Monday.
        // Saturday 1 January 2022 is observed on Monday the 3rd only, not on Friday 31 December 2021 as well.
        final Holiday newYear = Holidays.replacedFrom(Holidays.observedNearestWeekday(WesternHolidays.NEW_YEARS_DAY),
            2022, Holidays.observedWeekendToMonday(WesternHolidays.NEW_YEARS_DAY));
        assertThat(newYear.hasSeveralDates()).isFalse();
        assertThat(newYear.observedDatesIn(2021)).containsExactly(date(2021, 1, 1));
        assertThat(newYear.observedDatesIn(2022)).containsExactly(date(2022, 1, 3));
        assertThat(newYear.isObserved(date(2021, 12, 31))).isFalse();
        assertThat(newYear.isObserved(date(2022, 1, 3))).isTrue();
        final Holiday late = Holidays.published("Late", new YearRange(2195, 2205), "2200-12-25");
        assertThatIllegalArgumentException()
            .isThrownBy(() -> Holidays.replacedFrom(late, 2201, WesternHolidays.GOOD_FRIDAY))
            .withMessageContaining("later must cover 2201");
    }
}
