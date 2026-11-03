package com.soliscode.quant.calc;

import java.time.LocalDate;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import com.soliscode.quant.core.util.Preconditions;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.curve.ZeroRateCurve;

/// This object is used to hold the results of calculating the present value of an instrument based upon
/// either the price or the option-adjusted spread (i.e. OAS).
///
/// @author evanbergstrom
/// @since 1.0.0
public class OASAnalysis implements BondAnalysis {

    private final DerivativeStructure pvD;
    private final double price;
    private final double oas;
    private final double accruedInterest;
    private final double averageLife;
    private final double maxLife;
    private final LocalDate tradeDate;
    private final LocalDate settleDate;
    private final ZeroRateCurve zeroCurve;
    private final FactorPath<Double> volatility;

    /// The field constructor used to initialize the object with the results of the analysis. It runs in constant
    /// time.
    ///
    /// @param pvDArg            The present value and the first two derivatives with respect to the spread.
    /// @param priceArg          The price of the bond at the settle date.
    /// @param oasArg            The options-adjusted spread of the bond at the settle date.
    /// @param accruedInterestArg   The accrued interest at the settlement date.
    /// @param averageLifeArg    The average life for the bond.
    /// @param maxLifeArg        The longest final redemption date during the analysis.
    /// @param tradeDateArg      The date the bond is traded.
    /// @param settleDateArg     The settlement date.
    /// @param zeroCurveArg      The zero-rate curve used discount the cashflows.
    /// @param volatilityArg     The volatility if the discount rate used to value the embedded options.
    public OASAnalysis(final @NotNull DerivativeStructure pvDArg, final double priceArg, final double oasArg,
            final double accruedInterestArg, final double averageLifeArg, final double maxLifeArg,
            final @NotNull LocalDate tradeDateArg, final @NotNull LocalDate settleDateArg,
            final @NotNull ZeroRateCurve zeroCurveArg, final @NotNull FactorPath<Double> volatilityArg) {
        Preconditions.notNull(pvDArg, tradeDateArg, settleDateArg, zeroCurveArg, volatilityArg);
        this.pvD = pvDArg;
        this.price = priceArg;
        this.oas = oasArg;
        this.accruedInterest = accruedInterestArg;
        this.averageLife = averageLifeArg;
        this.maxLife = maxLifeArg;
        this.tradeDate = tradeDateArg;
        this.settleDate = settleDateArg;
        this.zeroCurve = zeroCurveArg;
        this.volatility = volatilityArg;
    }

    /// Creates an OAS analysis from a z-spread analysis for bonds with no embedded options. It runs in constant time.
    ///
    /// @param analysis   The z-spread analysis used to value the bond.
    /// @param volatilityArg The volatility if the discount rate used to value the embedded options.
    /// @param maxLifeArg The longest final redemption date during the analysis.
    public OASAnalysis(final @NotNull ZSpreadAnalysis analysis, final @NotNull FactorPath<Double> volatilityArg,
                       final double maxLifeArg) {
        this.pvD = analysis.getPresentValueDerivatives();
        this.price = analysis.getPrice();
        this.oas = analysis.getSpread();
        this.accruedInterest = analysis.getAccruedInterest();
        this.averageLife = analysis.getAverageLife();
        this.maxLife = maxLifeArg;
        this.tradeDate = analysis.getTradeDate();
        this.settleDate = analysis.getSettleDate();
        this.zeroCurve = analysis.getZeroCurve();
        this.volatility = volatilityArg;
    }

    /// Returns the price of the bond at the settle date.
    /// @return The price of the bond.
    /// @complexity _constant time_
    @Override
    @Contract(pure=true)
    public final double getPrice() {
        return price;
    }

    /// Returns the options-adjusted spread of the bond at the settle date.
    /// @return The option-adjusted spread.
    /// @complexity _constant time_
    @Contract(pure=true)
    public final double getOas() {
        return oas;
    }

    /// Returns the option-adjusted spread duration of the bond for the price at the settle date.
    /// @return The OAS duration of the bond.
    /// @complexity _constant time_
    @Override
    @Contract(pure=true)
    public final double getDuration() {
        return pvD.getPartialDerivative(1);
    }

    /// Returns the option-adjusted spread convexity of the bond for the price at the settle date.
    /// @return The OAS convexity of the bond.
    /// @complexity _constant time_
    @Override
    @Contract(pure=true)
    public final double getConvexity() {
        return pvD.getPartialDerivative(2);
    }

    /// Gets the zero-rate curve used discount the cashflows.
    /// @return the zero-rate curve.
    /// @complexity _constant time_
    @Contract(pure=true)
    public @NotNull ZeroRateCurve getZeroCurve() {
        return zeroCurve;
    }

    /// Returns the volatility if the discount rate used to value the embedded options.
    /// @return the discount rate volatility.
    /// @complexity _constant time_
    @Contract(pure=true)
    public final @NotNull FactorPath<Double> getVolatility() {
        return volatility;
    }

    /// Returns the date the bond is traded.
    /// @return The date the bond is traded.
    /// @complexity _constant time_
    @Contract(pure=true)
    public final @NotNull LocalDate getTradeDate() {
        return tradeDate;
    }

    /// Returns the settlement date.
    /// @return The settlement date.
    /// @complexity _constant time_
    @Override
    @Contract(pure=true)
    public final @NotNull LocalDate getSettleDate() {
        return settleDate;
    }

    /// Returns the present value based upon the OAS.
    /// @return the present value.
    /// @complexity _constant time_
    @Override
    @Contract(pure=true)
    public final double getPresentValue() {
        return pvD.getValue();
    }

    /// Returns the accrued interest at the settlement date.
    /// @return The accrued interest.
    /// @complexity _constant time_
    @Override
    @Contract(pure=true)
    public final double getAccruedInterest() {
        return accruedInterest;
    }

    /// Returns the average life for the bond.
    /// @return The average life.
    /// @complexity _constant time_
    @Contract(pure=true)
    public final double getAverageLife() {
        return  averageLife;
    }

    /// Returns the longest final redemption date during the analysis (i.e. max life).
    /// @return the max life.
    /// @complexity _constant time_
    @Contract(pure=true)
    public final double getMaxLife() {
        return maxLife;
    }

    /// Returns the option-adjusted spread.
    /// @return the option-adjusted spread.
    /// @complexity _constant time_
    @Override
    @Contract(pure=true)
    public final double getRateOrSpread() {
        return oas;
    }

    /// Returns the present value and it's derivatives with respect to the oas.
    /// @return the present value and it's derivatives.
    /// @complexity _constant time_
    @Override
    @Contract(pure=true)
    public @NotNull DerivativeStructure getPresentValueDerivatives() {
        return pvD;
    }
}
