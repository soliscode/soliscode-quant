/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.List;

import com.soliscode.quant.calc.CompiledCashflows;
import com.soliscode.quant.calc.CompiledYield;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.PrincipalPayment;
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
    /// one redemption to worst.
    static CompiledYield yieldWalk(final PricingTerms terms, final InterestRateBasis basis, final LocalDate tradeDate,
            final LocalDate settleDate, final List<EmbeddedOption> options, final OptionConvention convention,
            final Scenario scenario) {
        final InterestRateBasis finalBasis = basis.getFinalPeriodBasis().orElse(basis);
        final CashflowSchedule cashflows = terms.getCashflows();
        if (terms.getTimeMeasure() instanceof TimeMeasure.DiscountBond discount) {
            // The builder of the terms checked that the schedule is one principal payment.
            final PrincipalPayment redemption = (PrincipalPayment) cashflows.get(0);
            final LocalDate discounted = terms.getDiscountTo().apply(redemption);
            final double notional = cashflows.getOriginalNotional();
            // What the redemption pays: the notional at par, as a zero's is.
            final double amount = redemption.getCashAmount(scenario, notional);
            final CompiledCashflows compiled = CompiledCashflows.compileDiscountBond(redemption.getScheduledDate(),
                    redemption.getDate(), discounted, notional, amount, tradeDate, settleDate,
                    discount.getPeriodDates(), options, convention, basis.getDayCount(), scenario);
            return CompiledYield.discountBond(compiled, redemption.getScheduledDate(), discounted, amount, basis,
                    finalBasis);
        }
        final CompiledCashflows compiled = CompiledCashflows.compile(cashflows, tradeDate, settleDate, options,
                convention, scenario, terms.getDiscountTo(), terms.getTimeMeasure().getPeriodDates(),
                basis.getDayCount());
        return CompiledYield.coupon(compiled, options, tradeDate, convention, basis, finalBasis);
    }

    /// The z-spread's compiled walk: each cash flow discounted to its payment date, as the z-spread discounts today,
    /// whatever the time measure, with the life on the day count given.
    static CompiledCashflows spreadWalk(final PricingTerms terms, final LocalDate tradeDate, final LocalDate settleDate,
            final OptionConvention convention, final Scenario scenario, final DayCount lifeDayCount) {
        return CompiledCashflows.compile(terms.getCashflows(), tradeDate, settleDate, terms.getOptions(), convention,
                scenario, Cashflow::getDate, List.of(), lifeDayCount);
    }
}
