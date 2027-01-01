/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.cashflows;

import java.time.LocalDate;
import java.util.Collection;

import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;

/**
 * This is the base interface for all cashflow classes.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface Cashflow extends Comparable<Cashflow> {

    /**
     * Returns the date that the cashflow occurs.
     *
     * @return The date the cashflow occurs.
     */
    LocalDate getDate();

    /**
     * Returns the date the cashflow is scheduled for, before any business-day adjustment moves its payment. Whether a
     * cashflow is still owed at a settlement date, and whether it falls by a redemption date, is judged by this date,
     * so a payment moved past the end of its period still belongs to that period. It is the payment date,
     * {@link #getDate()}, unless a subtype says otherwise: an interest payment's is the end of its accrual period.
     *
     * @return The date the cashflow is scheduled for.
     */
    default LocalDate getScheduledDate() {
        return getDate();
    }

    /**
     * Gets the amount of the cashflow for a market scenario. There are more specific versions of this method that do
     * not require a scenario in the {@link FixedInterestPayment}, {@link FloatingInterestPayment} and
     * {@link PartialPrincipalPayment} interfaces.
     *
     * @param scenario The market scenario to use.
     * @param notional The remaining notional at the end of the payment period.
     * @return The amount of the cashflow.
     * @see Scenario
     */
    double getCashAmount(Scenario scenario, double notional);

    /**
     * Returns the amount of notional reduced by a principal payment. For interest payments, this amount will be zero.
     * For principal payments that are the result of the exercise of an option, the cash amount and the notional amount
     * can differ based upon the option price.
     * @param scenario The market scenario to use.
     * @param notional The remaining notional at the end of the payment period.
     * @return the amount of notional reduced by the cashflow.
     */
    double getNotionalAmount(Scenario scenario, double notional);

    /**
     * Determines if the cashflow is still pending at the provided date. If a cashflow has already occurred, it is no
     * longer pending. Cashflows that occur on the date provided are still considered pending (the inclusive form).
     *
     * @param date The date to check the status of the cashflow on.
     * @return {@code true} if the cashflow is still pending, {@code false} if it is not.
     */
    default boolean isPending(final LocalDate date) {
        return isPending(date, true);
    }

    /**
     * Determines if the cashflow is still pending at the provided date. If a cashflow has already occurred, it is no
     * longer pending.
     *
     * @param date      The date to check the status of the cashflow on.
     * @param inclusive A flag that indicated if cashflows on the date are still considered pending. If it is set to
     *                  {@code true} they are considered pending, if it is set to {@code false} they are not.
     * @return {@code true} if the cashflow is still pending, {@code false} if it is not.
     */
    default boolean isPending(final LocalDate date, final boolean inclusive) {
        return !hasOccurred(date, !inclusive);
    }

    /**
     * Determines if the cashflow has already occurred at the provided date. If a cashflow has already occurred, it is
     * no longer pending. Cashflows that occur on the date provided are not considered to have occurred.
     *
     * @param date The date to check the status of the cashflow on.
     * @return {@code true} if the cashflow has occurred, {@code false} if it has not.
     */
    default boolean hasOccurred(final LocalDate date) {
        return hasOccurred(date, false);
    }

    /**
     * Determines if the cashflow has already occurred at the provided date. If a cashflow has already occurred, it is
     * no longer pending. It is judged by the scheduled date, {@link #getScheduledDate()}, not the payment date: a
     * principal payment scheduled for a Saturday and paid on the Friday before is still owed to the buyer of a trade
     * settled on the Friday (F-006 design section 2).
     *
     * @param date      The date to check the status of the cashflow on.
     * @param inclusive A flag that indicated if cashflows on the date have occurred. If it is set to {@code true} they
     *                  have occurred, if it is set to {@code false} they have not.
     * @return {@code true} if the cashflow has occurred, {@code false} if it has not.
     */
    default boolean hasOccurred(final LocalDate date, final boolean inclusive) {
        final LocalDate scheduled = getScheduledDate();
        if (date.isBefore(scheduled)) {
            return false;
        } else if (date.isAfter(scheduled)) {
            return true;
        } else {
            return inclusive;
        }
    }

    /**
     * Determines if the cashflow is a principal payment. Principal payments will affect the outstanding notional amount
     * of the instrument.
     *
     * @return {@code true} if the cashflow is a principal payment {@code false} if it is not.
     */
    boolean isPrincipal();

    /**
     * Determines if the cashflow is an interest payment.
     *
     * @return {@code true} if the cashflow is an interest payment {@code false} if it is not.
     */
    boolean isInterest();

    /**
     * Determines if the cashflow is the final principal redemption for the instrument, after which the instrument is no
     * longer outstanding. For bonds, the principal payment at the maturity date will be the final redemption, but for
     * bonds with embedded options, option exercise may result in an earlier final redemption.
     *
     * @return {@code true} if this cashflow is the final redemption {@code false} if it is not.
     */
    default boolean isFinalRedemption() {
        return false;
    }

    /**
     * Determines if a cashflow payment is not dependent on market conditions, excluding a default by the
     * obligor. If the cashflow is certain, no {@link Scenario} will be required to analyze it's value.
     *
     * @return {@code true} if the cashflow is not dependent on market conditions, {@code false} if it is.
     */
    boolean isCertain();

    /**
     * Determines if a cashflow payment is dependent on market conditions, excluding a default by the
     * obligor. If the cashflow is uncertain, a {@link Scenario} will be required to analyze it's value.
     *
     * @return {@code true} if the cashflow is dependent on market conditions, {@code false} if it is not.
     */
    default boolean isUncertain() {
        return !isCertain();
    }

    /**
     * Compares this cashflow to another cashflow. This method implements temporal sorting of the cashflows, so it
     * considers the date of the cashflow. If multiple cashflows occur on the same date, it will sort principal
     * payments after every other cashflow, interest payments among them, so any algorithms that are keeping track of
     * the remaining notional will not modify the notional amount before the interest payments are calculated
     * (interest accrual is based upon the notional at the start of the coupon period, not the end).
     * <p>
     * This ordering is inconsistent with {@code equals}: two different cashflows of the same kind on the same date
     * compare as equal. A stable sort ({@link java.util.List#sort List.sort}) keeps such cashflows in the order it was
     * given them; a sorted set or map treats them as duplicates.
     */
    @Override
    default int compareTo(final Cashflow other) {
        int value = getDate().compareTo(other.getDate());
        return value != 0 ? value : Boolean.compare(this.isPrincipal(), other.isPrincipal());
    }

    /**
     * Determines if the terms of the cashflow limit its amount: a cap or a floor on its rate, or a floor on what it
     * repays. An analysis then notes that a value took the limit at the amount projected, and not the option in it. A
     * cash flow that wraps another, for a yield view say, should pass its answer on.
     *
     * @return {@code true} if the amount has a limit, whether or not it is reached, {@code false} if it has none,
     * which is what this default does.
     */
    default boolean isLimited() {
        return false;
    }

    /**
     * Returns the part of the amount that an index adds to principal: to a repayment, or to the whole notional where
     * the terms pay its rise with a coupon. It is negative where the index has fallen and the principal with it. What
     * an index adds to interest is not in it.
     *
     * @param scenario The market scenario to use.
     * @param notional The remaining notional at the end of the payment period.
     * @return the part of {@link #getCashAmount(Scenario, double)}, 0 for a cash flow that follows no index, which is
     * what this default returns.
     */
    default double getIndexUplift(final Scenario scenario, final double notional) {
        return 0.0;
    }

    /**
     * Determines if the amount without its index uplift ({@link #getIndexUplift}) is not dependent on market
     * conditions. The uplift itself may be, as where a fixed repayment follows an index.
     *
     * @return {@code true} if the rest of the amount is certain, which by default it is where the cash flow is.
     */
    default boolean isCertainBeforeUplift() {
        return isCertain();
    }

    /**
     * Gets the scenario keys that the cashflow requires to be present in a {@link Scenario} object.
     * @return the scenario keys for the cashflow.
     */
    Collection<Symbol<?>> getScenarioSymbols();
}
