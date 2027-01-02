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
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// Vienna bank business days (the ISDA business centre ATVI): the days that are neither public holidays nor the
/// days on which Austria's banks are closed besides. A holiday at a weekend is not moved.
///
/// - New Year's Day, Epiphany, Easter Monday, 1 May, Ascension Day, Whit Monday, Corpus Christi, Assumption Day,
///   the National Day (26 October), All Saints' Day, the Immaculate Conception, Christmas Day and St Stephen's Day:
///   the Arbeitsruhegesetz (BGBl. 144/1983), section 7(2).
/// - 24 December: "Außer den gesetzlichen Feiertagen gelten als Bankfeiertage der Karsamstag, der Pfingstsamstag
///   und der 24. Dezember" (the bank employees' collective agreement, paragraph (5), its editions of 2018 to 2026);
///   the Oesterreichische Nationalbank's page *Bankfeiertage* says so too.
/// - Good Friday, by decision of this library (F-008 D-20), since the sources disagree. It is no public holiday,
///   and the Nationalbank's page calls it "kein Bankfeiertag, aber ein TARGET-Schließtag". But the Nationalbank's
///   terms for its ASTI accounts exclude it from the banking days, and Raiffeisen Bank International's *Bank
///   holidays in Austria* (2024 and 2025) lists it as closed for the euro and most currencies. Those sources begin
///   in 2024, and the calendar takes the day for every year it covers.
///
/// 15 November, the feast of Vienna's patron saint, and New Year's Eve are business days.
///
/// It covers 2018 to 2199: 2018 is the first year of the collective agreements read, and the Easter table ends in
/// 2199.
public final class ViennaCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Vienna";

    private static final YearRange YEARS = new YearRange(2018, WesternHolidays.EASTER_YEARS.last());

    private static final List<Holiday> HOLIDAYS = List.of(
        WesternHolidays.NEW_YEARS_DAY,
        WesternHolidays.EPIPHANY,
        WesternHolidays.GOOD_FRIDAY,
        WesternHolidays.EASTER_MONDAY,
        WesternHolidays.LABOUR_DAY,
        WesternHolidays.ASCENSION_DAY,
        WesternHolidays.WHIT_MONDAY,
        WesternHolidays.CORPUS_CHRISTI,
        WesternHolidays.ASSUMPTION_DAY,
        Holidays.fixed("National Day", Month.OCTOBER, 26),
        WesternHolidays.ALL_SAINTS_DAY,
        WesternHolidays.IMMACULATE_CONCEPTION,
        WesternHolidays.CHRISTMAS_EVE,
        WesternHolidays.CHRISTMAS_DAY,
        WesternHolidays.BOXING_DAY);

    /// Creates the calendar.
    public ViennaCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
