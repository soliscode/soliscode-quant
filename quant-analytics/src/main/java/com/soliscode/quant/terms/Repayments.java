/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.cashflows.PrincipalPayment;

/// What the library's patterns of repayment share.
final class Repayments {

    private static final double PAR = 100.0;

    private Repayments() {
    }

    /// Returns a copy of a list of repayments, refused where it is empty or out of order.
    static List<Repayment> copy(final String name, final List<Repayment> repayments) {
        final List<Repayment> copy = List.copyOf(Objects.requireNonNull(repayments, name));
        if (copy.isEmpty()) {
            throw new IllegalArgumentException(name + " must hold at least one repayment");
        }
        for (int i = 1; i < copy.size(); i++) {
            if (!copy.get(i - 1).date().isBefore(copy.get(i).date())) {
                throw new IllegalArgumentException(name + " must be in order of date, one for each: "
                        + copy.get(i - 1).date() + " then " + copy.get(i).date());
            }
        }
        return copy;
    }

    /// What a list leaves of the size of the notional: 0 where that is within the generator's tolerance.
    static double left(final List<Repayment> repayments, final PrincipalPeriods periods) {
        final double notional = Math.abs(periods.notional());
        final double left = notional - repayments.stream().mapToDouble(Repayment::amount).sum();
        return Math.abs(left) <= CashflowGenerator.NOTIONAL_TOLERANCE * notional ? 0.0 : left;
    }

    static IllegalArgumentException notTheNotional(final List<Repayment> repayments, final PrincipalPeriods periods) {
        return new IllegalArgumentException("principal: the repayments add up to "
                + repayments.stream().mapToDouble(Repayment::amount).sum() + ", and the notional is "
                + Math.abs(periods.notional()));
    }

    /// The payments of a list, each a part of the notional.
    static List<PrincipalPayment> partial(final List<Repayment> repayments, final PrincipalPeriods periods) {
        final double sign = Math.signum(periods.notional());
        final List<PrincipalPayment> payments = new ArrayList<>(repayments.size() + 1);
        for (final Repayment repayment : repayments) {
            payments.add(partial(repayment.date(), sign * repayment.amount(), repayment.price(), periods));
        }
        return payments;
    }

    /// The payments of a list that repays the notional: the last is of whatever is left, so that no rounding is.
    static List<PrincipalPayment> whole(final List<Repayment> repayments, final PrincipalPeriods periods) {
        final Repayment last = repayments.getLast();
        final List<PrincipalPayment> payments = partial(repayments.subList(0, repayments.size() - 1), periods);
        payments.add(full(last.date(), last.price(), periods));
        return payments;
    }

    /// A payment of a part of the notional at par, with the notional's sign.
    static PrincipalPayment partial(final LocalDate date, final double amount, final PrincipalPeriods periods) {
        return partial(date, amount, PAR, periods);
    }

    /// A payment of all that is left, at par.
    static PrincipalPayment full(final LocalDate date, final PrincipalPeriods periods) {
        return full(date, PAR, periods);
    }

    private static PrincipalPayment partial(final LocalDate date, final double amount, final double price,
            final PrincipalPeriods periods) {
        return new PartialPrincipalPayment(periods.paymentDate(date), periods.scheduledDate(date),
                amount * price / PAR, amount);
    }

    private static PrincipalPayment full(final LocalDate date, final double price, final PrincipalPeriods periods) {
        return new FullPrincipalPayment(periods.paymentDate(date), periods.scheduledDate(date), price, PAR);
    }
}
