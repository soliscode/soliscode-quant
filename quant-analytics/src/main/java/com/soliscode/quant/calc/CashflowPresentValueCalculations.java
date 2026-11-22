/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.hipparchus.analysis.differentiation.DerivativeStructure;

import com.soliscode.common.collection.view.Views;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.math.algebra.Algebra;
import com.soliscode.quant.math.algebra.Algebras;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedOptionEval;
import com.soliscode.quant.option.ExerciseStrategy;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.time.daycount.DayCount;
import com.soliscode.quant.time.daycount.DayCounts;

/// This utility class contains calculations used to determine the present value of an instrument based upon the
/// cashflows. These methods are used by other utility classes in this package to implement other calculations that
/// depend on present value.
///
/// Present value calculations discount every cashflow directly to the settlement date. These calculations abstract
/// the discounting method by accepting a [java.util.function.BiFunction] that provides the discount factor from the
/// settlement date to a later date. This function can calculate the discount factor using either the yield or a
/// spread to a rate curve.
///
/// ## Redemptions and their streams (F-006 design section 2)
///
/// Each possible redemption, each exercise date that [EmbeddedOption#remainingEvaluations] gives under the option
/// convention and maturity, ends a stream of cashflows: those paid up to it, the coupon accrued to it where it falls
/// strictly between two coupon dates (none on a coupon date, whose coupon is paid in full), and its redemption
/// cashflow. Every value is a present value at settlement, each cashflow discounted directly from settlement with its
/// stream's discount function: the **final-period** function when settlement lies in the stream's final period, the
/// coupon period with c<sub>j&minus;1</sub> &lt; u &le; c<sub>j</sub> for its redemption date u, read from the
/// coupons' accrual periods, that is when c<sub>j&minus;1</sub> &le; s &lt; c<sub>j</sub> for the settlement date s
/// (settlement on c<sub>j&minus;1</sub> leaves one period to redemption, R-02); otherwise the bond's. A stream whose
/// redemption date no coupon period holds (a schedule with no coupons, say) is discounted with the bond's function. A
/// curve-based caller passes the same function twice.
///
/// ## The walk
///
/// The walk goes from the last exercise date back to the first. At each it asks the option whether it is exercised
/// ([EmbeddedOption#isExercised]), which compares a value at the exercise date with the option's price. It is given
/// cont<sub>s</sub> / D<sub>ex</sub>(s, u) &minus; a(u): cont<sub>s</sub> the present value at settlement of the
/// continuation's cashflows from u on (the coupon on u among them), D<sub>ex</sub>(s, u) the exercise stream's
/// discount factor from settlement to u, and a(u) the interest the exercise stream pays at u beyond the price (the
/// coupon accrued to u between coupon dates, the full coupon on a coupon date), all for the notional left at u. The
/// option's test against its price P is then cont<sub>s</sub> &gt; D<sub>ex</sub>(s, u)&middot;(P + a(u)): the
/// comparison of continuation and exercise at settlement, whatever the bases of the two streams. An option is
/// exercised only when that is strictly better, so a tie keeps the later redemption (F-006 requirements D-5).
///
/// The buyer receives the cashflows after the settlement date: a coupon scheduled on the settlement date is the
/// seller's, and its accrued interest at settlement is zero (SSCM's and MSRB Rule G-33(b)'s A = 0 on a coupon date),
/// so it is not in the value; nor is a principal payment on the settlement date.
///
/// A cashflow belongs to the streams by its scheduled date ([Cashflow#getScheduledDate]), the library's rule that a
/// coupon is owed by its scheduled date: the continuation from u holds the cashflows scheduled on or after u, and
/// those scheduled before u, a coupon whose payment date is adjusted past u among them, are common to both branches.
///
/// A certain redemption ([EmbeddedOption#isCertain], a pre-refunding or a mandatory tender) is in the walk under
/// every option convention and is exercised on its date; an earlier option that is not defeased can still be
/// exercised before it. Where a call and a put fall on the same date, the call is decided first (F-006 design
/// section 3.5): the walk, going backward, values the holder's choice on that date first, and the issuer then calls
/// when the value left exceeds the call price.
///
/// The analysis reports the redemption the value is to: its date and its price ([PVAnalysis#getRedemptionPrice]).
///
/// An exercised full redemption replaces the continuation with its stream. A partial redemption is a stream of its
/// own for the portion it redeems, ending at its date; the rest continues at the notional left, so the
/// continuation's cashflows from u on are scaled by the share of the notional that is not redeemed. Calls alone under
/// the issuer's optimal choice give the lowest of the prices to each redemption, puts alone under the holder's the
/// highest. The trade date decides which options remain; an exercise date on or before the settlement date, or after
/// the last remaining cashflow, is not in the walk.
///
/// ## The date discounted to (F-006 design section 3.4)
///
/// Each cashflow is discounted to the date a function of it gives, its payment date ([Cashflow#getDate]) or its
/// scheduled date ([Cashflow#getScheduledDate]); the order of the cashflows and the dates reported are the payment
/// dates. An exercise stream's payment at u is discounted to u.
///
/// ## Average life (F-006 design section 6, B4)
///
/// The average life is the principal-weighted mean time from settlement to the principal payments of the streams
/// valued (the scheduled principal payments, and each exercised redemption for the notional it redeems), in years of
/// the day count given, the bond's yield basis's for a yield. The methods that take no day count measure it on
/// Actual/365 Fixed.
///
/// @author evanbergstrom
/// @since 1.0.0
/// @see java.util.function.BiFunction
public final class CashflowPresentValueCalculations {

    /// The day count of the average life where none is given.
    private static final DayCount DEFAULT_LIFE_DAY_COUNT = DayCounts.ACTUAL_365_FIXED;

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
        private final double redemptionPrice;
        private final double averageLife;

        /// The field constructor for the analysis object.
        ///
        /// @param presentValueArg    The present value.
        /// @param redemptionDateArg  The redemption date used to calculate the present value.
        /// @param redemptionPriceArg The price of that redemption, for the original notional.
        /// @param averageLifeArg     The average life for the cashflows.
        PVAnalysis(final T presentValueArg, final LocalDate redemptionDateArg, final double redemptionPriceArg,
                final double averageLifeArg) {
            this.presentValue = presentValueArg;
            this.redemptionDate = redemptionDateArg;
            this.redemptionPrice = redemptionPriceArg;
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

        /// Returns the price of the redemption the value is to (F-006 requirements R-19), in the units of a call's
        /// price, for the bond's original notional: at maturity the final principal payment's (par, the original
        /// notional, for a bond redeemed at par), for an exercised option its price. It is zero when there is no
        /// redemption: a schedule with no principal payment, or none left.
        ///
        /// @return The redemption price.
        public double getRedemptionPrice() {
            return redemptionPrice;
        }

        /// Returns the average life of the cashflows valued: the principal-weighted mean time from settlement to
        /// their principal payments, in years, as the class description says; zero when none is left.
        ///
        /// @return The average life.
        public double getAverageLife() {
            return averageLife;
        }
    }

    /// Calculate present value from a set of cashflows, considering the embedded options, as the class description
    /// says.
    ///
    /// @param cashflows                   the cashflows to value.
    /// @param tradeDate                   the date the bond is traded on.
    /// @param settleDate                  the settlement date to discount the cashflows to.
    /// @param options                     the embedded options.
    /// @param optionConvention            the convention used to determine which options to consider.
    /// @param scenario                    the market scenario to use to value uncertain cashflows.
    /// @param discountFunction            the bond's discount function from the settlement date.
    /// @param finalPeriodDiscountFunction the discount function of a stream whose final period holds settlement.
    /// @param discountTo                  the date each cashflow is discounted to.
    /// @param lifeDayCount                the day count of the average life.
    /// @return An analysis of the present value.
    static PVAnalysis<Double> presentValueFromCashflows(final CashflowSchedule cashflows,
            final LocalDate tradeDate, final LocalDate settleDate, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario,
            final BiFunction<LocalDate, LocalDate, Double> discountFunction,
            final BiFunction<LocalDate, LocalDate, Double> finalPeriodDiscountFunction,
            final Function<Cashflow, LocalDate> discountTo, final DayCount lifeDayCount) {
        return walk(Algebras.DOUBLE, 0.0, cashflows, settleDate,
                evaluations(options, tradeDate, optionConvention), optionConvention, scenario, discountFunction,
                finalPeriodDiscountFunction, discountTo, lifeDayCount);
    }

    /// Calculate present value and its derivatives from a set of cashflows, considering the embedded options, as the
    /// class description says.
    ///
    /// @param cashflows                   the cashflows to value.
    /// @param tradeDate                   the date the bond is traded on.
    /// @param settleDate                  the settlement date to discount the cashflows to.
    /// @param options                     the embedded options.
    /// @param optionConvention            the convention used to determine which options to consider.
    /// @param scenario                    the market scenario to use to value uncertain cashflows.
    /// @param zero                        the zero of the derivative structure.
    /// @param discountFunction            the bond's discount function from the settlement date.
    /// @param finalPeriodDiscountFunction the discount function of a stream whose final period holds settlement.
    /// @param discountTo                  the date each cashflow is discounted to.
    /// @param lifeDayCount                the day count of the average life.
    /// @return An analysis of the present value.
    static PVAnalysis<DerivativeStructure> presentValueFromCashflows(final CashflowSchedule cashflows,
            final LocalDate tradeDate, final LocalDate settleDate, final List<EmbeddedOption> options,
            final OptionConvention optionConvention, final Scenario scenario, final DerivativeStructure zero,
            final BiFunction<LocalDate, LocalDate, DerivativeStructure> discountFunction,
            final BiFunction<LocalDate, LocalDate, DerivativeStructure> finalPeriodDiscountFunction,
            final Function<Cashflow, LocalDate> discountTo, final DayCount lifeDayCount) {
        return walk(Algebras.DERIVATIVE_STRUCTURE, zero, cashflows, settleDate,
                evaluations(options, tradeDate, optionConvention), optionConvention, scenario, discountFunction,
                finalPeriodDiscountFunction, discountTo, lifeDayCount);
    }

    /// Calculate the present value of the cashflows remaining after the settlement date, discounted to the settlement
    /// date with one discount function, to their payment dates, without considering any embedded options. The
    /// average life is measured on Actual/365 Fixed.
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
        return presentValueToMaturity(cashflows, tradeDate, settleDate, scenario, discountFactor, discountFactor,
                Cashflow::getDate, DEFAULT_LIFE_DAY_COUNT);
    }

    /// Calculate the present value of the cashflows remaining after the settlement date, discounted to the settlement
    /// date, without considering any embedded options. The cashflows are one stream, to maturity: discounted with the
    /// final-period function when settlement lies in its final period, as the class description says, and otherwise
    /// with the bond's.
    ///
    /// The redemption date of the analysis is the date of the schedule's last principal payment. For a schedule with
    /// no principal payment it is the schedule's last cashflow date, and for an empty schedule the settlement date;
    /// no principal payment is added to the present value for them. The trade date does not change the result.
    ///
    /// @param cashflows                   the cashflows to value.
    /// @param tradeDate                   the date the bond is traded on, which does not change the result.
    /// @param settleDate                  the settlement date to discount the cashflows to.
    /// @param scenario                    the market scenario to use to value uncertain cashflows.
    /// @param discountFactor              the bond's discount function from the settlement date.
    /// @param finalPeriodDiscountFactor   the discount function when settlement lies in the final period.
    /// @param discountTo                  the date each cashflow is discounted to, such as
    ///                                    `Cashflow::getScheduledDate` or `Cashflow::getDate`.
    /// @param lifeDayCount                the day count of the average life.
    /// @return An analysis of the present value.
    /// @throws NullPointerException if an argument is `null`.
    public static PVAnalysis<Double> presentValueToMaturity(final CashflowSchedule cashflows,
            final LocalDate tradeDate, final LocalDate settleDate, final Scenario scenario,
            final BiFunction<LocalDate, LocalDate, Double> discountFactor,
            final BiFunction<LocalDate, LocalDate, Double> finalPeriodDiscountFactor,
            final Function<Cashflow, LocalDate> discountTo, final DayCount lifeDayCount) {
        Objects.requireNonNull(cashflows, "cashflows");
        Objects.requireNonNull(tradeDate, "tradeDate");
        Objects.requireNonNull(settleDate, "settleDate");
        return walk(Algebras.DOUBLE, 0.0, cashflows, settleDate, List.of(), OptionConventions.ALL_NEVER,
                Objects.requireNonNull(scenario, "scenario"), Objects.requireNonNull(discountFactor, "discountFactor"),
                Objects.requireNonNull(finalPeriodDiscountFactor, "finalPeriodDiscountFactor"),
                Objects.requireNonNull(discountTo, "discountTo"),
                Objects.requireNonNull(lifeDayCount, "lifeDayCount"));
    }

    /// The walk over the given exercise evaluations with one discount function for every stream, to the payment
    /// dates, with the average life on Actual/365 Fixed. The cashflows are the remaining ones, and the notional is
    /// not used: the notional of each cashflow is the notional outstanding before it.
    ///
    /// @param <N>                the numeric type.
    /// @param algebra            the algebra of the numeric type.
    /// @param zero               the zero of the numeric type.
    /// @param remainingCashflows the cashflows remaining at settlement.
    /// @param notional           not used.
    /// @param tradeDate          not used: the evaluations are given.
    /// @param settleDate         the settlement date.
    /// @param optionEvals        the exercise evaluations, in increasing date order.
    /// @param optionConvention   the option convention.
    /// @param scenario           the market scenario.
    /// @param discountFunction   the discount function from the settlement date.
    /// @return An analysis of the present value.
    static <N> PVAnalysis<N> presentValueToOptionExercise(final Algebra<N> algebra, final N zero,
            final CashflowSchedule remainingCashflows, final double notional, final LocalDate tradeDate,
            final LocalDate settleDate, final List<EmbeddedOptionEval> optionEvals,
            final OptionConvention optionConvention, final Scenario scenario,
            final BiFunction<LocalDate, LocalDate, N> discountFunction) {
        return walk(algebra, zero, remainingCashflows, settleDate, optionEvals, optionConvention, scenario,
                discountFunction, discountFunction, Cashflow::getDate, DEFAULT_LIFE_DAY_COUNT);
    }

    /// The remaining exercise evaluations under the convention, in increasing date order.
    private static List<EmbeddedOptionEval> evaluations(final List<EmbeddedOption> options,
            final LocalDate tradeDate, final OptionConvention optionConvention) {
        return EmbeddedOption.remainingEvaluations(options, tradeDate, optionConvention);
    }

    /// The walk of the class description.
    private static <N> PVAnalysis<N> walk(final Algebra<N> algebra, final N zero, final CashflowSchedule cashflows,
            final LocalDate settleDate, final List<EmbeddedOptionEval> allEvals,
            final OptionConvention optionConvention, final Scenario scenario,
            final BiFunction<LocalDate, LocalDate, N> discountFunction,
            final BiFunction<LocalDate, LocalDate, N> finalPeriodDiscountFunction,
            final Function<Cashflow, LocalDate> discountTo, final DayCount lifeDayCount) {

        // The cashflows the buyer receives (a cashflow scheduled on the settlement date is the seller's), with the
        // notional left after the principal paid on or before it.
        final CashflowSchedule remaining = cashflows.remaining(settleDate, scenario);

        // The maturity stream's redemption: the last principal payment, else the schedule's last day, else the
        // settle date.
        final Optional<PrincipalPayment> finalRedemption = cashflows.finalRedemption();
        final LocalDate redemptionDate = finalRedemption
            .map(Cashflow::getDate)
            .orElseGet(() -> cashflows.maxDate().orElse(settleDate));

        final Optional<LocalDate> lastDate = remaining.maxDate();
        final List<EmbeddedOptionEval> evals = lastDate.isEmpty() ? List.of() : allEvals.stream()
            .filter(e -> e.getDate().isAfter(settleDate) && !e.getDate().isAfter(lastDate.get()))
            .collect(Collectors.toList());
        if (remaining.isEmpty() && !allEvals.isEmpty()) {
            return new PVAnalysis<>(zero, settleDate, 0.0, 0.0);
        }

        final Walk<N> walk = new Walk<>(algebra, zero, cashflows, remaining, settleDate, optionConvention, scenario,
                discountFunction, finalPeriodDiscountFunction, discountTo, lifeDayCount);
        final LocalDate maturityKey = finalRedemption.map(Cashflow::getScheduledDate).orElse(redemptionDate);
        walk.mainDiscount = streamDiscount(cashflows, maturityKey, settleDate, discountFunction,
                finalPeriodDiscountFunction);
        walk.redemptionDate = redemptionDate;
        // No redemption is left when nothing remains (the class description of PVAnalysis#getRedemptionPrice).
        walk.redemptionPrice = remaining.isEmpty() ? 0.0 : finalRedemption
            .map(cf -> redemptionPrice(cf, scenario, walk.originalNotional))
            .orElse(0.0);

        for (final EmbeddedOptionEval eval : Views.reverseList(evals)) {
            // The continuation's cashflows scheduled from the exercise date on, the coupon on it among them.
            walk.valueFrom(eval.getDate());
            walk.exercise(eval);
        }
        // The cashflows scheduled before the first exercise date.
        walk.valueRest();
        return walk.analysis();
    }

    /// The notional outstanding on a date: before the principal payments scheduled on it, after those scheduled
    /// before it. The cashflows are read in the order of their scheduled dates.
    private static double notionalAt(final CashflowSchedule remaining, final int[] order,
            final double[] notionalBefore, final LocalDate date, final double notionalAfterAll) {
        for (final int i : order) {
            if (!remaining.get(i).getScheduledDate().isBefore(date)) {
                return notionalBefore[i];
            }
        }
        return notionalAfterAll;
    }

    /// The price of a principal payment that redeems the bond, for the original notional: its cash per unit of the
    /// notional it redeems, times the original notional.
    private static double redemptionPrice(final Cashflow redemption, final Scenario scenario,
            final double originalNotional) {
        final double redeemed = redemption.getNotionalAmount(scenario, originalNotional);
        return redeemed > 0.0 ? redemption.getCashAmount(scenario, originalNotional) / redeemed * originalNotional
                : 0.0;
    }

    /// The discount function of the stream redeemed on a date: the final-period function when settlement lies in the
    /// stream's final period, the accrual period of a coupon with start &lt; date &le; end, that is when start &le;
    /// settlement &lt; end; otherwise the bond's.
    private static <N> BiFunction<LocalDate, LocalDate, N> streamDiscount(final CashflowSchedule cashflows,
            final LocalDate redemptionDate, final LocalDate settleDate,
            final BiFunction<LocalDate, LocalDate, N> discountFunction,
            final BiFunction<LocalDate, LocalDate, N> finalPeriodDiscountFunction) {
        for (final Cashflow cf : cashflows) {
            if (cf instanceof InterestPayment ip) {
                final LocalDate start = ip.getAccrualStartDate();
                final LocalDate end = ip.getAccrualEndDate();
                if (start.isBefore(redemptionDate) && !end.isBefore(redemptionDate)) {
                    return !start.isAfter(settleDate) && end.isAfter(settleDate)
                            ? finalPeriodDiscountFunction : discountFunction;
                }
            }
        }
        return discountFunction;
    }

    /// The state of one walk: the value so far, its average life's sums, the stream it discounts with and its
    /// redemption. Mutable, and used by one walk only.
    private static final class Walk<N> {

        private final Algebra<N> algebra;
        private final CashflowSchedule cashflows;
        private final CashflowSchedule remaining;
        private final LocalDate settleDate;
        private final OptionConvention optionConvention;
        private final Scenario scenario;
        private final BiFunction<LocalDate, LocalDate, N> discountFunction;
        private final BiFunction<LocalDate, LocalDate, N> finalPeriodDiscountFunction;
        private final Function<Cashflow, LocalDate> discountTo;
        private final DayCount lifeDayCount;
        private final double originalNotional;
        private final int size;
        private final int[] order;
        // The notional outstanding before each remaining cashflow, from the principal payments that precede it in
        // the order of their scheduled dates (#50).
        private final double[] notionalBefore;
        private final double notionalAfterAll;
        // Which remaining cashflows the value holds so far: a cashflow belongs to the streams by its scheduled date
        // (T-0027), so a coupon scheduled before a redemption date and paid on or after it is common to both
        // branches.
        private final boolean[] valued;
        private BiFunction<LocalDate, LocalDate, N> mainDiscount;
        private LocalDate redemptionDate;
        private double redemptionPrice;
        private N value;
        private double lifeWeighted;
        private double lifePrincipal;

        Walk(final Algebra<N> algebraArg, final N zero, final CashflowSchedule cashflowsArg,
                final CashflowSchedule remainingArg, final LocalDate settleDateArg,
                final OptionConvention optionConventionArg, final Scenario scenarioArg,
                final BiFunction<LocalDate, LocalDate, N> discountFunctionArg,
                final BiFunction<LocalDate, LocalDate, N> finalPeriodDiscountFunctionArg,
                final Function<Cashflow, LocalDate> discountToArg, final DayCount lifeDayCountArg) {
            this.algebra = algebraArg;
            this.cashflows = cashflowsArg;
            this.remaining = remainingArg;
            this.settleDate = settleDateArg;
            this.optionConvention = optionConventionArg;
            this.scenario = scenarioArg;
            this.discountFunction = discountFunctionArg;
            this.finalPeriodDiscountFunction = finalPeriodDiscountFunctionArg;
            this.discountTo = discountToArg;
            this.lifeDayCount = lifeDayCountArg;
            this.originalNotional = cashflowsArg.getOriginalNotional();
            this.size = remainingArg.size();
            this.order = CashflowCalculations.scheduledOrder(remainingArg);
            this.notionalBefore = new double[size];
            double running = remainingArg.getOriginalNotional();
            for (final int i : order) {
                final Cashflow cf = remainingArg.get(i);
                notionalBefore[i] = running;
                if (cf.isPrincipal()) {
                    running -= cf.getNotionalAmount(scenarioArg, running);
                }
            }
            this.notionalAfterAll = running;
            this.valued = new boolean[size];
            this.mainDiscount = discountFunctionArg;
            this.redemptionDate = settleDateArg;
            this.value = zero;
        }

        /// Adds the cashflows not yet valued that are scheduled on or after a date, from the last.
        void valueFrom(final LocalDate date) {
            for (int i = size - 1; i >= 0; i--) {
                if (!valued[i] && !remaining.get(i).getScheduledDate().isBefore(date)) {
                    add(i);
                }
            }
        }

        /// Adds every cashflow not yet valued, from the last.
        void valueRest() {
            for (int i = size - 1; i >= 0; i--) {
                if (!valued[i]) {
                    add(i);
                }
            }
        }

        /// Exercises an option on its date where the convention, or its certainty, says so: the value so far, which
        /// is the continuation's, is replaced by the exercise's, in full or in the share of the notional redeemed.
        void exercise(final EmbeddedOptionEval eval) {
            final LocalDate exerciseDate = eval.getDate();
            final double notionalLeft = notionalAt(remaining, order, notionalBefore, exerciseDate, notionalAfterAll);
            if (notionalLeft <= 0.0) {
                return;
            }

            final EmbeddedOption option = eval.getOption();
            final ExerciseStrategy strategy = optionConvention.getStrategyForOption(option);
            final BiFunction<LocalDate, LocalDate, N> exerciseDiscount = streamDiscount(cashflows, exerciseDate,
                    settleDate, discountFunction, finalPeriodDiscountFunction);
            final N exerciseFactor = exerciseDiscount.apply(settleDate, exerciseDate);
            final double interestAtExercise = CashflowCalculations.interestAtRedemption(remaining, exerciseDate,
                    notionalLeft, scenario);

            // A certain redemption is exercised on its date under every convention (F-006 design section 3.5).
            final double valueAtExercise = algebra.asDouble(value) / algebra.asDouble(exerciseFactor)
                    - interestAtExercise;
            if (!option.isCertain()
                    && !option.isExercised(valueAtExercise, strategy, originalNotional, notionalLeft, scenario)) {
                return;
            }

            final Cashflow exerciseCashflow = option.getCashflowOnExercise(exerciseDate, strategy, originalNotional,
                    notionalLeft, scenario);
            final double redeemed = option.isFullRedemption() ? notionalLeft
                    : exerciseCashflow.isPrincipal()
                        ? Math.min(exerciseCashflow.getNotionalAmount(scenario, notionalLeft), notionalLeft) : 0.0;
            final double share = redeemed / notionalLeft;
            final double exercisePayment = exerciseCashflow.getCashAmount(scenario, notionalLeft)
                    + share * interestAtExercise;
            final N exerciseValue = algebra.multiply(exerciseFactor, exercisePayment);
            final double years = lifeDayCount.yearFraction(settleDate, exerciseDate);

            if (option.isFullRedemption()) {
                value = exerciseValue;
                mainDiscount = exerciseDiscount;
                redemptionDate = exerciseCashflow.getDate();
                redemptionPrice = exerciseCashflow.getCashAmount(scenario, notionalLeft) / notionalLeft
                        * originalNotional;
                lifeWeighted = redeemed * years;
                lifePrincipal = redeemed;
            } else {
                value = algebra.add(algebra.multiply(value, 1.0 - share), exerciseValue);
                lifeWeighted = lifeWeighted * (1.0 - share) + redeemed * years;
                lifePrincipal = lifePrincipal * (1.0 - share) + redeemed;
            }
        }

        /// The analysis of the value, its redemption and its average life.
        PVAnalysis<N> analysis() {
            final double averageLife = lifePrincipal > 0.0 ? lifeWeighted / lifePrincipal : 0.0;
            return new PVAnalysis<>(value, redemptionDate, redemptionPrice, averageLife);
        }

        /// Adds a remaining cashflow, discounted on the main stream, to the value, and its principal to the life.
        private void add(final int i) {
            final Cashflow cf = remaining.get(i);
            value = algebra.add(value, algebra.multiply(mainDiscount.apply(settleDate, discountTo.apply(cf)),
                    cf.getCashAmount(scenario, notionalBefore[i])));
            if (cf.isPrincipal()) {
                final double redeemed = cf.getNotionalAmount(scenario, notionalBefore[i]);
                lifeWeighted += redeemed * lifeDayCount.yearFraction(settleDate, cf.getDate());
                lifePrincipal += redeemed;
            }
            valued[i] = true;
        }
    }
}
