/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/// How the days between two monthly levels of an index are counted ([InterpolatedReference]).
public enum MonthLength {

    /// The calendar's days.
    ACTUAL {
        @Override
        long days(final LocalDate from, final LocalDate to) {
            return ChronoUnit.DAYS.between(from, to);
        }
    },

    /// Months of 30 days, the 31st counting as the 30th (Swedish National Debt Office, *Calculation examples for
    /// inflation-linked bonds*, 2023).
    THIRTY_DAYS {
        @Override
        long days(final LocalDate from, final LocalDate to) {
            final long months = ChronoUnit.MONTHS.between(from.withDayOfMonth(1), to.withDayOfMonth(1));
            return DAYS * months + Math.min(to.getDayOfMonth(), DAYS) - Math.min(from.getDayOfMonth(), DAYS);
        }
    };

    private static final int DAYS = 30;

    /// Counts the days from a date to a later one.
    abstract long days(LocalDate from, LocalDate to);
}
