/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.common.core.builder.NestedAdder;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.model.Scenario;

/// The issuer's right to meet the scheduled repayments of a sinking fund on given dates by delivering bonds bought in
/// the market, in place of cash (F-002 design section 7). On such a date the issuer pays, for the notional due, the
/// lower of its price and the market value of the same notional of what remains of the bond. The notional outstanding
/// falls as scheduled either way.
///
/// It is not a redemption, so no walk exercises it, and only a model of rates gives it a value: a yield is on the
/// scheduled cash flows. It has a value only where the option convention gives it an optimal strategy.
/// [OptionConventions#ALL_OPTIMAL], the default bond market's, does. [OptionConventions#US_TREASURY], and those that
/// consider full calls alone, as the US corporate and municipal markets' do, give it none. A caller's own convention
/// may:
/// ```java
/// OptionConvention.builder()
///     .setDefaultStrategy(ExerciseStrategy.NEVER)
///     .setStrategy(EmbeddedFullCallOption.class, ExerciseStrategy.OPTIMAL)
///     .setStrategy(EmbeddedDeliveryOption.class, ExerciseStrategy.OPTIMAL)
///     .build();
/// ```
///
/// A date whose days of notice have passed at the trade is not deliverable. Each date must be one on which the bond has
/// a scheduled repayment, and not the last one, after which no bond is left to deliver.
public final class EmbeddedDeliveryOption extends EmbeddedOption {

    /// How much of the original notional is nothing, for the rounding of the repayments before it.
    private static final double NOTIONAL_TOLERANCE = 1e-9;

    /// Makes the option for dates that need no notice.
    ///
    /// @param dates the scheduled dates of the repayments that may be met by delivery, in strictly increasing order.
    /// @throws IllegalArgumentException naming `dates` if they are not in order.
    public EmbeddedDeliveryOption(final List<LocalDate> dates) {
        this(new BermudanOptionStyle(dates, 0), false);
    }

    /// Makes the option.
    ///
    /// @param exerciseStyle the dates, in strictly increasing order, and their days of notice: a [BermudanOptionStyle].
    /// @param isDefeased    whether the right has been given up.
    /// @throws NullPointerException if `exerciseStyle` is `null`.
    /// @throws IllegalArgumentException naming `exerciseStyle` if it is of another type, or `dates` if they are not in
    ///         order.
    public EmbeddedDeliveryOption(final OptionStyle exerciseStyle, final boolean isDefeased) {
        super(BermudanOptionStyle.ordered(exerciseStyle), isDefeased);
    }

    /// Returns `true`.
    @Override
    public boolean isDelivery() {
        return true;
    }

    /// Returns `false`: the option redeems nothing beyond the schedule.
    @Override
    public boolean isFullRedemption() {
        return false;
    }

    /// Returns `true`.
    @Override
    public boolean isIssuerOption() {
        return true;
    }

    /// Returns `false`.
    @Override
    public boolean isHolderOption() {
        return false;
    }

    /// Returns `false`: the option is never exercised as a redemption.
    @Override
    public boolean isExercised(final double presentValue, final ExerciseStrategy strategy,
            final double originalNotional, final double currentNotional, final Scenario scenario) {
        return false;
    }

    /// Returns whether the strategy is an optimal one, and the option is not defeased: which of the two the issuer
    /// pays then depends on the bond's value.
    @Override
    public boolean isExerciseRateDependent(final ExerciseStrategy strategy) {
        return super.isExerciseRateDependent(strategy) && strategy.isOptimal();
    }

    /// Returns a payment of nothing: the option is never exercised as a redemption.
    @Override
    public Cashflow getCashflowOnExercise(final LocalDate exerciseDate, final ExerciseStrategy strategy,
            final double originalNotional, final double currentNotional, final Scenario scenario) {
        return new PartialPrincipalPayment(exerciseDate, 0.0);
    }

    /// {@inheritDoc}
    ///
    /// @throws IllegalArgumentException naming the date if one has no scheduled repayment, or has the last that repays
    ///         any notional.
    @Override
    public void checkSchedule(final CashflowSchedule cashflows) {
        super.checkSchedule(cashflows);
        final SortedSet<LocalDate> repayments = repaymentDates(cashflows);
        for (final LocalDate date : ((BermudanOptionStyle) getExerciseStyle()).getExerciseDates()) {
            if (!repayments.contains(date)) {
                throw new IllegalArgumentException("options: a delivery option on " + date + ", when no repayment is "
                        + "scheduled: they are on " + repayments);
            }
            if (date.equals(repayments.last())) {
                throw new IllegalArgumentException("options: a delivery option on " + date + ", the last repayment, "
                        + "after which no bond is left to deliver");
            }
        }
    }

    /// The dates on which some notional is repaid. A payment of what is left, where nothing is, is none, so the last
    /// date is the one after which no bond is left. An uncertain payment is taken for one that repays some.
    private static SortedSet<LocalDate> repaymentDates(final CashflowSchedule cashflows) {
        final double nothing = NOTIONAL_TOLERANCE * Math.abs(cashflows.getOriginalNotional());
        final SortedSet<LocalDate> dates = new TreeSet<>();
        double left = cashflows.getOriginalNotional();
        for (final Cashflow payment : cashflows.stream().filter(Cashflow::isPrincipal)
                .sorted(Comparator.comparing(Cashflow::getScheduledDate)).toList()) {
            final double redeemed = payment.isUncertain() ? 0.0 : payment.getNotionalAmount(Scenario.empty(), left);
            if (payment.isUncertain() || Math.abs(redeemed) > nothing) {
                dates.add(payment.getScheduledDate());
            }
            left -= redeemed;
        }
        return dates;
    }

    @Override
    protected EmbeddedDeliveryOption withExerciseStyle(final OptionStyle exerciseStyleArg) {
        return new EmbeddedDeliveryOption(exerciseStyleArg, isDefeased());
    }

    /// Returns whether the other is a delivery option with the same style, defeased or not alike.
    @Override
    public boolean equals(final Object obj) {
        return obj instanceof EmbeddedDeliveryOption && super.equals(obj);
    }

    /// Returns a hash of the style and of whether the option is defeased.
    @Override
    public int hashCode() {
        return 31 * super.hashCode() + 1;
    }

    /// Returns the style, and whether the option is defeased.
    @Override
    public String toString() {
        return "EmbeddedDeliveryOption [exercise=" + getExerciseStyle() + ", isDefeased=" + isDefeased() + "]";
    }

    /// A builder of the option within an instrument's. Its dates are given by [#setBermudanOptionStyle()], whose days
    /// of notice are the market's for a call where none are given.
    ///
    /// @param <P> the instrument's builder.
    public static final class Builder<P extends OptionHostBuilder>
            extends EmbeddedOption.Builder<P, Builder<P>, EmbeddedDeliveryOption> {

        /// Makes the builder.
        ///
        /// @param adder what adds the option to the instrument's builder.
        public Builder(final NestedAdder<P, EmbeddedDeliveryOption> adder) {
            super(adder);
        }

        /// Builds the option.
        ///
        /// @return the option.
        /// @throws IncompleteBuilderException if no style was given.
        @Override
        public EmbeddedDeliveryOption build() {
            return new EmbeddedDeliveryOption(getExerciseStyle().orElseThrow(() ->
                    new IncompleteBuilderException("Must have an option style")), getIsDefeased().orElse(false));
        }

        @Override
        public Builder<P> self() {
            return this;
        }
    }
}
