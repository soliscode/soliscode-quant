/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import java.util.stream.IntStream;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.jspecify.annotations.Nullable;

import com.soliscode.common.collection.view.Views;
import com.soliscode.quant.calc.CashflowPresentValueCalculations.PVAnalysis;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.market.MarketConvention.FinalPeriodStart;
import com.soliscode.quant.math.BrentRootSolver;
import com.soliscode.quant.math.DifferentiableFunction;
import com.soliscode.quant.math.NewtonRaphsonWithBisectionSolver;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.math.solver.SolverException;
import com.soliscode.quant.math.solver.SolverMethod;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedOptionEval;
import com.soliscode.quant.option.ExerciseStrategy;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCount;

/// The walk of the present value with options (F-006 design section 2; [CashflowPresentValueCalculations]),
/// compiled once into arrays and evaluated for any rate or spread (F-001 requirements R-36, design sections 5 and
/// 14.1). It is the one calculation of the present value: the present value, yield and z-spread methods of this
/// package, and the engine's primitive path, all run on it.
///
/// ## The compile step
///
/// [#compile] and [#compileDiscountBond] read every date and amount of the walk once:
/// - the **slots**, each date something is discounted to: each remaining cash flow's date discounted to, then each
///   exercise date in the walk. A [Discounting] gives the discount factor from settlement to a slot;
/// - the **cash flows** the buyer receives, in the schedule's order: their amounts on the notional outstanding before
///   each (a floating amount read from the scenario here), and for a principal payment the notional it redeems and
///   its years from settlement to its payment date on the life's day count;
/// - the **order of the walk**: at each exercise date from the last back, the cash flows not yet added that are
///   scheduled on or after it, from the last index down, then the rest. Which those are depends on dates alone, never
///   on an exercise decision, so it is one array of indices with the index where each date's additions start;
/// - **each exercise date**, from the last back: its option and strategy, the notional left there, its slot, whether
///   its stream is discounted with the final-period basis, the interest it pays at redemption, and its years on the
///   life's day count, and its scale, which multiplies the exercise price (F-002 design section 5), 1 by default. The
///   cash flow an exercise pays is read in the evaluation, where the option is exercised;
/// - the **maturity stream**: whether it is discounted with the final-period basis, and its redemption's date and
///   price.
///
/// - the **tail** of a perpetual stream, where a [Cycle] is given (F-002 design section 6): two more slots, the
///   cycle's start and end, and the cash flows scheduled in it, which repeat without end after its last.
///
/// ## The evaluation step
///
/// One walk over the arrays, in the order and with the arithmetic of the walk it replaces, so that a present value
/// is bit for bit what that walk gave. It has three forms: the value ([#presentValue(Discounting, double)]); the
/// value with its first derivative in the same pass ([#presentValue(Discounting, double, double[])]), for Newton;
/// and an analysis ([#analysis], [#derivativeAnalysis]), which also records the redemption, the average life and
/// each slot's weight. Once its decisions are made, the walk is linear in the discount factors, so its value is the
/// sum over the slots of a weight times the slot's factor; the `DerivativeStructure` of an analysis is that sum over
/// the discounting's `DerivativeStructure` factors, and its value the `double` walk's. The tail is not linear in them,
/// so an analysis keeps the share of it that is left and adds it by its own closed form.
///
/// The tail is worth C/(g - 1), C being the present value of the cycle's cash flows and g = D(start)/D(end) the growth
/// over the cycle: the sum of C/g + C/g^2 + ... Where g is not above 1 the sum has no finite value, and the walk's is
/// infinite, with the repeated payments' sign, unless they pay nothing or an option redeems the stream before it.
///
/// The compiled form is immutable, and safe to share between threads; it holds the options, the strategies and the
/// scenario it was compiled with, and asks them for the exercise decisions as the walk does.
///
/// @see CashflowPresentValueCalculations
public final class CompiledCashflows {

    // The search for the lowest yield or spread at which a perpetual stream has a finite value.
    private static final double EDGE_STEP = 0.01;
    private static final double EDGE_LIMIT = 1e6;
    private static final int EDGE_BISECTIONS = 60;

    private final LocalDate settleDate;
    private final Scenario scenario;
    private final DayCount lifeDayCount;
    private final double sign;
    private final double originalNotional;
    private final double notionalScale;
    private final boolean discountBond;
    // Nothing left to walk: the walk's result is a value of zero at the settlement date.
    private final boolean settled;
    private final LocalDate[] slotDates;
    private final int flows;
    private final double[] amounts;
    private final boolean[] principal;
    private final double[] redeemed;
    private final double[] lifeYears;
    private final LocalDate[] paymentDates;
    private final int[] addOrder;
    private final int[] stepEnd;
    private final int exercises;
    private final EmbeddedOption[] options;
    private final ExerciseStrategy[] strategies;
    private final LocalDate[] exerciseDates;
    private final boolean[] skipped;
    private final double[] notionalLeft;
    private final boolean[] exerciseFinal;
    private final double[] interestAtExercise;
    private final double[] exerciseLifeYears;
    private final double[] exerciseScales;
    private final boolean mainFinal;
    private final LocalDate redemptionDate;
    private final double redemptionPrice;
    // What follows a perpetual stream's last cash flow; null for a stream that ends.
    private final @Nullable CycleTail tail;

    private CompiledCashflows(final Compiler compiler) {
        this.settleDate = compiler.settleDate;
        this.scenario = compiler.scenario;
        this.lifeDayCount = compiler.lifeDayCount;
        this.sign = compiler.sign;
        this.originalNotional = compiler.originalNotional;
        this.notionalScale = compiler.notionalScale;
        this.discountBond = compiler.discountBond;
        this.settled = compiler.settled;
        this.flows = compiler.flows;
        this.exercises = compiler.exercises;
        this.slotDates = compiler.slotDates;
        this.amounts = compiler.amounts;
        this.principal = compiler.principal;
        this.redeemed = compiler.redeemed;
        this.lifeYears = compiler.lifeYears;
        this.paymentDates = compiler.paymentDates;
        this.addOrder = compiler.addOrder;
        this.stepEnd = compiler.stepEnd;
        this.options = compiler.options;
        this.strategies = compiler.strategies;
        this.exerciseDates = compiler.exerciseDates;
        this.skipped = compiler.skipped;
        this.notionalLeft = compiler.notionalLeft;
        this.exerciseFinal = compiler.exerciseFinal;
        this.interestAtExercise = compiler.interestAtExercise;
        this.exerciseLifeYears = compiler.exerciseLifeYears;
        this.exerciseScales = compiler.exerciseScales;
        this.mainFinal = compiler.mainFinal;
        this.redemptionDate = compiler.redemptionDate;
        this.redemptionPrice = compiler.redemptionPrice;
        this.tail = compiler.cycleFlows.length == 0 ? null : new CycleTail(compiler.cycleFlows, compiler.amounts,
                compiler.slotDates.length - 1, compiler.sign);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // The compile step
    // ----------------------------------------------------------------------------------------------------------------

    /// Compiles the walk of a cash-flow schedule, with the exercise dates that [EmbeddedOption#remainingEvaluations]
    /// gives on the trade date under the convention.
    ///
    /// @param cashflows        the bond's cash flows.
    /// @param tradeDate        the trade date, which decides the options remaining.
    /// @param settleDate       the settlement date.
    /// @param embeddedOptions  the embedded options.
    /// @param optionConvention the option convention.
    /// @param scenario         the scenario that floating amounts are read from.
    /// @param discountTo       the date each cash flow is discounted to.
    /// @param periodDates      the dates that bound the streams' final periods, in increasing order, or empty to read
    ///                         them from the coupons' accrual periods, as the walk does for a coupon schedule.
    /// @param lifeDayCount     the day count of the average life.
    /// @return the compiled walk.
    /// @throws NullPointerException if an argument is `null`.
    public static CompiledCashflows compile(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final List<EmbeddedOption> embeddedOptions,
            final OptionConvention optionConvention, final Scenario scenario,
            final Function<Cashflow, LocalDate> discountTo, final List<LocalDate> periodDates,
            final DayCount lifeDayCount) {
        return compile(cashflows, tradeDate, settleDate, embeddedOptions, optionConvention, scenario, discountTo,
                periodDates, lifeDayCount, FinalPeriodStart.LAST_REGULAR_DATE, date -> 1.0, 1.0, null);
    }

    /// Compiles the walk of a cash-flow schedule that ends, as the method above does, with the rule for a stream's
    /// final period and a scale of the exercise prices (F-002 design section 5).
    ///
    /// @param cashflows        the bond's cash flows.
    /// @param tradeDate        the trade date, which decides the options remaining.
    /// @param settleDate       the settlement date.
    /// @param embeddedOptions  the embedded options.
    /// @param optionConvention the option convention.
    /// @param scenario         the scenario that floating amounts are read from.
    /// @param discountTo       the date each cash flow is discounted to.
    /// @param periodDates      the dates that bound the streams' final periods, or empty, as the method above says.
    ///                         They are not read with [FinalPeriodStart#ONE_PAYMENT_DATE_REMAINS].
    /// @param lifeDayCount     the day count of the average life.
    /// @param finalPeriodStart when a stream is in its final period.
    /// @param exerciseScale    what an exercise price is multiplied by on an exercise date. It is asked once for each
    ///                         exercise date in the walk that has notional left.
    /// @param notionalScale    what a notional of the walk is multiplied by when an option is asked, and its answer
    ///                         divided by.
    /// @return the compiled walk.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `exerciseScale` if it is not positive and finite on a date, or
    ///         `notionalScale` if it is not positive and finite.
    public static CompiledCashflows compile(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final List<EmbeddedOption> embeddedOptions,
            final OptionConvention optionConvention, final Scenario scenario,
            final Function<Cashflow, LocalDate> discountTo, final List<LocalDate> periodDates,
            final DayCount lifeDayCount, final FinalPeriodStart finalPeriodStart,
            final ToDoubleFunction<LocalDate> exerciseScale, final double notionalScale) {
        return compile(cashflows, tradeDate, settleDate, embeddedOptions, optionConvention, scenario, discountTo,
                periodDates, lifeDayCount, finalPeriodStart, exerciseScale, notionalScale, null);
    }

    /// Compiles the walk of a cash-flow schedule as the method above does, with the cycle that a perpetual stream
    /// repeats (F-002 design section 6).
    ///
    /// @param cashflows        the bond's cash flows.
    /// @param tradeDate        the trade date, which decides the options remaining.
    /// @param settleDate       the settlement date.
    /// @param embeddedOptions  the embedded options.
    /// @param optionConvention the option convention.
    /// @param scenario         the scenario that floating amounts are read from.
    /// @param discountTo       the date each cash flow is discounted to.
    /// @param periodDates      the dates that bound the streams' final periods, or empty, as the method above says.
    ///                         They are not read with [FinalPeriodStart#ONE_PAYMENT_DATE_REMAINS].
    /// @param lifeDayCount     the day count of the average life.
    /// @param finalPeriodStart when a stream is in its final period.
    /// @param exerciseScale    what an exercise price is multiplied by on an exercise date. It is asked once for each
    ///                         exercise date in the walk that has notional left.
    /// @param notionalScale    what a notional of the walk is multiplied by when an option is asked, and its answer
    ///                         divided by.
    /// @param cycle            the cycle whose cash flows repeat without end after the last, or `null` for a stream
    ///                         that ends.
    /// @return the compiled walk.
    /// @throws NullPointerException if another argument is `null`.
    /// @throws IllegalArgumentException naming `exerciseScale` if it is not positive and finite on a date,
    ///         `notionalScale` if it is not positive and finite, `settleDate` if it is not before the cycle's start or
    ///         a coupon of the cycle is ex-coupon on it, `options` as [Cycle#checkExercise] refuses one, or
    ///         `cashflows` as [Cycle#check] refuses them.
    public static CompiledCashflows compile(final CashflowSchedule cashflows, final LocalDate tradeDate,
            final LocalDate settleDate, final List<EmbeddedOption> embeddedOptions,
            final OptionConvention optionConvention, final Scenario scenario,
            final Function<Cashflow, LocalDate> discountTo, final List<LocalDate> periodDates,
            final DayCount lifeDayCount, final FinalPeriodStart finalPeriodStart,
            final ToDoubleFunction<LocalDate> exerciseScale, final double notionalScale,
            final @Nullable Cycle cycle) {
        Objects.requireNonNull(tradeDate, "tradeDate");
        return compile(cashflows, settleDate,
                EmbeddedOption.remainingEvaluations(Objects.requireNonNull(embeddedOptions, "options"), tradeDate,
                        Objects.requireNonNull(optionConvention, "optionConvention")),
                optionConvention, scenario, discountTo, periodDates, lifeDayCount, finalPeriodStart, exerciseScale,
                notionalScale, cycle);
    }

    /// Compiles the walk of a cash-flow schedule over the exercise evaluations given.
    ///
    /// @param cashflows        the bond's cash flows.
    /// @param settleDate       the settlement date.
    /// @param evaluations      the exercise evaluations, in increasing date order.
    /// @param optionConvention the option convention.
    /// @param scenario         the scenario that floating amounts are read from.
    /// @param discountTo       the date each cash flow is discounted to.
    /// @param periodDates      the dates that bound the streams' final periods, or empty, as [#compile] says.
    /// @param lifeDayCount     the day count of the average life.
    /// @return the compiled walk.
    /// @throws NullPointerException if an argument is `null`.
    public static CompiledCashflows compile(final CashflowSchedule cashflows, final LocalDate settleDate,
            final List<EmbeddedOptionEval> evaluations, final OptionConvention optionConvention,
            final Scenario scenario, final Function<Cashflow, LocalDate> discountTo,
            final List<LocalDate> periodDates, final DayCount lifeDayCount) {
        return compile(cashflows, settleDate, evaluations, optionConvention, scenario, discountTo, periodDates,
                lifeDayCount, FinalPeriodStart.LAST_REGULAR_DATE, date -> 1.0, 1.0, null);
    }

    private static CompiledCashflows compile(final CashflowSchedule cashflows, final LocalDate settleDate,
            final List<EmbeddedOptionEval> evaluations, final OptionConvention optionConvention,
            final Scenario scenario, final Function<Cashflow, LocalDate> discountTo,
            final List<LocalDate> periodDates, final DayCount lifeDayCount, final FinalPeriodStart finalPeriodStart,
            final ToDoubleFunction<LocalDate> exerciseScale, final double notionalScale,
            final @Nullable Cycle cycle) {
        final Compiler compiler = new Compiler(Objects.requireNonNull(settleDate, "settleDate"),
                Objects.requireNonNull(scenario, "scenario"), Objects.requireNonNull(lifeDayCount, "lifeDayCount"),
                Objects.requireNonNull(periodDates, "periodDates"), false,
                Objects.requireNonNull(finalPeriodStart, "finalPeriodStart"),
                Objects.requireNonNull(exerciseScale, "exerciseScale"), notionalScale);
        compiler.schedule(Objects.requireNonNull(cashflows, "cashflows"),
                Objects.requireNonNull(evaluations, "evaluations"),
                Objects.requireNonNull(optionConvention, "optionConvention"),
                Objects.requireNonNull(discountTo, "discountTo"), cycle);
        if (cycle != null) {
            compiler.repeat(cashflows, cycle);
        }
        return new CompiledCashflows(compiler);
    }

    /// Compiles the walk of a discount bond, as [DiscountBondYieldCalculations] values one: its redemption at
    /// maturity, of an amount that redeems the notional, and the exercise dates after settlement and not after the
    /// scheduled maturity. Its options read the scenario given, and their amounts are on the notional.
    ///
    /// @param scheduled        the redemption's scheduled date, the maturity.
    /// @param paid             the date it is paid on.
    /// @param discounted       the date it is discounted to.
    /// @param notional         the notional.
    /// @param amount           the amount the redemption pays, the notional at par.
    /// @param tradeDate        the trade date, which decides the options remaining.
    /// @param settleDate       the settlement date.
    /// @param periodDates      the dates that bound the streams' final periods, in increasing order.
    /// @param embeddedOptions  the embedded options.
    /// @param optionConvention the option convention.
    /// @param lifeDayCount     the day count of the average life.
    /// @param scenario         the scenario the options read: the empty one for `DiscountBondYieldCalculations`,
    ///                         which takes none.
    /// @return the compiled walk.
    /// @throws NullPointerException if an argument is `null`.
    public static CompiledCashflows compileDiscountBond(final LocalDate scheduled, final LocalDate paid,
            final LocalDate discounted, final double notional, final double amount, final LocalDate tradeDate,
            final LocalDate settleDate, final List<LocalDate> periodDates, final List<EmbeddedOption> embeddedOptions,
            final OptionConvention optionConvention, final DayCount lifeDayCount, final Scenario scenario) {
        return compileDiscountBond(scheduled, paid, discounted, notional, amount, tradeDate, settleDate, periodDates,
                embeddedOptions, optionConvention, lifeDayCount, scenario, date -> 1.0, 1.0);
    }

    /// Compiles the walk of a discount bond as the method above does, with a scale of the exercise prices (F-002
    /// design section 5).
    ///
    /// @param scheduled        the redemption's scheduled date, the maturity.
    /// @param paid             the date it is paid on.
    /// @param discounted       the date it is discounted to.
    /// @param notional         the notional.
    /// @param amount           the amount the redemption pays, the notional at par.
    /// @param tradeDate        the trade date, which decides the options remaining.
    /// @param settleDate       the settlement date.
    /// @param periodDates      the dates that bound the streams' final periods, in increasing order.
    /// @param embeddedOptions  the embedded options.
    /// @param optionConvention the option convention.
    /// @param lifeDayCount     the day count of the average life.
    /// @param scenario         the scenario the options read.
    /// @param exerciseScale    what an exercise price is multiplied by on an exercise date.
    /// @param notionalScale    what a notional of the walk is multiplied by when an option is asked, and its answer
    ///                         divided by.
    /// @return the compiled walk.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `exerciseScale` if it is not positive and finite on a date, or
    ///         `notionalScale` if it is not positive and finite.
    public static CompiledCashflows compileDiscountBond(final LocalDate scheduled, final LocalDate paid,
            final LocalDate discounted, final double notional, final double amount, final LocalDate tradeDate,
            final LocalDate settleDate, final List<LocalDate> periodDates, final List<EmbeddedOption> embeddedOptions,
            final OptionConvention optionConvention, final DayCount lifeDayCount, final Scenario scenario,
            final ToDoubleFunction<LocalDate> exerciseScale, final double notionalScale) {
        final Compiler compiler = new Compiler(Objects.requireNonNull(settleDate, "settleDate"),
                Objects.requireNonNull(scenario, "scenario"),
                Objects.requireNonNull(lifeDayCount, "lifeDayCount"),
                Objects.requireNonNull(periodDates, "periodDates"), true, FinalPeriodStart.LAST_REGULAR_DATE,
                Objects.requireNonNull(exerciseScale, "exerciseScale"), notionalScale);
        compiler.discountBond(Objects.requireNonNull(scheduled, "scheduled"), Objects.requireNonNull(paid, "paid"),
                Objects.requireNonNull(discounted, "discounted"), notional, amount,
                EmbeddedOption.remainingEvaluations(Objects.requireNonNull(embeddedOptions, "options"),
                        Objects.requireNonNull(tradeDate, "tradeDate"),
                        Objects.requireNonNull(optionConvention, "optionConvention")),
                optionConvention);
        return new CompiledCashflows(compiler);
    }

    /// The part of a perpetual stream that repeats without end: the cash flows scheduled after its start and up to its
    /// end, which is the last date of the stream.
    ///
    /// @param start the scheduled date after which it starts.
    /// @param end   the last scheduled date.
    public record Cycle(LocalDate start, LocalDate end) {

        /// Checks the dates.
        ///
        /// @param start the scheduled date after which it starts.
        /// @param end   the last scheduled date.
        /// @throws NullPointerException if an argument is `null`.
        /// @throws IllegalArgumentException if `end` is not after `start`.
        public Cycle {
            Objects.requireNonNull(start, "start");
            if (!Objects.requireNonNull(end, "end").isAfter(start)) {
                throw new IllegalArgumentException("end " + end + " must be after start " + start);
            }
        }

        /// Returns whether a date is in the cycle.
        ///
        /// @param date a scheduled date.
        /// @return `true` if it is after the start and not after the end.
        public boolean holds(final LocalDate date) {
            return date.isAfter(start) && !date.isAfter(end);
        }

        /// Refuses the yield basis of a perpetual stream whose payments it does not add up to a geometric series
        /// (F-002 design section 6). Its final-period basis is not asked: settlement is before the last cycle, so only
        /// a stream that an option redeems reaches it.
        ///
        /// @param yieldBasis the basis.
        /// @throws NullPointerException if `yieldBasis` is `null`.
        /// @throws IllegalArgumentException naming `yieldBasis` if its compounding is not geometric
        ///         ([com.soliscode.quant.rate.Compounding#isGeometric()]).
        public static void checkBasis(final InterestRateBasis yieldBasis) {
            if (!Objects.requireNonNull(yieldBasis, "yieldBasis").getCompounding().isGeometric()) {
                throw new IllegalArgumentException("yieldBasis: a perpetual instrument has no yield on "
                        + yieldBasis.getCompounding().name() + " compounding, whose discount factors do not repeat "
                        + "from one cycle of its payments to the next");
            }
        }

        /// Refuses an exercise after the last date that a cash flow of a perpetual stream is scheduled on. The coupon
        /// that accrues then is in the tail alone, so the interest that a redemption pays with it is not known.
        ///
        /// @param exercised the last date an option can be exercised.
        /// @param cashflows the cash flows.
        /// @throws IllegalArgumentException naming `options` if it is after that date.
        public static void checkExercise(final LocalDate exercised, final CashflowSchedule cashflows) {
            if (cashflows.stream().allMatch(cashflow -> cashflow.getScheduledDate().isBefore(exercised))) {
                throw new IllegalArgumentException("options: one can be exercised on " + exercised
                        + ", after the last cash flow given of a perpetual instrument");
            }
        }

        /// Refuses cash flows that the cycle does not end: with none scheduled in it, one after it, or principal in it,
        /// which would be repaid without end.
        ///
        /// @param cashflows the cash flows.
        /// @param name      the argument that the refusal names.
        /// @throws IllegalArgumentException if they are such.
        public void check(final CashflowSchedule cashflows, final String name) {
            boolean empty = true;
            for (final Cashflow cashflow : cashflows) {
                final LocalDate date = cashflow.getScheduledDate();
                if (date.isAfter(end)) {
                    throw new IllegalArgumentException(name + ": a cash flow is scheduled on " + date
                            + ", after the cycle that repeats without end, which ends on " + end);
                }
                if (holds(date)) {
                    empty = false;
                    if (cashflow.isPrincipal()) {
                        throw new IllegalArgumentException(name + ": principal is paid on " + date
                                + ", in the cycle that repeats without end from " + start);
                    }
                }
            }
            if (empty) {
                throw new IllegalArgumentException(name + ": no cash flow is scheduled after " + start + " and up to "
                        + end + ", so nothing repeats");
            }
        }
    }

    // ----------------------------------------------------------------------------------------------------------------
    // What was compiled
    // ----------------------------------------------------------------------------------------------------------------

    /// Returns the settlement date, which every slot is discounted from.
    ///
    /// @return the settlement date.
    public LocalDate getSettleDate() {
        return settleDate;
    }

    /// Returns the number of slots.
    ///
    /// @return the number of slots.
    public int getSlotCount() {
        return slotDates.length;
    }

    /// Returns the date of a slot.
    ///
    /// @param slot the slot.
    /// @return its date.
    public LocalDate getSlotDate(final int slot) {
        return slotDates[slot];
    }

    /// Returns the number of cash flows the buyer receives, which are the first slots.
    ///
    /// @return the number of cash flows.
    public int getCashflowCount() {
        return flows;
    }

    /// Returns the number of exercise dates in the walk, after settlement, those skipped for want of notional among
    /// them.
    ///
    /// @return the number of exercise dates.
    public int getExerciseCount() {
        return exercises;
    }

    /// Whether the stream is perpetual: whether a cycle of it repeats without end.
    ///
    /// @return `true` if it was compiled with a [Cycle].
    public boolean isPerpetual() {
        return tail != null;
    }

    /// Returns the sign of the notional, which every amount has.
    ///
    /// @return -1 for a negative notional, else 1.
    double getSign() {
        return sign;
    }

    /// Whether the maturity stream is discounted with the final-period basis: whether settlement lies in its final
    /// period.
    ///
    /// @return `true` if the maturity stream's final period holds settlement.
    public boolean isMaturityOnFinalPeriod() {
        return mainFinal;
    }

    // ----------------------------------------------------------------------------------------------------------------
    // The evaluation step
    // ----------------------------------------------------------------------------------------------------------------

    /// Returns the present value at settlement for a value of the discounting's variable.
    ///
    /// @param discounting the discounting, made by this compiled form.
    /// @param x           the yield or spread.
    /// @return the present value.
    public double presentValue(final Discounting discounting, final double x) {
        return walk(discounting, x, null, null);
    }

    /// Returns the present value at settlement for a value of the discounting's variable, and puts its derivative in
    /// that variable in `derivative[0]`, from the discounting's derivative, in the same pass.
    ///
    /// @param discounting the discounting, made by this compiled form, which must have a derivative.
    /// @param x           the yield or spread.
    /// @param derivative  an array of at least one element.
    /// @return the present value.
    /// @throws UnsupportedOperationException if the discounting has no derivative.
    public double presentValue(final Discounting discounting, final double x, final double[] derivative) {
        return walk(discounting, x, Objects.requireNonNull(derivative, "derivative"), null);
    }

    /// Returns an analysis of the present value: the value, the redemption it is to and the average life.
    ///
    /// @param discounting the discounting, made by this compiled form.
    /// @param x           the yield or spread.
    /// @return the analysis.
    public PVAnalysis<Double> analysis(final Discounting discounting, final double x) {
        final Outcome outcome = new Outcome(0);
        final double value = walk(discounting, x, null, outcome);
        return new PVAnalysis<>(value, outcome.date(), outcome.redemptionPrice, outcome.averageLife(),
                outcome.isRedeemed(this));
    }

    /// Returns an analysis of the present value as a `DerivativeStructure` in the discounting's variable: the sum over
    /// the slots of each weight of the walk at `x`'s value times the slot's `DerivativeStructure` factor, with the
    /// value of the `double` walk. The structure has `x`'s factory, so its order and its parameters.
    ///
    /// @param discounting the discounting, made by this compiled form.
    /// @param x           the yield or spread, as a `DerivativeStructure`.
    /// @return the analysis.
    public PVAnalysis<DerivativeStructure> derivativeAnalysis(final Discounting discounting,
            final DerivativeStructure x) {
        final Outcome outcome = new Outcome(slotDates.length);
        final double value = walk(discounting, x.getValue(), null, outcome);
        DerivativeStructure sum = x.getFactory().constant(0.0);
        for (int j = 0; j < slotDates.length; j++) {
            if (outcome.bondWeights[j] != 0.0 && !isNegligible(discounting, j, false, x.getValue())) {
                sum = sum.add(discounting.discountFactor(j, false, x).multiply(outcome.bondWeights[j]));
            }
            if (outcome.finalWeights[j] != 0.0 && !isNegligible(discounting, j, true, x.getValue())) {
                sum = sum.add(discounting.discountFactor(j, true, x).multiply(outcome.finalWeights[j]));
            }
        }
        if (tail != null && outcome.tailShare != 0.0) {
            sum = sum.add(tail.value(discounting, x).multiply(outcome.tailShare));
        }
        // The value is the `double` walk's, the derivatives the sum's.
        final double[] all = sum.getAllDerivatives();
        all[0] = value;
        final DerivativeStructure pv = x.getFactory().build(all);
        return new PVAnalysis<>(pv, outcome.date(), outcome.redemptionPrice, outcome.averageLife(),
                outcome.isRedeemed(this));
    }

    /// Returns the weights of the walk at a value of the variable: for each slot, on the bond's stream and on the
    /// final-period one, the amount that the slot's factor multiplies in the present value. The present value is the
    /// sum of each weight times its factor, but for the tail of a perpetual stream, which is not linear in them and has
    /// no weight here.
    ///
    /// @param discounting the discounting, made by this compiled form.
    /// @param x           the yield or spread.
    /// @return the weights: `[0]` on the bond's stream, `[1]` on the final-period one, each indexed by slot.
    public double[][] weights(final Discounting discounting, final double x) {
        final Outcome outcome = new Outcome(slotDates.length);
        walk(discounting, x, null, outcome);
        return new double[][] {outcome.bondWeights, outcome.finalWeights};
    }

    /// Solves for the value of the discounting's variable at which the present value is a target, as `calc`'s
    /// methods solve (F-001 design section 12.3). The method is the configuration's, by default Newton with
    /// bisection, its derivative from the compiled form in the same pass as the value. Where the discounting has no
    /// closed-form derivative (a caller's `Compounding` without `discountFactorDerivative`), Newton takes it from the
    /// compiled form's `DerivativeStructure`, as `calc`'s methods did before #70 (the user's decision on #70,
    /// 2026-11-22). The solve starts from [BondCalculations#INITIAL_YIELD_GUESS].
    ///
    /// @param discounting the discounting, made by this compiled form.
    /// @param variable    the variable's name, for a failure's message.
    /// @param target      the present value to solve for.
    /// @param config      the solver's configuration; its bounds are the bracket.
    /// @param scratch     the solve's scratch, which the caller does not share with a solve on another thread.
    /// @return the root.
    /// @throws com.soliscode.quant.math.solver.SolverException if the solve does not converge.
    public double solve(final Discounting discounting, final String variable, final double target,
            final SolverConfig config, final Scratch scratch) {
        return solve(discounting, variable, target, config, config.getMethod().orElse(SolverMethod.NEWTON_BISECTION),
                true, scratch);
    }

    /// Solves as the engine's primitive path solves (F-001 design section 14.1), with the method resolved by the
    /// caller, so that a solve by Newton with bisection allocates nothing. The path uses no automatic
    /// differentiation (R-37), so where the discounting has no closed-form derivative it solves by
    /// [SolverMethod#BRENT], whatever the method.
    ///
    /// @param discounting the discounting, made by this compiled form.
    /// @param variable    the variable's name, for a failure's message.
    /// @param target      the present value to solve for.
    /// @param config      the solver's configuration; its bounds are the bracket, and its method is not read.
    /// @param method      the method; [SolverMethod#BRENT] where the discounting has no derivative, whatever this is.
    /// @param scratch     the solve's scratch, which the caller does not share with a solve on another thread.
    /// @return the root.
    /// @throws com.soliscode.quant.math.solver.SolverException if the solve does not converge.
    public double solve(final Discounting discounting, final String variable, final double target,
            final SolverConfig config, final SolverMethod method, final Scratch scratch) {
        return solve(discounting, variable, target, config, method, false, scratch);
    }

    /// The solve: by `BRENT` where asked; by Newton with the closed-form derivative where there is one; otherwise by
    /// Newton through `DerivativeStructure` for `calc`, or by `BRENT` for the primitive path.
    private double solve(final Discounting discounting, final String variable, final double target,
            final SolverConfig config, final SolverMethod method, final boolean differentiate,
            final Scratch scratch) {
        scratch.fellBack = false;
        final double min = lowest(discounting, variable, config);
        if (method == SolverMethod.BRENT) {
            return brent(discounting, variable, target, config, min);
        }
        if (!discounting.hasDerivative()) {
            scratch.fellBack = !differentiate;
            return withoutClosedForm(discounting, variable, target, config, min, differentiate);
        }
        scratch.set(this, discounting, target);
        boolean noDerivative = false;
        try {
            return NewtonRaphsonWithBisectionSolver.solve(variable, scratch, config, min,
                    config.getMaxValue(), BondCalculations.INITIAL_YIELD_GUESS, scratch.derivative);
        } catch (final NoDerivativeException e) {
            // An override that delegates to a compounding without the derivative, say, has none after all. Only the
            // derivative's refusal is caught: one from the value path propagates.
            noDerivative = true;
        } finally {
            scratch.clear();
        }
        scratch.fellBack = noDerivative && !differentiate;
        return withoutClosedForm(discounting, variable, target, config, min, differentiate);
    }

    /// A solve whose discounting has no closed-form derivative: Newton through `DerivativeStructure` of order 1, the
    /// value the `double` walk's, for `calc`; `BRENT` for the primitive path.
    private double withoutClosedForm(final Discounting discounting, final String variable, final double target,
            final SolverConfig config, final double min, final boolean differentiate) {
        // A discounting of functions or constants has no DerivativeStructure form to differentiate.
        if (!differentiate || discounting instanceof FunctionDiscounting
                || discounting instanceof ConstantDiscounting) {
            return brent(discounting, variable, target, config, min);
        }
        final DSFactory factory = new DSFactory(1, 1);
        final DifferentiableFunction function = new DifferentiableFunction() {
            @Override
            public double value(final double x) {
                return presentValue(discounting, x) - target;
            }

            @Override
            public double valueAndDerivative(final double x, final double[] slope) {
                final DerivativeStructure pv = derivativeAnalysis(discounting, factory.variable(0, x))
                        .getPresentValue();
                slope[0] = pv.getPartialDerivative(1);
                return pv.getValue() - target;
            }
        };
        return NewtonRaphsonWithBisectionSolver.solve(variable, function, config, min, config.getMaxValue(),
                BondCalculations.INITIAL_YIELD_GUESS);
    }

    private double brent(final Discounting discounting, final String variable, final double target,
            final SolverConfig config, final double min) {
        return BrentRootSolver.solve(variable, x -> presentValue(discounting, x) - target, config,
                min, config.getMaxValue(), BondCalculations.INITIAL_YIELD_GUESS);
    }

    /// The lower end of a solve's bracket: the configuration's, or where a perpetual stream has no finite value there
    /// the first point above it at which it has one.
    private double lowest(final Discounting discounting, final String variable, final SolverConfig config) {
        final double min = config.getMinValue();
        final double lowest = lowestFinite(discounting, min);
        if (lowest > min && !(lowest < config.getMaxValue())) {
            throw new SolverException(SolverException.Reason.NO_BRACKET, variable, min, config.getMaxValue(), 0,
                    "a perpetual stream has no finite value below " + lowest);
        }
        return lowest;
    }

    /// Returns a bound of a solve, or, where the stream is perpetual and has no finite value at the bound, the first
    /// point above it at which it has one, to the precision of a `double` over 60 bisections (F-002 design section 6).
    /// The growth over the cycle rises with the yield or spread, so every point above has a value too. The bound stays
    /// where an option redeems the whole stream at it, or at the next `double` above it, which is then the point. With
    /// an exercise date the search is on the value of the whole walk, since an option may redeem the stream where its
    /// tail has no finite value.
    ///
    /// @param discounting the discounting, made by this compiled form.
    /// @param bound       the bound.
    /// @return the bound, or the point above it. It is infinite where no point has a finite value.
    public double lowestFinite(final Discounting discounting, final double bound) {
        if (!isPerpetual() || Double.isFinite(presentValue(discounting, bound))) {
            return bound;
        }
        if (redeemsTail(discounting, bound)) {
            // It is not the tail that has no finite value there.
            return bound;
        }
        // Where a discount factor is infinite at the bound, an option's exercise test has no answer there, but has one
        // at the next value up.
        final double next = Math.nextUp(bound);
        if (redeemsTail(discounting, next)) {
            return next;
        }
        double low = bound;
        double high = bound;
        double step = EDGE_STEP;
        while (!hasValue(discounting, high)) {
            low = high;
            high += step;
            step *= 2.0;
            if (step > EDGE_LIMIT) {
                return Double.POSITIVE_INFINITY;
            }
        }
        for (int i = 0; i < EDGE_BISECTIONS; i++) {
            final double middle = 0.5 * (low + high);
            if (hasValue(discounting, middle)) {
                high = middle;
            } else {
                low = middle;
            }
        }
        return high;
    }

    /// Whether a perpetual stream has a finite value at a value of the variable, in the discounting's domain.
    private boolean hasValue(final Discounting discounting, final double x) {
        return tail == null || (exercises == 0 ? Double.isFinite(tail.value(discounting, x))
                : tail.isInDomain(discounting, x) && Double.isFinite(presentValue(discounting, x)));
    }

    /// Whether an option redeems the whole of a perpetual stream at a value of the variable.
    private boolean redeemsTail(final Discounting discounting, final double x) {
        if (exercises == 0) {
            // Without an option a solve allocates nothing (F-001 R-38).
            return false;
        }
        final Outcome outcome = new Outcome(0);
        walk(discounting, x, null, outcome);
        return outcome.tailShare == 0.0;
    }

    /// Whether a perpetual stream's factor for a slot is too small for its derivatives, which go through its
    /// reciprocal, to be in the range of a `double`. A curve's factor is a quotient of two that are smaller still, so
    /// the bound is well inside the range. It changes no digit where an earlier coupon pays something.
    private boolean isNegligible(final Discounting discounting, final int slot, final boolean onFinal,
            final double x) {
        return isPerpetual() && CycleTail.isNegligible(discounting.discountFactor(slot, onFinal, x));
    }

    /// The walk of the class description. With a derivative array it also sums the derivative; with an outcome it
    /// records the redemption, the life and, where the outcome has room for them, the weights.
    private double walk(final Discounting discounting, final double x, final double @Nullable [] derivative,
            final @Nullable Outcome outcome) {
        if (settled) {
            return nothingLeft(derivative, outcome);
        }
        if (exercises == 0 && outcome == null) {
            return withoutExercise(discounting, x, derivative);
        }
        final State state = new State(mainFinal, derivative != null, outcome);
        if (tail != null) {
            startWithTail(state, tail, discounting, x);
        }
        int position = 0;
        for (int k = 0; k < exercises; k++) {
            for (; position < stepEnd[k]; position++) {
                add(state, discounting, x, addOrder[position]);
            }
            exercise(state, discounting, x, k);
        }
        for (; position < flows; position++) {
            add(state, discounting, x, addOrder[position]);
        }
        if (derivative != null) {
            derivative[0] = state.slope;
        }
        if (outcome != null) {
            outcome.finish(state, this);
        }
        return state.value;
    }

    /// The walk's result where nothing is left to walk.
    private double nothingLeft(final double @Nullable [] derivative, final @Nullable Outcome outcome) {
        if (derivative != null) {
            derivative[0] = 0.0;
        }
        if (outcome != null) {
            outcome.redemptionDate = settleDate;
        }
        return 0.0;
    }

    /// The state of a perpetual stream's walk before any cash flow is added: its tail.
    private static void startWithTail(final State state, final CycleTail repeated, final Discounting discounting,
            final double x) {
        state.value = repeated.value(discounting, x);
        if (state.withSlope) {
            state.slope = repeated.slope(discounting, x, state.value);
        }
        if (state.outcome != null) {
            state.outcome.tailShare = 1.0;
        }
    }

    /// Whether a cash flow of a perpetual stream pays nothing, as one of a coupon that has stepped to 0 does. It is not
    /// discounted: so far ahead, and at a yield below 0, its factor may be out of the range of a `double`.
    private boolean isNothing(final int i) {
        return amounts[i] == 0.0 && isPerpetual();
    }

    /// The walk with no exercise date and nothing to record, its state in locals so that it allocates nothing: the
    /// additions of [#add], in the same order and with the same arithmetic, all on the maturity stream.
    private double withoutExercise(final Discounting discounting, final double x,
            final double @Nullable [] derivative) {
        double value = tail != null ? tail.value(discounting, x) : 0.0;
        double slope = tail != null && derivative != null ? tail.slope(discounting, x, value) : 0.0;
        for (int position = 0; position < flows; position++) {
            final int i = addOrder[position];
            if (isNothing(i)) {
                continue;
            }
            value = value + discounting.discountFactor(i, mainFinal, x) * amounts[i];
            if (derivative != null) {
                slope = slope + discounting.discountFactorDerivative(i, mainFinal, x) * amounts[i];
            }
        }
        if (derivative != null) {
            derivative[0] = slope;
        }
        return value;
    }

    /// Adds a cash flow, discounted on the current stream.
    private void add(final State state, final Discounting discounting, final double x, final int i) {
        final boolean onFinal = state.onFinal;
        if (!isNothing(i)) {
            state.value = state.value + discounting.discountFactor(i, onFinal, x) * amounts[i];
            if (state.withSlope) {
                state.slope = state.slope + discounting.discountFactorDerivative(i, onFinal, x) * amounts[i];
            }
        }
        if (state.outcome != null) {
            state.outcome.weigh(i, onFinal, amounts[i]);
        }
        if (principal[i]) {
            state.lifeWeighted += redeemed[i] * lifeYearsOf(i);
            state.lifePrincipal += redeemed[i];
        }
    }

    /// Exercises the option of a step where its certainty, or its test against the value, says so: the value so far,
    /// which is the continuation's, is replaced by the exercise's, in full or in the share of the notional redeemed.
    private void exercise(final State state, final Discounting discounting, final double x, final int k) {
        if (skipped[k]) {
            return;
        }
        final int slot = flows + k;
        final boolean onFinal = exerciseFinal[k];
        final double factor = discounting.discountFactor(slot, onFinal, x);
        final double left = notionalLeft[k];
        final EmbeddedOption option = options[k];
        final ExerciseStrategy strategy = strategies[k];
        // The test is of the option's own price, so the value is put in its unit, and an option sees a negative
        // notional and its value as their sizes. Both are of the instrument's own notional, where the walk is of a
        // share of it. A scale or a sign of 1 changes no bit.
        final double scale = exerciseScales[k];
        final double asked = left * notionalScale;
        final double valueAtExercise = sign * (state.value / factor - interestAtExercise[k]) / scale * notionalScale;
        if (!option.isCertain()
                && !option.isExercised(exerciseDates[k], valueAtExercise, strategy, originalNotional, asked,
                        scenario)) {
            return;
        }

        final Cashflow cashflow = option.getCashflowOnExercise(exerciseDates[k], strategy, originalNotional, asked,
                scenario);
        final double answered = cashflow.isPrincipal() ? cashflow.getNotionalAmount(scenario, asked) : 0.0;
        // A partial redemption of every unit left ends the stream as a full one does. It is told in the option's own
        // notional, before the scale's rounding.
        final boolean whole = option.isFullRedemption() || (asked > 0.0 && answered >= asked);
        final double redeemedHere = whole ? left : Math.min(answered / notionalScale, left);
        // No share is formed from nothing redeemed: a discount bond of no notional exercises without one (0/0).
        final double share = redeemedHere == 0.0 ? 0.0 : redeemedHere / left;
        final double cash = sign * cashflow.getCashAmount(scenario, asked) * scale / notionalScale;
        final double payment = cash + share * interestAtExercise[k];
        final double slope = state.withSlope ? discounting.discountFactorDerivative(slot, onFinal, x) * payment
                : 0.0;
        if (whole) {
            state.value = factor * payment;
            state.slope = slope;
            state.onFinal = onFinal;
            state.lifeWeighted = redeemedHere * exerciseYears(k);
            state.lifePrincipal = redeemedHere;
            if (state.outcome != null) {
                state.outcome.redeem(cashflow.getDate(), discountBond ? cash : cash / left * originalNotional);
                state.outcome.replace(slot, onFinal, payment);
            }
        } else {
            redeemInPart(state, slot, onFinal, share, factor * payment, slope, redeemedHere * exerciseYears(k),
                    redeemedHere, payment);
        }
    }

    /// A partial exercise: the value so far scaled by the share not redeemed, and the exercise's added.
    private static void redeemInPart(final State state, final int slot, final boolean onFinal, final double share,
            final double exerciseValue, final double slope, final double lifeAdded, final double redeemedHere,
            final double payment) {
        state.value = state.value * (1.0 - share) + exerciseValue;
        state.slope = state.slope * (1.0 - share) + slope;
        state.lifeWeighted = state.lifeWeighted * (1.0 - share) + lifeAdded;
        state.lifePrincipal = state.lifePrincipal * (1.0 - share) + redeemedHere;
        if (state.outcome != null) {
            state.outcome.scale(1.0 - share);
            state.outcome.weigh(slot, onFinal, payment);
        }
    }

    /// A principal payment's years from settlement to its payment date on the life's day count, asked again where
    /// it was refused at compile: a closed-form yield, which reads no life, does not need it.
    private double lifeYearsOf(final int i) {
        final double years = lifeYears[i];
        return Double.isNaN(years) ? lifeDayCount.yearFraction(settleDate, paymentDates[i]) : years;
    }

    /// An exercise's years from settlement on the life's day count, asked again where it was refused at compile.
    private double exerciseYears(final int k) {
        final double years = exerciseLifeYears[k];
        return Double.isNaN(years) ? lifeDayCount.yearFraction(settleDate, exerciseDates[k]) : years;
    }

    // ----------------------------------------------------------------------------------------------------------------
    // The discountings
    // ----------------------------------------------------------------------------------------------------------------

    /// Returns the discounting of a yield on a basis and its final-period basis: a slot's factor is the basis's
    /// discount factor at the yield over its day count's years from settlement to the slot's date, which is what
    /// [InterestRateBasis#discountFactor(double, LocalDate, LocalDate)] computes.
    ///
    /// @param yieldBasis  the bond's basis.
    /// @param finalBasis  the basis of a stream whose final period holds settlement.
    /// @return the discounting.
    /// @throws IllegalArgumentException if the stream is perpetual, as [Cycle#checkBasis] refuses the bond's basis.
    public Discounting yieldDiscounting(final InterestRateBasis yieldBasis, final InterestRateBasis finalBasis) {
        if (isPerpetual()) {
            Cycle.checkBasis(yieldBasis);
        }
        return new YieldDiscounting(Objects.requireNonNull(yieldBasis, "yieldBasis"),
                Objects.requireNonNull(finalBasis, "finalBasis"));
    }

    /// Returns the discounting of a spread over a zero-rate curve, every stream alike: a slot's factor is the one
    /// [ZeroRateCurve#discountFactor(LocalDate, LocalDate, double)] gives from settlement to the slot's date.
    ///
    /// @param curve the curve.
    /// @return the discounting.
    public Discounting curveDiscounting(final ZeroRateCurve curve) {
        return new CurveDiscounting(Objects.requireNonNull(curve, "curve"));
    }

    /// Returns the discounting of two functions of two dates, the bond's and the final-period one, each applied to
    /// the settlement date and a slot's date. It has no derivative, and no `DerivativeStructure` form.
    ///
    /// @param bond        the bond's discount function.
    /// @param finalPeriod the discount function of a stream whose final period holds settlement.
    /// @return the discounting.
    public Discounting functionDiscounting(final BiFunction<LocalDate, LocalDate, Double> bond,
            final BiFunction<LocalDate, LocalDate, Double> finalPeriod) {
        return new FunctionDiscounting(Objects.requireNonNull(bond, "bond"),
                Objects.requireNonNull(finalPeriod, "finalPeriod"));
    }

    /// Returns the discounting of one constant factor on each stream, whatever the slot and the variable: valued at
    /// one on a stream and zero on the other, the walk gives the amounts it discounts on that stream alone.
    ///
    /// @param bond        the factor on the bond's stream.
    /// @param finalPeriod the factor on the final-period stream.
    /// @return the discounting.
    public static Discounting constantDiscounting(final double bond, final double finalPeriod) {
        return new ConstantDiscounting(bond, finalPeriod);
    }

    /// The discount factor from settlement to a slot, as a function of one variable, a yield or a spread: one of the
    /// four that the compiled form makes.
    public sealed interface Discounting permits YieldDiscounting, CurveDiscounting, FunctionDiscounting,
            ConstantDiscounting {

        /// Returns the factor from settlement to a slot.
        ///
        /// @param slot    the slot.
        /// @param onFinal whether the stream is discounted with the final-period basis.
        /// @param x       the yield or spread.
        /// @return the discount factor.
        double discountFactor(int slot, boolean onFinal, double x);

        /// Whether the variable is in the domain of the discounting up to a slot, on the bond's stream: whether every
        /// factor up to it is a discount. A power of a negative growth is none, though an even one is positive.
        ///
        /// @param slot the slot.
        /// @param x    the yield or spread.
        /// @return `true` if it is, as by default.
        default boolean isInDomain(final int slot, final double x) {
            return true;
        }

        /// Whether the factor has a closed-form derivative in the variable.
        ///
        /// @return `true` if [#discountFactorDerivative] gives one.
        boolean hasDerivative();

        /// Returns the factor's derivative in the variable.
        ///
        /// @param slot    the slot.
        /// @param onFinal whether the stream is discounted with the final-period basis.
        /// @param x       the yield or spread.
        /// @return the derivative.
        /// @throws UnsupportedOperationException if the discounting has none, as by default.
        default double discountFactorDerivative(final int slot, final boolean onFinal, final double x) {
            throw new NoDerivativeException(new UnsupportedOperationException("the discounting has no derivative"));
        }

        /// Returns the factor as a `DerivativeStructure` in the variable.
        ///
        /// @param slot    the slot.
        /// @param onFinal whether the stream is discounted with the final-period basis.
        /// @param x       the yield or spread.
        /// @return the discount factor and its derivatives.
        /// @throws UnsupportedOperationException if the discounting has none, as by default.
        default DerivativeStructure discountFactor(final int slot, final boolean onFinal,
                final DerivativeStructure x) {
            throw new UnsupportedOperationException("the discounting has no DerivativeStructure form");
        }
    }

    /// The mutable scratch of one solve: the function less its target, and Newton's derivative array. A caller keeps
    /// one per thread, so that a solve allocates nothing; it is read and written within one solve only, cleared when
    /// the solve ends, and never decides a result.
    public static final class Scratch implements DifferentiableFunction {

        private final double[] derivative = new double[1];
        private @Nullable CompiledCashflows compiled;
        private @Nullable Discounting discounting;
        private double target;
        private boolean fellBack;

        /// Makes an empty scratch.
        public Scratch() {
            // Set by each solve.
        }

        /// Returns the present value at a point less the target.
        ///
        /// @param x the point.
        /// @return the residual.
        @Override
        public double value(final double x) {
            return owner().presentValue(on(), x) - target;
        }

        /// Returns the present value at a point less the target, and puts its derivative in `slope[0]`.
        ///
        /// @param x     the point.
        /// @param slope an array of at least one element.
        /// @return the residual.
        @Override
        public double valueAndDerivative(final double x, final double[] slope) {
            return owner().presentValue(on(), x, slope) - target;
        }

        private void set(final CompiledCashflows compiledArg, final Discounting discountingArg,
                final double targetArg) {
            this.compiled = compiledArg;
            this.discounting = discountingArg;
            this.target = targetArg;
        }

        /// Whether a solve is using the scratch: a caller's code that the walk runs (an option's exercise test, a
        /// caller's `Compounding`) may start another solve on the same thread, which must then take a scratch of its
        /// own.
        ///
        /// @return `true` while a solve holds it.
        public boolean isInUse() {
            return compiled != null;
        }

        /// Whether the last solve made with this scratch fell back from Newton with bisection to `BRENT`, which the
        /// primitive path does where the discounting has no closed-form derivative (F-001 design section 19.6). It is
        /// read on the solve's own thread, once the solve returns.
        ///
        /// @return `true` if it fell back.
        public boolean fellBack() {
            return fellBack;
        }

        private void clear() {
            this.compiled = null;
            this.discounting = null;
        }

        private CompiledCashflows owner() {
            return Objects.requireNonNull(compiled, "compiled");
        }

        private Discounting on() {
            return Objects.requireNonNull(discounting, "discounting");
        }
    }

    /// A yield's discounting: each slot's years on each basis's day count from settlement.
    private final class YieldDiscounting implements Discounting {

        private final InterestRateBasis bondBasis;
        private final InterestRateBasis finalBasis;
        private final double[] bondYears;
        private final double[] finalYears;
        private final boolean derivative;

        YieldDiscounting(final InterestRateBasis bondBasisArg, final InterestRateBasis finalBasisArg) {
            this.bondBasis = bondBasisArg;
            this.finalBasis = finalBasisArg;
            this.bondYears = years(bondBasisArg.getDayCount());
            this.finalYears = years(finalBasisArg.getDayCount());
            this.derivative = closedFormDerivative(bondBasisArg) && closedFormDerivative(finalBasisArg);
        }

        @Override
        public double discountFactor(final int slot, final boolean onFinal, final double x) {
            return onFinal ? finalBasis.discountFactor(x, yearsOf(finalBasis, finalYears, slot))
                    : bondBasis.discountFactor(x, yearsOf(bondBasis, bondYears, slot));
        }

        @Override
        public boolean hasDerivative() {
            return derivative;
        }

        @Override
        public double discountFactorDerivative(final int slot, final boolean onFinal, final double x) {
            return onFinal ? closedForm(finalBasis, x, yearsOf(finalBasis, finalYears, slot))
                    : closedForm(bondBasis, x, yearsOf(bondBasis, bondYears, slot));
        }

        @Override
        public DerivativeStructure discountFactor(final int slot, final boolean onFinal,
                final DerivativeStructure x) {
            return onFinal ? finalBasis.discountFactor(x, yearsOf(finalBasis, finalYears, slot))
                    : bondBasis.discountFactor(x, yearsOf(bondBasis, bondYears, slot));
        }

        /// A perpetual's yield compounds geometrically ([Cycle#checkBasis]), so one of 0 or more has no upper limit.
        @Override
        public boolean isInDomain(final int slot, final double x) {
            return x >= 0.0 || bondBasis.allowsRate(x, yearsOf(bondBasis, bondYears, slot));
        }

        /// Each slot's years on a day count, or NaN where the day count refuses the dates (a calendar day count
        /// outside the years it covers): the walk may never discount that slot on that basis, as the walk it
        /// replaces asked only the basis each stream used.
        private double[] years(final DayCount dayCount) {
            final double[] years = new double[slotDates.length];
            for (int j = 0; j < years.length; j++) {
                final LocalDate date = slotDates[j];
                years[j] = attempt(() -> dayCount.yearFraction(settleDate, date));
            }
            return years;
        }

        /// A slot's years on a basis; where they were refused, asked again, so that the day count's own refusal is
        /// thrown where the walk uses them.
        private double yearsOf(final InterestRateBasis basis, final double[] years, final int slot) {
            final double y = years[slot];
            return Double.isNaN(y) ? basis.getDayCount().yearFraction(settleDate, slotDates[slot]) : y;
        }
    }

    /// A spread's discounting over a zero-rate curve: each slot's zero rate and years from the curve's date, and
    /// settlement's.
    private final class CurveDiscounting implements Discounting {

        private final ZeroRateCurve curve;
        private final InterestRateBasis basis;
        private final DayCount dayCount;
        private final LocalDate baseDate;
        private final double[] rates;
        private final double[] years;
        private final boolean fromBase;
        private final double settleRate;
        private final double settleYears;
        private final boolean datedSettle;
        private final boolean geometric;
        private final boolean derivative;

        /// Each rate and year fraction is read once, here, but for the slot of an exercise skipped for want of
        /// notional, which the walk never discounts. One the curve or its day count refuses is marked NaN and asked
        /// again where the walk uses it, so that the refusal is thrown only where the walk it replaces asked too.
        CurveDiscounting(final ZeroRateCurve curveArg) {
            this.curve = curveArg;
            this.basis = curveArg.getBasis();
            this.dayCount = basis.getDayCount();
            this.geometric = basis.getCompounding().isGeometric();
            this.baseDate = curveArg.getBaseDate();
            this.rates = new double[slotDates.length];
            this.years = new double[slotDates.length];
            for (int j = 0; j < slotDates.length; j++) {
                final LocalDate date = slotDates[j];
                final boolean unused = j >= flows && j < flows + exercises && skipped[j - flows];
                rates[j] = unused ? Double.NaN : attempt(() -> curveArg.getAtDate(date));
                years[j] = unused ? Double.NaN : attempt(() -> dayCount.yearFraction(baseDate, date));
            }
            // With no slot, nothing is discounted, and the curve is not asked for settlement's rate.
            this.fromBase = settleDate.isEqual(baseDate) || slotDates.length == 0;
            this.settleRate = fromBase ? 0.0 : attempt(() -> curveArg.getAtDate(settleDate));
            this.settleYears = fromBase ? 0.0 : attempt(() -> dayCount.yearFraction(baseDate, settleDate));
            this.datedSettle = overridesDatedCompoundFactor(basis);
            // A dated compound factor of a caller's own has no derivative this discounting knows: Brent solves.
            this.derivative = closedFormDerivative(basis) && (fromBase || !datedSettle);
        }

        @Override
        public double discountFactor(final int slot, final boolean onFinal, final double x) {
            final double factor = basis.discountFactor(rate(slot) + x, years(slot));
            if (fromBase) {
                return factor;
            }
            // The compound factor to settlement by its dates is the overload ZeroRateCurve calls. A caller's
            // InterestRateBasis may override it; otherwise it is the factor over the years computed once.
            return factor * (datedSettle ? basis.compoundFactor(settleRate() + x, baseDate, settleDate)
                    : basis.compoundFactor(settleRate() + x, settleYears()));
        }

        @Override
        public boolean hasDerivative() {
            return derivative;
        }

        @Override
        public double discountFactorDerivative(final int slot, final boolean onFinal, final double x) {
            final double slope = closedForm(basis, rate(slot) + x, years(slot));
            if (fromBase) {
                return slope;
            }
            // The compound factor to settlement is the reciprocal of the discount factor there: C' = -D'/D^2.
            final double atSettle = basis.discountFactor(settleRate() + x, settleYears());
            final double settleSlope = closedForm(basis, settleRate() + x, settleYears());
            return slope / atSettle - basis.discountFactor(rate(slot) + x, years(slot)) * settleSlope
                    / (atSettle * atSettle);
        }

        @Override
        public DerivativeStructure discountFactor(final int slot, final boolean onFinal,
                final DerivativeStructure x) {
            final DerivativeStructure factor = basis.discountFactor(x.add(rate(slot)), years(slot));
            return fromBase ? factor : factor.multiply(basis.compoundFactor(x.add(settleRate()), settleYears()));
        }

        @Override
        public boolean isInDomain(final int slot, final double x) {
            return isAllowed(rate(slot) + x, years(slot))
                    && (fromBase || isAllowed(settleRate() + x, settleYears()));
        }

        /// Whether a rate is in the basis's domain over a time. One of 0 or more is, where the compounding is
        /// geometric; another, such as simple discount, may have an upper limit.
        private boolean isAllowed(final double rate, final double time) {
            return (rate >= 0.0 && geometric) || basis.allowsRate(rate, time);
        }

        private double rate(final int slot) {
            final double r = rates[slot];
            return Double.isNaN(r) ? curve.getAtDate(slotDates[slot]) : r;
        }

        private double years(final int slot) {
            final double y = years[slot];
            return Double.isNaN(y) ? dayCount.yearFraction(baseDate, slotDates[slot]) : y;
        }

        private double settleRate() {
            return Double.isNaN(settleRate) ? curve.getAtDate(settleDate) : settleRate;
        }

        private double settleYears() {
            return Double.isNaN(settleYears) ? dayCount.yearFraction(baseDate, settleDate) : settleYears;
        }
    }

    /// The scale of the exercise prices on a date, checked.
    static double scaleAt(final ToDoubleFunction<LocalDate> exerciseScale, final LocalDate date) {
        final double scale = exerciseScale.applyAsDouble(date);
        if (!(scale > 0.0) || Double.isInfinite(scale)) {
            throw new IllegalArgumentException("exerciseScale must be positive and finite: " + scale + " on " + date);
        }
        return scale;
    }

    /// A value read from a caller's code, a curve or a day count, at compile time, or NaN where it is refused: the
    /// walk asks again where it uses it, so that the refusal is thrown only where the walk it replaces asked too.
    private static double attempt(final java.util.function.DoubleSupplier read) {
        try {
            return read.getAsDouble();
        } catch (final RuntimeException e) {
            return Double.NaN;
        }
    }

    /// The discounting of one constant factor on each stream.
    private static final class ConstantDiscounting implements Discounting {

        private final double bond;
        private final double finalPeriod;

        ConstantDiscounting(final double bondArg, final double finalPeriodArg) {
            this.bond = bondArg;
            this.finalPeriod = finalPeriodArg;
        }

        @Override
        public double discountFactor(final int slot, final boolean onFinal, final double x) {
            return onFinal ? finalPeriod : bond;
        }

        @Override
        public boolean hasDerivative() {
            return false;
        }
    }

    /// The discounting of two functions of two dates.
    private final class FunctionDiscounting implements Discounting {

        private final BiFunction<LocalDate, LocalDate, Double> bond;
        private final BiFunction<LocalDate, LocalDate, Double> finalPeriod;

        FunctionDiscounting(final BiFunction<LocalDate, LocalDate, Double> bondArg,
                final BiFunction<LocalDate, LocalDate, Double> finalPeriodArg) {
            this.bond = bondArg;
            this.finalPeriod = finalPeriodArg;
        }

        @Override
        public double discountFactor(final int slot, final boolean onFinal, final double x) {
            return (onFinal ? finalPeriod : bond).apply(settleDate, slotDates[slot]);
        }

        @Override
        public boolean hasDerivative() {
            return false;
        }
    }

    /// A compounding's closed-form derivative of its discount factor, its refusal marked as the derivative's own, so
    /// that a solve falls back on it alone: a refusal from any other call, a factor's on the value path or in the
    /// derivative's own arithmetic, propagates.
    private static double closedForm(final InterestRateBasis basis, final double rate, final double years) {
        try {
            return basis.getCompounding().discountFactorDerivative(rate, years, basis.getFrequency());
        } catch (final UnsupportedOperationException e) {
            throw new NoDerivativeException(e);
        }
    }

    /// Whether a basis's class overrides the compound factor between two dates, which [ZeroRateCurve] calls: the
    /// library's bases do not, and the factor is then the one over the day count's years.
    private static boolean overridesDatedCompoundFactor(final InterestRateBasis basis) {
        try {
            return basis.getClass().getMethod("compoundFactor", double.class, LocalDate.class, LocalDate.class)
                    .getDeclaringClass() != InterestRateBasis.class;
        } catch (final NoSuchMethodException e) {
            // InterestRateBasis declares it, so every basis has it.
            throw new IllegalStateException(e);
        }
    }

    /// Whether a basis's compounding has a closed-form derivative: whether its class overrides
    /// [Compounding#discountFactorDerivative], whose default has none. It is read from the class, not by evaluating
    /// the method, which a caller's `Compounding` may refuse at some rates.
    private static boolean closedFormDerivative(final InterestRateBasis basis) {
        try {
            return basis.getCompounding().getClass().getMethod("discountFactorDerivative", double.class,
                    double.class, Frequency.class).getDeclaringClass() != Compounding.class;
        } catch (final NoSuchMethodException e) {
            // The interface declares it, so every implementation has it.
            throw new IllegalStateException(e);
        }
    }

    /// The refusal of a discount factor's derivative, told apart from one that the value path throws: the
    /// compiled form's derivative evaluation throws it where a compounding has no closed-form derivative after all.
    /// The pricing engine's model-spread solve falls back to `BRENT` on it, as this class's solves do.
    public static final class NoDerivativeException extends UnsupportedOperationException {

        private static final long serialVersionUID = 1L;

        NoDerivativeException(final UnsupportedOperationException cause) {
            super(cause.getMessage(), cause);
        }
    }

    // ----------------------------------------------------------------------------------------------------------------
    // The walk's state
    // ----------------------------------------------------------------------------------------------------------------

    /// The state of one evaluation. Mutable, and used by one walk only.
    private static final class State {

        private final boolean withSlope;
        private final @Nullable Outcome outcome;
        private boolean onFinal;
        private double value;
        private double slope;
        private double lifeWeighted;
        private double lifePrincipal;

        State(final boolean onFinalArg, final boolean withSlopeArg, final @Nullable Outcome outcomeArg) {
            this.onFinal = onFinalArg;
            this.withSlope = withSlopeArg;
            this.outcome = outcomeArg;
        }
    }

    /// What an analysis records beside the value: the redemption, the life and the weights. Mutable, and used by one
    /// walk only.
    private static final class Outcome {

        private final double[] bondWeights;
        private final double[] finalWeights;
        private @Nullable LocalDate redemptionDate;
        private double redemptionPrice;
        private boolean redeemed;
        private double lifeWeighted;
        private double lifePrincipal;
        // The part of a perpetual stream's tail that no exercise has redeemed.
        private double tailShare;

        Outcome(final int slots) {
            this.bondWeights = new double[slots];
            this.finalWeights = new double[slots];
        }

        void weigh(final int slot, final boolean onFinal, final double amount) {
            if (slot < bondWeights.length) {
                if (onFinal) {
                    finalWeights[slot] += amount;
                } else {
                    bondWeights[slot] += amount;
                }
            }
        }

        void replace(final int slot, final boolean onFinal, final double amount) {
            Arrays.fill(bondWeights, 0.0);
            Arrays.fill(finalWeights, 0.0);
            tailShare = 0.0;
            weigh(slot, onFinal, amount);
        }

        void scale(final double factor) {
            tailShare *= factor;
            for (int j = 0; j < bondWeights.length; j++) {
                bondWeights[j] *= factor;
                finalWeights[j] *= factor;
            }
        }

        void redeem(final LocalDate date, final double price) {
            this.redemptionDate = date;
            this.redemptionPrice = price;
            this.redeemed = true;
        }

        void finish(final State state, final CompiledCashflows compiled) {
            if (!redeemed) {
                redemptionDate = compiled.redemptionDate;
                redemptionPrice = compiled.redemptionPrice;
            }
            lifeWeighted = state.lifeWeighted;
            lifePrincipal = state.lifePrincipal;
        }

        /// Whether the stream ends: a perpetual one does only where an option redeems it in full.
        boolean isRedeemed(final CompiledCashflows compiled) {
            return redeemed || !compiled.isPerpetual();
        }

        LocalDate date() {
            return Objects.requireNonNull(redemptionDate, "redemptionDate");
        }

        double averageLife() {
            return lifePrincipal > 0.0 ? lifeWeighted / lifePrincipal : 0.0;
        }
    }

    // ----------------------------------------------------------------------------------------------------------------
    // The compiler
    // ----------------------------------------------------------------------------------------------------------------

    /// Reads a walk into arrays: the two front ends, a schedule's and a discount bond's, fill the same ones.
    private static final class Compiler {

        private final LocalDate settleDate;
        private final Scenario scenario;
        private final DayCount lifeDayCount;
        private final List<LocalDate> periodDates;
        private final boolean discountBond;
        private final FinalPeriodStart finalPeriodStart;
        private final ToDoubleFunction<LocalDate> exerciseScale;
        private final double notionalScale;
        private boolean settled;
        /// -1 for a negative notional, else 1. The notionals kept are sizes, and every amount has its sign.
        private double sign = 1.0;
        private double originalNotional;
        private int flows;
        private int exercises;
        private LocalDate[] slotDates = new LocalDate[0];
        private double[] amounts = new double[0];
        private boolean[] principal = new boolean[0];
        private double[] redeemed = new double[0];
        private double[] lifeYears = new double[0];
        private LocalDate[] paymentDates = new LocalDate[0];
        private int[] addOrder = new int[0];
        private int[] stepEnd = new int[0];
        private EmbeddedOption[] options = new EmbeddedOption[0];
        private ExerciseStrategy[] strategies = new ExerciseStrategy[0];
        private LocalDate[] exerciseDates = new LocalDate[0];
        private boolean[] skipped = new boolean[0];
        private double[] notionalLeft = new double[0];
        private boolean[] exerciseFinal = new boolean[0];
        private double[] interestAtExercise = new double[0];
        private double[] exerciseLifeYears = new double[0];
        private double[] exerciseScales = new double[0];
        private boolean mainFinal;
        private LocalDate redemptionDate;
        private double redemptionPrice;
        private int[] cycleFlows = new int[0];

        Compiler(final LocalDate settleDateArg, final Scenario scenarioArg, final DayCount lifeDayCountArg,
                final List<LocalDate> periodDatesArg, final boolean discountBondArg,
                final FinalPeriodStart finalPeriodStartArg, final ToDoubleFunction<LocalDate> exerciseScaleArg,
                final double notionalScaleArg) {
            if (!(notionalScaleArg > 0.0) || Double.isInfinite(notionalScaleArg)) {
                throw new IllegalArgumentException("notionalScale must be positive and finite: " + notionalScaleArg);
            }
            this.settleDate = settleDateArg;
            this.scenario = scenarioArg;
            this.lifeDayCount = lifeDayCountArg;
            this.periodDates = List.copyOf(periodDatesArg);
            this.discountBond = discountBondArg;
            this.finalPeriodStart = finalPeriodStartArg;
            this.exerciseScale = exerciseScaleArg;
            this.notionalScale = notionalScaleArg;
            this.redemptionDate = settleDateArg;
        }

        /// The front end of a cash-flow schedule: the walk of [CashflowPresentValueCalculations].
        void schedule(final CashflowSchedule cashflows, final List<EmbeddedOptionEval> allEvals,
                final OptionConvention optionConvention, final Function<Cashflow, LocalDate> discountTo,
                final @Nullable Cycle cycle) {
            if (cycle != null) {
                check(cashflows, allEvals, cycle);
            }
            // The cashflows the buyer receives (a cashflow scheduled on the settlement date is the seller's).
            final CashflowSchedule remaining = cashflows.remaining(settleDate, scenario);
            final Optional<PrincipalPayment> finalRedemption = cashflows.finalRedemption();
            final LocalDate maturityDate = finalRedemption.map(Cashflow::getDate)
                    .orElseGet(() -> cashflows.maxDate().orElse(settleDate));
            // A perpetual stream goes on after its last payment, which may be made before the cycle's scheduled end.
            final Optional<LocalDate> lastDate = cycle == null ? remaining.maxDate() : Optional.of(cycle.end());
            final List<EmbeddedOptionEval> evals = lastDate.isEmpty() ? List.of() : allEvals.stream()
                    .filter(e -> e.getDate().isAfter(settleDate) && !e.getDate().isAfter(lastDate.get()))
                    .toList();
            if (remaining.isEmpty() && !allEvals.isEmpty()) {
                settled = true;
                return;
            }

            size(cashflows.getOriginalNotional());
            final int[] order = CashflowCalculations.scheduledOrder(remaining);
            final double[] notionalBefore = notionalsBefore(remaining, order);
            final double notionalAfterAll = afterAll(remaining, order, notionalBefore);
            readCashflows(remaining, notionalBefore, discountTo);

            // With no redemption to come, as after the last repayment, the stream ends with its last payment.
            final Optional<PrincipalPayment> toCome = remaining.finalRedemption();
            final LocalDate maturityKey = toCome.map(Cashflow::getScheduledDate)
                    .orElseGet(() -> remaining.stream().map(Cashflow::getScheduledDate).max(Comparator.naturalOrder())
                            .orElse(maturityDate));
            // A stream without end has no final period, however few payments come before its tail.
            mainFinal = cycle == null && endsInFinalPeriod(cashflows, remaining, toCome.isEmpty(), maturityKey);
            redemptionDate = toCome.isPresent() || remaining.isEmpty() ? maturityDate
                    : remaining.maxDate().orElse(maturityDate);
            redemptionPrice = toCome.map(cf -> redemptionPrice(cf, scenario, cashflows.getOriginalNotional()))
                    .orElse(0.0);

            final List<EmbeddedOptionEval> walkOrder = Views.reverseList(evals);
            sizeExercises(walkOrder.size());
            orderAdditions(remaining, walkOrder);
            for (int k = 0; k < exercises; k++) {
                final EmbeddedOptionEval eval = walkOrder.get(k);
                final LocalDate date = eval.getDate();
                exerciseDates[k] = date;
                slotDates[flows + k] = date;
                final double left = notionalAt(remaining, order, notionalBefore, date, notionalAfterAll);
                notionalLeft[k] = sign * left;
                if (notionalLeft[k] <= 0.0) {
                    skipped[k] = true;
                    continue;
                }
                exercise(k, eval, optionConvention, inFinalPeriod(cashflows, remaining, date),
                        CashflowCalculations.interestAtRedemption(remaining, date, left, scenario));
            }
        }

        /// Whether settlement is in the final period of the stream to maturity.
        private boolean endsInFinalPeriod(final CashflowSchedule cashflows, final CashflowSchedule remaining,
                final boolean withoutRedemption, final LocalDate maturityKey) {
            if (withoutRedemption && finalPeriodStart == FinalPeriodStart.ONE_PAYMENT_DATE_REMAINS) {
                // With no redemption the stream ends with its last scheduled date, not with that one's payment date.
                return remaining.stream().map(Cashflow::getScheduledDate).distinct().count() <= 1;
            }
            return inFinalPeriod(cashflows, remaining, maturityKey);
        }

        /// Refuses a perpetual stream that its last cycle does not stand for: settled in it, or where a cash flow of it
        /// is ex-coupon, or with an exercise after the last cash flow.
        private void check(final CashflowSchedule cashflows, final List<EmbeddedOptionEval> evals,
                final Cycle cycle) {
            if (!settleDate.isBefore(cycle.start())) {
                throw new IllegalArgumentException("settleDate: " + settleDate + " is not before " + cycle.start()
                        + ", from when the cash flows of a perpetual stream are taken to repeat");
            }
            cycle.check(cashflows, "cashflows");
            if (inCycle(cashflows, cycle).length != inCycle(cashflows.remaining(settleDate, scenario), cycle).length) {
                throw new IllegalArgumentException("settleDate: on " + settleDate + " a coupon is ex-coupon that is "
                        + "scheduled after " + cycle.start() + ", in the cycle that repeats without end");
            }
            evals.forEach(eval -> Cycle.checkExercise(eval.getDate(), cashflows));
        }

        /// The cash flows of a schedule that are in a cycle, by index.
        private static int[] inCycle(final CashflowSchedule cashflows, final Cycle cycle) {
            return IntStream.range(0, cashflows.size())
                    .filter(i -> cycle.holds(cashflows.get(i).getScheduledDate())).toArray();
        }

        /// Adds the tail of a perpetual stream, after the slots of its cash flows and exercises.
        void repeat(final CashflowSchedule cashflows, final Cycle cycle) {
            cycleFlows = inCycle(cashflows.remaining(settleDate, scenario), cycle);
            final int slots = slotDates.length;
            slotDates = Arrays.copyOf(slotDates, slots + 2);
            slotDates[slots] = cycle.start();
            slotDates[slots + 1] = cycle.end();
        }

        /// The front end of a discount bond: the walk of [DiscountBondYieldCalculations].
        void discountBond(final LocalDate scheduled, final LocalDate paid, final LocalDate discounted,
                final double notional, final double amount, final List<EmbeddedOptionEval> allEvals,
                final OptionConvention optionConvention) {
            if (!settleDate.isBefore(scheduled)) {
                settled = true;
                return;
            }
            size(notional);
            flows = 1;
            slotDates = new LocalDate[] {discounted};
            amounts = new double[] {amount};
            principal = new boolean[] {true};
            redeemed = new double[] {originalNotional};
            lifeYears = new double[] {attempt(() -> lifeDayCount.yearFraction(settleDate, paid))};
            paymentDates = new LocalDate[] {paid};
            mainFinal = holdsSettlement(periodDates, scheduled, settleDate);
            redemptionDate = paid;
            redemptionPrice = amount;

            final List<EmbeddedOptionEval> walkOrder = Views.reverseList(allEvals.stream()
                    .filter(e -> e.getDate().isAfter(settleDate) && !e.getDate().isAfter(scheduled))
                    .toList());
            sizeExercises(walkOrder.size());
            // The one redemption is scheduled at maturity, on or after every exercise date: the first date adds it.
            addOrder = new int[] {0};
            Arrays.fill(stepEnd, 1);
            for (int k = 0; k < exercises; k++) {
                final EmbeddedOptionEval eval = walkOrder.get(k);
                exerciseDates[k] = eval.getDate();
                notionalLeft[k] = originalNotional;
                exercise(k, eval, optionConvention, holdsSettlement(periodDates, eval.getDate(), settleDate), 0.0);
            }
        }

        private void size(final double notional) {
            sign = notional < 0.0 ? -1.0 : 1.0;
            originalNotional = sign * notional;
        }

        private void readCashflows(final CashflowSchedule remaining, final double[] notionalBefore,
                final Function<Cashflow, LocalDate> discountTo) {
            flows = remaining.size();
            slotDates = new LocalDate[flows];
            amounts = new double[flows];
            principal = new boolean[flows];
            redeemed = new double[flows];
            lifeYears = new double[flows];
            paymentDates = new LocalDate[flows];
            for (int i = 0; i < flows; i++) {
                final Cashflow cf = remaining.get(i);
                slotDates[i] = Objects.requireNonNull(discountTo.apply(cf), "discountTo");
                amounts[i] = cf.getCashAmount(scenario, notionalBefore[i]);
                if (cf.isPrincipal()) {
                    principal[i] = true;
                    redeemed[i] = sign * cf.getNotionalAmount(scenario, notionalBefore[i]);
                    paymentDates[i] = cf.getDate();
                    lifeYears[i] = attempt(() -> lifeDayCount.yearFraction(settleDate, cf.getDate()));
                }
            }
        }

        private void sizeExercises(final int count) {
            exercises = count;
            stepEnd = new int[count];
            options = new EmbeddedOption[count];
            strategies = new ExerciseStrategy[count];
            exerciseDates = new LocalDate[count];
            skipped = new boolean[count];
            notionalLeft = new double[count];
            exerciseFinal = new boolean[count];
            interestAtExercise = new double[count];
            exerciseLifeYears = new double[count];
            exerciseScales = new double[count];
            final LocalDate[] withExercises = Arrays.copyOf(slotDates, flows + count);
            slotDates = withExercises;
        }

        private void exercise(final int k, final EmbeddedOptionEval eval, final OptionConvention optionConvention,
                final boolean onFinal, final double interest) {
            final EmbeddedOption option = eval.getOption();
            options[k] = option;
            strategies[k] = optionConvention.getStrategyForOption(option);
            slotDates[flows + k] = eval.getDate();
            exerciseFinal[k] = onFinal;
            interestAtExercise[k] = interest;
            exerciseScales[k] = scaleAt(exerciseScale, eval.getDate());
            // Asked again where the option is exercised if refused: the walk replaced asked only then.
            exerciseLifeYears[k] = attempt(() -> lifeDayCount.yearFraction(settleDate, eval.getDate()));
        }

        /// The order of the additions: at each exercise date, from the last back, the cash flows not yet added that
        /// are scheduled on or after it, from the last index down; then the rest, from the last index down.
        private void orderAdditions(final CashflowSchedule remaining, final List<EmbeddedOptionEval> walkOrder) {
            final boolean[] added = new boolean[flows];
            addOrder = new int[flows];
            int position = 0;
            for (int k = 0; k < walkOrder.size(); k++) {
                final LocalDate date = walkOrder.get(k).getDate();
                for (int i = flows - 1; i >= 0; i--) {
                    if (!added[i] && !remaining.get(i).getScheduledDate().isBefore(date)) {
                        added[i] = true;
                        addOrder[position++] = i;
                    }
                }
                stepEnd[k] = position;
            }
            for (int i = flows - 1; i >= 0; i--) {
                if (!added[i]) {
                    addOrder[position++] = i;
                }
            }
        }

        /// Whether the stream redeemed on a date is in its final period, by the rule: either settlement lies in the
        /// period that ends with the redemption, or no cash flow the buyer receives is scheduled before it.
        private boolean inFinalPeriod(final CashflowSchedule cashflows, final CashflowSchedule remaining,
                final LocalDate date) {
            return switch (finalPeriodStart) {
                case LAST_REGULAR_DATE -> holdsSettlement(cashflows, date);
                case ONE_PAYMENT_DATE_REMAINS -> remaining.stream()
                        .noneMatch(cf -> cf.getScheduledDate().isBefore(date));
            };
        }

        /// Whether settlement lies in the final period of the stream redeemed on a date: from the period dates where
        /// there are any, otherwise from the coupons' accrual periods.
        private boolean holdsSettlement(final CashflowSchedule cashflows, final LocalDate date) {
            if (!periodDates.isEmpty()) {
                return holdsSettlement(periodDates, date, settleDate);
            }
            for (final Cashflow cf : cashflows) {
                if (cf instanceof InterestPayment ip) {
                    final LocalDate start = ip.getAccrualStartDate();
                    final LocalDate end = ip.getAccrualEndDate();
                    if (start.isBefore(date) && !end.isBefore(date)) {
                        return !start.isAfter(settleDate) && end.isAfter(settleDate);
                    }
                }
            }
            return false;
        }

        private double[] notionalsBefore(final CashflowSchedule remaining, final int[] order) {
            final double[] before = new double[remaining.size()];
            double running = remaining.getOriginalNotional();
            for (final int i : order) {
                final Cashflow cf = remaining.get(i);
                before[i] = running;
                if (cf.isPrincipal()) {
                    running -= cf.getNotionalAmount(scenario, running);
                }
            }
            return before;
        }

        private double afterAll(final CashflowSchedule remaining, final int[] order, final double[] before) {
            if (order.length == 0) {
                return remaining.getOriginalNotional();
            }
            final int last = order[order.length - 1];
            final Cashflow cf = remaining.get(last);
            return cf.isPrincipal() ? before[last] - cf.getNotionalAmount(scenario, before[last]) : before[last];
        }

        /// The price of a principal payment that redeems the bond, for the original notional: its cash per unit of
        /// the notional it redeems, times the original notional.
        private static double redemptionPrice(final Cashflow redemption, final Scenario scenario,
                final double originalNotional) {
            final double redeemed = redemption.getNotionalAmount(scenario, originalNotional);
            return Math.signum(originalNotional) * redeemed > 0.0
                    ? redemption.getCashAmount(scenario, originalNotional) / redeemed * originalNotional : 0.0;
        }

        /// The notional outstanding on a date: before the principal payments scheduled on it, after those scheduled
        /// before it.
        private static double notionalAt(final CashflowSchedule remaining, final int[] order,
                final double[] notionalBefore, final LocalDate date, final double notionalAfterAll) {
            for (final int i : order) {
                if (!remaining.get(i).getScheduledDate().isBefore(date)) {
                    return notionalBefore[i];
                }
            }
            return notionalAfterAll;
        }

        /// Whether settlement lies in the final period of the stream redeemed on a date, the period of the period
        /// dates with c &lt; date &le; c': whether c &le; settlement &lt; c'.
        private static boolean holdsSettlement(final List<LocalDate> periodDates, final LocalDate date,
                final LocalDate settleDate) {
            for (int i = 1; i < periodDates.size(); i++) {
                final LocalDate start = periodDates.get(i - 1);
                final LocalDate end = periodDates.get(i);
                if (start.isBefore(date) && !end.isBefore(date)) {
                    return !start.isAfter(settleDate) && end.isAfter(settleDate);
                }
            }
            return false;
        }
    }
}
