/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.Function;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.pricing.PerpetualTail;
import com.soliscode.quant.pricing.YieldFlows;
import com.soliscode.quant.pricing.YieldView;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;

/// See [Quotations#discountMargin()].
record DiscountMargin() implements Quotation {

    @Override
    public boolean givesYieldBasis() {
        return true;
    }

    @Override
    public Optional<YieldView> view(final BondTerms terms, final LegCashflows cashflows) {
        final List<Floating> segments = floating(terms.leg(), cashflows);
        final Symbol<RatePath> index = segments.getFirst().coupon().rate().index();
        if (segments.stream().anyMatch(segment -> !segment.coupon().rate().index().equals(index))) {
            throw new IllegalArgumentException("coupons: a discount margin is over one index, not over those of "
                    + segments.stream().map(segment -> segment.coupon().rate().index().getKey()).distinct().toList());
        }
        final Function<Cashflow, LocalDate> discountTo = terms.market().getMarketConvention().getDiscountTo()
                .dateFor(cashflows.schedule());
        return Optional.of((settleDate, scenario) ->
                at(settleDate, scenario, index, segments, cashflows, discountTo));
    }

    private static YieldFlows at(final LocalDate settleDate, final Scenario scenario, final Symbol<RatePath> index,
            final List<Floating> segments, final LegCashflows cashflows,
            final Function<Cashflow, LocalDate> discountTo) {
        final FloatingCouponTerms coupon = segments.stream().filter(segment -> segment.end().isAfter(settleDate))
                .findFirst().orElseGet(segments::getLast).coupon();
        final LocalDate observed = coupon.observation().observedFor(settleDate);
        final RatePath path = scenario.requireFactor(index);
        final double reference = path.getAtDate(observed);
        if (!Double.isFinite(reference)) {
            throw new IllegalArgumentException("index: " + index.getKey() + " has no finite rate on " + observed + ": "
                    + reference);
        }
        final RatePath held = new HeldRates(path, coupon.observation().lastObserved(settleDate), reference);
        final List<Cashflow> flows = new ArrayList<>(cashflows.schedule().size());
        final TreeSet<LocalDate> ends = new TreeSet<>();
        LocalDate last = settleDate;
        LocalDate lastPaid = settleDate;
        for (final Cashflow flow : cashflows.schedule()) {
            final LocalDate date = discountTo.apply(flow);
            last = date.isAfter(last) ? date : last;
            lastPaid = flow.getDate().isAfter(lastPaid) ? flow.getDate() : lastPaid;
            // A coupon that has gone ex ends its period too, but one scheduled by settlement is in no period to come.
            if (flow.isInterest() && flow.getScheduledDate().isAfter(settleDate) && date.isAfter(settleDate)) {
                ends.add(date);
            }
            flows.add(flow instanceof InterestPayment payment && payment.getScenarioSymbols().contains(index)
                    ? new HeldCoupon(payment, index, held) : flow);
        }
        addLast(ends, settleDate, last, lastPaid, cashflows);
        return YieldFlows.of(CashflowSchedule.of(flows, cashflows.schedule().getOriginalNotional()),
                        cashflows.accruedInterest(settleDate, scenario.overrideFactor(index, held)))
                .withBasis(PeriodChain.basis(settleDate, List.copyOf(ends), coupon.basis().getDayCount()))
                .withReferenceRate(reference);
    }

    /// Adds the ends after the coupons' own: the last discount date, and the later dates that a walk asks for the time
    /// to and no discount factor of a payment reads.
    private static void addLast(final TreeSet<LocalDate> ends, final LocalDate settleDate, final LocalDate last,
            final LocalDate lastPaid, final LegCashflows cashflows) {
        if (last.isAfter(settleDate)) {
            ends.add(last);
        }
        if (lastPaid.isAfter(last)) {
            // A walk with an option, or for the risk measures, asks for the time to a redemption's payment too. The
            // days after the last discount date are a period of their own.
            ends.add(lastPaid);
        }
        // A perpetual's walk asks for the time to the end of its last cycle, which is a scheduled date: where the last
        // payment is moved back from it, the days between are a period of their own too.
        final LocalDate latest = lastPaid.isAfter(last) ? lastPaid : last;
        cashflows.tail().map(PerpetualTail::last).filter(end -> end.isAfter(latest)).ifPresent(ends::add);
    }

    /// The segments of a leg that float, each with the date its interest ends on: moved by a holiday where the interest
    /// follows the adjusted dates.
    private static List<Floating> floating(final Leg leg, final LegCashflows cashflows) {
        final List<Floating> segments = new ArrayList<>();
        for (int i = 0; i < leg.coupons().size(); i++) {
            if (leg.coupons().get(i).coupon() instanceof FloatingCouponTerms coupon) {
                segments.add(new Floating(coupon, i + 1 < leg.coupons().size()
                        ? accruedTo(leg.coupons().get(i + 1).startDate(), cashflows) : cashflows.redemptionDate()));
            }
        }
        if (segments.isEmpty()) {
            throw new IllegalArgumentException("coupons: a discount margin needs a coupon that follows an index, a "
                    + "FloatingCouponTerms");
        }
        return List.copyOf(segments);
    }

    /// The date that the last coupon before a segment's start accrues to.
    private static LocalDate accruedTo(final LocalDate nextStart, final LegCashflows cashflows) {
        return cashflows.couponPeriods().stream()
                .filter(period -> period.scheduled().getEndDate().equals(nextStart))
                .map(period -> period.accrual().getEndDate()).findFirst().orElse(nextStart);
    }

    /// A segment that floats.
    ///
    /// @param coupon its coupon.
    /// @param end    the date it ends.
    private record Floating(FloatingCouponTerms coupon, LocalDate end) {
    }

    /// The index's path to a date, and its rate on that date from then on.
    ///
    /// @param path      the path.
    /// @param lastRead  the last date whose own rate is read.
    /// @param reference its rate.
    private record HeldRates(RatePath path, LocalDate lastRead, double reference) implements RatePath {

        @Override
        public Double getAtDate(final LocalDate date) {
            return date.isAfter(lastRead) ? Double.valueOf(reference) : path.getAtDate(date);
        }

        @Override
        public boolean isConstant() {
            return false;
        }

        @Override
        public FixedRate getRateAtDate(final LocalDate date) {
            return date.isAfter(lastRead) ? new FixedRate(reference, getBasis()) : path.getRateAtDate(date);
        }

        /// A time is not a date the path was held from, so only the path can answer it.
        @Override
        public FixedRate getRateAtYears(final double years) {
            return path.getRateAtYears(years);
        }

        @Override
        public InterestRateBasis getBasis() {
            return path.getBasis();
        }
    }

    /// A coupon that reads the held index, whatever the scenario has.
    ///
    /// @param coupon the coupon.
    /// @param index  the index's symbol.
    /// @param held   its held path.
    private record HeldCoupon(InterestPayment coupon, Symbol<RatePath> index, RatePath held)
            implements InterestPayment {

        @Override
        public LocalDate getDate() {
            return coupon.getDate();
        }

        @Override
        public LocalDate getScheduledDate() {
            return coupon.getScheduledDate();
        }

        @Override
        public double getCashAmount(final Scenario scenario, final double notional) {
            return coupon.getCashAmount(scenario.overrideFactor(index, held), notional);
        }

        @Override
        public double accruedInterest(final Scenario scenario, final LocalDate settleDate, final double notional) {
            return coupon.accruedInterest(scenario.overrideFactor(index, held), settleDate, notional);
        }

        @Override
        public boolean hasExCouponDate() {
            return coupon.hasExCouponDate();
        }

        @Override
        public LocalDate getExCouponDate() {
            return coupon.getExCouponDate();
        }

        @Override
        public LocalDate getAccrualStartDate() {
            return coupon.getAccrualStartDate();
        }

        @Override
        public LocalDate getAccrualEndDate() {
            return coupon.getAccrualEndDate();
        }

        @Override
        public boolean isCertain() {
            return coupon.isCertain();
        }

        @Override
        public boolean isLimited() {
            return coupon.isLimited();
        }

        @Override
        public Collection<Symbol<?>> getScenarioSymbols() {
            return coupon.getScenarioSymbols();
        }
    }
}
