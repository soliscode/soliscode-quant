/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model;

import java.time.LocalDate;
import java.time.YearMonth;

import com.soliscode.quant.model.curve.CurveShift;

/// The level of an index by month, such as a consumer price index: the months published, and projections after them
/// (F-002 design section 2.4). An inflation-linked instrument reads it from the scenario by its symbol.
public interface IndexPath extends FactorPath<Double>, CurveShiftable {

    /// Returns the index's level for a month, published or projected.
    ///
    /// @param month the month the level is for, not the one it was published in.
    /// @return the level.
    /// @throws MissingFactorException if the path has none for the month.
    double getLevel(YearMonth month);

    /// Returns the last month whose level is published. The levels of the months after it are projections.
    /// Where no month's is yet, as in a [DailyIndexPath] that has part of one month, it is a month before all that the
    /// path has, and [#getLevel(YearMonth)] has no level for it.
    ///
    /// @return the month.
    YearMonth getLastPublishedMonth();

    /// Returns the index's level on a date: by default the level of its month. A unit of account that is published
    /// each day gives the day's.
    ///
    /// @param date the date.
    /// @return the level.
    /// @throws MissingFactorException if the path has none for the date.
    @Override
    default Double getAtDate(final LocalDate date) {
        return getLevel(YearMonth.from(date));
    }

    /// Whether the level is the same on every date; by default it is not.
    ///
    /// @return `true` if it is.
    @Override
    default boolean isConstant() {
        return false;
    }

    /// Returns this path: a shift of the nominal curve holds the inflation projected, so it is the real rate that
    /// moves.
    ///
    /// @param shift the shift.
    /// @return this path.
    @Override
    default FactorPath<?> shifted(final CurveShift shift) {
        return this;
    }
}
