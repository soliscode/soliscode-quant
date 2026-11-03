package com.soliscode.quant.instrument.spec;

import com.soliscode.quant.core.builder.IncompleteBuilderException;
import com.soliscode.quant.instrument.Instrument;
import com.soliscode.quant.market.Market;

import java.util.function.Supplier;

public abstract class InstrumentSpec<B extends Instrument.Builder<B, M, I>, M extends Market, I extends Instrument<M>> {

    static public Supplier<IncompleteBuilderException> missingField(final String fieldName) {
        return () -> new IncompleteBuilderException("Missing field " + fieldName);
    }

    abstract public void setDefaults(B builder);

    abstract public I build(B builder);

    protected void setDefaultsFromMarket(Instrument.Builder<B, M, I> builder, final M market) {
        builder.setMarket(market);
        builder.setHolidayCalendar(market.getDefaultCalendar());
    }
}
