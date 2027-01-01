/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.soliscode.quant.market.Rounding;
import com.soliscode.quant.model.DailyIndexPath;
import com.soliscode.quant.model.IndexPath;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.PublishedIndexPath;
import com.soliscode.quant.time.calendar.catalog.Calendars;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

/// The references of the library (F-002 requirements R-23 and R-24) against the publishers' examples, which
/// `sources.md` part A lists, and against figures worked by hand where there is none.
@DisplayName("The level of an index on a day")
class IndexReferenceTest {

    private static final double EXACT = 1e-12;
    private static final IndexRounding FIVE = new IndexRounding(Rounding.halfUp(5), Rounding.halfUp(5));
    private static final LocalDate START = LocalDate.of(2015, 5, 21);
    private static final LocalDate FIRST = LocalDate.of(2015, 8, 21);
    private static final QuarterlyAverageReference AUSTRALIA = new QuarterlyAverageReference(START, FIRST);

    @ParameterizedTest(name = "{0}")
    @CsvSource({"1996-04-01, 154.4", "1996-04-15, 154.63333", "1996-04-16, 154.65", "1996-05-01, 154.9"})
    @DisplayName("is the Treasury's for TIPS (31 CFR 356 Appendix B, I.B)")
    void unitedStates(final LocalDate date, final double level) {
        final IndexPath cpi = Linkers.monthly(YearMonth.of(1996, 1), 154.4, 154.9);

        assertThat(Linkers.DAILY.level(cpi, date, Linkers.TIPS_ROUNDING)).isEqualTo(level);
    }

    @Test
    @DisplayName("has the Treasury's ratio, 1.00011, which is truncated before it is rounded")
    void treasuryRatio() {
        assertThat(IndexLevels.ratio(154.65, 154.63333, Linkers.SIX_THEN_FIVE)).isEqualTo(1.00011);
    }

    @Test
    @DisplayName("is truncated as the decimal it is, and not as a double one bit below it")
    void exactTruncation() {
        // Two tenths of the way from 154.123450 to 154.123475 is 154.123455 exactly: 6 of 30 days.
        final IndexPath cpi = Linkers.monthly(YearMonth.of(2025, 1), 154.12345, 154.123475);

        assertThat(Linkers.DAILY.level(cpi, LocalDate.of(2025, 4, 7), Linkers.TIPS_ROUNDING)).isEqualTo(154.12346);
    }

    @Test
    @DisplayName("is the DMO's for a gilt with a lag of 3 months, 173.77419 on 20 July 2001")
    void unitedKingdom() {
        final IndexPath rpi = Linkers.monthly(YearMonth.of(2001, 4), 173.1, 174.2);

        assertThat(Linkers.DAILY.level(rpi, LocalDate.of(2001, 7, 20), FIVE)).isEqualTo(173.77419);
    }

    @Test
    @DisplayName("needs no month that its anchor day does not")
    void anchorDay() {
        final IndexPath one = Linkers.monthly(YearMonth.of(2025, 1), 100.0);

        assertThat(Linkers.DAILY.level(one, LocalDate.of(2025, 4, 1), IndexRounding.NONE)).isEqualTo(100.0);
        assertThatExceptionOfType(MissingFactorException.class).isThrownBy(() ->
                Linkers.DAILY.level(one, LocalDate.of(2025, 4, 2), IndexRounding.NONE))
                .withMessageContaining("2025-02");
        assertThat(new GeometricReference(1, 15, Optional.empty()).level(one, LocalDate.of(2025, 2, 15),
                IndexRounding.NONE)).isEqualTo(100.0);
    }

    /// 20 March is 10 of the 31 days from 10 March to 10 April, and 5 March 23 of the 28 from 10 February to 10 March.
    @ParameterizedTest(name = "{0}")
    @CsvSource({"2025-03-10, 100.0", "2025-03-20, 100.1", "2025-03-05, 99.767857142857143", "2025-04-10, 100.31"})
    @DisplayName("runs from the 10th to the 10th in Japan")
    void japan(final LocalDate date, final double level) {
        final IndexPath cpi = Linkers.monthly(YearMonth.of(2024, 11), 98.7, 100.0, 100.31);

        assertThat(new InterpolatedReference(3, 10, MonthLength.ACTUAL).level(cpi, date, IndexRounding.NONE))
                .isCloseTo(level, within(EXACT));
    }

    /// A month of 30 days: 14 February is 13/30 of the way, 28 February 27/30, and the 31st is the 30th.
    @ParameterizedTest(name = "{0}")
    @CsvSource({"2025-02-14, 101.3", "2025-02-28, 102.7", "2025-03-30, 105.9", "2025-03-31, 105.9"})
    @DisplayName("has months of 30 days in Sweden")
    void sweden(final LocalDate date, final double level) {
        final IndexPath cpi = Linkers.monthly(YearMonth.of(2024, 11), 100.0, 103.0, 106.0);

        assertThat(new InterpolatedReference(3, 1, MonthLength.THIRTY_DAYS).level(cpi, date, IndexRounding.NONE))
                .isCloseTo(level, within(EXACT));
    }

    @Test
    @DisplayName("is a month's own where the reference is a month, and interest accrues at the coupon's")
    void oldGilts() {
        final IndexPath rpi = Linkers.monthly(YearMonth.of(2025, 1), 380.0, 382.0);
        final MonthReference reference = new MonthReference(8);

        assertThat(reference.level(rpi, LocalDate.of(2025, 9, 1), FIVE)).isEqualTo(380.0);
        assertThat(reference.level(rpi, LocalDate.of(2025, 9, 30), FIVE)).isEqualTo(380.0);
        assertThat(reference.level(rpi, LocalDate.of(2025, 10, 1), FIVE)).isEqualTo(382.0);
        assertThat(reference.accrualDate(START, FIRST)).isEqualTo(FIRST);
        assertThat(Linkers.DAILY.accrualDate(START, FIRST)).isEqualTo(START);
    }

    @Test
    @DisplayName("grows at a constant rate between two days in Brazil and Chile, over all days or business days")
    void geometric() {
        final IndexPath ipca = Linkers.monthly(YearMonth.of(2025, 4), 100.0, 110.0);

        // 15 May 2025 is a Thursday, and 15 June a Sunday. 22 May has 5 business days of 21 and 7 of 31 days.
        assertThat(new GeometricReference(1, 15, Optional.empty()).level(ipca, LocalDate.of(2025, 5, 22),
                IndexRounding.NONE)).isCloseTo(100.0 * Math.pow(1.1, 7.0 / 31.0), within(EXACT));
        assertThat(new GeometricReference(1, 15, Optional.of(Calendars.WEEKENDS_ONLY)).level(ipca,
                LocalDate.of(2025, 5, 22), IndexRounding.NONE))
                .isCloseTo(100.0 * Math.pow(1.1, 5.0 / 22.0), within(EXACT));
        // The UF from the 9th of June grows by the change of May, and has the index of April in full on that day.
        assertThat(new GeometricReference(2, 9, Optional.empty()).level(ipca, LocalDate.of(2025, 6, 9),
                IndexRounding.NONE)).isEqualTo(100.0);
        assertThat(new GeometricReference(2, 9, Optional.empty()).level(ipca, LocalDate.of(2025, 7, 8),
                IndexRounding.NONE)).isCloseTo(100.0 * Math.pow(1.1, 29.0 / 30.0), within(EXACT));
    }

    /// The Australian index from September 2014 to June 2019 (2011-12 = 100), under each quarter's last month.
    static PublishedIndexPath australianIndex() {
        final double[] levels = {106.4, 106.6, 106.8, 107.5, 108.0, 108.4, 108.2, 108.6, 109.4, 110.0, 110.5, 110.7,
            111.4, 112.1, 112.6, 113.0, 113.5, 114.1, 114.1, 114.8};
        final Map<YearMonth, Double> quarters = new TreeMap<>();
        for (int i = 0; i < levels.length; i++) {
            quarters.put(YearMonth.of(2014, 9).plusMonths(3L * i), levels[i]);
        }
        return PublishedIndexPath.of(Linkers.INDEX, quarters);
    }

    @Test
    @DisplayName("is the AOFM's K, 107.12 and then 107.45, chained from the published index")
    void australianCapital() {
        assertThat(AUSTRALIA.level(australianIndex(), LocalDate.of(2019, 8, 21), IndexRounding.NONE))
                .isEqualTo(107.12);
        assertThat(AUSTRALIA.level(australianIndex(), LocalDate.of(2019, 11, 21), IndexRounding.NONE))
                .isEqualTo(107.45);
    }

    @Test
    @DisplayName("is the AOFM's formula between its interest dates, and for a settlement on one")
    void australianSettlement() {
        final LocalDate interest = LocalDate.of(2019, 8, 21);

        assertThat(AUSTRALIA.settlementLevel(australianIndex(), interest, IndexRounding.NONE))
                .isCloseTo(107.45 / 1.0031, within(EXACT));
        assertThat(AUSTRALIA.level(australianIndex(), LocalDate.of(2019, 9, 15), IndexRounding.NONE))
                .isCloseTo(107.45 * Math.pow(1.0031, -67.0 / 92.0), within(EXACT))
                .isEqualTo(AUSTRALIA.settlementLevel(australianIndex(), LocalDate.of(2019, 9, 15),
                        IndexRounding.NONE));
    }

    /// The quarter to 1 October has 92 days, and the start is 46 before its end.
    @ParameterizedTest(name = "from {0} to {1}")
    @CsvSource({"100, 102, 100.49876", "100, 98, 99.49874"})
    @DisplayName("is not quite 100 at the start of a short first period, above it or below")
    void australianShortFirst(final double before, final double after, final double level) {
        final LocalDate end = LocalDate.of(2025, 10, 1);
        final LocalDate start = end.minusDays(46);
        final IndexPath cpi = PublishedIndexPath.of(Linkers.INDEX, Map.of(YearMonth.of(2024, 12), before,
                YearMonth.of(2025, 6), after));

        assertThat(new QuarterlyAverageReference(start, end).level(cpi, start, IndexRounding.NONE))
                .isCloseTo(level, within(5e-6));
    }

    @Test
    @DisplayName("is the day's value for a unit of account")
    void unitOfAccount() {
        final LocalDate day = LocalDate.of(2025, 9, 1);
        final IndexPath udi = DailyIndexPath.of(Linkers.INDEX, Map.of(day, 8.512345));

        assertThat(new UnitOfAccount().level(udi, day, IndexRounding.NONE)).isEqualTo(8.512345);
        assertThatExceptionOfType(MissingFactorException.class).isThrownBy(() ->
                new UnitOfAccount().level(udi, day.plusDays(1), IndexRounding.NONE));
    }

    @Test
    @DisplayName("refuses lags, days and dates that the rules do not have")
    void refused() {
        refused(() -> new InterpolatedReference(-1, 1, MonthLength.ACTUAL), "lagMonths");
        refused(() -> new InterpolatedReference(3, 0, MonthLength.ACTUAL), "anchorDay");
        refused(() -> new InterpolatedReference(3, 29, MonthLength.ACTUAL), "anchorDay");
        refused(() -> new MonthReference(-1), "lagMonths");
        refused(() -> new GeometricReference(-1, 15, Optional.empty()), "lagMonths");
        refused(() -> new GeometricReference(1, 29, Optional.empty()), "day");
        refused(() -> new QuarterlyAverageReference(START, START), "firstInterestDate");
        refused(() -> new QuarterlyAverageReference(START, FIRST.plusDays(1)), "firstInterestDate");
        refused(() -> AUSTRALIA.level(australianIndex(), START.minusDays(1), IndexRounding.NONE), "date");
    }

    @Test
    @DisplayName("refuses a caller's path that gives no level")
    void noLevel() {
        final IndexPath nothing = new IndexPath() {
            @Override
            public double getLevel(final YearMonth month) {
                return Double.NaN;
            }

            @Override
            public YearMonth getLastPublishedMonth() {
                return YearMonth.of(2025, 1);
            }
        };

        refused(() -> Linkers.DAILY.level(nothing, FIRST, IndexRounding.NONE), "index");
        refused(() -> new UnitOfAccount().level(nothing, FIRST, IndexRounding.NONE), "index");
    }

    private static void refused(final ThrowingCallable call, final String name) {
        assertThatIllegalArgumentException().isThrownBy(call).withMessageStartingWith(name);
    }
}
