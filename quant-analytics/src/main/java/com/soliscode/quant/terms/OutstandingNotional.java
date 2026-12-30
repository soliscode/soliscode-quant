/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.pricing.YieldFlows;
import com.soliscode.quant.pricing.YieldView;

/// The quotations of a price for the notional outstanding (F-002 design section 5). With O the notional left after the
/// repayments scheduled by settlement and N the original one, the cash flows are divided by u = O/N, on a schedule
/// whose original notional is N.
final class OutstandingNotional {

    private static final double PAR = 100.0;

    private OutstandingNotional() {
    }

    /// See [Quotations#OUTSTANDING].
    record Scheduled() implements Quotation {

        @Override
        public Optional<YieldView> view(final BondTerms terms, final LegCashflows cashflows) {
            Objects.requireNonNull(terms, "terms");
            Objects.requireNonNull(cashflows, "cashflows");
            return Optional.of((settleDate, scenario) -> {
                final double share = share(cashflows.schedule(), settleDate, scenario);
                final List<Cashflow> flows = new ArrayList<>();
                for (final Cashflow cashflow : after(cashflows.schedule(), settleDate)) {
                    flows.add(cashflow instanceof PrincipalPayment payment && share != 1.0
                            ? new Divided(payment, share) : cashflow);
                }
                return flows(flows, share, cashflows, settleDate, scenario);
            });
        }
    }

    /// See [Quotations#toStatedMaturity()].
    record StatedMaturity() implements Quotation {

        @Override
        public Optional<YieldView> view(final BondTerms terms, final LegCashflows cashflows) {
            Objects.requireNonNull(terms, "terms");
            Objects.requireNonNull(cashflows, "cashflows");
            if (!(terms.leg().maturity() instanceof Maturity.Dated maturity)) {
                throw new IllegalArgumentException("maturity: a yield to stated maturity needs one");
            }
            final ScheduleTerms last = terms.leg().coupons().getLast().schedule();
            final PrincipalPayment redemption = new FullPrincipalPayment(
                    last.redemptionAdjustment().adjust(maturity.date(), last.calendar()), cashflows.redemptionDate(),
                    lastPrice(cashflows.schedule()), PAR);
            return Optional.of((settleDate, scenario) -> {
                final double share = share(cashflows.schedule(), settleDate, scenario);
                final List<Cashflow> flows = new ArrayList<>(after(cashflows.schedule(), settleDate).stream()
                        .filter(cashflow -> !cashflow.isPrincipal()).toList());
                flows.add(redemption);
                return flows(flows, share, cashflows, settleDate, scenario);
            });
        }

        /// The price of the last repayment, per 100 of what it redeems.
        private static double lastPrice(final CashflowSchedule schedule) {
            double left = schedule.getOriginalNotional();
            final double nothing = CashflowGenerator.NOTIONAL_TOLERANCE * Math.abs(left);
            double price = Double.NaN;
            for (final Cashflow payment : schedule.stream().filter(Cashflow::isPrincipal)
                    .sorted(Comparator.comparing(Cashflow::getScheduledDate)).toList()) {
                final double redeemed = payment.getNotionalAmount(Scenario.empty(), left);
                if (Math.abs(redeemed) > nothing) {
                    price = PAR * payment.getCashAmount(Scenario.empty(), left) / redeemed;
                }
                left -= redeemed;
            }
            if (Double.isNaN(price)) {
                throw new IllegalArgumentException("principal: a yield to stated maturity is of a bond that repays its "
                        + "notional");
            }
            return price;
        }
    }

    /// The share of the original notional that is outstanding: after the repayments scheduled by settlement, which are
    /// the seller's.
    private static double share(final CashflowSchedule schedule, final LocalDate settleDate, final Scenario scenario) {
        final double share = schedule.remaining(settleDate, scenario).getOriginalNotional()
                / schedule.getOriginalNotional();
        if (!(share > CashflowGenerator.NOTIONAL_TOLERANCE)) {
            throw new IllegalArgumentException("settleDate: nothing of the notional is outstanding on " + settleDate
                    + ", so there is nothing to quote a price for");
        }
        return share;
    }

    /// The cash flows scheduled after settlement. A coupon that has gone ex is among them: the walk drops it, but reads
    /// from its period whether settlement is in the final one.
    private static List<Cashflow> after(final CashflowSchedule schedule, final LocalDate settleDate) {
        return schedule.stream().filter(cashflow -> cashflow.getScheduledDate().isAfter(settleDate)).toList();
    }

    private static YieldFlows flows(final List<Cashflow> flows, final double share, final LegCashflows cashflows,
            final LocalDate settleDate, final Scenario scenario) {
        return YieldFlows.of(CashflowSchedule.of(flows, cashflows.schedule().getOriginalNotional()),
                        cashflows.accruedInterest(settleDate, scenario) / share)
                .withUnit(share).withNotionalScale(share);
    }

    /// A repayment divided by the share outstanding, on a notional that is.
    ///
    /// @param payment the bond's repayment.
    /// @param share   the share.
    private record Divided(PrincipalPayment payment, double share) implements PrincipalPayment {

        @Override
        public LocalDate getDate() {
            return payment.getDate();
        }

        @Override
        public LocalDate getScheduledDate() {
            return payment.getScheduledDate();
        }

        @Override
        public double getCashAmount(final Scenario scenario, final double notional) {
            return payment.getCashAmount(scenario, notional * share) / share;
        }

        @Override
        public double getNotionalAmount(final Scenario scenario, final double notional) {
            return payment.getNotionalAmount(scenario, notional * share) / share;
        }

        @Override
        public boolean isFinalRedemption() {
            return payment.isFinalRedemption();
        }

        @Override
        public boolean isCertain() {
            return payment.isCertain();
        }

        @Override
        public Collection<Symbol<?>> getScenarioSymbols() {
            return payment.getScenarioSymbols();
        }
    }
}
