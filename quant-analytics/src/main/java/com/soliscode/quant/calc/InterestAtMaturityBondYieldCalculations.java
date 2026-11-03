package com.soliscode.quant.calc;

import java.time.LocalDate;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;

import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;


/**
 * This class contains methods for performing yield calculations for a bond that only pays interest at maturity.
 * It contains methods for calculating Yield, Price and Present Value depending on the starting parameter. The
 * calculations provided are:
 * <ul>
 *   <li>Price from Yield</li>
 *   <li>Yield from Price</li>
 *   <li>Present Value from Yield</li>
 *   <li>Yield from Present Value</li>
 * </ul>
 * <p>The calculations can also provide other values in addition to the price or yield including the accrued interest,
 * present value, and present value derivatives with respect to the yield. For a complete list, see the analysis object
 * {@link YieldAnalysis}. It is used by the versions of these methods that perform a full
 * analysis to return the results. </p>
 * <p>These calculations do not handle embedded options.</p>
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class InterestAtMaturityBondYieldCalculations {

    private InterestAtMaturityBondYieldCalculations() {
    }

    /**
     * Computes a simple (no compounding) accrual of interest.
     * @param accrualRate   The rate the interest accrued.
     * @param notional      The notional amount for the bond.
     * @param accrualStart  The day  the interest starts accruing.
     * @param accrualEnd    The day the interest stop accruing.
     * @return The accrued interest.
     */
    public static double accruedInterest(final FixedRate accrualRate, final double notional,
            final LocalDate accrualStart, final LocalDate accrualEnd) {
        return accrualRate.getBasis().compoundFactor(accrualRate.getAnnualRate(), accrualStart, accrualEnd) - notional;
    }

    /**
     * Calculate the price from the yield for an interest at maturity bond.
     *
     * @param settleDate        The settlement date to discount the cashflows to.
     * @param yield             The yield to use as the discount rate.
     * @param firstSettleDate   The first day that the bond can settle after issuance.
     * @param maturityDate      The date the bond matures and all interest and principal is paid.
     * @param interestRate      The rate that interest accrues.
     * @param yieldBasis        The basis (convention) for the provided yield.
     * @param notional          The notional (face) value of the bond.
     * @param priceConvention   The price convention (i.e. clean price, dirty price).
     * @return The price for the cashflows based upon the yield.
     */
    public static double priceFromYield(final LocalDate settleDate, final double yield, final LocalDate firstSettleDate,
            final LocalDate maturityDate, final FixedRate interestRate, final InterestRateBasis yieldBasis,
            final double notional, final PriceConvention priceConvention) {

        double pv = presentValueFromYield(settleDate, yield, firstSettleDate, maturityDate, interestRate, yieldBasis,
                notional);
        double accrued = accruedInterest(interestRate, notional, firstSettleDate, settleDate);
        double price = priceConvention.presentValueFromPrice(pv, accrued);
        return price;
    }

    /**
     * Calculate the price from the yield for an interest at maturity bond.
     *
     * @param settleDate        The settlement date to discount the cashflows to.
     * @param yield             The yield to use as the discount rate.
     * @param firstSettleDate   The first day that the bond can settle after issuance.
     * @param maturityDate      The date the bond matures and all interest and principal is paid.
     * @param interestRate      The rate that interest accrues.
     * @param yieldBasis        The basis (convention) for the provided yield.
     * @param notional          The notional (face) value of the bond.
     * @param priceConvention   The price convention (i.e. clean price, dirty price).
     * @return An analysis object containing the price and associated values.
     */
    public static YieldAnalysis priceFromYieldAnalysis(final LocalDate settleDate, final double yield,
            final LocalDate firstSettleDate, final LocalDate maturityDate, final FixedRate interestRate,
            final InterestRateBasis yieldBasis, final double notional, final PriceConvention priceConvention) {

        DerivativeStructure yieldD = new DerivativeStructure(1, 2, 0, yield);
        DerivativeStructure pvD = presentValueFromYield(settleDate, yieldD, firstSettleDate, maturityDate, interestRate,
                yieldBasis, notional);
        double pv = pvD.getValue();
        double accrued = accruedInterest(interestRate, notional, firstSettleDate, settleDate);
        double price = pv - accrued;

        return new YieldAnalysis(pvD, price, yield, settleDate, maturityDate, accrued);
    }

    /**
     * Calculate the yield from the price for an interest at maturity bond.
     *
     * @param settleDate        The settlement date to discount the cashflows to.
     * @param price             The price to use to calculate the yield.
     * @param firstSettleDate   The first day that the bond can settle after issuance.
     * @param maturityDate      The date the bond matures and all interest and principal is paid.
     * @param interestRate      The rate that interest accrues.
     * @param yieldBasis        The basis (convention) for the provided yield.
     * @param notional          The notional (face) value of the bond.
     * @param priceConvention   The price convention (i.e. clean price, dirty price).
     * @return The yield for the bond.
     * @see PriceConvention
     */
    public static double yieldFromPrice(final LocalDate settleDate, final double price, final LocalDate firstSettleDate,
            final LocalDate maturityDate, final FixedRate interestRate, final InterestRateBasis yieldBasis,
            final double notional, final PriceConvention priceConvention) {

        double accrued = accruedInterest(interestRate, notional, firstSettleDate, settleDate);
        double pv = priceConvention.presentValueFromPrice(price, accrued);
        double yield = yieldFromPresentValue(settleDate, pv, firstSettleDate, maturityDate, interestRate, yieldBasis,
                notional);
        return yield;
    }

    /**
     * Calculate the yield from the price for an interest at maturity bond.
     *
     * @param settleDate        The settlement date to discount the cashflows to.
     * @param price             The price to use to calculate the yield.
     * @param firstSettleDate   The first day that the bond can settle after issuance.
     * @param maturityDate      The date the bond matures and all interest and principal is paid.
     * @param interestRate      The rate that interest accrues.
     * @param yieldBasis        The basis (convention) for the provided yield.
     * @param notional          The notional (face) value of the bond.
     * @param priceConvention   The price convention (i.e. clean price, dirty price).
     * @return TAn analysis object containing the yield and associated values.
     * @see PriceConvention
     */
    public static YieldAnalysis yieldFromPriceAnalysis(final LocalDate settleDate, final double price,
            final LocalDate firstSettleDate, final LocalDate maturityDate, final FixedRate interestRate,
            final InterestRateBasis yieldBasis, final double notional, final PriceConvention priceConvention) {

        double accrued = accruedInterest(interestRate, notional, firstSettleDate, settleDate);
        double pv = priceConvention.priceFromPresentValue(notional, accrued);
        double yield = yieldFromPresentValue(settleDate, pv, firstSettleDate, maturityDate, interestRate, yieldBasis,
                notional);
        return priceFromYieldAnalysis(settleDate, yield, firstSettleDate, maturityDate, interestRate, yieldBasis,
                notional, priceConvention);
    }

    /**
     * Calculate the present value ice from the yield for an interest at maturity bond.
     *
     * @param settleDate        The settlement date to discount the cashflows to.
     * @param yield             The yield to use as the discount rate.
     * @param firstSettleDate   The first day that the bond can settle after issuance.
     * @param maturityDate      The date the bond matures and all interest and principal is paid.
     * @param interestRate      The rate that interest accrues.
     * @param yieldBasis        The basis (convention) for the provided yield.
     * @param notional          The notional (face) value of the bond.
     * @return The present value for the bond based upon the yield.
     */
    public static double presentValueFromYield(final LocalDate settleDate, final double yield,
            final LocalDate firstSettleDate, final LocalDate maturityDate, final FixedRate interestRate,
            final InterestRateBasis yieldBasis, final double notional) {

        double redemptionValue = notional
                + interestRate.getBasis().compoundFactor(interestRate.getAnnualRate(), firstSettleDate, settleDate);
        double discountFactor = yieldBasis.discountFactor(yield, settleDate, maturityDate);
        return redemptionValue * discountFactor;
    }

    /**
     * Calculate the present value and it's derivatives from the yield for an interest at maturity bond.
     *
     * @param settleDate        The settlement date to discount the cashflows to.
     * @param yield             The yield to use as the discount rate.
     * @param firstSettleDate   The first day that the bond can settle after issuance.
     * @param maturityDate      The date the bond matures and all interest and principal is paid.
     * @param interestRate      The rate that interest accrues.
     * @param yieldBasis        The basis (convention) for the provided yield.
     * @param notional          The notional (face) value of the bond.
     * @return The present value and it;s derivatives.
     */
    public static DerivativeStructure presentValueFromYield(final LocalDate settleDate, final DerivativeStructure yield,
            final LocalDate firstSettleDate, final LocalDate maturityDate, final FixedRate interestRate,
            final InterestRateBasis yieldBasis, final double notional) {

        double redemptionValue = notional
                + interestRate.getBasis().compoundFactor(interestRate.getAnnualRate(), firstSettleDate, settleDate);
        DerivativeStructure discountFactor = yieldBasis.discountFactor(yield, settleDate, maturityDate);
        return discountFactor.multiply(redemptionValue);
    }

    /**
     * Analyze the present value from the yield for a set of cashflows and return the present value and it's
     * derivatives with respect to the yield. Each cashflow will be discounted to the settlement date using
     * the yield rate and basis. Any embedded options will be considered based upon the provided option convention.
     *
     * @param settleDate        The settlement date to discount the cashflows to.
     * @param yield             The yield to use as the discount rate.
     * @param firstSettleDate   The first day that the bond can settle after issuance.
     * @param maturityDate      The date the bond matures and all interest and principal is paid.
     * @param interestRate      The rate that interest accrues.
     * @param yieldBasis        The basis (convention) for the provided yield.
     * @param notional          The notional (face) value of the bond.
     * @param priceConvention   The price convention (i.e. clean price, dirty price).
     * @return An analysis object containing the present value and it;s derivatives.
     * @see CashflowSchedule
     * @see PriceConvention
     * @see OptionConvention
     */
    public static YieldAnalysis poresentValueFromYieldAnalysis(final LocalDate settleDate,
            final DerivativeStructure yield, final LocalDate firstSettleDate, final LocalDate maturityDate,
            final FixedRate interestRate, final InterestRateBasis yieldBasis, final double notional,
            final PriceConvention priceConvention) {

        // Calculate the present value from the cashflows based upon the yield. Using DerivativeStructure so we
        // can calculate the duration and convexity at the same time.
        double redemptionValue = notional
                + interestRate.getBasis().compoundFactor(interestRate.getAnnualRate(), firstSettleDate, settleDate);
        DerivativeStructure discountFactor = yieldBasis.discountFactor(yield, settleDate, maturityDate);
        DerivativeStructure pvD = discountFactor.multiply(redemptionValue);

        // Calculate the price and associated values from the present value and accrued interest.
        double presentValue = pvD.getValue();
        double accrued = accruedInterest(interestRate, notional, firstSettleDate, settleDate);
        double price = priceConvention.priceFromPresentValue(presentValue, accrued);

        return new YieldAnalysis(pvD, price, yield.getValue(), settleDate, maturityDate, accrued);
    }


    /**
     * Calculate the yield from the present value for an interest at maturity bond.
     * @param settleDate        The settlement date to discount the cashflows to.
     * @param presentValue      The present value of the bond on the settlement date.
     * @param firstSettleDate   The first day that the bond can settle after issuance.
     * @param maturityDate      The date the bond matures and all interest and principal is paid.
     * @param interestRate      The rate that interest accrues.
     * @param yieldBasis        The basis (convention) for the provided yield.
     * @param notional          The notional (face) value of the bond.
     * @return The yield of the bond.
     */
    public static double yieldFromPresentValue(final LocalDate settleDate, final double presentValue,
            final LocalDate firstSettleDate, final LocalDate maturityDate, final FixedRate interestRate,
            final InterestRateBasis yieldBasis, final double notional) {
        double redemptionValue = notional
                + interestRate.getBasis().compoundFactor(interestRate.getAnnualRate(), firstSettleDate, settleDate);
        double discountFactor = redemptionValue / presentValue;
        return yieldBasis.impliedRate(discountFactor, settleDate, maturityDate);
    }
}
