/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Objects;

import com.soliscode.quant.model.IndexPath;

/// The reference of most index-linked bonds: a straight line between the levels of two months. With an anchor day of 1,
/// a lag of L months and D days in the month m, the level on the d-th is I(m-L) + (d - 1)/D times
/// [I(m-L+1) - I(m-L)] (31 CFR 356 Appendix B, I.B; UK Debt Management Office, *Formulae for Calculating Gilt Prices
/// from Yields*, 4th edition, Annex B).
///
/// With another anchor day the months run from that day to the next: Japan's is the 10th (Ministry of Finance,
/// *Reference index and indexation coefficient*). On the anchor day itself only the first month's level is read.
///
/// @param lagMonths   the months from the level that applies on the anchor day to that day's month.
/// @param anchorDay   the day of the month on which a month's level applies in full, from 1 to 28.
/// @param monthLength how the days between are counted.
public record InterpolatedReference(int lagMonths, int anchorDay, MonthLength monthLength)
        implements IndexReference {

    /// Checks the parts.
    ///
    /// @param lagMonths   the months from the level that applies on the anchor day to that day's month.
    /// @param anchorDay   the day of the month on which a month's level applies in full.
    /// @param monthLength how the days between are counted.
    /// @throws NullPointerException if `monthLength` is `null`.
    /// @throws IllegalArgumentException naming `lagMonths` if it is negative, or `anchorDay` if it is not from 1 to 28.
    public InterpolatedReference {
        IndexLevels.requireLag(lagMonths);
        IndexLevels.requireAnchor(anchorDay, "anchorDay");
        Objects.requireNonNull(monthLength, "monthLength");
    }

    @Override
    public double level(final IndexPath index, final LocalDate date, final IndexRounding rounding) {
        final LocalDate anchor = IndexLevels.anchor(date, anchorDay);
        final YearMonth month = YearMonth.from(anchor).minusMonths(lagMonths);
        final BigDecimal first = IndexLevels.monthly(index, month);
        final long days = monthLength.days(anchor, date);
        if (days == 0) {
            return rounding.level().round(first).doubleValue();
        }
        final BigDecimal rise = IndexLevels.monthly(index, month.plusMonths(1)).subtract(first);
        final BigDecimal length = BigDecimal.valueOf(monthLength.days(anchor, anchor.plusMonths(1)));
        // One division, at the end: the numerator is exact.
        final BigDecimal level = first.multiply(length).add(rise.multiply(BigDecimal.valueOf(days)))
                .divide(length, IndexLevels.DIGITS);
        return rounding.level().round(level).doubleValue();
    }
}
