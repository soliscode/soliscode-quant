/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar.middleeast;

import java.util.List;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.YearRange;

/// Tel Aviv bank business days from Monday to Friday (the ISDA business centre ILTA). The holidays are those of the
/// Bank of Israel's Proper Conduct of Banking Business Directive 402, section 1, whose business day is "every day,
/// excluding Saturday, other non-working days, the two days of Rosh Hashanah, Yom Kippur and Eve of Yom Kippur, the
/// first day of Sukkot, Shemini Atzeret, Purim, the first and seventh days of Passover, Israel Independence Day,
/// Shavuot, the fast of the Ninth of Av, or any other day set by the Supervisor".
///
/// - Those days, a table, since they follow the Hebrew calendar and the moves of Independence Day and the Ninth of
///   Av: the clearing days of the Tel Aviv Stock Exchange's schedules for 2014 to 2023 and 2028
///   (`https://www.tase.co.il/en/content/knowledge_center/trading_vacation_schedule`), and the operating days of
///   Zahav, the Bank of Israel's payment system, for 2024 to 2027. It holds the holidays on a Sunday too.
/// - Election days: the Knesset's of 17 March 2015, 9 April and 17 September 2019, 2 March 2020, 23 March 2021, 1
///   November 2022 and 27 October 2026, and the municipal ones of 30 October 2018 and 27 February 2024. They are on
///   those schedules, or in the Supervisor of Banks' letters (September 2019, 2020 and 2024). For April 2019 and
///   March 2021 no such source was found: the Bank of Israel published no exchange rate on them.
///
/// **Sunday is a weekend day here**, in every year, by decision of this library (F-008 D-22). Banks, Zahav and the
/// clearing of securities work from Sunday to Friday, so a payment can be made, and a trade settle, on a Sunday,
/// which this calendar never gives. Foreign exchange, the representative rates, the overnight rate SHIR and, since
/// January 2026, trading on the exchange are from Monday to Friday. Friday is a business day.
///
/// The eves of the holidays other than Yom Kippur's, Memorial Day and the middle days of Passover and Sukkot are
/// business days, if short ones: the exchange may not trade, but the banks and the clearing are open.
///
/// It covers 2014 to 2028: the exchange's schedule for 2013 contradicts itself, and none is published past 2028.
public final class TelAvivCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Tel Aviv";

    private static final YearRange YEARS = new YearRange(2014, 2028);

    private static final List<Holiday> HOLIDAYS = List.of(
        Holidays.published("Bank holidays", YEARS,
            "2014-03-16", "2014-04-15", "2014-04-21", "2014-05-06", "2014-06-04", "2014-08-05", "2014-09-25",
            "2014-09-26", "2014-10-03", "2014-10-09", "2014-10-16", "2015-03-05", "2015-04-10", "2015-04-23",
            "2015-05-24", "2015-07-26", "2015-09-14", "2015-09-15", "2015-09-22", "2015-09-23", "2015-09-28",
            "2015-10-05", "2016-03-24", "2016-04-29", "2016-05-12", "2016-06-12", "2016-08-14", "2016-10-03",
            "2016-10-04", "2016-10-11", "2016-10-12", "2016-10-17", "2016-10-24", "2017-03-12", "2017-04-11",
            "2017-04-17", "2017-05-02", "2017-05-31", "2017-08-01", "2017-09-21", "2017-09-22", "2017-09-29",
            "2017-10-05", "2017-10-12", "2018-03-01", "2018-04-06", "2018-04-19", "2018-05-20", "2018-07-22",
            "2018-09-10", "2018-09-11", "2018-09-18", "2018-09-19", "2018-09-24", "2018-10-01", "2019-03-21",
            "2019-04-26", "2019-05-09", "2019-06-09", "2019-08-11", "2019-09-30", "2019-10-01", "2019-10-08",
            "2019-10-09", "2019-10-14", "2019-10-21", "2020-03-10", "2020-04-09", "2020-04-15", "2020-04-29",
            "2020-05-29", "2020-07-30", "2020-09-20", "2020-09-27", "2020-09-28", "2021-02-26", "2021-03-28",
            "2021-04-15", "2021-05-17", "2021-07-18", "2021-09-07", "2021-09-08", "2021-09-15", "2021-09-16",
            "2021-09-21", "2021-09-28", "2022-03-17", "2022-04-22", "2022-05-05", "2022-06-05", "2022-08-07",
            "2022-09-26", "2022-09-27", "2022-10-04", "2022-10-05", "2022-10-10", "2022-10-17", "2023-03-07",
            "2023-04-06", "2023-04-12", "2023-04-26", "2023-05-26", "2023-07-27", "2023-09-17", "2023-09-24",
            "2023-09-25", "2024-03-24", "2024-04-23", "2024-04-29", "2024-05-14", "2024-06-12", "2024-08-13",
            "2024-10-03", "2024-10-04", "2024-10-11", "2024-10-17", "2024-10-24", "2025-03-14", "2025-04-13",
            "2025-05-01", "2025-06-02", "2025-08-03", "2025-09-23", "2025-09-24", "2025-10-01", "2025-10-02",
            "2025-10-07", "2025-10-14", "2026-03-03", "2026-04-02", "2026-04-08", "2026-04-22", "2026-05-22",
            "2026-07-23", "2026-09-13", "2026-09-20", "2026-09-21", "2027-03-23", "2027-04-22", "2027-04-28",
            "2027-05-12", "2027-06-11", "2027-08-12", "2027-10-03", "2027-10-10", "2027-10-11", "2028-03-12",
            "2028-04-11", "2028-04-17", "2028-05-02", "2028-05-31", "2028-08-01", "2028-09-21", "2028-09-22",
            "2028-09-29", "2028-10-05", "2028-10-12"),
        Holidays.oneOff("Election days",
            "2015-03-17", "2018-10-30", "2019-04-09", "2019-09-17", "2020-03-02", "2021-03-23", "2022-11-01",
            "2024-02-27", "2026-10-27"));

    /// Creates the calendar.
    public TelAvivCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
