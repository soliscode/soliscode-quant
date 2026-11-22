/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument.spec;

import com.soliscode.quant.instrument.DefaultFixedCouponBondSpec;
import com.soliscode.quant.instrument.FixedCouponBondSpec;
import com.soliscode.quant.instrument.spec.us.municipal.MunicipalFixedCouponBondSpec;

/// The bond specifications provided by the library.
///
/// The class is not final, and its constructor is protected, so a library that adds specifications of its own may
/// extend it: a subclass declares its own constants beside these, and is not instantiated either.
public class BondSpecs {
    /// The fixed coupon bond specification for the default bond market.
    public static final FixedCouponBondSpec DEFAULT_FIXED_COUPON_BOND = DefaultFixedCouponBondSpec.getInstance();
    /// The fixed coupon bond specification for the U.S. municipal bond market.
    public static final FixedCouponBondSpec MUNICIPAL_FIXED_COUPON_BOND = MunicipalFixedCouponBondSpec.getInstance();

    /// Creates the holder for a subclass. The class holds constants only, so it is not instantiated itself.
    protected BondSpecs() { }
}
