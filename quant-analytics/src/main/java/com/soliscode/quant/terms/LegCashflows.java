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
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.pricing.PerpetualTail;
import com.soliscode.quant.pricing.PricingTerms;

/// The cash flows of a leg and the dates they were made from. The [CashflowGenerator] makes it.
///
/// @param schedule       the cash flows, on the leg's notional and with its sign, whichever side the leg is.
/// @param couponPeriods  the periods of the coupons, in order.
/// @param regularDates   the starts and ends of the schedule's regular periods, in order, each once.
/// @param redemptionDate the date a repayment at the maturity is scheduled on, whether or not the notional is repaid
///                       before it. For a perpetual leg, which has none, the end of the last cycle made.
/// @param tail           what follows the cash flows of a perpetual leg, or empty for one that ends.
public record LegCashflows(CashflowSchedule schedule, List<CouponPeriod> couponPeriods,
        List<LocalDate> regularDates, LocalDate redemptionDate, Optional<PerpetualTail> tail) {

    /// Checks the parts, and copies the lists.
    ///
    /// @param schedule       the cash flows.
    /// @param couponPeriods  the periods of the coupons, in order.
    /// @param regularDates   the starts and ends of the schedule's regular periods, in order, each once.
    /// @param redemptionDate the date the redemption is scheduled on.
    /// @param tail           what follows the cash flows of a perpetual leg.
    /// @throws NullPointerException if an argument is `null`.
    public LegCashflows {
        Objects.requireNonNull(schedule, "schedule");
        couponPeriods = List.copyOf(Objects.requireNonNull(couponPeriods, "couponPeriods"));
        regularDates = List.copyOf(Objects.requireNonNull(regularDates, "regularDates"));
        Objects.requireNonNull(redemptionDate, "redemptionDate");
        Objects.requireNonNull(tail, "tail");
    }

    /// Returns the accrued interest at a settlement date, on the notional outstanding: the schedule's, which from a
    /// coupon's ex-coupon date is the interest accrued less the coupon, or 0 from that date where the leg's
    /// [ExCouponRule] says [ExAccrual#ZERO].
    ///
    /// @param settleDate the settlement date.
    /// @param scenario   the scenario that a floating coupon is read from.
    /// @return the accrued interest.
    /// @throws NullPointerException if an argument is `null`.
    public double accruedInterest(final LocalDate settleDate, final Scenario scenario) {
        Objects.requireNonNull(settleDate, "settleDate");
        Objects.requireNonNull(scenario, "scenario");
        for (final CouponPeriod period : couponPeriods) {
            if (period.exCoupon().isPresent() && isZeroOn(period, period.exCoupon().get(), settleDate)) {
                return 0.0;
            }
        }
        return PricingTerms.builder(schedule, MarketConvention.DEFAULT, PriceConvention.CLEAN_PRICE).build()
                .accruedInterest(settleDate, scenario);
    }

    private static boolean isZeroOn(final CouponPeriod period, final ExCoupon exCoupon, final LocalDate settleDate) {
        return exCoupon.accrual() == ExAccrual.ZERO && !settleDate.isBefore(exCoupon.firstWithout())
                && settleDate.isBefore(period.accrual().getEndDate());
    }
}
