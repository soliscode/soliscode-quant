/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.cashflows;

import java.time.LocalDate;
import java.util.List;

import com.soliscode.common.collection.Compare;
import com.soliscode.common.collection.list.MappedListCursor;

/**
 * Finds sublist of cashflows based upon date ranges in a `CashflowSchedule`. This class is optimized for finding
 * sequential sub-ranges of cashflows while walking the schedule. It will begin the search for the sub-range starting
 * in the location of the most recently returned sub-range. Walking the entire list by sub-ranges will be performed
 * in linear time.
 * <p>
 * It rests on soliscode-common's {@code MappedListCursor}, whose {@code findIndex} always scans from index 0
 * (soliscode/soliscode-common#12), so the search does not start where the last sub-range ended. The OAS walk no
 * longer uses it (F-007, #24); the library does not use it today.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public final class CashflowCursor {

    private final MappedListCursor<Cashflow, LocalDate> cursor;

    private CashflowCursor(final MappedListCursor<Cashflow, LocalDate> cursorArg) {
        this.cursor = cursorArg;
    }

    /**
     * Create a new instance of `CashflowCursor` with the starting index for searches set to the beginning of the
     * schedule.
     *
     * @param cashflows  the underlying cashflow schedule.
     * @return an instance of `CashflowCursor` with searches starting at the first index.
     */
    public static CashflowCursor fromStart(final List<Cashflow> cashflows) {
        return new CashflowCursor(MappedListCursor.fromStart(cashflows, Cashflow::getDate,
                Compare.naturalDateOrder()));
    }

    /**
     * Create a new instance of `CashflowCursor` with the starting index for searches set to the beginning of the list.
     *
     * @param cashflows the underlying cashflow schedule.
     * @return an instance of `CashflowCursor` with searches starting at the last index.
     */
    public static CashflowCursor fromEnd(final List<Cashflow> cashflows) {
        return new CashflowCursor(MappedListCursor.fromEnd(cashflows, Cashflow::getDate,
                Compare.naturalDateOrder()));
    }

    /**
     * Gets a sublist of cashflows from the underlying cashflow schedule based upon the start and end dates. It will
     * begin the search using the previous value as the starting point, so it will work best when called successively
     * on adjacent ranges.
     *
     * If it is called on the same values consecutively it will return the same sublist without performing
     * the search. In this case the cost of the function will be two date comparisons, to establish that
     * it is the same range.
     *
     * @param fromDate The minimum date for the first cashflow (inclusive).
     * @param toDate The maximum date for the last cashflow (exclusive).
     * @return The sublist of elements between the from and to values.
     */
    public List<Cashflow> subList(final LocalDate fromDate, final LocalDate toDate) {
         return cursor.subList(fromDate, toDate);
    }
}
