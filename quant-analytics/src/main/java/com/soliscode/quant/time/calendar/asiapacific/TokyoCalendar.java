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

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;
import com.soliscode.quant.time.calendar.YearRange;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

/// Tokyo bank business days (the ISDA business centre JPTO). A bank's closing days are Sundays and "the days the
/// Cabinet Order sets" (Banking Act, Art. 15(1)): the holidays (休日) of the Act on National Holidays, 31 December to
/// 3 January, and Saturdays (Banking Act Enforcement Order, Art. 5(1)). Every Saturday has been a closing day since
/// 1 February 1989 (Order 303 of 1988), so the calendar starts in 1990, the first full year of that rule. The days a
/// single office may close under Art. 5(2) are not market-wide, and are not holidays here.
///
/// The holidays:
/// - For 1990 to 2027, the Cabinet Office's table of the national holidays and the other holidays of the Act
///   (内閣府「国民の祝日について」, `syukujitsu.csv`, last modified 2 February 2026, covering 1955 to 2027): the
///   substitutes, the days between two holidays, the one-off days of 12 November 1990, 9 June 1993,
///   1 May and 22 October 2019, and the moves of 2020 and 2021 for the Olympic Games are among them.
/// - From 2028, the rules of the Act on National Holidays (国民の祝日に関する法律, Act No. 178 of 1948, as in force
///   since 1 January 2020): the national holidays of Art. 2; a national holiday on a Sunday observed on the first
///   later day that is not one (Art. 3(2)); and a day whose day before and day after are national holidays, and that
///   is not one itself, a holiday (Art. 3(3)).
/// - The vernal and autumnal equinox days are a projection after 2027: the day of the equinox in Japan Standard
///   Time, by the approximation attributed to 『新こよみ便利帳』 (暦計算研究会, 1991), `int(20.8431 + 0.242194 (Y - 1980) -
///   int((Y - 1980) / 4))` March and `int(23.2488 + 0.242194 (Y - 1980) - int((Y - 1980) / 4))` September. It agrees
///   with the equinoxes of the National Astronomical Observatory of Japan's ephemeris calculator for every year from
///   1989 to 2099, and with NAOJ's own table of 2020 to 2050 (FAQ 3-1, `https://www.nao.ac.jp/faq/a0301.html`),
///   which NAOJ gives for reference only: each year's dates are fixed when NAOJ's 暦要項 is published in the
///   Official Gazette on the first business day of February of the year before. The equinoxes within 30 minutes of
///   midnight, and so the least certain, are those of 23 September 2041, 22 September 2045, 21 March 2055,
///   20 March 2059, 23 September 2074 (00:05, the closest), 20 March 2088 and 19 March 2092.
/// - 31 December, 2 January and 3 January (Enforcement Order, Art. 5(1)(ii)); 1 January is a national holiday.
///
/// The dates agree with the Bank of Japan's *Holiday Schedule of the Bank*
/// (`https://www.boj.or.jp/en/about/outline/holi.htm`) for every year it published that was checked.
///
/// It covers 1990 to 2099: the approximation holds to 2099.
///
/// @since 0.1.1
public final class TokyoCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Tokyo";

    /// The first year of the Act's rules, after the Cabinet Office's table.
    static final int FIRST_RULE_YEAR = 2028;

    /// The years the equinox approximation holds.
    static final YearRange EQUINOX_YEARS = new YearRange(1980, 2099);

    /// The Vernal Equinox Day (春分の日), by the approximation.
    static final Holiday VERNAL_EQUINOX_DAY = new Equinox("Vernal Equinox Day", Month.MARCH, 20.8431);

    /// The Autumnal Equinox Day (秋分の日), by the approximation.
    static final Holiday AUTUMNAL_EQUINOX_DAY = new Equinox("Autumnal Equinox Day", Month.SEPTEMBER, 23.2488);

    private static final YearRange YEARS = new YearRange(1990, 2099);

    /// The national holidays of Art. 2.
    private static final Set<Holiday> NATIONAL_HOLIDAYS = Set.of(
        WesternHolidays.NEW_YEARS_DAY,
        Holidays.nthDayOfWeek("Coming of Age Day", Month.JANUARY, 2, DayOfWeek.MONDAY),
        Holidays.fixed("National Foundation Day", Month.FEBRUARY, 11),
        Holidays.fixed("The Emperor's Birthday", Month.FEBRUARY, 23),
        VERNAL_EQUINOX_DAY,
        Holidays.fixed("Showa Day", Month.APRIL, 29),
        Holidays.fixed("Constitution Memorial Day", Month.MAY, 3),
        Holidays.fixed("Greenery Day", Month.MAY, 4),
        Holidays.fixed("Children's Day", Month.MAY, 5),
        Holidays.nthDayOfWeek("Marine Day", Month.JULY, 3, DayOfWeek.MONDAY),
        Holidays.fixed("Mountain Day", Month.AUGUST, 11),
        Holidays.nthDayOfWeek("Respect for the Aged Day", Month.SEPTEMBER, 3, DayOfWeek.MONDAY),
        AUTUMNAL_EQUINOX_DAY,
        Holidays.nthDayOfWeek("Sports Day", Month.OCTOBER, 2, DayOfWeek.MONDAY),
        Holidays.fixed("Culture Day", Month.NOVEMBER, 3),
        Holidays.fixed("Labour Thanksgiving Day", Month.NOVEMBER, 23));

    private static final Holiday CABINET_OFFICE_TABLE = Holidays.published("National holidays",
        new YearRange(1990, FIRST_RULE_YEAR - 1),
        "1990-01-01", "1990-01-15", "1990-02-11", "1990-02-12", "1990-03-21", "1990-04-29", "1990-04-30",
        "1990-05-03", "1990-05-04", "1990-05-05", "1990-09-15", "1990-09-23", "1990-09-24", "1990-10-10",
        "1990-11-03", "1990-11-12", "1990-11-23", "1990-12-23", "1990-12-24", "1991-01-01", "1991-01-15",
        "1991-02-11", "1991-03-21", "1991-04-29", "1991-05-03", "1991-05-04", "1991-05-05", "1991-05-06",
        "1991-09-15", "1991-09-16", "1991-09-23", "1991-10-10", "1991-11-03", "1991-11-04", "1991-11-23",
        "1991-12-23", "1992-01-01", "1992-01-15", "1992-02-11", "1992-03-20", "1992-04-29", "1992-05-03",
        "1992-05-04", "1992-05-05", "1992-09-15", "1992-09-23", "1992-10-10", "1992-11-03", "1992-11-23",
        "1992-12-23", "1993-01-01", "1993-01-15", "1993-02-11", "1993-03-20", "1993-04-29", "1993-05-03",
        "1993-05-04", "1993-05-05", "1993-06-09", "1993-09-15", "1993-09-23", "1993-10-10", "1993-10-11",
        "1993-11-03", "1993-11-23", "1993-12-23", "1994-01-01", "1994-01-15", "1994-02-11", "1994-03-21",
        "1994-04-29", "1994-05-03", "1994-05-04", "1994-05-05", "1994-09-15", "1994-09-23", "1994-10-10",
        "1994-11-03", "1994-11-23", "1994-12-23", "1995-01-01", "1995-01-02", "1995-01-15", "1995-01-16",
        "1995-02-11", "1995-03-21", "1995-04-29", "1995-05-03", "1995-05-04", "1995-05-05", "1995-09-15",
        "1995-09-23", "1995-10-10", "1995-11-03", "1995-11-23", "1995-12-23", "1996-01-01", "1996-01-15",
        "1996-02-11", "1996-02-12", "1996-03-20", "1996-04-29", "1996-05-03", "1996-05-04", "1996-05-05",
        "1996-05-06", "1996-07-20", "1996-09-15", "1996-09-16", "1996-09-23", "1996-10-10", "1996-11-03",
        "1996-11-04", "1996-11-23", "1996-12-23", "1997-01-01", "1997-01-15", "1997-02-11", "1997-03-20",
        "1997-04-29", "1997-05-03", "1997-05-05", "1997-07-20", "1997-07-21", "1997-09-15", "1997-09-23",
        "1997-10-10", "1997-11-03", "1997-11-23", "1997-11-24", "1997-12-23", "1998-01-01", "1998-01-15",
        "1998-02-11", "1998-03-21", "1998-04-29", "1998-05-03", "1998-05-04", "1998-05-05", "1998-07-20",
        "1998-09-15", "1998-09-23", "1998-10-10", "1998-11-03", "1998-11-23", "1998-12-23", "1999-01-01",
        "1999-01-15", "1999-02-11", "1999-03-21", "1999-03-22", "1999-04-29", "1999-05-03", "1999-05-04",
        "1999-05-05", "1999-07-20", "1999-09-15", "1999-09-23", "1999-10-10", "1999-10-11", "1999-11-03",
        "1999-11-23", "1999-12-23", "2000-01-01", "2000-01-10", "2000-02-11", "2000-03-20", "2000-04-29",
        "2000-05-03", "2000-05-04", "2000-05-05", "2000-07-20", "2000-09-15", "2000-09-23", "2000-10-09",
        "2000-11-03", "2000-11-23", "2000-12-23", "2001-01-01", "2001-01-08", "2001-02-11", "2001-02-12",
        "2001-03-20", "2001-04-29", "2001-04-30", "2001-05-03", "2001-05-04", "2001-05-05", "2001-07-20",
        "2001-09-15", "2001-09-23", "2001-09-24", "2001-10-08", "2001-11-03", "2001-11-23", "2001-12-23",
        "2001-12-24", "2002-01-01", "2002-01-14", "2002-02-11", "2002-03-21", "2002-04-29", "2002-05-03",
        "2002-05-04", "2002-05-05", "2002-05-06", "2002-07-20", "2002-09-15", "2002-09-16", "2002-09-23",
        "2002-10-14", "2002-11-03", "2002-11-04", "2002-11-23", "2002-12-23", "2003-01-01", "2003-01-13",
        "2003-02-11", "2003-03-21", "2003-04-29", "2003-05-03", "2003-05-05", "2003-07-21", "2003-09-15",
        "2003-09-23", "2003-10-13", "2003-11-03", "2003-11-23", "2003-11-24", "2003-12-23", "2004-01-01",
        "2004-01-12", "2004-02-11", "2004-03-20", "2004-04-29", "2004-05-03", "2004-05-04", "2004-05-05",
        "2004-07-19", "2004-09-20", "2004-09-23", "2004-10-11", "2004-11-03", "2004-11-23", "2004-12-23",
        "2005-01-01", "2005-01-10", "2005-02-11", "2005-03-20", "2005-03-21", "2005-04-29", "2005-05-03",
        "2005-05-04", "2005-05-05", "2005-07-18", "2005-09-19", "2005-09-23", "2005-10-10", "2005-11-03",
        "2005-11-23", "2005-12-23", "2006-01-01", "2006-01-02", "2006-01-09", "2006-02-11", "2006-03-21",
        "2006-04-29", "2006-05-03", "2006-05-04", "2006-05-05", "2006-07-17", "2006-09-18", "2006-09-23",
        "2006-10-09", "2006-11-03", "2006-11-23", "2006-12-23", "2007-01-01", "2007-01-08", "2007-02-11",
        "2007-02-12", "2007-03-21", "2007-04-29", "2007-04-30", "2007-05-03", "2007-05-04", "2007-05-05",
        "2007-07-16", "2007-09-17", "2007-09-23", "2007-09-24", "2007-10-08", "2007-11-03", "2007-11-23",
        "2007-12-23", "2007-12-24", "2008-01-01", "2008-01-14", "2008-02-11", "2008-03-20", "2008-04-29",
        "2008-05-03", "2008-05-04", "2008-05-05", "2008-05-06", "2008-07-21", "2008-09-15", "2008-09-23",
        "2008-10-13", "2008-11-03", "2008-11-23", "2008-11-24", "2008-12-23", "2009-01-01", "2009-01-12",
        "2009-02-11", "2009-03-20", "2009-04-29", "2009-05-03", "2009-05-04", "2009-05-05", "2009-05-06",
        "2009-07-20", "2009-09-21", "2009-09-22", "2009-09-23", "2009-10-12", "2009-11-03", "2009-11-23",
        "2009-12-23", "2010-01-01", "2010-01-11", "2010-02-11", "2010-03-21", "2010-03-22", "2010-04-29",
        "2010-05-03", "2010-05-04", "2010-05-05", "2010-07-19", "2010-09-20", "2010-09-23", "2010-10-11",
        "2010-11-03", "2010-11-23", "2010-12-23", "2011-01-01", "2011-01-10", "2011-02-11", "2011-03-21",
        "2011-04-29", "2011-05-03", "2011-05-04", "2011-05-05", "2011-07-18", "2011-09-19", "2011-09-23",
        "2011-10-10", "2011-11-03", "2011-11-23", "2011-12-23", "2012-01-01", "2012-01-02", "2012-01-09",
        "2012-02-11", "2012-03-20", "2012-04-29", "2012-04-30", "2012-05-03", "2012-05-04", "2012-05-05",
        "2012-07-16", "2012-09-17", "2012-09-22", "2012-10-08", "2012-11-03", "2012-11-23", "2012-12-23",
        "2012-12-24", "2013-01-01", "2013-01-14", "2013-02-11", "2013-03-20", "2013-04-29", "2013-05-03",
        "2013-05-04", "2013-05-05", "2013-05-06", "2013-07-15", "2013-09-16", "2013-09-23", "2013-10-14",
        "2013-11-03", "2013-11-04", "2013-11-23", "2013-12-23", "2014-01-01", "2014-01-13", "2014-02-11",
        "2014-03-21", "2014-04-29", "2014-05-03", "2014-05-04", "2014-05-05", "2014-05-06", "2014-07-21",
        "2014-09-15", "2014-09-23", "2014-10-13", "2014-11-03", "2014-11-23", "2014-11-24", "2014-12-23",
        "2015-01-01", "2015-01-12", "2015-02-11", "2015-03-21", "2015-04-29", "2015-05-03", "2015-05-04",
        "2015-05-05", "2015-05-06", "2015-07-20", "2015-09-21", "2015-09-22", "2015-09-23", "2015-10-12",
        "2015-11-03", "2015-11-23", "2015-12-23", "2016-01-01", "2016-01-11", "2016-02-11", "2016-03-20",
        "2016-03-21", "2016-04-29", "2016-05-03", "2016-05-04", "2016-05-05", "2016-07-18", "2016-08-11",
        "2016-09-19", "2016-09-22", "2016-10-10", "2016-11-03", "2016-11-23", "2016-12-23", "2017-01-01",
        "2017-01-02", "2017-01-09", "2017-02-11", "2017-03-20", "2017-04-29", "2017-05-03", "2017-05-04",
        "2017-05-05", "2017-07-17", "2017-08-11", "2017-09-18", "2017-09-23", "2017-10-09", "2017-11-03",
        "2017-11-23", "2017-12-23", "2018-01-01", "2018-01-08", "2018-02-11", "2018-02-12", "2018-03-21",
        "2018-04-29", "2018-04-30", "2018-05-03", "2018-05-04", "2018-05-05", "2018-07-16", "2018-08-11",
        "2018-09-17", "2018-09-23", "2018-09-24", "2018-10-08", "2018-11-03", "2018-11-23", "2018-12-23",
        "2018-12-24", "2019-01-01", "2019-01-14", "2019-02-11", "2019-03-21", "2019-04-29", "2019-04-30",
        "2019-05-01", "2019-05-02", "2019-05-03", "2019-05-04", "2019-05-05", "2019-05-06", "2019-07-15",
        "2019-08-11", "2019-08-12", "2019-09-16", "2019-09-23", "2019-10-14", "2019-10-22", "2019-11-03",
        "2019-11-04", "2019-11-23", "2020-01-01", "2020-01-13", "2020-02-11", "2020-02-23", "2020-02-24",
        "2020-03-20", "2020-04-29", "2020-05-03", "2020-05-04", "2020-05-05", "2020-05-06", "2020-07-23",
        "2020-07-24", "2020-08-10", "2020-09-21", "2020-09-22", "2020-11-03", "2020-11-23", "2021-01-01",
        "2021-01-11", "2021-02-11", "2021-02-23", "2021-03-20", "2021-04-29", "2021-05-03", "2021-05-04",
        "2021-05-05", "2021-07-22", "2021-07-23", "2021-08-08", "2021-08-09", "2021-09-20", "2021-09-23",
        "2021-11-03", "2021-11-23", "2022-01-01", "2022-01-10", "2022-02-11", "2022-02-23", "2022-03-21",
        "2022-04-29", "2022-05-03", "2022-05-04", "2022-05-05", "2022-07-18", "2022-08-11", "2022-09-19",
        "2022-09-23", "2022-10-10", "2022-11-03", "2022-11-23", "2023-01-01", "2023-01-02", "2023-01-09",
        "2023-02-11", "2023-02-23", "2023-03-21", "2023-04-29", "2023-05-03", "2023-05-04", "2023-05-05",
        "2023-07-17", "2023-08-11", "2023-09-18", "2023-09-23", "2023-10-09", "2023-11-03", "2023-11-23",
        "2024-01-01", "2024-01-08", "2024-02-11", "2024-02-12", "2024-02-23", "2024-03-20", "2024-04-29",
        "2024-05-03", "2024-05-04", "2024-05-05", "2024-05-06", "2024-07-15", "2024-08-11", "2024-08-12",
        "2024-09-16", "2024-09-22", "2024-09-23", "2024-10-14", "2024-11-03", "2024-11-04", "2024-11-23",
        "2025-01-01", "2025-01-13", "2025-02-11", "2025-02-23", "2025-02-24", "2025-03-20", "2025-04-29",
        "2025-05-03", "2025-05-04", "2025-05-05", "2025-05-06", "2025-07-21", "2025-08-11", "2025-09-15",
        "2025-09-23", "2025-10-13", "2025-11-03", "2025-11-23", "2025-11-24", "2026-01-01", "2026-01-12",
        "2026-02-11", "2026-02-23", "2026-03-20", "2026-04-29", "2026-05-03", "2026-05-04", "2026-05-05",
        "2026-05-06", "2026-07-20", "2026-08-11", "2026-09-21", "2026-09-22", "2026-09-23", "2026-10-12",
        "2026-11-03", "2026-11-23", "2027-01-01", "2027-01-11", "2027-02-11", "2027-02-23", "2027-03-21",
        "2027-03-22", "2027-04-29", "2027-05-03", "2027-05-04", "2027-05-05", "2027-07-19", "2027-08-11",
        "2027-09-20", "2027-09-23", "2027-10-11", "2027-11-03", "2027-11-23");

    private static final List<Holiday> HOLIDAYS = List.of(
        Holidays.replacedFrom(CABINET_OFFICE_TABLE, FIRST_RULE_YEAR,
            Holidays.substituted("National holidays", Set.of(DayOfWeek.SUNDAY), NATIONAL_HOLIDAYS)),
        Holidays.startingIn(new BetweenHolidays("Day between national holidays", NATIONAL_HOLIDAYS),
            FIRST_RULE_YEAR),
        Holidays.fixed("Bank holiday, 2 January", Month.JANUARY, 2),
        Holidays.fixed("Bank holiday, 3 January", Month.JANUARY, 3),
        WesternHolidays.NEW_YEARS_EVE);

    /// Creates the calendar.
    public TokyoCalendar() {
        super(NAME, YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }

    /// The day of an equinox in a year, by the approximation in the class Javadoc: `constant` is 20.8431 for March
    /// and 23.2488 for September.
    private record Equinox(String name, Month month, double constant) implements Holiday {

        private static final double DAYS_A_YEAR = 0.242194;

        private static final int BASE_YEAR = 1980;

        private static final int LEAP_CYCLE = 4;

        @Override
        public String getName() {
            return name;
        }

        @Override
        public YearRange getCoveredYears() {
            return EQUINOX_YEARS;
        }

        @Override
        public boolean existsInYear(final int year) {
            return EQUINOX_YEARS.contains(year);
        }

        @Override
        public boolean isHoliday(final LocalDate date) {
            return existsInYear(date.getYear()) && date.equals(dateForYear(date.getYear()));
        }

        @Override
        public LocalDate dateForYear(final int year) {
            if (!existsInYear(year)) {
                throw new IllegalArgumentException(name + " is not a holiday in " + year);
            }
            final int years = year - BASE_YEAR;
            // The formula's int((Y - 1980) / 4): the leap days since 1980, a whole number.
            final int leapDays = years / LEAP_CYCLE;
            return LocalDate.of(year, month, (int) (constant + DAYS_A_YEAR * years - leapDays));
        }
    }

    /// The days whose day before and day after are national holidays, and that are not one themselves (the Act on
    /// National Holidays, Art. 3(3)): in practice a Tuesday between Respect for the Aged Day and the Autumnal Equinox
    /// Day (21 September 2032).
    private record BetweenHolidays(String name, Set<Holiday> holidays) implements Holiday {

        BetweenHolidays {
            holidays = Set.copyOf(holidays);
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public YearRange getCoveredYears() {
            YearRange covered = YearRange.ALL;
            for (final Holiday holiday : holidays) {
                covered = covered.intersection(holiday.getCoveredYears());
            }
            return covered;
        }

        @Override
        public boolean hasSeveralDates() {
            return true;
        }

        @Override
        public boolean existsInYear(final int year) {
            return !observedDatesIn(year).isEmpty();
        }

        @Override
        public boolean isHoliday(final LocalDate date) {
            return observedDatesIn(date.getYear()).contains(date);
        }

        @Override
        public boolean isObserved(final LocalDate date) {
            return isHoliday(date);
        }

        @Override
        public LocalDate dateForYear(final int year) {
            final Set<LocalDate> dates = observedDatesIn(year);
            if (dates.isEmpty()) {
                throw new IllegalArgumentException(name + " is not a holiday in " + year);
            }
            return new TreeSet<>(dates).first();
        }

        @Override
        public LocalDate observedDateForYear(final int year) {
            return dateForYear(year);
        }

        @Override
        public Set<LocalDate> observedDatesIn(final int year) {
            final Set<LocalDate> national = new HashSet<>();
            for (int y = year - 1; y <= year + 1; y++) {
                for (final Holiday holiday : holidays) {
                    if (holiday.existsInYear(y)) {
                        national.add(holiday.dateForYear(y));
                    }
                }
            }
            final Set<LocalDate> between = new HashSet<>();
            for (final LocalDate date : national) {
                final LocalDate next = date.plusDays(1);
                if (next.getYear() == year && !national.contains(next) && national.contains(next.plusDays(1))) {
                    between.add(next);
                }
            }
            return Set.copyOf(between);
        }
    }
}
