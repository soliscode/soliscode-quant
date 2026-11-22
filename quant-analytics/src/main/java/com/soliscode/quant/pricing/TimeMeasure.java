/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.market.ZeroCouponConvention;

/// How an instrument's times are measured for its yield (F-001 requirements R-03): by coupon periods, or, for a
/// discount bond, by its market's zero-coupon convention (F-006 D-2). Each carries the period dates that bound its
/// yield basis's final periods, possibly none. So a zero takes F-006's discount-bond calculation through these
/// parameters, not by the kind of instrument it is.
///
/// [PricingTerms]' builder refuses a measure whose period dates are not strictly increasing, and a `DiscountBond`
/// measure whose convention is not the market convention's.
public sealed interface TimeMeasure permits TimeMeasure.CouponPeriods, TimeMeasure.DiscountBond {

    /// Returns a coupon-period measure. With no period dates, a stream's final period is read from the coupons'
    /// accrual periods, as a coupon bond's yield reads it.
    ///
    /// @param periodDates the period dates, in increasing order, possibly none.
    /// @return the measure.
    /// @throws NullPointerException if `periodDates` or a date in it is `null`.
    static CouponPeriods couponPeriods(final List<LocalDate> periodDates) {
        return new CouponPeriods(List.copyOf(Objects.requireNonNull(periodDates, "periodDates")));
    }

    /// Returns a discount bond's measure.
    ///
    /// @param periodDates          the quasi-coupon dates, in increasing order, possibly none.
    /// @param zeroCouponConvention the market's zero-coupon convention.
    /// @return the measure.
    /// @throws NullPointerException if an argument or a date is `null`.
    static DiscountBond discountBond(final List<LocalDate> periodDates,
            final ZeroCouponConvention zeroCouponConvention) {
        return new DiscountBond(List.copyOf(Objects.requireNonNull(periodDates, "periodDates")),
                Objects.requireNonNull(zeroCouponConvention, "zeroCouponConvention"));
    }

    /// Returns the period dates that bound the final periods.
    ///
    /// @return the period dates, in the order given.
    List<LocalDate> getPeriodDates();

    /// Times measured in coupon periods.
    final class CouponPeriods implements TimeMeasure {

        private final List<LocalDate> periodDates;

        private CouponPeriods(final List<LocalDate> periodDatesArg) {
            this.periodDates = periodDatesArg;
        }

        /// Returns the period dates that bound the final periods.
        ///
        /// @return the period dates, in the order given.
        @Override
        public List<LocalDate> getPeriodDates() {
            return periodDates;
        }

        /// Equal when the kind of measure and every parameter are.
        ///
        /// @param obj the object to compare with.
        /// @return `true` if `obj` is an equal measure.
        @Override
        public boolean equals(final @Nullable Object obj) {
            return obj instanceof CouponPeriods other && periodDates.equals(other.periodDates);
        }

        /// Returns a hash code consistent with [#equals(Object)].
        ///
        /// @return the hash code.
        @Override
        public int hashCode() {
            return periodDates.hashCode();
        }

        /// Returns the measure's kind and parameters.
        ///
        /// @return a description.
        @Override
        public String toString() {
            return "CouponPeriods" + periodDates;
        }
    }

    /// A discount bond's times, by its zero-coupon convention.
    final class DiscountBond implements TimeMeasure {

        private final List<LocalDate> periodDates;
        private final ZeroCouponConvention zeroCouponConvention;

        private DiscountBond(final List<LocalDate> periodDatesArg, final ZeroCouponConvention conventionArg) {
            this.periodDates = periodDatesArg;
            this.zeroCouponConvention = conventionArg;
        }

        /// Returns the period dates that bound the final periods.
        ///
        /// @return the period dates, in the order given.
        @Override
        public List<LocalDate> getPeriodDates() {
            return periodDates;
        }

        /// Returns the zero-coupon convention.
        ///
        /// @return the convention.
        public ZeroCouponConvention getZeroCouponConvention() {
            return zeroCouponConvention;
        }

        /// Equal when the kind of measure and every parameter are.
        ///
        /// @param obj the object to compare with.
        /// @return `true` if `obj` is an equal measure.
        @Override
        public boolean equals(final @Nullable Object obj) {
            return obj instanceof DiscountBond other && periodDates.equals(other.periodDates)
                    && zeroCouponConvention.equals(other.zeroCouponConvention);
        }

        /// Returns a hash code consistent with [#equals(Object)].
        ///
        /// @return the hash code.
        @Override
        public int hashCode() {
            return 31 * periodDates.hashCode() + zeroCouponConvention.hashCode();
        }

        /// Returns the measure's kind and parameters.
        ///
        /// @return a description.
        @Override
        public String toString() {
            return "DiscountBond" + periodDates + "[" + zeroCouponConvention + "]";
        }
    }
}
