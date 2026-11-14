package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.apache.commons.math3.analysis.differentiation.UnivariateDifferentiableFunction;
import org.apache.commons.math3.exception.DimensionMismatchException;
import org.apache.commons.math3.exception.NoBracketingException;

import com.soliscode.common.collection.view.Views;
import com.soliscode.quant.calc.CashflowPresentValueCalculations.PVAnalysis;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.market.OptionConvention;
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
        return analysis(maturityDate, notional, yield, yieldBasis, yieldBasis, settleDate, settleDate, List.of(),
                options, optionConvention);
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
        return analysis(maturityDate, notional, yield, yieldBasis, finalPeriodBasis(yieldBasis), tradeDate,
                settleDate, periodDates, options, optionConvention);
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
     * in the walk the yield is the basis's implied rate; otherwise it is solved within the accuracy, evaluations and
     * bounds of the solver configuration.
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
        return presentValue(Algebras.DOUBLE, 0.0, maturityDate, notional, yield, yieldBasis, yieldBasis, settleDate,
                settleDate, List.of(), options, optionConvention).getPresentValue();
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
        return presentValue(Algebras.DOUBLE, 0.0, maturityDate, notional, yield, yieldBasis,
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
        return analysis(maturityDate, notional, yield, yieldBasis, yieldBasis, settleDate, settleDate, List.of(),
                options, optionConvention);
    }

    /**
     * Calculate the yield from the present value for a discount bond, with the settlement date as the trade date and
     * no final period, as the class description says. With no exercise date in the walk the yield is the basis's
     * implied rate whatever the solver configuration's bounds, as before F-006; otherwise it is solved within them.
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
        return yieldFromPresentValue(maturityDate, notional, presentValue, yieldBasis, yieldBasis, settleDate,
                settleDate, List.of(), options, optionConvention, solverConfig, false);
    }

    /**
     * Calculate the yield from the present value for a discount bond, as the class description says. With no exercise
     * date in the walk the yield is the implied rate of the maturity stream's basis; otherwise it is solved within
     * the accuracy, evaluations and bounds of the solver configuration, and a present value that no yield within the
     * bounds gives is refused with the solver's {@code NoBracketingException}.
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
        return yieldFromPresentValue(maturityDate, notional, presentValue, yieldBasis, finalPeriodBasis(yieldBasis),
                tradeDate, settleDate, periodDates, options, optionConvention, solverConfig, true);
    }

    /**
     * Calculate the yield from the price for a discount bond with no solver configuration given, as the class
     * description says: a yield that must be solved is solved with
     * {@link BondCalculations#DEFAULT_YIELD_SOLVER_CONFIG}, and with no exercise date in the walk the yield is the
     * basis's implied rate whatever it is, as before F-006 (design section 3.7).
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
        return yieldFromPresentValue(maturityDate, notional, price, yieldBasis, finalPeriodBasis(yieldBasis),
                tradeDate, settleDate, periodDates, options, optionConvention,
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

    // Internal Calculations

    private static InterestRateBasis finalPeriodBasis(final InterestRateBasis yieldBasis) {
        return Objects.requireNonNull(yieldBasis, "yieldBasis").getFinalPeriodBasis().orElse(yieldBasis);
    }

    private static double yieldFromPresentValue(final LocalDate maturityDate, final double notional,
            final double presentValue, final InterestRateBasis yieldBasis, final InterestRateBasis finalBasis,
            final LocalDate tradeDate, final LocalDate settleDate, final List<LocalDate> periodDates,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final SolverConfig solverConfig, final boolean boundClosedForm) {

        if (!settleDate.isBefore(maturityDate)) {
            // The redemption scheduled on the settlement date is the seller's, so none remains to solve for (#54).
            throw new IllegalArgumentException("settleDate: " + settleDate + " is on or after the maturity date "
                    + maturityDate + ", so no cash flow remains to solve a yield for");
        }

        if (evaluations(maturityDate, tradeDate, settleDate, options, optionConvention).isEmpty()) {
            final InterestRateBasis basis = holdsSettlement(periodDates, maturityDate, settleDate)
                    ? finalBasis : yieldBasis;
            final double yield = basis.impliedRate(notional / presentValue, settleDate, maturityDate);
            // The closed form keeps to the bounds of a solver configuration given, as the solver does (F-006 design
            // 3.7); with none given it is returned whatever it is, as before F-006.
            final double min = solverConfig.getMinValue();
            final double max = solverConfig.getMaxValue();
            if (boundClosedForm && !(yield >= min && yield <= max)) {
                throw new NoBracketingException(min, max,
                        presentValue(Algebras.DOUBLE, 0.0, maturityDate, notional, min, yieldBasis, finalBasis,
                                tradeDate, settleDate, periodDates, options, optionConvention).getPresentValue()
                                - presentValue,
                        presentValue(Algebras.DOUBLE, 0.0, maturityDate, notional, max, yieldBasis, finalBasis,
                                tradeDate, settleDate, periodDates, options, optionConvention).getPresentValue()
                                - presentValue);
            }
            return yield;
        }

        return CashflowYieldCalculations.solveForYield(presentValue, solverConfig,
            new UnivariateDifferentiableFunction() {
            @Override
            public double value(final double yield) {
                return presentValue(Algebras.DOUBLE, 0.0, maturityDate, notional, yield, yieldBasis, finalBasis,
                        tradeDate, settleDate, periodDates, options, optionConvention).getPresentValue();
            }

            @Override
            public DerivativeStructure value(final DerivativeStructure yield) throws DimensionMismatchException {
                return presentValue(Algebras.DERIVATIVE_STRUCTURE, yield.createConstant(0.0), maturityDate,
                        notional, yield, yieldBasis, finalBasis, tradeDate, settleDate, periodDates, options,
                        optionConvention).getPresentValue();
            }
        });
    }

    private static YieldAnalysis analysis(final LocalDate maturityDate, final double notional, final double yield,
            final InterestRateBasis yieldBasis, final InterestRateBasis finalBasis, final LocalDate tradeDate,
            final LocalDate settleDate, final List<LocalDate> periodDates, final List<EmbeddedOption> options,
            final OptionConvention optionConvention) {
        DerivativeStructure yieldD = new DerivativeStructure(1, 2, 0, yield);
        PVAnalysis<DerivativeStructure> pva = presentValue(Algebras.DERIVATIVE_STRUCTURE, yieldD.createConstant(0.0),
                maturityDate, notional, yieldD, yieldBasis, finalBasis, tradeDate, settleDate, periodDates, options,
                optionConvention);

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
            final LocalDate maturityDate, final double notional, final N yield, final InterestRateBasis yieldBasis,
            final InterestRateBasis finalBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final List<LocalDate> periodDates, final List<EmbeddedOption> options,
            final OptionConvention optionConvention) {

        Objects.requireNonNull(maturityDate, "maturityDate");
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
        N value = algebra.multiply(maturityDiscount.apply(settleDate, maturityDate), notional);
        LocalDate redemptionDate = maturityDate;
        double redemptionPrice = notional;
        double lifeWeighted = notional * yieldBasis.getDayCount().yearFraction(settleDate, maturityDate);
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
