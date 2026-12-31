/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Function;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.math.algebra.Algebra;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedOptionEval;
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
        private final boolean redeemed;

        /// The field constructor for the analysis object.
        ///
        /// @param presentValueArg    The present value.
        /// @param redemptionDateArg  The redemption date used to calculate the present value.
        /// @param redemptionPriceArg The price of that redemption, for the original notional.
        /// @param averageLifeArg     The average life for the cashflows.
        PVAnalysis(final T presentValueArg, final LocalDate redemptionDateArg, final double redemptionPriceArg,
                final double averageLifeArg) {
            this(presentValueArg, redemptionDateArg, redemptionPriceArg, averageLifeArg, true);
        }

        /// The field constructor for a stream that may have no end.
        ///
        /// @param presentValueArg    The present value.
        /// @param redemptionDateArg  The redemption date, or the last date of the walk where there is none.
        /// @param redemptionPriceArg The price of that redemption, for the original notional.
        /// @param averageLifeArg     The average life for the cashflows.
        /// @param redeemedArg        Whether the stream ends.
        PVAnalysis(final T presentValueArg, final LocalDate redemptionDateArg, final double redemptionPriceArg,
                final double averageLifeArg, final boolean redeemedArg) {
            this.presentValue = presentValueArg;
            this.redemptionDate = redemptionDateArg;
            this.redemptionPrice = redemptionPriceArg;
            this.averageLife = averageLifeArg;
            this.redeemed = redeemedArg;
        }

        /// Returns the present value.
        ///
        /// @return The present value.
        public T getPresentValue() {
            return presentValue;
        }

        /// Returns whether the stream valued ends. A perpetual one that no option redeems does not: it then has no
        /// redemption date, price or life, and those here say nothing.
        ///
        /// @return `false` for a perpetual stream that is not redeemed in full.
        public boolean isRedeemed() {
            return redeemed;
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
    /// says. The walk is the compiled one ([CompiledCashflows]), discounted with the two functions.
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
        final CompiledCashflows compiled = CompiledCashflows.compile(cashflows, tradeDate, settleDate, options,
                optionConvention, scenario, discountTo, List.of(), lifeDayCount);
        return compiled.analysis(compiled.functionDiscounting(discountFunction, finalPeriodDiscountFunction), 0.0);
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
        Objects.requireNonNull(tradeDate, "tradeDate");
        final CompiledCashflows compiled = CompiledCashflows.compile(cashflows, settleDate, List.of(),
                OptionConventions.ALL_NEVER, scenario, discountTo, List.of(), lifeDayCount);
        return compiled.analysis(compiled.functionDiscounting(Objects.requireNonNull(discountFactor, "discountFactor"),
                Objects.requireNonNull(finalPeriodDiscountFactor, "finalPeriodDiscountFactor")), 0.0);
    }

    /// The walk over the given exercise evaluations with one discount function for every stream, to the payment
    /// dates, with the average life on Actual/365 Fixed. The cashflows are the remaining ones, and the notional is
    /// not used: the notional of each cashflow is the notional outstanding before it. The exercise decisions are made
    /// on the `double` value of the function's factors, as the walk makes them; the value is then the sum, in the
    /// algebra, of each slot's weight times its factor ([CompiledCashflows#weights]).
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
        final CompiledCashflows compiled = CompiledCashflows.compile(remainingCashflows, settleDate, optionEvals,
                optionConvention, scenario, Cashflow::getDate, List.of(), DEFAULT_LIFE_DAY_COUNT);
        final BiFunction<LocalDate, LocalDate, Double> asDouble = (presentDate, futureDate) ->
                algebra.asDouble(discountFunction.apply(presentDate, futureDate));
        final CompiledCashflows.Discounting discounting = compiled.functionDiscounting(asDouble, asDouble);
        final PVAnalysis<Double> analysis = compiled.analysis(discounting, 0.0);
        final double[][] weights = compiled.weights(discounting, 0.0);
        N value = zero;
        for (int j = 0; j < compiled.getSlotCount(); j++) {
            final double weight = weights[0][j] + weights[1][j];
            if (weight != 0.0) {
                value = algebra.add(value, algebra.multiply(discountFunction.apply(settleDate,
                        compiled.getSlotDate(j)), weight));
            }
        }
        return new PVAnalysis<>(value, analysis.getRedemptionDate(), analysis.getRedemptionPrice(),
                analysis.getAverageLife());
    }
}
