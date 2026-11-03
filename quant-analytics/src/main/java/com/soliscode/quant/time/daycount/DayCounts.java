package com.soliscode.quant.time.daycount;

import java.util.Arrays;
import java.util.List;

/**
 *  A set of day counter instances that implement the various day count conventions used for
 *  calculation of year fractions.
 */
public final class DayCounts {

    private DayCounts() {
    }

    /** Default day count to use when one is not specified. */
    public static final DayCount DEFAULT = new Thirty360ISDADayCount();

    /**
     * An instance of ActualActualDayCount that implements the Actual/Actual day count convention defined by ISDA.
     */
    public static final ActualActualDayCount ACTUAL_ACTUAL_ISDA = new ActualActualDayCount();

    /**
     * An instance of Thirty360ISDADayCount that implements the 30/360 day count convention defined by ISDA.
     */
    public static final Thirty360ISDADayCount THIRTY_360_ISDA = new Thirty360ISDADayCount();

    /**
     * An instance of Thirty360ISDADayCount that implements the 30/360 day count convention defined by PSA.
     */
    public static final Thirty360PSADayCount THIRTY_360_PSA = new Thirty360PSADayCount();

    // todo: Implement other day-count conventions
    // ACTUAL_360         (2006 ISDA definitions 4.16e and ICMA rule 251.1(i) part 1)
    // ACTUAL_364         (?)
    // ACTUAL_365_FIXED   (2006 ISDA definitions 4.16d) [Act/365F, AFI/365, "English"])
    // ACTUAL_365_ACTUAL  (?) [Act/365A]
    // ACTUAL_365_LONG    (2006 ISDA definitions 4.16i and ICMA rule 251.1(i) part 2)  [Act/365 Leap Year]
    // ACTUAL_365.25      (?)
    // NL_360             (?)
    // NL_365             (?)
    // ACTUAL_ACTUAL_ISDA (2006 ISDA definitions 4.16b)
    // ACTUAL_ACTUAL_ICMA (2006 ISDA definitions 4.16c and ICMA rule 251.1(iii) and 251.3 as later clarified by ISDA)
    // spellcheck-language "fr"
    // ACTUAL_ACTUAL_AFB  (Association Française des Banques in September 1994 as 'Base Exact/Exact' in
    //                     'Definitions Communes plusieurs Additifs Techniques') ['Base Exact/Exact' or 'EXA/EXA']
    // spellcheck-language "en"
    // ACTUAL_ACTUAL_YEAR (?)
    // THIRTY_360 ISDA    (2006 ISDA definitions 4.16f)  ['30/360 U.S. Municipal' or '30/360 Bond Basis']

    /**
     * A list of all the defined day counting conventions.
     */
    public static final List<DayCount> VALUES = Arrays.asList(ACTUAL_ACTUAL_ISDA, THIRTY_360_ISDA);
}
