package com.soliscode.quant.calc;

import java.time.LocalDate;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.jetbrains.annotations.NotNull;

import com.soliscode.quant.core.util.Preconditions;

/**
 * This object is used to hold the results of calculating the present value of an instrument based upon
 * either the price or the yield.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class YieldAnalysis implements BondAnalysis {
    private final DerivativeStructure pvD;
    private final double price;
    private final double yield;
    private final LocalDate settleDate;
    private final LocalDate priceToDate;
    private final double accruedInterest;

    /**
     * The field constructor used to initialize the object with the results of the analysis.
     * @param pvDArg            The present value and the first two derivatives with respect to the yield.
     * @param priceArg          The price of the bond at the settle date.
     * @param yieldArg          The yield of the bond at the settle date.
     * @param settleDateArg     The settlement date.
     * @param priceToDateArg    The final redemption date the bond was priced to.
     * @param accruedInterestArg   The accrued interest at the settlement date.
     */
    public YieldAnalysis(final DerivativeStructure pvDArg, final double priceArg, final double yieldArg,
            final LocalDate settleDateArg, final LocalDate priceToDateArg,
            final double accruedInterestArg) {
        Preconditions.notNull(pvDArg, settleDateArg, priceToDateArg);
        this.pvD = pvDArg;
        this.price = priceArg;
        this.yield = yieldArg;
        this.settleDate = settleDateArg;
        this.priceToDate = priceToDateArg;
        this.accruedInterest = accruedInterestArg;
    }

    /**
     * {@inheritDoc}
     * This method will return the yield at settle.
     */
    @Override
    public double getRateOrSpread() {
        return yield;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getPrice() {
        return price;
    }

    /**
     * Returns the yield based upon the present value of the bond at settle.
     * @return The yield of the bond at settle.
     */
    public double getYield() {
        return yield;
    }

    /**
     * {@inheritDoc}
     * This method will return the yield duration. The yield duration is the first derivative of the
     * present value with respect to the yield.
     */
    @Override
    public double getDuration() {
        return pvD.getPartialDerivative(1);
    }

    /**
     * {@inheritDoc}
     * This method will return the yield convexity. The yield convexity is the second derivative of the
     * present value with respect to the yield.
     */
    @Override
    public double getConvexity() {
        return pvD.getPartialDerivative(2);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public @NotNull LocalDate getSettleDate() {
        return settleDate;
    }

    /**
     * Returns the final redemption date the bond was priced to. For bonds with embedded options, this
     * could be prior to the maturity of the bond.
     * @return The final redemption date the bond was priced to.
     */
    public LocalDate getPriceToDate() {
        return priceToDate;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getPresentValue() {
        return pvD.getValue();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getAccruedInterest() {
        return accruedInterest;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DerivativeStructure getPresentValueDerivatives() {
        return pvD;
    }
}
