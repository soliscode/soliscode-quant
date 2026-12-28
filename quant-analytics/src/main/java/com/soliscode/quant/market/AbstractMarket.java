/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market;

import java.util.Objects;

import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;

/**
 * The base class for classes that implement the {@code Market} interface.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public abstract class AbstractMarket implements Market {

    private final String name;

    /**
     * Constructor for {@code AbstractMarket} objects.
     *
     * @param nameArg of the market.
     * @throws NullPointerException if {@code name} is null.
     */
    protected AbstractMarket(final String nameArg) {
        Preconditions.notNull(nameArg, "name");
        this.name = nameArg;
    }

    /**
     * Returns the hash code for the market object, from its name, default calendar and default settle delay: the
     * values {@link #equals(Object)} compares.
     *
     * @return the hash code.
     */
    @Override
    public int hashCode() {
        return Objects.hash(name, getDefaultCalendar(), getDefaultSettleDelay());
    }


    /**
     * Compares the market object to another object for equality. The objects will be equal if they are
     * both instances of {@link AbstractMarket} that can equal each other ({@link #canEqual(Object)}), with the same
     * name, default calendar and default settle delay.
     *
     * @return {@code true} if the objects are equal, {@code false} if they are not.
     */
    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof AbstractMarket other) || !other.canEqual(this)) {
            return false;
        }
        return Objects.equals(name, other.name)
            && Objects.equals(getDefaultCalendar(), other.getDefaultCalendar())
            && getDefaultSettleDelay() == other.getDefaultSettleDelay();
    }

    /**
     * Whether another market may equal this one. A subclass that compares more in {@link #equals(Object)}, and
     * hashes more in {@link #hashCode()}, overrides this to accept only markets of its own kind, so that
     * {@code equals} stays symmetric and agrees with {@code hashCode}: a plain market is then not equal to such a
     * market, in either order.
     *
     * @param other the other market, which {@code equals} is comparing with this one.
     * @return {@code true} if {@code other} may equal this market.
     */
    protected boolean canEqual(final Object other) {
        return other instanceof AbstractMarket;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getName() {
        return name;
    }

    /**
     * Returns the name of the market.
     *
     * @return the name of the market.
     */
    @Override
    public String toString() {
        return name;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Symbol<ZeroRateCurve> getDiscountCurveSymbol() {
        return Symbols.getDiscountCurveSymbol(this);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Symbol<FactorPath<Double>> getVolatilitySymbol() {
        return Symbols.getVolatilitySymbol(this);
    }
}
