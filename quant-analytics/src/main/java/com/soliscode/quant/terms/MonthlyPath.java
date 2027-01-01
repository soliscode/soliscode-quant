/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.YearMonth;

import com.soliscode.quant.model.IndexPath;

/// The monthly levels of a path, which refuses a reference that reads the value of a day, whether the path has it or
/// not. An assumed inflation is of a monthly index ([Quotations#assumedInflation(double, NominalSwitch)]).
///
/// @param path the path.
record MonthlyPath(IndexPath path) implements IndexPath {

    @Override
    public double getLevel(final YearMonth month) {
        return path.getLevel(month);
    }

    @Override
    public Double getAtDate(final LocalDate date) {
        throw new IllegalArgumentException("reference: assumed inflation is of a monthly index, and the bond's "
                + "reference reads the value of a day, " + date);
    }

    @Override
    public YearMonth getLastPublishedMonth() {
        return path.getLastPublishedMonth();
    }
}
