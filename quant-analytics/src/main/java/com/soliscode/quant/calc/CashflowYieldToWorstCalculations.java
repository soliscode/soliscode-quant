package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.apache.commons.math3.analysis.differentiation.UnivariateDifferentiableFunction;
import org.apache.commons.math3.exception.DimensionMismatchException;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.market.OptionConventions;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedOptionEval;
import com.soliscode.quant.rate.InterestRateBasis;

import one.util.streamex.StreamEx;

import static com.soliscode.quant.calc.CashflowCalculations.accruedInterest;

/**
 * This utility class contains price-yield calculations done using a traditional Yield-To-Worst methodology, where the
 * present value to each call option is calculated along with the present value to maturity, and the lowest present
 * value is selected.
 * <p>
 * This approach works well for cases where the bond has only one or two call options, and not other kind of options.
 * This approach is hard to use for more complex sets of embedded options. A more comprehensive approach that can handle
 * any sets of options is implemented by {@link CashflowPresentValueCalculations}
 * <p>
 * These calculations are maintained for validation and benchmarking purposes.
 *
 * @author evanbergstrom
 * @since 1.0.0
 * @see CashflowPresentValueCalculations
 * @see YieldAnalysis
 */
public final class CashflowYieldToWorstCalculations {

    private CashflowYieldToWorstCalculations() {
    }

    /**
     * Calculate the price from the yield to worst for a set of cashflows.
     *
     * @param cashflows       The cashflows to discount.
     * @param yield           The yield to use as the discount rate.
     * @param yieldBasis      The basis (convention) for the provided yield.
     * @param tradeDate       The date the bond is traded on.
     * @param settleDate      The settlement date to discount the cashflows to.
     * @param priceConvention The price convention (i.e. clean price, dirty price).
     * @param options         The embedded options.
     * @return The price for the cashflows based upon the yield.
     * @see CashflowSchedule
     * @see PriceConvention
     * @see OptionConvention
     */
    public static double priceFromYieldToWorst(final CashflowSchedule cashflows, final double yield,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final PriceConvention priceConvention, final List<EmbeddedOption> options) {

        Cashflow maturity = cashflows.finalRedemption().get();
        List<EmbeddedOptionEval> evals = redeemable(options, tradeDate, settleDate);

        return StreamEx.of(evals)
                .map(eval -> {
                    EmbeddedFullCallOption call = (EmbeddedFullCallOption) eval.getOption();
                    return priceFromYieldToRedemption(cashflows, yield, yieldBasis, settleDate,
                            Redemption.byCall(eval.getDate(), call.getPrice()), priceConvention);
                })
                .append(priceFromYieldToRedemption(cashflows, yield, yieldBasis, settleDate,
                            Redemption.atMaturity(maturity, cashflows), priceConvention))
                .reduce((minPrice, nextPrice) -> (nextPrice < minPrice) ? nextPrice : minPrice)
                .get();
    }

    /**
     * Analyze the price from the yield to worst for a set of cashflows can calculate the present value and other
     * associated values. For a list of the associated values, see {@link YieldAnalysis}.
     * Each cashflow will be discounted to the settlement date using the yield rate and basis.
     *
     * @param cashflows       The cashflows to discount.
     * @param yield           The yield to use as the discount rate.
     * @param yieldBasis      The basis (convention) for the provided yield.
     * @param tradeDate       The date the bond is traded on.
     * @param settleDate      The settlement date to discount the cashflows to.
     * @param priceConvention The price convention (i.e. clean price, dirty price).
     * @param options         The embedded options.
     * @return An analysis object containing the price and associated values.
     * @see CashflowSchedule
     * @see PriceConvention
     * @see OptionConvention
     * @see YieldAnalysis
     */
    public static YieldAnalysis priceFromYieldToWorstAnalysis(final CashflowSchedule cashflows, final double yield,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final PriceConvention priceConvention, final List<EmbeddedOption> options) {

        Cashflow maturity = cashflows.finalRedemption().get();
        List<EmbeddedOptionEval> evals = redeemable(options, tradeDate, settleDate);

        return StreamEx.of(evals)
                .map(eval -> {
                    EmbeddedFullCallOption call = (EmbeddedFullCallOption) eval.getOption();
                    return priceFromYieldToRedemptionAnalysis(cashflows, yield, yieldBasis, settleDate,
                        Redemption.byCall(eval.getDate(), call.getPrice()), priceConvention);
                })
                .append(priceFromYieldToRedemptionAnalysis(cashflows, yield, yieldBasis, settleDate,
                        Redemption.atMaturity(maturity, cashflows), priceConvention))
                .reduce((min, next) -> (next.getPrice() < min.getPrice()) ? next : min)
                .get();
    }

    /**
     * Calculate the yield to worst from the price for a set of cashflows.
     *
     * @param cashflows       The cashflows to discount.
     * @param price           The price of the bond.
     * @param yieldBasis      The basis (convention) for the provided yield.
     * @param tradeDate       The date the bond is traded on.
     * @param settleDate      The settlement date to discount the cashflows to.
     * @param priceConvention The price convention (i.e. clean price, dirty price).
     * @param options         The embedded options.
     * @return The price for the cashflows based upon the yield.
     * @see CashflowSchedule
     * @see PriceConvention
     * @see OptionConvention
     */
    public static double yieldToWorstFromPrice(final CashflowSchedule cashflows, final double price,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final PriceConvention priceConvention, final List<EmbeddedOption> options) {

        SolverConfig solverConfig = BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG;
        Cashflow maturity = cashflows.finalRedemption().get();
        List<EmbeddedOptionEval> evals = redeemable(options, tradeDate, settleDate);

        return StreamEx.of(evals)
                .map(eval -> {
                    EmbeddedFullCallOption call = (EmbeddedFullCallOption) eval.getOption();
                    return yieldToRedemptionFromPrice(cashflows, price, yieldBasis, settleDate,
                            Redemption.byCall(eval.getDate(), call.getPrice()), priceConvention, solverConfig);
                })
                .append(yieldToRedemptionFromPrice(cashflows, price, yieldBasis, settleDate,
                            Redemption.atMaturity(maturity, cashflows), priceConvention,
                            solverConfig))
                .reduce((min, next) -> (next < min) ? next : min).get();
    }

    /**
     * Calculate the yield to worst from the price for a set of cashflows and calculate the present value and
     * other associated values. For a list of the associated values, see
     * {@link YieldAnalysis}. Each cashflow will be discounted to the settlement
     * date using the yield rate and basis.
     *
     * @param cashflows       The cashflows to discount.
     * @param price           The price of the bond.
     * @param yieldBasis      The basis (convention) for the provided yield.
     * @param tradeDate       The date the bond is traded on.
     * @param settleDate      The settlement date to discount the cashflows to.
     * @param priceConvention The price convention (i.e. clean price, dirty price).
     * @param options         The embedded options.
     * @return The price for the cashflows based upon the yield.
     * @see CashflowSchedule
     * @see PriceConvention
     * @see OptionConvention
     */
    public static YieldAnalysis yieldToWorstFromPriceAnalysis(final CashflowSchedule cashflows, final double price,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final List<EmbeddedOption> options, final PriceConvention priceConvention) {

        SolverConfig solverConfig = BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG;
        Cashflow maturity = cashflows.finalRedemption().get();
        List<EmbeddedOptionEval> evals = redeemable(options, tradeDate, settleDate);

        return StreamEx.of(evals)
                .map(eval -> {
                    EmbeddedFullCallOption call = (EmbeddedFullCallOption) eval.getOption();
                    return yieldToRedemptionFromPriceAnalysis(cashflows, price, yieldBasis, settleDate,
                        Redemption.byCall(eval.getDate(), call.getPrice()), priceConvention, solverConfig);
                })
                .append(yieldToRedemptionFromPriceAnalysis(cashflows, price, yieldBasis, settleDate,
                            Redemption.atMaturity(maturity, cashflows), priceConvention,
                            solverConfig))
                .reduce((min, next) -> (next.getYield() < min.getYield()) ? next : min).get();
    }

    // Internal Calculations

    /// A redemption the buyer may be redeemed on: the date it is paid, the date it is scheduled for (which the
    /// settlement cut-off and the cut-off of the cashflows before it judge by, F-006 design section 2), and its price
    /// for the original notional.
    private record Redemption(LocalDate date, LocalDate scheduledDate, double price) {

        /// A call: paid on its exercise date, at its price.
        static Redemption byCall(final LocalDate date, final double price) {
            return new Redemption(date, date, price);
        }

        /// The final redemption, paid on its payment date and scheduled for its scheduled date.
        static Redemption atMaturity(final Cashflow maturity, final CashflowSchedule cashflows) {
            return new Redemption(maturity.getDate(), maturity.getScheduledDate(),
                    maturity.getCashAmount(Scenario.empty(), cashflows.getOriginalNotional()));
        }

        /// The redemption as a cashflow of the full principal.
        FullPrincipalPayment payment(final double originalNotional) {
            return new FullPrincipalPayment(date, scheduledDate, price, originalNotional);
        }

        /// Whether the buyer receives it: it is scheduled after the settlement date.
        boolean isAfter(final LocalDate settleDate) {
            return scheduledDate.isAfter(settleDate);
        }
    }

    /// The exercise evaluations the buyer can be redeemed on: those after the settlement date, as in the cash-flow
    /// present value. An exercise on or before the settlement date is the seller's.
    private static List<EmbeddedOptionEval> redeemable(final List<EmbeddedOption> options, final LocalDate tradeDate,
            final LocalDate settleDate) {
        return EmbeddedOption.remainingEvaluations(options, tradeDate, OptionConventions.ONLY_OPTIMAL_CALLS).stream()
                .filter(eval -> eval.getDate().isAfter(settleDate))
                .toList();
    }

    /// The cashflows to a redemption that the buyer receives: those pending after the settlement date, judged
    /// exclusively, scheduled by the redemption, and the redemption itself.
    private static StreamEx<Cashflow> toRedemption(final CashflowSchedule cashflows, final LocalDate settleDate,
            final Redemption redemption) {
        return cashflows.stream()
                .filter(cf -> cf.isPending(settleDate, false)
                        && !cf.getScheduledDate().isAfter(redemption.scheduledDate()) && !cf.isFinalRedemption())
                .append(redemption.payment(cashflows.getOriginalNotional()));
    }

    private static double presentValueFromYieldToRedemption(final CashflowSchedule cashflows, final double yield,
            final InterestRateBasis basis, final LocalDate settleDate, final Redemption redemption) {

        if (!redemption.isAfter(settleDate)) {
            return 0.0;
        }

        return toRedemption(cashflows, settleDate, redemption)
                .map(cf -> {
                    double cfAmount = cf.getCashAmount(Scenario.empty(), cashflows.getOriginalNotional());
                    return basis.discountFactor(yield, settleDate, cf.getDate()) * cfAmount;
                })
                .reduce(Double::sum)
                .get();
    }

    private static DerivativeStructure presentValueFromYieldToRedemption(final CashflowSchedule cashflows,
            final DerivativeStructure yield, final InterestRateBasis basis, final LocalDate settleDate,
            final Redemption redemption) {

        if (!redemption.isAfter(settleDate)) {
            return new DerivativeStructure(yield.getFreeParameters(), yield.getOrder(), 0.0);
        }

        return toRedemption(cashflows, settleDate, redemption)
                .map(cf -> {
                    double cfAmount = cf.getCashAmount(Scenario.empty(), cashflows.getOriginalNotional());
                    return basis.discountFactor(yield, settleDate, cf.getDate()).multiply(cfAmount);
                })
                .reduce(DerivativeStructure::add)
                .get();
    }

    private static double yieldToRedemptionFromPresentValue(final CashflowSchedule cashflows, final double presentValue,
            final InterestRateBasis basis, final LocalDate settleDate, final Redemption redemption,
            final SolverConfig solverConfig) {

        if (!redemption.isAfter(settleDate)) {
            return 0.0;
        } else {
            return CashflowYieldCalculations.solveForYield(presentValue, solverConfig,
                new UnivariateDifferentiableFunction() {
                @Override
                public double value(final double yield) {
                    return presentValueFromYieldToRedemption(cashflows, yield, basis, settleDate, redemption);
                }

                @Override
                public DerivativeStructure value(final DerivativeStructure yield) throws DimensionMismatchException {
                    return presentValueFromYieldToRedemption(cashflows, yield, basis, settleDate, redemption);
                }
            });
        }
    }

    private static double priceFromYieldToRedemption(final CashflowSchedule cashflows, final double yield,
            final InterestRateBasis yieldBasis, final LocalDate settleDate, final Redemption redemption,
            final PriceConvention priceConvention) {

        double presentValue = presentValueFromYieldToRedemption(cashflows, yield, yieldBasis, settleDate, redemption);
        double accrued = accruedInterest(cashflows, settleDate, Scenario.empty());
        return  priceConvention.priceFromPresentValue(presentValue, accrued);
    }

    private static YieldAnalysis priceFromYieldToRedemptionAnalysis(final CashflowSchedule cashflows,
            final double yield, final InterestRateBasis yieldBasis, final LocalDate settleDate,
            final Redemption redemption, final PriceConvention priceConvention) {

        DerivativeStructure yieldD = new DerivativeStructure(1, 2, 0, yield);
        DerivativeStructure pvD = presentValueFromYieldToRedemption(cashflows, yieldD, yieldBasis, settleDate,
                redemption);

        double presentValue = pvD.getValue();
        double accrued = accruedInterest(cashflows, settleDate, Scenario.empty());
        double price = priceConvention.priceFromPresentValue(presentValue, accrued);

        return new YieldAnalysis(pvD, price, yield, settleDate, redemption.date(), redemption.price(), accrued);
    }

    private static double yieldToRedemptionFromPrice(final CashflowSchedule cashflows, final double price,
            final InterestRateBasis yieldBasis, final LocalDate settleDate, final Redemption redemption,
            final PriceConvention priceConvention, final SolverConfig solverConfig) {

        double pv = priceConvention.presentValueFromPrice(price, accruedInterest(cashflows, settleDate,
                Scenario.empty()));
        return yieldToRedemptionFromPresentValue(cashflows, pv, yieldBasis, settleDate, redemption, solverConfig);
    }

    private static YieldAnalysis yieldToRedemptionFromPriceAnalysis(final CashflowSchedule cashflows,
            final double price, final InterestRateBasis yieldBasis, final LocalDate settleDate,
            final Redemption redemption, final PriceConvention priceConvention, final SolverConfig solverConfig) {

        double pv = priceConvention.presentValueFromPrice(price, accruedInterest(cashflows, settleDate,
                Scenario.empty()));
        double yield = yieldToRedemptionFromPresentValue(cashflows, pv, yieldBasis, settleDate, redemption,
                solverConfig);
        return priceFromYieldToRedemptionAnalysis(cashflows, yield, yieldBasis, settleDate, redemption,
                priceConvention);
    }
}
