/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.cashflows;

import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;

/// A period holds the cash flows dated from its start (inclusive) to its end (exclusive), whichever end of the schedule
/// the cursor starts from and whatever period it was asked for before (#89: until common-collection 1.0.0, a period
/// that ended on the first cash flow's date gave the previous period's, and an empty schedule threw).
@DisplayName("Tests for CashflowCursor")
class CashflowCursorTest {

    private static final Cashflow FIRST = new FullPrincipalPayment(date(2026, 1, 15));
    private static final Cashflow SECOND = new FullPrincipalPayment(date(2026, 7, 15));
    private static final Cashflow THIRD = new FullPrincipalPayment(date(2027, 1, 15));
    private static final List<Cashflow> SCHEDULE = List.of(FIRST, SECOND, THIRD);

    private static final LocalDate BEFORE = date(2025, 7, 15);
    private static final LocalDate AFTER = date(2027, 7, 15);

    static Stream<Named<Function<List<Cashflow>, CashflowCursor>>> cursors() {
        return Stream.of(Named.of("fromStart", CashflowCursor::fromStart),
            Named.of("fromEnd", CashflowCursor::fromEnd));
    }

    @ParameterizedTest
    @MethodSource("cursors")
    @DisplayName("Adjacent periods hold each cash flow once, a period's start included and its end not")
    void adjacentPeriods(final Function<List<Cashflow>, CashflowCursor> factory) {
        final CashflowCursor cursor = factory.apply(SCHEDULE);
        assertThat(cursor.subList(BEFORE, SECOND.getDate())).containsExactly(FIRST);
        assertThat(cursor.subList(SECOND.getDate(), THIRD.getDate())).containsExactly(SECOND);
        assertThat(cursor.subList(THIRD.getDate(), AFTER)).containsExactly(THIRD);
    }

    @ParameterizedTest
    @MethodSource("cursors")
    @DisplayName("A period that ends on the first cash flow's date is empty, first or after another period")
    void periodBeforeTheFirstCashflow(final Function<List<Cashflow>, CashflowCursor> factory) {
        final CashflowCursor cursor = factory.apply(SCHEDULE);
        assertThat(cursor.subList(BEFORE, FIRST.getDate())).isEmpty();
        assertThat(cursor.subList(FIRST.getDate(), AFTER)).containsExactly(FIRST, SECOND, THIRD);
        assertThat(cursor.subList(BEFORE, FIRST.getDate())).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("cursors")
    @DisplayName("Every period of an empty schedule is empty")
    void emptySchedule(final Function<List<Cashflow>, CashflowCursor> factory) {
        assertThat(factory.apply(List.of()).subList(BEFORE, AFTER)).isEmpty();
    }
}
