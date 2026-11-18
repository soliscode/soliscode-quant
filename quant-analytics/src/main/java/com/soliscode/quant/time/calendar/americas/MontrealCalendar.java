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

import java.time.Month;
import java.util.List;

import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.Holidays;

/// Montreal bank business days (the ISDA business centre CAMO): the federal holidays of [CanadianHolidays], on which
/// Payments Canada's systems close, and Quebec's Fête nationale.
///
/// The Fête nationale, 24 June: "The 24th of June is a statutory public holiday", and when it falls on a Sunday, 25
/// June is the holiday (National Holiday Act, CQLR c. F-1.1, ss. 1 and 2). The Act moves no Saturday 24 June, and
/// nor does this calendar (the user's decision, #66). National Patriots' Day is Victoria Day's Monday. Easter Monday,
/// at the employer's option under the Act respecting labour standards, s. 60, and 2 January, on which CDS Montreal
/// closes, are business days: Payments Canada is open on both, and no statute closes the banks.
///
/// It covers 2020 to 2199: 2020 is the first year of the Payments Canada schedules found, and the Easter table ends in
/// 2199.
///
/// @since 0.1.1
public final class MontrealCalendar extends AbstractCalendar {

    /// The name of the calendar.
    static final String NAME = "Montreal";

    private static final List<Holiday> HOLIDAYS = CanadianHolidays.with(
        Holidays.observedSundayToMonday(Holidays.fixed("Fête nationale", Month.JUNE, 24)));

    /// Creates the calendar.
    public MontrealCalendar() {
        super(NAME, CanadianHolidays.YEARS);
    }

    /// {@inheritDoc}
    @Override
    public List<Holiday> getHolidays() {
        return HOLIDAYS;
    }
}
