/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;

import com.soliscode.quant.model.IndexPath;

/// The published levels of a path and a constant growth after them, in place of the path's own projection
/// ([Quotations#assumedInflation(double, NominalSwitch)]).
///
/// @param path   the path.
/// @param annual the growth a year.
record AssumedPath(IndexPath path, double annual) implements IndexPath {

    private static final double MONTHS = 12.0;

    @Override
    public double getLevel(final YearMonth month) {
        final YearMonth last = path.getLastPublishedMonth();
        return month.isAfter(last)
                ? path.getLevel(last) * Math.pow(1.0 + annual, ChronoUnit.MONTHS.between(last, month) / MONTHS)
                : path.getLevel(month);
    }

    @Override
    public Double getAtDate(final LocalDate date) {
        return path.getAtDate(date);
    }

    @Override
    public YearMonth getLastPublishedMonth() {
        return path.getLastPublishedMonth();
    }
}
