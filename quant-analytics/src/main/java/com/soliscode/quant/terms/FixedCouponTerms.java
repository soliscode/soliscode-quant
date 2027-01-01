/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.rate.SimpleCompounding;
import com.soliscode.quant.schedule.PeriodLength;
import com.soliscode.quant.schedule.SchedulePeriod;
import com.soliscode.quant.time.daycount.DayCount;

/// A coupon at a fixed rate, or at a rate that steps up or down on given dates (F-002 requirements R-08). Each coupon
/// is a [FixedCoupon].
///
/// @param rates           the rates and the dates they start from, in order. A period has the rate in force at its
///                        start, and no rate may start inside one. A rate that starts after the last period is never
///                        in force, so one list may serve several segments.
/// @param basis           the basis of the coupon's amount. Actual/Actual (ICMA) counts a period in days as the
///                        nearest whole number of months, and refuses one shorter than half a month.
/// @param amountRule      how the amount of a period is found.
/// @param accrualDayCount the day count of the accrued interest, or empty for the coupon's own accrual, by the
///                        amount's day count.
/// @param oddPeriodDayCount the day count of the amount of an odd period under `COUPON_PERIODS`, or empty for the
///                        accrued interest's. Only a coupon with that rule and an accrual day count has one.
/// @param firstCoupon     what a first period shorter than a regular one pays. It is for the leg's first coupon, at the
///                        start of the leg: after a segment with coupons it does nothing, and after one without, a
///                        full first coupon is refused.
public record FixedCouponTerms(List<RateStep> rates, InterestRateBasis basis, FixedCoupon.AmountRule amountRule,
        Optional<DayCount> accrualDayCount, Optional<DayCount> oddPeriodDayCount, FirstCoupon firstCoupon)
        implements CouponTerms {

    private static final int MONTHS_IN_YEAR = 12;

    /// Checks the parts, and copies the rates.
    ///
    /// @param rates           the rates and the dates they start from, in order.
    /// @param basis           the basis of the coupon's amount.
    /// @param amountRule      how the amount of a period is found.
    /// @param accrualDayCount the day count of the accrued interest, if it has one of its own.
    /// @param oddPeriodDayCount the day count of the amount of an odd period, if it is not the accrued interest's.
    /// @param firstCoupon     what a first period shorter than a regular one pays.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `rates` if there is none, or their dates are not in order; or `basis` if
    ///         it compounds periodically and its frequency is no times a year; or `oddPeriodDayCount` if there is one
    ///         and the coupon would not read it.
    public FixedCouponTerms {
        rates = List.copyOf(Objects.requireNonNull(rates, "rates"));
        Objects.requireNonNull(basis, "basis");
        Objects.requireNonNull(amountRule, "amountRule");
        Objects.requireNonNull(accrualDayCount, "accrualDayCount");
        Objects.requireNonNull(oddPeriodDayCount, "oddPeriodDayCount");
        Objects.requireNonNull(firstCoupon, "firstCoupon");
        if (oddPeriodDayCount.isPresent()
                && (accrualDayCount.isEmpty() || amountRule != FixedCoupon.AmountRule.COUPON_PERIODS)) {
            throw new IllegalArgumentException("oddPeriodDayCount is read only under the amount rule COUPON_PERIODS, "
                    + "and beside an accrualDayCount");
        }
        Measured.checkFrequency("basis", basis);
        if (rates.isEmpty()) {
            throw new IllegalArgumentException("rates must hold at least one rate");
        }
        for (int i = 1; i < rates.size(); i++) {
            if (!rates.get(i - 1).startDate().isBefore(rates.get(i).startDate())) {
                throw new IllegalArgumentException("rates must be in order of date: "
                        + rates.get(i - 1).startDate() + " then " + rates.get(i).startDate());
            }
        }
    }

    /// {@inheritDoc}
    /// It is the date of the last rate.
    @Override
    public Optional<LocalDate> repeatsFrom() {
        return Optional.of(rates.getLast().startDate());
    }

    /// Returns a builder. The rate and the basis are required. By default the amount rule is
    /// [com.soliscode.quant.cashflows.FixedCoupon.AmountRule#DAY_COUNT], the coupon has its own accrual, and a short
    /// first period is prorated.
    ///
    /// @return a new builder.
    public static Builder builder() {
        return new Builder();
    }

    /// Returns a builder that holds these terms' settings.
    ///
    /// @return a new builder.
    public Builder toBuilder() {
        return new Builder().setRates(rates).setBasis(basis).setAmountRule(amountRule)
                .setAccrualDayCount(accrualDayCount).setOddPeriodDayCount(oddPeriodDayCount)
                .setFirstCoupon(firstCoupon);
    }

    /// Returns these terms with their interest accrued on another day count, and every coupon's amount as it is.
    ///
    /// @param dayCount the day count of the accrued interest.
    /// @return the terms.
    FixedCouponTerms accruingOn(final DayCount dayCount) {
        final Builder accruing = toBuilder().setAccrualDayCount(dayCount);
        if (amountRule == FixedCoupon.AmountRule.COUPON_PERIODS) {
            // An odd period's amount is by the accrual day count where it has none of its own.
            accruing.setOddPeriodDayCount(oddPeriodDayCount.or(() -> accrualDayCount)
                    .or(() -> Optional.of(basis.getDayCount())));
        }
        return accruing.build();
    }

    /// Returns this coupon at one rate for every period, in place of its steps.
    ///
    /// @param rate the annual rate, as a decimal.
    /// @return the coupon.
    @Override
    public Optional<CouponTerms> withRate(final double rate) {
        return Optional.of(toBuilder().setRate(rate).build());
    }

    /// {@inheritDoc}
    /// It is for a basis of simple interest.
    @Override
    public boolean isLinearInRate() {
        return Measured.isSimple(basis);
    }

    @Override
    public Optional<InterestRateBasis> rateBasis() {
        return Optional.of(basis);
    }

    /// {@inheritDoc}
    ///
    /// @throws IllegalArgumentException naming `amountRule` if it is `COUPON_PERIODS`, which pays every regular period
    ///         the rate over the periods in a year, and the schedule's period is not 1 to 12 whole months, or interest
    ///         follows the adjusted dates.
    @Override
    public void checkSchedule(final ScheduleTerms schedule) {
        if (amountRule != FixedCoupon.AmountRule.COUPON_PERIODS) {
            return;
        }
        final Period period = schedule.period();
        final long months = period.toTotalMonths();
        if (months < 1 || months > MONTHS_IN_YEAR || period.get(ChronoUnit.DAYS) != 0) {
            throw new IllegalArgumentException("amountRule: COUPON_PERIODS needs a period of 1 to 12 whole months, not "
                    + period);
        }
        if (schedule.interestFollowsAdjustment()) {
            throw new IllegalArgumentException("amountRule: COUPON_PERIODS pays a regular period the same whatever its "
                    + "days, so interest cannot follow the adjusted dates");
        }
    }

    /// {@inheritDoc}
    ///
    /// @throws IllegalArgumentException naming `rates` if a rate starts inside the period, none is in force at its
    ///         start, or it leaves nothing of the notional within the period, which is asked under `COMPOUNDED`
    ///         whatever the basis, and under the other rules of a basis that is not at simple interest;
    ///         `firstCoupon` if the first coupon is to be paid in full and its period is not the end of a regular one;
    ///         `basis`, `accrualDayCount` or `oddPeriodDayCount` if that day count cannot measure the period; or
    ///         `amountRule` if it is `COUPON_PERIODS` and the period accrues on other dates than its schedule's.
    @Override
    public InterestPayment coupon(final CouponPeriod period) {
        final FixedRate rate = new FixedRate(rateFor(period.scheduled()), basis);
        final SchedulePeriod over = accrualPeriod(period);
        // At simple interest every rate has an amount, but one that compounds may take the notional to nothing within
        // the period, and its amount then means nothing whatever the rule.
        if (amountRule == FixedCoupon.AmountRule.COMPOUNDED
                || !(basis.getCompounding() instanceof SimpleCompounding)) {
            Measured.checkCompounds("rates", rate.getAnnualRate(), basis, over);
        }
        if (accrualDayCount.isEmpty()) {
            // The accrued interest is measured by the basis even where the amount rule does not need it to be.
            Measured.years("basis", over, basis.getDayCount());
            return Measured.by("basis", over,
                    () -> new FixedCoupon(rate, over, period.exCouponDate(), amountRule));
        }
        // The coupon does not measure its period by this day count until it is asked for its accrued interest.
        final DayCount dayCount = accrualDayCount.get();
        final DayCount oddDayCount = oddPeriodDayCount.orElse(dayCount);
        Measured.years("accrualDayCount", over, dayCount);
        oddPeriodDayCount.ifPresent(odd -> Measured.years("oddPeriodDayCount", over, odd));
        return Measured.by("basis", over,
                () -> new FixedCoupon(rate, over, period.exCouponDate(), dayCount, amountRule, oddDayCount));
    }

    private double rateFor(final SchedulePeriod period) {
        @Nullable RateStep inForce = null;
        for (final RateStep step : rates) {
            if (!step.startDate().isAfter(period.getStartDate())) {
                inForce = step;
            } else if (step.startDate().isBefore(period.getEndDate())) {
                throw new IllegalArgumentException("rates: the rate from " + step.startDate()
                        + " starts inside the coupon period from " + period.getStartDate() + " to "
                        + period.getEndDate());
            }
        }
        if (inForce == null) {
            throw new IllegalArgumentException("rates: no rate is in force on " + period.getStartDate()
                    + ", when a coupon period starts");
        }
        return inForce.rate();
    }

    private SchedulePeriod accrualPeriod(final CouponPeriod period) {
        final SchedulePeriod scheduled = period.scheduled();
        final SchedulePeriod accrual = period.accrual();
        if (scheduled.isRegular()) {
            if (amountRule == FixedCoupon.AmountRule.COUPON_PERIODS
                    && !(accrual.getStartDate().equals(scheduled.getStartDate())
                    && accrual.getEndDate().equals(scheduled.getEndDate()))) {
                throw new IllegalArgumentException("amountRule: COUPON_PERIODS pays a regular period the same whatever "
                        + "its days, and the one from " + scheduled.getStartDate() + " to " + scheduled.getEndDate()
                        + " accrues from " + accrual.getStartDate() + " to " + accrual.getEndDate());
            }
            return accrual;
        }
        if (firstCoupon == FirstCoupon.PRORATED || !period.first()) {
            return accrual;
        }
        final LocalDate regularStart = scheduled.getRefStartDate();
        if (!regularStart.isBefore(scheduled.getStartDate())
                || !scheduled.getRefEndDate().equals(scheduled.getEndDate())) {
            throw new IllegalArgumentException("firstCoupon: only a period that is the end of a regular one pays a "
                    + "full coupon, not the one from " + scheduled.getStartDate() + " to " + scheduled.getEndDate());
        }
        return new SchedulePeriod(regularStart, accrual.getEndDate(), accrual.getAdjustedStartDate(),
                accrual.getAdjustedEndDate(), regularStart, accrual.getEndDate(), PeriodLength.REGULAR);
    }

    /// A builder of [FixedCouponTerms].
    public static final class Builder
            implements com.soliscode.common.core.builder.Builder<Builder, FixedCouponTerms> {

        private @Nullable List<RateStep> rates;
        private @Nullable InterestRateBasis basis;
        private FixedCoupon.AmountRule amountRule = FixedCoupon.AmountRule.DAY_COUNT;
        private Optional<DayCount> accrualDayCount = Optional.empty();
        private Optional<DayCount> oddPeriodDayCount = Optional.empty();
        private FirstCoupon firstCoupon = FirstCoupon.PRORATED;

        private Builder() {
        }

        /// Sets one rate for every period.
        ///
        /// @param rateArg the annual rate, as a decimal.
        /// @return this builder.
        public Builder setRate(final double rateArg) {
            return setRates(List.of(RateStep.always(rateArg)));
        }

        /// Sets the rates and the dates they start from.
        ///
        /// @param ratesArg the rates, in order of date.
        /// @return this builder.
        public Builder setRates(final List<RateStep> ratesArg) {
            this.rates = List.copyOf(Objects.requireNonNull(ratesArg, "rates"));
            return this;
        }

        /// Sets the basis of the coupon's amount.
        ///
        /// @param basisArg the basis.
        /// @return this builder.
        public Builder setBasis(final InterestRateBasis basisArg) {
            this.basis = Objects.requireNonNull(basisArg, "basis");
            return this;
        }

        /// Sets how the amount of a period is found.
        ///
        /// @param amountRuleArg the rule.
        /// @return this builder.
        public Builder setAmountRule(final FixedCoupon.AmountRule amountRuleArg) {
            this.amountRule = Objects.requireNonNull(amountRuleArg, "amountRule");
            return this;
        }

        /// Sets the day count of the accrued interest.
        ///
        /// @param accrualDayCountArg the day count.
        /// @return this builder.
        public Builder setAccrualDayCount(final DayCount accrualDayCountArg) {
            return setAccrualDayCount(Optional.of(accrualDayCountArg));
        }

        /// Sets the day count of the accrued interest, or clears it.
        ///
        /// @param accrualDayCountArg the day count, or empty for the coupon's own accrual.
        /// @return this builder.
        public Builder setAccrualDayCount(final Optional<DayCount> accrualDayCountArg) {
            this.accrualDayCount = Objects.requireNonNull(accrualDayCountArg, "accrualDayCount");
            return this;
        }

        /// Sets the day count of the amount of an odd period under
        /// [com.soliscode.quant.cashflows.FixedCoupon.AmountRule#COUPON_PERIODS], or clears it.
        ///
        /// @param oddPeriodDayCountArg the day count, or empty for the accrued interest's.
        /// @return this builder.
        public Builder setOddPeriodDayCount(final Optional<DayCount> oddPeriodDayCountArg) {
            this.oddPeriodDayCount = Objects.requireNonNull(oddPeriodDayCountArg, "oddPeriodDayCount");
            return this;
        }

        /// Sets what a first period shorter than a regular one pays.
        ///
        /// @param firstCouponArg the rule.
        /// @return this builder.
        public Builder setFirstCoupon(final FirstCoupon firstCouponArg) {
            this.firstCoupon = Objects.requireNonNull(firstCouponArg, "firstCoupon");
            return this;
        }

        @Override
        public Builder self() {
            return this;
        }

        @Override
        public Builder copy() {
            final Builder copy = new Builder();
            copy.rates = rates;
            copy.basis = basis;
            copy.amountRule = amountRule;
            copy.accrualDayCount = accrualDayCount;
            copy.oddPeriodDayCount = oddPeriodDayCount;
            copy.firstCoupon = firstCoupon;
            return copy;
        }

        /// Builds the coupon's terms.
        ///
        /// @return the terms.
        /// @throws com.soliscode.common.core.builder.IncompleteBuilderException naming `rates` or `basis` if it was
        ///         not given.
        /// @throws IllegalArgumentException as the record's constructor does.
        @Override
        public FixedCouponTerms build() {
            return new FixedCouponTerms(Required.setting(rates, "rates"), Required.setting(basis, "basis"),
                    amountRule, accrualDayCount, oddPeriodDayCount, firstCoupon);
        }
    }
}
