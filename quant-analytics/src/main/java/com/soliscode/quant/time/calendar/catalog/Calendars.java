/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.calendar.catalog;

import java.util.Arrays;
import java.util.Objects;

import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.JointCalendar;
import com.soliscode.quant.time.calendar.NoHolidaysCalendar;
import com.soliscode.quant.time.calendar.WeekendsOnlyCalendar;
import com.soliscode.quant.time.calendar.africa.JohannesburgCalendar;
import com.soliscode.quant.time.calendar.americas.BrazilCalendar;
import com.soliscode.quant.time.calendar.americas.MexicoCityCalendar;
import com.soliscode.quant.time.calendar.americas.MontrealCalendar;
import com.soliscode.quant.time.calendar.americas.SaoPauloCalendar;
import com.soliscode.quant.time.calendar.americas.TorontoCalendar;
import com.soliscode.quant.time.calendar.asiapacific.AucklandCalendar;
import com.soliscode.quant.time.calendar.asiapacific.BeijingCalendar;
import com.soliscode.quant.time.calendar.asiapacific.HongKongCalendar;
import com.soliscode.quant.time.calendar.asiapacific.MumbaiCalendar;
import com.soliscode.quant.time.calendar.asiapacific.SeoulCalendar;
import com.soliscode.quant.time.calendar.asiapacific.SingaporeCalendar;
import com.soliscode.quant.time.calendar.asiapacific.SydneyCalendar;
import com.soliscode.quant.time.calendar.asiapacific.TokyoCalendar;
import com.soliscode.quant.time.calendar.asiapacific.WellingtonCalendar;
import com.soliscode.quant.time.calendar.europe.AthensCalendar;
import com.soliscode.quant.time.calendar.europe.BucharestCalendar;
import com.soliscode.quant.time.calendar.europe.BudapestCalendar;
import com.soliscode.quant.time.calendar.europe.CopenhagenCalendar;
import com.soliscode.quant.time.calendar.europe.FrankfurtCalendar;
import com.soliscode.quant.time.calendar.europe.HelsinkiCalendar;
import com.soliscode.quant.time.calendar.europe.IstanbulCalendar;
import com.soliscode.quant.time.calendar.europe.LondonCalendar;
import com.soliscode.quant.time.calendar.europe.MilanCalendar;
import com.soliscode.quant.time.calendar.europe.OsloCalendar;
import com.soliscode.quant.time.calendar.europe.ParisCalendar;
import com.soliscode.quant.time.calendar.europe.PragueCalendar;
import com.soliscode.quant.time.calendar.europe.StockholmCalendar;
import com.soliscode.quant.time.calendar.europe.TargetCalendar;
import com.soliscode.quant.time.calendar.europe.ViennaCalendar;
import com.soliscode.quant.time.calendar.europe.WarsawCalendar;
import com.soliscode.quant.time.calendar.europe.ZurichCalendar;
import com.soliscode.quant.time.calendar.middleeast.TelAvivCalendar;
import com.soliscode.quant.time.calendar.us.FederalReserveCalendar;
import com.soliscode.quant.time.calendar.us.NewYorkStockExchangeCalendar;
import com.soliscode.quant.time.calendar.us.SifmaUSCalendar;

/// The holiday calendars of the markets and financial centres the library knows, each constant a single instance.
/// Each calendar states the years it covers ([Calendar#getCoveredYears()]).
/// @author evanbergstrom
/// @since 1.0.0
public final class Calendars {

    /// The calendar of recommended holidays published by SIFMA that applies to the trading of U.S.
    /// dollar-denominated government securities, mortgage- and asset-backed securities, over-the-counter
    /// investment-grade and high-yield corporate bonds, municipal bonds and secondary money market trading
    /// in bankers' acceptances, and commercial paper.
    /// Its rules follow SIFMA's dated recommendations, which [SifmaUSCalendar] cites: the 2026 and 2027 schedule of
    /// 17 December 2025, the Juneteenth revision of 14 July 2021 and the Good Friday notices of 9 March 2015 and
    /// 20 March 2026.
    /// @see SifmaUSCalendar
    /// @see <a href="https://www.sifma.org/resources/general/holiday-schedule">SIFMA Holiday Schedule</a>
    public static final Calendar SIFMA_US = new SifmaUSCalendar();

    /// The holiday schedule of the Federal Reserve Banks, on which Fedwire and the other Federal Reserve payment
    /// services are closed.
    /// @see FederalReserveCalendar
    public static final Calendar US_FEDERAL_RESERVE = new FederalReserveCalendar();

    /// The trading days of the New York Stock Exchange, with its unscheduled closures. It covers 1998 to 2199.
    /// @see NewYorkStockExchangeCalendar
    public static final Calendar NEW_YORK_STOCK_EXCHANGE = new NewYorkStockExchangeCalendar();

    /// The settlement days of TARGET (T2), the euro area's payment system: the ISDA business centre EUTA. It covers
    /// 1999 to 2199.
    /// @see TargetCalendar
    public static final Calendar TARGET = new TargetCalendar();

    /// London bank business days, the bank holidays of England and Wales: the ISDA business centre GBLO. It covers
    /// 1998 to 2199.
    /// @see LondonCalendar
    public static final Calendar LONDON = new LondonCalendar();

    /// The trading days of the London Stock Exchange, which recognises the bank holidays of England and Wales: the
    /// same calendar as [#LONDON].
    /// @see LondonCalendar
    public static final Calendar LONDON_STOCK_EXCHANGE = LONDON;

    /// Frankfurt bank business days: the ISDA business centre DEFR. It covers 2005 to 2199.
    /// @see FrankfurtCalendar
    public static final Calendar FRANKFURT = new FrankfurtCalendar();

    /// Paris bank business days: the ISDA business centre FRPA. It covers 2008 to 2199.
    /// @see ParisCalendar
    public static final Calendar PARIS = new ParisCalendar();

    /// Milan bank business days: the ISDA business centre ITMI. It covers 2020 to 2199.
    /// @see MilanCalendar
    public static final Calendar MILAN = new MilanCalendar();

    /// Zurich bank business days, SIX's SIC clearing days: the ISDA business centre CHZU. It covers 2020 to 2199.
    /// @see ZurichCalendar
    public static final Calendar ZURICH = new ZurichCalendar();

    /// Stockholm bank business days: the ISDA business centre SEST. It covers 2015 to 2199.
    /// @see StockholmCalendar
    public static final Calendar STOCKHOLM = new StockholmCalendar();

    /// Oslo bank business days, Norges Bank's settlement days: the ISDA business centre NOOS. It covers 2018 to
    /// 2199.
    /// @see OsloCalendar
    public static final Calendar OSLO = new OsloCalendar();

    /// Copenhagen bank business days: the ISDA business centre DKCO. It covers 2014 to 2199.
    /// @see CopenhagenCalendar
    public static final Calendar COPENHAGEN = new CopenhagenCalendar();

    /// Helsinki bank business days: the ISDA business centre FIHE. It covers 2018 to 2199.
    /// @see HelsinkiCalendar
    public static final Calendar HELSINKI = new HelsinkiCalendar();

    /// Vienna bank business days, with Good Friday a holiday: the ISDA business centre ATVI. It covers 2018 to 2199.
    /// @see ViennaCalendar
    public static final Calendar VIENNA = new ViennaCalendar();

    /// Athens bank business days, TARGET's closing days among its holidays: the ISDA business centre GRAT. It covers
    /// 2013 to 2199.
    /// @see AthensCalendar
    public static final Calendar ATHENS = new AthensCalendar();

    /// Warsaw bank business days: the ISDA business centre PLWA. It covers 2006 to 2199.
    /// @see WarsawCalendar
    public static final Calendar WARSAW = new WarsawCalendar();

    /// Prague bank business days: the ISDA business centre CZPR. It covers 2001 to 2199.
    /// @see PragueCalendar
    public static final Calendar PRAGUE = new PragueCalendar();

    /// Budapest bank business days, without the working Saturdays: the ISDA business centre HUBU. It covers 2013 to
    /// 2027.
    /// @see BudapestCalendar
    public static final Calendar BUDAPEST = new BudapestCalendar();

    /// Bucharest bank business days: the ISDA business centre ROBU. It covers 2009 to 2199.
    /// @see BucharestCalendar
    public static final Calendar BUCHAREST = new BucharestCalendar();

    /// Istanbul bank business days, the half days among them: the ISDA business centre TRIS. It covers 2012 to 2035.
    /// @see IstanbulCalendar
    public static final Calendar ISTANBUL = new IstanbulCalendar();

    /// Tel Aviv bank business days from Monday to Friday: the ISDA business centre ILTA. It covers 2014 to 2028.
    /// @see TelAvivCalendar
    public static final Calendar TEL_AVIV = new TelAvivCalendar();

    /// Tokyo bank business days: the ISDA business centre JPTO. It covers 1990 to 2099, with the equinoxes after 2027
    /// a projection.
    /// @see TokyoCalendar
    public static final Calendar TOKYO = new TokyoCalendar();

    /// Sydney bank business days, with the NSW Bank Holiday: the ISDA business centre AUSY. It covers 2012 to 2199.
    /// @see SydneyCalendar
    public static final Calendar SYDNEY = new SydneyCalendar();

    /// Wellington bank business days, with Wellington Anniversary Day: the ISDA business centre NZWE. It covers
    /// 2014 to 2052.
    /// @see WellingtonCalendar
    public static final Calendar WELLINGTON = new WellingtonCalendar();

    /// Auckland bank business days, with Auckland Anniversary Day: the ISDA business centre NZAU. It covers 2014 to
    /// 2052.
    /// @see AucklandCalendar
    public static final Calendar AUCKLAND = new AucklandCalendar();

    /// Hong Kong bank business days, the general holidays: the ISDA business centre HKHK. It covers 2007 to 2027.
    /// @see HongKongCalendar
    public static final Calendar HONG_KONG = new HongKongCalendar();

    /// Singapore bank business days: the ISDA business centre SGSI. It covers 2010 to 2027.
    /// @see SingaporeCalendar
    public static final Calendar SINGAPORE = new SingaporeCalendar();

    /// Seoul bank business days: the ISDA business centre KRSE. It covers 2021 to 2027.
    /// @see SeoulCalendar
    public static final Calendar SEOUL = new SeoulCalendar();

    /// Beijing bank business days, the days the China interbank market is open, its working weekend days among
    /// them: the ISDA business centre CNBE. It covers 2018 to 2027.
    /// @see BeijingCalendar
    public static final Calendar BEIJING = new BeijingCalendar();

    /// Mumbai bank business days, every Saturday a weekend day: the ISDA business centre INMU. It covers 2017 to
    /// 2026.
    /// @see MumbaiCalendar
    public static final Calendar MUMBAI = new MumbaiCalendar();

    /// Toronto bank business days, with Family Day and the Civic Holiday: the ISDA business centre CATO. It covers
    /// 2020 to 2199.
    /// @see TorontoCalendar
    public static final Calendar TORONTO = new TorontoCalendar();

    /// Montreal bank business days, with the Fête nationale: the ISDA business centre CAMO. It covers 2020 to 2199.
    /// @see MontrealCalendar
    public static final Calendar MONTREAL = new MontrealCalendar();

    /// Mexico City bank business days, the CNBV's: the ISDA business centre MXMC. It covers 2018 to 2199.
    /// @see MexicoCityCalendar
    public static final Calendar MEXICO_CITY = new MexicoCityCalendar();

    /// Brazilian business days, ANBIMA's national holidays: the ISDA business centre BRBD, and the calendar of
    /// [com.soliscode.quant.time.daycount.DayCounts#BUS_252]. It covers 2001 to 2199.
    /// @see BrazilCalendar
    public static final Calendar BRAZIL = new BrazilCalendar();

    /// B3's session days, Brazil's with 24 December and the last weekday of the year, for the ISDA business centre
    /// BRSP; for São Paulo as the financial market's business days, [#BRAZIL]. It covers 2022 to 2199.
    /// @see SaoPauloCalendar
    public static final Calendar SAO_PAULO = new SaoPauloCalendar();

    /// Johannesburg bank business days, South Africa's public holidays: the ISDA business centre ZAJO. It covers 1995
    /// to 2199.
    /// @see JohannesburgCalendar
    public static final Calendar JOHANNESBURG = new JohannesburgCalendar();

    /// A calendar that only includes the standard weekend days (i.e. Saturday and Sunday) as holidays.
    /// @see WeekendsOnlyCalendar
    public static final Calendar WEEKENDS_ONLY = new WeekendsOnlyCalendar();

    /// A calendar that does not include any days as holidays.
    /// @see NoHolidaysCalendar
    public static final Calendar NONE = new NoHolidaysCalendar();

    /// The calendar to use by default when the actual holiday calendar is not known.
    public static final Calendar DEFAULT = WEEKENDS_ONLY;

    private Calendars() {
    }

    /// Joins calendars: a date is a holiday in the result if it is a holiday in any of them.
    ///
    /// @param calendars the calendars to join, at least one
    /// @return the union of the calendars
    /// @throws IllegalArgumentException if no calendar is given, or the calendars share no year
    /// @see JointCalendar
    public static Calendar join(final Calendar... calendars) {
        return new JointCalendar(Arrays.asList(Objects.requireNonNull(calendars, "calendars")));
    }
}
