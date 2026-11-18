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

import java.time.LocalDate;
import java.time.Month;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// Beijing bank business days (the ISDA business centre CNBE): the days the China interbank market is open. It closes
/// on the holidays the State Council General Office sets each year (国务院办公厅关于部分节假日安排的通知), and opens on
/// the weekend days that notice makes working days (调休), which are business days here
/// ([#getWorkingWeekendDays()]): the interbank bond and lending markets' notices list each as a day on which "trading,
/// clearing and settlement proceed as normal" (债券交易、清算和结算业务正常进行; 中汇交发〔2022〕391号,
/// 〔2023〕301号, 〔2024〕358号, 〔2025〕460号, `https://www.chinamoney.com.cn`). Those notices were found for 2023 to
/// 2026; for 2018 to 2022 and 2027 the market is taken to open on the working weekend days as it did in them.
///
/// The holidays of a fixed date are rules: 1 January, 1 May, and 1 to 3 October, with 2 May from 2025
/// (全国年节及纪念日放假办法, as amended by the State Council on 12 November 2024). The other closing days of each
/// year's notice are a table: the Spring Festival, Qingming, Dragon Boat and Mid-Autumn holidays, and the days moved
/// next to the fixed holidays. The Spring Festival closing of 2020 was extended to 2 February (国办发明电〔2020〕1号),
/// and the interbank market reopened on 3 February (*关于调整银行间本外币市场2020年春节假期休市安排的通知*,
/// 28 January 2020), so Saturday 1 February 2020 was not a working day.
///
/// The table and the working weekend days are the State Council's notices for 2018 to 2027 (国办发明电〔2017〕12号,
/// 〔2018〕15号 as amended by 〔2019〕3号, 〔2019〕16号, 〔2020〕27号, 〔2021〕11号, 〔2022〕16号, 〔2023〕7号,
/// 〔2024〕12号, 〔2025〕7号 and 〔2026〕10号, `https://www.gov.cn`).
///
/// It covers 2018 to 2027: the State Council's notices go further back, but those before 2018 were not checked. The
/// State Council's notice for 2028, due late in 2027, may still move the last days of December 2027, as its notice for
/// 2019 made Saturday 29 December 2018 a working day and Monday 31 December a holiday.
///
/// @since 0.1.1
public final class BeijingCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Beijing";

    private static final YearRange YEARS = new YearRange(2018, 2027);

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        WesternHolidays.LABOUR_DAY,
        Holidays.startingIn(Holidays.fixed("Labour Day holiday", Month.MAY, 2), 2025),
        Holidays.fixed("National Day", Month.OCTOBER, 1),
        Holidays.fixed("National Day holiday, 2 October", Month.OCTOBER, 2),
        Holidays.fixed("National Day holiday, 3 October", Month.OCTOBER, 3),
        Holidays.published("Public holidays", YEARS,
            "2018-02-15", "2018-02-16", "2018-02-19", "2018-02-20", "2018-02-21", "2018-04-05", "2018-04-06",
            "2018-04-30", "2018-06-18", "2018-09-24", "2018-10-04", "2018-10-05", "2018-12-31", "2019-02-04",
            "2019-02-05", "2019-02-06", "2019-02-07", "2019-02-08", "2019-04-05", "2019-05-02", "2019-05-03",
            "2019-06-07", "2019-09-13", "2019-10-04", "2019-10-07", "2020-01-24", "2020-01-27", "2020-01-28",
            "2020-01-29", "2020-01-30", "2020-01-31", "2020-04-06", "2020-05-04", "2020-05-05", "2020-06-25",
            "2020-06-26", "2020-10-05", "2020-10-06", "2020-10-07", "2020-10-08", "2021-02-11", "2021-02-12",
            "2021-02-15", "2021-02-16", "2021-02-17", "2021-04-05", "2021-05-03", "2021-05-04", "2021-05-05",
            "2021-06-14", "2021-09-20", "2021-09-21", "2021-10-04", "2021-10-05", "2021-10-06", "2021-10-07",
            "2022-01-03", "2022-01-31", "2022-02-01", "2022-02-02", "2022-02-03", "2022-02-04", "2022-04-04",
            "2022-04-05", "2022-05-02", "2022-05-03", "2022-05-04", "2022-06-03", "2022-09-12", "2022-10-04",
            "2022-10-05", "2022-10-06", "2022-10-07", "2023-01-02", "2023-01-23", "2023-01-24", "2023-01-25",
            "2023-01-26", "2023-01-27", "2023-04-05", "2023-05-02", "2023-05-03", "2023-06-22", "2023-06-23",
            "2023-09-29", "2023-10-04", "2023-10-05", "2023-10-06", "2024-02-12", "2024-02-13", "2024-02-14",
            "2024-02-15", "2024-02-16", "2024-04-04", "2024-04-05", "2024-05-02", "2024-05-03", "2024-06-10",
            "2024-09-16", "2024-09-17", "2024-10-04", "2024-10-07", "2025-01-28", "2025-01-29", "2025-01-30",
            "2025-01-31", "2025-02-03", "2025-02-04", "2025-04-04", "2025-05-05", "2025-06-02", "2025-10-06",
            "2025-10-07", "2025-10-08", "2026-01-02", "2026-02-16", "2026-02-17", "2026-02-18", "2026-02-19",
            "2026-02-20", "2026-02-23", "2026-04-06", "2026-05-04", "2026-05-05", "2026-06-19", "2026-09-25",
            "2026-10-05", "2026-10-06", "2026-10-07", "2027-02-05", "2027-02-08", "2027-02-09", "2027-02-10",
            "2027-02-11", "2027-02-12", "2027-04-05", "2027-05-03", "2027-05-04", "2027-05-05", "2027-06-09",
            "2027-09-15", "2027-10-04", "2027-10-05", "2027-10-06", "2027-10-07"));

    private static final Set<LocalDate> WORKING_WEEKEND_DAYS = workingWeekendDays(
        "2018-02-11", "2018-02-24", "2018-04-08", "2018-04-28", "2018-09-29", "2018-09-30", "2018-12-29",
        "2019-02-02", "2019-02-03", "2019-04-28", "2019-05-05", "2019-09-29", "2019-10-12", "2020-01-19",
        "2020-04-26", "2020-05-09", "2020-06-28", "2020-09-27", "2020-10-10", "2021-02-07", "2021-02-20",
        "2021-04-25", "2021-05-08", "2021-09-18", "2021-09-26", "2021-10-09", "2022-01-29", "2022-01-30",
        "2022-04-02", "2022-04-24", "2022-05-07", "2022-10-08", "2022-10-09", "2023-01-28", "2023-01-29",
        "2023-04-23", "2023-05-06", "2023-06-25", "2023-10-07", "2023-10-08", "2024-02-04", "2024-02-18",
        "2024-04-07", "2024-04-28", "2024-05-11", "2024-09-14", "2024-09-29", "2024-10-12", "2025-01-26",
        "2025-02-08", "2025-04-27", "2025-09-28", "2025-10-11", "2026-01-04", "2026-02-14", "2026-02-28",
        "2026-05-09", "2026-09-20", "2026-10-10", "2027-01-31", "2027-02-14", "2027-05-08", "2027-09-26",
        "2027-10-09");

    /// Creates the calendar.
    public BeijingCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }

    /// {@inheritDoc}
    /// The weekend days the State Council's notices make working days.
    @Override
    public Set<LocalDate> getWorkingWeekendDays() {
        return WORKING_WEEKEND_DAYS;
    }

    private static Set<LocalDate> workingWeekendDays(final String... isoDates) {
        return Arrays.stream(isoDates).map(LocalDate::parse).collect(Collectors.toUnmodifiableSet());
    }
}
