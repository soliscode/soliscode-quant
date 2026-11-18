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

/// Seoul bank business days (the ISDA business centre KRSE): the public holidays (공휴일) of the Regulation on
/// Holidays of Government Offices (관공서의 공휴일에 관한 규정) and the Act on Public Holidays (공휴일에 관한 법률, 2021),
/// and 1 May, on which "banks, card companies, insurers and every financial institution close" (the Ministry of
/// Employment and Labour, as reported on 1 May 2015): Labour Day under the Labour Day Act until 2025, and a public
/// holiday (노동절) since 2026.
///
/// The holidays of a fixed date are rules: 1 January, Independence Movement Day (1 March), 1 May, Children's Day
/// (5 May), Memorial Day (6 June), Liberation Day (15 August), National Foundation Day (3 October), Hangul Day
/// (9 October), Christmas Day, and Constitution Day (17 July) from 2026 (the Ministry of Personnel Management,
/// *올해부터 노동절, 제헌절 공휴일로*, 29 April 2026). The others are a table of each year's dates: Seollal and Chuseok
/// (three days each), Buddha's Birthday, and every substitute holiday (대체공휴일), which since 2023 every holiday but
/// 1 January and Memorial Day may give. Election days and the temporary holidays the State Council declares are a
/// record of their own: 9 March and 1 June 2022, 2 October 2023 (the State Council, 5 September 2023, korea.kr),
/// 10 April and 1 October 2024, 27 January and 3 June 2025, 3 June 2026. 1 October 2024 (Weekly Kyunghyang,
/// 3 September 2024), 27 January 2025 (Newsis, 13 January 2025) and 3 June 2025 (Bizwatch, 20 May 2025) rest on the
/// press, which reported the State Council's decisions; their notices were not found. So does 1 May as a bank
/// closing before 2026.
///
/// 31 December is a business day: the Korea Exchange and the Seoul foreign exchange market close on it, and no
/// source shows the banks closing.
///
/// The table is the Korea Astronomy and Space Science Institute's *월력요항* data for 2021 to 2027
/// (`https://astro.kasi.re.kr/life/post/calendarData?year=YYYY`), with the substitute for Buddha's Birthday of
/// 29 May 2023 (the Ministry of Personnel Management, 2 May 2023) and the 2026 holidays above, which its pages for
/// those years were made before.
///
/// It covers 2021 to 2027: the first year whose KASI page was found, to the last year published.
///
/// @since 0.1.1
public final class SeoulCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Seoul";

    private static final YearRange YEARS = new YearRange(2021, 2027);

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        Holidays.fixed("Independence Movement Day", Month.MARCH, 1),
        WesternHolidays.LABOUR_DAY,
        Holidays.fixed("Children's Day", Month.MAY, 5),
        Holidays.fixed("Memorial Day", Month.JUNE, 6),
        Holidays.startingIn(Holidays.fixed("Constitution Day", Month.JULY, 17), 2026),
        Holidays.fixed("Liberation Day", Month.AUGUST, 15),
        Holidays.fixed("National Foundation Day", Month.OCTOBER, 3),
        Holidays.fixed("Hangul Day", Month.OCTOBER, 9),
        WesternHolidays.CHRISTMAS_DAY,
        Holidays.published("Public holidays", YEARS,
            "2021-02-11", "2021-02-12", "2021-05-19", "2021-08-16", "2021-09-20", "2021-09-21", "2021-09-22",
            "2021-10-04", "2021-10-11", "2022-01-31", "2022-02-01", "2022-02-02", "2022-09-09", "2022-09-12",
            "2022-10-10", "2023-01-23", "2023-01-24", "2023-05-29", "2023-09-28", "2023-09-29", "2024-02-09",
            "2024-02-12", "2024-05-06", "2024-05-15", "2024-09-16", "2024-09-17", "2024-09-18", "2025-01-28",
            "2025-01-29", "2025-01-30", "2025-03-03", "2025-05-06", "2025-10-06", "2025-10-07", "2025-10-08",
            "2026-02-16", "2026-02-17", "2026-02-18", "2026-03-02", "2026-05-25", "2026-08-17", "2026-09-24",
            "2026-09-25", "2026-10-05", "2027-02-08", "2027-02-09", "2027-05-03", "2027-05-13", "2027-07-19",
            "2027-08-16", "2027-09-14", "2027-09-15", "2027-09-16", "2027-10-04", "2027-10-11", "2027-12-27"),
        Holidays.oneOff("Election days and temporary holidays", "2022-03-09", "2022-06-01", "2023-10-02",
            "2024-04-10", "2024-10-01", "2025-01-27", "2025-06-03", "2026-06-03"));

    /// Creates the calendar.
    public SeoulCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
