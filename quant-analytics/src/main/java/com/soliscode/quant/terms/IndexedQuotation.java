/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import java.util.function.UnaryOperator;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.model.IndexPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.pricing.YieldFlows;
import com.soliscode.quant.pricing.YieldView;
import com.soliscode.quant.rate.InterestRateBasis;

/// The quotations of index-linked bonds (F-002 design section 5). In each the accrued interest is the bond's own in
/// money over the unit, so that a price and its accrued interest are worth what the buyer pays.
final class IndexedQuotation {

    private IndexedQuotation() {
    }

    /// See [Quotations#real(NominalSwitch)].
    ///
    /// @param nominalSwitch when the yield becomes a nominal one.
    record Real(NominalSwitch nominalSwitch) implements Quotation {

        Real {
            Objects.requireNonNull(nominalSwitch, "nominalSwitch");
        }

        @Override
        public Optional<YieldView> view(final BondTerms terms, final LegCashflows cashflows) {
            final IndexedLeg leg = indexed(terms, cashflows);
            return Optional.of((settleDate, scenario) -> {
                final double unit = leg.settlementRatio(settleDate, scenario);
                final double accrued = cashflows.accruedInterest(settleDate, scenario) / unit;
                if (isNominal(nominalSwitch, terms.options(), cashflows.schedule(), leg, settleDate, scenario)) {
                    return YieldFlows.of(scaled(cashflows.schedule(), 1.0 / unit), accrued).withUnit(unit)
                            .withExerciseScale((date, at) -> leg.exerciseScale(date, at) / unit);
                }
                return YieldFlows.of(leg.realCashflows(), accrued).withUnit(unit);
            });
        }
    }

    /// See [Quotations#realYield()].
    record RealYield() implements Quotation {

        @Override
        public Optional<YieldView> view(final BondTerms terms, final LegCashflows cashflows) {
            final IndexedLeg leg = indexed(terms, cashflows);
            return Optional.of((settleDate, scenario) -> {
                final double ratio = leg.settlementRatio(settleDate, scenario);
                return YieldFlows.of(scaled(leg.realCashflows(), ratio),
                        cashflows.accruedInterest(settleDate, scenario)).withExerciseScale(ratio);
            });
        }
    }

    /// See [Quotations#assumedInflation(double, NominalSwitch)].
    ///
    /// @param annual        the inflation assumed, a year.
    /// @param nominalSwitch when the yield becomes a nominal one.
    record AssumedInflation(double annual, NominalSwitch nominalSwitch) implements Quotation {

        AssumedInflation {
            if (!(annual > -1.0) || Double.isInfinite(annual)) {
                throw new IllegalArgumentException("annual must be finite and above -1: " + annual);
            }
            Objects.requireNonNull(nominalSwitch, "nominalSwitch");
        }

        @Override
        public Optional<YieldView> view(final BondTerms terms, final LegCashflows cashflows) {
            final IndexedLeg leg = indexed(terms, cashflows);
            if (leg.indexation().uplift() == UpliftPayment.WITH_COUPONS) {
                throw new IllegalArgumentException("uplift: assumed inflation is of a bond that repays its uplift "
                        + "with its principal, not with its coupons");
            }
            final InterestRateBasis basis = terms.yieldBasis().orElseThrow(() -> new IllegalArgumentException(
                    "yieldBasis: assumed inflation is measured in the time of the bond's yield, and it has none"));
            final Function<Cashflow, LocalDate> discountTo = terms.market().getMarketConvention().getDiscountTo()
                    .dateFor(cashflows.schedule());
            return Optional.of((settleDate, scenario) -> {
                final Symbol<IndexPath> index = leg.indexation().index();
                // Each refuses a reference to a day's value, before a value that is missing is reported.
                final double accrued = cashflows.accruedInterest(settleDate,
                        scenario.overrideFactor(index, new MonthlyPath(scenario.requireFactor(index))));
                final UnaryOperator<Scenario> assumed = at -> at.overrideFactor(index,
                        new AssumedPath(new MonthlyPath(at.requireFactor(index)), annual));
                // On the path assumed, which has the same published levels.
                if (isNominal(nominalSwitch, terms.options(), cashflows.schedule(), leg, settleDate,
                        assumed.apply(scenario))) {
                    return YieldFlows.of(cashflows.schedule(), accrued).withExerciseScale(leg::exerciseScale);
                }
                final ToDoubleFunction<LocalDate> growth = date ->
                        Math.pow(1.0 + annual, basis.getDayCount().yearFraction(settleDate, date));
                return YieldFlows.of(deflated(cashflows.schedule(), leg, settleDate, assumed, growth, discountTo),
                                accrued)
                        .withExerciseScale((date, at) ->
                                leg.exerciseScale(date, assumed.apply(at)) / growth.applyAsDouble(date));
            });
        }

        /// The cash flows on the path assumed, each over its growth from settlement. One that is the seller's stays
        /// real, since the walk drops it and its index may be missing.
        private static CashflowSchedule deflated(final CashflowSchedule schedule, final IndexedLeg leg,
                final LocalDate settleDate, final UnaryOperator<Scenario> assumed,
                final ToDoubleFunction<LocalDate> growth, final Function<Cashflow, LocalDate> discountTo) {
            final List<Cashflow> flows = new ArrayList<>(schedule.size());
            for (int i = 0; i < schedule.size(); i++) {
                final Cashflow cashflow = schedule.get(i);
                flows.add(cashflow.isPending(settleDate, false)
                        ? scaled(cashflow, assumed, 1.0 / growth.applyAsDouble(discountTo.apply(cashflow)),
                                date -> 1.0 / growth.applyAsDouble(date))
                        : leg.realCashflows().get(i));
            }
            return CashflowSchedule.of(flows, schedule.getOriginalNotional());
        }
    }

    private static IndexedLeg indexed(final BondTerms terms, final LegCashflows cashflows) {
        Objects.requireNonNull(terms, "terms");
        return Objects.requireNonNull(cashflows, "cashflows").indexed().orElseThrow(() ->
                new IllegalArgumentException("indexation: a real yield is of a bond whose payments follow an index"));
    }

    /// Whether the yield is a nominal one: the switch is set, and every level is published that the buyer's cash flows
    /// read, or an exercise of an option would. The question stops at the first that is not, so that no projection is
    /// needed to ask it. A view is not told the trade date, so the exercises are those of a trade on the settlement
    /// date.
    private static boolean isNominal(final NominalSwitch nominalSwitch, final List<EmbeddedOption> options,
            final CashflowSchedule schedule, final IndexedLeg leg, final LocalDate settleDate,
            final Scenario scenario) {
        final Symbol<IndexPath> index = leg.indexation().index();
        return nominalSwitch == NominalSwitch.WHEN_ALL_KNOWN
                && PublishedOnly.suffices(scenario.requireFactor(index), known -> {
                    final Scenario published = scenario.overrideFactor(index, known);
                    // An exercise after the last payment redeems nothing, and is not in the walk.
                    final LocalDate last = schedule.maxDate().orElse(settleDate);
                    for (final Cashflow cashflow : schedule) {
                        if (cashflow.isPending(settleDate, false)) {
                            cashflow.getCashAmount(published, schedule.getOriginalNotional());
                        }
                    }
                    options.stream().filter(option -> !option.isDelivery() && option.isRemaining(settleDate))
                            .flatMap(option -> option.getExerciseDates(settleDate).stream())
                            .filter(date -> date.isAfter(settleDate) && !date.isAfter(last))
                            .forEach(date -> leg.exerciseScale(date, published));
                });
    }

    private static CashflowSchedule scaled(final CashflowSchedule schedule, final double factor) {
        return CashflowSchedule.of(schedule.stream()
                .map(cashflow -> scaled(cashflow, UnaryOperator.identity(), factor, date -> factor)).toList(),
                schedule.getOriginalNotional());
    }

    private static Cashflow scaled(final Cashflow cashflow, final UnaryOperator<Scenario> read, final double factor,
            final ToDoubleFunction<LocalDate> accruedFactor) {
        return cashflow instanceof InterestPayment payment
                ? new ScaledInterest(payment, read, factor, accruedFactor)
                : new ScaledPrincipal((PrincipalPayment) cashflow, read, factor);
    }

    /// A coupon times a factor.
    ///
    /// @param payment       the coupon.
    /// @param read          the scenario it is read from, given the engine's.
    /// @param factor        what its amount is multiplied by.
    /// @param accruedFactor what its interest accrued to a date is multiplied by.
    private record ScaledInterest(InterestPayment payment, UnaryOperator<Scenario> read, double factor,
            ToDoubleFunction<LocalDate> accruedFactor) implements WrappedInterest {

        @Override
        public double getCashAmount(final Scenario scenario, final double notional) {
            return payment.getCashAmount(read.apply(scenario), notional) * factor;
        }

        @Override
        public double getIndexUplift(final Scenario scenario, final double notional) {
            return payment.getIndexUplift(read.apply(scenario), notional) * factor;
        }

        @Override
        public double accruedInterest(final Scenario scenario, final LocalDate settleDate, final double notional) {
            return payment.accruedInterest(read.apply(scenario), settleDate, notional)
                    * accruedFactor.applyAsDouble(settleDate);
        }

        @Override
        public double getExCouponAmount(final Scenario scenario, final LocalDate settleDate, final double notional) {
            return payment.getExCouponAmount(read.apply(scenario), settleDate, notional)
                    * accruedFactor.applyAsDouble(settleDate);
        }
    }

    /// A repayment times a factor. What it redeems is not: the notional is real.
    ///
    /// @param payment the repayment.
    /// @param read    the scenario it is read from, given the engine's.
    /// @param factor  what its amount is multiplied by.
    private record ScaledPrincipal(PrincipalPayment payment, UnaryOperator<Scenario> read, double factor)
            implements WrappedPrincipal {

        @Override
        public double getCashAmount(final Scenario scenario, final double notional) {
            return payment.getCashAmount(read.apply(scenario), notional) * factor;
        }

        @Override
        public double getIndexUplift(final Scenario scenario, final double notional) {
            return payment.getIndexUplift(read.apply(scenario), notional) * factor;
        }
    }
}
