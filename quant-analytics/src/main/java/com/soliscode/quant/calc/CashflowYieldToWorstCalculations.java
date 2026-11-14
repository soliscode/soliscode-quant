package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;
import org.apache.commons.math3.analysis.differentiation.UnivariateDifferentiableFunction;
import org.apache.commons.math3.exception.DimensionMismatchException;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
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
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
     * @see CashflowSchedule
     * @see PriceConvention
     * @see OptionConvention
     */
    public static double yieldToWorstFromPrice(final CashflowSchedule cashflows, final double price,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final PriceConvention priceConvention, final List<EmbeddedOption> options) {

        CashflowCalculations.requireCashflowRemaining(cashflows, settleDate, Scenario.empty(), "a yield to worst");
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
     * @throws IllegalArgumentException if no cash flow remains after the settlement date (#54).
     * @see CashflowSchedule
     * @see PriceConvention
     * @see OptionConvention
     */
    public static YieldAnalysis yieldToWorstFromPriceAnalysis(final CashflowSchedule cashflows, final double price,
            final InterestRateBasis yieldBasis, final LocalDate tradeDate, final LocalDate settleDate,
            final List<EmbeddedOption> options, final PriceConvention priceConvention) {

        CashflowCalculations.requireCashflowRemaining(cashflows, settleDate, Scenario.empty(), "a yield to worst");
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
    /// for the original notional, which it pays in proportion for the notional left at it.
    private record Redemption(LocalDate date, LocalDate scheduledDate, double price) {

        /// A call: paid on its exercise date, at its price.
        static Redemption byCall(final LocalDate date, final double price) {
            return new Redemption(date, date, price);
        }

        /// The final redemption, paid on its payment date and scheduled for its scheduled date, at its cash per unit
        /// of the notional it redeems times the original notional, as the cash-flow present value prices it.
        static Redemption atMaturity(final Cashflow maturity, final CashflowSchedule cashflows) {
            final double originalNotional = cashflows.getOriginalNotional();
            final double redeemed = maturity.getNotionalAmount(Scenario.empty(), originalNotional);
            final double price = redeemed > 0.0
                    ? maturity.getCashAmount(Scenario.empty(), originalNotional) / redeemed * originalNotional
                    : 0.0;
            return new Redemption(maturity.getDate(), maturity.getScheduledDate(), price);
        }

        /// Whether the buyer receives it: it is scheduled after the settlement date.
        boolean isAfter(final LocalDate settleDate) {
            return scheduledDate.isAfter(settleDate);
        }
    }

    /// A payment to a redemption: the date it is discounted to and its cash.
    private record Flow(LocalDate date, double amount) {
    }

    /// The exercise evaluations the buyer can be redeemed on: those after the settlement date, as in the cash-flow
    /// present value. An exercise on or before the settlement date is the seller's.
    private static List<EmbeddedOptionEval> redeemable(final List<EmbeddedOption> options, final LocalDate tradeDate,
            final LocalDate settleDate) {
        return EmbeddedOption.remainingEvaluations(options, tradeDate, OptionConventions.ONLY_OPTIMAL_CALLS).stream()
                .filter(eval -> eval.getDate().isAfter(settleDate))
                .toList();
    }

    /// The payments to a redemption that the buyer receives, as the cash-flow present value values them: the
    /// remaining cashflows ({@link CashflowSchedule#remaining}, from the notional at settlement) scheduled by the
    /// redemption, each for the notional outstanding before it, and the redemption itself for the notional left at
    /// it. The redemption takes the place of the principal payments scheduled on its date (the notional left at a
    /// redemption is the notional before them, as at an exercise in the present value); a coupon on its date is paid.
    private static List<Flow> toRedemption(final CashflowSchedule cashflows, final LocalDate settleDate,
            final Redemption redemption) {
        final Scenario scenario = Scenario.empty();
        final CashflowSchedule remaining = cashflows.remaining(settleDate, scenario);
        final List<Flow> flows = new ArrayList<>(remaining.size() + 1);
        double notional = remaining.getOriginalNotional();
        // In the order of the scheduled dates, so each cashflow is on the notional after the principal scheduled
        // before it (#50).
        for (final int i : CashflowCalculations.scheduledOrder(remaining)) {
            final Cashflow cf = remaining.get(i);
            final LocalDate scheduled = cf.getScheduledDate();
            if (scheduled.isAfter(redemption.scheduledDate())
                    || (cf.isPrincipal() && !scheduled.isBefore(redemption.scheduledDate()))) {
                continue;
            }
            flows.add(new Flow(cf.getDate(), cf.getCashAmount(scenario, notional)));
            if (cf.isPrincipal()) {
                notional -= cf.getNotionalAmount(scenario, notional);
            }
        }
        flows.add(new Flow(redemption.date(), redemption.price() / cashflows.getOriginalNotional() * notional));
        return flows;
    }

    private static double presentValueFromYieldToRedemption(final List<Flow> flows, final double yield,
            final InterestRateBasis basis, final LocalDate settleDate) {
        double pv = 0.0;
        for (final Flow flow : flows) {
            pv += basis.discountFactor(yield, settleDate, flow.date()) * flow.amount();
        }
        return pv;
    }

    private static DerivativeStructure presentValueFromYieldToRedemption(final List<Flow> flows,
            final DerivativeStructure yield, final InterestRateBasis basis, final LocalDate settleDate) {
        DerivativeStructure pv = new DerivativeStructure(yield.getFreeParameters(), yield.getOrder(), 0.0);
        for (final Flow flow : flows) {
            pv = pv.add(basis.discountFactor(yield, settleDate, flow.date()).multiply(flow.amount()));
        }
        return pv;
    }

    private static double yieldToRedemptionFromPresentValue(final CashflowSchedule cashflows, final double presentValue,
            final InterestRateBasis basis, final LocalDate settleDate, final Redemption redemption,
            final SolverConfig solverConfig) {

        if (!redemption.isAfter(settleDate)) {
            return 0.0;
        } else {
            final List<Flow> flows = toRedemption(cashflows, settleDate, redemption);
            return CashflowYieldCalculations.solveForYield(presentValue, solverConfig,
                new UnivariateDifferentiableFunction() {
                @Override
                public double value(final double yield) {
                    return presentValueFromYieldToRedemption(flows, yield, basis, settleDate);
                }

                @Override
                public DerivativeStructure value(final DerivativeStructure yield) throws DimensionMismatchException {
                    return presentValueFromYieldToRedemption(flows, yield, basis, settleDate);
                }
            });
        }
    }

    private static double priceFromYieldToRedemption(final CashflowSchedule cashflows, final double yield,
            final InterestRateBasis yieldBasis, final LocalDate settleDate, final Redemption redemption,
            final PriceConvention priceConvention) {

        double presentValue = redemption.isAfter(settleDate)
                ? presentValueFromYieldToRedemption(toRedemption(cashflows, settleDate, redemption), yield, yieldBasis,
                        settleDate)
                : 0.0;
        double accrued = accruedInterest(cashflows, settleDate, Scenario.empty());
        return  priceConvention.priceFromPresentValue(presentValue, accrued);
    }

    private static YieldAnalysis priceFromYieldToRedemptionAnalysis(final CashflowSchedule cashflows,
            final double yield, final InterestRateBasis yieldBasis, final LocalDate settleDate,
            final Redemption redemption, final PriceConvention priceConvention) {

        DerivativeStructure yieldD = new DerivativeStructure(1, 2, 0, yield);
        DerivativeStructure pvD = redemption.isAfter(settleDate)
                ? presentValueFromYieldToRedemption(toRedemption(cashflows, settleDate, redemption), yieldD,
                        yieldBasis, settleDate)
                : new DerivativeStructure(yieldD.getFreeParameters(), yieldD.getOrder(), 0.0);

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
