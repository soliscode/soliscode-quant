/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.rate.InterestRateBasis;

/// A raw cash-flow schedule as a [Priceable] (F-001 requirements R-04, design section 19.3), so that cash flows with
/// no bond are priced by the engine as `calc`'s public methods price them: a schedule, a bond market, a yield basis
/// and a price convention, with optional embedded options, a function giving the date each cash flow is discounted
/// to, a [TimeMeasure], and a [YieldView] and scale of the exercise prices where it is quoted otherwise than in money.
/// Its terms take the market's convention and its default option convention, which the
/// context's convention overrides as it does a bond's.
///
/// It is immutable; build one with [#builder].
public final class CashflowInstrument implements Priceable {

    private final BondMarket market;
    private final PricingTerms terms;

    private CashflowInstrument(final Builder builder) {
        this.market = builder.market;
        final PricingTerms.Builder termsBuilder = PricingTerms.builder(builder.cashflows,
                builder.market.getMarketConvention(), builder.priceConvention)
                .setOptions(builder.options)
                .setDefaultOptionConvention(builder.market.getDefaultOptionConvention())
                .setYieldBasis(builder.yieldBasis)
                .setTimeMeasure(builder.timeMeasure);
        final Function<Cashflow, LocalDate> discountTo = builder.discountTo;
        if (discountTo != null) {
            termsBuilder.setDiscountTo(discountTo);
        }
        final YieldView yieldView = builder.yieldView;
        if (yieldView != null) {
            termsBuilder.setYieldView(yieldView);
        }
        this.terms = termsBuilder.setExerciseScale(builder.exerciseScale).build();
    }

    /// Returns a builder of an instrument.
    ///
    /// @param cashflows       the cash flows.
    /// @param market          the bond market, whose convention and default option convention the terms take.
    /// @param yieldBasis      the yield basis.
    /// @param priceConvention the price convention.
    /// @return a new builder.
    /// @throws NullPointerException if an argument is `null`.
    public static Builder builder(final CashflowSchedule cashflows, final BondMarket market,
            final InterestRateBasis yieldBasis, final PriceConvention priceConvention) {
        return new Builder(cashflows, market, yieldBasis, priceConvention);
    }

    /// Returns the bond market.
    ///
    /// @return the market.
    @Override
    public BondMarket getMarket() {
        return market;
    }

    /// Returns the terms the engine prices the cash flows by.
    ///
    /// @return the terms.
    @Override
    public PricingTerms getPricingTerms() {
        return terms;
    }

    /// A builder of [CashflowInstrument]s.
    public static final class Builder {

        private final CashflowSchedule cashflows;
        private final BondMarket market;
        private final InterestRateBasis yieldBasis;
        private final PriceConvention priceConvention;
        private List<EmbeddedOption> options = List.of();
        private @Nullable Function<Cashflow, LocalDate> discountTo;
        private TimeMeasure timeMeasure = TimeMeasure.couponPeriods(List.of());
        private @Nullable YieldView yieldView;
        private PricingTerms.DateAmount exerciseScale = (date, scenario) -> 1.0;

        private Builder(final CashflowSchedule cashflowsArg, final BondMarket marketArg,
                final InterestRateBasis yieldBasisArg, final PriceConvention priceConventionArg) {
            this.cashflows = Objects.requireNonNull(cashflowsArg, "cashflows");
            this.market = Objects.requireNonNull(marketArg, "market");
            this.yieldBasis = Objects.requireNonNull(yieldBasisArg, "yieldBasis");
            this.priceConvention = Objects.requireNonNull(priceConventionArg, "priceConvention");
        }

        /// Sets the embedded options; by default none.
        ///
        /// @param optionsArg the options, copied.
        /// @return this builder.
        /// @throws NullPointerException if `optionsArg` or an option in it is `null`.
        public Builder setOptions(final List<EmbeddedOption> optionsArg) {
            this.options = List.copyOf(Objects.requireNonNull(optionsArg, "options"));
            return this;
        }

        /// Sets the date each cash flow is discounted to; by default the market convention's
        /// (`MarketConvention.getDiscountTo()`), as `calc`'s methods take one.
        ///
        /// @param discountToArg the function.
        /// @return this builder.
        /// @throws NullPointerException if `discountToArg` is `null`.
        public Builder setDiscountTo(final Function<Cashflow, LocalDate> discountToArg) {
            this.discountTo = Objects.requireNonNull(discountToArg, "discountTo");
            return this;
        }

        /// Sets how the cash flows' times are measured; by default by coupon periods with no period dates, the
        /// yield basis's day count carrying the periods. A zero's cash flows take a `DiscountBond` measure with its
        /// period dates, for the discount-bond calculation.
        ///
        /// @param timeMeasureArg the time measure.
        /// @return this builder.
        /// @throws NullPointerException if `timeMeasureArg` is `null`.
        public Builder setTimeMeasure(final TimeMeasure timeMeasureArg) {
            this.timeMeasure = Objects.requireNonNull(timeMeasureArg, "timeMeasure");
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
        public Builder setExerciseScale(final PricingTerms.DateAmount exerciseScaleArg) {
            this.exerciseScale = Objects.requireNonNull(exerciseScaleArg, "exerciseScale");
            return this;
        }

        /// Builds the instrument.
        ///
        /// @return the instrument.
        /// @throws IllegalArgumentException naming `timeMeasure` if the time measure is refused (R-03).
        public CashflowInstrument build() {
            return new CashflowInstrument(this);
        }
    }
}
