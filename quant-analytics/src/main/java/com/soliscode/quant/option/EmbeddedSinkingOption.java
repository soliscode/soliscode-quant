/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

import java.time.LocalDate;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.common.core.builder.NestedAdder;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.model.Scenario;

/// The issuer's right to redeem more than a sinking fund's scheduled payments on given dates: a fraction of the
/// notional that the date's scheduled payment leaves (F-002 design section 7). With 100 outstanding, 5 due and a
/// fraction of 0.05, exercise retires 9.75.
///
/// An option convention exercises it as it does a partial call ([EmbeddedPartialCallOption]). It is not a call, so a
/// convention that considers full calls alone leaves it out, as the US corporate and municipal markets' do. Under
/// [ExerciseStrategy#OPTIMAL], which the default bond market's [OptionConventions#ALL_OPTIMAL] gives it, and
/// [ExerciseStrategy#ALWAYS] none of the holder's bonds is redeemed: the portion is the strategy's, so a convention
/// that takes the holder's share of the payment is
/// ```java
/// OptionConvention.builder()
///     .setDefaultStrategy(ExerciseStrategy.NEVER)
///     .setStrategy(EmbeddedFullCallOption.class, ExerciseStrategy.OPTIMAL)
///     .setStrategy(EmbeddedSinkingOption.class, ExerciseStrategy.OPTIMAL_PROPORTIONAL)
///     .build();
/// ```
/// and one that makes every extra payment of an option has [ExerciseStrategy#ALWAYS_PROPORTIONAL]. Of two such options
/// on a bond it takes the first, as of any two of one type: give one option all the dates.
///
/// A price is for the original notional, as every option's is. On a date with a scheduled payment the two have one
/// price per unit of notional, and the instrument refuses another.
public final class EmbeddedSinkingOption extends EmbeddedOption {

    /// How far the price of an extra payment may be from the scheduled one's, as a part of it.
    private static final double PRICE_TOLERANCE = 1e-9;

    /// The part of the original notional that is rounding: a payment of no more redeems nothing.
    private static final double NOTIONAL_TOLERANCE = 1e-9;

    private final List<LocalDate> dates;
    private final List<Double> fractions;
    private final List<Double> prices;

    /// Makes the option for dates that need no notice.
    ///
    /// @param datesArg     the scheduled dates on which more may be redeemed, in strictly increasing order.
    /// @param fractionsArg for each date, the fraction of the notional left after its scheduled payment, above 0 and at
    ///                     most 1.
    /// @param pricesArg    for each date, the price, for the original notional and not negative.
    /// @throws IllegalArgumentException naming the argument that is refused.
    public EmbeddedSinkingOption(final List<LocalDate> datesArg, final List<Double> fractionsArg,
            final List<Double> pricesArg) {
        this(new BermudanOptionStyle(datesArg, 0), fractionsArg, pricesArg, false);
    }

    /// Makes the option.
    ///
    /// @param exerciseStyle the dates, in strictly increasing order, and their days of notice: a [BermudanOptionStyle].
    /// @param fractionsArg  for each date, the fraction of the notional left after its scheduled payment, above 0 and
    ///                      at most 1.
    /// @param pricesArg     for each date, the price, for the original notional and not negative.
    /// @param isDefeased    whether the right has been given up.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming the argument that is refused: `exerciseStyle` of another type, `dates`
    ///         out of order, or `fractions` or `prices` with a value out of range or not one for each date.
    public EmbeddedSinkingOption(final OptionStyle exerciseStyle, final List<Double> fractionsArg,
            final List<Double> pricesArg, final boolean isDefeased) {
        super(BermudanOptionStyle.ordered(exerciseStyle), isDefeased);
        this.dates = ((BermudanOptionStyle) getExerciseStyle()).getExerciseDates();
        this.fractions = copy(fractionsArg, "fractions", dates.size());
        this.prices = copy(pricesArg, "prices", dates.size());
        for (final double fraction : fractions) {
            if (!(fraction > 0.0 && fraction <= 1.0)) {
                throw new IllegalArgumentException("fractions: each must be above 0 and at most 1: " + fraction);
            }
        }
        for (final double price : prices) {
            if (!(price >= 0.0) || Double.isInfinite(price)) {
                throw new IllegalArgumentException("prices: each must be finite and not negative: " + price);
            }
        }
    }

    private static List<Double> copy(final List<Double> values, final String name, final int size) {
        final List<Double> copy = List.copyOf(Objects.requireNonNull(values, name));
        if (copy.size() != size) {
            throw new IllegalArgumentException(name + ": there are " + copy.size() + ", for " + size + " dates");
        }
        return copy;
    }

    /// Returns the dates.
    ///
    /// @return the dates, in order, unmodifiable.
    public List<LocalDate> getDates() {
        return dates;
    }

    /// Returns the fraction that may be redeemed on each date.
    ///
    /// @return the fractions, in the order of the dates, unmodifiable.
    public List<Double> getFractions() {
        return fractions;
    }

    /// Returns the price on each date, for the original notional.
    ///
    /// @return the prices, in the order of the dates, unmodifiable.
    public List<Double> getPrices() {
        return prices;
    }

    /// Returns `false`: the option redeems a part.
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

    /// Returns whether the option is exercised on its first date. Each date may have its own price, so the walks ask by
    /// the date.
    @Override
    public boolean isExercised(final double presentValue, final ExerciseStrategy strategy,
            final double originalNotional, final double currentNotional, final Scenario scenario) {
        return isExercised(dates.getFirst(), presentValue, strategy, originalNotional, currentNotional, scenario);
    }

    /// {@inheritDoc}
    ///
    /// @throws IllegalArgumentException naming `exerciseDate` if it is not one of the option's.
    @Override
    public boolean isExercised(final LocalDate exerciseDate, final double presentValue,
            final ExerciseStrategy strategy, final double originalNotional, final double currentNotional,
            final Scenario scenario) {
        final double price = prices.get(index(exerciseDate));
        if (isDefeased()) {
            return false;
        }
        return strategy.isOptimal() ? presentValue > price * currentNotional / originalNotional : strategy.isAlways();
    }

    /// Returns whether the strategy is an optimal one, and the option is not defeased.
    @Override
    public boolean isExerciseRateDependent(final ExerciseStrategy strategy) {
        return super.isExerciseRateDependent(strategy) && strategy.isOptimal();
    }

    /// Returns the extra payment on a date: the strategy's portion of the date's fraction of the notional, at the
    /// date's price.
    ///
    /// @throws IllegalArgumentException naming `exerciseDate` if it is not one of the option's.
    @Override
    public Cashflow getCashflowOnExercise(final LocalDate exerciseDate, final ExerciseStrategy strategy,
            final double originalNotional, final double currentNotional, final Scenario scenario) {
        final int i = index(exerciseDate);
        final double redeemed = strategy.getPartialPortion().exerciseAmount(fractions.get(i) * currentNotional,
                currentNotional);
        return new PartialPrincipalPayment(exerciseDate, prices.get(i) * redeemed / originalNotional, redeemed);
    }

    private int index(final LocalDate exerciseDate) {
        final int i = Collections.binarySearch(dates, Objects.requireNonNull(exerciseDate, "exerciseDate"));
        if (i < 0) {
            throw new IllegalArgumentException("exerciseDate: " + exerciseDate + " is not one of " + dates);
        }
        return i;
    }

    /// {@inheritDoc}
    ///
    /// @throws IllegalArgumentException naming the date if a payment scheduled on it has another price. The price of an
    ///         uncertain payment is not compared, nor one after it that depends on the notional it leaves.
    @Override
    public void checkSchedule(final CashflowSchedule cashflows) {
        super.checkSchedule(cashflows);
        final double size = Math.abs(cashflows.getOriginalNotional());
        double left = cashflows.getOriginalNotional();
        boolean known = true;
        for (final Cashflow payment : cashflows.stream().filter(Cashflow::isPrincipal)
                .sorted(Comparator.comparing(Cashflow::getScheduledDate)).toList()) {
            if (payment.isUncertain()) {
                known = false;
                continue;
            }
            final int i = Collections.binarySearch(dates, payment.getScheduledDate());
            if (i >= 0) {
                final double scheduled = unitPrice(payment, left, size);
                if (known || isSamePrice(unitPrice(payment, left / 2.0, size), scheduled)) {
                    checkPrice(dates.get(i), prices.get(i) / size, scheduled);
                }
            }
            left -= payment.getNotionalAmount(Scenario.empty(), left);
        }
    }

    /// What a payment pays for each unit of notional it redeems, or NaN if it redeems none but a rounding
    /// remainder.
    private static double unitPrice(final Cashflow payment, final double left, final double size) {
        final double redeemed = payment.getNotionalAmount(Scenario.empty(), left);
        return Math.abs(redeemed) > NOTIONAL_TOLERANCE * size
                ? payment.getCashAmount(Scenario.empty(), left) / redeemed : Double.NaN;
    }

    private static boolean isSamePrice(final double price, final double other) {
        return Math.abs(price - other) <= PRICE_TOLERANCE * Math.abs(other);
    }

    private static void checkPrice(final LocalDate date, final double extra, final double scheduled) {
        // A payment that redeems nothing has no price to differ from.
        if (Double.isFinite(scheduled) && !isSamePrice(extra, scheduled)) {
            throw new IllegalArgumentException("options: an extra payment on " + date + " at " + extra
                    + " per unit of notional, where the scheduled payment is at " + scheduled);
        }
    }

    @Override
    protected EmbeddedSinkingOption withExerciseStyle(final OptionStyle exerciseStyleArg) {
        return new EmbeddedSinkingOption(exerciseStyleArg, fractions, prices, isDefeased());
    }

    /// Returns whether the other is an option of this type with the same style, fractions and prices, defeased or not
    /// alike.
    @Override
    public boolean equals(final Object obj) {
        return obj instanceof EmbeddedSinkingOption other && super.equals(obj) && fractions.equals(other.fractions)
                && prices.equals(other.prices);
    }

    /// Returns a hash of the option's parts.
    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), fractions, prices);
    }

    /// Returns the option's parts.
    @Override
    public String toString() {
        return "EmbeddedSinkingOption [fractions=" + fractions + ", prices=" + prices + ", exercise="
                + getExerciseStyle() + ", isDefeased=" + isDefeased() + "]";
    }

    /// A builder of the option within an instrument's. Its dates are given by [#setBermudanOptionStyle()], whose days
    /// of notice are the market's for a call where none are given.
    ///
    /// @param <P> the instrument's builder.
    public static final class Builder<P extends OptionHostBuilder>
            extends EmbeddedOption.Builder<P, Builder<P>, EmbeddedSinkingOption> {

        private @Nullable List<Double> fractions;
        private boolean oneFraction;
        private @Nullable List<Double> prices;
        private boolean onePrice;

        /// Makes the builder.
        ///
        /// @param adder what adds the option to the instrument's builder.
        public Builder(final NestedAdder<P, EmbeddedSinkingOption> adder) {
            super(adder);
        }

        /// Sets the fraction for every date, in place of any set before.
        ///
        /// @param fraction the fraction of the notional left after the date's scheduled payment, above 0 and at most 1.
        /// @return this builder.
        public Builder<P> setFraction(final double fraction) {
            this.fractions = List.of(fraction);
            this.oneFraction = true;
            return self();
        }

        /// Sets the fraction for each date, in place of any set before.
        ///
        /// @param fractionsArg the fractions, in the order of the dates.
        /// @return this builder.
        public Builder<P> setFractions(final List<Double> fractionsArg) {
            this.fractions = List.copyOf(Objects.requireNonNull(fractionsArg, "fractions"));
            this.oneFraction = false;
            return self();
        }

        /// Sets the price for every date, in place of any set before. By default it is the size of the instrument's
        /// original notional, which must be set before the option is added, or 100.
        ///
        /// @param price the price, for the original notional.
        /// @return this builder.
        public Builder<P> setPrice(final double price) {
            this.prices = List.of(price);
            this.onePrice = true;
            return self();
        }

        /// Sets the price for each date, in place of any set before.
        ///
        /// @param pricesArg the prices, in the order of the dates, for the original notional.
        /// @return this builder.
        public Builder<P> setPrices(final List<Double> pricesArg) {
            this.prices = List.copyOf(Objects.requireNonNull(pricesArg, "prices"));
            this.onePrice = false;
            return self();
        }

        /// Builds the option.
        ///
        /// @return the option.
        /// @throws IncompleteBuilderException if no style or no fraction was given.
        /// @throws IllegalArgumentException as the option's constructor.
        @Override
        public EmbeddedSinkingOption build() {
            final BermudanOptionStyle style = BermudanOptionStyle.ordered(getExerciseStyle().orElseThrow(() ->
                    new IncompleteBuilderException("Must have an option style")));
            if (fractions == null) {
                throw new IncompleteBuilderException("Must have a fraction");
            }
            final int size = style.getExerciseDates().size();
            final List<Double> price = prices == null
                    ? Collections.nCopies(size, defaultNotional(getAdder().getParent()))
                    : each(prices, onePrice, size);
            return new EmbeddedSinkingOption(style, each(fractions, oneFraction, size), price,
                    getIsDefeased().orElse(false));
        }

        private static List<Double> each(final List<Double> values, final boolean one, final int size) {
            return one ? Collections.nCopies(size, values.getFirst()) : values;
        }

        @Override
        public Builder<P> self() {
            return this;
        }
    }
}
