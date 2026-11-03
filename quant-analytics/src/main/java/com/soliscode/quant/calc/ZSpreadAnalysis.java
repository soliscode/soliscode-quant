package com.soliscode.quant.calc;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.jetbrains.annotations.NotNull;
import com.soliscode.quant.model.curve.ZeroRateCurve;

import java.time.LocalDate;

/**
 * This object is used to hold the results of calculating the present value of an instrument based upon
 * either the price or the zero volatility spread (z-spread).
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class ZSpreadAnalysis implements BondAnalysis {

    private final DerivativeStructure pvD;
    private final double price;
    private final double spread;
    private final double accruedInterest;
    private final LocalDate priceToDate;
    private final double averageLife;
    private final LocalDate tradeDate;
    private final LocalDate settleDate;
    private final ZeroRateCurve zeroCurve;

    /**
     * The field constructor used to initialize the object with the results of the analysis.
     *
     * @param pvD               The present value and the first two derivatives with respect to the spread.
     * @param price             The price of the bond at the settle date.
     * @param spread            The z-spread of the bond at the settle date.
     * @param priceToDate       The final redemption date the bond was priced to.
     * @param accruedInterest   The accrued interest at the settlement date.
     * @param averageLife       The weighted-average life for the bond.
     * @param tradeDate         The date the bond is traded.
     * @param settleDate        The date that the trade is settled.
     * @param zeroCurve         The zero-rate curve used discount the cashflows.
     */
    public ZSpreadAnalysis(final DerivativeStructure pvD, final double price, final double spread,
            final double accruedInterest, final LocalDate priceToDate, final double averageLife,
            final LocalDate tradeDate, final LocalDate settleDate, final ZeroRateCurve zeroCurve) {
        this.pvD = pvD;
        this.price = price;
        this.spread = spread;
        this.accruedInterest = accruedInterest;
        this.priceToDate = priceToDate;
        this.averageLife = averageLife;
        this.tradeDate = tradeDate;
        this.settleDate = settleDate;
        this.zeroCurve = zeroCurve;
    }

    /**
     * Returns the price of the bond at the settle date.
     * @return the price of the bond.
     */
    public final double getPrice() {
        return price;
    }

    /**
     * Returns the z-spread of the bond at the settle date.
     * @return the z-spread of the bond.
     */
    public final double getSpread() {
        return spread;
    }

    /**
     * The z-spread duration of the bond for the price at the settle date. This is the
     * first derivative of the present value with respect to the z-spread.
     * @return the z-spread duration of the bond,
     */
    public final double getDuration() {
        return pvD.getPartialDerivative(1);
    }

    /**
     * The z-spread convexity of the bond for the price at the settle date. This is the
     * second derivative of the present value with respect to the z-spread.
     * @return the z-spread convexity of the bond,
     */
    public final double getConvexity() {
        return pvD.getPartialDerivative(2);
    }

    /**
     * Returns the date that the trade is settled.
     * @return the settlement date.
     */
    public final @NotNull LocalDate getSettleDate() {
        return settleDate;
    }

    /**
     * Returns the date that the bond is traded.
     * @return the trade date.
     */
    public final LocalDate getTradeDate() {
        return tradeDate;
    }

    /**
     * Returns the present value based upon the yield.
     * @return the present value.
     */
    public double getPresentValue() {
        return pvD.getValue();
    }

    /**
     * Returns the accrued interest at the settlement date.
     * @return the accrued interest.
     */
    public double getAccruedInterest() {
        return accruedInterest;
    }

    /**
     * Returns the final redemption date the bond was priced to.
     * @return the final redemption date.
     */
    public LocalDate getPriceToDate() {
        return priceToDate;
    }

    /**
     * Returns the zero volatility spread for the present value and discount curve.
     * @return The z-spread
     */
    @Override
    public double getRateOrSpread() {
        return spread;
    }

    /**
     * Returns the present value and the first two derivatives based upon the spread.
     * @return The present value and derivatives at the settlement date.
     */
    @Override
    public DerivativeStructure getPresentValueDerivatives() {
        return pvD;
    }

    /**
     * Gets the zero-rate curve used discount the cashflows.
     * @return the zero-rate curve.
     */
    public ZeroRateCurve getZeroCurve() {
        return zeroCurve;
    }

    /**
     * Gets the weighted-average life for the bond.
     * @return the average life.
     */
    public double getAverageLife() {
        return averageLife;
    }
}
