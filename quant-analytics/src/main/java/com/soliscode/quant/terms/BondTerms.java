/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.OptionHostBuilder;
import com.soliscode.quant.option.WithOptionsBuilder;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.calendar.Calendar;

/// The terms of a bond (F-002 requirements R-01): the leg its holder receives, its options, and how it is quoted and
/// settled.
///
/// @param market             the market it trades in.
/// @param leg                what it pays.
/// @param options            the options embedded in it.
/// @param yieldBasis         the basis of its yield, or empty if none was given.
/// @param priceConvention    whether its price leaves out the accrued interest.
/// @param quotation          what its price is for and which cash flows its yield discounts.
/// @param settlementCalendar the calendar that settlement is counted on.
/// @param offering           what it was first sold at.
public record BondTerms(BondMarket market, Leg leg, List<EmbeddedOption> options,
        Optional<InterestRateBasis> yieldBasis, PriceConvention priceConvention, Quotation quotation,
        Calendar settlementCalendar, Offering offering) {

    /// Checks that the parts go together, and copies the options.
    ///
    /// @param market             the market it trades in.
    /// @param leg                what it pays.
    /// @param options            the options embedded in it.
    /// @param yieldBasis         the basis of its yield, or empty if none was given.
    /// @param priceConvention    whether its price leaves out the accrued interest.
    /// @param quotation          what its price is for and which cash flows its yield discounts.
    /// @param settlementCalendar the calendar that settlement is counted on.
    /// @param offering           what it was first sold at.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `leg` if the holder pays it: a short position is a negative quantity of
    ///         the bond. Or naming `options` if there are any and the leg repays no principal.
    public BondTerms {
        Objects.requireNonNull(market, "market");
        Objects.requireNonNull(leg, "leg");
        options = List.copyOf(Objects.requireNonNull(options, "options"));
        Objects.requireNonNull(yieldBasis, "yieldBasis");
        Objects.requireNonNull(priceConvention, "priceConvention");
        Objects.requireNonNull(quotation, "quotation");
        Objects.requireNonNull(settlementCalendar, "settlementCalendar");
        Objects.requireNonNull(offering, "offering");
        if (leg.side() != Side.RECEIVE) {
            throw new IllegalArgumentException("leg: a bond's leg is received, not paid");
        }
        if (!options.isEmpty() && !leg.principal().repaysNotional()) {
            throw new IllegalArgumentException("options: a leg that repays no principal has none to redeem");
        }
    }

    /// Returns a builder. The leg is required. A setting left out is taken when the terms are built: the market is
    /// [Markets#DEFAULT_BOND_MARKET], the price convention and the settlement calendar are the market's, the
    /// quotation is [Quotations#NOMINAL], and the offering price is the leg's notional. There is no yield basis and
    /// no offering yield unless one is given.
    ///
    /// @return a new builder.
    public static Builder builder() {
        return new Builder();
    }

    /// Returns a builder that holds these terms' settings. Every one counts as given, so none follows a market set
    /// afterwards.
    ///
    /// @return a new builder.
    public Builder toBuilder() {
        final Builder builder = new Builder().setMarket(market).setLeg(leg).setYieldBasis(yieldBasis)
                .setPriceConvention(priceConvention).setQuotation(quotation)
                .setSettlementCalendar(settlementCalendar).setOfferingPrice(offering.price());
        options.forEach(builder::addOption);
        offering.yield().ifPresent(builder::setOfferingYield);
        return builder;
    }

    /// A builder of [BondTerms]. Set the leg before building an option into it, since an option takes its default
    /// dates and price from the leg.
    public static final class Builder implements com.soliscode.common.core.builder.Builder<Builder, BondTerms>,
            WithOptionsBuilder<Builder>, OptionHostBuilder {

        private @Nullable BondMarket market;
        private @Nullable Leg leg;
        private final List<EmbeddedOption> options = new ArrayList<>();
        private Optional<InterestRateBasis> yieldBasis = Optional.empty();
        private @Nullable PriceConvention priceConvention;
        private Quotation quotation = Quotations.NOMINAL;
        private @Nullable Calendar settlementCalendar;
        private @Nullable Double offeringPrice;
        private OptionalDouble offeringYield = OptionalDouble.empty();

        private Builder() {
        }

        /// Sets the market the bond trades in.
        ///
        /// @param marketArg the market.
        /// @return this builder.
        public Builder setMarket(final BondMarket marketArg) {
            this.market = Objects.requireNonNull(marketArg, "market");
            return this;
        }

        /// Sets what the bond pays.
        ///
        /// @param legArg the leg.
        /// @return this builder.
        public Builder setLeg(final Leg legArg) {
            this.leg = Objects.requireNonNull(legArg, "leg");
            return this;
        }

        /// Adds an option.
        ///
        /// @param option the option.
        /// @return this builder.
        @Override
        public Builder addOption(final EmbeddedOption option) {
            options.add(Objects.requireNonNull(option, "option"));
            return this;
        }

        /// Returns the options added so far.
        ///
        /// @return the options, unmodifiable.
        @Override
        public List<EmbeddedOption> getOptions() {
            return List.copyOf(options);
        }

        /// Sets the basis of the bond's yield.
        ///
        /// @param yieldBasisArg the basis.
        /// @return this builder.
        public Builder setYieldBasis(final InterestRateBasis yieldBasisArg) {
            return setYieldBasis(Optional.of(yieldBasisArg));
        }

        /// Sets the basis of the bond's yield, or clears it.
        ///
        /// @param yieldBasisArg the basis, or empty for none.
        /// @return this builder.
        public Builder setYieldBasis(final Optional<InterestRateBasis> yieldBasisArg) {
            this.yieldBasis = Objects.requireNonNull(yieldBasisArg, "yieldBasis");
            return this;
        }

        /// Sets whether the bond's price leaves out the accrued interest.
        ///
        /// @param priceConventionArg the price convention.
        /// @return this builder.
        public Builder setPriceConvention(final PriceConvention priceConventionArg) {
            this.priceConvention = Objects.requireNonNull(priceConventionArg, "priceConvention");
            return this;
        }

        /// Sets how the bond is quoted.
        ///
        /// @param quotationArg the quotation.
        /// @return this builder.
        public Builder setQuotation(final Quotation quotationArg) {
            this.quotation = Objects.requireNonNull(quotationArg, "quotation");
            return this;
        }

        /// Sets the calendar that settlement is counted on.
        ///
        /// @param settlementCalendarArg the calendar.
        /// @return this builder.
        public Builder setSettlementCalendar(final Calendar settlementCalendarArg) {
            this.settlementCalendar = Objects.requireNonNull(settlementCalendarArg, "settlementCalendar");
            return this;
        }

        /// Sets the price the bond was first sold at.
        ///
        /// @param offeringPriceArg the price, for the original notional.
        /// @return this builder.
        public Builder setOfferingPrice(final double offeringPriceArg) {
            this.offeringPrice = offeringPriceArg;
            return this;
        }

        /// Sets the yield the bond was first sold at.
        ///
        /// @param offeringYieldArg the yield, as a decimal.
        /// @return this builder.
        public Builder setOfferingYield(final double offeringYieldArg) {
            this.offeringYield = OptionalDouble.of(offeringYieldArg);
            return this;
        }

        /// Returns the leg's maturity, which an option expires on by default.
        ///
        /// @return the date, or empty if no leg is set or it is perpetual.
        @Override
        public Optional<LocalDate> getMaturityDate() {
            return leg != null && leg.maturity() instanceof Maturity.Dated dated
                    ? Optional.of(dated.date()) : Optional.empty();
        }

        /// Returns the leg's notional, which is an option's default price.
        ///
        /// @return the notional, or empty if no leg is set.
        @Override
        public Optional<Double> getOriginalNotional() {
            return leg != null ? Optional.of(leg.notional()) : Optional.empty();
        }

        @Override
        public int getDefaultCallNoticeDays() {
            return marketOrDefault().getDefaultCallNoticeDays();
        }

        @Override
        public Builder self() {
            return this;
        }

        @Override
        public Builder copy() {
            final Builder copy = new Builder();
            copy.market = market;
            copy.leg = leg;
            copy.options.addAll(options);
            copy.yieldBasis = yieldBasis;
            copy.priceConvention = priceConvention;
            copy.quotation = quotation;
            copy.settlementCalendar = settlementCalendar;
            copy.offeringPrice = offeringPrice;
            copy.offeringYield = offeringYield;
            return copy;
        }

        /// Builds the terms.
        ///
        /// @return the terms.
        /// @throws com.soliscode.common.core.builder.IncompleteBuilderException naming `leg` if it was not given.
        /// @throws IllegalArgumentException as the record's constructor does.
        @Override
        public BondTerms build() {
            final Leg terms = Required.setting(leg, "leg");
            final BondMarket itsMarket = marketOrDefault();
            return new BondTerms(itsMarket, terms, options, yieldBasis,
                    priceConvention != null ? priceConvention : itsMarket.getDefaultPriceConvention(), quotation,
                    settlementCalendar != null ? settlementCalendar : itsMarket.getDefaultCalendar(),
                    new Offering(offeringPrice != null ? offeringPrice : terms.notional(), offeringYield));
        }

        private BondMarket marketOrDefault() {
            return market != null ? market : Markets.DEFAULT_BOND_MARKET;
        }
    }
}
