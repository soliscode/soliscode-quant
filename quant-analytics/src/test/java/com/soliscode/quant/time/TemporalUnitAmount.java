/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.time;

import java.time.temporal.Temporal;
import java.time.temporal.TemporalAmount;
import java.time.temporal.TemporalUnit;
import java.util.Collections;
import java.util.List;

public final class TemporalUnitAmount implements TemporalAmount {
    private final TemporalUnit unit;
    private final long amount;

    private TemporalUnitAmount(final long amountArg, final TemporalUnit unitArg) {
        this.amount = amountArg;
        this.unit = unitArg;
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
