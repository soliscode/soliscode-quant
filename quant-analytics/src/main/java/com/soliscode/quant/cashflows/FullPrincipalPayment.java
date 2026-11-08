package com.soliscode.quant.cashflows;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;

import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.market.Symbol;
import com.soliscode.quant.model.Scenario;

/**
 * Represent a full repayment of all outstanding principal for the instrument. The entire remaining principal
 * amount will be converted to a cash payment on the date of the cashflow.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class FullPrincipalPayment implements PrincipalPayment {

    private final LocalDate date;
    private final double priceMultiplier;

    /**
     * Fields constructor for the cashflow.
     *
     * @param dateArg the date of the cashflow.
     */
    public FullPrincipalPayment(final LocalDate dateArg) {
        Preconditions.notNull(dateArg);
        this.date = dateArg;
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
        Preconditions.notNull(dateArg);
        this.date = dateArg;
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
