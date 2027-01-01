/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Currency;
import java.util.List;
import java.util.stream.IntStream;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.model.Scenario;

/// The cash flows of a schedule, each on the notional outstanding before it.
final class Outstanding {

    private Outstanding() {
    }

    /// Returns what is outstanding before each cash flow, in the schedule's order. They are taken by the date each is
    /// scheduled on, those on one date with the principal last.
    static double[] before(final CashflowSchedule schedule, final Scenario scenario) {
        final double[] outstanding = new double[schedule.size()];
        final int[] asScheduled = IntStream.range(0, outstanding.length).boxed()
                .sorted(Comparator.comparing((Integer i) -> schedule.get(i).getScheduledDate())
                        .thenComparing(i -> schedule.get(i).isPrincipal())).mapToInt(Integer::intValue).toArray();
        double notional = schedule.getOriginalNotional();
        for (final int i : asScheduled) {
            outstanding[i] = notional;
            notional -= schedule.get(i).getNotionalAmount(scenario, notional);
        }
        return outstanding;
    }

    /// Returns the cash flows in money, in the schedule's order, as [Instrument#cashflows(Scenario)] says.
    ///
    /// @param leg  the number of the leg that they are of.
    /// @param sign 1 if the holder receives them, and −1 if the holder pays them.
    static List<InstrumentCashflow> cashflows(final CashflowSchedule schedule, final Scenario scenario,
            final Currency currency, final int leg, final double sign) {
        final double[] outstanding = before(schedule, scenario);
        final List<List<InstrumentCashflow>> flows = new ArrayList<>(Collections.nCopies(schedule.size(), List.of()));
        for (int i = 0; i < outstanding.length; i++) {
            final Cashflow cashflow = schedule.get(i);
            final double uplift = cashflow.getIndexUplift(scenario, outstanding[i]);
            final InstrumentCashflow flow = new InstrumentCashflow(cashflow.getDate(), cashflow.getScheduledDate(),
                    sign * (cashflow.getCashAmount(scenario, outstanding[i]) - uplift), currency,
                    cashflow.isPrincipal() ? CashflowKind.PRINCIPAL : CashflowKind.INTEREST, leg,
                    cashflow.isCertainBeforeUplift());
            flows.set(i, uplift == 0.0 ? List.of(flow) : List.of(flow, new InstrumentCashflow(flow.paymentDate(),
                    flow.scheduledDate(), sign * uplift, currency, CashflowKind.INDEX_UPLIFT, leg,
                    cashflow.isCertain())));
        }
        return flows.stream().flatMap(List::stream).toList();
    }
}
