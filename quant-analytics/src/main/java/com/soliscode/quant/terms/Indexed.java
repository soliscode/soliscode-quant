/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;

/// The cash flows of an index-linked leg: each real one times the index ratio of its date (F-002 design section 2.4).
final class Indexed {

    private Indexed() {
    }

    /// Makes a leg's cash flows follow an index.
    static LegCashflows of(final LegCashflows real, final IndexationTerms terms) {
        final IndexRatio ratio = IndexRatio.of(terms, real.schedule());
        final List<Cashflow> flows = new ArrayList<>(real.schedule().size());
        for (final Cashflow cashflow : real.schedule()) {
            if (cashflow instanceof InterestPayment payment) {
                flows.add(new Interest(payment, ratio));
            } else if (terms.uplift() == UpliftPayment.WITH_COUPONS) {
                // The coupons have paid the rise, so what is repaid is nominal.
                flows.add(cashflow);
            } else {
                flows.add(new Principal((PrincipalPayment) cashflow, ratio));
            }
        }
        return new LegCashflows(CashflowSchedule.of(flows, real.schedule().getOriginalNotional()),
                real.couponPeriods(), real.regularDates(), real.redemptionDate(), real.tail(),
                Optional.of(new IndexedLeg(real.schedule(), terms)));
    }

    private static Collection<Symbol<?>> with(final Collection<Symbol<?>> symbols, final Symbol<?> index) {
        return Stream.concat(symbols.stream(), Stream.<Symbol<?>>of(index))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /// A coupon times its ratio. With the uplift it pays the coupon times the ratio and the notional times the ratio's
    /// rise, neither below what it is without the index.
    ///
    /// @param payment the real coupon.
    /// @param ratio   the leg's ratios.
    private record Interest(InterestPayment payment, IndexRatio ratio) implements WrappedInterest {

        @Override
        public double getCashAmount(final Scenario scenario, final double notional) {
            final double real = payment.getCashAmount(scenario, notional);
            final double own = ownRatio(scenario);
            return isRatchet() ? real * Math.max(own, 1.0) + uplift(own, notional) : real * own;
        }

        @Override
        public double getIndexUplift(final Scenario scenario, final double notional) {
            return isRatchet() ? uplift(ownRatio(scenario), notional) : 0.0;
        }

        private static double uplift(final double own, final double notional) {
            return notional * Math.max(own - 1.0, 0.0);
        }

        /// Nothing accrued needs no index, as on the day a coupon starts.
        @Override
        public double accruedInterest(final Scenario scenario, final LocalDate settleDate, final double notional) {
            final double real = payment.accruedInterest(scenario, settleDate, notional);
            return real == 0.0 ? real : real * ratio.ofAccrued(settleDate, ownDate(), scenario);
        }

        /// The whole accrued interest is at one ratio, the coupon taken off included.
        @Override
        public double getExCouponAmount(final Scenario scenario, final LocalDate settleDate, final double notional) {
            return payment.getExCouponAmount(scenario, settleDate, notional)
                    * ratio.ofAccrued(settleDate, ownDate(), scenario);
        }

        @Override
        public boolean isCertain() {
            return false;
        }

        /// The interest itself follows the index, unlike a repayment.
        @Override
        public boolean isCertainBeforeUplift() {
            return false;
        }

        @Override
        public boolean isLimited() {
            return isRatchet() || payment.isLimited();
        }

        @Override
        public Collection<Symbol<?>> getScenarioSymbols() {
            return with(payment.getScenarioSymbols(), ratio.terms().index());
        }

        private boolean isRatchet() {
            return IndexRatio.isRatchet(ratio.terms());
        }

        private double ownRatio(final Scenario scenario) {
            return ratio.ofCashflow(payment, scenario);
        }

        private LocalDate ownDate() {
            return IndexRatio.dateOf(ratio.terms(), payment);
        }
    }

    /// A repayment times its ratio, or no less than itself under a floor. What it redeems is counted in the real
    /// notional.
    ///
    /// @param payment the real repayment.
    /// @param ratio   the leg's ratios.
    private record Principal(PrincipalPayment payment, IndexRatio ratio) implements WrappedPrincipal {

        @Override
        public double getCashAmount(final Scenario scenario, final double notional) {
            return payment.getCashAmount(scenario, notional) * ownRatio(scenario);
        }

        @Override
        public double getIndexUplift(final Scenario scenario, final double notional) {
            return getCashAmount(scenario, notional) - payment.getCashAmount(scenario, notional);
        }

        @Override
        public boolean isCertain() {
            return false;
        }

        @Override
        public boolean isCertainBeforeUplift() {
            return payment.isCertain();
        }

        @Override
        public boolean isLimited() {
            return isFloored() || payment.isLimited();
        }

        @Override
        public Collection<Symbol<?>> getScenarioSymbols() {
            return with(payment.getScenarioSymbols(), ratio.terms().index());
        }

        private boolean isFloored() {
            return ratio.terms().floor() != DeflationFloor.NONE;
        }

        private double ownRatio(final Scenario scenario) {
            final double own = ratio.ofCashflow(payment, scenario);
            return isFloored() ? Math.max(own, 1.0) : own;
        }
    }
}
