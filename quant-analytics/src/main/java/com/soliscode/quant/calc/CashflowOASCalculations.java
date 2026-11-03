package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.apache.commons.math3.analysis.differentiation.UnivariateDifferentiableFunction;
import org.apache.commons.math3.exception.DimensionMismatchException;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowCursor;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.collection.Compare;
import com.soliscode.quant.collection.list.ListOps;
import com.soliscode.quant.collection.list.MappedListCursor;
import com.soliscode.quant.collection.series.ArraySeries;
import com.soliscode.quant.collection.view.Views;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.math.ZeroAtValueFunction;
import com.soliscode.quant.math.algebra.Algebra;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.math.solver.NewtonRaphsonWithBisectionSolver;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.LatticeVisitor;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.model.lattice.RateLatticeNode;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedOptionEval;
import com.soliscode.quant.option.ExerciseStrategy;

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
    /// @complexity _polynomial time_ based on the number of cashflow dates.
    @Contract(pure=true)
    public static double priceFromOAS(final @NotNull CashflowSchedule cashflows,
                                      final @NotNull LocalDate tradeDate,
                                      final @NotNull LocalDate settleDate,
                                      final double oas,
                                      final @NotNull ZeroRateCurve zeroCurve,
                                      final @NotNull FactorPath<Double> volatilityPath,
                                      final @NotNull List<EmbeddedOption> options,
                                      final @NotNull OptionConvention optionConvention,
                                      final @NotNull Scenario scenario,
                                      final @NotNull PriceConvention priceConvention) {

        RateLattice lattice = new RateLattice(cashflows.getCashflowDates(), zeroCurve, volatilityPath);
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
    /// @complexity _polynomial time_ based on the number of lattice levels
    @Contract(pure=true)
    public static double priceFromOAS(final @NotNull  CashflowSchedule cashflows, final @NotNull  LocalDate tradeDate,
                                      final @NotNull LocalDate settleDate, final double oas,
                                      final @NotNull RateLattice lattice, final @NotNull  List<EmbeddedOption> options,
                                      final @NotNull OptionConvention optionConvention,
                                      final @NotNull Scenario scenario,
            final PriceConvention priceConvention) {

        List<EmbeddedOptionEval> optionEvals = EmbeddedOption.remainingEvalautionsForModel(options, tradeDate,
                optionConvention, lattice.getLevelDates());

        ArraySeries<LocalDate, Double> notionalPath = CashflowCalculations.remainingNotionalPath(cashflows, settleDate,
                scenario);
        PVRateLatticeVisitor<Double> visitor = new PVRateLatticeVisitor<>(tradeDate, cashflows,
                optionEvals, optionConvention, lattice, oas, scenario, notionalPath);
        lattice.accept(visitor);

        double presentValue = visitor.getPresentValue();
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
    /// @complexity _polynomial time_ based on the number of cashflow dates
    @Contract(pure=true)
    public static OASAnalysis priceAnalysisFromOAS(final @NotNull CashflowSchedule cashflows,
                                                   final @NotNull LocalDate tradeDate,
                                                   final @NotNull LocalDate settleDate,
                                                   final double oas,
                                                   final @NotNull ZeroRateCurve zeroCurve,
                                                   final @NotNull FactorPath<Double> volatilityPath,
                                                   final @NotNull List<EmbeddedOption> options,
                                                   final @NotNull OptionConvention optionConvention,
                                                   final @NotNull Scenario scenario,
                                                   final @NotNull PriceConvention priceConvention) {

        RateLattice lattice = new RateLattice(cashflows.getCashflowDates(), zeroCurve, volatilityPath);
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
    /// @complexity _polynomial time_ based on the number of lattice levels
    @Contract(pure=true)
    public static OASAnalysis priceAnalysisFromOAS(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double oas, final RateLattice lattice,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario,
            final PriceConvention priceConvention) {

        List<EmbeddedOptionEval> optionEvals = EmbeddedOption.remainingEvalautionsForModel(options, tradeDate,
                optionConvention, lattice.getLevelDates());
        ArraySeries<LocalDate, Double> notionalPath = CashflowCalculations.remainingNotionalPath(cashflows, settleDate,
                scenario);
        DerivativeStructure oasD = new DerivativeStructure(1, 2, 0, oas);
        PVRateLatticeVisitor<DerivativeStructure> visitor = new PVRateLatticeVisitor<>(tradeDate, cashflows,
                optionEvals, optionConvention, lattice, oasD, scenario, notionalPath);
        lattice.accept(visitor);

        DerivativeStructure pvD = visitor.getPresentValue();
        double accrued = CashflowCalculations.accruedInterest(cashflows, settleDate, scenario);
        double price = priceConvention.priceFromPresentValue(pvD.getValue(), accrued);
        double avgLife = visitor.getAverageLife();
        double maxLife = visitor.getMaxLife();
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
    /// @complexity _polynomial time_ based on the number of cashflow dates. This method uses a numerical optimization
    ///             method that will require multiple iterations to converge.
    @Contract(pure=true)
    public static double oasFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final ZeroRateCurve zeroCurve,
            final FactorPath<Double> volatilityPath, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario,
            final PriceConvention priceConvention, final SolverConfig solverConfig) {
        RateLattice lattice = new RateLattice(cashflows.getCashflowDates(), zeroCurve, volatilityPath);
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
    /// @complexity _polynomial time_ based on the number of lattice levels. This method uses a numerical optimization
    ///             method that will require multiple iterations to converge.
    @Contract(pure=true)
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
    @Contract(pure=true)
    public static OASAnalysis oasAnalysisFromPrice(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double price, final ZeroRateCurve zeroCurve,
            final FactorPath<Double> volatilityPath, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario,
            final PriceConvention priceConvention, final SolverConfig solverConfig) {
        RateLattice lattice = new RateLattice(cashflows.getCashflowDates(), zeroCurve, volatilityPath);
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
    @Contract(pure=true)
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
    @Contract(pure=true)
    public static double oasFromPresentValue(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double presentValue, final ZeroRateCurve zeroCurve,
            final FactorPath<Double> volatilityPath, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario, final SolverConfig solverConfig) {
        RateLattice lattice = new RateLattice(cashflows.getCashflowDates(), zeroCurve, volatilityPath);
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
    @Contract(pure=true)
    public static double oasFromPresentValue(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double presentValue, final RateLattice lattice,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario,
            final SolverConfig solverConfig) {

        Optional<PrincipalPayment> redemption = cashflows.finalRedemption();
        if (redemption.isEmpty() || !settleDate.isBefore(redemption.get().getDate())) {
            return 0.0;
        } else {
            List<EmbeddedOptionEval> optionEvals = EmbeddedOption.remainingEvalautionsForModel(options, tradeDate,
                optionConvention, lattice.getLevelDates());
            ArraySeries<LocalDate, Double> notionalPath = CashflowCalculations.remainingNotionalPath(cashflows,
                    settleDate,
                    scenario);
            return solveForOAS(presentValue, solverConfig, new UnivariateDifferentiableFunction() {
                @Override
                public double value(final double oas) {
                    return presentValueFromOAS(cashflows, tradeDate, settleDate, oas, lattice, optionEvals,
                        optionConvention, notionalPath, scenario);
                }

                @Override
                public DerivativeStructure value(final DerivativeStructure oas) throws DimensionMismatchException {
                    return presentValueFromOAS(cashflows, tradeDate, settleDate, oas, lattice, optionEvals,
                        optionConvention, notionalPath, scenario);
                }
            });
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
    @Contract(pure=true)
    public static double presentValueFromOAS(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double oas, final ZeroRateCurve zeroCurve,
            final FactorPath<Double> volatilityPath, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario) {

        RateLattice lattice = new RateLattice(cashflows.getCashflowDates(), zeroCurve, volatilityPath);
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
    @Contract(pure=true)
    public static double presentValueFromOAS(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final double oas, final RateLattice lattice, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario) {

        List<EmbeddedOptionEval> optionEvals = EmbeddedOption.remainingEvalautionsForModel(options, tradeDate,
                optionConvention, lattice.getLevelDates());
        ArraySeries<LocalDate, Double> notionalPath = CashflowCalculations.remainingNotionalPath(cashflows, settleDate,
                scenario);
        PVRateLatticeVisitor<Double> visitor = new PVRateLatticeVisitor<>(tradeDate, cashflows,
                optionEvals, optionConvention, lattice, oas, scenario, notionalPath);
        lattice.accept(visitor);

        return visitor.getPresentValue();
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Internal
    // ----------------------------------------------------------------------------------------------------------------

    @Contract(pure=true)
    private static Double presentValueFromOAS(final CashflowSchedule cashflows, final LocalDate tradeDate,
                                              final LocalDate settleDate, final Double oas, final RateLattice lattice,
                                              final List<EmbeddedOptionEval> optionEvals,
                                                      final OptionConvention optionConvention,
                                              final ArraySeries<LocalDate, Double> notionalPath,
                                                      final Scenario scenario) {

        PVRateLatticeVisitor<Double> visitor = new PVRateLatticeVisitor<>(tradeDate, cashflows,
                optionEvals, optionConvention, lattice, oas, scenario, notionalPath);
        lattice.accept(visitor);
        return visitor.getPresentValue();
    }

    @Contract(pure=true)
    private static DerivativeStructure presentValueFromOAS(final CashflowSchedule cashflows, final LocalDate tradeDate,
                                                           final LocalDate settleDate, final DerivativeStructure oas,
                                                                   final RateLattice lattice,
                                                           final List<EmbeddedOptionEval> optionEvals,
                                                                   final OptionConvention optionConvention,
                                                           final ArraySeries<LocalDate, Double> notionalPath,
                                                                   final Scenario scenario) {

        PVRateLatticeVisitor<DerivativeStructure> visitor = new PVRateLatticeVisitor<>(tradeDate, cashflows,
                optionEvals, optionConvention, lattice, oas, scenario, notionalPath);
        lattice.accept(visitor);
        return visitor.getPresentValue();
    }

    private static final class NodeValues<N> {
        private final N pv;
        private final double avgLife;
        private final double maxLife;
        private final Boolean visited;

        NodeValues(final N zero) {
            this.pv =  zero;
            this.avgLife = 0.0;
            this.maxLife = 0.0;
            this.visited = false;
        }

        NodeValues(final N pvArg, final double avgLifeArg, final double maxLifeArg, final Boolean visitedArg) {
            this.pv = pvArg;
            this.avgLife = avgLifeArg;
            this.maxLife = maxLifeArg;
            this.visited = visitedArg;
        }

        public N getPv() {
            return pv;
        }

        public double getMaxLife() {
            return maxLife;
        }

        public double getAvgLife() {
            return avgLife;
        }

        public Boolean isVisited() {
            return visited;
        }
    }

    private static final class PVRateLatticeVisitor<N> implements LatticeVisitor<Double, RateLatticeNode> {

        private static final double NOTIONAL_TOLERANCE = 0.000001;

        private final Algebra<N> alg;
        private final CashflowSchedule cashflows;
        private final MappedListCursor<EmbeddedOptionEval, LocalDate> optionEvalCursor;
        private final OptionConvention optionConvention;
        private final RateLattice lattice;
        private final N oas;
        private final Scenario scenario;
        private final ArraySeries<LocalDate, Double> remainingNotional;
        private final List<NodeValues<N>> nodeValues;
        private final LocalDate lastCashflowDate;
        private final CashflowCursor cashflowCursor;

        PVRateLatticeVisitor(final LocalDate tradeDate, final CashflowSchedule cashflowsArg,
                final List<EmbeddedOptionEval> optionEvals, final OptionConvention optionConventionArg,
                final RateLattice latticeArg, final N oasArg, final Scenario scenarioArg,
                final ArraySeries<LocalDate, Double> remainingNotionalArg) {
            this.alg = Algebras.of(oasArg);
            this.cashflows = cashflowsArg;
            this.optionEvalCursor = MappedListCursor.fromEnd(optionEvals, EmbeddedOptionEval::getDate,
                    Compare.naturalDateOrder());
            this.optionConvention = optionConventionArg;
            this.lattice = latticeArg;
            this.oas = oasArg;
            this.scenario = scenarioArg;
            this.remainingNotional = remainingNotionalArg;
            this.nodeValues = ListOps.generate(latticeArg.getNumberOfNodes(), () -> new NodeValues<>(alg.zero(oasArg)));
            this.lastCashflowDate = cashflowsArg.maxDate().get();
            this.cashflowCursor = CashflowCursor.fromEnd(cashflowsArg);
        }

        @Override
        public boolean shouldVisit(final RateLatticeNode node) {
            return !lastCashflowDate.isBefore(node.getDate()) && !nodeValues.get(node.getId()).isVisited();
        }

        @Override
        public void visit(final RateLatticeNode node) {
            N pv = alg.zero(oas);
            LocalDate pvDate = node.getChildDate();

            final boolean hasChildren = !node.hasChildren()
                    || alg.asDouble(getTotalPresentValue(node.getChildren())) > 0.0;

            double maxLife = node.getTimeInYears();
            double avgLife = (!hasChildren) ? node.getTimeInYears() : 0.0;

            N rate = alg.add(oas, node.getForwardRate());
            //N df = lattice.getRateBasis().discountFactor(rate, node.getForwardTimeInYears());

            if (hasChildren) {
                for (final RateLatticeNode child : node.getChildren()) {
                    NodeValues<N> childValues = nodeValues.get(child.getId());
                    pv = alg.add(pv, alg.divide(childValues.getPv(), node.getChildren().size()));
                    maxLife = Math.max(maxLife, childValues.getMaxLife());
                    avgLife += childValues.getAvgLife() / node.getChildren().size();
                }
            }

            List<EmbeddedOptionEval> evalsForLevel = optionEvalCursor.subList(node.getDate(), node.getChildDate());
            for (final EmbeddedOptionEval optionEval : Views.reverseList(evalsForLevel)) {
                final EmbeddedOption option = optionEval.getOption();
                final LocalDate exerciseDate = optionEval.getDate();
                final double originalNotional = cashflows.getOriginalNotional();
                final double currentNotional = remainingNotional.get(exerciseDate);

                // Discount the aggregated pv from the previous pv date to the exercise date.
                pv = alg.multiply(pv, lattice.getRateBasis().discountFactor(rate, exerciseDate, pvDate));

                // Aggregate the discounted cashflows from the last previous pv to this exercise date.
                final List<Cashflow> optCashflows = cashflowCursor.subList(exerciseDate, pvDate);
                N cfPv = aggregateCashflows(optCashflows, rate, exerciseDate);
                pv = alg.add(pv, cfPv);

                // Check if the option is exercised and if it is, aggregate the optional cashflow.
                final ExerciseStrategy strategy = optionConvention.getStrategyForOption(option);
                if (option.isExercised(alg.asDouble(pv), strategy, originalNotional, currentNotional, scenario)) {
                    final Cashflow optCashflow = option.getCashflowOnExercise(exerciseDate, strategy,
                            originalNotional, currentNotional, scenario);
                    final double cfAmount = optCashflow.getCashAmount(scenario, currentNotional);
                    if (optCashflow.isPrincipal()) {
                        // Adjust the present value of future cashflows based upon the proportion of the notional
                        // amount being redeemed by the exercise of the option before adding the cashflow from the
                        // option.
                        final double notionalFactor = (currentNotional - cfAmount) / currentNotional;
                        pv = alg.multiply(pv, notionalFactor);
                        if (notionalFactor - 1.0 < NOTIONAL_TOLERANCE) {
                            maxLife = node.getTimeInYears();
                            avgLife = node.getTimeInYears();
                        }
                    }
                    pv = alg.add(pv, cfAmount);
                }

                // The previous pvDate is now this exercise date.
                pvDate = exerciseDate;
            }

            // Aggregate remaining cashflows.
            final List<Cashflow> remainingCashflows = cashflowCursor.subList(node.getDate(), pvDate);
            N cfPv = aggregateCashflows(remainingCashflows, rate, node.getDate());
            pv = alg.add(pv, cfPv);

            nodeValues.set(node.getId(), new NodeValues<>(pv, avgLife, maxLife, true));
        }

        private N aggregateCashflows(final List<Cashflow> cfSubList, final N rate, final LocalDate pvDate) {
            N pv = alg.zero(rate);
            for (final Cashflow cf: cfSubList) {
                    final LocalDate cfDate = cf.getDate();
                    final double cfNotional = remainingNotional.get(cfDate);
                    final double cfAmount = cf.getCashAmount(scenario, cfNotional);
                    final N cashflowDf = lattice.getRateBasis().discountFactor(rate, pvDate, cfDate);
                    pv = alg.add(pv, alg.multiply(cfAmount, cashflowDf));
            }
            return pv;
        }

        private N getTotalPresentValue(final List<RateLatticeNode> nodes) {
            return nodes.stream().map(node -> nodeValues.get(node.getId()).getPv()).collect(alg.sum(alg.zero(oas)));
        }

        public N getPresentValue() {
            return nodeValues.get(lattice.getRoot().getId()).getPv();
        }

        public double getAverageLife() {
            return nodeValues.get(lattice.getRoot().getId()).getAvgLife();
        }

        public double getMaxLife() {
            return nodeValues.get(lattice.getRoot().getId()).getMaxLife();
        }
   }

    @Contract(pure=true)
   private static double solveForOAS(final double presentValue, final SolverConfig solverConfig,
            final UnivariateDifferentiableFunction pvFromOasFunction) {

        NewtonRaphsonWithBisectionSolver solver = new NewtonRaphsonWithBisectionSolver(solverConfig.getAccuracy());
        UnivariateDifferentiableFunction rootFunction = new ZeroAtValueFunction(presentValue, pvFromOasFunction);
       return solver.solve(solverConfig.getMaxEvals(), rootFunction, solverConfig.getMinValue(),
                solverConfig.getMaxValue(), INITIAL_OAS_GUESS);
    }
}
