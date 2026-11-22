/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.cashflows;

import java.time.LocalDate;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import com.soliscode.common.core.util.Initializer;
import com.soliscode.quant.calc.CashflowPresentValueCalculations;
import com.soliscode.quant.calc.CashflowYieldCalculations;
import com.soliscode.quant.calc.CashflowZSpreadCalculations;
import com.soliscode.quant.model.Scenario;

/**
 * An object that represents the cashflows payed by an instrument over time. The cashflows will result from
 * both interest and principal payments until the final redemption. It does not include cashflows that result
 * from the exercise of any options. For optional cashflows, see {@link com.soliscode.quant.option}.
 * <p>
 * Modeling the cashflow schedule of an instrument allows analyses to be written that will work on any instrument
 * for which the cashflows are available. For examples of calculations on cashflows see:
 * <ul>
 *  <li> {@link CashflowPresentValueCalculations} </li>
 *  <li> {@link CashflowYieldCalculations} </li>
 *  <li> {@link CashflowZSpreadCalculations} </li>
 * </ul>
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class ListCashflowSchedule extends AbstractList<Cashflow> implements CashflowSchedule {

    /** A static instance of an empty cashflows schedule. Use {@link CashflowSchedule#empty()} instead.*/
    static final CashflowSchedule EMPTY = new ListCashflowSchedule(Collections.emptyList(), 0.0);

    private final List<Cashflow> cashflows;
    private final double originalNotional;

    private final Initializer<Boolean> hasUncertainPayments =
            new Initializer<>(() -> stream().anyMatch(Cashflow::isUncertain));

    private final Initializer<Boolean> hasInterestPayments =
            new Initializer<>(() -> stream().anyMatch(Cashflow::isInterest));

    private final Initializer<Boolean> hasPartialPrincipalPayments =
            new Initializer<>(() -> stream().anyMatch(cf -> cf.isPrincipal() && !cf.isFinalRedemption()));

    /**
     * The field constructor for CashflowSchedule. The cashflows are copied, so a later change to the list given does
     * not change the schedule, and sorted into their natural order ({@link Cashflow#compareTo(Cashflow)}): by payment
     * date, principal payments after the other cashflows on the same date. The sort is stable, so cashflows that
     * compare as equal keep the order they were given in.
     * @param cashflowsArg      The list of cashflows, in any order.
     * @param originalNotionalArg  The original notional amount.
     * @throws NullPointerException if {@code cashflowsArg} is {@code null} or holds a {@code null} cashflow.
     */
    public ListCashflowSchedule(final List<Cashflow> cashflowsArg, final double originalNotionalArg) {
        final List<Cashflow> sorted = new ArrayList<>(List.copyOf(Objects.requireNonNull(cashflowsArg, "cashflows")));
        sorted.sort(Comparator.naturalOrder());
        this.cashflows = Collections.unmodifiableList(sorted);
        this.originalNotional = originalNotionalArg;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public double getOriginalNotional() {
        return originalNotional;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<LocalDate> maxDate() {
        return cashflows.isEmpty() ? Optional.empty() : Optional.of(cashflows.getLast().getDate());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<LocalDate> getCashflowDates() {
        return cashflows.stream().map(Cashflow::getDate).distinct().toList();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean hasInterestPayments() {
        return hasInterestPayments.get();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean hasUncertainPayments() {
        return hasUncertainPayments.get();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean hasPartialPrincipalPayments() {
        return hasPartialPrincipalPayments.get();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final Stream<Cashflow> stream() {
        return cashflows.stream();
    }

    /**
     * {@inheritDoc}
     * The cut-off is the present value's ({@link CashflowPresentValueCalculations}): each cashflow still pending after
     * the settlement date, judged exclusively by its scheduled date, with the notional left after the principal
     * payments that are not. Those payments are applied in the order of their scheduled dates, those scheduled on the
     * same date in the schedule's order, as {@code CashflowCalculations.remainingNotional} applies them: a schedule is
     * in payment-date order, and a business-day adjustment or a tie on the payment date can pay one after one
     * scheduled later.
     */
    @Override
    public final CashflowSchedule remaining(final LocalDate settleDate, final Scenario scenario) {

        final List<Cashflow> pending = new ArrayList<>(cashflows.size());
        final List<Cashflow> made = new ArrayList<>();
        for (final Cashflow cf : cashflows) {
            if (cf.isPending(settleDate, false)) {
                pending.add(cf);
            } else if (cf.isPrincipal()) {
                made.add(cf);
            }
        }
        // The sort is stable, so payments scheduled on the same date keep the schedule's order.
        made.sort(Comparator.comparing(Cashflow::getScheduledDate));
        double notional = originalNotional;
        for (final Cashflow cf : made) {
            notional -= cf.getNotionalAmount(scenario, notional);
        }
        return pending.isEmpty() ? CashflowSchedule.empty() : new ListCashflowSchedule(pending, notional);
    }

    /**
     * Provides the remaining cashflows after the settlement date and until a redemption date, with the cut-off of
     * {@link #remaining(LocalDate, Scenario)}: a cashflow scheduled on the settlement date is the seller's. A cashflow
     * representing a payment of the full remaining principal on the redemption date will be included. This method is
     * helpful for getting the cashflows the will occur until an optional redemption.
     * @param settleDate        The settlement date.
     * @param redemptionDate    The date of the full redemption.
     * @param redemptionPrice   The price paid by the issuer to redeem the bond.
     * @param redemptionAmount  The amount of the original notional redeemed.
     * @return The remaining cashflows until a full redemption.
     */
    public final List<Cashflow> remainingToRedemption(final LocalDate settleDate, final LocalDate redemptionDate,
            final double redemptionPrice, final double redemptionAmount) {

        List<Cashflow> remainingCashflows = Stream.concat(stream()
                .filter(cf -> cf.isPending(settleDate, false) && !cf.getScheduledDate().isAfter(redemptionDate)
                    && !cf.isFinalRedemption()),
                Stream.of(new FullPrincipalPayment(redemptionDate, redemptionPrice, redemptionAmount)))
                .toList();

        return remainingCashflows;
    }

     /**
      * Determines the final redemption for bonds with certain cashflows: the principal payment with the latest
      * scheduled date, the last in the schedule's order among those scheduled on that date. A schedule is in
      * payment-date order, so the last principal payment in the list can be one scheduled earlier (T-0050).
      *
      * @return An {@code Optional} containing the final redemption cashflow if one exists, or {@code Optional.empty()}
      *         if it does not.
      */
     @Override
     public Optional<PrincipalPayment> finalRedemption() {
        PrincipalPayment last = null;
        for (final Cashflow cf : cashflows) {
            if (cf instanceof PrincipalPayment pp
                    && (last == null || !pp.getScheduledDate().isBefore(last.getScheduledDate()))) {
                last = pp;
            }
        }
        return Optional.ofNullable(last);
     }

    /**
     * Returns the number of cashflows in the schedule.
     * @return the number of cashflows in the schedule.
     */
    @Override
    public int size() {
        return cashflows.size();
    }

    /**
     * Cashflow schedules are unmodifiable, so this method is not supported.
     * @return nothing, always throws an exception.
     * @throws UnsupportedOperationException always.
     */
    @Override
    public boolean addAll(final Collection<? extends Cashflow> c) {
        throw new UnsupportedOperationException("Cashflow schedule is unmodifiable");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<InterestPayment> getInterestPayments() {
        return stream().filter(InterestPayment.class::isInstance).map(InterestPayment.class::cast).toList();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<PartialPrincipalPayment> getPartialPrincipalPayments() {
        return stream().filter(PartialPrincipalPayment.class::isInstance).map(PartialPrincipalPayment.class::cast)
                .toList();
    }

    /**
     * Gets the cashflow at the specified position in the schedule.
     * @param index the index of the cashflow to return.
     * @return the cashflow at the specified position.
     * @throws IndexOutOfBoundsException if the index is out of range
     *         ({@code index < 0 || index >= size()})
     */
    @Override
    public Cashflow get(final int index) {
        return cashflows.get(index);
    }
}
