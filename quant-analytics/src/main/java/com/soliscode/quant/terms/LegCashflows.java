/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.pricing.PerpetualTail;
import com.soliscode.quant.pricing.PricingTerms;
import com.soliscode.quant.pricing.YieldFlows;

/// The cash flows of a leg and the dates they were made from. The [CashflowGenerator] makes it.
///
/// @param schedule       the cash flows, on the leg's notional and with its sign, whichever side the leg is.
/// @param couponPeriods  the periods of the coupons, in order.
/// @param regularDates   the starts and ends of the schedule's regular periods, in order, each once.
/// @param redemptionDate the date a repayment at the maturity is scheduled on, whether or not the notional is repaid
///                       before it. For a perpetual leg, which has none, the end of the last cycle made.
/// @param tail           what follows the cash flows of a perpetual leg, or empty for one that ends.
/// @param indexed        the real side of a leg whose payments follow an index, or empty for one whose do not.
public record LegCashflows(CashflowSchedule schedule, List<CouponPeriod> couponPeriods,
        List<LocalDate> regularDates, LocalDate redemptionDate, Optional<PerpetualTail> tail,
        Optional<IndexedLeg> indexed) {

    /// Checks the parts, and copies the lists.
    ///
    /// @param schedule       the cash flows.
    /// @param couponPeriods  the periods of the coupons, in order.
    /// @param regularDates   the starts and ends of the schedule's regular periods, in order, each once.
    /// @param redemptionDate the date the redemption is scheduled on.
    /// @param tail           what follows the cash flows of a perpetual leg.
    /// @param indexed        the real side of a leg whose payments follow an index.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `indexed` if it has not as many cash flows as the schedule.
    public LegCashflows {
        Objects.requireNonNull(schedule, "schedule");
        couponPeriods = List.copyOf(Objects.requireNonNull(couponPeriods, "couponPeriods"));
        regularDates = List.copyOf(Objects.requireNonNull(regularDates, "regularDates"));
        Objects.requireNonNull(redemptionDate, "redemptionDate");
        Objects.requireNonNull(tail, "tail");
        final int size = schedule.size();
        Objects.requireNonNull(indexed, "indexed").map(leg -> leg.realCashflows().size()).ifPresent(real -> {
            if (real != size) {
                throw new IllegalArgumentException("indexed: it has " + real + " real cash flows for " + size
                        + " in the schedule, and must have one for each, in its order");
            }
        });
    }

    /// Returns the accrued interest at a settlement date, on the notional outstanding: the schedule's, which from a
    /// coupon's ex-coupon date is the interest accrued less the coupon, or 0 from that date where the leg's
    /// [ExCouponRule] says [ExAccrual#ZERO].
    ///
    /// That of an indexed leg is the real one times the index ratio of the date that [IndexReference#accrualDate]
    /// gives, a coupon taken off included.
    ///
    /// @param settleDate the settlement date.
    /// @param scenario   the scenario that a floating coupon and an index are read from.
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
        if (indexed.isEmpty()) {
            return accruedInterest(schedule, settleDate, scenario);
        }
        final IndexedLeg leg = indexed.get();
        final double real = accruedInterest(leg.realCashflows(), settleDate, scenario);
        // Nothing accrued needs no index.
        return real == 0.0 ? real : real * leg.accrualRatio(settleDate, couponDate(leg, settleDate), scenario);
    }

    /// Gives a view of the money cash flows the leg's own exercise scale: that of an index-linked leg is its index
    /// ratio, since an option's price is for the real notional.
    YieldFlows withExerciseScale(final YieldFlows view) {
        return indexed.map(leg -> view.withExerciseScale(leg::exerciseScale)).orElse(view);
    }

    /// The date that the ratio of the coupon accruing on a day is taken on.
    private LocalDate couponDate(final IndexedLeg leg, final LocalDate settleDate) {
        return leg.realCashflows().stream().filter(InterestPayment.class::isInstance)
                .filter(coupon -> coupon.getScheduledDate().isAfter(settleDate))
                .min(Comparator.comparing(Cashflow::getScheduledDate))
                .map(coupon -> IndexRatio.dateOf(leg.indexation(), coupon)).orElse(settleDate);
    }

    private static double accruedInterest(final CashflowSchedule schedule, final LocalDate settleDate,
            final Scenario scenario) {
        return PricingTerms.builder(schedule, MarketConvention.DEFAULT, PriceConvention.CLEAN_PRICE).build()
                .accruedInterest(settleDate, scenario);
    }

    private static boolean isZeroOn(final CouponPeriod period, final ExCoupon exCoupon, final LocalDate settleDate) {
        return exCoupon.accrual() == ExAccrual.ZERO && !settleDate.isBefore(exCoupon.firstWithout())
                && settleDate.isBefore(period.accrual().getEndDate());
    }
}
