package com.soliscode.quant.instrument.spec;

import com.soliscode.quant.instrument.spec.us.municipal.MunicipalFixedCouponBondSpec;

/// The bond specifications provided by the library.
public final class BondSpecs {
    /// The fixed coupon bond specification for the default bond market.
    public static final FixedCouponBondSpec DEFAULT_FIXED_COUPON_BOND = DefaultFixedCouponBondSpec.getInstance();
    /// The fixed coupon bond specification for the U.S. municipal bond market.
    public static final FixedCouponBondSpec MUNICIPAL_FIXED_COUPON_BOND = MunicipalFixedCouponBondSpec.getInstance();

    // Holds constants only, so it is not instantiated.
    private BondSpecs() { }
}
