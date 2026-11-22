/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

/**
 * <p>Classes that implement day counting (year fraction) conventions. In bond markets, a day count convention is a
 * standardized method used to calculate the amount of accrued interest between coupon payment dates. The convention
 * specifies the method for determining the number of days between two coupon payment dates, which is then used to
 * calculate the amount of interest due to the bondholder.</p>
 *
 * <p>Different day count conventions can be used in different markets or for different types of bonds.Day count
 * conventions are important because they determine how accrued interest is calculated and can impact the price of a
 * bond. It is essential to understand the day count convention used for a particular bond in order to accurately
 * calculate the interest due to the bondholder.</p>
 *
 * <p>Day count conventions are typically created by industry organizations or associations, such as the International
 * Swaps and Derivatives Association (ISDA) or the International Capital Market Association (ICMA). These organizations
 * develop and publish standard market conventions that are widely accepted and used by market participants.</p>
 */
@NullMarked
package com.soliscode.quant.time.daycount;

import org.jspecify.annotations.NullMarked;
