package com.soliscode.quant.instrument.spec;

import com.soliscode.quant.instrument.CouponBond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.rate.InterestRateBasis;

/// The base class for coupon bond specifications.
///
/// @param <B> The type of the bond builder.
/// @param <I> The type of the bond.
public abstract class CouponBondSpec <B extends CouponBond.Builder<B, I>, I extends CouponBond>
    extends BondSpec<B, I> {

    /// Creates a new `CouponBondSpec`.
    public CouponBondSpec() {
    }

    /// Sets the bond defaults (see [BondSpec]) and the market's default roll convention and date adjustment in the
    /// builder. The coupon frequency, compounding and day count are taken from the market's default coupon rate
    /// basis.
    ///
    /// @param builder The builder to set the values in.
    /// @param market  The market to take the values from.
    protected void setDefaultsFromMarket(final CouponBond.Builder<B, I> builder, final BondMarket market) {
        super.setDefaultsFromMarket(builder, market);
        builder.setRollConvention(market.getDefaultRollConvention());
        builder.setDateAdjustment(market.getDefaultDateAdjustment());

        InterestRateBasis couponBasis = market.getDefaultCouponRateBasis();
        builder.setCouponFrequency(couponBasis.getFrequency());
        builder.setCouponCompounding(couponBasis.getCompounding());
        builder.setCouponDayCount(couponBasis.getDayCount());
    }
}
