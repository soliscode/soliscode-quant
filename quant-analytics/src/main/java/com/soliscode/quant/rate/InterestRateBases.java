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

    private InterestRateBases() {
    }
}
