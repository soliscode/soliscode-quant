package com.soliscode.quant.market;

import java.util.Objects;

import com.soliscode.quant.core.util.Preconditions;
import com.soliscode.quant.model.FactorPath;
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
        Preconditions.notNull(nameArg);
        this.name = nameArg;
    }

    /**
     * Returns the has code for the market object based upon the name of the market.
     *
     * @return the hash code.
     */
    @Override
    public int hashCode() {
        return Objects.hash(name, getDefaultCalendar(), getDefaultSettleDelay());
    }


    /**
     * Compares the market object to another object for equality. The objects will be equal if they are
     * both instances of {@link Market} and they have the same name.
     *
     * @return {@code true} if the objects are equal, {@code false} if they are not.
     */
    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof AbstractMarket other)) {
            return false;
        }
        return Objects.equals(name, other.name)
            && Objects.equals(getDefaultSettleDelay(), other.getDefaultSettleDelay());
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
