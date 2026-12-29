/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.OptionalInt;
import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.time.calendar.catalog.Calendars;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/// A market's dated settlement lag and its rounding of settlements (F-002 requirements R-36 and R-37). The change is
/// the United Kingdom's and the European Union's: T+2 until trades of Friday 8 October 2027, T+1 for trades from Monday
/// 11 October 2027 (HM Treasury, *Policy note: mandating T+1 settlement in the UK*). The dates are counted by hand on
/// a calendar that closes only at weekends.
@DisplayName("A market's settlement settings")
class SettlementSettingsTest {

    private static final LocalDate FRIDAY = LocalDate.of(2027, 10, 8);
    private static final LocalDate MONDAY = LocalDate.of(2027, 10, 11);
    private static final LocalDate TUESDAY = LocalDate.of(2027, 10, 12);
    private static final LocalDate WEDNESDAY = LocalDate.of(2027, 10, 13);
    private static final SettlementRounding ROUNDING =
            new SettlementRounding(Rounding.halfUp(6), Rounding.halfUp(6), Rounding.halfUp(2), 100.0);

    private static BondMarket.Builder tPlusTwo() {
        return new BondMarket.Builder(Markets.DEFAULT_BOND_MARKET).setDefaultCalendar(Calendars.WEEKENDS_ONLY)
                .setDefaultSettlementDateOffset(2);
    }

    @Test
    @DisplayName("trades from the first date settle with the new lag, on the market, a quote and a bond alike")
    void changesOnTheDate() {
        final BondMarket market = tPlusTwo().setSettlementChange(MONDAY, 1).build();
        final FixedCouponBond bond = FixedCouponBond.builder().setMarket(market)
                .setFirstSettleDate(LocalDate.of(2025, 3, 3)).setMaturityDate(LocalDate.of(2035, 3, 3))
                .setAnnualRate(0.04).build();

        assertThat(market.getSettleDelay(FRIDAY)).isEqualTo(2);
        assertThat(market.getSettleDelay(MONDAY)).isEqualTo(1);
        assertThat(market.getDefaultSettleDelay()).isEqualTo(2);
        // Both the last trade at T+2 and the first at T+1 settle on the Tuesday.
        for (final LocalDate trade : new LocalDate[] {FRIDAY, MONDAY}) {
            assertThat(market.getSettleDate(trade)).isEqualTo(TUESDAY);
            assertThat(Quote.ofPrice(100.0, trade, market).getSettleDate()).isEqualTo(TUESDAY);
            assertThat(bond.settleDate(trade)).isEqualTo(TUESDAY);
        }
        assertThat(market.getSettleDate(TUESDAY)).isEqualTo(WEDNESDAY);
        assertThat(Markets.DEFAULT_BOND_MARKET.getSettlementChange()).isEmpty();
        assertThat(Markets.DEFAULT_MARKET.getSettleDelay(MONDAY)).isEqualTo(1);
    }

    static Stream<Function<BondMarket, BondMarket>> copies() {
        return Stream.of(market -> new BondMarket.Builder(market).build(),
                market -> new CustomBondMarket.Builder(market).build(),
                market -> market.withCallNoticeDays(market.getDefaultCallNoticeDays()),
                market -> new BondMarket.Builder(market).copy().build(),
                market -> new CustomBondMarket.Builder(market).copy().build());
    }

    @ParameterizedTest
    @MethodSource("copies")
    @DisplayName("a market made from another keeps its change and its rounding, and equals it")
    void copiesKeepTheSettings(final Function<BondMarket, BondMarket> copy) {
        final BondMarket market = tPlusTwo().setSettlementChange(MONDAY, 1).setSettlementRounding(ROUNDING).build();
        final BondMarket copied = copy.apply(market);
        assertThat(copied.getSettlementChange()).contains(new SettlementChange(MONDAY, 1));
        assertThat(copied.getSettlementRounding()).contains(ROUNDING);
        assertThat(copied).isEqualTo(market).hasSameHashCodeAs(market);
        assertThat(copied).asString().contains("settlementChange=").contains("settlementRounding=");
    }

    @Test
    @DisplayName("setting the default lag drops a change copied from a market, and keeps one the caller set")
    void theLagSetIsTheLagUsed() {
        final BondMarket market = tPlusTwo().setSettlementChange(MONDAY, 1).build();

        assertThat(new BondMarket.Builder(market).setDefaultSettlementDateOffset(3).build().getSettleDelay(MONDAY))
                .isEqualTo(3);
        assertThat(new CustomBondMarket.Builder(market).setDefaultSettleDelay(3).build().getSettleDelay(MONDAY))
                .isEqualTo(3);
        assertThat(new BondMarket.Builder(market).setSettlementChange(MONDAY, 0).copy()
                .setDefaultSettlementDateOffset(3).build().getSettleDelay(MONDAY)).isZero();
        assertThat(new CustomBondMarket.Builder(market).setSettlementChange(MONDAY, 0).copy()
                .setDefaultSettleDelay(3).build().getSettleDelay(MONDAY)).isZero();
        assertThat(new BondMarket.Builder(market).clearSettlementChange().build().getSettleDelay(MONDAY)).isEqualTo(2);
        assertThat(new CustomBondMarket.Builder(market).clearSettlementChange().build().getSettleDelay(MONDAY))
                .isEqualTo(2);
    }

    @Test
    @DisplayName("two markets that differ in the change or the rounding are not equal")
    void equality() {
        final BondMarket plain = tPlusTwo().build();
        assertThat(tPlusTwo().setSettlementChange(MONDAY, 1).build()).isNotEqualTo(plain)
                .isNotEqualTo(tPlusTwo().setSettlementChange(TUESDAY, 1).build());
        assertThat(new CustomBondMarket.Builder(plain).setSettlementRounding(ROUNDING).build()).isNotEqualTo(plain)
                .isNotEqualTo(tPlusTwo().setSettlementRounding(new SettlementRounding(Rounding.NONE, Rounding.NONE,
                        Rounding.halfUp(2), 100.0)).build());
    }

    @Test
    @DisplayName("a change refuses a negative lag, and no date")
    void changeRefusals() {
        assertThatIllegalArgumentException().isThrownBy(() -> tPlusTwo().setSettlementChange(MONDAY, -1))
                .withMessageContaining("offset");
        assertThatNullPointerException().isThrownBy(() -> new SettlementChange(null, 1))
                .withMessageContaining("firstTradeDate");
    }

    @Test
    @DisplayName("a rounding truncates, then rounds, and reads a double by its shortest decimal form")
    void rounding() {
        // 31 CFR Part 356, Appendix B, Section I.B: truncated to six decimals and rounded to five.
        final Rounding tips = new Rounding(OptionalInt.of(6), OptionalInt.of(5), RoundingMode.HALF_UP);
        assertThat(tips.round(1.0123459)).isEqualTo(1.01235);
        assertThat(tips.round(new BigDecimal("1.0123449"))).isEqualTo("1.01234");
        // The truncation makes a tie, which rounds down here; without it 1.0123451 is above the tie.
        assertThat(new Rounding(OptionalInt.of(6), OptionalInt.of(5), RoundingMode.HALF_DOWN).round(1.0123451))
                .isEqualTo(1.01234);
        assertThat(new Rounding(OptionalInt.of(2), OptionalInt.empty(), RoundingMode.HALF_UP).round(-1.239))
                .isEqualTo(-1.23);
        // The double nearest 1.005 is 1.00499999999999989...
        assertThat(Rounding.halfUp(2).round(1.005)).isEqualTo(1.01);
        assertThat(Rounding.NONE.round(1.0 / 3.0)).isEqualTo(1.0 / 3.0);
    }

    @Test
    @DisplayName("a rounding refuses places and modes that make no rule, and a number that is not finite")
    void roundingRefusals() {
        assertThatIllegalArgumentException().isThrownBy(() -> Rounding.halfUp(-1)).withMessageContaining("roundTo");
        assertThatIllegalArgumentException().isThrownBy(() -> new Rounding(OptionalInt.of(-1), OptionalInt.empty(),
                RoundingMode.HALF_UP)).withMessageContaining("truncateTo");
        assertThatIllegalArgumentException().isThrownBy(() -> new Rounding(OptionalInt.of(5), OptionalInt.of(6),
                RoundingMode.HALF_UP)).withMessageContaining("roundTo");
        assertThatIllegalArgumentException().isThrownBy(() -> new Rounding(OptionalInt.empty(), OptionalInt.of(2),
                RoundingMode.UNNECESSARY)).withMessageContaining("mode");
        for (final double value : new double[] {Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThatIllegalArgumentException().isThrownBy(() -> Rounding.halfUp(2).round(value))
                    .withMessageContaining("value");
        }
    }

    @Test
    @DisplayName("a settlement's rounding refuses a face amount that is not positive and finite")
    void settlementRoundingRefusals() {
        for (final double face : new double[] {0.0, -100.0, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThatIllegalArgumentException().isThrownBy(() -> new SettlementRounding(Rounding.NONE, Rounding.NONE,
                    Rounding.NONE, face)).withMessageContaining("perFace");
        }
    }
}
