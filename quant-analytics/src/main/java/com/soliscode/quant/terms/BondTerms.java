/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedSinkingOption;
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

    /// Checks that the parts go together, and copies the options. An option that does not say how many days after the
    /// trade its notice is given takes its market's ([com.soliscode.quant.market.MarketConvention]).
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
    ///         the bond. Or naming `options` if there are any and the leg repays no principal, or if one
    ///         does not go with its cash flows, as an option of a sinking fund on a date without a repayment does not.
    ///         Or naming `yieldBasis` if the leg is perpetual and the basis's compounding is not geometric.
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
        if (leg.maturity() instanceof Maturity.Perpetual
                && !yieldBasis.map(basis -> basis.getCompounding().isGeometric()).orElse(true)) {
            throw new IllegalArgumentException("yieldBasis: a perpetual bond has no yield on "
                    + yieldBasis.orElseThrow().getCompounding().name() + " compounding");
        }
        final int noticeAfterTradeDays = market.getMarketConvention().getNoticeAfterTradeDays();
        checkOptions(leg, options);
        options = options.stream().map(option -> option.getExerciseStyle().isNoticeAfterTradeDaysGiven()
                ? option : option.withMarketNoticeAfterTradeDays(noticeAfterTradeDays)).toList();
    }

    /// Refuses options that do not go with the leg's cash flows, where it has some that can be made.
    private static void checkOptions(final Leg leg, final List<EmbeddedOption> options) {
        if (options.isEmpty()) {
            return;
        }
        final LegCashflows cashflows = CashflowGenerator.generate(leg, options);
        // An option's price is for the real notional, so it is checked against the real cash flows.
        final CashflowSchedule schedule = cashflows.indexed().map(IndexedLeg::realCashflows)
                .orElse(cashflows.schedule());
        for (final EmbeddedOption option : options) {
            option.checkSchedule(schedule);
            if (option instanceof EmbeddedSinkingOption sinking) {
                // Beside no scheduled payment the option would pass for one alone.
                for (final CouponPeriod period : cashflows.couponPeriods()) {
                    checkMoved(sinking, period.scheduled().getEndDate(), period.accrual().getEndDate());
                }
                if (leg.maturity() instanceof Maturity.Dated maturity) {
                    checkMoved(sinking, maturity.date(), cashflows.redemptionDate());
                }
            }
        }
    }

    /// Refuses an extra payment on a date of the schedule that the leg's adjustment moves.
    private static void checkMoved(final EmbeddedSinkingOption option, final LocalDate date, final LocalDate moved) {
        if (!date.equals(moved) && option.getDates().contains(date)) {
            throw new IllegalArgumentException("options: an extra payment on " + date
                    + ", which the leg's adjustment moves; give the date that is scheduled, " + moved);
        }
    }

    /// Returns the dates of the coupon periods that a bond with no coupon would have, where its market measures the
    /// yield of a zero in them: from the last on or before the start to the first on or after the maturity, counted
    /// back from the maturity.
    ///
    /// @return the dates, in order; empty for a bond with a coupon or no maturity, or in another market.
    public List<LocalDate> quasiCouponDates() {
        return leg.maturity() instanceof Maturity.Dated maturity
                && leg.coupons().stream().allMatch(segment -> segment.coupon().timing() == CouponTiming.NONE)
                ? BondDefaults.quasiCouponDates(market, leg.startDate(), maturity.date()) : List.of();
    }

    /// Returns a builder, which holds the default bond market's values. What it needs is a start date, a maturity and
    /// what the bond pays ([BondSettings]), or a leg given whole.
    ///
    /// @return a new builder.
    public static Builder builder() {
        return new Builder();
    }

    /// Returns a builder that holds these terms' settings, the leg given whole. Every one counts as given, but a yield
    /// basis that the terms do not have. A market set afterwards still puts its own values in place of those that
    /// [BondSettings#setMarket(BondMarket)] names, and leaves the leg.
    ///
    /// @return a new builder.
    public Builder toBuilder() {
        return new Builder().setTerms(this);
    }

    /// A builder of [BondTerms].
    public static final class Builder extends BondSettings<Builder>
            implements com.soliscode.common.core.builder.Builder<Builder, BondTerms> {

        private Builder() {
        }

        private Builder(final Builder other) {
            super(other);
        }

        @Override
        public Builder self() {
            return this;
        }

        @Override
        public Builder copy() {
            return new Builder(this);
        }

        /// Builds the terms.
        ///
        /// @return the terms.
        /// @throws com.soliscode.common.core.builder.IncompleteBuilderException naming a setting that is needed and
        ///         was not made, a yield basis among them where the leg does not say which it would be.
        /// @throws IllegalArgumentException naming settings that do not go together, or as the record's constructor
        ///         does.
        @Override
        public BondTerms build() {
            return buildTerms();
        }
    }
}
