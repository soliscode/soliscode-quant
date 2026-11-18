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
package com.soliscode.quant.time.calendar.asiapacific;

import java.time.Month;
import java.util.List;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// Mumbai bank business days (the ISDA business centre INMU): the days that are not holidays under the Negotiable
/// Instruments Act 1881, s 25, for Mumbai, as the Reserve Bank of India lists them (*Holiday Matrix*, Regional Office
/// Mumbai, `https://www.rbi.org.in/Scripts/HolidayMatrixDisplay.aspx`), and not Saturdays. Banks close on the
/// second and fourth Saturdays (Ministry of Finance notification S.O. 2285(E) of 20 August 2015; RBI press release
/// 2015-2016/528 of 28 August 2015) and open on the others, with payment systems; every Saturday is a weekend day
/// here, as the markets keep it (the user's decision, #65).
///
/// The holidays of a fixed date or a date set from Easter are rules: Republic Day (26 January), Chhatrapati
/// Shivaji Maharaj Jayanti (19 February), Dr. Babasaheb Ambedkar Jayanti (14 April), Maharashtra Day (1 May),
/// Independence Day (15 August), Mahatma Gandhi Jayanti (2 October), Christmas, Good Friday, and the banks' annual
/// closing of accounts on 1 April, observed on the Monday when it is a Sunday (2 April 2018). The holidays of the
/// Hindu, Islamic, Buddhist, Jain, Sikh and Parsi calendars are a table of each year's dates, with the RBI's own
/// annual closing of 1 July 2017 and 2 July 2018. The election days and the days of mourning are a record of their
/// own: 21 February 2017, 29 April and 21 October 2019, 7 February 2022, 20 May and 20 November 2024,
/// 15 January 2026. A holiday on a Sunday is not moved.
///
/// The table is the RBI's lists for 2017 to 2026.
///
/// It covers 2017 to 2026: the RBI's matrix goes back to 2001, but its lists before 2017 were not checked, and it
/// had not published 2027's list on 17 November 2026.
///
/// @since 0.1.1
public final class MumbaiCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Mumbai";

    private static final YearRange YEARS = new YearRange(2017, 2026);

    private static final List<Holiday> HOLIDAYS = List.of(
        Holidays.fixed("Republic Day", Month.JANUARY, 26),
        Holidays.fixed("Chhatrapati Shivaji Maharaj Jayanti", Month.FEBRUARY, 19),
        Holidays.observedSundayToMonday(Holidays.fixed("Annual closing of accounts", Month.APRIL, 1)),
        Holidays.fixed("Dr. Babasaheb Ambedkar Jayanti", Month.APRIL, 14),
        Holidays.fixed("Maharashtra Day", Month.MAY, 1),
        Holidays.fixed("Independence Day", Month.AUGUST, 15),
        Holidays.fixed("Mahatma Gandhi Jayanti", Month.OCTOBER, 2),
        WesternHolidays.CHRISTMAS_DAY,
        WesternHolidays.GOOD_FRIDAY,
        Holidays.published("Holidays under the Negotiable Instruments Act", YEARS,
            "2017-02-24", "2017-03-13", "2017-03-28", "2017-04-04", "2017-05-10", "2017-06-26", "2017-07-01",
            "2017-08-17", "2017-08-25", "2017-09-02", "2017-09-30", "2017-10-19", "2017-10-20", "2017-11-04",
            "2017-12-01", "2018-02-13", "2018-03-02", "2018-03-29", "2018-04-30", "2018-06-16", "2018-07-02",
            "2018-08-17", "2018-08-22", "2018-09-13", "2018-09-20", "2018-10-18", "2018-11-07", "2018-11-08",
            "2018-11-21", "2018-11-23", "2019-03-04", "2019-03-21", "2019-04-06", "2019-04-13", "2019-04-17",
            "2019-05-18", "2019-06-05", "2019-08-12", "2019-08-17", "2019-09-02", "2019-09-10", "2019-10-08",
            "2019-10-28", "2019-11-12", "2020-02-21", "2020-03-10", "2020-03-25", "2020-04-02", "2020-04-06",
            "2020-05-07", "2020-05-25", "2020-08-01", "2020-08-22", "2020-10-30", "2020-11-14", "2020-11-16",
            "2020-11-30", "2021-03-11", "2021-03-29", "2021-04-13", "2021-04-21", "2021-05-13", "2021-05-26",
            "2021-07-21", "2021-08-16", "2021-08-19", "2021-09-10", "2021-10-15", "2021-10-19", "2021-11-04",
            "2021-11-05", "2021-11-19", "2022-03-01", "2022-03-18", "2022-04-02", "2022-05-03", "2022-05-16",
            "2022-08-09", "2022-08-16", "2022-08-31", "2022-10-05", "2022-10-24", "2022-10-26", "2022-11-08",
            "2023-02-18", "2023-03-07", "2023-03-22", "2023-03-30", "2023-04-04", "2023-04-22", "2023-05-05",
            "2023-06-29", "2023-07-29", "2023-08-16", "2023-09-19", "2023-09-29", "2023-10-24", "2023-11-14",
            "2023-11-27", "2024-03-08", "2024-03-25", "2024-04-09", "2024-04-11", "2024-04-17", "2024-05-23",
            "2024-06-17", "2024-07-17", "2024-09-07", "2024-09-18", "2024-10-12", "2024-11-01", "2024-11-02",
            "2024-11-15", "2025-02-26", "2025-03-14", "2025-03-31", "2025-04-10", "2025-05-12", "2025-06-07",
            "2025-08-27", "2025-09-08", "2025-10-21", "2025-10-22", "2025-11-05", "2026-03-03", "2026-03-19",
            "2026-03-21", "2026-03-26", "2026-03-31", "2026-05-28", "2026-06-26", "2026-08-26", "2026-09-14",
            "2026-10-20", "2026-11-10", "2026-11-24"),
        Holidays.oneOff("Election days and days of mourning", "2017-02-21", "2019-04-29", "2019-10-21",
            "2022-02-07", "2024-05-20", "2024-11-20", "2026-01-15"));

    /// Creates the calendar.
    public MumbaiCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
