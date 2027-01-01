/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.List;
import java.util.function.ToDoubleFunction;

import org.jspecify.annotations.Nullable;

import com.soliscode.quant.calc.CompiledCashflows;
import com.soliscode.quant.calc.CompiledCashflows.Cycle;
import com.soliscode.quant.calc.CompiledYield;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.market.MarketConvention.FinalPeriodStart;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.daycount.DayCount;

/// The compile step of F-001 design section 14.1, for [PreparedInstrument] and [AnalysisRun] alike, so that the
/// primitive path and `analyze` value the same walk: the terms' time measure mapped onto `calc`'s plain inputs.
final class Compiling {

    private Compiling() {
    }

    /// The yield's compiled walk on a basis, over the options and convention given: the terms' own, or those of
    /// one redemption to worst. Where the terms have a view it is of the view's cash flows, its exercise prices on the
    /// view's scale (F-002 design section 5).
    static CompiledYield yieldWalk(final PricingTerms terms, final @Nullable YieldFlows view,
            final InterestRateBasis basis, final LocalDate tradeDate, final LocalDate settleDate,
            final List<EmbeddedOption> options, final OptionConvention convention, final Scenario scenario) {
        final @Nullable Cycle cycle = cycle(terms);
        if (cycle != null) {
            Cycle.checkBasis(basis);
        }
        final InterestRateBasis finalBasis = basis.getFinalPeriodBasis().orElse(basis);
        final CashflowSchedule cashflows = view == null ? terms.getCashflows() : view.cashflows();
        final ToDoubleFunction<LocalDate> exerciseScale = view == null
                ? date -> terms.exerciseScale(date, scenario) : date -> view.exerciseScale().at(date, scenario);
        final double notionalScale = view == null ? 1.0 : view.notionalScale();
        if (terms.getTimeMeasure() instanceof TimeMeasure.DiscountBond discount) {
            // The builder of the terms checked that their schedule is one principal payment; a view's is checked here.
            if (cashflows.size() != 1 || !(cashflows.get(0) instanceof PrincipalPayment redemption)) {
                throw new IllegalArgumentException("yieldView: a DiscountBond time measure needs a view of one "
                        + "principal payment, not " + cashflows.size() + " cash flows");
            }
            final LocalDate discounted = terms.getDiscountTo().apply(redemption);
            final double notional = cashflows.getOriginalNotional();
            // What the redemption pays: the notional at par, as a zero's is. One that is the seller's is not asked,
            // since the scenario may have no level of its index.
            final double amount = settleDate.isBefore(redemption.getScheduledDate())
                    ? redemption.getCashAmount(scenario, notional) : 0.0;
            final CompiledCashflows compiled = CompiledCashflows.compileDiscountBond(redemption.getScheduledDate(),
                    redemption.getDate(), discounted, notional, amount, tradeDate, settleDate,
                    discount.getPeriodDates(), options, convention, basis.getDayCount(), scenario,
                    exerciseScale, notionalScale);
            return CompiledYield.discountBond(compiled, redemption.getScheduledDate(), discounted, amount, basis,
                    finalBasis);
        }
        final CompiledCashflows compiled = CompiledCashflows.compile(cashflows, tradeDate, settleDate, options,
                convention, scenario, terms.getDiscountTo(), terms.getTimeMeasure().getPeriodDates(),
                basis.getDayCount(), finalPeriodStart(terms), exerciseScale, notionalScale, cycle);
        return CompiledYield.coupon(compiled, options, tradeDate, convention, basis, finalBasis);
    }

    /// The market convention's rule for the final period, for terms with an interest payment, past ones included; terms
    /// of principal alone, a zero's say, keep the rule of their period dates (F-002 design section 5).
    private static FinalPeriodStart finalPeriodStart(final PricingTerms terms) {
        return terms.getCashflows().stream().anyMatch(InterestPayment.class::isInstance)
                ? terms.getMarketConvention().getFinalPeriodStart() : FinalPeriodStart.LAST_REGULAR_DATE;
    }

    /// The z-spread's compiled walk: each cash flow discounted to its payment date, as the z-spread discounts today,
    /// whatever the time measure, with the life on the day count given.
    static CompiledCashflows spreadWalk(final PricingTerms terms, final LocalDate tradeDate, final LocalDate settleDate,
            final OptionConvention convention, final Scenario scenario, final DayCount lifeDayCount) {
        return spreadWalk(terms, terms.getCashflows(), tradeDate, settleDate, convention, scenario, lifeDayCount);
    }

    /// The walk of other cash flows than the terms' own, as [#spreadWalk] makes theirs.
    static CompiledCashflows spreadWalk(final PricingTerms terms, final CashflowSchedule cashflows,
            final LocalDate tradeDate, final LocalDate settleDate, final OptionConvention convention,
            final Scenario scenario, final DayCount lifeDayCount) {
        return CompiledCashflows.compile(cashflows, tradeDate, settleDate, terms.getOptions(), convention,
                scenario, Cashflow::getDate, List.of(), lifeDayCount, FinalPeriodStart.LAST_REGULAR_DATE,
                date -> terms.exerciseScale(date, scenario), 1.0, cycle(terms));
    }

    private static @Nullable Cycle cycle(final PricingTerms terms) {
        return terms.getPerpetualTail().map(PerpetualTail::cycle).orElse(null);
    }
}
