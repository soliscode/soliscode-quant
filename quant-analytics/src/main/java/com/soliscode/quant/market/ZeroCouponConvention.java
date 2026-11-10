/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.market;

import java.time.Period;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCount;

/// The rule by which a market's zero-coupon bonds get their yield basis (F-006 design sections 3.6, 4 and 9), part of
/// a [MarketConvention]. A zero takes one basis when it is built, from its own dates, and keeps it for every
/// settlement date to maturity (requirements D-3).
///
/// The parameters:
/// - **Discount time.** [MarketConvention.DiscountTime#YEAR_FRACTION]: the zero is discounted on the market's yield
///   basis as it is (the behaviour before F-006). [MarketConvention.DiscountTime#COUPON_PERIODS]: the time is a
///   number of quasi-coupon periods of the [#getFrequency()] counted back from maturity
///   ([com.soliscode.quant.time.daycount.CouponPeriodDayCount]), on the [#getPeriodDayCount()] and the market
///   convention's period length, compounded by the [#getCompounding()] at that frequency: SSCM's periodic convention
///   with a zero coupon, and for municipals the MSRB's 1982 notice on zero-coupon yields, which "must be computed on a
///   basis that presumes semi-annual compounding".
/// - **Compounding.** With the discount time in coupon periods, the compounding of the quasi-coupon periods; by
///   default the market's default yield basis's.
/// - **Period day count.** With the discount time in coupon periods, the inner day count of the quasi-coupon
///   periods; by default the market's default coupon day count.
/// - **Final-period compounding.** With the discount time in coupon periods, the compounding of the final
///   quasi-coupon period, if the convention discounts it differently (simple interest under SSCM, as for a coupon
///   bond's final period).
/// - **Short term.** A zero of an original term (issue date to maturity) of at most the short-term limit takes the
///   short-term basis instead, a [YieldBasisRule] at the frequency: for US Treasury bills,
///   [com.soliscode.quant.rate.SimpleFractionCompounding] on
///   [com.soliscode.quant.time.daycount.ActualOverYDayCount] from the issue date (31 CFR Part 356, Appendix B, Section
///   VI.D; the user's decision of 2026-11-10 puts a Treasury zero of an original term of one year or less there).
///
/// [#DEFAULT] is the market's yield basis as it is, with no short term.
///
/// Instances are immutable; build one with [#builder()].
///
/// @author evanbergstrom
/// @since 0.1.1
public final class ZeroCouponConvention {

    /// The zero on the market's yield basis as it is, with no short-term basis: the behaviour before F-006.
    public static final ZeroCouponConvention DEFAULT = builder().build();

    private final MarketConvention.DiscountTime discountTime;
    private final Frequency frequency;
    private final @Nullable Compounding compounding;
    private final @Nullable DayCount periodDayCount;
    private final @Nullable Compounding finalPeriodCompounding;
    private final @Nullable Period shortTermLimit;
    private final @Nullable YieldBasisRule shortTermBasis;

    private ZeroCouponConvention(final Builder builder) {
        this.discountTime = builder.discountTime;
        this.frequency = builder.frequency;
        this.compounding = builder.compounding;
        this.periodDayCount = builder.periodDayCount;
        this.finalPeriodCompounding = builder.finalPeriodCompounding;
        this.shortTermLimit = builder.shortTermLimit;
        this.shortTermBasis = builder.shortTermBasis;
    }

    /// A builder with the defaults of [#DEFAULT].
    ///
    /// @return a new builder
    public static Builder builder() {
        return new Builder();
    }

    /// A builder that starts from this convention's values.
    ///
    /// @return a new builder
    public Builder toBuilder() {
        final Builder builder = new Builder();
        builder.discountTime = discountTime;
        builder.frequency = frequency;
        builder.compounding = compounding;
        builder.periodDayCount = periodDayCount;
        builder.finalPeriodCompounding = finalPeriodCompounding;
        builder.shortTermLimit = shortTermLimit;
        builder.shortTermBasis = shortTermBasis;
        return builder;
    }

    /// The time over which a zero is discounted: the yield basis's year fraction, or a number of quasi-coupon periods.
    ///
    /// @return the discount time
    public MarketConvention.DiscountTime getDiscountTime() {
        return discountTime;
    }

    /// The frequency of the quasi-coupon periods and of the compounding, for the coupon-period measure and the
    /// short-term basis.
    ///
    /// @return the frequency
    public Frequency getFrequency() {
        return frequency;
    }

    /// The compounding of the quasi-coupon periods.
    ///
    /// @return the compounding, or empty for the market's default yield basis's
    public Optional<Compounding> getCompounding() {
        return Optional.ofNullable(compounding);
    }

    /// The inner day count of the quasi-coupon periods.
    ///
    /// @return the period day count, or empty for the market's default coupon day count
    public Optional<DayCount> getPeriodDayCount() {
        return Optional.ofNullable(periodDayCount);
    }

    /// The compounding of the final quasi-coupon period, if it differs from the others.
    ///
    /// @return the final-period compounding, or empty
    public Optional<Compounding> getFinalPeriodCompounding() {
        return Optional.ofNullable(finalPeriodCompounding);
    }

    /// The longest original term of a zero that takes the short-term basis.
    ///
    /// @return the short-term limit, or empty for none
    public Optional<Period> getShortTermLimit() {
        return Optional.ofNullable(shortTermLimit);
    }

    /// The basis of a zero whose original term is within the short-term limit, present exactly when the limit is.
    ///
    /// @return the short-term basis, or empty for none
    public Optional<YieldBasisRule> getShortTermBasis() {
        return Optional.ofNullable(shortTermBasis);
    }

    /// Equal when every parameter is.
    ///
    /// @param obj the object to compare with
    /// @return `true` if `obj` is an equal convention
    @Override
    public boolean equals(final @Nullable Object obj) {
        return obj instanceof ZeroCouponConvention other && discountTime == other.discountTime
            && frequency == other.frequency && Objects.equals(compounding, other.compounding)
            && Objects.equals(periodDayCount, other.periodDayCount)
            && Objects.equals(finalPeriodCompounding, other.finalPeriodCompounding)
            && Objects.equals(shortTermLimit, other.shortTermLimit)
            && Objects.equals(shortTermBasis, other.shortTermBasis);
    }

    /// The hash code of the parameters.
    ///
    /// @return the hash code
    @Override
    public int hashCode() {
        return Objects.hash(discountTime, frequency, compounding, periodDayCount, finalPeriodCompounding,
            shortTermLimit, shortTermBasis);
    }

    /// The parameters.
    ///
    /// @return the string
    @Override
    public String toString() {
        return "ZeroCouponConvention[discountTime=" + discountTime + ", frequency=" + frequency
            + ", compounding=" + compounding + ", periodDayCount=" + periodDayCount
            + ", finalPeriodCompounding=" + finalPeriodCompounding + ", shortTermLimit=" + shortTermLimit
            + ", shortTermBasis=" + shortTermBasis + "]";
    }

    /// A builder for [ZeroCouponConvention]s, starting from the defaults of [ZeroCouponConvention#DEFAULT]: the yield
    /// basis, semiannual, the market's compounding and coupon day count, no final-period compounding, no short term.
    public static final class Builder {

        private MarketConvention.DiscountTime discountTime = MarketConvention.DiscountTime.YEAR_FRACTION;
        private Frequency frequency = Frequency.SEMIANNUAL;
        private @Nullable Compounding compounding;
        private @Nullable DayCount periodDayCount;
        private @Nullable Compounding finalPeriodCompounding;
        private @Nullable Period shortTermLimit;
        private @Nullable YieldBasisRule shortTermBasis;

        private Builder() {
        }

        /// Sets the time over which a zero is discounted: the yield basis's year fraction, or a number of
        /// quasi-coupon periods.
        ///
        /// @param discountTimeArg the discount time
        /// @return this builder
        /// @throws NullPointerException if `discountTimeArg` is `null`
        public Builder setDiscountTime(final MarketConvention.DiscountTime discountTimeArg) {
            this.discountTime = Objects.requireNonNull(discountTimeArg, "discountTime");
            return this;
        }

        /// Sets the frequency of the quasi-coupon periods and of the compounding.
        ///
        /// @param frequencyArg the frequency
        /// @return this builder
        /// @throws NullPointerException if `frequencyArg` is `null`
        /// @throws IllegalArgumentException if the frequency is not one of whole months, from monthly to annual
        public Builder setFrequency(final Frequency frequencyArg) {
            Objects.requireNonNull(frequencyArg, "frequency");
            final Period period = frequencyArg.getPeriod();
            final long months = period.toTotalMonths();
            if (months < 1 || !Period.ofMonths(Math.toIntExact(months)).normalized().equals(period.normalized())) {
                throw new IllegalArgumentException("frequency must be of whole months, monthly to annual: "
                    + frequencyArg);
            }
            this.frequency = frequencyArg;
            return this;
        }

        /// Sets the compounding of the quasi-coupon periods.
        ///
        /// @param compoundingArg the compounding
        /// @return this builder
        /// @throws NullPointerException if `compoundingArg` is `null`
        public Builder setCompounding(final Compounding compoundingArg) {
            this.compounding = Objects.requireNonNull(compoundingArg, "compounding");
            return this;
        }

        /// Removes the compounding, so that the quasi-coupon periods compound by the market's default yield basis.
        ///
        /// @return this builder
        public Builder clearCompounding() {
            this.compounding = null;
            return this;
        }

        /// Sets the inner day count of the quasi-coupon periods.
        ///
        /// @param dayCount the period day count
        /// @return this builder
        /// @throws NullPointerException if `dayCount` is `null`
        public Builder setPeriodDayCount(final DayCount dayCount) {
            this.periodDayCount = Objects.requireNonNull(dayCount, "dayCount");
            return this;
        }

        /// Removes the period day count, so that the quasi-coupon periods count by the market's coupon day count.
        ///
        /// @return this builder
        public Builder clearPeriodDayCount() {
            this.periodDayCount = null;
            return this;
        }

        /// Sets the compounding of the final quasi-coupon period.
        ///
        /// @param finalCompounding the compounding
        /// @return this builder
        /// @throws NullPointerException if `finalCompounding` is `null`
        public Builder setFinalPeriodCompounding(final Compounding finalCompounding) {
            this.finalPeriodCompounding = Objects.requireNonNull(finalCompounding, "compounding");
            return this;
        }

        /// Removes the final-period compounding.
        ///
        /// @return this builder
        public Builder clearFinalPeriodCompounding() {
            this.finalPeriodCompounding = null;
            return this;
        }

        /// Sets the longest original term of a zero that takes the short-term basis, and that basis.
        ///
        /// @param limit the short-term limit
        /// @param basis the short-term basis, made from the zero's issue date at the convention's frequency
        /// @return this builder
        /// @throws NullPointerException if an argument is `null`
        /// @throws IllegalArgumentException if `limit` is zero or negative
        public Builder setShortTerm(final Period limit, final YieldBasisRule basis) {
            Objects.requireNonNull(limit, "limit");
            Objects.requireNonNull(basis, "basis");
            if (limit.isZero() || limit.isNegative()) {
                throw new IllegalArgumentException("limit must be positive: " + limit);
            }
            this.shortTermLimit = limit;
            this.shortTermBasis = basis;
            return this;
        }

        /// Removes the short term, so that no zero takes a short-term basis.
        ///
        /// @return this builder
        public Builder clearShortTerm() {
            this.shortTermLimit = null;
            this.shortTermBasis = null;
            return this;
        }

        /// Builds the convention.
        ///
        /// @return the convention
        public ZeroCouponConvention build() {
            return new ZeroCouponConvention(this);
        }
    }
}
