/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms.catalog;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.market.SwapMarket;
import com.soliscode.quant.terms.FixedCouponTerms;
import com.soliscode.quant.terms.FloatingCouponTerms;
import com.soliscode.quant.terms.ScheduleTerms;

/// A type of interest-rate swap, of a fixed leg against a floating one: the market it trades in and what each leg pays
/// (F-002 design section 11). `Swap.builder(SwapType)` starts from it, and the caller gives the swap's own dates, side
/// and rate. [SwapTypes] holds the library's.
///
/// A convention that no source was found for is in [#getUnsourced()], and a swap of the type is refused until the
/// caller sets it. The legs hold a value for it all the same, the one that was read for the swap that this type
/// replaced. One that is used with no source is in [#getAssumed()], with the reason.
public final class SwapType {

    private final String id;
    private final String name;
    private final SwapMarket market;
    private final FixedCouponTerms fixedCoupon;
    private final ScheduleTerms fixedSchedule;
    private final FloatingCouponTerms floatingCoupon;
    private final ScheduleTerms floatingSchedule;
    private final List<Source> sources;
    private final Set<TermsSetting> unsourced;
    private final Map<TermsSetting, String> assumed;

    private SwapType(final Builder builder) {
        this.id = builder.id;
        this.name = builder.name;
        this.market = builder.market;
        this.fixedCoupon = required(builder.fixedCoupon, "fixedCoupon");
        this.fixedSchedule = required(builder.fixedSchedule, "fixedSchedule");
        this.floatingCoupon = required(builder.floatingCoupon, "floatingCoupon");
        this.floatingSchedule = required(builder.floatingSchedule, "floatingSchedule");
        this.sources = List.copyOf(builder.sources);
        this.unsourced = Set.copyOf(builder.unsourced);
        this.assumed = Map.copyOf(builder.assumed);
    }

    private static <T> T required(final @Nullable T value, final String setting) {
        if (value == null) {
            throw new IncompleteBuilderException(setting + " is required");
        }
        return value;
    }

    /// Returns a builder of a type, named by its identifier. Both coupons and both schedules are required.
    ///
    /// @param id     the identifier, such as `GBP.SONIA.OIS`.
    /// @param market the market.
    /// @return a new builder.
    /// @throws NullPointerException if an argument is `null`.
    public static Builder builder(final String id, final SwapMarket market) {
        return new Builder(id, market);
    }

    /// Returns a builder that holds this type's parts, for a type like it.
    ///
    /// @return a new builder.
    public Builder toBuilder() {
        final Builder builder = new Builder(id, market).setName(name)
                .setFixedCoupon(fixedCoupon)
                .setFixedSchedule(fixedSchedule)
                .setFloatingCoupon(floatingCoupon)
                .setFloatingSchedule(floatingSchedule);
        builder.sources.addAll(sources);
        builder.unsourced.addAll(unsourced);
        builder.assumed.putAll(assumed);
        return builder;
    }

    /// Returns the identifier.
    ///
    /// @return the identifier, such as `GBP.SONIA.OIS`.
    public String getId() {
        return id;
    }

    /// Returns the name.
    ///
    /// @return the name, in English.
    public String getName() {
        return name;
    }

    /// Returns the market the type's swaps trade in: their currency, calendar and spot lag.
    ///
    /// @return the market.
    public SwapMarket getMarket() {
        return market;
    }

    /// Returns the fixed leg's coupon. A swap's own rate takes the place of its rate.
    ///
    /// @return the coupon.
    public FixedCouponTerms getFixedCoupon() {
        return fixedCoupon;
    }

    /// Returns when the fixed leg pays.
    ///
    /// @return the schedule.
    public ScheduleTerms getFixedSchedule() {
        return fixedSchedule;
    }

    /// Returns the floating leg's coupon: its index and how that is observed. A swap's own spread takes the place of
    /// its spread.
    ///
    /// @return the coupon.
    public FloatingCouponTerms getFloatingCoupon() {
        return floatingCoupon;
    }

    /// Returns when the floating leg pays.
    ///
    /// @return the schedule.
    public ScheduleTerms getFloatingSchedule() {
        return floatingSchedule;
    }

    /// Returns where the type's conventions come from.
    ///
    /// @return the sources, unmodifiable.
    public List<Source> getSources() {
        return sources;
    }

    /// Returns the conventions that no source was found for, which the caller must set.
    ///
    /// @return the settings, unmodifiable.
    public Set<TermsSetting> getUnsourced() {
        return unsourced;
    }

    /// Returns the conventions that the type uses with no source read for them, and why.
    ///
    /// @return the reason for each setting, unmodifiable.
    public Map<TermsSetting, String> getAssumed() {
        return assumed;
    }

    @Override
    public String toString() {
        return id;
    }

    /// A builder of [SwapType].
    public static final class Builder implements com.soliscode.common.core.builder.Builder<Builder, SwapType> {

        private final String id;
        private final SwapMarket market;
        private String name;
        private @Nullable FixedCouponTerms fixedCoupon;
        private @Nullable ScheduleTerms fixedSchedule;
        private @Nullable FloatingCouponTerms floatingCoupon;
        private @Nullable ScheduleTerms floatingSchedule;
        private final List<Source> sources = new ArrayList<>();
        private final Set<TermsSetting> unsourced = EnumSet.noneOf(TermsSetting.class);
        private final Map<TermsSetting, String> assumed = new EnumMap<>(TermsSetting.class);

        private Builder(final String idArg, final SwapMarket marketArg) {
            this.id = Objects.requireNonNull(idArg, "id");
            this.market = Objects.requireNonNull(marketArg, "market");
            this.name = idArg;
        }

        private Builder(final Builder other) {
            this(other.id, other.market);
            this.name = other.name;
            this.fixedCoupon = other.fixedCoupon;
            this.fixedSchedule = other.fixedSchedule;
            this.floatingCoupon = other.floatingCoupon;
            this.floatingSchedule = other.floatingSchedule;
            this.sources.addAll(other.sources);
            this.unsourced.addAll(other.unsourced);
            this.assumed.putAll(other.assumed);
        }

        /// Sets the name; the identifier by default.
        ///
        /// @param nameArg the name.
        /// @return this builder.
        public Builder setName(final String nameArg) {
            this.name = Objects.requireNonNull(nameArg, "name");
            return this;
        }

        /// Sets the fixed leg's coupon. A swap's own rate takes the place of its rate.
        ///
        /// @param fixedCouponArg the coupon.
        /// @return this builder.
        public Builder setFixedCoupon(final FixedCouponTerms fixedCouponArg) {
            this.fixedCoupon = Objects.requireNonNull(fixedCouponArg, "fixedCoupon");
            return this;
        }

        /// Sets when the fixed leg pays.
        ///
        /// @param fixedScheduleArg the schedule.
        /// @return this builder.
        public Builder setFixedSchedule(final ScheduleTerms fixedScheduleArg) {
            this.fixedSchedule = Objects.requireNonNull(fixedScheduleArg, "fixedSchedule");
            return this;
        }

        /// Sets the floating leg's coupon: its index and how that is observed. A swap's own spread takes the place of
        /// its spread.
        ///
        /// @param floatingCouponArg the coupon.
        /// @return this builder.
        public Builder setFloatingCoupon(final FloatingCouponTerms floatingCouponArg) {
            this.floatingCoupon = Objects.requireNonNull(floatingCouponArg, "floatingCoupon");
            return this;
        }

        /// Sets when the floating leg pays.
        ///
        /// @param floatingScheduleArg the schedule.
        /// @return this builder.
        public Builder setFloatingSchedule(final ScheduleTerms floatingScheduleArg) {
            this.floatingSchedule = Objects.requireNonNull(floatingScheduleArg, "floatingSchedule");
            return this;
        }

        /// Adds where conventions of the type come from.
        ///
        /// @param source the source.
        /// @return this builder.
        public Builder addSource(final Source source) {
            this.sources.add(Objects.requireNonNull(source, "source"));
            return this;
        }

        /// Adds conventions that no source was found for, so that the caller must set them.
        ///
        /// @param settings the settings.
        /// @return this builder.
        public Builder addUnsourced(final TermsSetting... settings) {
            this.unsourced.addAll(List.of(settings));
            return this;
        }

        /// Adds conventions that the type uses with no source read for them.
        ///
        /// @param reason   why it does.
        /// @param settings the settings.
        /// @return this builder.
        public Builder addAssumed(final String reason, final TermsSetting... settings) {
            Objects.requireNonNull(reason, "reason");
            for (final TermsSetting setting : settings) {
                this.assumed.put(setting, reason);
            }
            return this;
        }

        @Override
        public Builder self() {
            return this;
        }

        @Override
        public Builder copy() {
            return new Builder(this);
        }

        /// Builds the type.
        ///
        /// @return the type.
        /// @throws IncompleteBuilderException naming a coupon or a schedule that was not given.
        /// @throws IllegalArgumentException naming an unsourced setting that a swap does not have.
        @Override
        public SwapType build() {
            for (final TermsSetting setting : unsourced) {
                if (!setting.appliesToSwap()) {
                    throw new IllegalArgumentException("unsourced: a swap of " + id + " cannot be asked for "
                            + setting);
                }
            }
            return new SwapType(this);
        }
    }
}
