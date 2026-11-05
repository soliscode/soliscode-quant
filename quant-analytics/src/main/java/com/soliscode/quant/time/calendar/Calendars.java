package com.soliscode.quant.time.calendar;

import java.util.Arrays;
import java.util.Objects;

import com.soliscode.quant.time.calendar.us.FederalReserveCalendar;
import com.soliscode.quant.time.calendar.us.SifmaUSCalendar;

/// This class contains all the holiday calendars that apply to the trading markets in the US. Each constant
/// provided will be a singleton instance of the holiday calendar.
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
    /// @throws IllegalArgumentException if no calendar is given
    /// @see JointCalendar
    public static Calendar join(final Calendar... calendars) {
        return new JointCalendar(Arrays.asList(Objects.requireNonNull(calendars, "calendars")));
    }
}
