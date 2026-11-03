package com.soliscode.quant.instrument.spec;

import java.time.LocalDate;
import java.time.ZoneId;

import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.BondMarket;

/// The base class for bond specifications.
///
/// @param <B> The type of the bond builder.
/// @param <I> The type of the bond.
public abstract class BondSpec<B extends Bond.Builder<B, I>, I extends Bond>
        extends InstrumentSpec<B, BondMarket, I> {

    /// The original notional that [#setDefaultsFromMarket(Bond.Builder, BondMarket)] sets in the builder.
    protected static final double DEFAULT_ORIGINAL_NOTIONAL = 100.0;

    /// Creates a new `BondSpec`.
    public BondSpec() {
    }

    /// Sets the market and its defaults in the builder: the holiday calendar, the yield basis and the price
    /// convention. It also sets the first settlement date to today and the original notional to
    /// [#DEFAULT_ORIGINAL_NOTIONAL].
    ///
    /// @param builder The builder to set the values in.
    /// @param market  The market to take the values from.
    protected void setDefaultsFromMarket(final Bond.Builder<B, I> builder, final BondMarket market) {
        super.setDefaultsFromMarket(builder, market);
        builder.setYieldBasis(market.getDefaultYieldBasis());
        builder.setFirstSettleDate(LocalDate.now(ZoneId.systemDefault()));
        builder.setOriginalNotional(DEFAULT_ORIGINAL_NOTIONAL);
        builder.setPriceConvention(market.getDefaultPriceConvention());
    }
}
