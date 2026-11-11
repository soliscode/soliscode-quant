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

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.market.Markets;
import com.soliscode.quant.time.calendar.AbstractCalendar;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.Holiday;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/// The holiday classes that may be extended (#44, L15): a subclass is another rule, so it is not equal to the
/// statute's holiday, and a calendar that holds it is not equal to the market's. Otherwise a bond on such a calendar
/// would be taken to be on its market's calendar and paid by the market's payment calendar.
///
/// Each subclass here starts its rule in 1960, before the statute the class cites (Pub. L. 98-144 from 1986 for
/// Martin Luther King Jr.'s birthday; Pub. L. 90-363 from 1971 for Washington's Birthday and Memorial Day). The dates
/// are the third Monday of January 1980, the third Monday of February 1965 and the last Monday of May 1965, their
/// weekdays checked with Python's `datetime`.
@DisplayName("Subclasses of the US holiday classes")
class HolidaySubclassTest {

    private static final int EARLY_START = 1960;

    /// Martin Luther King Jr.'s birthday from 1960.
    private static final class EarlyMartinLutherKingsBirthday extends MartinLutherKingsBirthday {
        @Override
        public boolean existsInYear(final int year) {
            return year >= EARLY_START;
        }
    }

    /// Washington's Birthday, on the third Monday, from 1960.
    private static final class EarlyWashingtonsBirthday extends WashingtonsBirthday {
        @Override
        public boolean existsInYear(final int year) {
            return year >= EARLY_START;
        }
    }

    /// Memorial Day, on the last Monday, from 1960.
    private static final class EarlyMemorialDay extends MemorialDay {
        @Override
        public boolean existsInYear(final int year) {
            return year >= EARLY_START;
        }
    }

    /// A calendar of the standard weekend days and the given holidays.
    private static final class HolidayList extends AbstractCalendar {
        private final List<Holiday> holidays;

        HolidayList(final List<Holiday> holidaysArg) {
            super("Holidays for the test");
            this.holidays = holidaysArg;
        }

        @Override
        public List<Holiday> getHolidays() {
            return holidays;
        }
    }

    static Stream<Arguments> subclasses() {
        return Stream.of(
            arguments(USHolidays.MARTIN_LUTHER_KINGS_BIRTHDAY, new EarlyMartinLutherKingsBirthday(),
                new EarlyMartinLutherKingsBirthday(), LocalDate.of(1980, 1, 21)),
            arguments(USHolidays.WASHINGTONS_BIRTHDAY, new EarlyWashingtonsBirthday(), new EarlyWashingtonsBirthday(),
                LocalDate.of(1965, 2, 15)),
            arguments(USHolidays.MEMORIAL_DAY, new EarlyMemorialDay(), new EarlyMemorialDay(),
                LocalDate.of(1965, 5, 31)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("subclasses")
    @DisplayName("a subclass is another rule: not equal to the statute's holiday, nor its calendar to the market's")
    void subclassIsNotTheStatutesHoliday(final Holiday statute, final Holiday subclass, final Holiday sameSubclass,
            final LocalDate beforeTheStatute) {
        // the subclass's rule differs: it is a holiday before the statute made it one
        assertThat(subclass.isHoliday(beforeTheStatute)).isTrue();
        assertThat(statute.isHoliday(beforeTheStatute)).isFalse();

        assertThat(subclass).isNotEqualTo(statute);
        assertThat(statute).isNotEqualTo(subclass);
        assertThat(subclass).isEqualTo(sameSubclass).hasSameHashCodeAs(sameSubclass);
        assertThat(statute).isNotEqualTo(null);

        // The municipal market's calendar is SIFMA's. The same holidays make an equal calendar; with the subclass in
        // place of the statute's holiday, it is not equal.
        final Calendar market = Markets.US_MUNICIPAL_BOND_MARKET.getDefaultCalendar();
        final List<Holiday> holidays = market.getHolidays();
        assertThat(holidays).contains(statute);
        final List<Holiday> replaced = holidays.stream().map(h -> h.equals(statute) ? subclass : h).toList();
        assertThat(new HolidayList(holidays)).isEqualTo(market);
        assertThat(new HolidayList(replaced)).isNotEqualTo(market);
        assertThat(market).isNotEqualTo(new HolidayList(replaced));
    }
}
