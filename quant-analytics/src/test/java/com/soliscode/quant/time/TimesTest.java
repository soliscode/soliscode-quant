package com.soliscode.quant.time;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Tests for Times")
public class TimesTest {

    @ParameterizedTest
    @CsvSource({
        // date      time
        "2017-03-14, 2017-03-14T00:00:00.000",
        "2023-01-01, 2023-01-01T00:00:00.000"
    })
    public void testAtStartOfDay(final LocalDate date, final LocalDateTime time) {
        assertThat(Times.atStartOfDay(date)).isEqualTo(time);
    }

    @ParameterizedTest
    @CsvSource({
        // date      time
        "2017-03-14, 2017-03-14T23:59:59.999999999",
        "2023-01-01, 2023-01-01T23:59:59.999999999"
    })
    public void testAtEndOfDay(final LocalDate date, final LocalDateTime time) {
        assertThat(Times.atEndOfDay(date)).isEqualTo(time);
    }

    @Test
    public void testLastTimeAsOfNow() {
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        LocalDate yesterday = today.minusDays(1);
        LocalDate tomorrow = today.plusDays(1);

        assertThat(Times.lastTimeAsOfNow(yesterday)).isEqualTo(Times.atEndOfDay(yesterday));
        assertThat(Times.lastTimeAsOfNow(today).isAfter(now.minusMinutes(1)));
        assertThat(Times.lastTimeAsOfNow(today).isBefore(now.plusMinutes(1)));
        assertThat(Times.lastTimeAsOfNow(tomorrow)).isEqualTo(Times.atStartOfDay(tomorrow));
    }

    @ParameterizedTest(name = "{index} => min {0}, {1} = {2}")
    @CsvSource({
        // date1                  date2                    minDate
        "2017-03-14T00:00:00.000, 2017-03-14T01:00:00.000, 2017-03-14T00:00:00.000",
        "2017-03-14T02:00:00.000, 2017-03-14T01:00:00.000, 2017-03-14T01:00:00.000",
        "2017-03-14T00:02:00.000, 2017-03-15T00:02:00.000, 2017-03-14T00:02:00.000",
        "2017-03-15T00:02:00.000, 2017-03-14T00:02:00.000, 2017-03-14T00:02:00.000"
    })
    public void testMin(final LocalDateTime time1, final LocalDateTime time2, final LocalDateTime minDate) {
        assertThat(Times.min(time1, time2)).isEqualTo(minDate);
    }

    @ParameterizedTest(name = "{index} => min {0}, {1} = {2}")
    @CsvSource({
        // date1                  date2                    maxDate
        "2017-03-14T00:00:00.000, 2017-03-14T01:00:00.000, 2017-03-14T01:00:00.000",
        "2017-03-14T02:00:00.000, 2017-03-14T01:00:00.000, 2017-03-14T02:00:00.000",
        "2017-03-14T00:02:00.000, 2017-03-15T00:02:00.000, 2017-03-15T00:02:00.000",
        "2017-03-15T00:02:00.000, 2017-03-14T00:02:00.000, 2017-03-15T00:02:00.000"
    })
    public void testMax(final LocalDateTime time1, final LocalDateTime time2, final LocalDateTime maxDate) {
        assertThat(Times.max(time1, time2)).isEqualTo(maxDate);
    }

}
