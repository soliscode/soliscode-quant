/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time.daycount;

import java.util.List;

import com.soliscode.quant.time.calendar.catalog.Calendars;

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
     * Business/252 over the Brazilian national calendar, ANBIMA's ({@link Calendars#BRAZIL}), covering 2001 to
     * 2199; use {@link Bus252DayCount#withCalendar} for another calendar's holidays, and
     * {@code withCalendar(Calendars.WEEKENDS_ONLY)} for weekdays only.
     * @see Bus252DayCount
     */
    public static final Bus252DayCount BUS_252 = new Bus252DayCount(Calendars.BRAZIL);

    /**
     * 1/1, 2006 ISDA Definitions Section 4.16(a).
     * @see OneDayCount
     */
    public static final OneDayCount ONE_ONE = new OneDayCount();

    /**
     * Actual/Actual (AFB), the FBF's Base Exact/Exact, also called Actual/Actual (Euro).
     * @see ActualActualAFBDayCount
     */
    public static final ActualActualAFBDayCount ACTUAL_ACTUAL_AFB = new ActualActualAFBDayCount();

    /**
     * Actual/364, FIX {@code CouponDayCountCodeSet} value 17.
     * @see Actual364DayCount
     */
    public static final Actual364DayCount ACTUAL_364 = new Actual364DayCount();

    /**
     * Actual/365.25, as QuantLib and OpenGamma Strata define it.
     * @see Actual36525DayCount
     */
    public static final Actual36525DayCount ACTUAL_365_25 = new Actual36525DayCount();

    /**
     * Actual/366, as QuantLib defines it.
     * @see Actual366DayCount
     */
    public static final Actual366DayCount ACTUAL_366 = new Actual366DayCount();

    /**
     * Actual/365A (Actual/365 Actual), OpenGamma's <i>Interest Rate Instruments and Market Conventions Guide</i>.
     * @see Actual365ADayCount
     */
    public static final Actual365ADayCount ACTUAL_365_A = new Actual365ADayCount();

    /**
     * Actual/365 (Canadian Bond), the IIAC's <i>Canadian Conventions in Fixed Income Markets</i>.
     * @see Actual365CanadianDayCount
     */
    public static final Actual365CanadianDayCount ACTUAL_365_CANADIAN = new Actual365CanadianDayCount();

    /**
     * NL/365 (Actual/365 No Leap), ISO 15022 code A014.
     * @see NoLeap365DayCount
     */
    public static final NoLeap365DayCount NL_365 = new NoLeap365DayCount();

    /**
     * NL/360, FIX {@code CouponDayCountCodeSet} value 16.
     * @see NoLeap360DayCount
     */
    public static final NoLeap360DayCount NL_360 = new NoLeap360DayCount();

    /**
     * 30/360 US (30U/360), the SIA's <i>Standard Securities Calculation Methods</i> and ISO 15022 code A001, for an
     * end-of-month investment.
     * @see Thirty360USDayCount
     */
    public static final Thirty360USDayCount THIRTY_360_US = new Thirty360USDayCount();

    /**
     * 30/360 Italian, as QuantLib defines it.
     * @see Thirty360ItalianDayCount
     */
    public static final Thirty360ItalianDayCount THIRTY_360_ITALIAN = new Thirty360ItalianDayCount();

    /**
     * 30/360 NASD, as QuantLib defines it and FINRA Rule 11620(b) counts.
     * @see Thirty360NASDDayCount
     */
    public static final Thirty360NASDDayCount THIRTY_360_NASD = new Thirty360NASDDayCount();

    /**
     * 30E+/360, FIX {@code CouponDayCountCodeSet} value 13.
     * @see Thirty360EPlusDayCount
     */
    public static final Thirty360EPlusDayCount THIRTY_E_PLUS_360 = new Thirty360EPlusDayCount();

    /**
     * 30E3/360 (Eurobond basis model three), ISO 15022 code A013.
     * @see Thirty360E3DayCount
     */
    public static final Thirty360E3DayCount THIRTY_E3_360 = new Thirty360E3DayCount();

    /**
     * 30/365, ISO 15022 code A002.
     * @see Thirty365DayCount
     */
    public static final Thirty365DayCount THIRTY_365 = new Thirty365DayCount();

    /**
     * 30/Actual, ISO 15022 code A003.
     * @see ThirtyActualDayCount
     */
    public static final ThirtyActualDayCount THIRTY_ACTUAL = new ThirtyActualDayCount();

    /**
     * A list of all the defined day counting conventions.
     */
    public static final List<DayCount> VALUES = List.of(ACTUAL_ACTUAL_ISDA, ACTUAL_ACTUAL_ICMA, ACTUAL_360,
        ACTUAL_365_FIXED, ACTUAL_365_L, THIRTY_360_ISDA, THIRTY_360_PSA, THIRTY_E_360, THIRTY_E_360_ISDA, BUS_252,
        ONE_ONE, ACTUAL_ACTUAL_AFB, ACTUAL_364, ACTUAL_365_25, ACTUAL_366, ACTUAL_365_A, ACTUAL_365_CANADIAN, NL_365,
        NL_360, THIRTY_360_US, THIRTY_360_ITALIAN, THIRTY_360_NASD, THIRTY_E_PLUS_360, THIRTY_E3_360, THIRTY_365,
        THIRTY_ACTUAL);

    private DayCounts() {
    }
}
