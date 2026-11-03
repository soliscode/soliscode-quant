package com.soliscode.quant.time.calendar;

import com.soliscode.quant.time.calendar.us.SifmaUSCalendar;

/// This class contains all the holiday calendars that apply to the trading markets in the US. Each constant
/// provided will be a singleton instance of the holiday calendar.
/// @author evanbergstrom
/// @since 1.0.0
public final class Calendars {

    private Calendars() {
    }

    /// The calendar of recommended holidays published by SIFMA that applies to the trading of U.S.
    /// dollar-denominated government securities, mortgage- and asset-backed securities, over-the-counter
    /// investment-grade and high-yield corporate bonds, municipal bonds and secondary money market trading
    /// in bankers' acceptances, and commercial paper.
    /// @see SifmaUSCalendar
    /// @see <a href="https://www.sifma.org/resources/general/holiday-schedule">SIFMA Holiday Schedule</a>
    public static final Calendar SIFMA_US = new SifmaUSCalendar();

    /// A calendar that only includes the standard weekend days (i.e. Saturday and Sunday) as holidays.
    /// @see WeekendsOnlyCalendar
    public static final Calendar WEEKENDS_ONLY = new WeekendsOnlyCalendar();

    /// A calendar that does not include any days as holidays.
    /// @see NoHolidaysCalendar
    public static final Calendar NONE = new NoHolidaysCalendar();

    /// The calendar to use by default when the actual holiday calendar is not known.
    public static final Calendar DEFAULT = WEEKENDS_ONLY;
}
