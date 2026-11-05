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
package com.soliscode.quant.time.calendar.us;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.soliscode.quant.time.calendar.Holiday;
import com.soliscode.quant.time.calendar.western.WesternHolidays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/// Each holiday rule's first year, from the statute that made it (each class's description cites it).
class USHolidaysStartYearTest {

    private static Holiday holiday(final String name) {
        return switch (name) {
            case "NEW_YEARS_DAY" -> USHolidays.NEW_YEARS_DAY;
            case "MLK" -> USHolidays.MARTIN_LUTHER_KINGS_BIRTHDAY;
            case "WASHINGTON" -> USHolidays.WASHINGTONS_BIRTHDAY;
            case "MEMORIAL" -> USHolidays.MEMORIAL_DAY;
            case "JUNETEENTH" -> USHolidays.JUNETEENTH;
            case "INDEPENDENCE" -> USHolidays.INDEPENDENCE_DAY;
            case "LABOR" -> USHolidays.LABOR_DAY;
            case "COLUMBUS" -> USHolidays.COLUMBUS_DAY;
            case "THANKSGIVING" -> USHolidays.THANKSGIVING_DAY;
            case "CHRISTMAS" -> USHolidays.CHRISTMAS_DAY;
            case "GOOD_FRIDAY" -> WesternHolidays.GOOD_FRIDAY;
            default -> throw new IllegalArgumentException(name);
        };
    }

    /// Holiday, first year. New Year's Day: Act of June 28, 1870, so from January 1, 1871. Independence and Christmas
    /// Days: the same Act, from 1870. MLK Day: Pub. L.
    /// 98-144, from 1986. Washington's Birthday, Memorial Day and Columbus Day on their Mondays: Pub. L. 90-363,
    /// from 1971. Juneteenth: Pub. L. 117-17, 2021. Labor Day: Act of June 28, 1894. Thanksgiving on the fourth
    /// Thursday: Pub. L. 77-379, from 1942. Good Friday: the first year of the library's Easter table.
    @ParameterizedTest(name = "{0} from {1}")
    @CsvSource({
        "NEW_YEARS_DAY, 1871", "MLK, 1986", "WASHINGTON, 1971", "MEMORIAL, 1971", "JUNETEENTH, 2021",
        "INDEPENDENCE, 1870", "LABOR, 1894", "COLUMBUS, 1971", "THANKSGIVING, 1942", "CHRISTMAS, 1870",
        "GOOD_FRIDAY, 1901"})
    void startYear(final String name, final int firstYear) {
        final Holiday holiday = holiday(name);
        assertThat(holiday.existsInYear(firstYear - 1)).isFalse();
        assertThat(holiday.existsInYear(firstYear)).isTrue();
        assertThat(holiday.isHoliday(holiday.dateForYear(firstYear))).isTrue();
        assertThat(holiday.isHoliday(holiday.dateForYear(firstYear).minusYears(1))).isFalse();
        assertThatIllegalArgumentException().isThrownBy(() -> holiday.dateForYear(firstYear - 1));
        assertThatIllegalArgumentException().isThrownBy(() -> holiday.observedDateForYear(firstYear - 1));
    }

    /// Veterans Day: November 11 from 1938 (Act of May 13, 1938), the fourth Monday in October from 1971 to 1977
    /// (Pub. L. 90-363), and November 11 again from 1978 (Pub. L. 94-97). The fourth Mondays: 1971-10-25 and
    /// 1977-10-24.
    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"1938-11-11", "1970-11-11", "1971-10-25", "1977-10-24", "1978-11-11"})
    void veteransDayDates(final java.time.LocalDate date) {
        assertThat(USHolidays.VETERANS_DAY.existsInYear(date.getYear())).isTrue();
        assertThat(USHolidays.VETERANS_DAY.dateForYear(date.getYear())).isEqualTo(date);
        assertThat(USHolidays.VETERANS_DAY.isHoliday(date)).isTrue();
        assertThat(USHolidays.VETERANS_DAY.isHoliday(date.withMonth(11).withDayOfMonth(11)))
            .isEqualTo(date.getMonthValue() == 11);
        assertThat(USHolidays.VETERANS_DAY.existsInYear(1937)).isFalse();
        assertThat(com.soliscode.quant.time.calendar.Calendars.US_FEDERAL_RESERVE.isHoliday(date)).isTrue();
    }

    /// Good Friday from the US Naval Observatory's Easter dates: Easter Sunday 2024-03-31, 2025-04-20, 2026-04-05,
    /// 2027-03-28; the table ends with 2199.
    @ParameterizedTest(name = "{0}")
    @CsvSource({"2024-03-29", "2025-04-18", "2026-04-03", "2027-03-26"})
    void goodFriday(final java.time.LocalDate date) {
        assertThat(WesternHolidays.GOOD_FRIDAY.dateForYear(date.getYear())).isEqualTo(date);
        assertThat(WesternHolidays.GOOD_FRIDAY.existsInYear(2199)).isTrue();
        assertThat(WesternHolidays.GOOD_FRIDAY.existsInYear(2200)).isFalse();
    }
}
