/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.hipparchus.analysis.differentiation.UnivariateDifferentiableFunction;
import org.jspecify.annotations.Nullable;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.math.DerivativeStructureFunction;
import com.soliscode.quant.math.DifferentiableFunction;
import com.soliscode.quant.math.RootSolvers;
import com.soliscode.quant.math.algebra.Algebra;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.math.solver.SolverMethod;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.model.lattice.RateLatticeNode;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedOptionEval;
import com.soliscode.quant.option.ExerciseStrategy;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.daycount.DayCount;

/// This class contains methods for performing OAS (option-adjusted spread) calculations given a set of cashflows.
/// It contains methods for calculating OAS, price and present value depending on the starting parameter. The
/// calculations provided are:
/// ## Price Calculations
/// | Method                            | Main Inputs                      | Outputs
/// | :-------------------------------- | :------------------------------- | :----------------------------- |
/// | [#priceFromOAS]                   | OAS, Zero Rate Curve, Volatility | Price                          |
/// | [#priceFromOAS]                   | OAS, Rate Lattice                | Price                          |
/// | [#priceAnalysisFromOAS]           | OAS, Zero Rate Curve, Volatility | Price Analysis (`OASAnalysis`) |
/// | [#priceAnalysisFromOAS]           | OAS, Rate Lattice                | Price Analysis (`OASAnalysis`) |
/// ## OAS Calculations
/// | Method                            | Main Inputs                                 | Outputs
/// | :-------------------------------- | :------------------------------------------ | :--------------------------- |
/// | [#oasFromPrice]                   | Price, Zero Rate Curve, Volatility          | OAS                          |
/// | [#oasFromPrice]                   | Price, Rate Lattice                         | OAS                          |
/// | [#oasAnalysisFromPrice]           | Price, Zero Rate Curve, Volatility          | OAS Analysis (`OASAnalysis`) |
/// | [#oasAnalysisFromPrice]           | Price, Rate Lattice                         | OAS Analysis (`OASAnalysis`) |
/// | [#oasFromPresentValue]            | Present Value, Zero Rate Curve, Volatility  | OAS                          |
/// | [#oasFromPresentValue]            | Present Value, Rate Lattice                 | OAS                          |
/// ## Present Value Calculations
/// | Method                            | Main Inputs                      | Outputs
/// | :-------------------------------- | :------------------------------- | :------------------------- |
/// | [#presentValueFromOAS]            | OAS, Zero Rate Curve, Volatility | Present Value              |
/// | [#presentValueFromOAS]            | OAS, Rate Lattice                | Present Value              |
///
/// The calculations can also provide other values in addition to the price or OAS including the accrued interest,
/// present value, and present value derivatives with respect to the OAS. For a complete list, see the analysis
/// object [OASAnalysis]. It is used by the versions of these methods that perform a full analysis to return the
/// results. For a detailed discussion of how embedded options are handled and how to use
/// [OptionConvention] to customize these calculations, see the documentation for
/// [CashflowPresentValueCalculations].
///
/// @author evanbergstrom
/// @since 1.0.0
public final class CashflowOASCalculations {

    private static final double INITIAL_OAS_GUESS = 0.0;

    /// The most bisections that find the OAS nearest a solver's bound that the basis's domain allows. They stop when
    /// the two ends are adjacent doubles, which takes at most about 2,100 halvings from a bound of
    /// `Double.MAX_VALUE` in magnitude: 1,024 binary orders of magnitude down to 2^-1074, and 52 bits of mantissa.
    private static final int ALLOWED_OAS_BISECTIONS = 2200;

    private CashflowOASCalculations() {
    }

    // Price Calculations

    /// Calculate the price from the oas for a set of cashflows. Each cashflow will be discounted to the settlement
    /// date using the oas applied to a binomial a lattice built from the rate curve and volatility. Any embedded
    /// options will be considered based upon the provided option convention.
    ///
    /// @param tradeDate         The trade date.
    /// @param settleDate        The settlement date to value the bond on.
    /// @param cashflows         The cashflows to discount.
    /// @param oas               The option adjusted spread used to calculate the discount rates.
    /// @param zeroCurve         The rate curve used to build the lattice.
    /// @param volatilityPath    The volatilities used to build the lattice.
    /// @param options           The embedded options.
    /// @param optionConvention  The convention for considering the options.
    /// @param scenario          The market scenario to use.
    /// @param priceConvention   The price convention (i.e. clean price, dirty price).
    /// @return the price for the cashflows based upon the oas, rate curve and volatilities.
    /// @throws IllegalArgumentException if the OAS puts a node's rate outside the rate basis's domain (F-007
    ///         requirements R-13a).
    /// @throws com.soliscode.quant.model.lattice.LatticeCalibrationException if a level of the lattice cannot be
    ///         calibrated to the curve.
    /// @complexity _polynomial time_ based on the number of cashflow dates.
    public static double priceFromOAS(final CashflowSchedule cashflows,
                                      final LocalDate tradeDate,
                                      final LocalDate settleDate,
                                      final double oas,
                                      final ZeroRateCurve zeroCurve,
                                      final FactorPath<Double> volatilityPath,
                                      final List<EmbeddedOption> options,
                                      final OptionConvention optionConvention,
                                      final Scenario scenario,
                                      final PriceConvention priceConvention) {

        RateLattice lattice = lattice(cashflows, tradeDate, settleDate, options, optionConvention, scenario, zeroCurve,
                volatilityPath);
        return priceFromOAS(cashflows, tradeDate, settleDate, oas, lattice, options, optionConvention, scenario,
                priceConvention);
    }

    /// Calculate the price from the oas for a set of cashflows. Each cashflow will be discounted to the settlement
    /// date using the oas applied to a binomial a lattice built from the rate curve and volatility. Any embedded
    /// options will be considered based upon the provided option convention.
    ///
    /// @param tradeDate         The trade date.
    /// @param settleDate        The settlement date to value the bond on.
    /// @param cashflows         The cashflows to discount.
    /// @param oas               The option adjusted spread used to calculate the discount rates.
    /// @param lattice           The binomial rate lattice to use to discount the cashflows.
    /// @param options           The embedded options.
    /// @param optionConvention  The convention for considering the options.
    /// @param scenario          The market scenario to use.
    /// @param priceConvention   The price convention (i.e. clean price, dirty price).
    /// @return the price for the cashflows based upon the oas and rate lattice.
    /// @throws IllegalArgumentException if the lattice does not start on the settlement date, or ends before the
    ///         last cashflow or exercise date, or the OAS puts a node's rate outside the rate basis's domain
    ///         (F-007 requirements R-11, R-13a).
    /// @complexity _polynomial time_ based on the number of lattice levels
    public static double priceFromOAS(final CashflowSchedule cashflows, final LocalDate tradeDate,
                                      final LocalDate settleDate, final double oas,
                                      final RateLattice lattice, final List<EmbeddedOption> options,
                                      final OptionConvention optionConvention,
                                      final Scenario scenario,
            final PriceConvention priceConvention) {

        final LatticeWalk walk = new LatticeWalk(cashflows, tradeDate, settleDate, lattice, options, optionConvention,
                scenario);
        double presentValue = walk.value(oas).presentValue();
        double accrued = CashflowCalculations.accruedInterest(cashflows, settleDate, scenario);
        return priceConvention.priceFromPresentValue(presentValue, accrued);
    }

    /// Analyze the price from the oas for a set of cashflows based upon the zero rate curve and volatilities. For a
    /// list of the associated values, see [OASAnalysis]. Each cashflow will be discounted to the settlement
    /// date using the oas applied to a binomial a lattice built from the rate curve and volatility. Any embedded
    /// options will be considered based upon the provided option convention.
    ///
    /// @param tradeDate         The trade date.
    /// @param settleDate        The settlement date to value the bond on.
    /// @param cashflows         The cashflows to discount.
    /// @param oas               The option adjusted spread used to calculate the discount rates.
    /// @param zeroCurve         The rate curve used to build the lattice.
    /// @param volatilityPath    The volatilities used to build the lattice.
    /// @param options           The embedded options.
    /// @param optionConvention  The convention for considering the options.
    /// @param scenario          The market scenario to use.
    /// @param priceConvention   The price convention (i.e. clean price, dirty price).
    /// @return An analysis object containing the price and associated values.
    /// @throws IllegalArgumentException if the OAS puts a node's rate outside the rate basis's domain (F-007
    ///         requirements R-13a).
    /// @throws com.soliscode.quant.model.lattice.LatticeCalibrationException if a level of the lattice cannot be
    ///         calibrated to the curve.
    /// @complexity _polynomial time_ based on the number of cashflow dates
    public static OASAnalysis priceAnalysisFromOAS(final CashflowSchedule cashflows,
                                                   final LocalDate tradeDate,
                                                   final LocalDate settleDate,
                                                   final double oas,
                                                   final ZeroRateCurve zeroCurve,
                                                   final FactorPath<Double> volatilityPath,
                                                   final List<EmbeddedOption> options,
                                                   final OptionConvention optionConvention,
                                                   final Scenario scenario,
                                                   final PriceConvention priceConvention) {

        RateLattice lattice = lattice(cashflows, tradeDate, settleDate, options, optionConvention, scenario, zeroCurve,
                volatilityPath);
        return priceAnalysisFromOAS(cashflows, tradeDate, settleDate, oas, lattice, options, optionConvention,
                scenario, priceConvention);
    }

    /// Analyze the price from the oas for a set of cashflows based upon a binomial rate lattice. For a
    /// list of the associated values, see [OASAnalysis]. Each cashflow will be discounted to the settlement
    /// date using the oas applied to a binomial a lattice. Any embedded options will be considered based upon the
    /// provided option convention.
    ///
    /// @param cashflows         The cashflows to discount.
    /// @param tradeDate         The trade date.
    /// @param settleDate        The settlement date to value the bond on.
    /// @param oas               The option adjusted spread used to calculate the discount rates.
    /// @param lattice           The binomial rate lattice to use to discount the cashflows.
    /// @param options           The embedded options.
    /// @param optionConvention  The convention for considering the options.
    /// @param scenario          The market scenario to use.
    /// @param priceConvention   The price convention (i.e. clean price, dirty price).
    /// @return An analysis object containing the price and associated values.
    /// @throws IllegalArgumentException if the lattice does not start on the settlement date, or ends before the
    ///         last cashflow or exercise date, or the OAS puts a node's rate outside the rate basis's domain
    ///         (F-007 requirements R-11, R-13a).
    /// @complexity _polynomial time_ based on the number of lattice levels
    public static OASAnalysis priceAnalysisFromOAS(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double oas, final RateLattice lattice,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario,
            final PriceConvention priceConvention) {

        final LatticeWalk walk = new LatticeWalk(cashflows, tradeDate, settleDate, lattice, options, optionConvention,
                scenario);
        DerivativeStructure oasD = new DSFactory(1, 2).variable(0, oas);
        final WalkResult<DerivativeStructure> result = walk.value(oasD);
        DerivativeStructure pvD = result.presentValue();
        double accrued = CashflowCalculations.accruedInterest(cashflows, settleDate, scenario);
        double price = priceConvention.priceFromPresentValue(pvD.getValue(), accrued);
        double avgLife = result.averageLife();
        double maxLife = result.maxLife();
        return new OASAnalysis(pvD, price, oas, accrued, avgLife, maxLife, tradeDate, settleDate,
                lattice.getRateCurve(), lattice.getVolatility());
    }

    // Calculations: Option Adjusted Spread

    /// Calculate the option adjusted spread (OAS) from the price for a set of cashflows. Each cashflow will be
    /// discounted to the settlement date using the oas applied to a binomial a lattice built from the rate curve and
    /// volatility. Any embedded options will be considered based upon the provided option convention.
    ///
    /// @param cashflows         The cashflows to discount.
    /// @param tradeDate         The trade date.
    /// @param settleDate        The settlement date to value the bond on.
    /// @param price             The price that the bond would trade at.
    /// @param zeroCurve         The rate curve used to build the lattice.
    /// @param volatilityPath    The volatilities used to build the lattice.
    /// @param options           The embedded options.
    /// @param optionConvention  The convention for considering the options.
    /// @param scenario          The market scenario to use.
    /// @param priceConvention   The price convention (i.e. clean price, dirty price).
    /// @param solverConfig      The configuration for the solver used to determine the oas.
    /// @return the option adjusted spread (OAS).
    /// @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
    /// @throws IllegalArgumentException if the OAS puts a node's rate outside the rate basis's domain (F-007
    ///         requirements R-13a).
    /// @throws IllegalArgumentException if the price needs an OAS outside those that keep every node's rate in its
    ///         basis's domain, where they are narrower than the solver's bounds (the user's decision, #24).
    /// @throws com.soliscode.quant.model.lattice.LatticeCalibrationException if a level of the lattice cannot be
    ///         calibrated to the curve.
    /// @complexity _polynomial time_ based on the number of cashflow dates. This method uses a numerical optimization
    ///             method that will require multiple iterations to converge.
    public static double oasFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final ZeroRateCurve zeroCurve,
            final FactorPath<Double> volatilityPath, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario,
            final PriceConvention priceConvention, final SolverConfig solverConfig) {
        CashflowCalculations.requireCashflowRemaining(cashflows, settleDate, scenario, "an OAS");
        RateLattice lattice = lattice(cashflows, tradeDate, settleDate, options, optionConvention, scenario, zeroCurve,
                volatilityPath);
        return oasFromPrice(cashflows, tradeDate, settleDate, price, lattice, options, optionConvention, scenario,
                priceConvention, solverConfig);
    }

    /// Calculate the option adjusted spread (OAS) from the price for a set of cashflows. Each cashflow will be
    /// discounted to the settlement date using the oas applied to a binomial a lattice provided as an argument.
    /// Any embedded options will be considered based upon the provided option convention.
    ///
    /// @param cashflows         The cashflows to discount.
    /// @param tradeDate         The trade date.
    /// @param settleDate        The settlement date to value the bond on.
    /// @param price             The price that the bond would trade at.
    /// @param lattice           The rate binomial rate lattice used to discount the cashflows.
    /// @param options           The embedded options.
    /// @param optionConvention  The convention for considering the options.
    /// @param scenario          The market scenario to use.
    /// @param priceConvention   The price convention (i.e. clean price, dirty price).
    /// @param solverConfig      The configuration for the solver used to determine the oas.
    /// @return the option adjusted spread (OAS).
    /// @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
    /// @throws IllegalArgumentException if the lattice does not start on the settlement date, or ends before the
    ///         last cashflow or exercise date, or the OAS puts a node's rate outside the rate basis's domain
    ///         (F-007 requirements R-11, R-13a).
    /// @throws IllegalArgumentException if the price needs an OAS outside those that keep every node's rate in its
    ///         basis's domain, where they are narrower than the solver's bounds (the user's decision, #24).
    /// @complexity _polynomial time_ based on the number of lattice levels. This method uses a numerical optimization
    ///             method that will require multiple iterations to converge.
    public static double oasFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final RateLattice lattice,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario,
            final PriceConvention priceConvention, final SolverConfig solverConfig) {
        double accruedInterest = CashflowCalculations.accruedInterest(cashflows, settleDate, scenario);
        double pv = priceConvention.presentValueFromPrice(price, accruedInterest);
        return oasFromPresentValue(cashflows, tradeDate, settleDate, pv, lattice, options, optionConvention,
                scenario, solverConfig);
    }

    /// Calculate the option adjusted spread (OAS) and related analytics from the price for a set of cashflows. For a
    /// list of the associated values, see [OASAnalysis].Each cashflow will be discounted to the settlement date
    /// using the oas applied to a binomial a lattice built from the rate curve and volatility. Any embedded options
    /// will be considered based upon the provided option convention.
    ///
    /// @param cashflows         The cashflows to discount.
    /// @param tradeDate         The trade date.
    /// @param settleDate        The settlement date to value the bond on.
    /// @param price             The price that the bond would trade at.
    /// @param zeroCurve         The rate curve used to build the lattice.
    /// @param volatilityPath    The volatilities used to build the lattice.
    /// @param options           The embedded options.
    /// @param optionConvention  The convention for considering the options.
    /// @param scenario          The market scenario to use.
    /// @param priceConvention   The price convention (i.e. clean price, dirty price).
    /// @param solverConfig      The configuration for the solver used to determine the oas.
    /// @return the option adjusted spread (OAS).
    /// @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
    /// @throws IllegalArgumentException if the OAS puts a node's rate outside the rate basis's domain (F-007
    ///         requirements R-13a).
    /// @throws IllegalArgumentException if the price needs an OAS outside those that keep every node's rate in its
    ///         basis's domain, where they are narrower than the solver's bounds (the user's decision, #24).
    /// @throws com.soliscode.quant.model.lattice.LatticeCalibrationException if a level of the lattice cannot be
    ///         calibrated to the curve.
    public static OASAnalysis oasAnalysisFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final ZeroRateCurve zeroCurve,
            final FactorPath<Double> volatilityPath, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario,
            final PriceConvention priceConvention, final SolverConfig solverConfig) {
        CashflowCalculations.requireCashflowRemaining(cashflows, settleDate, scenario, "an OAS");
        RateLattice lattice = lattice(cashflows, tradeDate, settleDate, options, optionConvention, scenario, zeroCurve,
                volatilityPath);
        return oasAnalysisFromPrice(cashflows, tradeDate, settleDate, price, lattice, options,
                optionConvention, scenario, priceConvention, solverConfig);
    }

    /// Calculate the option adjusted spread (OAS) and related analytics from the price for a set of cashflows. For a
    /// list of the associated values, see [OASAnalysis].Each cashflow will be discounted to the settlement date
    /// using the oas applied to a binomial a lattice provided as an argument. Any embedded options
    /// will be considered based upon the provided option convention.
    ///
    /// @param cashflows         The cashflows to discount.
    /// @param tradeDate         The trade date.
    /// @param settleDate        The settlement date to value the bond on.
    /// @param price             The price that the bond would trade at.
    /// @param lattice           The rate binomial rate lattice used to discount the cashflows.
    /// @param options           The embedded options.
    /// @param optionConvention  The convention for considering the options.
    /// @param scenario          The market scenario to use.
    /// @param priceConvention   The price convention (i.e. clean price, dirty price).
    /// @param solverConfig      The configuration for the solver used to determine the oas.
    /// @return the option adjusted spread (OAS).
    /// @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
    /// @throws IllegalArgumentException if the lattice does not start on the settlement date, or ends before the
    ///         last cashflow or exercise date, or the OAS puts a node's rate outside the rate basis's domain
    ///         (F-007 requirements R-11, R-13a).
    /// @throws IllegalArgumentException if the price needs an OAS outside those that keep every node's rate in its
    ///         basis's domain, where they are narrower than the solver's bounds (the user's decision, #24).
    public static OASAnalysis oasAnalysisFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final RateLattice lattice,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario,
            final PriceConvention priceConvention, final SolverConfig solverConfig) {

        double accruedInterest = CashflowCalculations.accruedInterest(cashflows, settleDate, scenario);
        double pv = priceConvention.presentValueFromPrice(price, accruedInterest);
        double oas = oasFromPresentValue(cashflows, tradeDate, settleDate, pv, lattice, options, optionConvention,
                scenario, solverConfig);
        return priceAnalysisFromOAS(cashflows, tradeDate, settleDate, oas, lattice, options,
                optionConvention, scenario, priceConvention);
    }

    /// Calculate the option adjusted spread (OAS) from the present value for a set of cashflows. Each cashflow will be
    /// discounted to the settlement date using the oas applied to a binomial a lattice built from the rate curve and
    /// volatility. Any embedded options will be considered based upon the provided option convention.
    ///
    /// @param cashflows         The cashflows to discount.
    /// @param tradeDate         The trade date.
    /// @param settleDate        The settlement date to value the bond on.
    /// @param presentValue      The present value that the bond would trade at.
    /// @param zeroCurve         The rate curve used to build the lattice.
    /// @param volatilityPath    The volatilities used to build the lattice.
    /// @param options           The embedded options.
    /// @param optionConvention  The convention for considering the options.
    /// @param scenario          The market scenario to use.
    /// @param solverConfig      The configuration for the solver used to determine the oas.
    /// @return the option adjusted spread (OAS).
    /// @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
    /// @throws IllegalArgumentException if the OAS puts a node's rate outside the rate basis's domain (F-007
    ///         requirements R-13a).
    /// @throws IllegalArgumentException if the price needs an OAS outside those that keep every node's rate in its
    ///         basis's domain, where they are narrower than the solver's bounds (the user's decision, #24).
    /// @throws com.soliscode.quant.model.lattice.LatticeCalibrationException if a level of the lattice cannot be
    ///         calibrated to the curve.
    public static double oasFromPresentValue(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double presentValue, final ZeroRateCurve zeroCurve,
            final FactorPath<Double> volatilityPath, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario, final SolverConfig solverConfig) {
        CashflowCalculations.requireCashflowRemaining(cashflows, settleDate, scenario, "an OAS");
        RateLattice lattice = lattice(cashflows, tradeDate, settleDate, options, optionConvention, scenario, zeroCurve,
                volatilityPath);
        return oasFromPresentValue(cashflows, tradeDate, settleDate, presentValue, lattice, options, optionConvention,
                scenario, solverConfig);
    }

    /// Calculate the option adjusted spread (OAS) from the present value for a set of cashflows. Each cashflow will be
    /// discounted to the settlement date using the oas applied to a binomial a lattice provided as an argument. Any
    /// embedded options will be considered based upon the provided option convention.
    ///
    /// @param cashflows         The cashflows to discount.
    /// @param tradeDate         The trade date.
    /// @param settleDate        The settlement date to value the bond on.
    /// @param presentValue      The present value that the bond would trade at.
    /// @param lattice           The rate binomial rate lattice used to discount the cashflows.
    /// @param options           The embedded options.
    /// @param optionConvention  The convention for considering the options.
    /// @param scenario          The market scenario to use.
    /// @param solverConfig      The configuration for the solver used to determine the oas.
    /// @return the option adjusted spread (OAS).
    /// @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
    /// @throws IllegalArgumentException if the lattice does not start on the settlement date, or ends before the
    ///         last cashflow or exercise date, or the OAS puts a node's rate outside the rate basis's domain
    ///         (F-007 requirements R-11, R-13a).
    /// @throws IllegalArgumentException if the price needs an OAS outside those that keep every node's rate in its
    ///         basis's domain, where they are narrower than the solver's bounds (the user's decision, #24).
    public static double oasFromPresentValue(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double presentValue, final RateLattice lattice,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario,
            final SolverConfig solverConfig) {

        CashflowCalculations.requireCashflowRemaining(cashflows, settleDate, scenario, "an OAS");
        final LatticeWalk walk = new LatticeWalk(cashflows, tradeDate, settleDate, lattice, options,
                optionConvention, scenario);
        // The solve keeps to the OAS at which every node's rate is in the basis's domain (the user's decision,
        // #24): on a deep negative-rate lattice the solver's lower bound may not be, and under simple
        // discounting, whose domain is bounded above, its upper bound may not be.
        final double lower = walk.allowedOAS(solverConfig.getMinValue());
        final double upper = walk.allowedOAS(solverConfig.getMaxValue());
        final UnivariateDifferentiableFunction pvFromOAS = new DerivativeStructureFunction() {
            @Override
            public double value(final double oas) {
                return walk.value(oas).presentValue();
            }

            @Override
            protected DerivativeStructure valueOfVariable(final DerivativeStructure oas) {
                return walk.value(oas).presentValue();
            }
        };
        try {
            return solveForOAS(presentValue, solverConfig, lower, upper, pvFromOAS);
        } catch (final SolverException e) {
            if (e.getReason() != SolverException.Reason.NO_BRACKET) {
                throw e;
            }
            // A bound moved into the domain refuses the price only on its own side: above the value at a raised
            // lower bound, or below the value at a lowered upper one. Otherwise the solver's own exception says
            // the price is out of the configured range. The value at a raised bound is finite when the rates
            // that raise it carry no cash flow (a caller's lattice that runs past the last one, say).
            if (lower > solverConfig.getMinValue() && walk.value(lower).presentValue() < presentValue) {
                throw new IllegalArgumentException("presentValue: " + presentValue + " needs an OAS below "
                        + lower + ", the lowest at which every node's rate is in the rate basis's domain", e);
            }
            if (upper < solverConfig.getMaxValue() && walk.value(upper).presentValue() > presentValue) {
                throw new IllegalArgumentException("presentValue: " + presentValue + " needs an OAS above "
                        + upper + ", the highest at which every node's rate is in the rate basis's domain", e);
            }
            throw e;
        }
    }

    // Calculations: Present Value

    /// Calculate the present value from the oas for a set of cashflows. Each cashflow will be discounted to the
    /// settlement date using the oas applied to a binomial a lattice built from the rate curve and volatility. Any
    /// embedded options will be considered based upon the provided option convention.
    ///
    /// @param cashflows         The cashflows to discount.
    /// @param tradeDate         The trade date.
    /// @param settleDate        The settlement date to value the bond on.
    /// @param oas               The option adjusted spread to apply thew the discount rates.
    /// @param zeroCurve         The rate curve used to build the lattice.
    /// @param volatilityPath    The volatilities used to build the lattice.
    /// @param options           The embedded options.
    /// @param optionConvention  The convention for considering the options.
    /// @param scenario          The market scenario to use.
    /// @return the present value of the cashflows.
    /// @throws IllegalArgumentException if the OAS puts a node's rate outside the rate basis's domain (F-007
    ///         requirements R-13a).
    /// @throws com.soliscode.quant.model.lattice.LatticeCalibrationException if a level of the lattice cannot be
    ///         calibrated to the curve.
    public static double presentValueFromOAS(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double oas, final ZeroRateCurve zeroCurve,
            final FactorPath<Double> volatilityPath, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario) {

        RateLattice lattice = lattice(cashflows, tradeDate, settleDate, options, optionConvention, scenario, zeroCurve,
                volatilityPath);
        return presentValueFromOAS(cashflows, tradeDate, settleDate, oas, lattice, options, optionConvention, scenario);
    }

    /// Calculate the present value from the oas for a set of cashflows. Each cashflow will be discounted to the
    /// settlement date using the oas applied to a binomial a lattice provided as an argument. Any
    /// embedded options will be considered based upon the provided option convention.
    ///
    /// @param cashflows         The cashflows to discount.
    /// @param tradeDate         The trade date.
    /// @param settleDate        The settlement date to value the bond on.
    /// @param oas               The option adjusted spread to apply thew the discount rates.
    /// @param lattice           The rate binomial rate lattice used to discount the cashflows.
    /// @param options           The embedded options.
    /// @param optionConvention  The convention for considering the options.
    /// @param scenario          The market scenario to use.
    /// @return the present value of the cashflows.
    /// @throws IllegalArgumentException if the lattice does not start on the settlement date, or ends before the
    ///         last cashflow or exercise date, or the OAS puts a node's rate outside the rate basis's domain
    ///         (F-007 requirements R-11, R-13a).
    public static double presentValueFromOAS(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double oas, final RateLattice lattice, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario) {

        final LatticeWalk walk = new LatticeWalk(cashflows, tradeDate, settleDate, lattice, options, optionConvention,
                scenario);
        return walk.value(oas).presentValue();
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Internal
    // ----------------------------------------------------------------------------------------------------------------

    /// The lattice the library builds for an OAS (F-007 design section 4, requirements R-10): rooted at the
    /// settlement date, with a level on each scheduled date of the cash flows the buyer receives
    /// ([CashflowSchedule#remaining]) and on each exercise date in the walk, calibrated to the curve.
    ///
    /// @param cashflows         The cashflows of the instrument.
    /// @param tradeDate         The trade date.
    /// @param settleDate        The settlement date, the lattice's root.
    /// @param options           The embedded options.
    /// @param optionConvention  The convention for considering the options.
    /// @param scenario          The market scenario to use.
    /// @param zeroCurve         The rate curve the lattice is calibrated to.
    /// @param volatilityPath    The volatilities of the lattice.
    /// @return the lattice.
    /// @throws com.soliscode.quant.model.lattice.LatticeCalibrationException if a level cannot be calibrated.
    public static RateLattice lattice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final Scenario scenario, final ZeroRateCurve zeroCurve, final FactorPath<Double> volatilityPath) {
        return new RateLattice(latticeDates(cashflows, tradeDate, settleDate, options, optionConvention, scenario),
                zeroCurve, volatilityPath);
    }

    /// The OAS walk of F-007 design section 5 over a lattice (F-001 design section 20.3), prepared once for the
    /// cashflows, their options and the lattice, and valued at any OAS.
    ///
    /// @param cashflows         The cashflows of the instrument.
    /// @param tradeDate         The trade date.
    /// @param settleDate        The settlement date, the lattice's root.
    /// @param lattice           The lattice the walk discounts on.
    /// @param options           The embedded options.
    /// @param optionConvention  The convention for considering the options.
    /// @param scenario          The market scenario to use.
    /// @return the walk.
    /// @throws IllegalArgumentException if the lattice does not start on the settlement date, or ends before the
    ///         last cashflow or exercise date (F-007 requirements R-11).
    public static LatticeWalk walk(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final RateLattice lattice, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario) {
        return new LatticeWalk(cashflows, tradeDate, settleDate, lattice, options, optionConvention, scenario);
    }

    /// The dates of [#lattice]: the settlement date, the scheduled dates of the remaining cashflows, and the dates of
    /// the evaluations in the walk, distinct and in order.
    ///
    /// @param cashflows         The cashflows of the instrument.
    /// @param tradeDate         The trade date.
    /// @param settleDate        The settlement date, the lattice's root.
    /// @param options           The embedded options.
    /// @param optionConvention  The convention for considering the options.
    /// @param scenario          The market scenario to use.
    /// @return the level dates.
    public static List<LocalDate> latticeDates(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final Scenario scenario) {
        final CashflowSchedule remaining = cashflows.remaining(settleDate, scenario);
        final TreeSet<LocalDate> dates = new TreeSet<>();
        dates.add(settleDate);
        for (final Cashflow cf : remaining) {
            dates.add(cf.getScheduledDate());
        }
        final Optional<LocalDate> lastPayment = remaining.maxDate();
        if (lastPayment.isPresent()) {
            for (final EmbeddedOptionEval eval : EmbeddedOption.remainingEvaluationsForModel(options, tradeDate,
                    optionConvention, List.copyOf(dates))) {
                if (eval.getDate().isAfter(settleDate) && !eval.getDate().isAfter(lastPayment.get())) {
                    dates.add(eval.getDate());
                }
            }
        }
        return List.copyOf(dates);
    }

    /// The value of a walk: the present value at settlement, the average life and the maximum life.
    ///
    /// @param <N>          the numeric type of the present value.
    /// @param presentValue the present value at settlement.
    /// @param averageLife  the average life, in years.
    /// @param maxLife      the maximum life, in years.
    private record WalkResult<N>(N presentValue, double averageLife, double maxLife) {
    }

    /// A remaining cashflow, placed in the step of the lattice that holds its scheduled date.
    ///
    /// @param scheduled the scheduled date.
    /// @param payment   the payment date.
    /// @param time      the time from the lattice's root to the scheduled date.
    /// @param amount    the cash amount, on the notional outstanding before it.
    /// @param redeemed  the notional it redeems, 0 for one that is not principal.
    /// @param lifeYears the years from settlement to the payment date, on the curve's day count.
    private record Flow(LocalDate scheduled, LocalDate payment, double time, double amount, double redeemed,
            double lifeYears) {
    }

    /// An evaluation in the walk, with what does not depend on the node.
    ///
    /// @param date           the exercise date.
    /// @param time           the time from the lattice's root to it.
    /// @param option         the option.
    /// @param strategy       the option's exercise strategy under the convention.
    /// @param notionalLeft   the notional outstanding on the date.
    /// @param interest       the interest the exercise pays beyond its price, a(u).
    /// @param share          the share of the notional left that the exercise redeems, q.
    /// @param payment        the exercise's payment, its cash amount plus q times a(u).
    /// @param lifeYears      the years from settlement to the date, on the curve's day count.
    private record Exercise(LocalDate date, double time, EmbeddedOption option, ExerciseStrategy strategy,
            double notionalLeft, double interest, double share, double payment, double lifeYears) {
    }

    /// The state of the walk at one node: its value, and the sums of its average life, `l` the principal times its
    /// years, `m` the principal, and `x` the latest year principal is paid. Mutable, and used by one walk only, node
    /// by node.
    private static final class NodeState<N> {

        private final Algebra<N> alg;
        private N v;
        private double l;
        private double m;
        private double x;

        NodeState(final Algebra<N> algArg, final N zero) {
            this.alg = algArg;
            this.v = zero;
        }

        /// Starts a node with nothing.
        void start(final N zero) {
            v = zero;
            l = 0.0;
            m = 0.0;
            x = 0.0;
        }

        /// Adds a branch's state at the next level, at its probability.
        void expect(final double p, final N nextValue, final double nextL, final double nextM, final double nextX) {
            v = alg.add(v, alg.multiply(nextValue, p));
            l += p * nextL;
            m += p * nextM;
            if (nextM > 0.0) {
                x = Math.max(x, nextX);
            }
        }

        /// Discounts the value by a factor.
        void discount(final N factor) {
            v = alg.multiply(v, factor);
        }

        /// Adds a flow, discounted at the node's rate from its scheduled time to a time and by its gap, and its
        /// principal to the life.
        void add(final Flow flow, final N gap, final N rate, final double time, final InterestRateBasis basis) {
            v = alg.add(v, alg.multiply(alg.multiply(gap, basis.discountFactor(rate, flow.time() - time)),
                    flow.amount()));
            l += flow.redeemed() * flow.lifeYears();
            m += flow.redeemed();
            x = flow.redeemed() > 0.0 ? Math.max(x, flow.lifeYears()) : x;
        }
    }

    /// The average and maximum life of a walk at an OAS (F-007 requirements R-18).
    ///
    /// @param averageLife the average life, in years on the curve's day count.
    /// @param maximumLife the maximum life, in years on the curve's day count.
    public record Lives(double averageLife, double maximumLife) {
    }

    /// The walk of F-007 design section 5 over a lattice, prepared once for a schedule, its options and a lattice,
    /// and valued at any OAS ([CashflowOASCalculations#walk]). It is immutable.
    public static final class LatticeWalk {

        private final RateLattice lattice;
        private final ZeroRateCurve curve;
        private final InterestRateBasis basis;
        private final Scenario scenario;
        private final double originalNotional;
        private final double[] times;
        private final List<List<Flow>> flows;
        private final List<List<Exercise>> exercises;

        private LatticeWalk(final CashflowSchedule cashflows, final LocalDate tradeDate, final LocalDate settleDate,
                final RateLattice latticeArg, final List<EmbeddedOption> options,
                final OptionConvention optionConvention, final Scenario scenarioArg) {
            this.lattice = latticeArg;
            this.curve = latticeArg.getRateCurve();
            this.basis = latticeArg.getRateBasis();
            this.scenario = scenarioArg;
            this.originalNotional = cashflows.getOriginalNotional();

            final List<LocalDate> dates = latticeArg.getLevelDates();
            final int levels = dates.size();
            this.times = new double[levels];
            for (int k = 0; k < levels; k++) {
                times[k] = latticeArg.getNode(k, 0).getTimeInYears();
            }

            // The buyer's cashflows (F-007 R-12), with the notional outstanding before each one.
            final CashflowSchedule remaining = cashflows.remaining(settleDate, scenarioArg);
            final int size = remaining.size();
            final int[] order = CashflowCalculations.scheduledOrder(remaining);
            final double[] notionalBefore = new double[size];
            double running = remaining.getOriginalNotional();
            for (final int i : order) {
                notionalBefore[i] = running;
                if (remaining.get(i).isPrincipal()) {
                    running -= remaining.get(i).getNotionalAmount(scenarioArg, running);
                }
            }
            final double notionalAfterAll = running;

            // The evaluations in the walk (F-007 R-15), in the walk's order.
            final Optional<LocalDate> lastPayment = remaining.maxDate();
            final List<EmbeddedOptionEval> evals = lastPayment.isEmpty() ? List.of()
                    : EmbeddedOption.remainingEvaluationsForModel(options, tradeDate, optionConvention, dates)
                        .stream()
                        .filter(e -> e.getDate().isAfter(settleDate) && !e.getDate().isAfter(lastPayment.get()))
                        .toList();

            checkReach(dates, settleDate, remaining, evals);

            this.flows = new ArrayList<>(levels);
            this.exercises = new ArrayList<>(levels);
            for (int k = 0; k < levels; k++) {
                flows.add(new ArrayList<>());
                exercises.add(new ArrayList<>());
            }
            addFlows(remaining, notionalBefore, dates, settleDate);
            for (final EmbeddedOptionEval eval : evals) {
                exercise(eval, remaining, order, notionalBefore, notionalAfterAll, optionConvention, dates,
                        settleDate);
            }
        }

        /// The checks of F-007 R-11: the lattice starts on the settlement date and reaches the last cash flow or
        /// exercise date.
        private static void checkReach(final List<LocalDate> dates, final LocalDate settleDate,
                final CashflowSchedule remaining, final List<EmbeddedOptionEval> evals) {
            final LocalDate root = dates.getFirst();
            LocalDate reach = settleDate;
            for (final Cashflow cf : remaining) {
                reach = cf.getScheduledDate().isAfter(reach) ? cf.getScheduledDate() : reach;
            }
            for (final EmbeddedOptionEval eval : evals) {
                reach = eval.getDate().isAfter(reach) ? eval.getDate() : reach;
            }
            if (!root.isEqual(settleDate) || dates.getLast().isBefore(reach)) {
                throw new IllegalArgumentException("lattice: starts on " + root + " and ends on " + dates.getLast()
                        + "; it must start on the settlement date " + settleDate
                        + " and reach the last cash flow or exercise date, " + reach);
            }
        }

        /// Puts each remaining cash flow in the step that holds its scheduled date, each step's from the latest
        /// scheduled date back.
        private void addFlows(final CashflowSchedule remaining, final double[] notionalBefore,
                final List<LocalDate> dates, final LocalDate settleDate) {
            final LocalDate root = dates.getFirst();
            final DayCount dayCount = lattice.getDayCount();
            final DayCount lifeDayCount = curve.getDayCount();
            for (int i = 0; i < remaining.size(); i++) {
                final Cashflow cf = remaining.get(i);
                final LocalDate scheduled = cf.getScheduledDate();
                final double redeemed = cf.isPrincipal() ? cf.getNotionalAmount(scenario, notionalBefore[i]) : 0.0;
                flows.get(step(dates, scheduled)).add(new Flow(scheduled, cf.getDate(),
                        dayCount.yearFraction(root, scheduled), cf.getCashAmount(scenario, notionalBefore[i]),
                        redeemed, lifeDayCount.yearFraction(settleDate, cf.getDate())));
            }
            // Within a step the flows are taken from the latest scheduled date back.
            for (final List<Flow> step : flows) {
                step.sort(Comparator.comparing(Flow::scheduled).reversed());
            }
        }

        /// Puts an evaluation in the step that holds its date, with what does not depend on the node.
        private void exercise(final EmbeddedOptionEval eval, final CashflowSchedule remaining, final int[] order,
                final double[] notionalBefore, final double notionalAfterAll,
                final OptionConvention optionConvention, final List<LocalDate> dates, final LocalDate settleDate) {
            final LocalDate date = eval.getDate();
            final EmbeddedOption option = eval.getOption();
            final ExerciseStrategy strategy = optionConvention.getStrategyForOption(option);
            final double notionalLeft = notionalAt(remaining, order, notionalBefore, date, notionalAfterAll);
            double interest = 0.0;
            double share = 0.0;
            double payment = 0.0;
            if (notionalLeft > 0.0) {
                interest = CashflowCalculations.interestAtRedemption(remaining, date, notionalLeft, scenario);
                final Cashflow onExercise = option.getCashflowOnExercise(date, strategy, originalNotional,
                        notionalLeft, scenario);
                final double redeemed = option.isFullRedemption() ? notionalLeft
                        : onExercise.isPrincipal()
                            ? Math.min(onExercise.getNotionalAmount(scenario, notionalLeft), notionalLeft)
                            : 0.0;
                share = redeemed / notionalLeft;
                payment = onExercise.getCashAmount(scenario, notionalLeft) + share * interest;
            }
            // The walk goes backward: the last evaluation of a step is taken first.
            exercises.get(step(dates, date)).addFirst(new Exercise(date,
                    lattice.getDayCount().yearFraction(dates.getFirst(), date), option, strategy, notionalLeft,
                    interest, share, payment, curve.getDayCount().yearFraction(settleDate, date)));
        }

        /// The step that holds a date: the last level on or before it.
        private static int step(final List<LocalDate> dates, final LocalDate date) {
            int k = dates.size() - 1;
            while (k > 0 && dates.get(k).isAfter(date)) {
                k--;
            }
            return k;
        }

        /// The notional outstanding on a date: before the principal scheduled on it, after that scheduled before.
        private static double notionalAt(final CashflowSchedule remaining, final int[] order,
                final double[] notionalBefore, final LocalDate date, final double notionalAfterAll) {
            for (final int i : order) {
                if (!remaining.get(i).getScheduledDate().isBefore(date)) {
                    return notionalBefore[i];
                }
            }
            return notionalAfterAll;
        }

        /// Returns the present value at settlement at an OAS.
        ///
        /// @param oas the OAS.
        /// @return the present value.
        /// @throws IllegalArgumentException if the OAS puts a node's rate outside the rate basis's domain (F-007
        ///         requirements R-13a).
        public double presentValue(final double oas) {
            return value(oas).presentValue();
        }

        /// Returns the present value at settlement at an OAS, with its derivatives in it to the OAS's order.
        ///
        /// @param oas the OAS, a variable of order 1 or 2.
        /// @return the present value.
        /// @throws IllegalArgumentException if the OAS puts a node's rate outside the rate basis's domain.
        public DerivativeStructure presentValue(final DerivativeStructure oas) {
            return value(oas).presentValue();
        }

        /// Returns the average and maximum life at an OAS (F-007 requirements R-18).
        ///
        /// @param oas the OAS.
        /// @return the lives.
        /// @throws IllegalArgumentException if the OAS puts a node's rate outside the rate basis's domain.
        public Lives lives(final double oas) {
            final WalkResult<Double> result = value(oas);
            return new Lives(result.averageLife(), result.maxLife());
        }

        /// The value of the walk at an OAS.
        private <N> WalkResult<N> value(final N oas) {
            final Algebra<N> alg = Algebras.of(oas);
            final N zero = alg.zero(oas);
            checkRates(alg.asDouble(oas));
            final int last = times.length - 1;

            // D(s → p) at the OAS for each flow, which does not depend on the node.
            final List<List<N>> gaps = new ArrayList<>(times.length);
            for (final List<Flow> step : flows) {
                final List<N> stepGaps = new ArrayList<>(step.size());
                for (final Flow flow : step) {
                    stepGaps.add(gap(alg, oas, flow));
                }
                gaps.add(stepGaps);
            }

            final NodeState<N> state = new NodeState<>(alg, zero);
            List<N> nextValues = List.of();
            double[] nextL = new double[0];
            double[] nextM = new double[0];
            double[] nextX = new double[0];
            for (int k = last; k >= 0; k--) {
                final List<N> values = new ArrayList<>(k + 1);
                final double[] lifeL = new double[k + 1];
                final double[] lifeM = new double[k + 1];
                final double[] lifeX = new double[k + 1];
                final List<Flow> stepFlows = flows.get(k);
                final List<N> stepGaps = gaps.get(k);
                for (int j = 0; j <= k; j++) {
                    final RateLatticeNode node = lattice.getNode(k, j);
                    state.start(zero);
                    if (k < last) {
                        for (int c = 0; c < 2; c++) {
                            state.expect(node.getBranchProbability(c), nextValues.get(j + c), nextL[j + c],
                                    nextM[j + c], nextX[j + c]);
                        }
                    }
                    walkNode(state, oas, zero, k, node, stepFlows, stepGaps);
                    values.add(state.v);
                    lifeL[j] = state.l;
                    lifeM[j] = state.m;
                    lifeX[j] = state.x;
                }
                nextValues = values;
                nextL = lifeL;
                nextM = lifeM;
                nextX = lifeX;
            }
            final double averageLife = nextM[0] > 0.0 ? nextL[0] / nextM[0] : 0.0;
            return new WalkResult<>(nextValues.getFirst(), averageLife, nextX[0]);
        }

        /// Walks a node's step back from the next level, its state holding the expected value there: each
        /// evaluation of the step from the last, after the flows scheduled on or after its date, then the flows
        /// before the first, back to the node's time.
        private <N> void walkNode(final NodeState<N> state, final N oas, final N zero, final int k,
                final RateLatticeNode node, final List<Flow> stepFlows, final List<N> stepGaps) {
            final int last = times.length - 1;
            final N rate = state.alg.add(oas, node.getForwardRate());
            double previous = k < last ? times[k + 1] : times[last];
            int flowIndex = 0;
            for (final Exercise exercise : exercises.get(k)) {
                state.discount(basis.discountFactor(rate, previous - exercise.time()));
                while (flowIndex < stepFlows.size()
                        && !stepFlows.get(flowIndex).scheduled().isBefore(exercise.date())) {
                    state.add(stepFlows.get(flowIndex), stepGaps.get(flowIndex), rate, exercise.time(), basis);
                    flowIndex++;
                }
                previous = exercise.time();
                exercise(state, zero, exercise);
            }
            state.discount(basis.discountFactor(rate, previous - times[k]));
            for (; flowIndex < stepFlows.size(); flowIndex++) {
                state.add(stepFlows.get(flowIndex), stepGaps.get(flowIndex), rate, times[k], basis);
            }
        }

        /// Exercises an evaluation at a node where the convention, or its certainty, says so.
        private <N> void exercise(final NodeState<N> state, final N zero, final Exercise exercise) {
            final double notionalLeft = exercise.notionalLeft();
            if (notionalLeft <= 0.0) {
                return;
            }
            final EmbeddedOption option = exercise.option();
            // A certain redemption is exercised on its date (F-006 design section 3.5).
            if (!option.isCertain() && !option.isExercised(state.alg.asDouble(state.v) - exercise.interest(),
                    exercise.strategy(), originalNotional, notionalLeft, scenario)) {
                return;
            }
            final double share = exercise.share();
            final double years = exercise.lifeYears();
            if (option.isFullRedemption() || share >= 1.0) {
                // A partial redemption of every unit left ends the stream as a full one does.
                state.v = state.alg.add(zero, exercise.payment());
                state.l = notionalLeft * years;
                state.m = notionalLeft;
                state.x = years;
            } else {
                state.v = state.alg.add(state.alg.multiply(state.v, 1.0 - share), exercise.payment());
                state.l = state.l * (1.0 - share) + share * notionalLeft * years;
                state.m = state.m * (1.0 - share) + share * notionalLeft;
                state.x = share > 0.0 ? Math.max(state.x, years) : state.x;
            }
        }

        /// The checks of F-007 R-13a: every node's rate plus the OAS is in the basis's domain over its step, and each
        /// flow's discount factor from its scheduled date to its payment date at the OAS is finite and positive.
        private void checkRates(final double oas) {
            final String problem = rateProblem(oas);
            if (problem != null) {
                throw new IllegalArgumentException("oas: " + oas + " gives a discount factor that is not finite and "
                        + "positive " + problem);
            }
        }

        /// Where an OAS puts a rate outside the basis's domain, or `null` if it puts none there.
        private @Nullable String rateProblem(final double oas) {
            if (!Double.isFinite(oas)) {
                return "anywhere";
            }
            for (int k = 0; k < times.length - 1; k++) {
                final double step = times[k + 1] - times[k];
                for (int j = 0; j <= k; j++) {
                    final double rate = lattice.getNode(k, j).getForwardRate();
                    if (!basis.allowsRate(rate + oas, step)) {
                        return "at the node of " + lattice.getLevelDates().get(k) + " with rate " + rate;
                    }
                }
            }
            for (final List<Flow> step : flows) {
                for (final Flow flow : step) {
                    final double gap = gap(Algebras.of(oas), oas, flow);
                    if (!(gap > 0.0) || Double.isInfinite(gap)) {
                        return "from " + flow.scheduled() + " to " + flow.payment();
                    }
                }
            }
            return null;
        }

        /// The OAS nearest a bound, between it and 0, at which every node's rate is in the basis's domain: the bound
        /// if it is, else found by bisection between the bound and 0, where the calibrated rates are. The OAS the
        /// domain allows are an interval holding 0, since each library domain is an interval of rates (F-007 design
        /// section 3).
        ///
        /// @param bound a bound of the OAS.
        /// @return the OAS nearest it that the domain allows.
        public double allowedOAS(final double bound) {
            if (rateProblem(bound) == null || bound == 0.0 || rateProblem(0.0) != null) {
                return bound;
            }
            double refused = bound;
            double allowed = 0.0;
            for (int i = 0; i < ALLOWED_OAS_BISECTIONS; i++) {
                final double mid = 0.5 * refused + 0.5 * allowed;
                if (mid == refused || mid == allowed) {
                    // The two are adjacent doubles: allowed is the nearest the domain allows.
                    break;
                }
                if (rateProblem(mid) == null) {
                    allowed = mid;
                } else {
                    refused = mid;
                }
            }
            return allowed;
        }

        /// D(s → p): the curve's discount factor from a flow's scheduled date to its payment date, with the OAS added
        /// to its zero rates, as [ZeroRateCurve#discountFactor(LocalDate, LocalDate, double)] gives it; 1 when the
        /// two dates are the same.
        private <N> N gap(final Algebra<N> alg, final N oas, final Flow flow) {
            final N one = alg.add(alg.zero(oas), 1.0);
            if (flow.payment().isEqual(flow.scheduled())) {
                return one;
            }
            final LocalDate base = curve.getBaseDate();
            final InterestRateBasis curveBasis = curve.getBasis();
            final N toPayment = curveBasis.discountFactor(alg.add(oas, curve.getAtDate(flow.payment())), base,
                    flow.payment());
            if (flow.scheduled().isEqual(base)) {
                return toPayment;
            }
            return alg.multiply(toPayment, curveBasis.compoundFactor(alg.add(oas, curve.getAtDate(flow.scheduled())),
                    base, flow.scheduled()));
        }
    }

   private static double solveForOAS(final double presentValue, final SolverConfig solverConfig,
            final double lower, final double upper, final UnivariateDifferentiableFunction pvFromOasFunction) {

        return RootSolvers.solve("OAS", DifferentiableFunction.lessTarget(pvFromOasFunction, presentValue),
                solverConfig, SolverMethod.BRENT, lower, upper, Math.min(Math.max(INITIAL_OAS_GUESS, lower), upper));
    }
}
