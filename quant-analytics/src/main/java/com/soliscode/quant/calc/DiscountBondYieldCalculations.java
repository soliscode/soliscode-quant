package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.hipparchus.exception.LocalizedCoreFormats;
import org.hipparchus.exception.MathIllegalArgumentException;

import com.soliscode.common.collection.view.Views;
import com.soliscode.quant.calc.CashflowPresentValueCalculations.PVAnalysis;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.math.DerivativeStructureFunction;
import com.soliscode.quant.math.algebra.Algebra;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedOptionEval;
import com.soliscode.quant.option.ExerciseStrategy;
import com.soliscode.quant.rate.InterestRateBasis;

/**
 * This class contains methods for performing yield calculations for a bond that pays only principal at redemption and
 * trades at a discount. It contains methods for calculating Yield, Price and Present Value depending on the starting
 * parameter. The calculations provided are:
 * <ul>
 * <li>Price from Yield</li>
 * <li>Yield from Price</li>
 * <li>Present Value from Yield</li>
 * <li>Yield from Present Value</li>
 * </ul>
 * <p>
 * The calculations can also provide other values in addition to the price or yield including the present value, and
 * present value derivatives with respect to the yield. For a complete list, see the analysis object
 * {@link YieldAnalysis}. It is used by the versions of these methods that perform a full
 * analysis to return the results.
 * <p>
 * <b>Embedded options</b> (F-006 design sections 2 and 3.6). The calculation walks the exercise dates that
 * {@link EmbeddedOption#remainingEvaluations} gives for the trade date under the option convention, from the last back
 * to the first, as {@link CashflowPresentValueCalculations} does for a coupon bond: each possible redemption, each
 * exercise date after the settlement date and not after maturity, and maturity, ends a stream, valued directly from
 * settlement; an option is exercised on the date being evaluated when its test against its price, given the
 * continuation's value at that date (its present value at settlement over the exercise stream's discount factor),
 * says so. A full redemption replaces the continuation; a partial one redeems its portion and the rest continues,
 * the continuation scaled by the share of the notional not redeemed.
 * <p>
 * <b>The final period</b> (F-006 design section 3.2). The methods that take period dates discount a stream with the
 * yield basis's final-period basis ({@link InterestRateBasis#getFinalPeriodBasis()}) when settlement lies in the
 * stream's final period, the period of the period dates with c<sub>j&minus;1</sub> &lt; u &le; c<sub>j</sub> for its
 * redemption date u, that is when c<sub>j&minus;1</sub> &le; s &lt; c<sub>j</sub> for the settlement date s, and
 * otherwise with the yield basis; the
 * period dates are the bond's quasi-coupon dates, which the bond gives. A redemption date the period dates do not hold
 * is discounted with the yield basis. The methods without a trade date are the calculation without a final period:
 * they take the settlement date as the trade date, and discount every stream with the yield basis.
 * <p>
 * <b>The redemption's dates</b> (F-006 design section 11.2). The methods that take the redemption at maturity as a
 * {@link PrincipalPayment} read its scheduled date as the maturity, which bounds the walk (a settlement on or after it
 * leaves no cash flow), the exercise dates in it and the choice of the final period. The maturity stream is discounted
 * to the date the {@code discountTo} function gives, the scheduled or the payment date, and reported, with the
 * average life, at the payment date. The methods that take a maturity date are a redemption paid on that date. A
 * yield is taken in closed form only where the basis's year fraction from settlement to the date discounted to is
 * positive; otherwise it is solved.
 * <p>
 * The average life is the time from settlement to the redemptions valued, weighted by the notional each redeems, on the
 * yield basis's day count.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class DiscountBondYieldCalculations {

    /** Discount bond calculations do not support scenarios. */
    private static final Scenario NO_SCENARIO = Scenario.empty();

    private DiscountBondYieldCalculations() {
    }

    // Yield -> Price Calculations

    /**
     * Calculate the price from the yield for a discount bond, with the settlement date as the trade date and no final
     * period, as the class description says.
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param yield            The yield to use as the discount rate.
     * @param yieldBasis       The basis (convention) for the provided yield.
     * @param settleDate       The settlement date to discount the cashflows to, and the trade date.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @return The price for the bond based upon the yield.
     */
    public static double priceFromYield(final LocalDate maturityDate, final double notional, final double yield,
            final InterestRateBasis yieldBasis, final LocalDate settleDate, final List<EmbeddedOption> options,
            final OptionConvention optionConvention) {
        return presentValueFromYield(maturityDate, notional, yield, yieldBasis, settleDate, options,
                optionConvention);
    }

    /**
     * Calculate the price from the yield for a discount bond, as the class description says.
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param yield            The yield to use as the discount rate.
     * @param yieldBasis       The basis (convention) for the provided yield, with its final-period basis if any.
     * @param tradeDate        The trade date, which decides the options remaining.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param periodDates      The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @return The price for the bond based upon the yield.
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static double priceFromYield(final LocalDate maturityDate, final double notional, final double yield,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final List<LocalDate> periodDates, final List<EmbeddedOption> options,
            final OptionConvention optionConvention) {
        return presentValueFromYield(maturityDate, notional, yield, yieldBasis, tradeDate, settleDate, periodDates,
                options, optionConvention);
    }

    /**
     * Calculate the price and associated values from the yield for a discount bond, with the settlement date as the
     * trade date and no final period, as the class description says.
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param yield            The yield to use as the discount rate.
     * @param yieldBasis       The basis (convention) for the provided yield.
     * @param settleDate       The settlement date to discount the cashflows to, and the trade date.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @return An analysis of the price.
     */
    public static YieldAnalysis priceFromYieldAnalysis(final LocalDate maturityDate, final Double notional,
            final double yield, final InterestRateBasis yieldBasis, final LocalDate settleDate,
            final List<EmbeddedOption> options, final OptionConvention optionConvention) {
        return analysis(Redemption.on(maturityDate), notional, yield, yieldBasis, yieldBasis, settleDate, settleDate,
                List.of(), options, optionConvention);
    }

    /**
     * Calculate the price and associated values from the yield for a discount bond, as the class description says.
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param yield            The yield to use as the discount rate.
     * @param yieldBasis       The basis (convention) for the provided yield, with its final-period basis if any.
     * @param tradeDate        The trade date, which decides the options remaining.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param periodDates      The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @return An analysis of the price.
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static YieldAnalysis priceFromYieldAnalysis(final LocalDate maturityDate, final double notional,
            final double yield, final InterestRateBasis yieldBasis, final LocalDate tradeDate,
            final LocalDate settleDate, final List<LocalDate> periodDates, final List<EmbeddedOption> options,
            final OptionConvention optionConvention) {
        return analysis(Redemption.on(maturityDate), notional, yield, yieldBasis, finalPeriodBasis(yieldBasis),
                tradeDate, settleDate, periodDates, options, optionConvention);
    }

    // Price -> Yield Calculations

    /**
     * Calculate the yield from the price for a discount bond, with the settlement date as the trade date and no final
     * period, as the class description says.
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param price            The price of the bond.
     * @param yieldBasis       The basis (convention) for the provided yield.
     * @param settleDate       The settlement date to discount the cashflows to, and the trade date.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @param solverConfig     The configuration of the yield solver.
     * @return The yield of the bond.
     * @throws IllegalArgumentException if the settlement date is on or after the maturity date, when no cash flow
     *         remains (#54).
     */
    public static double yieldFromPrice(final LocalDate maturityDate, final double notional, final double price,
            final InterestRateBasis yieldBasis, final LocalDate settleDate, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final SolverConfig solverConfig) {
        return yieldFromPresentValue(maturityDate, notional, price, yieldBasis, settleDate, options, optionConvention,
                solverConfig);
    }

    /**
     * Calculate the yield from the price for a discount bond, as the class description says. With no exercise date
     * in the walk, and time from settlement to maturity, the yield is the basis's implied rate; otherwise it is
     * solved within the accuracy, evaluations and bounds of the solver configuration.
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param price            The price of the bond.
     * @param yieldBasis       The basis (convention) for the provided yield, with its final-period basis if any.
     * @param tradeDate        The trade date, which decides the options remaining.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param periodDates      The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @param solverConfig     The configuration of the yield solver.
     * @return The yield of the bond.
     * @throws IllegalArgumentException if the settlement date is on or after the maturity date, when no cash flow
     *         remains (#54).
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static double yieldFromPrice(final LocalDate maturityDate, final double notional, final double price,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final List<LocalDate> periodDates, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final SolverConfig solverConfig) {
        return yieldFromPresentValue(maturityDate, notional, price, yieldBasis, tradeDate, settleDate, periodDates,
                options, optionConvention, solverConfig);
    }

    /**
     * Calculate the yield and associated values from the price for a discount bond, with the settlement date as the
     * trade date and no final period, as the class description says.
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param price            The price of the bond.
     * @param yieldBasis       The basis (convention) for the provided yield.
     * @param settleDate       The settlement date to discount the cashflows to, and the trade date.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @param solverConfig     The configuration of the yield solver.
     * @return An analysis of the yield.
     * @throws IllegalArgumentException if the settlement date is on or after the maturity date, when no cash flow
     *         remains (#54).
     */
    public static YieldAnalysis yieldFromPriceAnalysis(final LocalDate maturityDate, final double notional,
            final double price, final InterestRateBasis yieldBasis, final LocalDate settleDate,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final SolverConfig solverConfig) {
        double yield = yieldFromPrice(maturityDate, notional, price, yieldBasis, settleDate, options, optionConvention,
                solverConfig);
        return priceFromYieldAnalysis(maturityDate, notional, yield, yieldBasis, settleDate, options, optionConvention);
    }

    /**
     * Calculate the yield and associated values from the price for a discount bond, as the class description says.
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param price            The price of the bond.
     * @param yieldBasis       The basis (convention) for the provided yield, with its final-period basis if any.
     * @param tradeDate        The trade date, which decides the options remaining.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param periodDates      The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @param solverConfig     The configuration of the yield solver.
     * @return An analysis of the yield.
     * @throws IllegalArgumentException if the settlement date is on or after the maturity date, when no cash flow
     *         remains (#54).
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static YieldAnalysis yieldFromPriceAnalysis(final LocalDate maturityDate, final double notional,
            final double price, final InterestRateBasis yieldBasis, final LocalDate tradeDate,
            final LocalDate settleDate, final List<LocalDate> periodDates, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final SolverConfig solverConfig) {
        double yield = yieldFromPrice(maturityDate, notional, price, yieldBasis, tradeDate, settleDate, periodDates,
                options, optionConvention, solverConfig);
        return priceFromYieldAnalysis(maturityDate, notional, yield, yieldBasis, tradeDate, settleDate, periodDates,
                options, optionConvention);
    }

    // Yield -> Present Value Calculations

    /**
     * Calculate the present value from the yield for a discount bond, with the settlement date as the trade date and
     * no final period, as the class description says.
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param yield            The yield to use as the discount rate.
     * @param yieldBasis       The basis (convention) for the provided yield.
     * @param settleDate       The settlement date to discount the cashflows to, and the trade date.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @return The present value of the bond.
     */
    public static double presentValueFromYield(final LocalDate maturityDate, final double notional, final double yield,
            final InterestRateBasis yieldBasis, final LocalDate settleDate, final List<EmbeddedOption> options,
            final OptionConvention optionConvention) {
        return presentValue(Algebras.DOUBLE, 0.0, Redemption.on(maturityDate), notional, yield, yieldBasis, yieldBasis,
                settleDate, settleDate, List.of(), options, optionConvention).getPresentValue();
    }

    /**
     * Calculate the present value from the yield for a discount bond, as the class description says.
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param yield            The yield to use as the discount rate.
     * @param yieldBasis       The basis (convention) for the provided yield, with its final-period basis if any.
     * @param tradeDate        The trade date, which decides the options remaining.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param periodDates      The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @return The present value of the bond.
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static double presentValueFromYield(final LocalDate maturityDate, final double notional, final double yield,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final List<LocalDate> periodDates, final List<EmbeddedOption> options,
            final OptionConvention optionConvention) {
        return presentValue(Algebras.DOUBLE, 0.0, Redemption.on(maturityDate), notional, yield, yieldBasis,
                finalPeriodBasis(yieldBasis), tradeDate, settleDate, periodDates, options, optionConvention)
                .getPresentValue();
    }

    /**
     * Calculate the present value and associated values from the yield for a discount bond, with the settlement date
     * as the trade date and no final period, as the class description says.
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param yield            The yield to use as the discount rate.
     * @param yieldBasis       The basis (convention) for the provided yield.
     * @param settleDate       The settlement date to discount the cashflows to, and the trade date.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @return An analysis of the present value.
     */
    public static YieldAnalysis presentValueFromYieldAnalysis(final LocalDate maturityDate, final double notional,
            final double yield, final InterestRateBasis yieldBasis, final LocalDate settleDate,
            final List<EmbeddedOption> options, final OptionConvention optionConvention) {
        return analysis(Redemption.on(maturityDate), notional, yield, yieldBasis, yieldBasis, settleDate, settleDate,
                List.of(), options, optionConvention);
    }

    /**
     * Calculate the yield from the present value for a discount bond, with the settlement date as the trade date and
     * no final period, as the class description says. With no exercise date in the walk, and time from
     * settlement to maturity, the yield is the basis's implied rate whatever the solver configuration's bounds, as
     * before F-006; otherwise it is solved within them.
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param presentValue     The present value of the bond.
     * @param yieldBasis       The basis (convention) for the provided yield.
     * @param settleDate       The settlement date to discount the cashflows to, and the trade date.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @param solverConfig     The configuration of the yield solver.
     * @return The yield of the bond.
     * @throws IllegalArgumentException if the settlement date is on or after the maturity date, when no cash flow
     *         remains (#54).
     */
    public static double yieldFromPresentValue(final LocalDate maturityDate, final double notional,
            final double presentValue, final InterestRateBasis yieldBasis, final LocalDate settleDate,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final SolverConfig solverConfig) {
        return yieldFromPresentValue(Redemption.on(maturityDate), notional, presentValue, yieldBasis, yieldBasis,
                settleDate, settleDate, List.of(), options, optionConvention, solverConfig, false);
    }

    /**
     * Calculate the yield from the present value for a discount bond, as the class description says. With no exercise
     * date in the walk, and time from settlement to maturity, the yield is the implied rate of the maturity stream's
     * basis; otherwise it is solved within
     * the accuracy, evaluations and bounds of the solver configuration, and a present value that no yield within the
     * bounds gives is refused with the solver's {@code MathIllegalArgumentException} (specifier
     * {@code NOT_BRACKETING_INTERVAL}).
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param presentValue     The present value of the bond.
     * @param yieldBasis       The basis (convention) for the provided yield, with its final-period basis if any.
     * @param tradeDate        The trade date, which decides the options remaining.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param periodDates      The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @param solverConfig     The configuration of the yield solver.
     * @return The yield of the bond.
     * @throws IllegalArgumentException if the settlement date is on or after the maturity date, when no cash flow
     *         remains (#54).
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static double yieldFromPresentValue(final LocalDate maturityDate, final double notional,
            final double presentValue, final InterestRateBasis yieldBasis, final LocalDate tradeDate,
            final LocalDate settleDate, final List<LocalDate> periodDates, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final SolverConfig solverConfig) {
        return yieldFromPresentValue(Redemption.on(maturityDate), notional, presentValue, yieldBasis,
                finalPeriodBasis(yieldBasis), tradeDate, settleDate, periodDates, options, optionConvention,
                solverConfig, true);
    }

    /**
     * Calculate the yield from the price for a discount bond with no solver configuration given, as the class
     * description says: a yield that must be solved is solved with
     * {@link BondCalculations#DEFAULT_YIELD_SOLVER_CONFIG}, and with no exercise date in the walk, and time from
     * settlement to maturity, the yield is the basis's implied rate whatever it is, as before F-006 (design section
     * 3.7).
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param price            The price of the bond.
     * @param yieldBasis       The basis (convention) for the provided yield, with its final-period basis if any.
     * @param tradeDate        The trade date, which decides the options remaining.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param periodDates      The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @return The yield of the bond.
     * @throws IllegalArgumentException if the settlement date is on or after the maturity date, when no cash flow
     *         remains (#54).
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static double yieldFromPrice(final LocalDate maturityDate, final double notional, final double price,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final List<LocalDate> periodDates, final List<EmbeddedOption> options,
            final OptionConvention optionConvention) {
        return yieldFromPresentValue(Redemption.on(maturityDate), notional, price, yieldBasis,
                finalPeriodBasis(yieldBasis), tradeDate, settleDate, periodDates, options, optionConvention,
                BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG, false);
    }

    /**
     * Calculate the yield and associated values from the price for a discount bond with no solver configuration
     * given, as {@link #yieldFromPrice(LocalDate, double, double, InterestRateBasis, LocalDate, LocalDate, List, List,
     * OptionConvention)} does.
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param price            The price of the bond.
     * @param yieldBasis       The basis (convention) for the provided yield, with its final-period basis if any.
     * @param tradeDate        The trade date, which decides the options remaining.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param periodDates      The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @return An analysis of the yield.
     * @throws IllegalArgumentException if the settlement date is on or after the maturity date, when no cash flow
     *         remains (#54).
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static YieldAnalysis yieldFromPriceAnalysis(final LocalDate maturityDate, final double notional,
            final double price, final InterestRateBasis yieldBasis, final LocalDate tradeDate,
            final LocalDate settleDate, final List<LocalDate> periodDates, final List<EmbeddedOption> options,
            final OptionConvention optionConvention) {
        final double yield = yieldFromPrice(maturityDate, notional, price, yieldBasis, tradeDate, settleDate,
                periodDates, options, optionConvention);
        return priceFromYieldAnalysis(maturityDate, notional, yield, yieldBasis, tradeDate, settleDate, periodDates,
                options, optionConvention);
    }

    // A redemption paid on a date of its own (F-006 design section 11.2)

    /**
     * Calculate the price from the yield for a discount bond whose redemption at maturity is paid on a date of its
     * own, as the class description says: the walk is bounded by the redemption's scheduled date, the maturity
     * stream is discounted to the date {@code discountTo} gives, and the redemption is reported at its payment date.
     *
     * @param redemption       The redemption at maturity: its scheduled date is the maturity, and it is paid on its
     *                         payment date; only its dates are read.
     * @param discountTo       The date the redemption is discounted to, its scheduled or its payment date.
     * @param notional         The notional amount of the bond.
     * @param yield            The yield to use as the discount rate.
     * @param yieldBasis       The basis (convention) for the provided yield, with its final-period basis if any.
     * @param tradeDate        The trade date, which decides the options remaining.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param periodDates      The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @return The price for the bond based upon the yield.
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static double priceFromYield(final PrincipalPayment redemption,
            final Function<Cashflow, LocalDate> discountTo, final double notional, final double yield,
            final InterestRateBasis yieldBasis,
            final LocalDate tradeDate, final LocalDate settleDate, final List<LocalDate> periodDates,
            final List<EmbeddedOption> options, final OptionConvention optionConvention) {
        return presentValueFromYield(redemption, discountTo, notional, yield, yieldBasis, tradeDate, settleDate,
                periodDates, options, optionConvention);
    }

    /**
     * Calculate the price and associated values from the yield for a discount bond whose redemption at maturity is
     * paid on a date of its own, as {@link #priceFromYield(PrincipalPayment, Function, double, double,
     * InterestRateBasis, LocalDate, LocalDate, List, List, OptionConvention)} does.
     *
     * @param redemption       The redemption at maturity: its scheduled date is the maturity, and it is paid on its
     *                         payment date; only its dates are read.
     * @param discountTo       The date the redemption is discounted to, its scheduled or its payment date.
     * @param notional         The notional amount of the bond.
     * @param yield            The yield to use as the discount rate.
     * @param yieldBasis       The basis (convention) for the provided yield, with its final-period basis if any.
     * @param tradeDate        The trade date, which decides the options remaining.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param periodDates      The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @return An analysis of the price.
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static YieldAnalysis priceFromYieldAnalysis(final PrincipalPayment redemption,
            final Function<Cashflow, LocalDate> discountTo, final double notional, final double yield,
            final InterestRateBasis yieldBasis,
            final LocalDate tradeDate, final LocalDate settleDate, final List<LocalDate> periodDates,
            final List<EmbeddedOption> options, final OptionConvention optionConvention) {
        return analysis(Redemption.of(redemption, discountTo), notional, yield, yieldBasis,
                finalPeriodBasis(yieldBasis), tradeDate, settleDate, periodDates, options, optionConvention);
    }

    /**
     * Calculate the present value from the yield for a discount bond whose redemption at maturity is paid on a date
     * of its own, as {@link #priceFromYield(PrincipalPayment, Function, double, double, InterestRateBasis, LocalDate,
     * LocalDate, List, List, OptionConvention)} does.
     *
     * @param redemption       The redemption at maturity: its scheduled date is the maturity, and it is paid on its
     *                         payment date; only its dates are read.
     * @param discountTo       The date the redemption is discounted to, its scheduled or its payment date.
     * @param notional         The notional amount of the bond.
     * @param yield            The yield to use as the discount rate.
     * @param yieldBasis       The basis (convention) for the provided yield, with its final-period basis if any.
     * @param tradeDate        The trade date, which decides the options remaining.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param periodDates      The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @return The present value of the bond.
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static double presentValueFromYield(final PrincipalPayment redemption,
            final Function<Cashflow, LocalDate> discountTo, final double notional, final double yield,
            final InterestRateBasis yieldBasis,
            final LocalDate tradeDate, final LocalDate settleDate, final List<LocalDate> periodDates,
            final List<EmbeddedOption> options, final OptionConvention optionConvention) {
        return presentValue(Algebras.DOUBLE, 0.0, Redemption.of(redemption, discountTo), notional, yield, yieldBasis,
                finalPeriodBasis(yieldBasis), tradeDate, settleDate, periodDates, options, optionConvention)
                .getPresentValue();
    }

    /**
     * Calculate the yield from the present value for a discount bond whose redemption at maturity is paid on a date
     * of its own, as the class description says. With no exercise date in the walk, and time from settlement to the
     * date discounted to, the yield is the implied rate of the maturity stream's basis; otherwise it is solved within
     * the accuracy, evaluations and bounds of the solver configuration, and a present value that no yield within the
     * bounds gives is refused with the solver's {@code MathIllegalArgumentException} (specifier
     * {@code NOT_BRACKETING_INTERVAL}).
     *
     * @param redemption       The redemption at maturity: its scheduled date is the maturity, and it is paid on its
     *                         payment date; only its dates are read.
     * @param discountTo       The date the redemption is discounted to, its scheduled or its payment date.
     * @param notional         The notional amount of the bond.
     * @param presentValue     The present value of the bond.
     * @param yieldBasis       The basis (convention) for the provided yield, with its final-period basis if any.
     * @param tradeDate        The trade date, which decides the options remaining.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param periodDates      The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @param solverConfig     The configuration of the yield solver.
     * @return The yield of the bond.
     * @throws IllegalArgumentException if the settlement date is on or after the redemption's scheduled date, when
     *         no cash flow remains (#54).
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static double yieldFromPresentValue(final PrincipalPayment redemption,
            final Function<Cashflow, LocalDate> discountTo, final double notional, final double presentValue,
            final InterestRateBasis yieldBasis,
            final LocalDate tradeDate, final LocalDate settleDate, final List<LocalDate> periodDates,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final SolverConfig solverConfig) {
        return yieldFromPresentValue(Redemption.of(redemption, discountTo), notional, presentValue, yieldBasis,
                finalPeriodBasis(yieldBasis), tradeDate, settleDate, periodDates, options, optionConvention,
                solverConfig, true);
    }

    /**
     * Calculate the yield from the price for a discount bond whose redemption at maturity is paid on a date of its
     * own, as {@link #yieldFromPresentValue(PrincipalPayment, Function, double, double, InterestRateBasis, LocalDate,
     * LocalDate, List, List, OptionConvention, SolverConfig)} does.
     *
     * @param redemption       The redemption at maturity: its scheduled date is the maturity, and it is paid on its
     *                         payment date; only its dates are read.
     * @param discountTo       The date the redemption is discounted to, its scheduled or its payment date.
     * @param notional         The notional amount of the bond.
     * @param price            The price of the bond.
     * @param yieldBasis       The basis (convention) for the provided yield, with its final-period basis if any.
     * @param tradeDate        The trade date, which decides the options remaining.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param periodDates      The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @param solverConfig     The configuration of the yield solver.
     * @return The yield of the bond.
     * @throws IllegalArgumentException if the settlement date is on or after the redemption's scheduled date, when
     *         no cash flow remains (#54).
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static double yieldFromPrice(final PrincipalPayment redemption,
            final Function<Cashflow, LocalDate> discountTo, final double notional, final double price,
            final InterestRateBasis yieldBasis,
            final LocalDate tradeDate, final LocalDate settleDate, final List<LocalDate> periodDates,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final SolverConfig solverConfig) {
        return yieldFromPresentValue(redemption, discountTo, notional, price, yieldBasis, tradeDate, settleDate,
                periodDates, options, optionConvention, solverConfig);
    }

    /**
     * Calculate the yield from the price for a discount bond whose redemption at maturity is paid on a date of its
     * own, with no solver configuration given: a yield that must be solved is solved with
     * {@link BondCalculations#DEFAULT_YIELD_SOLVER_CONFIG}, and a closed-form yield is returned whatever it is, as
     * {@link #yieldFromPrice(LocalDate, double, double, InterestRateBasis, LocalDate, LocalDate, List, List,
     * OptionConvention)} does.
     *
     * @param redemption       The redemption at maturity: its scheduled date is the maturity, and it is paid on its
     *                         payment date; only its dates are read.
     * @param discountTo       The date the redemption is discounted to, its scheduled or its payment date.
     * @param notional         The notional amount of the bond.
     * @param price            The price of the bond.
     * @param yieldBasis       The basis (convention) for the provided yield, with its final-period basis if any.
     * @param tradeDate        The trade date, which decides the options remaining.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param periodDates      The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @return The yield of the bond.
     * @throws IllegalArgumentException if the settlement date is on or after the redemption's scheduled date, when
     *         no cash flow remains (#54).
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static double yieldFromPrice(final PrincipalPayment redemption,
            final Function<Cashflow, LocalDate> discountTo, final double notional, final double price,
            final InterestRateBasis yieldBasis,
            final LocalDate tradeDate, final LocalDate settleDate, final List<LocalDate> periodDates,
            final List<EmbeddedOption> options, final OptionConvention optionConvention) {
        return yieldFromPresentValue(Redemption.of(redemption, discountTo), notional, price, yieldBasis,
                finalPeriodBasis(yieldBasis), tradeDate, settleDate, periodDates, options, optionConvention,
                BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG, false);
    }

    /**
     * Calculate the yield and associated values from the price for a discount bond whose redemption at maturity is
     * paid on a date of its own, as {@link #yieldFromPrice(PrincipalPayment, Function, double, double,
     * InterestRateBasis, LocalDate, LocalDate, List, List, OptionConvention, SolverConfig)} does.
     *
     * @param redemption       The redemption at maturity: its scheduled date is the maturity, and it is paid on its
     *                         payment date; only its dates are read.
     * @param discountTo       The date the redemption is discounted to, its scheduled or its payment date.
     * @param notional         The notional amount of the bond.
     * @param price            The price of the bond.
     * @param yieldBasis       The basis (convention) for the provided yield, with its final-period basis if any.
     * @param tradeDate        The trade date, which decides the options remaining.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param periodDates      The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @param solverConfig     The configuration of the yield solver.
     * @return An analysis of the yield.
     * @throws IllegalArgumentException if the settlement date is on or after the redemption's scheduled date, when
     *         no cash flow remains (#54).
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static YieldAnalysis yieldFromPriceAnalysis(final PrincipalPayment redemption,
            final Function<Cashflow, LocalDate> discountTo, final double notional, final double price,
            final InterestRateBasis yieldBasis,
            final LocalDate tradeDate, final LocalDate settleDate, final List<LocalDate> periodDates,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final SolverConfig solverConfig) {
        final double yield = yieldFromPrice(redemption, discountTo, notional, price, yieldBasis, tradeDate, settleDate,
                periodDates, options, optionConvention, solverConfig);
        return priceFromYieldAnalysis(redemption, discountTo, notional, yield, yieldBasis, tradeDate, settleDate,
                periodDates, options, optionConvention);
    }

    /**
     * Calculate the yield and associated values from the price for a discount bond whose redemption at maturity is
     * paid on a date of its own, with no solver configuration given, as {@link #yieldFromPrice(PrincipalPayment,
     * Function, double, double, InterestRateBasis, LocalDate, LocalDate, List, List, OptionConvention)} does.
     *
     * @param redemption       The redemption at maturity: its scheduled date is the maturity, and it is paid on its
     *                         payment date; only its dates are read.
     * @param discountTo       The date the redemption is discounted to, its scheduled or its payment date.
     * @param notional         The notional amount of the bond.
     * @param price            The price of the bond.
     * @param yieldBasis       The basis (convention) for the provided yield, with its final-period basis if any.
     * @param tradeDate        The trade date, which decides the options remaining.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param periodDates      The bond's (quasi-)coupon dates in increasing order, which bound its final periods.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @return An analysis of the yield.
     * @throws IllegalArgumentException if the settlement date is on or after the redemption's scheduled date, when
     *         no cash flow remains (#54).
     * @throws NullPointerException if an argument is {@code null}.
     */
    public static YieldAnalysis yieldFromPriceAnalysis(final PrincipalPayment redemption,
            final Function<Cashflow, LocalDate> discountTo, final double notional, final double price,
            final InterestRateBasis yieldBasis,
            final LocalDate tradeDate, final LocalDate settleDate, final List<LocalDate> periodDates,
            final List<EmbeddedOption> options, final OptionConvention optionConvention) {
        final double yield = yieldFromPrice(redemption, discountTo, notional, price, yieldBasis, tradeDate, settleDate,
                periodDates, options, optionConvention);
        return priceFromYieldAnalysis(redemption, discountTo, notional, yield, yieldBasis, tradeDate, settleDate,
                periodDates, options, optionConvention);
    }

    // Internal Calculations

    /// The redemption at maturity: its scheduled date, which bounds the walk, the date it is paid on, and the date it
    /// is discounted to (F-006 design 11.2).
    private record Redemption(LocalDate scheduled, LocalDate paid, LocalDate discounted) {

        /// A redemption paid on its scheduled date, and discounted to it.
        static Redemption on(final LocalDate maturityDate) {
            Objects.requireNonNull(maturityDate, "maturityDate");
            return new Redemption(maturityDate, maturityDate, maturityDate);
        }

        /// A principal payment's redemption, discounted to the date the function gives.
        static Redemption of(final PrincipalPayment redemption, final Function<Cashflow, LocalDate> discountTo) {
            Objects.requireNonNull(redemption, "redemption");
            Objects.requireNonNull(discountTo, "discountTo");
            return new Redemption(redemption.getScheduledDate(), redemption.getDate(),
                    Objects.requireNonNull(discountTo.apply(redemption), "discountTo"));
        }
    }

    private static InterestRateBasis finalPeriodBasis(final InterestRateBasis yieldBasis) {
        return Objects.requireNonNull(yieldBasis, "yieldBasis").getFinalPeriodBasis().orElse(yieldBasis);
    }

    private static double yieldFromPresentValue(final Redemption redemption, final double notional,
            final double presentValue, final InterestRateBasis yieldBasis, final InterestRateBasis finalBasis,
            final LocalDate tradeDate, final LocalDate settleDate, final List<LocalDate> periodDates,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final SolverConfig solverConfig, final boolean boundClosedForm) {

        final LocalDate maturityDate = Objects.requireNonNull(redemption, "redemption").scheduled();
        if (!settleDate.isBefore(maturityDate)) {
            // The redemption scheduled on the settlement date is the seller's, so none remains to solve for (#54).
            throw new IllegalArgumentException("settleDate: " + settleDate + " is on or after the maturity date "
                    + maturityDate + ", so no cash flow remains to solve a yield for");
        }

        final InterestRateBasis maturityBasis = holdsSettlement(periodDates, maturityDate, settleDate)
                ? finalBasis : yieldBasis;
        // The closed form needs time to the date discounted to; a payment moved to or before settlement is solved
        // for, as one payment left is (F-006 design 10.4 and 11.2).
        if (evaluations(maturityDate, tradeDate, settleDate, options, optionConvention).isEmpty()
                && maturityBasis.getDayCount().yearFraction(settleDate, redemption.discounted()) > 0.0) {
            final double yield = maturityBasis.impliedRate(notional / presentValue, settleDate,
                    redemption.discounted());
            // The closed form keeps to the bounds of a solver configuration given, as the solver does (F-006 design
            // 3.7); with none given it is returned whatever it is, as before F-006.
            final double min = solverConfig.getMinValue();
            final double max = solverConfig.getMaxValue();
            if (boundClosedForm && !(yield >= min && yield <= max)) {
                throw new MathIllegalArgumentException(LocalizedCoreFormats.NOT_BRACKETING_INTERVAL, min, max,
                        presentValue(Algebras.DOUBLE, 0.0, redemption, notional, min, yieldBasis, finalBasis,
                                tradeDate, settleDate, periodDates, options, optionConvention).getPresentValue()
                                - presentValue,
                        presentValue(Algebras.DOUBLE, 0.0, redemption, notional, max, yieldBasis, finalBasis,
                                tradeDate, settleDate, periodDates, options, optionConvention).getPresentValue()
                                - presentValue);
            }
            return yield;
        }

        return CashflowYieldCalculations.solveForYield(presentValue, solverConfig,
            new DerivativeStructureFunction() {
            @Override
            public double value(final double yield) {
                return presentValue(Algebras.DOUBLE, 0.0, redemption, notional, yield, yieldBasis, finalBasis,
                        tradeDate, settleDate, periodDates, options, optionConvention).getPresentValue();
            }

            @Override
            protected DerivativeStructure valueOfVariable(final DerivativeStructure yield) {
                return presentValue(Algebras.DERIVATIVE_STRUCTURE, yield.getFactory().constant(0.0), redemption,
                        notional, yield, yieldBasis, finalBasis, tradeDate, settleDate, periodDates, options,
                        optionConvention).getPresentValue();
            }
        });
    }

    private static YieldAnalysis analysis(final Redemption redemption, final double notional, final double yield,
            final InterestRateBasis yieldBasis, final InterestRateBasis finalBasis, final LocalDate tradeDate,
            final LocalDate settleDate, final List<LocalDate> periodDates, final List<EmbeddedOption> options,
            final OptionConvention optionConvention) {
        DerivativeStructure yieldD = new DSFactory(1, 2).variable(0, yield);
        PVAnalysis<DerivativeStructure> pva = presentValue(Algebras.DERIVATIVE_STRUCTURE,
                yieldD.getFactory().constant(0.0), redemption, notional, yieldD, yieldBasis, finalBasis, tradeDate,
                settleDate, periodDates, options, optionConvention);

        DerivativeStructure pvD = pva.getPresentValue();
        double price = pvD.getValue();
        return new YieldAnalysis(pvD, price, yield, settleDate, pva.getRedemptionDate(), pva.getRedemptionPrice(),
                0.0);
    }

    /// The exercise evaluations in the walk: those remaining on the trade date under the convention, after the
    /// settlement date and not after maturity.
    private static List<EmbeddedOptionEval> evaluations(final LocalDate maturityDate, final LocalDate tradeDate,
            final LocalDate settleDate, final List<EmbeddedOption> options, final OptionConvention optionConvention) {
        return EmbeddedOption.remainingEvaluations(options, tradeDate, optionConvention).stream()
                .filter(e -> e.getDate().isAfter(settleDate) && !e.getDate().isAfter(maturityDate))
                .collect(Collectors.toList());
    }

    /// Whether settlement lies in the final period of the stream redeemed on a date, the period of the period dates
    /// with c &lt; date &le; c': whether c &le; settlement &lt; c'.
    private static boolean holdsSettlement(final List<LocalDate> periodDates, final LocalDate redemptionDate,
            final LocalDate settleDate) {
        for (int i = 1; i < periodDates.size(); i++) {
            final LocalDate start = periodDates.get(i - 1);
            final LocalDate end = periodDates.get(i);
            if (start.isBefore(redemptionDate) && !end.isBefore(redemptionDate)) {
                return !start.isAfter(settleDate) && end.isAfter(settleDate);
            }
        }
        return false;
    }

    private static <N> PVAnalysis<N> presentValue(final Algebra<N> algebra, final N zero,
            final Redemption redemption, final double notional, final N yield, final InterestRateBasis yieldBasis,
            final InterestRateBasis finalBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final List<LocalDate> periodDates, final List<EmbeddedOption> options,
            final OptionConvention optionConvention) {

        final LocalDate maturityDate = Objects.requireNonNull(redemption, "redemption").scheduled();
        Objects.requireNonNull(tradeDate, "tradeDate");
        Objects.requireNonNull(settleDate, "settleDate");
        Objects.requireNonNull(periodDates, "periodDates");
        Objects.requireNonNull(options, "options");
        Objects.requireNonNull(optionConvention, "optionConvention");

        if (!settleDate.isBefore(maturityDate)) {
            return new PVAnalysis<>(zero, settleDate, 0.0, 0.0);
        }

        final BiFunction<LocalDate, LocalDate, N> bondDiscount = (from, to) -> yieldBasis.discountFactor(yield, from,
                to);
        final BiFunction<LocalDate, LocalDate, N> finalDiscount = (from, to) -> finalBasis.discountFactor(yield, from,
                to);

        // The maturity stream.
        final BiFunction<LocalDate, LocalDate, N> maturityDiscount =
                holdsSettlement(periodDates, maturityDate, settleDate) ? finalDiscount : bondDiscount;
        // The maturity stream is discounted to the date the convention chooses, and reported at its payment date.
        N value = algebra.multiply(maturityDiscount.apply(settleDate, redemption.discounted()), notional);
        LocalDate redemptionDate = redemption.paid();
        double redemptionPrice = notional;
        double lifeWeighted = notional * yieldBasis.getDayCount().yearFraction(settleDate, redemption.paid());
        double lifePrincipal = notional;

        for (final EmbeddedOptionEval eval : Views.reverseList(
                evaluations(maturityDate, tradeDate, settleDate, options, optionConvention))) {
            final EmbeddedOption option = eval.getOption();
            final LocalDate exerciseDate = eval.getDate();
            final ExerciseStrategy strategy = optionConvention.getStrategyForOption(option);

            final BiFunction<LocalDate, LocalDate, N> exerciseDiscount =
                    holdsSettlement(periodDates, exerciseDate, settleDate) ? finalDiscount : bondDiscount;
            final N exerciseFactor = exerciseDiscount.apply(settleDate, exerciseDate);
            final double valueAtExercise = algebra.asDouble(value) / algebra.asDouble(exerciseFactor);
            // A certain redemption is exercised on its date under every convention (F-006 design section 3.5).
            if (!option.isCertain()
                    && !option.isExercised(valueAtExercise, strategy, notional, notional, NO_SCENARIO)) {
                continue;
            }

            final Cashflow exerciseCashflow = option.getCashflowOnExercise(exerciseDate, strategy, notional, notional,
                    NO_SCENARIO);
            final N exerciseValue = algebra.multiply(exerciseFactor,
                    exerciseCashflow.getCashAmount(NO_SCENARIO, notional));
            final double years = yieldBasis.getDayCount().yearFraction(settleDate, exerciseDate);
            if (option.isFullRedemption()) {
                value = exerciseValue;
                redemptionDate = exerciseCashflow.getDate();
                redemptionPrice = exerciseCashflow.getCashAmount(NO_SCENARIO, notional);
                lifeWeighted = notional * years;
                lifePrincipal = notional;
            } else if (exerciseCashflow.isPrincipal()) {
                // The portion redeemed is a stream of its own; the rest continues at the notional left. The value is
                // the sum of the two (F-006 design section 6: the product it was is fixed).
                final double redeemed = Math.min(exerciseCashflow.getNotionalAmount(NO_SCENARIO, notional),
                        notional);
                final double share = redeemed / notional;
                value = algebra.add(algebra.multiply(value, 1.0 - share), exerciseValue);
                lifeWeighted = lifeWeighted * (1.0 - share) + redeemed * years;
                lifePrincipal = lifePrincipal * (1.0 - share) + redeemed;
            } else {
                value = algebra.add(value, exerciseValue);
            }
        }

        final double averageLife = lifePrincipal > 0.0 ? lifeWeighted / lifePrincipal : 0.0;
        return new PVAnalysis<>(value, redemptionDate, redemptionPrice, averageLife);
    }
}
