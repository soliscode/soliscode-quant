/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.time.calendar.Calendar;

/// When a leg's coupons go ex-coupon (F-002 requirements R-15): a number of days counted back from each coupon, and
/// whether the first settlement without the coupon is the date counted or one after it.
///
/// Markets name their dates differently, so the rule gives the one date that matters, the first settlement without
/// the coupon. In the United Kingdom the ex-dividend date is seven business days before the coupon, and settlement on
/// it still carries the coupon (UK Debt Management Office, *Formulae for Calculating Gilt Prices from Yields*, section
/// 3): 7 `BUSINESS_DAYS` before the `SCHEDULED_DATE`, and the `NEXT_BUSINESS_DAY`.
///
/// @param count        the days counted back, 0 or more.
/// @param kind         the days that are counted.
/// @param anchor       the coupon's date that they are counted from.
/// @param calendar     the calendar of the business days.
/// @param rollBack     whether a date counted that is not a business day moves to the business day before it.
/// @param firstWithout the first settlement without the coupon, from the date counted.
/// @param accrual      the accrued interest from that settlement.
/// @param replacements the first settlement without the coupon, for single coupons, by the coupon's scheduled date
///                     before any adjustment. It is used as given, in place of the date counted.
public record ExCouponRule(int count, DayKind kind, Anchor anchor, Calendar calendar, boolean rollBack,
        FirstWithout firstWithout, ExAccrual accrual, Map<LocalDate, LocalDate> replacements) {

    /// Checks the rule, and copies the replacements.
    ///
    /// @param count        the days counted back, 0 or more.
    /// @param kind         the days that are counted.
    /// @param anchor       the coupon's date that they are counted from.
    /// @param calendar     the calendar of the business days.
    /// @param rollBack     whether a date counted that is not a business day moves to the business day before it.
    /// @param firstWithout the first settlement without the coupon, from the date counted.
    /// @param accrual      the accrued interest from that settlement.
    /// @param replacements the first settlement without the coupon, for single coupons.
    /// @throws NullPointerException if an argument, or a date of `replacements`, is `null`.
    /// @throws IllegalArgumentException naming `count` if it is negative.
    public ExCouponRule {
        if (count < 0) {
            throw new IllegalArgumentException("count must be 0 or more: " + count);
        }
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(anchor, "anchor");
        Objects.requireNonNull(calendar, "calendar");
        Objects.requireNonNull(firstWithout, "firstWithout");
        Objects.requireNonNull(accrual, "accrual");
        replacements = Map.copyOf(Objects.requireNonNull(replacements, "replacements"));
    }

    /// Returns a builder. The count, its kind, its anchor, the calendar and the first settlement without the coupon
    /// are required. By default the date counted is not rolled back, the accrued interest is
    /// [ExAccrual#NEGATIVE], and no coupon has a date of its own.
    ///
    /// @return a new builder.
    public static Builder builder() {
        return new Builder();
    }

    /// Returns a builder that holds this rule's settings.
    ///
    /// @return a new builder.
    public Builder toBuilder() {
        return new Builder().setCount(count, kind).setAnchor(anchor).setCalendar(calendar).setRollBack(rollBack)
                .setFirstWithout(firstWithout).setAccrual(accrual).setReplacements(replacements);
    }

    /// Returns when a coupon goes ex-coupon.
    ///
    /// @param scheduledDate the coupon's scheduled date, before any adjustment.
    /// @param paymentDate   the date it is paid.
    /// @return the first settlement without the coupon, and the accrued interest from it.
    /// @throws NullPointerException if an argument is `null`.
    public ExCoupon exCoupon(final LocalDate scheduledDate, final LocalDate paymentDate) {
        Objects.requireNonNull(scheduledDate, "scheduledDate");
        Objects.requireNonNull(paymentDate, "paymentDate");
        final @Nullable LocalDate replacement = replacements.get(scheduledDate);
        return new ExCoupon(replacement != null ? replacement
                : counted(anchor == Anchor.SCHEDULED_DATE ? scheduledDate : paymentDate), accrual);
    }

    private LocalDate counted(final LocalDate from) {
        LocalDate date = kind == DayKind.CALENDAR_DAYS ? from.minusDays(count)
                : calendar.minusBusinessDays(from, count);
        if (rollBack) {
            date = calendar.previousBusinessDateIfHoliday(date);
        }
        return switch (firstWithout) {
            case ON_DATE -> date;
            case NEXT_DAY -> date.plusDays(1);
            case NEXT_BUSINESS_DAY -> calendar.nextBusinessDate(date);
        };
    }

    /// The days a rule counts.
    public enum DayKind {

        /// Every day.
        CALENDAR_DAYS,

        /// The business days of the rule's calendar.
        BUSINESS_DAYS
    }

    /// The date of a coupon that a rule counts from.
    public enum Anchor {

        /// The end of the coupon's scheduled period, before any adjustment to a business day.
        SCHEDULED_DATE,

        /// The date the coupon is paid.
        PAYMENT_DATE
    }

    /// The first settlement without the coupon, from the date counted.
    public enum FirstWithout {

        /// The date counted.
        ON_DATE,

        /// The day after it.
        NEXT_DAY,

        /// The business day after it.
        NEXT_BUSINESS_DAY
    }

    /// A builder of [ExCouponRule].
    public static final class Builder
            implements com.soliscode.common.core.builder.Builder<Builder, ExCouponRule> {

        private int count;
        private @Nullable DayKind kind;
        private @Nullable Anchor anchor;
        private @Nullable Calendar calendar;
        private boolean rollBack;
        private @Nullable FirstWithout firstWithout;
        private ExAccrual accrual = ExAccrual.NEGATIVE;
        private Map<LocalDate, LocalDate> replacements = Map.of();

        private Builder() {
        }

        /// Sets the days counted back.
        ///
        /// @param countArg the number of days.
        /// @param kindArg  the days that are counted.
        /// @return this builder.
        public Builder setCount(final int countArg, final DayKind kindArg) {
            this.count = countArg;
            this.kind = Objects.requireNonNull(kindArg, "kind");
            return this;
        }

        /// Sets the coupon's date that the days are counted from.
        ///
        /// @param anchorArg the date.
        /// @return this builder.
        public Builder setAnchor(final Anchor anchorArg) {
            this.anchor = Objects.requireNonNull(anchorArg, "anchor");
            return this;
        }

        /// Sets the calendar of the business days.
        ///
        /// @param calendarArg the calendar.
        /// @return this builder.
        public Builder setCalendar(final Calendar calendarArg) {
            this.calendar = Objects.requireNonNull(calendarArg, "calendar");
            return this;
        }

        /// Sets whether a date counted that is not a business day moves to the business day before it.
        ///
        /// @param rollBackArg whether it does.
        /// @return this builder.
        public Builder setRollBack(final boolean rollBackArg) {
            this.rollBack = rollBackArg;
            return this;
        }

        /// Sets the first settlement without the coupon, from the date counted.
        ///
        /// @param firstWithoutArg the rule for it.
        /// @return this builder.
        public Builder setFirstWithout(final FirstWithout firstWithoutArg) {
            this.firstWithout = Objects.requireNonNull(firstWithoutArg, "firstWithout");
            return this;
        }

        /// Sets the accrued interest from the first settlement without the coupon.
        ///
        /// @param accrualArg the accrued interest.
        /// @return this builder.
        public Builder setAccrual(final ExAccrual accrualArg) {
            this.accrual = Objects.requireNonNull(accrualArg, "accrual");
            return this;
        }

        /// Sets the first settlement without the coupon for single coupons.
        ///
        /// @param replacementsArg the settlement dates, by the coupon's scheduled date before any adjustment.
        /// @return this builder.
        public Builder setReplacements(final Map<LocalDate, LocalDate> replacementsArg) {
            this.replacements = Map.copyOf(Objects.requireNonNull(replacementsArg, "replacements"));
            return this;
        }

        @Override
        public Builder self() {
            return this;
        }

        @Override
        public Builder copy() {
            final Builder copy = new Builder();
            copy.count = count;
            copy.kind = kind;
            copy.anchor = anchor;
            copy.calendar = calendar;
            copy.rollBack = rollBack;
            copy.firstWithout = firstWithout;
            copy.accrual = accrual;
            copy.replacements = replacements;
            return copy;
        }

        /// Builds the rule.
        ///
        /// @return the rule.
        /// @throws com.soliscode.common.core.builder.IncompleteBuilderException naming a required setting that was
        ///         not given.
        /// @throws IllegalArgumentException naming `count` if it is negative.
        @Override
        public ExCouponRule build() {
            return new ExCouponRule(count, Required.setting(kind, "count"), Required.setting(anchor, "anchor"),
                    Required.setting(calendar, "calendar"), rollBack, Required.setting(firstWithout, "firstWithout"),
                    accrual, replacements);
        }
    }
}
