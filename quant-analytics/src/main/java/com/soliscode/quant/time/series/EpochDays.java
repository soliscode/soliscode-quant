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

package com.soliscode.quant.time.series;

import java.time.LocalDate;
import java.util.Arrays;

/// The searches over the sorted epoch days that both series hold.
final class EpochDays {

    private EpochDays() {
    }

    /// The index of a date in sorted epoch days, or `-1` if it is not there.
    static int indexOf(final long[] days, final LocalDate date) {
        final int index = Arrays.binarySearch(days, date.toEpochDay());
        return index >= 0 ? index : -1;
    }

    /// The index of the latest day on or before a date, or `-1` if every day is after it.
    static int floorIndex(final long[] days, final LocalDate date) {
        final int index = Arrays.binarySearch(days, date.toEpochDay());
        return index >= 0 ? index : -index - 2;
    }

    static IllegalArgumentException duplicate(final LocalDate date) {
        return new IllegalArgumentException("date: a value was already added at " + date);
    }
}
