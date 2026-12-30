/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

/// Which days of a period have a rate of their own in a daily observation (F-002 requirements R-10).
public enum AccrualDays {

    /// Each business day of the fixing calendar, weighted by the calendar days to the next: SOFR, SONIA, €STR and TONA.
    BUSINESS_DAYS,

    /// Each calendar day, at the rate in effect on it, which may change on a weekend or a holiday: the 13-week bill's
    /// rate in a Treasury floating-rate note.
    CALENDAR_DAYS
}
