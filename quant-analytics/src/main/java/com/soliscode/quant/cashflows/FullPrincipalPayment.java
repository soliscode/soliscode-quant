/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.cashflows;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.Objects;

import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;

/**
 * Represent a full repayment of all outstanding principal for the instrument. The entire remaining principal
 * amount will be converted to a cash payment on the date of the cashflow.
 * <p>
 * The payment has a scheduled date beside its payment date (F-006 design section 3.4): the date it is due before a
 * business-day adjustment moves its payment. A market that discounts to the scheduled date (*Standard Securities
 * Calculation Methods*, MSRB Rule G-33, 31 CFR Part 356 Appendix B) uses it; without one it is the payment date.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class FullPrincipalPayment implements PrincipalPayment {

    private final LocalDate date;
    private final LocalDate scheduledDate;
    private final double priceMultiplier;

    /**
     * Fields constructor for the cashflow.
     *
     * @param dateArg the date of the cashflow.
     */
    public FullPrincipalPayment(final LocalDate dateArg) {
        this(dateArg, dateArg);
    }

    /**
     * Fields constructor for a payment whose payment date differs from its scheduled date.
     *
     * @param dateArg          the date the payment is made, adjusted to a business day.
     * @param scheduledDateArg the date the payment is scheduled for.
     * @throws NullPointerException if either date is {@code null}.
     */
    public FullPrincipalPayment(final LocalDate dateArg, final LocalDate scheduledDateArg) {
        this.date = Objects.requireNonNull(dateArg, "date");
        this.scheduledDate = Objects.requireNonNull(scheduledDateArg, "scheduledDate");
        this.priceMultiplier = 1.0;
    }

    /**
     * Constructor that computes the payment price for the principal payment. This constructor is used when
     * the price paid to redeem the principal is not equal to the outstanding notional amount.
     *
     * @param dateArg the date of the cashflow.
     * @param price the price for the principal payment.
     * @param originalNotional the original notional for the instrument.
     */
    public FullPrincipalPayment(final LocalDate dateArg, final double price, final double originalNotional) {
        this(dateArg, dateArg, price, originalNotional);
    }

    /**
     * Constructor that computes the payment price for a payment whose payment date differs from its scheduled date.
     *
     * @param dateArg          the date the payment is made, adjusted to a business day.
     * @param scheduledDateArg the date the payment is scheduled for.
     * @param price            the price for the principal payment.
     * @param originalNotional the original notional for the instrument.
     * @throws NullPointerException if either date is {@code null}.
     */
    public FullPrincipalPayment(final LocalDate dateArg, final LocalDate scheduledDateArg, final double price,
            final double originalNotional) {
        this.date = Objects.requireNonNull(dateArg, "date");
        this.scheduledDate = Objects.requireNonNull(scheduledDateArg, "scheduledDate");
        this.priceMultiplier = price / originalNotional;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public LocalDate getDate() {
        return date;
    }

    /**
     * {@inheritDoc}
     * It is the date given as scheduled, or the payment date if none was.
     */
    @Override
    public LocalDate getScheduledDate() {
        return scheduledDate;
    }

    /**
     * Gets the total amount of cash payed by the cashflow.
     *
     * @param scenario the market scenario. This parameter is ignored.
     * @param  notional the total remaining notional at the time of the cashflow.
     */
    @Override
    public double getCashAmount(final Scenario scenario, final double notional) {
        return notional * priceMultiplier;
    }

    /**
     * Gets the total notional amount redeemed by the cashflow. For this cashflow it will
     * be the entire remaining notional amount.
     *
     * @param scenario the market scenario. This parameter is ignored.
     * @param  notional the total remaining notional at the time of the cashflow.
     * @return the notional amount redeemed.
     */
    @Override
    public double getNotionalAmount(final Scenario scenario, final double notional) {
        return notional;
    }

    /**
     * {@inheritDoc}
     * Full Principal payments are certain (i.e. not dependent on market conditions).
     */
    @Override
    public boolean isCertain() {
        return true;
    }

    /**
     * {@inheritDoc}
     * Since this cashflow redeems all the remaining principal, this will be the final
     * redemption.
     */
    @Override
    public boolean isFinalRedemption() {
        return true;
    }

    /**
     * {@inheritDoc}
     * Full principal payments do not depend on the market scenario, so this will return an empty collection.
     * @return an empty collection.
     */
    @Override
    public Collection<Symbol<?>> getScenarioSymbols() {
        return Collections.emptyList();
    }
}
