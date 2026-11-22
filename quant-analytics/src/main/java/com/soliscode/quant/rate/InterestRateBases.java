/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

/// This class contains static values representing each of the most common interest rate bases for various markets.
/// @see InterestRateBasis
///
/// @author evanbergstrom
/// @since 1.0.0

public final class InterestRateBases {

    /// The default interest rate basis to use when none is specified.
    public static final InterestRateBasis DEFAULT = new InterestRateBasis(
        DayCounts.ACTUAL_ACTUAL_ISDA,
        CompoundingMethod.PERIODIC,
        Frequency.SEMIANNUAL);

    /// The most common interest rate basis for municipal bonds (with few exceptions).
    public static final InterestRateBasis US_MUNI_BOND = new InterestRateBasis(
        DayCounts.THIRTY_360_ISDA, CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);

    /// The interest rate basis for U.S. Treasury notes and bonds: Actual/Actual (ICMA), semiannual. Treasury coupons
    /// accrue by actual days over the actual days of the coupon period (31 CFR Part 356, Appendix B), which is the
    /// ICMA rule ([com.soliscode.quant.time.daycount.ActualActualICMADayCount]).
    public static final InterestRateBasis US_TREASURY_BOND = new InterestRateBasis(
        DayCounts.ACTUAL_ACTUAL_ICMA, CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);

    /// The interest rate basis for U.S. corporate and agency bonds: 30/360, semiannual. FINRA Rule 11620(b) (Uniform
    /// Practice Code, "Basis of Interest") sets 30/360 for them, with a table of elapsed days that is the rule of
    /// [com.soliscode.quant.time.daycount.Thirty360ISDADayCount] (F-006 R-09).
    public static final InterestRateBasis US_CORPORATE_BOND = new InterestRateBasis(
        DayCounts.THIRTY_360_ISDA, CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);

    /// The coupon rate basis for municipal bonds: 30/360 ISDA, semiannual, as [#US_MUNI_BOND], with no compounding
    /// inside a coupon period. A municipal coupon pays 100&middot;R/M, and its interest accrues as
    /// "Rate &times; Par &times; days / days in year" (MSRB Rule G-33(a) and (b)(i)(B)); F-006 design section 10.1.
    public static final InterestRateBasis US_MUNI_COUPON = new InterestRateBasis(
        DayCounts.THIRTY_360_ISDA, CompoundingMethod.SIMPLE, Frequency.SEMIANNUAL);

    /// The coupon rate basis for U.S. Treasury notes and bonds: Actual/Actual (ICMA), semiannual, as
    /// [#US_TREASURY_BOND], with no compounding inside a coupon period: "annual coupon rate x number of days
    /// accrued/number of days in year" (ICMA Rule 251.1), and SSCM's coupon of 100&middot;R/M; F-006 design
    /// section 10.1.
    public static final InterestRateBasis US_TREASURY_COUPON = new InterestRateBasis(
        DayCounts.ACTUAL_ACTUAL_ICMA, CompoundingMethod.SIMPLE, Frequency.SEMIANNUAL);

    /// The coupon rate basis for U.S. corporate and agency bonds: 30/360, semiannual, as [#US_CORPORATE_BOND], with
    /// no compounding inside a coupon period: SSCM's coupon of 100&middot;R/M, prorated for an odd period (FINRA Rule
    /// 11620(b)); F-006 design section 10.1.
    public static final InterestRateBasis US_CORPORATE_COUPON = new InterestRateBasis(
        DayCounts.THIRTY_360_ISDA, CompoundingMethod.SIMPLE, Frequency.SEMIANNUAL);

    private InterestRateBases() {
    }
}
