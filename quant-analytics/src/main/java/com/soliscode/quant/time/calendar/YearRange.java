/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.time.calendar;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;

/// A range of years, from `first` to `last`, both included: the years a holiday or a calendar covers.
///
/// @param first the first year
/// @param last the last year, not before `first`
/// @author evanbergstrom
/// @since 0.1.1
public record YearRange(int first, int last) implements Serializable {

    /// Every year `LocalDate` holds.
    public static final YearRange ALL = new YearRange(LocalDate.MIN.getYear(), LocalDate.MAX.getYear());

    @Serial
    private static final long serialVersionUID = 1L;

    /// Creates a range of years.
    ///
    /// @param first the first year
    /// @param last the last year, not before `first`
    /// @throws IllegalArgumentException if `last` is before `first`
    public YearRange {
        if (last < first) {
            throw new IllegalArgumentException("last must not be before first: first " + first + ", last " + last);
        }
    }

    /// Whether a year is in the range.
    ///
    /// @param year the year
    /// @return `true` if `year` is from `first` to `last`
    public boolean contains(final int year) {
        return year >= first && year <= last;
    }

    /// The years in both this range and another.
    ///
    /// @param other the other range
    /// @return the years in both
    /// @throws IllegalArgumentException if the two share no year
    public YearRange intersection(final YearRange other) {
        final int from = Math.max(first, other.first);
        final int to = Math.min(last, other.last);
        if (to < from) {
            throw new IllegalArgumentException("the years " + this + " and " + other + " share no year");
        }
        return new YearRange(from, to);
    }

    /// The range as "1901 to 2199".
    ///
    /// @return the range
    @Override
    public String toString() {
        return first + " to " + last;
    }
}
