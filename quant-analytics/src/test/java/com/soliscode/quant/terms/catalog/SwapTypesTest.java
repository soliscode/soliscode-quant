/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms.catalog;

import java.time.LocalDate;
import java.time.Period;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.FieldSource;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.instrument.Swap;
import com.soliscode.quant.instrument.Swaps;
import com.soliscode.quant.market.SwapMarket;
import com.soliscode.quant.market.catalog.SwapMarkets;
import com.soliscode.quant.terms.FixingTime;
import com.soliscode.quant.terms.Floaters;
import com.soliscode.quant.terms.OvernightObservation;
import com.soliscode.quant.terms.Side;
import com.soliscode.quant.terms.TermRateObservation;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCount;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/// The types of swap, their conventions and their sources (F-002 requirements R-40 and R-44, design section 11).
@DisplayName("The types of swap")
class SwapTypesTest {

    static final List<SwapType> TYPES = SwapTypes.VALUES;

    /// The settings of a type that have no answer, or two of different kinds: sources, no source, an assumption.
    private static Set<TermsSetting> badlyAnswered(final SwapType type) {
        final Set<TermsSetting> bad = EnumSet.noneOf(TermsSetting.class);
        for (final TermsSetting setting : TermsSetting.values()) {
            final boolean sourced = type.getSources().stream().anyMatch(source -> source.settings().contains(setting));
            final int answers = (sourced ? 1 : 0) + (type.getUnsourced().contains(setting) ? 1 : 0)
                    + (type.getAssumed().containsKey(setting) ? 1 : 0);
            if (setting.appliesToSwap() ? answers != 1 : type.getUnsourced().contains(setting)) {
                bad.add(setting);
            }
        }
        return bad;
    }

    private static void assertConventions(final SwapType type, final SwapMarket market, final DayCount fixed,
            final DayCount floating, final int floatingMonths, final int paymentLag) {
        assertThat(type.getMarket()).isEqualTo(market);
        assertThat(type.getFixedCoupon().basis().getDayCount()).isEqualTo(fixed);
        assertThat(type.getFloatingCoupon().basis().getDayCount()).isEqualTo(floating);
        assertThat(type.getFixedSchedule().period()).isEqualTo(Period.ofYears(1));
        assertThat(type.getFloatingSchedule().period().toTotalMonths()).isEqualTo(floatingMonths);
        assertThat(List.of(type.getFixedSchedule(), type.getFloatingSchedule())).allSatisfy(schedule -> {
            assertThat(schedule.paymentLag()).isEqualTo(paymentLag);
            assertThat(schedule.couponAdjustment()).isEqualTo(DateAdjustments.MODIFIED_FOLLOWING);
            assertThat(schedule.interestFollowsAdjustment()).isTrue();
            assertThat(schedule.calendar()).isEqualTo(market.getDefaultCalendar());
        });
    }

    @Test
    @DisplayName("Each type has its market's conventions")
    void conventions() {
        assertConventions(SwapTypes.USD_SOFR_OIS, SwapMarkets.USD, DayCounts.ACTUAL_360, DayCounts.ACTUAL_360, 12, 2);
        assertConventions(SwapTypes.GBP_SONIA_OIS, SwapMarkets.GBP, DayCounts.ACTUAL_365_FIXED,
                DayCounts.ACTUAL_365_FIXED, 12, 0);
        assertConventions(SwapTypes.EUR_ESTR_OIS, SwapMarkets.EUR, DayCounts.ACTUAL_360, DayCounts.ACTUAL_360, 12, 1);
        assertConventions(SwapTypes.JPY_TONA_OIS, SwapMarkets.JPY, DayCounts.ACTUAL_365_FIXED,
                DayCounts.ACTUAL_365_FIXED, 12, 2);
        assertConventions(SwapTypes.CHF_SARON_OIS, SwapMarkets.CHF, DayCounts.ACTUAL_360, DayCounts.ACTUAL_360, 12, 2);
        assertConventions(SwapTypes.EUR_EURIBOR_3M, SwapMarkets.EUR, DayCounts.THIRTY_360_ISDA, DayCounts.ACTUAL_360,
                3, 0);
        assertConventions(SwapTypes.EUR_EURIBOR_6M, SwapMarkets.EUR, DayCounts.THIRTY_360_ISDA, DayCounts.ACTUAL_360,
                6, 0);
        assertThat(SwapTypes.USD_SOFR_OIS.getFloatingCoupon().observation())
                .isEqualTo(OvernightObservation.compounded(Calendars.SIFMA_US));
        assertThat(SwapTypes.EUR_EURIBOR_3M.getFloatingCoupon().observation())
                .isEqualTo(new TermRateObservation(2, Calendars.TARGET, FixingTime.IN_ADVANCE));
    }

    @ParameterizedTest
    @FieldSource("TYPES")
    @DisplayName("Each convention of a type has a source, or is assumed, or is asked for")
    void everyConventionIsAnswered(final SwapType type) {
        assertThat(badlyAnswered(type)).isEmpty();
        assertThat(type.getAssumed().values()).noneMatch(String::isBlank);
        assertThat(type.getName()).isNotBlank().isNotEqualTo(type.getId());
    }

    @ParameterizedTest
    @FieldSource("TYPES")
    @DisplayName("Each type is found by its identifier, and makes a swap once what has no source is set")
    void makesASwap(final SwapType type) {
        final Swap swap = Swap.builder(type).setMarket(type.getMarket())
                .setDateAdjustment(DateAdjustments.MODIFIED_FOLLOWING).setStartDate(LocalDate.of(2026, 1, 15))
                .setMaturityDate(LocalDate.of(2031, 1, 15)).setFixedSide(Side.PAY).setFixedRate(0.03).build();

        assertThat(SwapTypes.find(type.getId())).containsSame(type);
        assertThat(type).hasToString(type.getId());
        assertThat(swap.getCurrency()).isEqualTo(type.getMarket().getCurrency());
        assertThat(swap.getTerms().legs()).hasSize(2);
    }

    @Test
    @DisplayName("There are seven, and none is found by another identifier")
    void find() {
        assertThat(TYPES).extracting(SwapType::getId).containsExactly("USD.SOFR.OIS", "GBP.SONIA.OIS", "EUR.ESTR.OIS",
                "JPY.TONA.OIS", "CHF.SARON.OIS", "EUR.EURIBOR_3M", "EUR.EURIBOR_6M");
        assertThat(TYPES).extracting(type -> type.getFloatingCoupon().rate().index().getKey()).containsExactly(
                "USD.SOFR", "GBP.SONIA", "EUR.ESTR", "JPY.TONA", "CHF.SARON", "EUR.EURIBOR_3M", "EUR.EURIBOR_6M");
        assertThat(SwapTypes.find("USD.LIBOR")).isEmpty();
        assertThatNullPointerException().isThrownBy(() -> SwapTypes.find(null)).withMessage("id");
    }

    @Test
    @DisplayName("A caller's own type keeps its parts through a builder, and has its identifier as its name")
    void ownType() {
        final SwapType.Builder builder = SwapType.builder("OWN", Swaps.MARKET).setFixedCoupon(Swaps.fixed(0.0))
                .setFixedSchedule(Swaps.every(Period.ofYears(1)).build())
                .setFloatingCoupon(Swaps.floating(Floaters.INDEX, 0.0))
                .setFloatingSchedule(Swaps.every(Period.ofMonths(3)).build())
                .addAssumed("It is a test.", TermsSetting.ROLL_CONVENTION).addUnsourced(TermsSetting.PAYMENT_LAG);
        final SwapType type = builder.build();

        for (final SwapType same : List.of(type, type.toBuilder().build(), builder.copy().build())) {
            assertThat(same.getName()).isEqualTo("OWN");
            assertThat(same.getMarket()).isEqualTo(Swaps.MARKET);
            assertThat(same.getFixedCoupon()).isEqualTo(type.getFixedCoupon());
            assertThat(same.getFloatingCoupon()).isEqualTo(type.getFloatingCoupon());
            assertThat(same.getFloatingSchedule()).isEqualTo(type.getFloatingSchedule());
            assertThat(same.getUnsourced()).containsExactly(TermsSetting.PAYMENT_LAG);
            assertThat(same.getAssumed()).containsOnlyKeys(TermsSetting.ROLL_CONVENTION);
            assertThat(same.getSources()).isEmpty();
        }
        assertThat(builder.self()).isSameAs(builder);
    }

    @Test
    @DisplayName("A type needs its four parts, and cannot ask for what a swap does not have")
    void refusals() {
        final SwapType.Builder builder = SwapType.builder("OWN", Swaps.MARKET);
        assertIncomplete(builder, "fixedCoupon");
        assertIncomplete(builder.setFixedCoupon(Swaps.fixed(0.0)), "fixedSchedule");
        assertIncomplete(builder.setFixedSchedule(Swaps.every(Period.ofYears(1)).build()), "floatingCoupon");
        assertIncomplete(builder.setFloatingCoupon(Swaps.floating(Floaters.INDEX, 0.0)), "floatingSchedule");

        assertThatIllegalArgumentException().isThrownBy(() -> SwapTypes.GBP_SONIA_OIS.toBuilder()
                .addUnsourced(TermsSetting.EX_COUPON).build()).withMessageStartingWith("unsourced")
                .withMessageContaining("EX_COUPON");
    }

    private static void assertIncomplete(final SwapType.Builder builder, final String part) {
        assertThatExceptionOfType(IncompleteBuilderException.class).isThrownBy(builder::build)
                .withMessageContaining(part);
    }
}
