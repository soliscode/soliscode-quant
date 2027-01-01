/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.time.YearMonth;

import com.soliscode.quant.market.Rounding;
import com.soliscode.quant.model.IndexPath;

/// The arithmetic that the library's index references share. It is in decimal, to 34 digits, with each `double` read by
/// its shortest form, because the rules truncate: a level of 154.123455 that came out one bit low would truncate to
/// 154.123454 (F-002 design section 2.4).
final class IndexLevels {

    static final MathContext DIGITS = MathContext.DECIMAL128;

    private static final int LAST_ANCHOR_DAY = 28;

    private IndexLevels() {
    }

    /// Returns an index's level for a month, refused where a caller's path gives one that is no level.
    static BigDecimal monthly(final IndexPath index, final YearMonth month) {
        return level(index.getLevel(month), month);
    }

    /// Returns a level in decimal, refused where it is not positive and finite.
    static BigDecimal level(final double level, final Object date) {
        if (!(level > 0.0) || Double.isInfinite(level)) {
            throw new IllegalArgumentException("index: the level for " + date + " must be positive and finite: "
                    + level);
        }
        return BigDecimal.valueOf(level);
    }

    /// Returns a level over a base, rounded.
    static double ratio(final double level, final double base, final Rounding rounding) {
        return rounding.round(BigDecimal.valueOf(level).divide(BigDecimal.valueOf(base), DIGITS)).doubleValue();
    }

    /// Returns the last date on a day of the month that is on or before a date.
    static LocalDate anchor(final LocalDate date, final int day) {
        final LocalDate inMonth = date.withDayOfMonth(day);
        return inMonth.isAfter(date) ? inMonth.minusMonths(1) : inMonth;
    }

    static void requireLag(final int lagMonths) {
        if (lagMonths < 0) {
            throw new IllegalArgumentException("lagMonths must not be negative: " + lagMonths);
        }
    }

    static void requireAnchor(final int day, final String name) {
        if (day < 1 || day > LAST_ANCHOR_DAY) {
            throw new IllegalArgumentException(name + " must be from 1 to " + LAST_ANCHOR_DAY + ": " + day);
        }
    }
}
