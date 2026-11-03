package com.soliscode.quant.time;

import java.time.temporal.*;
import java.util.Collections;
import java.util.List;

public final class TemporalUnitAmount implements TemporalAmount {
    private final TemporalUnit unit;
    private final long amount;

    private TemporalUnitAmount(final long amount, final TemporalUnit unit) {
        this.amount = amount;
        this.unit = unit;
    }

    /**
     * Creates a temporal amount from a 'TemporalUnit' and an amount.
     * @param amount the amount of the unit.
     * @param unit the temporal unit.
     * @return the temporal unit amount.
     */
    public static TemporalAmount of(final long amount, final TemporalUnit unit) {
        return new TemporalUnitAmount(amount, unit);
    }

    @Override
    public long get(final TemporalUnit u) {
        return this.unit.equals(u) ? amount : 0;
    }

    @Override
    public List<TemporalUnit> getUnits() {
        return Collections.singletonList(unit);
    }

    @Override
    public Temporal addTo(final Temporal temporal) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Temporal subtractFrom(final Temporal temporal) {
        throw new UnsupportedOperationException();
    }
}
