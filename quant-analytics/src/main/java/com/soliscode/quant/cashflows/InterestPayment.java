/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.cashflows;

import java.time.LocalDate;

import com.soliscode.quant.model.Scenario;

/**
 * This is the interface for all interest payment cashflow classes.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface InterestPayment extends Cashflow {

    /**
     * Calculates the accrued interest on a settlement date in the payment period. There are more specific versions
     * of this method that do not require a scenario in the {@link FixedInterestPayment} and
     * {@link FloatingInterestPayment} interfaces.
     *
     * @param scenario    The market scenario to use.
     * @param settleDate  The settlement date.
     * @param notional    The notional amount during the payment period.
     * @return The interest accrued from the start of the period, whether or not the coupon is ex-coupon at the date:
     *         the accrued interest of a schedule takes the coupon off from its ex-coupon date.
     * @see Scenario
     */
    double accruedInterest(Scenario scenario, LocalDate settleDate, double notional);

    /**
     * {@inheritDoc}
     * For interest payments, this value will always be zero.
     * @return always returns zero.
     */
    @Override
    default double getNotionalAmount(final Scenario scenario, final double notional) {
        return 0.0;
    }

    /**
     * Determines if the coupon payment has an ex-coupon date that is before the coupon date.
     *
     * @return {@code true} if there is an ex-coupon date, {@code false} if there is not.
     */
    boolean hasExCouponDate();

    /**
     * Gets the ex-coupon date for the coupon payment: the first settlement date without the coupon. The buyer of a
     * trade that settles on or after it does not get the coupon, which stays with the seller
     * ({@link #isExCoupon(LocalDate)}). A market may give the name to the day before: the UK Debt Management Office's
     * ex-dividend date is the last settlement with the dividend, so the date here is the business day after it. If
     * there is no ex-coupon date prior to the coupon date, the coupon date will be returned.
     *
     * @return the ex-coupon date.
     */
    LocalDate getExCouponDate();

    /**
     * {@inheritDoc}
     * For an interest payment, this is the end of its accrual period: a coupon that falls on a non-business day is
     * paid later (31 CFR 356.30(a): "on the next business day", "without additional interest"), but it is owed for
     * the period that ends on the scheduled date.
     * @return The end of the accrual period.
     */
    @Override
    default LocalDate getScheduledDate() {
        return getAccrualEndDate();
    }

    /**
     * {@inheritDoc}
     * For an interest payment, this is judged by its scheduled date, the end of its accrual period, not the payment
     * date: the holder when the period ends is owed the coupon, and the next period's interest accrues to the buyer
     * from that date. So a coupon whose period ends on a Saturday, paid on the Monday, has occurred on the Sunday.
     */
    @Override
    default boolean hasOccurred(final LocalDate date, final boolean inclusive) {
        final LocalDate scheduled = getScheduledDate();
        return date.isAfter(scheduled) || (date.isEqual(scheduled) && inclusive);
    }

    /**
     * {@inheritDoc}
     * For an interest payment, this is judged by its scheduled date, as {@link #hasOccurred(LocalDate, boolean)} is,
     * so a coupon whose period ends on a Saturday, paid on the Monday, is no longer pending for a trade that settles
     * on the Monday. A coupon that is ex-coupon at the date is not pending either.
     */
    @Override
    default boolean isPending(final LocalDate date, final boolean inclusive) {
        return !hasOccurred(date, !inclusive) && !isExCoupon(date);
    }

    /**
     * Determines if the coupon payment is ex-coupon. If the coupon payment is ex-coupon, then the payment
     * will be made to the holder of the bond prior to the settlement date.
     *
     * @param settleDate the settlement date for the trade.
     * @return {@code true} if the coupon payment is ex-coupon, {@code false} if it is not.
     */
    default boolean isExCoupon(final LocalDate settleDate) {
        if (hasExCouponDate()) {
            return !getExCouponDate().isAfter(settleDate);
        } else {
            return false;
        }
    }

    /**
     * Returns what the accrued interest of a settlement from the ex-coupon date has taken off for this coupon, which
     * the seller keeps. By default it is the coupon without what an index adds to principal
     * ({@link #getIndexUplift}). A coupon that an index multiplies may answer with the index of the settlement, as
     * the accrued interest is at, and not of its own date.
     *
     * @param scenario   The market scenario to use.
     * @param settleDate The settlement date, on or after the ex-coupon date.
     * @param notional   The notional amount outstanding at the start of the accrual period.
     * @return the amount taken off.
     */
    default double getExCouponAmount(final Scenario scenario, final LocalDate settleDate, final double notional) {
        return getCashAmount(scenario, notional) - getIndexUplift(scenario, notional);
    }

    /**
     * Indicates if this is a principal payment.
     * @return {@code true} if this is a principal payment, {@code false} if it is not.
     */
    @Override
    default boolean isPrincipal() {
        return false;
    }

    /**
     * Indicates if this is a interest payment.
     * @return {@code true} if this is a interest payment, {@code false} if it is not.
     */
    @Override
    default boolean isInterest() {
        return true;
    }

    /**
     * Gets the date on which the interest begins to accrue for this interest payment.
     * @return The start date of the accrual period.
     */
    LocalDate getAccrualStartDate();

    /**
     * Gets the date on which the interest stops accruing for this interest payment.
     * @return The end date of the accrual period.
     */
    LocalDate getAccrualEndDate();

    /**
     * Determines if a settlement date in in the accrual period for the interest payment.
     * @param settleDate The settlement date.
     * @return {@code true} if the date is in the accrual period, {@code false} if it is not.
      */
    default boolean isInPeriod(final LocalDate settleDate) {
        return !settleDate.isBefore(getAccrualStartDate()) && settleDate.isBefore(getAccrualEndDate());
    }
}
