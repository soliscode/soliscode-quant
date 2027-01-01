/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.DoubleFunction;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.calc.CashflowCalculations;
import com.soliscode.quant.calc.CompiledCashflows.Cycle;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.rate.InterestRateBasis;

/// The terms an instrument is priced by (F-001 requirements R-03): its cash flows, its embedded options and their
/// default convention, its yield basis, its price and market conventions, its accrued interest and notional at a
/// date, how its times are measured, the date each cash flow is discounted to, and whether its cash flows depend on
/// the scenario. The engine's calculation reads these and nothing else, so it does not know what kind of instrument
/// it prices.
///
/// Instances are immutable; build one with [#builder(CashflowSchedule, MarketConvention, PriceConvention)].
public final class PricingTerms {

    private final CashflowSchedule cashflows;
    private final MarketConvention marketConvention;
    private final PriceConvention priceConvention;
    private final List<EmbeddedOption> options;
    private final OptionConvention defaultOptionConvention;
    private final @Nullable InterestRateBasis yieldBasis;
    private final Function<Cashflow, LocalDate> discountTo;
    private final TimeMeasure timeMeasure;
    private final DateAmount accruedInterest;
    private final DateAmount notional;
    private final boolean scenarioDependent;
    private final @Nullable YieldView yieldView;
    private final DateAmount exerciseScale;
    private final @Nullable PerpetualTail perpetualTail;
    private final boolean spreadMeasured;
    private final boolean notionalRepaid;
    private final @Nullable DoubleFunction<CashflowSchedule> parRateCashflows;
    private final boolean parRateLinear;

    private PricingTerms(final Builder builder) {
        this.cashflows = builder.cashflows;
        this.marketConvention = builder.marketConvention;
        this.priceConvention = builder.priceConvention;
        this.options = builder.options;
        this.defaultOptionConvention = builder.defaultOptionConvention;
        this.yieldBasis = builder.yieldBasis;
        this.discountTo = builder.discountTo;
        this.timeMeasure = builder.timeMeasure;
        this.accruedInterest = builder.accruedInterest;
        this.notional = builder.notional;
        this.scenarioDependent = builder.scenarioDependent;
        this.yieldView = builder.yieldView;
        this.exerciseScale = builder.exerciseScale;
        this.perpetualTail = builder.perpetualTail;
        this.spreadMeasured = builder.spreadMeasured;
        this.notionalRepaid = builder.notionalRepaid;
        this.parRateCashflows = builder.parRateCashflows;
        this.parRateLinear = builder.parRateLinear;
    }

    /// Returns a builder for terms of these cash flows and conventions, with the defaults its setters state.
    ///
    /// @param cashflows        the cash flows.
    /// @param marketConvention the market convention.
    /// @param priceConvention  the price convention.
    /// @return a new builder.
    /// @throws NullPointerException if an argument is `null`.
    public static Builder builder(final CashflowSchedule cashflows, final MarketConvention marketConvention,
            final PriceConvention priceConvention) {
        return new Builder(cashflows, marketConvention, priceConvention);
    }

    /// Returns the cash flows, projected for a scenario where they float.
    ///
    /// @return the cash flows.
    public CashflowSchedule getCashflows() {
        return cashflows;
    }

    /// Returns the market convention.
    ///
    /// @return the market convention.
    public MarketConvention getMarketConvention() {
        return marketConvention;
    }

    /// Returns the price convention.
    ///
    /// @return the price convention.
    public PriceConvention getPriceConvention() {
        return priceConvention;
    }

    /// Returns the embedded options.
    ///
    /// @return the options, unmodifiable.
    public List<EmbeddedOption> getOptions() {
        return options;
    }

    /// Returns the option convention that decides which options are exercised where the engine's context sets none.
    ///
    /// @return the default option convention.
    public OptionConvention getDefaultOptionConvention() {
        return defaultOptionConvention;
    }

    /// Returns the yield basis.
    ///
    /// @return the yield basis, or empty if the instrument has none.
    public Optional<InterestRateBasis> getYieldBasis() {
        return Optional.ofNullable(yieldBasis);
    }

    /// Returns the function giving the date each cash flow is discounted to for a yield.
    ///
    /// @return the discount-to function.
    public Function<Cashflow, LocalDate> getDiscountTo() {
        return discountTo;
    }

    /// Returns how the instrument's times are measured for a yield.
    ///
    /// @return the time measure.
    public TimeMeasure getTimeMeasure() {
        return timeMeasure;
    }

    /// Returns the accrued interest at a date. By default it is the schedule's: from a coupon's ex-coupon date, the
    /// interest accrued less the coupon, a negative amount that the seller pays the buyer.
    ///
    /// @param date     the date.
    /// @param scenario the scenario that floating cash flows are read from.
    /// @return the accrued interest.
    public double accruedInterest(final LocalDate date, final Scenario scenario) {
        return accruedInterest.at(date, scenario);
    }

    /// Returns the notional outstanding at a date.
    ///
    /// @param date     the date.
    /// @param scenario the scenario that floating cash flows are read from.
    /// @return the notional.
    public double notional(final LocalDate date, final Scenario scenario) {
        return notional.at(date, scenario);
    }

    /// Whether the cash flows depend on the scenario, as a floating coupon does.
    ///
    /// @return `true` if they do.
    public boolean isScenarioDependent() {
        return scenarioDependent;
    }

    /// Returns how the instrument is quoted, where its price and yield are not of its money cash flows.
    ///
    /// @return the view, or empty where a price is for the cash flows themselves.
    public Optional<YieldView> getYieldView() {
        return Optional.ofNullable(yieldView);
    }

    /// Returns what an option's exercise price is multiplied by, at an exercise date, to be money. By default it is
    /// 1.
    ///
    /// @param date     the exercise date.
    /// @param scenario the scenario that an index is read from.
    /// @return the scale.
    public double exerciseScale(final LocalDate date, final Scenario scenario) {
        return exerciseScale.at(date, scenario);
    }

    /// Returns what follows the last cash flow of a perpetual instrument.
    ///
    /// @return the tail, or empty for an instrument that ends.
    public Optional<PerpetualTail> getPerpetualTail() {
        return Optional.ofNullable(perpetualTail);
    }

    /// Returns whether a spread over the discount curve, or a yield, measures the instrument's value
    /// ([Builder#setSpreadMeasured(boolean)]).
    ///
    /// @return `true` if it does.
    public boolean isSpreadMeasured() {
        return spreadMeasured;
    }

    /// Returns whether the instrument repays its notional, and so has a life ([Builder#setNotionalRepaid(boolean)]).
    ///
    /// @return `true` if it does.
    public boolean isNotionalRepaid() {
        return notionalRepaid;
    }

    /// Returns the cash flows that the instrument would have at each rate that could be its par rate
    /// ([Builder#setParRate(DoubleFunction, boolean)]).
    ///
    /// @return the cash flows at a rate, or empty for an instrument with no par rate.
    public Optional<DoubleFunction<CashflowSchedule>> getParRateCashflows() {
        return Optional.ofNullable(parRateCashflows);
    }

    /// Returns whether the cash flows of [#getParRateCashflows()] are linear in the rate.
    ///
    /// @return `true` if they are said to be.
    public boolean isParRateLinear() {
        return parRateLinear;
    }

    /// Returns whether an option of the terms has an exercise that depends on rates under a convention: one that is
    /// not defeased, that the convention considers, and whose exercise under the convention's strategy for it
    /// depends on rates (F-001 requirements R-16, design section 19.3). A model that values no such option gives no
    /// OAS for terms that have one.
    ///
    /// @param convention the option convention.
    /// @return `true` if an option's exercise depends on rates.
    /// @throws NullPointerException if `convention` is `null`.
    public boolean hasRateDependentOptions(final OptionConvention convention) {
        Objects.requireNonNull(convention, "convention");
        return options.stream().anyMatch(option -> !option.isDefeased() && option.isConsideredBy(convention, options)
                && option.isExerciseRateDependent(convention.getStrategyForOption(option)));
    }

    /// An amount of an instrument at a date, under a scenario.
    @FunctionalInterface
    public interface DateAmount {

        /// Returns the amount at a date.
        ///
        /// @param date     the date.
        /// @param scenario the scenario.
        /// @return the amount.
        double at(LocalDate date, Scenario scenario);
    }

    /// A builder of [PricingTerms].
    public static final class Builder {

        private final CashflowSchedule cashflows;
        private final MarketConvention marketConvention;
        private final PriceConvention priceConvention;
        private List<EmbeddedOption> options = List.of();
        private OptionConvention defaultOptionConvention = OptionConventions.ALL_NEVER;
        private @Nullable InterestRateBasis yieldBasis;
        private Function<Cashflow, LocalDate> discountTo;
        private TimeMeasure timeMeasure = TimeMeasure.couponPeriods(List.of());
        private DateAmount accruedInterest;
        private DateAmount notional;
        private boolean scenarioDependent;
        private @Nullable YieldView yieldView;
        private DateAmount exerciseScale = (date, scenario) -> 1.0;
        private @Nullable PerpetualTail perpetualTail;
        private boolean spreadMeasured = true;
        private boolean notionalRepaid = true;
        private @Nullable DoubleFunction<CashflowSchedule> parRateCashflows;
        private boolean parRateLinear;

        private Builder(final CashflowSchedule cashflowsArg, final MarketConvention marketConventionArg,
                final PriceConvention priceConventionArg) {
            this.cashflows = Objects.requireNonNull(cashflowsArg, "cashflows");
            this.marketConvention = Objects.requireNonNull(marketConventionArg, "marketConvention");
            this.priceConvention = Objects.requireNonNull(priceConventionArg, "priceConvention");
            this.discountTo = marketConventionArg.getDiscountTo().dateFor(cashflowsArg);
            this.accruedInterest = (date, scenario) -> CashflowCalculations.accruedInterest(cashflowsArg, date,
                    scenario);
            this.notional = (date, scenario) -> CashflowCalculations.remainingNotional(cashflowsArg, date,
                    scenario);
            this.scenarioDependent = cashflowsArg.stream().anyMatch(Cashflow::isUncertain);
        }

        /// Sets the embedded options; by default none.
        ///
        /// @param optionsArg the options.
        /// @return this builder.
        /// @throws NullPointerException if `optionsArg` or an option in it is `null`.
        public Builder setOptions(final List<EmbeddedOption> optionsArg) {
            this.options = List.copyOf(Objects.requireNonNull(optionsArg, "options"));
            return this;
        }

        /// Sets the default option convention; by default [OptionConventions#ALL_NEVER].
        ///
        /// @param conventionArg the convention.
        /// @return this builder.
        /// @throws NullPointerException if `conventionArg` is `null`.
        public Builder setDefaultOptionConvention(final OptionConvention conventionArg) {
            this.defaultOptionConvention = Objects.requireNonNull(conventionArg, "defaultOptionConvention");
            return this;
        }

        /// Sets the yield basis; by default none.
        ///
        /// @param yieldBasisArg the yield basis, or `null` for none.
        /// @return this builder.
        public Builder setYieldBasis(final @Nullable InterestRateBasis yieldBasisArg) {
            this.yieldBasis = yieldBasisArg;
            return this;
        }

        /// Sets the date each cash flow is discounted to for a yield; by default the market convention's
        /// (`MarketConvention.getDiscountTo()`: the scheduled date, the payment date, or the scheduled date but for the
        /// redemption).
        ///
        /// @param discountToArg the discount-to function.
        /// @return this builder.
        /// @throws NullPointerException if `discountToArg` is `null`.
        public Builder setDiscountTo(final Function<Cashflow, LocalDate> discountToArg) {
            this.discountTo = Objects.requireNonNull(discountToArg, "discountTo");
            return this;
        }

        /// Sets how the times are measured; by default coupon periods with no period dates.
        ///
        /// @param timeMeasureArg the time measure.
        /// @return this builder.
        /// @throws NullPointerException if `timeMeasureArg` is `null`.
        public Builder setTimeMeasure(final TimeMeasure timeMeasureArg) {
            this.timeMeasure = Objects.requireNonNull(timeMeasureArg, "timeMeasure");
            return this;
        }

        /// Sets the accrued interest at a date; by default the schedule's accrued interest.
        ///
        /// @param accruedInterestArg the accrued interest.
        /// @return this builder.
        /// @throws NullPointerException if `accruedInterestArg` is `null`.
        public Builder setAccruedInterest(final DateAmount accruedInterestArg) {
            this.accruedInterest = Objects.requireNonNull(accruedInterestArg, "accruedInterest");
            return this;
        }

        /// Sets the notional outstanding at a date; by default the schedule's remaining notional.
        ///
        /// @param notionalArg the notional.
        /// @return this builder.
        /// @throws NullPointerException if `notionalArg` is `null`.
        public Builder setNotional(final DateAmount notionalArg) {
            this.notional = Objects.requireNonNull(notionalArg, "notional");
            return this;
        }

        /// Sets whether the cash flows depend on the scenario; by default whether any of them is uncertain.
        ///
        /// @param scenarioDependentArg whether they do.
        /// @return this builder.
        public Builder setScenarioDependent(final boolean scenarioDependentArg) {
            this.scenarioDependent = scenarioDependentArg;
            return this;
        }

        /// Sets how the instrument is quoted, where its price and yield are not of its money cash flows (F-002
        /// requirements R-30); by default none, so that a price is for the cash flows themselves.
        ///
        /// @param yieldViewArg the view.
        /// @return this builder.
        /// @throws NullPointerException if `yieldViewArg` is `null`.
        public Builder setYieldView(final YieldView yieldViewArg) {
            this.yieldView = Objects.requireNonNull(yieldViewArg, "yieldView");
            return this;
        }

        /// Sets what an option's exercise price is multiplied by, at an exercise date, to be money (F-002 design
        /// section 5); by default 1. An indexed bond's is its index ratio. It is read at each exercise date in a
        /// walk, where it must be positive and finite; the interest due at an exercise is money already, and is not
        /// scaled. A yield view's own walk reads the view's scale instead ([YieldFlows#exerciseScale()]).
        ///
        /// @param exerciseScaleArg the scale.
        /// @return this builder.
        /// @throws NullPointerException if `exerciseScaleArg` is `null`.
        public Builder setExerciseScale(final DateAmount exerciseScaleArg) {
            this.exerciseScale = Objects.requireNonNull(exerciseScaleArg, "exerciseScale");
            return this;
        }

        /// Sets what follows the last cash flow of a perpetual instrument (F-002 requirements R-21); by default
        /// nothing does. The yield is then on a compounding that is geometric
        /// ([com.soliscode.quant.rate.Compounding#isGeometric()]).
        ///
        /// @param perpetualTailArg the tail.
        /// @return this builder.
        /// @throws NullPointerException if `perpetualTailArg` is `null`.
        public Builder setPerpetualTail(final PerpetualTail perpetualTailArg) {
            this.perpetualTail = Objects.requireNonNull(perpetualTailArg, "perpetualTail");
            return this;
        }

        /// Sets whether a spread over the discount curve, or a yield, measures the instrument's value (F-002 design
        /// section 8.2); by default one does. Cash flows of both signs, a swap's, can have no such spread or yield for
        /// a value, or several. Where it is `false`:
        /// - the z-spread, the option-adjusted spread, every yield, their risk measures and dates, and the price to
        ///   worst are not applicable, and so is every measure from a yield or a benchmark spread;
        /// - a z-spread or option-adjusted spread quote must be 0, and gives the value on the curves;
        /// - the effective measures hold a spread of 0, whatever the quote.
        ///
        /// @param spreadMeasuredArg whether one does.
        /// @return this builder.
        public Builder setSpreadMeasured(final boolean spreadMeasuredArg) {
            this.spreadMeasured = spreadMeasuredArg;
            return this;
        }

        /// Sets whether the instrument repays its notional; by default it does. The lives of one that does not are not
        /// applicable.
        ///
        /// @param notionalRepaidArg whether it does.
        /// @return this builder.
        public Builder setNotionalRepaid(final boolean notionalRepaidArg) {
            this.notionalRepaid = notionalRepaidArg;
            return this;
        }

        /// Sets what [Measures#PAR_RATE] is found from; by default nothing, and the measure is not applicable.
        ///
        /// @param atRate the whole instrument's cash flows at a rate, a swap's at a fixed rate of one leg, say. It is
        ///               asked at several rates, and must give the same for the same rate each time.
        /// @param linear whether every amount is linear in the rate. The par rate is then found from the values at two
        ///               rates, with no check, and it is wrong if they are not.
        /// @return this builder.
        /// @throws NullPointerException if `atRate` is `null`.
        public Builder setParRate(final DoubleFunction<CashflowSchedule> atRate, final boolean linear) {
            this.parRateCashflows = Objects.requireNonNull(atRate, "atRate");
            this.parRateLinear = linear;
            return this;
        }

        /// Builds the terms.
        ///
        /// @return the terms.
        /// @throws IllegalArgumentException naming `timeMeasure` if its period dates are not strictly increasing, or
        ///         if a `DiscountBond` measure's convention is not the market convention's or the schedule is not one
        ///         principal payment. Or naming `options` if one does not go with the cash flows
        ///         ([EmbeddedOption#checkSchedule]). For terms with a tail, naming `perpetualTail` if no cash flow is
        ///         in its cycle, if one is after it or if one in it is principal; `options` if one can be exercised
        ///         after the last cash flow; `timeMeasure` if it is a `DiscountBond` measure; or `yieldBasis` if its
        ///         compounding is not geometric.
        public PricingTerms build() {
            final List<LocalDate> dates = timeMeasure.getPeriodDates();
            for (int i = 1; i < dates.size(); i++) {
                if (!dates.get(i - 1).isBefore(dates.get(i))) {
                    throw new IllegalArgumentException("timeMeasure: the period dates are not strictly increasing: "
                            + dates.get(i - 1) + " then " + dates.get(i));
                }
            }
            if (timeMeasure instanceof TimeMeasure.DiscountBond discount) {
                if (!discount.getZeroCouponConvention().equals(marketConvention.getZeroCouponConvention())) {
                    throw new IllegalArgumentException("timeMeasure: the zero-coupon convention "
                            + discount.getZeroCouponConvention() + " is not the market convention's "
                            + marketConvention.getZeroCouponConvention());
                }
                if (cashflows.size() != 1 || !(cashflows.get(0) instanceof PrincipalPayment)) {
                    throw new IllegalArgumentException("timeMeasure: a DiscountBond measure needs a schedule of one "
                            + "principal payment, not " + cashflows.size() + " cash flows");
                }
            }
            options.forEach(option -> option.checkSchedule(cashflows));
            if (perpetualTail != null) {
                checkTail(perpetualTail);
            }
            return new PricingTerms(this);
        }

        private void checkTail(final PerpetualTail tail) {
            if (timeMeasure instanceof TimeMeasure.DiscountBond) {
                throw new IllegalArgumentException("timeMeasure: a perpetual instrument has no redemption, which a "
                        + "DiscountBond measure needs");
            }
            tail.cycle().check(cashflows, "perpetualTail");
            for (final EmbeddedOption option : options) {
                Cycle.checkExercise(option.getExpirationDate(), cashflows);
            }
            if (yieldBasis != null) {
                Cycle.checkBasis(yieldBasis);
            }
        }
    }
}
