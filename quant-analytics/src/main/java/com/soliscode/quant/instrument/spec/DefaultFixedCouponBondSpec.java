package com.soliscode.quant.instrument.spec;

import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Markets;

public class DefaultFixedCouponBondSpec extends FixedCouponBondSpec {

    private static final FixedCouponBondSpec INSTANCE = new DefaultFixedCouponBondSpec();

    public static FixedCouponBondSpec getInstance() {
        return INSTANCE;
    }

    @Override
    public void setDefaults(FixedCouponBond.Builder builder) {
        BondMarket market = Markets.defaultBondMarket();
        setDefaultsFromMarket(builder, market);
    }

    public static FixedCouponBond.Builder builder() {
        return new FixedCouponBond.Builder(getInstance());
    }
}
