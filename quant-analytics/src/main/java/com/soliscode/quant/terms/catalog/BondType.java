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
import java.util.function.Consumer;

import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.terms.BondSettings;
import com.soliscode.quant.terms.CouponTiming;

/// A type of bond: the market it trades in, when its interest is paid, and the conventions that the market does not
/// hold (F-002 design section 11). `Bond.builder(BondType)` starts from it, and the caller gives the bond's own dates,
/// rate and amounts. [BondTypes] holds the library's.
///
/// A convention that no source was found for is not filled in with a likely one. It is in [#getUnsourced()], and a bond
/// of the type is refused until the caller sets it. One that is used all the same is in [#getAssumed()], with the
/// reason.
public final class BondType {

    private final String id;
    private final String name;
    private final BondMarket market;
    private final CouponTiming couponTiming;
    private final List<Consumer<? super BondSettings<?>>> defaults;
    private final List<Source> sources;
    private final Set<TermsSetting> unsourced;
    private final Map<TermsSetting, String> assumed;

    private BondType(final Builder builder) {
        this.id = builder.id;
        this.name = builder.name;
        this.market = builder.market;
        this.couponTiming = builder.couponTiming;
        this.defaults = List.copyOf(builder.defaults);
        this.sources = List.copyOf(builder.sources);
        this.unsourced = Set.copyOf(builder.unsourced);
        this.assumed = Map.copyOf(builder.assumed);
    }

    /// Returns a builder of a type whose bonds pay a coupon each period, named by its identifier, with its market's
    /// conventions and no others.
    ///
    /// @param id     the identifier, such as `GB.GILT`.
    /// @param market the market.
    /// @return a new builder.
    /// @throws NullPointerException if an argument is `null`.
    public static Builder builder(final String id, final BondMarket market) {
        return new Builder(id, market);
    }

    /// Returns a builder that holds this type's parts, for a type like it.
    ///
    /// @return a new builder.
    public Builder toBuilder() {
        final Builder builder = new Builder(id, market).setName(name).setCouponTiming(couponTiming);
        builder.defaults.addAll(defaults);
        builder.sources.addAll(sources);
        builder.unsourced.addAll(unsourced);
        builder.assumed.putAll(assumed);
        return builder;
    }

    /// Returns the identifier.
    ///
    /// @return the identifier, such as `US.TREASURY`.
    public String getId() {
        return id;
    }

    /// Returns the name.
    ///
    /// @return the name, in English.
    public String getName() {
        return name;
    }

    /// Returns the market the type's bonds trade in.
    ///
    /// @return the market.
    public BondMarket getMarket() {
        return market;
    }

    /// Returns when the type's bonds pay their interest. It is what the type is, so a bond of it cannot pay another
    /// way, unless its leg is given whole.
    ///
    /// @return the timing.
    public CouponTiming getCouponTiming() {
        return couponTiming;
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

    /// Makes the type's settings in a builder: its market first, and then what it gives in place of its market's or
    /// beside them.
    ///
    /// @param settings the builder.
    /// @throws NullPointerException if `settings` is `null`.
    public void applyTo(final BondSettings<?> settings) {
        settings.setMarket(market);
        defaults.forEach(setting -> setting.accept(settings));
    }

    @Override
    public String toString() {
        return id;
    }

    /// A builder of [BondType].
    public static final class Builder implements com.soliscode.common.core.builder.Builder<Builder, BondType> {

        private final String id;
        private final BondMarket market;
        private String name;
        private CouponTiming couponTiming = CouponTiming.PERIODIC;
        private final List<Consumer<? super BondSettings<?>>> defaults = new ArrayList<>();
        private final List<Source> sources = new ArrayList<>();
        private final Set<TermsSetting> unsourced = EnumSet.noneOf(TermsSetting.class);
        private final Map<TermsSetting, String> assumed = new EnumMap<>(TermsSetting.class);

        private Builder(final String idArg, final BondMarket marketArg) {
            this.id = Objects.requireNonNull(idArg, "id");
            this.market = Objects.requireNonNull(marketArg, "market");
            this.name = idArg;
        }

        private Builder(final Builder other) {
            this(other.id, other.market);
            this.name = other.name;
            this.couponTiming = other.couponTiming;
            this.defaults.addAll(other.defaults);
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

        /// Sets when the type's bonds pay their interest; each period by default.
        ///
        /// @param couponTimingArg the timing.
        /// @return this builder.
        public Builder setCouponTiming(final CouponTiming couponTimingArg) {
            this.couponTiming = Objects.requireNonNull(couponTimingArg, "couponTiming");
            return this;
        }

        /// Adds settings that the type makes after its market, such as
        /// `settings -> settings.setExCoupon(rule).setQuotation(quotation)`. A bond's own win over them.
        ///
        /// @param settings what makes them. It is called for each bond's builder, so it must do the same each time.
        /// @return this builder.
        public Builder addDefaults(final Consumer<? super BondSettings<?>> settings) {
            this.defaults.add(Objects.requireNonNull(settings, "settings"));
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
        /// @throws IllegalArgumentException naming an unsourced setting that a bond of the type does not have, or that
        ///         is [TermsSetting#SETTLEMENT_ROUNDING], which no bond needs.
        @Override
        public BondType build() {
            for (final TermsSetting setting : unsourced) {
                if (setting == TermsSetting.SETTLEMENT_ROUNDING || !setting.appliesTo(couponTiming)) {
                    throw new IllegalArgumentException("unsourced: a bond of " + id + " cannot be asked for "
                            + setting);
                }
            }
            return new BondType(this);
        }
    }
}
