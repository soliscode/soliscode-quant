package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;
import java.util.function.BiFunction;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.apache.commons.math3.analysis.differentiation.UnivariateDifferentiableFunction;
import org.apache.commons.math3.exception.DimensionMismatchException;

import com.soliscode.quant.calc.CashflowPresentValueCalculations.PVAnalysis;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedOption;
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
 * For a detailed discussion of how embedded options are handled and how to use {@link OptionConvention} to customize
 * these calculations, see the documentation for {@link CashflowPresentValueCalculations}.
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
     * Calculate the price from the yield for a discount bond.
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param yield            The yield to use as the discount rate.
     * @param yieldBasis       The basis (convention) for the provided yield.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @return The price for the bond based upon the yield.
     */
    public static double priceFromYield(final LocalDate maturityDate, final double notional, final double yield,
            final InterestRateBasis yieldBasis, final LocalDate settleDate, final List<EmbeddedOption> options,
            final OptionConvention optionConvention) {
        return presentValueFromYieldToOptionExercise(maturityDate, notional, yield, yieldBasis, settleDate, options,
                optionConvention).getPresentValue();
    }

    /**
     * Analyze the price from the yield for discount bond and calculate the present value and other associated values.
     * For a list of the associated values, see {@link YieldAnalysis}. Any embedded options
     * will be considered based upon the provided option convention.
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param yield            The yield to use as the discount rate.
     * @param yieldBasis       The basis (convention) for the provided yield.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @return An analysis object containing the price and associated values.
     */
    public static YieldAnalysis priceFromYieldAnalysis(final LocalDate maturityDate, final Double notional,
            final double yield, final InterestRateBasis yieldBasis, final LocalDate settleDate,
            final List<EmbeddedOption> options, final OptionConvention optionConvention) {

        DerivativeStructure yieldD = new DerivativeStructure(1, 2, 0, yield);
        PVAnalysis<DerivativeStructure> pva = presentValueFromYieldToOptionExercise(maturityDate, notional, yieldD,
                yieldBasis, settleDate, options, optionConvention);

        DerivativeStructure pvD = pva.getPresentValue();
        double presentValue = pvD.getValue();
        double accrued = 0.0;
        double price = presentValue;

        return new YieldAnalysis(pvD, price, yield, settleDate, pva.getRedemptionDate(), accrued);
    }

    /**
     * Calculate the yield from the price for a discount bond. Any embedded options will be considered based upon the
     * provided option convention.
     * <p>
     * For most sets of cashflows, there is no closed-form solution to calculate the yield, so a numerical solver will
     * be used. This will make this calculation typically take 4-6 times longer than the calculation of price from the
     * yield.
     * </p>
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param price            The price to use to calculate the yield.
     * @param yieldBasis       The basis (convention) for the provided yield.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @param solverConfig     The configuration for the solver used to calculate the yield.
     * @return The price for the bond based upon the yield.
     */
    public static double yieldFromPrice(final LocalDate maturityDate, final double notional, final double price,
            final InterestRateBasis yieldBasis, final LocalDate settleDate, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final SolverConfig solverConfig) {
        return yieldFromPresentValue(maturityDate, notional, price, yieldBasis, settleDate, options, optionConvention,
                solverConfig);
    }

    /**
     * Analyze the yield from the price for a discount bond and calculate the yield and other associated values. For a
     * list of the associated values, see {@link YieldAnalysis}. Each cashflow will be
     * discounted to the settlement date using the yield rate and basis. Any embedded options will be considered based
     * upon the provided option convention.
     * <p>
     * For most sets of cashflows, there is no closed-form solution to calculate the yield, so a numerical solver will
     * be used. This will make this calculation typically take 4-6 times longer than the calculation of price from the
     * yield.
     * </p>
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param price            The price to use to calculate the yield.
     * @param yieldBasis       The basis (convention) for the provided yield.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @param solverConfig     The configuration for the solver used to calculate the yield.
     * @return An analysis object containing the yield and associated values.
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
     * Calculate the present value from the yield for a discount bond. Any embedded options will be considered based
     * upon the provided option convention.
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param yield            The yield to use as the discount rate.
     * @param yieldBasis       The basis (convention) for the provided yield.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @return The present value for the bond based upon the yield.
     */
    public static double presentValueFromYield(final LocalDate maturityDate, final double notional, final double yield,
            final InterestRateBasis yieldBasis, final LocalDate settleDate, final List<EmbeddedOption> options,
            final OptionConvention optionConvention) {
        return presentValueFromYieldToOptionExercise(maturityDate, notional, yield, yieldBasis, settleDate, options,
                optionConvention).getPresentValue();
    }

    /**
     * Calculate the present value and it's derivatives from the yield for a discount bond. Any embedded options will
     * be considered based upon the provided option convention. The number of derivatives calculated will depend on how
     * the {@link org.apache.commons.math3.analysis.differentiation.DerivativeStructure} that is provided is
     * constructed. To calculated two derivatives of the present value, the yield should be constructed with order 2:
     * {@snippet :
     *     DerivativeStructure yield = new DerivativeStructure(1, 2, 0, 0.034);
     *     DerivativeStructure presentValue = presentValueFromYield(maturityDate, notional,
     *         yield, yieldBasis, settleDate, options, optionConvention);
     * }
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param yield            The yield to use as the discount rate.
     * @param yieldBasis       The basis (convention) for the provided yield.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @return The present value and it's derivatives for the bond based upon the yield.
     */
    private static DerivativeStructure presentValueFromYield(final LocalDate maturityDate, final double notional,
            final DerivativeStructure yield, final InterestRateBasis yieldBasis, final LocalDate settleDate,
            final List<EmbeddedOption> options, final OptionConvention optionConvention) {
        return presentValueFromYieldToOptionExercise(maturityDate, notional, yield, yieldBasis, settleDate, options,
                optionConvention).getPresentValue();
    }

    /**
     * Calculate the present value and it's derivatives from the yield for a discount bond. Any embedded options will
     * be considered based upon the provided option convention. The number of derivatives calculated will depend on how
     * the {@link org.apache.commons.math3.analysis.differentiation.DerivativeStructure} that is provided is
     * constructed. To calculated two derivatives of the present value, the yield should be constructed with order 2:
     * ```java
     *     DerivativeStructure yield = new DerivativeStructure(1, 2, 0, 0.034);
     *     DerivativeStructure presentValue = presentValueFromYield(maturityDate, notional,
     *         yield, yieldBasis, settleDate, options, optionConvention);
     * ```
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param yield            The yield to use as the discount rate.
     * @param yieldBasis       The basis (convention) for the provided yield.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @return The present value and it's derivatives for the bond based upon the yield.
     */
    public static YieldAnalysis presentValueFromYieldAnalysis(final LocalDate maturityDate, final double notional,
            final double yield, final InterestRateBasis yieldBasis, final LocalDate settleDate,
            final List<EmbeddedOption> options, final OptionConvention optionConvention) {

                DerivativeStructure yieldD = new DerivativeStructure(1, 2, 0, yield);
                PVAnalysis<DerivativeStructure> pva = presentValueFromYieldToOptionExercise(maturityDate, notional,
                        yieldD, yieldBasis, settleDate, options, optionConvention);

                DerivativeStructure pvD = pva.getPresentValue();
                double presentValue = pvD.getValue();
                double accrued = 0.0;
                double price = presentValue;

                return new YieldAnalysis(pvD, price, yield, settleDate, pva.getRedemptionDate(), accrued);
    }

    /**
     * Calculate the yield from the present value for a set of cashflows. Each cashflow will be discounted to the
     * settlement date using the yield rate and basis. Any embedded options will be considered based upon the provided
     * option convention.
     *
     * @param maturityDate     The maturity date.
     * @param notional         The notional amount of the bond.
     * @param presentValue     The presentValue of the bond at the settlement date.
     * @param yieldBasis       The basis (convention) for the provided yield.
     * @param settleDate       The settlement date to discount the cashflows to.
     * @param options          The embedded options.
     * @param optionConvention The convention for considering the options.
     * @param solverConfig     The configuration for the solver used to calculate the yield.
     * @return The yield for the cashflows based upon the present value.
     */

    public static double yieldFromPresentValue(final LocalDate maturityDate, final double notional,
            final double presentValue, final InterestRateBasis yieldBasis, final LocalDate settleDate,
            final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final SolverConfig solverConfig) {

        if (settleDate.isAfter(maturityDate)) {
            return 0.0;
        }

        List<EmbeddedOption> includedOptions = optionConvention.includedOptions(options);
        if (includedOptions.isEmpty()) {
            return yieldBasis.impliedRate(notional / presentValue, settleDate, maturityDate);
        }

        return CashflowYieldCalculations.solveForYield(presentValue, solverConfig,
            new UnivariateDifferentiableFunction() {
            @Override
            public double value(final double yield) {
                return presentValueFromYield(maturityDate, notional, yield, yieldBasis, settleDate, options,
                        optionConvention);
            }

            @Override
            public DerivativeStructure value(final DerivativeStructure yield) throws DimensionMismatchException {
                return presentValueFromYield(maturityDate, notional, yield, yieldBasis, settleDate, options,
                        optionConvention);
            }
        });
    }

    // Internal Present Value Calculations

    private static PVAnalysis<Double> presentValueFromYieldToOptionExercise(final LocalDate maturityDate,
            final Double notional, final double yield, final InterestRateBasis yieldBasis, final LocalDate settleDate,
            final List<EmbeddedOption> options, final OptionConvention optionConvention) {

        return presentValueToOptionExercise(maturityDate, notional, settleDate, options, optionConvention,
                (currentDate, futureDate) -> yieldBasis.discountFactor(yield, currentDate, futureDate));
    }

    private static PVAnalysis<DerivativeStructure> presentValueFromYieldToOptionExercise(final LocalDate maturityDate,
            final double notional, final DerivativeStructure yield, final InterestRateBasis yieldBasis,
            final LocalDate settleDate, final List<EmbeddedOption> options, final OptionConvention optionConvention) {

        return presentValueToOptionExercise(maturityDate, notional, settleDate, options, optionConvention,
                yield.createConstant(0.0), (currentDate, futureDate) -> yieldBasis.discountFactor(yield, currentDate,
                        futureDate));
    }

    // TODO: These methods need to use option evals, and should be unified using an algebra.

    private static PVAnalysis<Double> presentValueToOptionExercise(final LocalDate maturityDate, final double notional,
            final LocalDate settleDate, final List<EmbeddedOption> options, final OptionConvention optionConvention,
            final BiFunction<LocalDate, LocalDate, Double> discountFactor) {

        if (settleDate.isAfter(maturityDate)) {
            return new PVAnalysis<>(0.0, settleDate, 0.0);
        }

        // Locate all the remaining options that the strategy considers and that have not been defeased
        List<EmbeddedOption> includedOptions = optionConvention.includedOptions(options);
        if (includedOptions.isEmpty()) {
            double pv = discountFactor.apply(settleDate, maturityDate) * notional;
            return new PVAnalysis<>(pv, maturityDate, 0.0); // compute years to maturity
        }

        LocalDate redemptionDate = maturityDate;

        double pv = notional;
        LocalDate pvDate = maturityDate;
        for (int optIdx = includedOptions.size() - 1; optIdx >= 0; optIdx--) {
            EmbeddedOption opt = includedOptions.get(optIdx);
            pv = discountFactor.apply(opt.getInitialExerciseDate(), pvDate) * pv;
            pvDate = opt.getInitialExerciseDate();

            ExerciseStrategy optionStrategy = optionConvention.getStrategyForOption(opt);
            if (opt.isExercised(pv, optionStrategy, notional, notional, Scenario.empty())) {
                Cashflow optCashflow = opt.getCashflowOnExercise(pvDate, optionStrategy, notional, notional,
                        Scenario.empty());
                if (optCashflow.isPrincipal()) {
                    // Adjust the present value of future cashflows based upon the proportion of the notional
                    // amount being redeemed by the exercise of the option before adding the
                    // cashflow from the option
                    double notionalFactor = (notional - optCashflow.getCashAmount(NO_SCENARIO, notional)) / notional;
                    pv = pv * notionalFactor + optCashflow.getCashAmount(NO_SCENARIO, notional);
                    if (opt.isFullRedemption()) {
                        redemptionDate = optCashflow.getDate();
                    }
                } else {
                    pv = pv + optCashflow.getCashAmount(NO_SCENARIO, notional);
                }
            }
        }

        // TODO: Compute average life
        final double averageLife = 0.0;

        pv = pv * discountFactor.apply(settleDate, pvDate);
        return new PVAnalysis<>(pv, redemptionDate, averageLife);
    }

    private static PVAnalysis<DerivativeStructure> presentValueToOptionExercise(final LocalDate maturityDate,
            final double notional, final LocalDate settleDate, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final DerivativeStructure zero,
            final BiFunction<LocalDate, LocalDate, DerivativeStructure> discountFactor) {

        if (settleDate.isAfter(maturityDate)) {
            return new PVAnalysis<>(zero, settleDate, 0.0);
        }

        // Locate all the remaining options that the strategy considers and that have not been defeased
        List<EmbeddedOption> includedOptions = optionConvention.includedOptions(options);
        if (includedOptions.isEmpty()) {
            DerivativeStructure pvD = discountFactor.apply(settleDate, maturityDate).multiply(notional);

            // Compute average life as years to maturity
            double averageLife = 0.0;

            return new PVAnalysis<>(pvD, maturityDate, averageLife);
        }

        LocalDate redemptionDate = maturityDate;

        DerivativeStructure pv = zero.createConstant(notional);
        LocalDate pvDate = maturityDate;
        for (int optIdx = includedOptions.size() - 1; optIdx >= 0; optIdx--) {
            EmbeddedOption opt = includedOptions.get(optIdx);
            pv = discountFactor.apply(opt.getInitialExerciseDate(), pvDate).multiply(pv);
            pvDate = opt.getInitialExerciseDate();

            ExerciseStrategy optionStrategy = optionConvention.getStrategyForOption(opt);
            if (opt.isExercised(pv.getValue(), optionStrategy, notional, notional, Scenario.empty())) {
                Cashflow optCashflow = opt.getCashflowOnExercise(opt.getInitialExerciseDate(), optionStrategy, notional,
                        notional, Scenario.empty());
               if (optCashflow.isPrincipal()) {
                    // Adjust the present value of future cashflows based upon the proportion of the notional
                    // amount being redeemed by the exercise of the option before adding the
                    // cashflow from the option
                    double notionalFactor = (notional - optCashflow.getCashAmount(NO_SCENARIO, notional)) / notional;
                    pv = pv.multiply(notionalFactor + optCashflow.getCashAmount(NO_SCENARIO, notional));
                    if (opt.isFullRedemption()) {
                        redemptionDate = optCashflow.getDate();
                    }
                } else {
                    pv = pv.add(optCashflow.getCashAmount(NO_SCENARIO, notional));
                }
            }
        }
        pv = pv.multiply(discountFactor.apply(settleDate, pvDate));

        // TODO: Compute average life
        double averageLife = 0.0;

        return new PVAnalysis<>(pv, redemptionDate, averageLife);
    }
}
