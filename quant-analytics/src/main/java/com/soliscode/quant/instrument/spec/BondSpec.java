package com.soliscode.quant.instrument.spec;

import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.BondMarket;

import java.time.LocalDate;

public abstract class BondSpec<B extends Bond.Builder<B, I>, I extends Bond>
        extends InstrumentSpec<B, BondMarket, I> {

    protected static final double DEFAULT_ORIGINAL_NOTIONAL = 100.0;

    protected void setDefaultsFromMarket(Bond.Builder<B, I> builder, final BondMarket market) {
        super.setDefaultsFromMarket(builder, market);
        builder.setYieldBasis(market.getDefaultYieldBasis());
        builder.setFirstSettleDate(LocalDate.now());
        builder.setOriginalNotional(DEFAULT_ORIGINAL_NOTIONAL);
        builder.setPriceConvention(market.getDefaultPriceConvention());
    }
}
