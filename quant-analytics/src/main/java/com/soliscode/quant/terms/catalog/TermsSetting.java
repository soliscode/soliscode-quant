/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms.catalog;

import java.util.Objects;
import java.util.Set;

import com.soliscode.quant.terms.CouponTiming;

/// A convention of a type of bond that has a source, or for which one is missing (F-002 requirement R-44).
public enum TermsSetting {

    /// How the days of a coupon's amount are counted.
    COUPON_DAY_COUNT,

    /// How the days of a periodic coupon's accrued interest are counted.
    ACCRUAL_DAY_COUNT,

    /// How often the coupon is paid.
    COUPON_FREQUENCY,

    /// What the yield compounds and counts days by, its last period included.
    YIELD_BASIS,

    /// How a payment due on a holiday moves.
    DATE_ADJUSTMENT,

    /// How the redemption moves, where it does not move as the coupons do. No market holds it.
    REDEMPTION_ADJUSTMENT,

    /// Which day of the month the coupons fall on, or the periods that a zero's yield is measured in. A zero's is its
    /// market's, so only a market answers for it.
    ROLL_CONVENTION,

    /// The holidays that payments move by.
    PAYMENT_CALENDAR,

    /// The business days from a trade to its settlement. It is a market's, so only a market answers for it.
    SETTLEMENT_LAG,

    /// When a coupon stops being the buyer's before it is due. No market holds it.
    EX_COUPON,

    /// What the price is for. No market holds it.
    QUOTATION,

    /// How the amounts of a trade's settlement are rounded. It is a market's, and a bond can be built without one, so
    /// it is never among a type's unsourced settings: a type whose rounding has no source has a market without one.
    SETTLEMENT_ROUNDING;

    /// Returns whether a bond has the setting: one with no coupon has no coupon frequency, for one.
    ///
    /// @param timing when the bond's interest is paid.
    /// @return `true` if it does.
    /// @throws NullPointerException if `timing` is `null`.
    public boolean appliesTo(final CouponTiming timing) {
        Objects.requireNonNull(timing, "timing");
        return switch (this) {
            case COUPON_DAY_COUNT -> timing != CouponTiming.NONE;
            case ACCRUAL_DAY_COUNT, COUPON_FREQUENCY, EX_COUPON -> timing == CouponTiming.PERIODIC;
            case ROLL_CONVENTION -> timing != CouponTiming.AT_MATURITY;
            case YIELD_BASIS, DATE_ADJUSTMENT, REDEMPTION_ADJUSTMENT, PAYMENT_CALENDAR, SETTLEMENT_LAG, QUOTATION,
                    SETTLEMENT_ROUNDING -> true;
        };
    }

    /// Returns whether a caller has answered for the setting. A holiday calendar answers for the payment calendar, so a
    /// builder leaves it out where the payments do not follow it.
    ///
    /// @param givenSettings the names of the builder's settings that the caller made, each its setter's name without
    ///                      `set`.
    /// @param timing        when the bond's interest is paid.
    /// @return `true` if one of them gives it.
    /// @throws NullPointerException if an argument is `null`.
    public boolean isAnsweredBy(final Set<String> givenSettings, final CouponTiming timing) {
        Objects.requireNonNull(timing, "timing");
        final Set<String> answers = this == ROLL_CONVENTION && timing == CouponTiming.NONE ? Set.of("market")
                : answers();
        return Objects.requireNonNull(givenSettings, "givenSettings").stream().anyMatch(answers::contains);
    }

    /// The settings of a builder that answer for this one.
    private Set<String> answers() {
        return switch (this) {
            case COUPON_DAY_COUNT -> Set.of("market", "couponDayCount", "maturityInterestDayCount");
            case ACCRUAL_DAY_COUNT -> Set.of("market", "couponDayCount", "accrualDayCount");
            case COUPON_FREQUENCY -> Set.of("market", "couponFrequency");
            case YIELD_BASIS -> Set.of("market", "yieldBasis");
            case DATE_ADJUSTMENT -> Set.of("market", "dateAdjustment");
            case REDEMPTION_ADJUSTMENT -> Set.of("redemptionAdjustment");
            case ROLL_CONVENTION -> Set.of("market", "rollConvention");
            case PAYMENT_CALENDAR -> Set.of("market", "holidayCalendar", "paymentCalendar");
            case SETTLEMENT_LAG -> Set.of("market");
            case EX_COUPON -> Set.of("exCoupon");
            case QUOTATION -> Set.of("quotation");
            case SETTLEMENT_ROUNDING -> Set.of("market");
        };
    }
}
