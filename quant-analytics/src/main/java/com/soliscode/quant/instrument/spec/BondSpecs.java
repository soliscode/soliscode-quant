package com.soliscode.quant.instrument.spec;

import com.soliscode.quant.instrument.spec.us.municipal.MunicipalFixedCouponBondSpec;

public class BondSpecs {
    public static final FixedCouponBondSpec DEFAULT_FIXED_COUPON_BOND = DefaultFixedCouponBondSpec.getInstance();
    public static final FixedCouponBondSpec MUNICIPAL_FIXED_COUPON_BOND = MunicipalFixedCouponBondSpec.getInstance();
}
