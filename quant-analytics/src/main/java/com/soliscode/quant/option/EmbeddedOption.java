/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

import com.soliscode.common.core.builder.NestedAdder;
import com.soliscode.common.core.builder.NestedBuilder;
import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;

/**
 * <p>
 * The interface for all embedded options./p>
 * <p>
 * An embedded option is a feature that is included in a financial instrument or
 * contract, allowing the holder or issuer of the instrument to take certain
 * actions at specified times or under certain conditions. The option is said to
 * be "embedded" because it is an integral part of the instrument or contract,
 * rather than a separate entity that can be traded on its own.</p>
 *
 * <p>All instances of {@code EmbeddedOption} are immutable.</p>
 *
 * @author evanbergstrom
 * @since 1.0.0
  */
public abstract class EmbeddedOption {

    /// The order of the evaluations in a walk: by date, and on one date a certain redemption, then the issuer's
    /// options, those that redeem in full before those that redeem in part, then the holder's (F-006 design section
    /// 3.5). The walk goes backward, so on a date it values the holder's choice first and the issuer then decides on
    /// the value left to it: the call is decided first, since the issuer's notice precedes the holder's election. A
    /// full redemption is decided on what a partial one leaves, and leaves nothing for it to redeem, and a certain
    /// one takes place whatever is decided. Options of one kind keep the order they were given in.
    private static final Comparator<EmbeddedOptionEval> WALK_ORDER = Comparator
            .comparing(EmbeddedOptionEval::getDate)
            .thenComparing(e -> !e.getOption().isCertain())
            .thenComparing(e -> e.getOption().isHolderOption())
            .thenComparing(e -> e.getOption().isPartialRedemption());

    private final OptionStyle exerciseStyle;
    private final boolean isDefeased;

    /**
     * The constructor that will be used by all the subclasses to initialize the instance.
     *
     * @param exerciseStyleArg The style of option exercise (see {@link OptionStyle}).
     * @param isDefeasedArg If the option has been defeased (is not longer exercisable).
     * @throws NullPointerException if the {@code exerciseStyleArg} argument is null.
     */
    public EmbeddedOption(final OptionStyle exerciseStyleArg, final boolean isDefeasedArg) {
        Preconditions.notNull(exerciseStyleArg, "exerciseStyle");
        this.exerciseStyle = exerciseStyleArg;
        this.isDefeased = isDefeasedArg;
    }

    /**
     * The hash code for all subclasses of `EmbeddedOption` will be based on both the 'exercise style' and 'is defeased'
     * fields.
     *
     * @return the hash code.
     */
    @Override
    public int hashCode() {
        return Objects.hash(exerciseStyle, isDefeased);
    }

    /**
     * The equality comparison for all subclasses of `EmbeddedOption` will be based on both the 'exercise style' and
     * 'is defeased' fields.
     *
     * @return `true` if the arguments are equal to each other and `false` otherwise.
     */
    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof EmbeddedOption other)) {
            return false;
        }
        return Objects.equals(exerciseStyle, other.exerciseStyle) && isDefeased == other.isDefeased;
    }

    /**
     * Determines if the option has not yet expired. This is not the same as an options that is exercisable. The option
     * may not yet be exercisable but still be one of the remaining options in the instrument.
     *
     * @param tradeDate The date on which to determine if the option is remaining.
     * @return Returns {@code true} if the option is remaining and {@code false} if it is not.
     */
    public boolean isRemaining(final LocalDate tradeDate) {
        return !tradeDate.isAfter(exerciseStyle.getLastNoticeDate()) && !isDefeased();
    }

    /**
     * Gets the dates that the option can be exercised that should be considered when computing the present value of
     * the option. For options that do not depend on market factors other than the discount rate, the first exercise
     * date will be the optimum date if the option is in the money.
     *
     * @param tradeDate   The trade date.
     * @return A list of exercise dates.
     */
    public List<LocalDate> getExerciseDates(final LocalDate tradeDate) {
        return exerciseStyle.getExerciseDates(tradeDate);
    }

    /**
     * Gets all the option evaluations for the option based upon the dates on which the present value is calculated
     * in the valuation model.
     *
     * @param tradeDate   the date the bond is traded.
     * @param modelDates  the dates the pv is evaluated by the model.
     * @return a list of option evaluations for the option.
     */
    public List<EmbeddedOptionEval> getEvaluationsForModel(final LocalDate tradeDate,
            final List<LocalDate> modelDates) {
        return exerciseStyle.getEvaluationsForModel(this, tradeDate, modelDates);
    }

    /**
     * Determines if exercise of the option results in a full redemption of all the outstanding notional amount.
     *
     * @return {@code true} if the option is a full redemption option, {@code false} if ti is not.
     */
    public abstract boolean isFullRedemption();


    /**
     * Determines if exercise of the option results in a partial redemption of the outstanding notional amount.
     *
     * @return {@code true} if the option is a partial redemption option, {@code false} if ti is not.
     */
    public final boolean isPartialRedemption() {
        return !isFullRedemption();
    }

    /**
     * Used to determine if the option can be exercised by the issuer of the security.
     *
     * @return Returns true if the option can be exercised by the issuer, false if it can be exercised by the holder.
     */
    public abstract boolean isIssuerOption();

    /**
     * Used to determine if the option can be exercised by the holder of the security.
     *
     * @return Returns true if the option can be exercised by the holder, false if it can be exercised by the issuer.
     */
    public abstract boolean isHolderOption();

    /**
     * This method is used to determine if the embedded option will be exercised based upon the current present value of
     * instrument.
     * <p>
     * An implementation that reads the present value or the scenario under a strategy must keep
     * {@link #isExerciseRateDependent(ExerciseStrategy)} {@code true} for that strategy (F-007 requirements R-20).
     * <p>
     * A bond of negative notional is asked for by its size: the notionals are positive, and the present value is that
     * of the same bond of positive notional. So a price, and the amount of a partial call, are sizes too.
     *
     * @param presentValue     The present value of the bond at the time of option exercise.
     * @param strategy         The strategy to use when evaluating the exercise of the option.
     * @param originalNotional The original notional amount;
     * @param currentNotional  The current notional amount on the date of exercise.
     * @param scenario         The market scenario to use.
     * @return {@code true} if the option will be exercised, {@code false} if ti will not.
     */
    public abstract boolean isExercised(double presentValue, ExerciseStrategy strategy, double originalNotional,
            double currentNotional, Scenario scenario);

    /// Whether the option will be exercised on a date, as [#isExercised(double, ExerciseStrategy, double, double,
    /// Scenario)] says of an option whose terms are the same on every date. The walks ask this one. An option whose
    /// price differs by date overrides it.
    ///
    /// @param exerciseDate     the date of exercise.
    /// @param presentValue     the present value of the bond on it.
    /// @param strategy         the strategy to use.
    /// @param originalNotional the original notional.
    /// @param currentNotional  the notional on the date.
    /// @param scenario         the market scenario to use.
    /// @return `true` if the option will be exercised.
    public boolean isExercised(final LocalDate exerciseDate, final double presentValue,
            final ExerciseStrategy strategy, final double originalNotional, final double currentNotional,
            final Scenario scenario) {
        return isExercised(presentValue, strategy, originalNotional, currentNotional, scenario);
    }

    /// Whether the option is the right to meet a scheduled repayment by delivering bonds, rather than to redeem more
    /// ([EmbeddedDeliveryOption]). It is never one of a walk's evaluations ([#remainingEvaluations]): a walk that
    /// models rates takes its dates from [#deliveryDates].
    ///
    /// @return `true` for a delivery option, `false` for any other (the default).
    public boolean isDelivery() {
        return false;
    }

    /// Refuses a schedule of cash flows that the option cannot be exercised beside. An instrument calls it when it is
    /// built, for each of its options. By default an option goes with any schedule.
    ///
    /// @param cashflows the instrument's cash flows.
    /// @throws IllegalArgumentException if the option does not go with them.
    public void checkSchedule(final CashflowSchedule cashflows) {
        Objects.requireNonNull(cashflows, "cashflows");
    }

    /// Whether the option's exercise under a strategy depends on the value of the bond, and so on rates (F-007
    /// requirements R-20): whether [#isExercised] can answer differently for different values or scenarios. A certain
    /// redemption is exercised on its date, and a defeased option is never exercised, so neither depends on rates. By
    /// default any other option does, so that an option type of a caller's own is valued on the rate lattice
    /// (requirements D-7). A subclass whose exercise does not read its value under some strategies may say so.
    ///
    /// @param strategy the strategy the option convention gives the option
    /// @return `true` if the exercise depends on rates under the strategy
    /// @throws NullPointerException if `strategy` is null
    public boolean isExerciseRateDependent(final ExerciseStrategy strategy) {
        Objects.requireNonNull(strategy, "strategy");
        return !isCertain() && !isDefeased();
    }

    /// Whether a walk over a list of options considers this one under an option convention: it is certain, or the
    /// convention includes it (F-007 requirements R-21). [#remainingEvaluations], [#remainingEvaluationsForModel],
    /// [OptionConvention#includedOptions] and `Bond.hasRateDependentOptions(OptionConvention)` read this one test,
    /// beside their own tests of whether the option is remaining or defeased.
    ///
    /// @param convention the option convention
    /// @param options    every option of the bond, this one among them
    /// @return `true` if the option is certain or the convention includes it
    /// @throws NullPointerException if `convention` or `options` is null
    public boolean isConsideredBy(final OptionConvention convention, final List<EmbeddedOption> options) {
        Objects.requireNonNull(convention, "convention");
        Objects.requireNonNull(options, "options");
        return isCertain() || convention.includeOption(this, options);
    }

    /**
     * This method generates the cashflow that will be paid to the holder of the instrument if the option is exercised.
     * This will most commonly be an instance of {@code PrincipalPayment}. In the case of a full call, it will be a
     * principal payment for the full amount of the current notional. For a bond of negative notional it is asked for by
     * the notional's size, as {@link #isExercised} is, and the bond pays the amount with the notional's sign.
     *
     * @param exerciseDate     The date that the option is exercised on.
     * @param strategy         The strategy to use when evaluating the exercise of the option.
     * @param originalNotional The original notional amount of the instrument.
     * @param currentNotional  The current notional amount of the instrument.
     * @param scenario         The market scenario to use.
     * @return The cashflow paid to the holder of the instrument.
     */
    public abstract Cashflow getCashflowOnExercise(LocalDate exerciseDate, ExerciseStrategy strategy,
            double originalNotional, double currentNotional, Scenario scenario);

    /**
     * Gets the first date that the option can be exercised.
     *
     * @return the start date of the option.
     */
    public LocalDate getInitialExerciseDate() {
        return exerciseStyle.getInitialExerciseDate();
    }

    /**
     * Gets the last date that the option can be exercised.
     *
     * @return the end date of the options.
     */
    public LocalDate getExpirationDate() {
        return exerciseStyle.getExpirationDate();
    }

    /**
     * Gets the exercise style for the option.
     *
     * @return the exercise style.
     * @see OptionStyle
     */
    public OptionStyle getExerciseStyle() {
        return exerciseStyle;
    }

    /**
     * Gets the number of days of notice required before the option can be exercised.
     *
     * @return the number of notice days for the option.
     */
    public int getNoticeDays() {
        return exerciseStyle.getNoticeDays();
    }

    /// Whether the option is a certain redemption rather than a choice: a redemption on its date at its price that
    /// takes place whatever the option convention says, such as a pre-refunding ([EmbeddedPrerefunding],
    /// G-15(c)(iv)(E)) or a mandatory tender ([EmbeddedMandatoryTender], G-15(c)(iv)(C)). The yield walk includes a
    /// certain redemption under every option convention and exercises it on its date (F-006 design section 3.5); an
    /// earlier option that is not defeased can still be exercised before it (requirements D-5).
    ///
    /// @return `true` for a certain redemption, `false` for an option that is a choice (the default)
    public boolean isCertain() {
        return false;
    }

    /// Gets a copy of this option whose exercise style has the given days of notice after trade (F-006 requirements
    /// D-6), every other field the same; the bond gives its market's days to its options this way when it is built.
    ///
    /// @param noticeAfterTradeDays the days after the trade date before notice can first be given
    /// @return the option with those days; this option if its style already has them
    /// @throws IllegalArgumentException if `noticeAfterTradeDays` is negative
    public EmbeddedOption withNoticeAfterTradeDays(final int noticeAfterTradeDays) {
        final OptionStyle style = exerciseStyle.withNoticeAfterTradeDays(noticeAfterTradeDays);
        return style.equals(exerciseStyle) ? this : withExerciseStyle(style);
    }

    /// Gets a copy of this option whose exercise style has its market's days of notice after trade, not given (F-006
    /// design 10.5), every other field the same: the bond gives its market's days this way when it is built, to an
    /// option whose style has none given, and the option takes another market's days when reused there.
    ///
    /// @param noticeAfterTradeDays the market's days after the trade date before notice can first be given
    /// @return the option with those days, not given; this option if its style already has them, not given
    /// @throws IllegalArgumentException if `noticeAfterTradeDays` is negative
    public EmbeddedOption withMarketNoticeAfterTradeDays(final int noticeAfterTradeDays) {
        final OptionStyle style = exerciseStyle.withMarketNoticeAfterTradeDays(noticeAfterTradeDays);
        return style.equals(exerciseStyle) ? this : withExerciseStyle(style);
    }

    /// Gets a copy of this option with another exercise style, every other field the same. A subclass overrides it
    /// to return its own type.
    ///
    /// @param exerciseStyleArg the exercise style of the copy
    /// @return the copy
    protected abstract EmbeddedOption withExerciseStyle(OptionStyle exerciseStyleArg);

    /**
     * Determines if the call has been defeased. Defeased calls can no longer be exercised.
     *
     * @return {@code true} if the call is defeased, {@code false} if it is not.
     */
    public boolean isDefeased() {
        return isDefeased;
    }

    /**
     * Gets a list of the factor keys that are required in a Scenario object used with this
     * option. This includes the {@link EmbeddedOption#isExercised} and
     * {@link EmbeddedOption#getCashflowOnExercise} methods for this option.
     * @return A list of the factor keys.
     */
    public Collection<Symbol<?>> getScenarioFactorKeys() {
        return Collections.emptyList();
    }

    /**
     * This is the base class for Builder classes for subclasses of {@code EmbeddedOption}. It handles
     * copy semantics and setter methods for the fields of {@code EmbeddedOption}.
     *
     * @param <P> The Builder class for the bond this option will be added to.
     * @param <B> The most derived builder class that instances will be created of.
     * @param <C> The instrument class that is created by this builder.
     * @see com.soliscode.common.core.builder.Builder
     */
    public abstract static class Builder<P extends OptionHostBuilder,
                                         B extends Builder<P, B, C>,
                                         C extends EmbeddedOption>
            extends NestedBuilder<P, B, C> {

        /** The default original notional amount to use if it hasn't been set into the bond builder. */
        protected static final double DEFAULT_ORIGINAL_NOTIONAL = 100.0;

        private Optional<OptionStyle> exerciseStyleOption = Optional.empty();
        private Optional<Boolean> isDefeasedOption = Optional.empty();

        /**
         * This constructor for the embedded option builder. This constructor must be called in all subclasses.
         *
         * @param adder The nested adder object that will add the {@code EmbeddedOption} object this builder
         *              produces to the parent builder
         */
        protected Builder(final NestedAdder<P, C> adder) {
            super(adder);
        }

        /**
         * Sets the exercise style of the option into the builder.
         *
         * @param optionStyle The option style for the option.
         * @return An instance of the builder.
         * @see OptionStyle
         */
        public final B setExerciseStyle(final OptionStyle optionStyle) {
            exerciseStyleOption = Optional.of(optionStyle);
            return self();
        }

        /**
         * Gets the exercise style for the option is it has been set into the builder.
         *
         * @return An {@code Optional} containing the exercise style of the option if it has been set, or
         * {@code Optional.empty()} if it has not.
         */
        public Optional<OptionStyle> getExerciseStyle() {
            return exerciseStyleOption;
        }

        /**
         * Sets if the option has been defeased into the builder.
         *
         * @param isDefeased The state of the defeasement of the option.
         * @return An instance of the builder.
         */
        public final B setIsDefeased(final boolean isDefeased) {
            isDefeasedOption = Optional.of(isDefeased);
            return self();
        }

        /**
         * Gets the state of the defeasement of the option.
         *
         * @return An {@code Optional} containing the state of the defeasement of the option if it has been set, or
         * {@code Optional.empty()} if it has not.
         */
        public Optional<Boolean> getIsDefeased() {
            return isDefeasedOption;
        }

        /**
         * Gets the default call notice days of the parent builder: those of its market, or of the default bond
         * market when none has been set. An exercise style given no notice days takes these. Since #78 this
         * replaces {@code getMarket()}: the market of a bond's builder is read from the parent,
         * {@code getAdder().getParent().getMarket()}.
         *
         * @return The parent's default call notice days ({@link OptionHostBuilder#getDefaultCallNoticeDays()}).
         */
        public int getDefaultCallNoticeDays() {
            return getAdder().getParent().getDefaultCallNoticeDays();
        }

        /**
         * Gets the maturity date that has been set into the parent builder, if any.
         *
         * @return An `Optional` containing the maturity date if it has been set, or `Optional.empty()` if it has not.
         */
        public Optional<LocalDate> getMaturityDate() {
            return getAdder().getParent().getMaturityDate();
        }

        /**
         * Creates a nested builder for an `AmericanOptionStyle`.
         * @return an instance of {@link AmericanOptionStyle.Builder}.
         */
        public final AmericanOptionStyle.Builder<B> setAmericanOptionStyle() {
            NestedAdder<B, AmericanOptionStyle> adder = new NestedAdder<>(self(), this::setExerciseStyle);
            return new AmericanOptionStyle.Builder<>(adder);
        }

        /**
         * Creates a nested builder for an `EuropeanOptionStyle`.
         * @return an instance of {@link EuropeanOptionStyle.Builder}.
         */
        public final EuropeanOptionStyle.Builder<B> setEuropeanOptionStyle() {
            NestedAdder<B, EuropeanOptionStyle> adder = new NestedAdder<>(self(), this::setExerciseStyle);
            return new EuropeanOptionStyle.Builder<>(adder);
        }

        /**
         * Creates a nested builder for an `BermudanOptionStyle`.
         * @return an instance of {@link BermudanOptionStyle.Builder}.
         */
        public final BermudanOptionStyle.Builder<B> setBermudanOptionStyle() {
            NestedAdder<B, BermudanOptionStyle> adder = new NestedAdder<>(self(), this::setExerciseStyle);
            return new BermudanOptionStyle.Builder<>(adder);
        }

        /// Returns the default price of an option: the size of the instrument's original notional, or
        /// [#DEFAULT_ORIGINAL_NOTIONAL] if it has not been set.
        ///
        /// @param parent the instrument's builder.
        /// @return the default, not negative.
        static double defaultNotional(final OptionHostBuilder parent) {
            return Math.abs(parent.getOriginalNotional().orElse(DEFAULT_ORIGINAL_NOTIONAL));
        }
    }

    /// Gets the dates on which a scheduled repayment may be met by delivering bonds, where that depends on their value:
    /// those of the delivery options ([#isDelivery()]) that are remaining, that the convention considers, and to which
    /// it gives an optimal strategy.
    ///
    /// @param options    the options.
    /// @param tradeDate  the date the bond is traded.
    /// @param convention the option convention to use.
    /// @return the dates, in order, each once.
    public static List<LocalDate> deliveryDates(final List<EmbeddedOption> options, final LocalDate tradeDate,
            final OptionConvention convention) {
        return options.stream()
                .filter(opt -> opt.isDelivery() && opt.isRemaining(tradeDate)
                        && opt.isConsideredBy(convention, options)
                        && convention.getStrategyForOption(opt).isOptimal())
                .flatMap(opt -> opt.getExerciseDates(tradeDate).stream())
                .distinct().sorted().toList();
    }

    /**
     * Get all the remaining evaluations for the options and returns them in order of increasing dates.
     * A delivery option ({@link #isDelivery()}) has none.
     * @param options the options.
     * @param tradeDate the date the bond is traded.
     * @return all the options evaluations in sorted order.
     */
    public static List<EmbeddedOptionEval> remainingEvaluations(final List<EmbeddedOption> options,
            final LocalDate tradeDate) {
        return remainingEvaluations(options, tradeDate, OptionConventions.ALL_OPTIMAL);
    }

    /**
     * Get all the remaining evaluations for the options based upon the option convention and returns them in order
     * of increasing dates. A certain redemption ({@link #isCertain()}) is included whatever the convention says. On
     * one date a certain redemption comes first, then the issuer's full redemptions, its partial ones, and the
     * holder's options, the order the walk's backward pass needs for the call to be decided first (F-006 design
     * section 3.5). Options of one kind keep the order of the list. A delivery option ({@link #isDelivery()}) has none.
     *
     * @param options the options.
     * @param tradeDate the date the bond is traded.
     * @param convention the options convention to use.
     * @return all the options evaluations in sorted order.
     */
    public static List<EmbeddedOptionEval> remainingEvaluations(final List<EmbeddedOption> options,
            final LocalDate tradeDate, final OptionConvention convention) {
        return options.stream()
                .filter(opt -> !opt.isDelivery() && opt.isRemaining(tradeDate)
                        && opt.isConsideredBy(convention, options))
                .flatMap(opt -> opt.getExerciseDates(tradeDate).stream()
                        .map(d -> new EmbeddedOptionEval(d, opt)))
                .sorted(WALK_ORDER)
                .collect(Collectors.toList());
    }

    /**
     * Get all the remaining evaluations for the options based upon the option convention and the dates on which the
     * present value is evaluated by the model. As in {@link #remainingEvaluations}, a certain redemption
     * ({@link #isCertain()}) is included whatever the convention says, and the options of one date are in the
     * same order (F-006 design section 3.5, F-007 requirements R-15). An American option is evaluated on
     * each model date in its window, where {@link #remainingEvaluations} takes its earliest exercise date only. A
     * delivery option ({@link #isDelivery()}) has none.
     *
     * @param options the options.
     * @param tradeDate the date the bond is traded.
     * @param convention the options convention to use.
     * @param modelDates the dates the model will compute the present value for.
     * @return all the options evaluations in sorted order.
     */
    public static List<EmbeddedOptionEval> remainingEvaluationsForModel(final List<EmbeddedOption> options,
            final LocalDate tradeDate, final OptionConvention convention, final List<LocalDate> modelDates) {
        final List<EmbeddedOptionEval> evals = options.stream()
                .filter(opt -> !opt.isDelivery() && opt.isRemaining(tradeDate)
                        && opt.isConsideredBy(convention, options))
                .flatMap(opt -> opt.getEvaluationsForModel(tradeDate, modelDates).stream())
                .sorted(WALK_ORDER)
                .collect(Collectors.toList());
        return evals;
    }
}
