/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.rate;

import java.util.Arrays;
import java.util.List;

/// This class contains static values representing each of the most common
/// interest compounding methods.
///
/// @author evanbergstrom
/// @since 1.0.0

public final class CompoundingMethod {

    /// The static value to be used when selecting the simple compounding method.
    /// @see SimpleCompounding

    public static final SimpleCompounding SIMPLE = new SimpleCompounding();

    /// The static value to be used when selecting the periodic compounding method.
    /// @see PeriodicCompounding
    public static final PeriodicCompounding PERIODIC = new PeriodicCompounding();

    /// The static value to be used when selecting the continuous compounding method.
    /// @see ContinuousCompounding
    public static final ContinuousCompounding CONTINUOUS = new ContinuousCompounding();

    /// The static value for compounding that is periodic over whole periods and simple over the fraction left, the
    /// Treasury bill investment rate's (31 CFR Part 356, Appendix B, Section VI.D). It is not in [#VALUES].
    /// @see SimpleFractionCompounding
    public static final SimpleFractionCompounding SIMPLE_FRACTION = new SimpleFractionCompounding();

    /// The static value for simple discount, discount factor 1 &minus; d&middot;t (31 CFR Part 356, Appendix B,
    /// Section VI.A; MSRB Rule G-33(c)). It is not in [#VALUES].
    /// @see SimpleDiscountCompounding
    public static final SimpleDiscountCompounding SIMPLE_DISCOUNT = new SimpleDiscountCompounding();

    /// A list of the three general compounding methods: simple, periodic and continuous. The market-specific
    /// [#SIMPLE_FRACTION] and [#SIMPLE_DISCOUNT] are not in it.
    public static final List<Compounding> VALUES = Arrays.asList(SIMPLE, PERIODIC, CONTINUOUS);

    private CompoundingMethod() {
    }
}
