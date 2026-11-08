package com.soliscode.quant.cashflows;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;

import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.market.Symbol;
import com.soliscode.quant.model.Scenario;

/**
 * A partial principal payment.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class PartialPrincipalPayment implements PrincipalPayment {

    private final LocalDate date;
    private final double cashAmount;
    private final double notionalAmount;

    /**
     * Fields constructor for {@code PartialPrincipalPayment} objects.
     *
     * @param dateArg        The date of the payment.
     * @param cashAmountArg  The amount of cash that will be paid.
     * @param notionalAmountArg The notional amount of the instrument that will be paid off.
     * @throws NullPointerException if the {@code date} argument is null.
     */
    public PartialPrincipalPayment(final LocalDate dateArg, final double cashAmountArg,
        final double notionalAmountArg) {
        Preconditions.notNull(dateArg);
        this.date = dateArg;
        this.cashAmount = cashAmountArg;
        this.notionalAmount = notionalAmountArg;
    }

    /**
     * Constructs a {@code PartialPrincipalPayment} object where the cash amount and the amount of notional
     * redeemed is the same.
     *
     * @param dateArg  The date of the payment.
     * @param amount   The amount of notional that will be paid back to the holder.
     * @throws NullPointerException if the {@code date} argument is null.
     */
    public PartialPrincipalPayment(final LocalDate dateArg, final double amount) {
        this(dateArg, amount, amount);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final LocalDate getDate() {
        return date;
    }

    /**
     * Gets the total amount of cash payed by the cashflow.
     *
     * @param scenario the market scenario. This parameter is ignored.
     * @param  notional the total remaining notional at the time of the cashflow.
     */
    @Override
    public final double getCashAmount(final Scenario scenario, final double notional) {
        return cashAmount;
    }

    /**
     * Gets the notional amount redeemed by the cashflow.
     *
     * @param scenario the market scenario. This parameter is ignored.
     * @param  notional the total remaining notional at the time of the cashflow.
     * @return the notional amount redeemed.
     */
    @Override
    public final double getNotionalAmount(final Scenario scenario, final double notional) {
        return notionalAmount;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final boolean isFinalRedemption() {
        return false;
    }

    /**
     * {@inheritDoc}
     * Partial Principal payments are certain (i.e. not dependent on market conditions).
     */
    @Override
    public boolean isCertain() {
        return true;
    }

    /**
     * {@inheritDoc}
     * Partial principal payments do not depend on the market scenario, so this will return an empty collection.
     * @return an empty collection.
     */
    @Override
    public Collection<Symbol<?>> getScenarioSymbols() {
        return Collections.emptyList();
    }
}
