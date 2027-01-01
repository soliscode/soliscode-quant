/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/// One side's payments: what they are of, when they start and end, the coupons, the principal and the indexation
/// (F-002 requirements R-02). A bond has one leg.
///
/// A leg that exists has cash flows: its constructor makes them once to check that its parts go together, and keeps
/// none, so [CashflowGenerator#generate(Leg)] makes them again. Those of an indexed leg are
/// checked before indexation, which needs a scenario.
///
/// @param side       whether the holder receives the payments or makes them.
/// @param currency   the currency they are in.
/// @param notional   the notional at the start; every amount has its sign.
/// @param startDate  the date interest accrues from.
/// @param maturity   when the leg ends.
/// @param coupons    the coupons, in segments in order of date, the first from the start date. Each later one starts on
///                   a period end of the one before it, run to the maturity, or on any date where that one's coupon is
///                   not periodic.
/// @param principal  how the notional is repaid.
/// @param indexation how the payments follow an index, if they do.
public record Leg(Side side, Currency currency, double notional, LocalDate startDate, Maturity maturity,
        List<CouponSegment> coupons, PrincipalTerms principal, Optional<IndexationTerms> indexation) {

    /// Checks that the parts go together, and copies the coupons.
    ///
    /// @param side       whether the holder receives the payments or makes them.
    /// @param currency   the currency they are in.
    /// @param notional   the notional at the start; every amount has its sign.
    /// @param startDate  the date interest accrues from.
    /// @param maturity   when the leg ends.
    /// @param coupons    the coupons, in segments in order of date.
    /// @param principal  how the notional is repaid.
    /// @param indexation how the payments follow an index, if they do.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming the part that does not fit: a notional that is 0 or not finite;
    ///         a maturity not after the start; no segment, or one that does not start where it must; and whatever the
    ///         coupons, the schedules and the principal refuse of the dates. One whose uplift is paid with its
    ///         coupons refuses a segment without coupons (`uplift`) and an ex-coupon rule (`exCoupon`). A perpetual
    ///         leg refuses `indexation`; a last segment that does not pay each period (`coupons`), is not on a schedule
    ///         in months (`schedule`), or has a coupon that does not say from when it repeats (`coupon`); a
    ///         `lastRegularDate`; and a `principal` that is repaid otherwise than at the maturity alone.
    /// @throws com.soliscode.quant.time.calendar.YearNotCoveredException if a payment date is in a year that the
    ///         schedule's calendar does not cover.
    public Leg {
        Objects.requireNonNull(side, "side");
        Objects.requireNonNull(currency, "currency");
        Objects.requireNonNull(startDate, "startDate");
        Objects.requireNonNull(maturity, "maturity");
        coupons = List.copyOf(Objects.requireNonNull(coupons, "coupons"));
        Objects.requireNonNull(principal, "principal");
        Objects.requireNonNull(indexation, "indexation");
        if (notional == 0.0 || !Double.isFinite(notional)) {
            throw new IllegalArgumentException("notional must be finite and not 0: " + notional);
        }
        checkSegments(startDate, coupons);
        if (indexation.isPresent() && indexation.get().uplift() == UpliftPayment.WITH_COUPONS) {
            checkUplift(coupons);
        }
        if (maturity instanceof Maturity.Dated dated) {
            if (!dated.date().isAfter(startDate)) {
                throw new IllegalArgumentException("maturity " + dated.date() + " must be after startDate "
                        + startDate);
            }
            if (!coupons.getLast().startDate().isBefore(dated.date())) {
                throw new IllegalArgumentException("coupons: the segment from " + coupons.getLast().startDate()
                        + " must start before the maturity " + dated.date());
            }
            CashflowGenerator.check(notional, startDate, dated.date(), coupons, principal);
        } else {
            if (indexation.isPresent()) {
                throw new IllegalArgumentException("indexation: a perpetual leg's payments must repeat, and those that "
                        + "follow an index grow without end");
            }
            CashflowGenerator.checkPerpetual(notional, startDate, coupons, principal);
        }
    }

    /// Refuses segments that cannot pay an index's uplift with their coupons. From an ex-coupon date the seller has the
    /// coupon and the uplift in it, and no terms that were read say what the ratio of a settlement is from then.
    private static void checkUplift(final List<CouponSegment> coupons) {
        for (final CouponSegment segment : coupons) {
            if (segment.coupon().timing() == CouponTiming.NONE) {
                throw new IllegalArgumentException("uplift: a segment without coupons pays none of the uplift that "
                        + UpliftPayment.WITH_COUPONS + " pays with them");
            }
            if (segment.schedule().exCoupon().isPresent()) {
                throw new IllegalArgumentException("exCoupon: a coupon that pays the uplift, as "
                        + UpliftPayment.WITH_COUPONS + " has it, cannot go ex-coupon before it is due");
            }
        }
    }

    private static void checkSegments(final LocalDate startDate, final List<CouponSegment> coupons) {
        if (coupons.isEmpty()) {
            throw new IllegalArgumentException("coupons must hold at least one segment");
        }
        if (!coupons.getFirst().startDate().equals(startDate)) {
            throw new IllegalArgumentException("coupons: the first segment starts on "
                    + coupons.getFirst().startDate() + ", not on startDate " + startDate);
        }
        for (int i = 1; i < coupons.size(); i++) {
            if (!coupons.get(i - 1).startDate().isBefore(coupons.get(i).startDate())) {
                throw new IllegalArgumentException("coupons must be in order of date: "
                        + coupons.get(i - 1).startDate() + " then " + coupons.get(i).startDate());
            }
        }
    }

    /// Returns a builder. Every part is required but the indexation, of which there is none by default.
    ///
    /// @return a new builder.
    public static Builder builder() {
        return new Builder();
    }

    /// Returns a builder that holds this leg's parts.
    ///
    /// @return a new builder.
    public Builder toBuilder() {
        return new Builder().setSide(side).setCurrency(currency).setNotional(notional).setStartDate(startDate)
                .setMaturity(maturity).setCoupons(coupons).setPrincipal(principal).setIndexation(indexation);
    }

    /// A builder of [Leg].
    public static final class Builder implements com.soliscode.common.core.builder.Builder<Builder, Leg> {

        private @Nullable Side side;
        private @Nullable Currency currency;
        private @Nullable Double notional;
        private @Nullable LocalDate startDate;
        private @Nullable Maturity maturity;
        private List<CouponSegment> coupons = List.of();
        private @Nullable PrincipalTerms principal;
        private Optional<IndexationTerms> indexation = Optional.empty();

        private Builder() {
        }

        /// Sets whether the holder receives the payments or makes them.
        ///
        /// @param sideArg the side.
        /// @return this builder.
        public Builder setSide(final Side sideArg) {
            this.side = Objects.requireNonNull(sideArg, "side");
            return this;
        }

        /// Sets the currency.
        ///
        /// @param currencyArg the currency.
        /// @return this builder.
        public Builder setCurrency(final Currency currencyArg) {
            this.currency = Objects.requireNonNull(currencyArg, "currency");
            return this;
        }

        /// Sets the notional at the start.
        ///
        /// @param notionalArg the notional.
        /// @return this builder.
        public Builder setNotional(final double notionalArg) {
            this.notional = notionalArg;
            return this;
        }

        /// Sets the date interest accrues from.
        ///
        /// @param startDateArg the date.
        /// @return this builder.
        public Builder setStartDate(final LocalDate startDateArg) {
            this.startDate = Objects.requireNonNull(startDateArg, "startDate");
            return this;
        }

        /// Sets when the leg ends.
        ///
        /// @param maturityArg the maturity.
        /// @return this builder.
        public Builder setMaturity(final Maturity maturityArg) {
            this.maturity = Objects.requireNonNull(maturityArg, "maturity");
            return this;
        }

        /// Sets the date the leg ends on.
        ///
        /// @param maturityDate the date, before any adjustment.
        /// @return this builder.
        public Builder setMaturityDate(final LocalDate maturityDate) {
            return setMaturity(Maturity.on(maturityDate));
        }

        /// Sets the segments of the coupons, in place of any there are.
        ///
        /// @param couponsArg the segments, in order of date.
        /// @return this builder.
        public Builder setCoupons(final List<CouponSegment> couponsArg) {
            this.coupons = List.copyOf(Objects.requireNonNull(couponsArg, "coupons"));
            return this;
        }

        /// Adds a segment after those there are.
        ///
        /// @param segment the segment.
        /// @return this builder.
        public Builder addCoupons(final CouponSegment segment) {
            final List<CouponSegment> more = new ArrayList<>(coupons);
            more.add(Objects.requireNonNull(segment, "segment"));
            this.coupons = List.copyOf(more);
            return this;
        }

        /// Sets how the notional is repaid.
        ///
        /// @param principalArg the principal.
        /// @return this builder.
        public Builder setPrincipal(final PrincipalTerms principalArg) {
            this.principal = Objects.requireNonNull(principalArg, "principal");
            return this;
        }

        /// Sets how the payments follow an index.
        ///
        /// @param indexationArg the indexation.
        /// @return this builder.
        public Builder setIndexation(final IndexationTerms indexationArg) {
            return setIndexation(Optional.of(indexationArg));
        }

        /// Sets how the payments follow an index, or clears it.
        ///
        /// @param indexationArg the indexation, or empty for none.
        /// @return this builder.
        public Builder setIndexation(final Optional<IndexationTerms> indexationArg) {
            this.indexation = Objects.requireNonNull(indexationArg, "indexation");
            return this;
        }

        @Override
        public Builder self() {
            return this;
        }

        @Override
        public Builder copy() {
            final Builder copy = new Builder();
            copy.side = side;
            copy.currency = currency;
            copy.notional = notional;
            copy.startDate = startDate;
            copy.maturity = maturity;
            copy.coupons = coupons;
            copy.principal = principal;
            copy.indexation = indexation;
            return copy;
        }

        /// Builds the leg.
        ///
        /// @return the leg.
        /// @throws com.soliscode.common.core.builder.IncompleteBuilderException naming a required part that was not
        ///         given.
        /// @throws IllegalArgumentException as the record's constructor does.
        @Override
        public Leg build() {
            return new Leg(Required.setting(side, "side"), Required.setting(currency, "currency"),
                    Required.setting(notional, "notional"), Required.setting(startDate, "startDate"),
                    Required.setting(maturity, "maturity"), coupons, Required.setting(principal, "principal"),
                    indexation);
        }
    }
}
