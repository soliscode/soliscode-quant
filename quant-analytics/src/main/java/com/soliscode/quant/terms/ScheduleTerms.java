/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.Period;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.schedule.PeriodicSchedule;
import com.soliscode.quant.schedule.RollConvention;
import com.soliscode.quant.schedule.StubConvention;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.DateAdjustment;
import com.soliscode.quant.time.calendar.catalog.Calendars;

/// The dates of a segment of coupons (F-002 requirements R-14 and R-15): its periods, how their dates move to
/// business days, and when they are paid.
///
/// The periods are those of a [com.soliscode.quant.schedule.PeriodicSchedule] with these settings. A segment whose
/// coupon is not periodic ([CouponTiming]) uses only the calendar, the adjustments, the lag and the ex-coupon rule.
///
/// @param period                    the length of a regular period, in months or in days. It may be `Period.ZERO` for
///                                  a segment whose coupon is not periodic.
/// @param roll                      the roll convention of the regular dates.
/// @param stub                      where a period left over goes, and whether it is short or long.
/// @param firstRegularDate          the end of an irregular first period, if it is given.
/// @param lastRegularDate           the start of an irregular last period, if it is given.
/// @param calendar                  the calendar of the payment dates.
/// @param couponAdjustment          how a coupon's date moves to a business day.
/// @param redemptionAdjustment      how the redemption's date does. India pays a coupon after a holiday and the
///                                  redemption before it (Reserve Bank of India, *Government Securities Market in
///                                  India: A Primer*). The last segment's is used.
/// @param interestFollowsAdjustment whether interest accrues to the adjusted date of a coupon, as on Hong Kong's
///                                  Exchange Fund Notes, whose interest includes that "accrued during the deferred
///                                  period" (Hong Kong Monetary Authority, *Exchange Fund Note Programme Information
///                                  Memorandum*, paragraph 37), or to its scheduled one. A regular
///                                  period under Actual/Actual (ICMA) still pays the annual rate over the
///                                  frequency, since its reference period moves with it.
/// @param paymentLag                the business days from a coupon's adjusted date to its payment. The redemption
///                                  has none.
/// @param exCoupon                  when the coupons go ex-coupon, if they do before they are due.
public record ScheduleTerms(Period period, RollConvention roll, StubConvention stub,
        Optional<LocalDate> firstRegularDate, Optional<LocalDate> lastRegularDate, Calendar calendar,
        DateAdjustment couponAdjustment, DateAdjustment redemptionAdjustment, boolean interestFollowsAdjustment,
        int paymentLag, Optional<ExCouponRule> exCoupon) {

    /// Checks the parts.
    ///
    /// @param period                    the length of a regular period.
    /// @param roll                      the roll convention of the regular dates.
    /// @param stub                      where a period left over goes.
    /// @param firstRegularDate          the end of an irregular first period, if it is given.
    /// @param lastRegularDate           the start of an irregular last period, if it is given.
    /// @param calendar                  the calendar of the payment dates.
    /// @param couponAdjustment          how a coupon's date moves to a business day.
    /// @param redemptionAdjustment      how the redemption's date does.
    /// @param interestFollowsAdjustment whether interest accrues to the adjusted date of a coupon.
    /// @param paymentLag                the business days from a coupon's adjusted date to its payment.
    /// @param exCoupon                  when the coupons go ex-coupon, if they do.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `period` or `paymentLag` if it is negative, or `firstRegularDate` if
    ///         it is after `lastRegularDate`.
    public ScheduleTerms {
        Objects.requireNonNull(period, "period");
        Objects.requireNonNull(roll, "roll");
        Objects.requireNonNull(stub, "stub");
        Objects.requireNonNull(firstRegularDate, "firstRegularDate");
        Objects.requireNonNull(lastRegularDate, "lastRegularDate");
        Objects.requireNonNull(calendar, "calendar");
        Objects.requireNonNull(couponAdjustment, "couponAdjustment");
        Objects.requireNonNull(redemptionAdjustment, "redemptionAdjustment");
        Objects.requireNonNull(exCoupon, "exCoupon");
        if (period.isNegative()) {
            throw new IllegalArgumentException("period must not be negative: " + period);
        }
        if (paymentLag < 0) {
            throw new IllegalArgumentException("paymentLag must be 0 or more: " + paymentLag);
        }
        if (firstRegularDate.isPresent() && lastRegularDate.isPresent()
                && firstRegularDate.get().isAfter(lastRegularDate.get())) {
            throw new IllegalArgumentException("firstRegularDate " + firstRegularDate.get()
                    + " must not be after lastRegularDate " + lastRegularDate.get());
        }
    }

    /// Returns a builder. The period, the roll convention, the calendar and the coupons' adjustment are required. By
    /// default the stub convention is [StubConvention#DEFAULT], no regular date is given, the redemption moves as the
    /// coupons do, interest does not follow the adjustment, and there is no lag and no ex-coupon rule.
    ///
    /// @return a new builder.
    public static Builder builder() {
        return new Builder();
    }

    /// Returns the schedule of a segment run to the maturity, with no date adjusted.
    PeriodicSchedule schedule(final LocalDate startDate, final LocalDate maturityDate) {
        return PeriodicSchedule.builder()
                .setEffectiveDate(startDate)
                .setTerminationDate(maturityDate)
                .setPeriod(period)
                .setCalendar(Calendars.NONE)
                .setDateAdjustment(DateAdjustments.NONE)
                .setRollConvention(roll)
                .setStubConvention(stub)
                .setFirstRegularDate(firstRegularDate)
                .setLastRegularDate(lastRegularDate)
                .build();
    }

    /// Returns a builder that holds these settings, the redemption's adjustment among them.
    ///
    /// @return a new builder.
    public Builder toBuilder() {
        return new Builder().setPeriod(period).setRoll(roll).setStub(stub).setFirstRegularDate(firstRegularDate)
                .setLastRegularDate(lastRegularDate).setCalendar(calendar).setCouponAdjustment(couponAdjustment)
                .setRedemptionAdjustment(redemptionAdjustment)
                .setInterestFollowsAdjustment(interestFollowsAdjustment).setPaymentLag(paymentLag)
                .setExCoupon(exCoupon);
    }

    /// A builder of [ScheduleTerms].
    public static final class Builder
            implements com.soliscode.common.core.builder.Builder<Builder, ScheduleTerms> {

        private @Nullable Period period;
        private @Nullable RollConvention roll;
        private StubConvention stub = StubConvention.DEFAULT;
        private Optional<LocalDate> firstRegularDate = Optional.empty();
        private Optional<LocalDate> lastRegularDate = Optional.empty();
        private @Nullable Calendar calendar;
        private @Nullable DateAdjustment couponAdjustment;
        private @Nullable DateAdjustment redemptionAdjustment;
        private boolean interestFollowsAdjustment;
        private int paymentLag;
        private Optional<ExCouponRule> exCoupon = Optional.empty();

        private Builder() {
        }

        /// Sets the length of a regular period.
        ///
        /// @param periodArg the period, in months or in days.
        /// @return this builder.
        public Builder setPeriod(final Period periodArg) {
            this.period = Objects.requireNonNull(periodArg, "period");
            return this;
        }

        /// Sets the roll convention of the regular dates.
        ///
        /// @param rollArg the roll convention.
        /// @return this builder.
        public Builder setRoll(final RollConvention rollArg) {
            this.roll = Objects.requireNonNull(rollArg, "roll");
            return this;
        }

        /// Sets where a period left over goes.
        ///
        /// @param stubArg the stub convention.
        /// @return this builder.
        public Builder setStub(final StubConvention stubArg) {
            this.stub = Objects.requireNonNull(stubArg, "stub");
            return this;
        }

        /// Sets the end of an irregular first period.
        ///
        /// @param firstRegularDateArg the date.
        /// @return this builder.
        public Builder setFirstRegularDate(final LocalDate firstRegularDateArg) {
            return setFirstRegularDate(Optional.of(firstRegularDateArg));
        }

        /// Sets the end of an irregular first period, or clears it.
        ///
        /// @param firstRegularDateArg the date, or empty for none.
        /// @return this builder.
        public Builder setFirstRegularDate(final Optional<LocalDate> firstRegularDateArg) {
            this.firstRegularDate = Objects.requireNonNull(firstRegularDateArg, "firstRegularDate");
            return this;
        }

        /// Sets the start of an irregular last period.
        ///
        /// @param lastRegularDateArg the date.
        /// @return this builder.
        public Builder setLastRegularDate(final LocalDate lastRegularDateArg) {
            return setLastRegularDate(Optional.of(lastRegularDateArg));
        }

        /// Sets the start of an irregular last period, or clears it.
        ///
        /// @param lastRegularDateArg the date, or empty for none.
        /// @return this builder.
        public Builder setLastRegularDate(final Optional<LocalDate> lastRegularDateArg) {
            this.lastRegularDate = Objects.requireNonNull(lastRegularDateArg, "lastRegularDate");
            return this;
        }

        /// Sets the calendar of the payment dates.
        ///
        /// @param calendarArg the calendar.
        /// @return this builder.
        public Builder setCalendar(final Calendar calendarArg) {
            this.calendar = Objects.requireNonNull(calendarArg, "calendar");
            return this;
        }

        /// Sets how a coupon's date moves to a business day, and the redemption's too unless
        /// [#setRedemptionAdjustment(DateAdjustment)] is called.
        ///
        /// @param couponAdjustmentArg the adjustment.
        /// @return this builder.
        public Builder setCouponAdjustment(final DateAdjustment couponAdjustmentArg) {
            this.couponAdjustment = Objects.requireNonNull(couponAdjustmentArg, "couponAdjustment");
            return this;
        }

        /// Sets how the redemption's date moves to a business day.
        ///
        /// @param redemptionAdjustmentArg the adjustment.
        /// @return this builder.
        public Builder setRedemptionAdjustment(final DateAdjustment redemptionAdjustmentArg) {
            this.redemptionAdjustment = Objects.requireNonNull(redemptionAdjustmentArg, "redemptionAdjustment");
            return this;
        }

        /// Sets whether interest accrues to the adjusted date of a coupon.
        ///
        /// @param interestFollowsAdjustmentArg whether it does.
        /// @return this builder.
        public Builder setInterestFollowsAdjustment(final boolean interestFollowsAdjustmentArg) {
            this.interestFollowsAdjustment = interestFollowsAdjustmentArg;
            return this;
        }

        /// Sets the business days from a coupon's adjusted date to its payment.
        ///
        /// @param paymentLagArg the days, 0 or more.
        /// @return this builder.
        public Builder setPaymentLag(final int paymentLagArg) {
            this.paymentLag = paymentLagArg;
            return this;
        }

        /// Sets when the coupons go ex-coupon.
        ///
        /// @param exCouponArg the rule.
        /// @return this builder.
        public Builder setExCoupon(final ExCouponRule exCouponArg) {
            return setExCoupon(Optional.of(exCouponArg));
        }

        /// Sets when the coupons go ex-coupon, or clears it.
        ///
        /// @param exCouponArg the rule, or empty for none.
        /// @return this builder.
        public Builder setExCoupon(final Optional<ExCouponRule> exCouponArg) {
            this.exCoupon = Objects.requireNonNull(exCouponArg, "exCoupon");
            return this;
        }

        @Override
        public Builder self() {
            return this;
        }

        @Override
        public Builder copy() {
            final Builder copy = new Builder();
            copy.period = period;
            copy.roll = roll;
            copy.stub = stub;
            copy.firstRegularDate = firstRegularDate;
            copy.lastRegularDate = lastRegularDate;
            copy.calendar = calendar;
            copy.couponAdjustment = couponAdjustment;
            copy.redemptionAdjustment = redemptionAdjustment;
            copy.interestFollowsAdjustment = interestFollowsAdjustment;
            copy.paymentLag = paymentLag;
            copy.exCoupon = exCoupon;
            return copy;
        }

        /// Builds the schedule's terms.
        ///
        /// @return the terms.
        /// @throws com.soliscode.common.core.builder.IncompleteBuilderException naming a required setting that was
        ///         not given.
        /// @throws IllegalArgumentException as the record's constructor does.
        @Override
        public ScheduleTerms build() {
            final DateAdjustment coupons = Required.setting(couponAdjustment, "couponAdjustment");
            return new ScheduleTerms(Required.setting(period, "period"), Required.setting(roll, "roll"), stub,
                    firstRegularDate, lastRegularDate, Required.setting(calendar, "calendar"), coupons,
                    redemptionAdjustment != null ? redemptionAdjustment : coupons, interestFollowsAdjustment,
                    paymentLag, exCoupon);
        }
    }
}
