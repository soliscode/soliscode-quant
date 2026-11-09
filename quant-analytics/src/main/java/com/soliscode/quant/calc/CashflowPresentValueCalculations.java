package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

import org.apache.commons.math3.analysis.differentiation.DerivativeStructure;

import com.soliscode.common.collection.series.ArraySeries;
import com.soliscode.common.collection.view.Views;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.math.algebra.Algebra;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedOptionEval;
import com.soliscode.quant.option.ExerciseStrategy;

/// This utility class contains calculations used to determine the present value of an instrument based upon the
/// cashflows. These methods are used by other utility classes in this package to implement other calculations that
/// depend on present value.
/// Present value calculations are implemented by discounting all the cashflows back to the settlement date. These
/// calculation abstract the discounting method by accepting a [java.util.function.BiFunction] that provides the
/// discount factor. This function can calculate the discount factor using either the yield or a spread to a rate curve.
/// Options are handled by discounting the cashflows back from the final redemption to each option date and evaluating
/// the option exercise based upon the present value at that date. Options that are exercised are evaluated as a
/// cashflow whose value replaces the present value of the previously discounted cashflows.
///
/// @author evanbergstrom
/// @since 1.0.0
/// @see java.util.function.BiFunction
public final class CashflowPresentValueCalculations {

    private CashflowPresentValueCalculations() {
    }

    /// An analysis object that serves as the return value for present value calculations. The present value type will
    /// either be `double` or `DerivativeStructure`. The `DerivativeStructure` will be used when
    /// calculation the derivatives of the present value with respect to the rate used to discount the cashflows.
    ///
    /// @param <T> The numeric type of the present value.
    public static class PVAnalysis<T> {
        private final T presentValue;
        private final LocalDate redemptionDate;
        private final double averageLife;

        /// The field constructor for the analysis object.
        ///
        /// @param presentValueArg The present value.
        /// @param redemptionDateArg  The redemption date used to calculate the present value.
        /// @param averageLifeArg  The average life for the cashflows.
        PVAnalysis(final T presentValueArg, final LocalDate redemptionDateArg, final double averageLifeArg) {
            this.presentValue = presentValueArg;
            this.redemptionDate = redemptionDateArg;
            this.averageLife = averageLifeArg;
        }

        /// Returns the present value.
        ///
        /// @return The present value.
        public T getPresentValue() {
            return presentValue;
        }

        /// Returns the redemption date used to calculate the present value.
        ///
        /// @return The redemption date.
        public LocalDate getRedemptionDate() {
            return redemptionDate;
        }

        /// Returns the average life for the cashflows.
        ///
        /// @return The average life.
        public double getAverageLife() {
            return averageLife;
        }
    }

    /// Calculate present value from a set of cashflows.
    ///
    /// @param cashflows        the cashflows to value.
    /// @param tradeDate        the date the bond is traded on.
    /// @param settleDate       the settlement date to discount the cashflows to.
    /// @param options          the embedded options.
    /// @param optionConvention the convention used to determine which options to consider.
    /// @param scenario         the market scenario to use to value uncertain cashflows.
    /// @param discountFunction the discount function to vale the cashflows to the settlement date.
    /// @return An analysis of the present value.
    static PVAnalysis<Double> presentValueFromCashflows(final CashflowSchedule cashflows,
            final LocalDate tradeDate, final LocalDate settleDate, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario, final BiFunction<LocalDate,
            LocalDate, Double> discountFunction) {
        return presentValueFromCashflows(Algebras.DOUBLE, 0.0, cashflows, tradeDate, settleDate, options,
                optionConvention, scenario, discountFunction);
    }

    static PVAnalysis<DerivativeStructure> presentValueFromCashflows(final CashflowSchedule cashflows,
            final LocalDate tradeDate, final LocalDate settleDate, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario, final DerivativeStructure zero,
            final BiFunction<LocalDate, LocalDate, DerivativeStructure> discountFunction) {

        return presentValueFromCashflows(Algebras.DERIVATIVE_STRUCTURE, zero, cashflows, tradeDate, settleDate, options,
                optionConvention, scenario, discountFunction);
    }

    /// Calculate the present value of the cashflows remaining after the settlement date, discounted to the settlement
    /// date, without considering any embedded options.
    ///
    /// The redemption date of the analysis is the date of the schedule's last principal payment. For a schedule with
    /// no principal payment it is the schedule's last cashflow date, and for an empty schedule the settlement date;
    /// no principal payment is added to the present value for them.
    ///
    /// The trade date does not change the result. It decides which embedded options are still to be considered, and
    /// this method considers none; it is taken so that this method has the arguments of the calculations that do
    /// consider options, such as `presentValueFromCashflows`, which falls back to this one when no option remains.
    ///
    /// @param cashflows      the cashflows to value.
    /// @param tradeDate      the date the bond is traded on, which does not change the result.
    /// @param settleDate     the settlement date to discount the cashflows to.
    /// @param scenario       the market scenario to use to value uncertain cashflows.
    /// @param discountFactor the discount function to value the cashflows to the settlement date.
    /// @return An analysis of the present value.
    public static PVAnalysis<Double> presentValueToMaturity(final CashflowSchedule cashflows,
            final LocalDate tradeDate, final LocalDate settleDate, final Scenario scenario,
            final BiFunction<LocalDate, LocalDate, Double> discountFactor) {
        return presentValueToMaturity(Algebras.DOUBLE, 0.0, cashflows, settleDate, scenario, discountFactor);
    }

    private static <N> PVAnalysis<N> presentValueFromCashflows(final Algebra<N> algebra, final N zero,
            final CashflowSchedule cashflows, final LocalDate tradeDate, final LocalDate settleDate,
            final List<EmbeddedOption> options, final OptionConvention optionConvention, final Scenario scenario,
            final BiFunction<LocalDate, LocalDate, N> discountFunction) {

        // Locate all the remaining options that the strategy considers and that
        // have not been defeased.
        List<EmbeddedOptionEval> optionEvals = EmbeddedOption.remainingEvaluations(options, tradeDate,
                optionConvention);

        // when there are no options, use the much simpler present value to maturity function
        if (optionEvals.isEmpty()) {
            return presentValueToMaturity(algebra, zero, cashflows, settleDate, scenario, discountFunction);
        }

        CashflowSchedule remainingCashflows = cashflows.remaining(settleDate, scenario);
        if (remainingCashflows.isEmpty()) {
            return new PVAnalysis<>(zero, settleDate, 0.0);
        }

        // If there are no amortizations, use the simpler method that assumes a constant notional amount.
        if (!cashflows.hasPartialPrincipalPayments()) {
            return presentValueToOptionExercise(algebra, zero, remainingCashflows, cashflows.getOriginalNotional(),
                tradeDate, settleDate, optionEvals, optionConvention, scenario, discountFunction);
        }

        // Otherwise, calculate the present value and redemption date for the remaining
        // cashflows and considered options
        return presentValueToOptionExerciseWithAmortization(algebra, zero, remainingCashflows, tradeDate, settleDate,
                optionEvals, optionConvention, scenario, discountFunction);
    }

    private static <N> PVAnalysis<N> presentValueToMaturity(final Algebra<N> algebra, final N zero,
            final CashflowSchedule cashflows, final LocalDate settleDate, final Scenario scenario,
            final BiFunction<LocalDate, LocalDate, N> discountFactor) {

        // We will accumulate the present value and the remaining notional as we traverse the cashflows.
        N netPresentValue = zero;
        double remainingNotional = CashflowCalculations.remainingNotional(cashflows, settleDate, scenario);

        // The final redemption is the last principal payment. If there is none, the redemption date reported is the
        // schedule's last day (the settle date for an empty schedule); no principal is added to the present value.
        Optional<PrincipalPayment> redemption = cashflows.finalRedemption();
        LocalDate finalRedemptionDate = redemption
            .map(Cashflow::getDate)
            .orElseGet(() -> cashflows.maxDate().orElse(settleDate));

        CashflowSchedule remainingCashflows = cashflows.remaining(settleDate, scenario);
        for (final Cashflow cf : remainingCashflows) {
            double cfCashAmount = cf.getCashAmount(scenario, remainingNotional);
            N cfPresentValue = algebra.multiply(discountFactor.apply(settleDate, cf.getDate()), cfCashAmount);
            netPresentValue = algebra.add(netPresentValue, cfPresentValue);

            // Adjust the remaining notional when we find principal payments
            if (cf instanceof PrincipalPayment) {
                double cfNotionalAmount = cf.getNotionalAmount(scenario, remainingNotional);
                remainingNotional -= cfNotionalAmount;

                // The final principal payment will be the one that pays the remaining notional amount.
                if (remainingNotional == 0.0) {
                    finalRedemptionDate = cf.getDate();
                }
            }
        }

        // TODO: Compute average life
        double averageLife = 0.0;

        return new PVAnalysis<>(netPresentValue, finalRedemptionDate, averageLife);
    }

    static <N> PVAnalysis<N> presentValueToOptionExercise(final Algebra<N> algebra, final N zero,
            final CashflowSchedule remainingCashflows, final double notional, final LocalDate tradeDate,
            final LocalDate settleDate, final List<EmbeddedOptionEval> optionEvals,
            final OptionConvention optionConvention, final Scenario scenario,
            final BiFunction<LocalDate, LocalDate, N> discountFunction) {

        N pv = zero;
        LocalDate pvDate = LocalDate.MAX;
        int cfIdx = remainingCashflows.size() - 1;

        // We walk over the cashflows and redemptions in reverse, so if we don't find any final redemptions then we
        // started after maturity, so set redemption date to the settle date.
        LocalDate redemptionDate = settleDate;

        // Aggregate the PV to each option date so we can evaluate the option exercise, in reverse date order.
        for (final EmbeddedOptionEval optionEval : Views.reverseList(optionEvals)) {
            final EmbeddedOption option = optionEval.getOption();
            final LocalDate optionDate = optionEval.getDate();

            // discount that aggregated value at the future option date (if one exists) to the current option
            if (!pv.equals(zero)) {
                pv = algebra.multiply(discountFunction.apply(optionDate, pvDate), pv);
            }
            pvDate = optionDate;

            // aggregate PV of future cashflows to the option date
            Cashflow cf = remainingCashflows.get(cfIdx);
            while (cf.isPending(pvDate) && !cf.getDate().isBefore(pvDate)) {
                // Discount each cashflow to the option date and aggregate the present value
                final double cfAmount = cf.getCashAmount(scenario, notional);
                final N cfPresentValue = algebra.multiply(discountFunction.apply(pvDate, cf.getDate()), cfAmount);
                pv = algebra.add(pv, cfPresentValue);

                // Check to see if we've found the final redemption. We should find the final redemption before the
                // start of any of the options.
                if (cf.isFinalRedemption() || (cf.isPrincipal() && cfAmount == notional)) {
                    redemptionDate = cf.getDate();
                }

                // Move to the previous cashflow.
                cf = remainingCashflows.get(cfIdx--);
            }

            // evaluate option exercise
            ExerciseStrategy optionStrategy = optionConvention.getStrategyForOption(option);
            if (option.isExercised(algebra.asDouble(pv), optionStrategy, notional, notional, scenario)) {
                Cashflow optCashflow = option.getCashflowOnExercise(option.getInitialExerciseDate(), optionStrategy,
                        notional, notional, scenario);
                if (optCashflow.isPrincipal()) {
                    double optAmount = optCashflow.getCashAmount(scenario, notional);

                    // Adjust the present value of future cashflows based upon the proportion of the notional amount
                    // being redeemed by the exercise of the option before adding the cashflow from the option
                    final double notionalFactor = (notional - optAmount) / notional;
                    pv = algebra.add(algebra.multiply(pv, notionalFactor), optAmount);
                    if (option.isFullRedemption()) {
                        redemptionDate = optCashflow.getDate();
                    }
                }
            }
        }

        // Aggregate the remaining cashflows before the first option
        pvDate = settleDate;
        while (cfIdx >= 0) {
            Cashflow cf = remainingCashflows.get(cfIdx);
            double cfAmount = cf.getCashAmount(scenario, notional);
            N cfPresentValue = algebra.multiply(discountFunction.apply(pvDate, cf.getDate()), cfAmount);
            pv = algebra.add(pv, cfPresentValue);
            cfIdx--;
        }

        // Compute average life
        final double averageLife = 0.0;

        return new PVAnalysis<>(pv, redemptionDate, averageLife);
    }

    static <N> PVAnalysis<N> presentValueToOptionExerciseWithAmortization(final Algebra<N> algebra, final N zero,
            final CashflowSchedule remainingCashflows, final LocalDate tradeDate, final LocalDate settleDate,
            final List<EmbeddedOptionEval> optionEvals, final OptionConvention optionConvention,
            final Scenario scenario, final BiFunction<LocalDate, LocalDate, N> discountFunction) {

        // We're going to walk over the cashflows in reverse order, but we need to figure our the notional
        // amounts first, so we walk forward and compute them.
        final ArraySeries<LocalDate, Double> notionalPath =
                CashflowCalculations.remainingNotionalPath(remainingCashflows, settleDate, scenario);

        N pv = zero;
        LocalDate pvDate = LocalDate.MAX;
        int cfIdx = remainingCashflows.size() - 1;
        int notionalIdx = notionalPath.size() - 1;
        double originalNotional = notionalPath.get(settleDate);

        Optional<LocalDate> redemptionDate = Optional.empty();

        for (final EmbeddedOptionEval optionEval : Views.reverseList(optionEvals)) {
            final EmbeddedOption option = optionEval.getOption();
            final LocalDate optionDate = optionEval.getDate();

            if (pv.equals(zero)) {
                pv = algebra.multiply(discountFunction.apply(optionDate, pvDate), pv);
            }
            pvDate = optionDate;

            // aggregate PV of cashflows to the option date
            Cashflow cf = remainingCashflows.get(cfIdx);
            while (cf.isPending(optionDate) && !cf.getDate().isBefore(pvDate)) {
                // Make sure we know the notional during the cashflow period.
                while (!notionalPath.get(notionalIdx).getKey().isBefore(cf.getDate()) && notionalIdx >= 0) {
                    notionalIdx--;
                }
                double notional = notionalPath.get(notionalIdx).getValue();

                // Discount each cashflow to the option date.
                double cfAmount = cf.getCashAmount(scenario, notional);
                N cfPresentValue = algebra.multiply(discountFunction.apply(pvDate, cf.getDate()), cfAmount);
                pv = algebra.add(pv, cfPresentValue);

                // Check to see if we've found the final redemption. We should find the final redemption before the
                // start of any of the options.
                if (cf.isFinalRedemption() || (cf.isPrincipal() && cfAmount == notional)) {
                    redemptionDate = Optional.of(cf.getDate());
                }

                // Move to the previous cashflow.
                cf = remainingCashflows.get(cfIdx--);
            }

            // evaluate option exercise
            ExerciseStrategy optionStrategy = optionConvention.getStrategyForOption(option);
            double notional = notionalPath.get(optionDate);
            if (option.isExercised(algebra.asDouble(pv), optionStrategy, originalNotional, notional, scenario)) {
                while (!notionalPath.get(notionalIdx).getKey().isBefore(optionDate)
                        && notionalIdx >= 0) {
                    notionalIdx--;
                }
                notional = notionalPath.get(notionalIdx).getValue();
                Cashflow optCashflow = option.getCashflowOnExercise(optionDate, optionStrategy,
                    originalNotional, notional, scenario);
                if (optCashflow.isPrincipal()) {
                    // Adjust the present value of future cashflows based upon the proportion of the notional
                    // amount being redeemed by the exercise of the option before adding the
                    // cashflow from the option
                    double cfAmount = optCashflow.getCashAmount(scenario, notional);
                    double notionalFactor = (notional - cfAmount) / notional;
                    pv = algebra.add(algebra.multiply(pv, notionalFactor), cfAmount);
                    if (option.isFullRedemption()) {
                        redemptionDate = Optional.of(optCashflow.getDate());
                    }
                }
            }
        }

        // Aggregate the remaining cashflows before the first option
        pvDate = settleDate;
        while (cfIdx >= 0) {
            Cashflow cf = remainingCashflows.get(cfIdx);
            double notional = notionalPath.get(cf.getDate());
            double cfAmount = cf.getCashAmount(scenario, notional);
            N cfPresentValue = algebra.multiply(discountFunction.apply(pvDate, cf.getDate()), cfAmount);
            pv = algebra.add(pv, cfPresentValue);
            cfIdx--;
        }

        // TODO: Compute average life
        final double averageLife = 0.0;

        // We walk over the cashflows and redemptions in reverse, so if we don't find any final redemptions then we
        // started after maturity, so set redemption to the settle and the value to 0.0.
        return new PVAnalysis<>(pv, redemptionDate.orElse(settleDate), averageLife);
    }
}
