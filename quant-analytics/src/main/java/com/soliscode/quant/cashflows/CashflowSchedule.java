/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.cashflows;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import com.soliscode.quant.model.Scenario;

/**
 * An object that represents the cashflows payed by an instrument over time. The cashflows will result from
 * both interest and principal payments until the final redemption. It does not include cashflows that result
 * from the exercise of any options. For optional cashflows, see {@link com.soliscode.quant.option}.
 * <p>
 * Modeling the cashflow schedule of an instrument allows analyses to be written that will work on any instrument
 * for which the cashflows are available: the pricing engine ({@link com.soliscode.quant.pricing.PricingEngine})
 * values any schedule as a {@link com.soliscode.quant.pricing.CashflowInstrument}.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface CashflowSchedule extends List<Cashflow> {

    /**
     * Creates a cashflow schedule from a list of cashflows and the original notional amount. The cashflows are copied
     * and sorted, as {@link ListCashflowSchedule#ListCashflowSchedule(List, double)} says.
     * @param cashflows A list of cashflows, in any order.
     * @param notional  The original notional amount.
     * @return A new instance of CashflowSchedule
     */
    static CashflowSchedule of(final List<Cashflow> cashflows, final double notional) {
        return new ListCashflowSchedule(cashflows, notional);
    }

    /**
     * Provides the cashflows as a {@code Stream}.
     * @return A stream of the cashflows.
     */
    @Override
    Stream<Cashflow> stream();

    /**
     * Provides the remaining cashflows after the settlement date as a list: those the buyer receives. Each cashflow is
     * judged by its scheduled date ({@link Cashflow#getScheduledDate()}): one scheduled on or before the settlement
     * date is the seller's, so it is not included, and the schedule's original notional is the notional left after
     * the principal payments scheduled on or before the settlement date. A coupon that is ex-coupon at the settlement
     * date ({@link InterestPayment#isExCoupon(LocalDate)}) is the seller's too. The list is unmodifiable.
     * @param settleDate The settlement date.
     * @param scenario   The market scenario to use.
     * @return The remaining cashflows.
     */
    CashflowSchedule remaining(LocalDate settleDate, Scenario scenario);

    /**
     * Returns the last principal payment in the cashflow schedule: the one with the latest scheduled date
     * ({@link Cashflow#getScheduledDate()}), the last in the schedule's order among those scheduled on that date.
     * @return the final principal payment;
     */
    Optional<PrincipalPayment> finalRedemption();

    /**
     * Gets the original notional amount for the cashflow schedule.
     * @return the originalNotional
     */
    double getOriginalNotional();

    /**
     * Gets the latest date in the cashflow schedule.
     * @return An {@link Optional} with the latest date if there is one, or am empty {@code Optional} if there is not.
     */
    Optional<LocalDate> maxDate();

    /**
     * Gets the distinct cashflow dates in increasing order: a date on which several cashflows are paid appears once.
     * @return the cashflow dates.
     */
    List<LocalDate> getCashflowDates();

    /**
     * Determines if the cashflow schedule has any uncertain payments that would require a {@code Scenario} to value.
     * @return {@code true} if the schedule has any uncertain cashflows, {@code false} if not.
     */
    boolean hasUncertainPayments();

    /**
     * Determines if the cashflow schedule contains interest payments.
     * @return {@code true} if the schedule contains interest payments, {@code false} if it does not.
     */
    boolean hasInterestPayments();

    /**
     * Gets all the cashflows that result from interest payments.
     * @return A list of the coupon payments.
     */
    List<InterestPayment> getInterestPayments();

    /**
     * Determines if there are any partial principal payments (i.e. amortizations) in the cashflow schedule.
     * @return {@code true} if there are partial principal payments, {@code false} if there are not.
     */
    boolean hasPartialPrincipalPayments();

    /**
     * Gets the cashflows that are a {@link PartialPrincipalPayment}. A repayment of another class, as one that follows
     * an index is, is not among them, though {@link #hasPartialPrincipalPayments()} counts it: find it by
     * {@link Cashflow#isPrincipal()} and {@link Cashflow#isFinalRedemption()}.
     * @return A list of the partial principal payments.
     */
    List<PartialPrincipalPayment> getPartialPrincipalPayments();

    /**
     * Returns an empty cashflow schedule.
     * @return and empty cashflow schedule.
     */
    static CashflowSchedule empty() {
        return ListCashflowSchedule.EMPTY;
    }
}
