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
package com.soliscode.quant.time.calendar.europe;

import java.time.DayOfWeek;
import java.time.Month;
import java.util.List;
import java.util.Set;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// London bank business days (the ISDA business centre GBLO): the bank holidays of England and Wales, on which the
/// London Stock Exchange closes too ("It does however, recognise the Public and Bank Holidays of England & Wales",
/// London Stock Exchange, *Business days*), so `Calendars.LONDON_STOCK_EXCHANGE` is this calendar.
///
/// The rules:
/// - Easter Monday, the last Monday in May, the last Monday in August and 26 December: the Banking and Financial
///   Dealings Act 1971, Schedule 1, paragraph 1.
/// - Good Friday and Christmas Day, common-law holidays (HC Deb 8 December 1976, vol. 922, cc. 262-3W).
/// - New Year's Day, proclaimed each year since 1974 under section 1(3) of the Act, on the Monday after when it falls
///   at a weekend (London Gazette 46113, 26 October 1973; 2 January 2012, 3 January 2022, 2 January 2023).
/// - The early May bank holiday, the first Monday in May since 1979 (HL Deb 9 May 1978, vol. 391, cc. 784-7),
///   proclaimed each year.
/// - Christmas and Boxing Day at a weekend: the statute's 27 December when either is a Sunday, and a proclaimed day
///   when either is a Saturday, so each is observed on the first later weekday not already a holiday (28 December
///   1998, 1999, 2009, 2020, 2021).
/// - The proclaimed one-off days, from the London Gazette: 31 December 1999 (L-55541-3); 3 and 4 June 2002, the
///   4th in place of 27 May (L-56043-1001); 29 April 2011 (L-59637-1268656); 4 and 5 June 2012, the 4th in place of
///   28 May (L-59806-1377705); 8 May 2020 in place of 4 May (3326938); 2 and 3 June 2022, the 2nd in place of
///   30 May (3673202); 19 September 2022 (4158894); 8 May 2023 (4203714). The conditional proclamation of 24 July
///   2026 (5175348), for England alone and on a condition that failed, is not one.
///
/// It covers 1998 to 2199: the Gazette's record of the proclamations starts in 1998, so the one-off days before it
/// cannot be shown complete, and the Easter table ends in 2199. The dates of 2019 to 2028 are those of gov.uk's
/// *UK bank holidays* (`https://www.gov.uk/bank-holidays.json`, England and Wales).
///
/// @since 0.1.1
public final class LondonCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "London";

    private static final YearRange YEARS = new YearRange(1998, WesternHolidays.EASTER_YEARS.last());

    private static final List<Holiday> HOLIDAYS = List.of(
        Holidays.observedWeekendToMonday(WesternHolidays.NEW_YEARS_DAY),
        WesternHolidays.GOOD_FRIDAY,
        WesternHolidays.EASTER_MONDAY,
        Holidays.exceptIn(Holidays.nthDayOfWeek("Early May Bank Holiday", Month.MAY, 1, DayOfWeek.MONDAY),
            Set.of(2020)),
        Holidays.exceptIn(Holidays.nthDayOfWeek("Spring Bank Holiday", Month.MAY, Holidays.LAST, DayOfWeek.MONDAY),
            Set.of(2002, 2012, 2022)),
        Holidays.nthDayOfWeek("Summer Bank Holiday", Month.AUGUST, Holidays.LAST, DayOfWeek.MONDAY),
        Holidays.substituted("Christmas and Boxing Day", Set.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
            Set.of(WesternHolidays.CHRISTMAS_DAY, WesternHolidays.BOXING_DAY)),
        Holidays.oneOff("Proclaimed bank holidays", "1999-12-31", "2002-06-03", "2002-06-04", "2011-04-29",
            "2012-06-04", "2012-06-05", "2020-05-08", "2022-06-02", "2022-06-03", "2022-09-19", "2023-05-08"));

    /// Creates the calendar.
    public LondonCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
