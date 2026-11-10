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
package com.soliscode.quant.option.style;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedPrerefunding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// The days of notice after trade of an option style (F-006 design section 3.5, requirements D-6): the earliest
/// exercise date is the later of the initial exercise date and the trade date plus the days after trade plus the
/// notice days, and the last notice date, `isRemaining` and the exercise dates count the same days. MSRB Rule
/// G-15(a)(i)(A)(5)(c)(iv)(B) assumes "that a notice of call may be issued on the day after trade date or on any
/// subsequent date": one day after trade. The dates are counted by hand on the calendar.
@DisplayName("The days of notice after trade of an option style")
class OptionStyleNoticeAfterTradeTest {

    private static final LocalDate TRADE = LocalDate.of(2026, 3, 2);

    @Test
    @DisplayName("a continuously callable bond's earliest call is the day after the trade plus the notice days")
    void americanEarliestDate() {
        // Trade 2 March 2026, notice 30 days: with the day after trade, 2 March + 1 + 30 = 2 April; without, 1 April.
        final AmericanOptionStyle afterTrade = new AmericanOptionStyle(LocalDate.of(2025, 1, 1),
                LocalDate.of(2030, 1, 1), 30, 1);
        assertEquals(1, afterTrade.getNoticeAfterTradeDays());
        assertEquals(LocalDate.of(2026, 4, 2), afterTrade.getEarliestExerciseDate(TRADE));
        assertEquals(List.of(LocalDate.of(2026, 4, 2)), afterTrade.getExerciseDates(TRADE));
        assertEquals(List.of(LocalDate.of(2026, 4, 1)), afterTrade.withNoticeAfterTradeDays(0).getExerciseDates(TRADE));
        // An initial exercise date after the day after trade and the notice is the earliest date.
        final AmericanOptionStyle later = new AmericanOptionStyle(LocalDate.of(2026, 6, 1), LocalDate.of(2030, 1, 1),
                30, 1);
        assertEquals(LocalDate.of(2026, 6, 1), later.getEarliestExerciseDate(TRADE));
        // The last notice date is the expiration less the notice and the day after trade: 1 January 2030 - 31 days.
        assertEquals(LocalDate.of(2029, 12, 1), afterTrade.getLastNoticeDate());
    }

    @Test
    @DisplayName("a European call is remaining up to the expiration less the notice days and the days after trade")
    void europeanLastNoticeDate() {
        // Expiring 15 January 2027 with 30 days' notice and 1 day after trade: the last notice date is
        // 15 December 2026.
        final EmbeddedFullCallOption call = new EmbeddedFullCallOption(100.0,
                new EuropeanOptionStyle(LocalDate.of(2027, 1, 15), 30, 1), false);
        assertEquals(LocalDate.of(2026, 12, 15), call.getExerciseStyle().getLastNoticeDate());
        assertThat(call.isRemaining(LocalDate.of(2026, 12, 15))).isTrue();
        assertThat(call.getExerciseDates(LocalDate.of(2026, 12, 15))).containsExactly(LocalDate.of(2027, 1, 15));
        assertThat(call.isRemaining(LocalDate.of(2026, 12, 16))).isFalse();
        assertThat(call.getExerciseDates(LocalDate.of(2026, 12, 16))).isEmpty();
        // Without the day after trade it is still remaining on 16 December.
        assertThat(call.withNoticeAfterTradeDays(0).isRemaining(LocalDate.of(2026, 12, 16))).isTrue();
    }

    @Test
    @DisplayName("a Bermudan call's dates start after the days after trade and the notice days")
    void bermudanDates() {
        // Trade 2 March 2026, notice 30, 1 day after trade: the earliest date is 2 April, so 1 April is not an
        // exercise date.
        final BermudanOptionStyle style = new BermudanOptionStyle(List.of(LocalDate.of(2026, 4, 1),
                LocalDate.of(2026, 4, 2), LocalDate.of(2026, 10, 1)), 30, 1);
        assertEquals(List.of(LocalDate.of(2026, 4, 2), LocalDate.of(2026, 10, 1)), style.getExerciseDates(TRADE));
        assertEquals(List.of(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 2), LocalDate.of(2026, 10, 1)),
                style.withNoticeAfterTradeDays(0).getExerciseDates(TRADE));
    }

    @Test
    @DisplayName("the days after trade are part of equality, the copy keeps the rest, and a negative number is refused")
    void equalityAndCopy() {
        final EuropeanOptionStyle onTradeDate = new EuropeanOptionStyle(LocalDate.of(2027, 1, 15), 30);
        final EuropeanOptionStyle afterTrade = onTradeDate.withNoticeAfterTradeDays(1);
        assertEquals(0, onTradeDate.getNoticeAfterTradeDays());
        assertNotEquals(onTradeDate, afterTrade);
        assertEquals(new EuropeanOptionStyle(LocalDate.of(2027, 1, 15), 30, 1), afterTrade);
        assertEquals(new EuropeanOptionStyle(LocalDate.of(2027, 1, 15), 30, 1).hashCode(), afterTrade.hashCode());
        assertEquals(30, afterTrade.getNoticeDays());
        assertSame(afterTrade, afterTrade.withNoticeAfterTradeDays(1));
        assertNotEquals(new AmericanOptionStyle(TRADE, TRADE.plusYears(1), 5, 0),
                new AmericanOptionStyle(TRADE, TRADE.plusYears(1), 5, 1));
        assertNotEquals(new BermudanOptionStyle(List.of(TRADE), 5, 0), new BermudanOptionStyle(List.of(TRADE), 5, 1));
        assertThrows(IllegalArgumentException.class, () -> onTradeDate.withNoticeAfterTradeDays(-1));
        assertThrows(IllegalArgumentException.class, () -> new AmericanOptionStyle(TRADE, TRADE, 0, -1));
    }

    @Test
    @DisplayName("an option's copy with days after trade keeps its type and price; a certain redemption takes none")
    void optionCopy() {
        final EmbeddedFullCallOption call = new EmbeddedFullCallOption(101.0,
                new EuropeanOptionStyle(LocalDate.of(2027, 1, 15), 30), false);
        final EmbeddedOption afterTrade = call.withNoticeAfterTradeDays(1);
        assertThat(afterTrade).isInstanceOf(EmbeddedFullCallOption.class);
        assertEquals(101.0, ((EmbeddedFullCallOption) afterTrade).getPrice(), 0.0);
        assertEquals(1, afterTrade.getExerciseStyle().getNoticeAfterTradeDays());
        assertSame(call, call.withNoticeAfterTradeDays(0));
        final EmbeddedPrerefunding prerefunding = new EmbeddedPrerefunding(LocalDate.of(2027, 1, 15), 100.0);
        assertSame(prerefunding, prerefunding.withNoticeAfterTradeDays(1));
    }

    @Test
    @DisplayName("the builders set the days after trade, zero by default")
    void builders() {
        final FixedCouponBond bond = FixedCouponBond.builder()
                .setMaturityDate(LocalDate.of(2030, 5, 1))
                .setFirstSettleDate(LocalDate.of(2015, 5, 1))
                .setAnnualRate(0.03)
                .addFullCallOption()
                    .setAmericanOptionStyle()
                        .setInitialExerciseDate(LocalDate.of(2020, 5, 1))
                        .setNoticeDays(30)
                        .setNoticeAfterTradeDays(1)
                        .done()
                    .done()
                .addFullCallOption()
                    .setEuropeanOptionStyle()
                        .setExpirationDate(LocalDate.of(2025, 5, 1))
                        .setNoticeAfterTradeDays(1)
                        .done()
                    .done()
                .addFullCallOption()
                    .setBermudanOptionStyle()
                        .addExerciseDate(LocalDate.of(2025, 5, 1))
                        .done()
                    .done()
                .build();
        assertEquals(1, bond.getOptions().get(0).getExerciseStyle().getNoticeAfterTradeDays());
        assertEquals(30, bond.getOptions().get(0).getExerciseStyle().getNoticeDays());
        assertEquals(1, bond.getOptions().get(1).getExerciseStyle().getNoticeAfterTradeDays());
        assertEquals(0, bond.getOptions().get(2).getExerciseStyle().getNoticeAfterTradeDays());
    }
}
