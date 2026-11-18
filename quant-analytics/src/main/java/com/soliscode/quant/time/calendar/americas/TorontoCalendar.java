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
package com.soliscode.quant.time.calendar.americas;

import java.time.DayOfWeek;
import java.time.Month;
import java.util.List;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;

/// Toronto bank business days (the ISDA business centre CATO): the federal holidays of [CanadianHolidays], on which
/// Payments Canada's systems close, and Ontario's two days on which Toronto's banks, exchanges and the Bank of Canada
/// close though Payments Canada is open (the user's decision, #66):
/// - Family Day, the third Monday in February, a public holiday of the Employment Standards Act, 2000 (Ontario),
///   s. 1(1).
/// - The Civic Holiday, the first Monday in August, a civic holiday under the Bills of Exchange Act, s. 42(c).
///
/// Both are "CDN Exchanges closed" in CDS's *Holiday processing schedule* for 2026 and 2027, and the Bank of Canada's
/// holiday schedule for 2020 closes on both in Ontario.
///
/// It covers 2020 to 2199: 2020 is the first year of the Payments Canada schedules found, and the Easter table ends in
/// 2199.
///
/// @since 0.1.1
public final class TorontoCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Toronto";

    private static final List<Holiday> HOLIDAYS = CanadianHolidays.with(
        Holidays.nthDayOfWeek("Family Day", Month.FEBRUARY, 3, DayOfWeek.MONDAY),
        Holidays.nthDayOfWeek("Civic Holiday", Month.AUGUST, 1, DayOfWeek.MONDAY));

    /// Creates the calendar.
    public TorontoCalendar() {
        super(NAME, CanadianHolidays.YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
