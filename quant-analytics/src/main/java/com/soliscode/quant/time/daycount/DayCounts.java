package com.soliscode.quant.time.daycount;

import java.util.List;

import com.soliscode.quant.time.calendar.Calendars;

/**
 *  A set of day counter instances that implement the various day count conventions used for
 *  calculation of year fractions. Each class cites the definition it follows.
 */
public final class DayCounts {

    /** Default day count to use when one is not specified. */
    public static final DayCount DEFAULT = new Thirty360ISDADayCount();

    /**
     * Actual/Actual (ISDA), 2006 ISDA Definitions Section 4.16(b).
     * @see ActualActualISDADayCount
     */
    public static final ActualActualISDADayCount ACTUAL_ACTUAL_ISDA = new ActualActualISDADayCount();

    /**
     * Actual/Actual (ICMA), 2006 ISDA Definitions Section 4.16(c) and ICMA Rule 251, the basis of US Treasury notes
     * and bonds.
     * @see ActualActualICMADayCount
     */
    public static final ActualActualICMADayCount ACTUAL_ACTUAL_ICMA = new ActualActualICMADayCount();

    /**
     * Actual/360, 2006 ISDA Definitions Section 4.16(e).
     * @see Actual360DayCount
     */
    public static final Actual360DayCount ACTUAL_360 = new Actual360DayCount();

    /**
     * Actual/365 (Fixed), 2006 ISDA Definitions Section 4.16(d).
     * @see Actual365FixedDayCount
     */
    public static final Actual365FixedDayCount ACTUAL_365_FIXED = new Actual365FixedDayCount();

    /**
     * Actual/365L, ICMA Rule 251.1(i).
     * @see Actual365LDayCount
     */
    public static final Actual365LDayCount ACTUAL_365_L = new Actual365LDayCount();

    /**
     * 30/360 or Bond Basis, 2006 ISDA Definitions Section 4.16(f).
     * @see Thirty360ISDADayCount
     */
    public static final Thirty360ISDADayCount THIRTY_360_ISDA = new Thirty360ISDADayCount();

    /**
     * 30/360 as the Public Securities Association (PSA) defines it, for mortgage-backed securities.
     * @see Thirty360PSADayCount
     */
    public static final Thirty360PSADayCount THIRTY_360_PSA = new Thirty360PSADayCount();

    /**
     * 30E/360 or Eurobond Basis, 2006 ISDA Definitions Section 4.16(g).
     * @see Thirty360EDayCount
     */
    public static final Thirty360EDayCount THIRTY_E_360 = new Thirty360EDayCount();

    /**
     * 30E/360 (ISDA), 2006 ISDA Definitions Section 4.16(h), with no Termination Date; use
     * {@link Thirty360EISDADayCount#withTerminationDate(java.time.LocalDate)} for a trade's.
     * @see Thirty360EISDADayCount
     */
    public static final Thirty360EISDADayCount THIRTY_E_360_ISDA = new Thirty360EISDADayCount();

    /**
     * Business/252 over a calendar of weekends only; use {@link Bus252DayCount#withCalendar} for a market's
     * holidays.
     * @see Bus252DayCount
     */
    public static final Bus252DayCount BUS_252 = new Bus252DayCount(Calendars.WEEKENDS_ONLY);

    /**
     * A list of all the defined day counting conventions.
     */
    public static final List<DayCount> VALUES = List.of(ACTUAL_ACTUAL_ISDA, ACTUAL_ACTUAL_ICMA, ACTUAL_360,
        ACTUAL_365_FIXED, ACTUAL_365_L, THIRTY_360_ISDA, THIRTY_360_PSA, THIRTY_E_360, THIRTY_E_360_ISDA, BUS_252);

    private DayCounts() {
    }
}
