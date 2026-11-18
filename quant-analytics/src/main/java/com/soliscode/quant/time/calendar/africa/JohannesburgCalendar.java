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
package com.soliscode.quant.time.calendar.africa;

import java.time.Month;
import java.util.List;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// Johannesburg bank business days (the ISDA business centre ZAJO): the public holidays of South Africa, under the
/// Public Holidays Act 36 of 1994, in force from 1 January 1995.
///
/// The rules:
/// - The holidays of Schedule 1: New Year's Day; Human Rights Day, 21 March; Good Friday; Family Day, "the Monday
///   after Easter Sunday"; Freedom Day, 27 April; Workers' Day, 1 May; Youth Day, 16 June; National Women's Day,
///   9 August; Heritage Day, 24 September; the Day of Reconciliation, 16 December; Christmas Day; and the Day of
///   Goodwill, 26 December.
/// - "whenever any public holiday falls on a Sunday, the following Monday shall be a public holiday" (s. 2(1)): each
///   holiday moves on its own, so a Sunday Christmas adds no day, its Monday being the Day of Goodwill already, and a
///   Sunday Day of Goodwill gives 27 December (2021, 2027). A Saturday holiday is not moved.
///
/// The days the President declared under s. 2A (inserted by Act 48 of 1995), a record that does not limit the years:
/// - the election days 1 November 1995 (Proclamation 95 of 1995, every province but KwaZulu-Natal), 2 June 1999,
///   14 April 2004, 1 March 2006, 22 April 2009, 18 May 2011, 7 May 2014, 3 August 2016, 8 May 2019, 1 November 2021,
///   29 May 2024 (Government Gazette, 23 February 2024) and 4 November 2026 (Proclamation 346, Gazette 55352);
/// - 31 December 1999 and 2 January 2000 (Proclamation R.54 of 1999), with 3 January 2000 by s. 2(1);
/// - 5 December 2000 (Government Gazette, 24 November 2000);
/// - 2 May 2008, Human Rights Day having fallen on Good Friday (Government Gazette, 20 March 2008);
/// - 27 December 2011, 2016 and 2022, Christmas having fallen on a Sunday (the user's decision, #66: a record, not a
///   rule);
/// - 15 December 2023, for the Rugby World Cup.
///
/// The record is complete as far as the sources found show. The election days from 1999 to 2021, 27 December 2016 and
/// 2022 and 15 December 2023 rest on the Presidency's statements and the press, not a Gazette read, and 27 December
/// 2011 on gov.za's notice of its declaration.
///
/// It covers 1995 to 2199: 1995 is the first year of the Act, and the Easter table ends in 2199. The dates of 2026
/// and 2027 are those of gov.za's *Public holidays* (`https://www.gov.za/about-sa/public-holidays`), with
/// 4 November 2026 and 27 December 2027, which it leaves out.
///
/// @since 0.1.1
public final class JohannesburgCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Johannesburg";

    private static final YearRange YEARS = new YearRange(1995, WesternHolidays.EASTER_YEARS.last());

    private static final List<Holiday> HOLIDAYS = List.of(
        Holidays.observedSundayToMonday(WesternHolidays.NEW_YEARS_DAY),
        Holidays.observedSundayToMonday(Holidays.fixed("Human Rights Day", Month.MARCH, 21)),
        WesternHolidays.GOOD_FRIDAY,
        WesternHolidays.EASTER_MONDAY,
        Holidays.observedSundayToMonday(Holidays.fixed("Freedom Day", Month.APRIL, 27)),
        Holidays.observedSundayToMonday(WesternHolidays.LABOUR_DAY),
        Holidays.observedSundayToMonday(Holidays.fixed("Youth Day", Month.JUNE, 16)),
        Holidays.observedSundayToMonday(Holidays.fixed("National Women's Day", Month.AUGUST, 9)),
        Holidays.observedSundayToMonday(Holidays.fixed("Heritage Day", Month.SEPTEMBER, 24)),
        Holidays.observedSundayToMonday(Holidays.fixed("Day of Reconciliation", Month.DECEMBER, 16)),
        Holidays.observedSundayToMonday(WesternHolidays.CHRISTMAS_DAY),
        Holidays.observedSundayToMonday(WesternHolidays.BOXING_DAY),
        Holidays.oneOff("Declared public holidays", "1995-11-01", "1999-06-02", "1999-12-31", "2000-01-02",
            "2000-01-03", "2000-12-05", "2004-04-14", "2006-03-01", "2008-05-02", "2009-04-22", "2011-05-18",
            "2011-12-27", "2014-05-07", "2016-08-03", "2016-12-27", "2019-05-08", "2021-11-01", "2022-12-27",
            "2023-12-15", "2024-05-29", "2026-11-04"));

    /// Creates the calendar.
    public JohannesburgCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
