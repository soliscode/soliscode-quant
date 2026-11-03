package com.soliscode.quant.instrument.spec;

import com.soliscode.quant.instrument.CouponBond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.rate.InterestRateBasis;

public abstract class CouponBondSpec <B extends CouponBond.Builder<B, I>, I extends CouponBond>
    extends BondSpec<B, I> {

    protected void setDefaultsFromMarket(CouponBond.Builder<B, I> builder, final BondMarket market) {
        super.setDefaultsFromMarket(builder, market);
        builder.setRollConvention(market.getDefaultRollConvention());
        builder.setDateAdjustment(market.getDefaultDateAdjustment());

        InterestRateBasis couponBasis = market.getDefaultCouponRateBasis();
        builder.setCouponFrequency(couponBasis.getFrequency());
        builder.setCouponCompounding(couponBasis.getCompounding());
        builder.setCouponDayCount(couponBasis.getDayCount());
    }
}
