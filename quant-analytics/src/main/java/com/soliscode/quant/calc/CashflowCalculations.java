/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedInterestPayment;
import com.soliscode.quant.cashflows.FloatingInterestPayment;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;

/// This utility class contains non-valuation calculations based upon the instrument cashflows.
///
/// @author evanbergstrom
/// @since 1.0.0
public final class CashflowCalculations {

    private CashflowCalculations() {
    }

    /// Calculates the accrued interest at the settlement date based upon the current coupon period in
    /// the cashflow schedule. This calculation only handles fixed interest payments. From an ex-coupon date it is
    /// the accrual less the coupon, as [#accruedInterest(CashflowSchedule, LocalDate, Scenario)] says.
    ///
    /// @param cashflows   The cashflows for the instrument.
    /// @param settleDate  The settlement date to compute the accrued interest for.
    /// @return The accrued interest at the settlement date, negative from an ex-coupon date.
    /// @throws NullPointerException if any of the parameters are `null`.
    /// @see FixedInterestPayment
    /// @complexity _linear time_ based on the number of cashflows.
    public static double accruedFixedInterest(final CashflowSchedule cashflows,
                                              final LocalDate settleDate) {
        return cashflows.stream()
                .filter(FixedInterestPayment.class::isInstance).map(FixedInterestPayment.class::cast)
                .filter(cp -> cp.isInPeriod(settleDate))
                .map(cp -> {
                    final double notionalAtAccrualStart = remainingNotional(cashflows, cp.getAccrualStartDate(), true,
                        Scenario.empty());
                    final double accrual = cp.accruedInterest(settleDate, notionalAtAccrualStart);
                    return cp.isExCoupon(settleDate) ? accrual - cp.getCashAmount(notionalAtAccrualStart) : accrual;
                })
                .reduce(Double::sum)
                .orElse(0.0);
    }

    /// Calculates the accrued interest at the settlement date based upon the current coupon period in
    /// the cashflow schedule. This calculation only handles floating interest payments. From an ex-coupon date it is
    /// the accrual less the coupon, as [#accruedInterest(CashflowSchedule, LocalDate, Scenario)] says.
    ///
    /// @param cashflows          The cashflows for the instrument.
    /// @param settleDate         The settlement date to compute the accrued interest for.
    /// @param benchmarkRatePath  The benchmark rate that the coupons float on.
    /// @return The accrued interest at the settlement date, negative from an ex-coupon date.
    /// @throws NullPointerException if any of the parameters are `null`.
    /// @see FloatingInterestPayment
    /// @complexity _linear time_ based on the number of cashflows.
    public static double accrueFloatingInterest(final CashflowSchedule cashflows,
                                                final LocalDate settleDate,
                                                final RatePath benchmarkRatePath) {
        return cashflows.stream()
                .filter(FloatingInterestPayment.class::isInstance).map(FloatingInterestPayment.class::cast)
                .filter(cp -> cp.isInPeriod(settleDate))
                .map(cp -> {
                    final double notionalAtAccrualStart = remainingNotional(cashflows, cp.getAccrualStartDate(), true,
                            Scenario.empty());
                    final double accrual = cp.accruedInterest(settleDate, benchmarkRatePath, notionalAtAccrualStart);
                    return cp.isExCoupon(settleDate)
                            ? accrual - cp.getCashAmount(benchmarkRatePath, notionalAtAccrualStart) : accrual;
                })
                .reduce(Double::sum)
                .orElse(0.0);
    }

    /// Calculates the accrued interest at the settlement date based upon the current coupon period in
    /// the cashflow schedule. This calculation works for any interest payments. A market scenario must be provided
    /// to calculate floating or indexed cashflows.
    ///
    /// For each coupon whose accrual period holds the settlement date, it is the interest accrued to that date. From
    /// the coupon's ex-coupon date ([InterestPayment#isExCoupon(LocalDate)]) it is that interest less the whole
    /// coupon, which is negative: the seller keeps the coupon, and pays the buyer for the days left (UK Debt
    /// Management Office, *Formulae for Calculating Gilt Prices from Yields*, 4th edition, section 3). Both are on
    /// the notional outstanding when the period starts. What is taken off is
    /// [InterestPayment#getExCouponAmount], which an index multiplies as it does the interest accrued.
    ///
    /// @param cashflows          The cashflows for the instrument.
    /// @param settleDate         The settlement date to compute the accrued interest for.
    /// @param scenario           The market scenario to use.
    /// @throws NullPointerException if any of the parameters are `null`.
    /// @return The accrued interest at the settlement date, negative from an ex-coupon date.
    /// @complexity _linear time_ based on the number of cashflows.
    public static double accruedInterest(final CashflowSchedule cashflows, final LocalDate settleDate,
                                         final Scenario scenario) {
        return cashflows.stream()
                .filter(InterestPayment.class::isInstance).map(InterestPayment.class::cast)
                .filter(cp -> cp.isInPeriod(settleDate))
                .map(cp -> {
                    final double notionalAtAccrualStart = remainingNotional(cashflows, cp.getAccrualStartDate(), true,
                            scenario);
                    final double accrual = cp.accruedInterest(scenario, settleDate, notionalAtAccrualStart);
                    return cp.isExCoupon(settleDate)
                            ? accrual - cp.getExCouponAmount(scenario, settleDate, notionalAtAccrualStart) : accrual;
                })
                .reduce(Double::sum)
                .orElse(0.0);
    }

    /// Calculates the notional outstanding on a date: the original notional of the instrument less the principal
    /// payments scheduled before the date. A principal payment scheduled on the date itself is not counted, so on a
    /// principal payment's date this is the notional before it. This is
    /// [#remainingNotional(CashflowSchedule, LocalDate, boolean, Scenario)] with `inclusive` `false`.
    ///
    /// @param cashflows   The cashflows for the instrument.
    /// @param settleDate  The settlement date to compute the notional amount for.
    /// @param scenario    The market scenario to use.
    /// @throws NullPointerException if any of the parameters are `null`.
    /// @return The notional amount at settle.
    /// @complexity _linear time_ based on the number of cashflows.
    public static double remainingNotional(final CashflowSchedule cashflows,
                                           final LocalDate settleDate,
                                           final Scenario scenario) {
        return remainingNotional(cashflows, settleDate, false, scenario);
    }

    /// Calculates the notional outstanding on a date: the original notional of the instrument less the principal
    /// payments that have occurred by the date. A payment is judged by its scheduled date, as
    /// [Cashflow#hasOccurred(LocalDate, boolean)] judges it, not by its payment date: a payment scheduled before the
    /// date and paid after it, moved by a business-day adjustment, has been made. Whether a payment scheduled on the
    /// date itself is counted is the caller's choice: `inclusive` counts it, as the notional a coupon accrues on from
    /// that date needs; without it the result is the notional before it. The payments made are applied in the order
    /// of their scheduled dates, which a business-day adjustment can make differ from the schedule's payment-date
    /// order.
    ///
    /// @param cashflows   The cashflows for the instrument.
    /// @param date        The date to compute the notional amount for.
    /// @param inclusive   `true` to count the principal payments scheduled on the date, `false` to count only those
    ///                    scheduled before it.
    /// @param scenario    The market scenario to use.
    /// @throws NullPointerException if any of the parameters are `null`.
    /// @return The notional amount outstanding on the date.
    /// @complexity _linear time_ based on the number of cashflows, plus a sort of the principal payments made.
    public static double remainingNotional(final CashflowSchedule cashflows, final LocalDate date,
            final boolean inclusive, final Scenario scenario) {
        Objects.requireNonNull(date, "date");
        Objects.requireNonNull(scenario, "scenario");
        // The payments are applied in the order they are scheduled: a business-day adjustment can pay one after a
        // later-scheduled one, and the schedule is in payment-date order. The sort is stable, so payments scheduled
        // on the same date keep the schedule's order.
        final List<Cashflow> made = new ArrayList<>();
        for (final Cashflow cf : cashflows) {
            if (cf.isPrincipal() && cf.hasOccurred(date, inclusive)) {
                made.add(cf);
            }
        }
        made.sort(Comparator.comparing(Cashflow::getScheduledDate));
        double remainingNotional = cashflows.getOriginalNotional();
        for (final Cashflow cf : made) {
            remainingNotional -= cf.getNotionalAmount(scenario, remainingNotional);
        }
        return remainingNotional;
    }

    /// The indices of the cashflows in the order of their scheduled dates ([Cashflow#getScheduledDate]). Of those
    /// scheduled on the same date, principal comes after the others, as [Cashflow#compareTo(Cashflow)] has it for one
    /// payment date, so a coupon is on the notional before a redemption due with it even where the redemption is paid
    /// first (F-002 design section 2.2); otherwise they are in the schedule's order. A schedule is in payment-date
    /// order, and a business-day adjustment, a tie on the payment date or a caller's schedule can pay a cashflow after
    /// one scheduled later; a walk over principal applies it in this order, as
    /// [#remainingNotional(CashflowSchedule, LocalDate, boolean, Scenario)] does (#50).
    ///
    /// @param cashflows the cashflows.
    /// @return the indices of the cashflows, in scheduled order.
    static int[] scheduledOrder(final List<Cashflow> cashflows) {
        // A sorted stream of an ordered source is stable.
        return IntStream.range(0, cashflows.size()).boxed()
                .sorted(Comparator.comparing((Integer i) -> cashflows.get(i).getScheduledDate())
                        .thenComparing(i -> cashflows.get(i).isPrincipal()))
                .mapToInt(Integer::intValue)
                .toArray();
    }

    /// Refuses a solve from a price or present value when no cashflow remains after the settlement date, by the
    /// cut-off of [CashflowSchedule#remaining]: there is no yield or spread to solve for, and a result of zero could
    /// not be told from a yield or spread of zero (#54).
    ///
    /// @param cashflows  the cashflows.
    /// @param settleDate the settlement date.
    /// @param scenario   the market scenario to use.
    /// @param what       what would be solved for, such as "a yield".
    /// @throws IllegalArgumentException if no cashflow remains after the settlement date.
    static void requireCashflowRemaining(final CashflowSchedule cashflows, final LocalDate settleDate,
            final Scenario scenario, final String what) {
        if (cashflows.remaining(settleDate, scenario).isEmpty()) {
            throw noCashflowRemains(settleDate, what);
        }
    }

    /// The refusal of [#requireCashflowRemaining], for a caller that knows already that no cashflow remains.
    ///
    /// @param settleDate the settlement date.
    /// @param what       what would be solved for, such as "a yield".
    /// @return the exception to throw.
    public static IllegalArgumentException noCashflowRemains(final LocalDate settleDate, final String what) {
        return new IllegalArgumentException("settleDate: " + settleDate
                + " is on or after the last cash flow's scheduled date, so no cash flow remains to solve " + what
                + " for");
    }

    /// The interest a stream redeemed on a date pays with its redemption price (F-006 design section 3.3, R-06),
    /// which the present value with options and the OAS walk (F-007) both pay: the
    /// coupon accrued to the date for the coupon whose accrual period holds it strictly inside, and the full coupon
    /// whose accrual period ends on it.
    static double interestAtRedemption(final CashflowSchedule remaining, final LocalDate date,
            final double notional, final Scenario scenario) {
        double interest = 0.0;
        for (final Cashflow cf : remaining) {
            if (cf instanceof InterestPayment ip) {
                final LocalDate start = ip.getAccrualStartDate();
                final LocalDate end = ip.getAccrualEndDate();
                if (end.isEqual(date)) {
                    interest += ip.getCashAmount(scenario, notional);
                } else if (start.isBefore(date) && end.isAfter(date)) {
                    interest += ip.accruedInterest(scenario, date, notional);
                }
            }
        }
        return interest;
    }

    /// Calculates the total amount of interest payments over the lifetime of the instrument. This method does not
    /// consider the potential exercise of any options. Each interest payment is on the notional outstanding after the
    /// principal payments scheduled before it, and before those scheduled on its own date. What an index adds to
    /// principal and a coupon pays ([Cashflow#getIndexUplift]) is not interest.
    ///
    /// @param cashflows  The cashflows for the instrument.
    /// @param scenario    The market scenario to use.
    /// @return The total interest amount.
    /// @complexity _linear time_ based on the number of cashflows, plus a sort by scheduled date.
    public static double totalInterestPayment(final CashflowSchedule cashflows,
                                              final Scenario scenario) {

        double totalInterest = 0.0;
        double remainingNotional = cashflows.getOriginalNotional();
        for (final int i : scheduledOrder(cashflows)) {
            final Cashflow cf = cashflows.get(i);
            if (cf.isPrincipal()) {
                final double cfNotionalAmount = cf.getNotionalAmount(scenario, remainingNotional);
                remainingNotional -= cfNotionalAmount;
            } else if (cf.isInterest()) {
                totalInterest += cf.getCashAmount(scenario, remainingNotional)
                        - cf.getIndexUplift(scenario, remainingNotional);
            }
        }
        return totalInterest;
    }

}
