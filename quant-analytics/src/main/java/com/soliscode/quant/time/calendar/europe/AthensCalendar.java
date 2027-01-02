/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar.europe;

import java.time.Month;
import java.util.List;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.orthodox.OrthodoxHolidays;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// Athens bank business days (the ISDA business centre GRAT): the days that are neither public holidays nor the
/// special holidays of interbank transactions. A holiday at a weekend is not moved.
///
/// - New Year's Day, Epiphany, Independence Day (25 March), Orthodox Easter Monday, 1 May, 15 August, Ochi Day (28
///   October), 25 and 26 December: Law 4808/2021, article 60(1). Before it, these days rest on the Athens
///   Exchange's list of market holidays (`https://athens.euronext.com/en/trade/trading-model/calendar`).
/// - Clean Monday, Orthodox Good Friday and Orthodox Whit Monday, which that list, the Bank of China's Athens
///   branch's (2023 and 2026) and the European Union's list of public holidays (2024 and 2027) give. No statute was
///   found that names them.
/// - Western Good Friday and Easter Monday, as TARGET's closing days that are no public holidays in Greece: Law
///   3336/2005, article 11(1), makes those "ημέρες ειδικής αργίας διατραπεζικών συναλλαγών" for every credit
///   institution. The branches are open on them, and nothing is settled.
/// - The day to which a minister moved the holiday of 1 May, which stays closed itself, as TARGET is: 7 May 2013
///   (from the press), 3 May 2016 (ΦΕΚ Β 826), 4 May 2021 (Β 1661), 2 May 2022 (Β 1758) and 7 May 2024 (Β 1406).
/// - The bank holiday of 29 June to 17 July 2015: the decree of 28 June 2015 (ΦΕΚ Α 65) and its extensions, the
///   last to Sunday 19 July.
///
/// **A later move of 1 May is not known here until it is decided**, and the calendar answers that day as a business
/// day. From 2013 to 2026 the holiday was moved each time that 1 May was a Sunday or a day from Orthodox Holy Week
/// to Easter Monday (2013, 2016, 2021, 2022 and 2024). The next such year is 2027, when it is Holy Saturday; no
/// decision had been published by 1 January 2027.
///
/// 24 and 31 December are business days, though the exchange is shut on the first and, in some years, the second.
///
/// It covers 2013 to 2199: 2013 is the first complete year of the exchange's list, and the years for which the two
/// Easters are given end in 2199.
public final class AthensCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Athens";

    /// The days from Orthodox Easter Sunday to Clean Monday, the first day of Lent.
    private static final int CLEAN_MONDAY_FROM_EASTER = -48;

    private static final YearRange YEARS = new YearRange(2013, WesternHolidays.EASTER_YEARS.last());

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        WesternHolidays.EPIPHANY,
        OrthodoxHolidays.easter("Clean Monday", CLEAN_MONDAY_FROM_EASTER),
        Holidays.fixed("Independence Day", Month.MARCH, 25),
        WesternHolidays.GOOD_FRIDAY,
        WesternHolidays.EASTER_MONDAY,
        OrthodoxHolidays.GOOD_FRIDAY,
        OrthodoxHolidays.EASTER_MONDAY,
        WesternHolidays.LABOUR_DAY,
        OrthodoxHolidays.WHIT_MONDAY,
        WesternHolidays.ASSUMPTION_DAY,
        Holidays.fixed("Ochi Day", Month.OCTOBER, 28),
        WesternHolidays.CHRISTMAS_DAY,
        WesternHolidays.BOXING_DAY,
        Holidays.oneOff("Labour Day, moved", "2013-05-07", "2016-05-03", "2021-05-04", "2022-05-02", "2024-05-07"),
        Holidays.oneOff("Bank holiday of 2015",
            "2015-06-29", "2015-06-30", "2015-07-01", "2015-07-02", "2015-07-03", "2015-07-06", "2015-07-07",
            "2015-07-08", "2015-07-09", "2015-07-10", "2015-07-13", "2015-07-14", "2015-07-15", "2015-07-16",
            "2015-07-17"));

    /// Creates the calendar.
    public AthensCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
