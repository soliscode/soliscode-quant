/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.Rounding;
import com.soliscode.quant.market.SettlementRounding;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.DailyIndexPath;
import com.soliscode.quant.model.IndexPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.YieldFlows;
import com.soliscode.quant.pricing.YieldView;
import com.soliscode.quant.terms.BondTerms;
import com.soliscode.quant.terms.DeflationFloor;
import com.soliscode.quant.terms.EqualInstalments;
import com.soliscode.quant.terms.IndexBase;
import com.soliscode.quant.terms.IndexRounding;
import com.soliscode.quant.terms.IndexationTerms;
import com.soliscode.quant.terms.LegCashflows;
import com.soliscode.quant.terms.LevelPayments;
import com.soliscode.quant.terms.NominalSwitch;
import com.soliscode.quant.terms.Quotation;
import com.soliscode.quant.terms.Quotations;
import com.soliscode.quant.terms.Repayment;
import com.soliscode.quant.terms.ScheduledPrincipal;
import com.soliscode.quant.terms.UnitOfAccount;
import com.soliscode.quant.terms.UpliftPayment;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/// The amounts of a trade's settlement, rounded by its market. Each figure is worked by hand from the rounding given.
@DisplayName("The amount a trade settles for")
class SettlementAmountTest {

    private static final LocalDate START = LocalDate.of(2025, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2030, 1, 15);

    /// 60 days of 30/360 after the start: a coupon of 5% has accrued 0.8333... per 100.
    private static final LocalDate SETTLE = LocalDate.of(2025, 3, 15);

    private static final SettlementRounding TO_CENTS = new SettlementRounding(Rounding.halfUp(2), Rounding.halfUp(2),
            Rounding.halfUp(2), 100.0);

    private static BondMarket market(final SettlementRounding rounding) {
        return new BondMarket.Builder(Markets.DEFAULT_BOND_MARKET).setDefaultCalendar(Calendars.WEEKENDS_ONLY)
                .setDefaultSettlementDateOffset(0).setSettlementRounding(rounding).build();
    }

    private static Bond.Builder bond(final double notional) {
        return Bond.builder().setMarket(market(TO_CENTS)).setFirstSettleDate(START).setMaturityDate(MATURITY)
                .setOriginalNotional(notional).setCouponRate(0.05).setCouponDayCount(DayCounts.THIRTY_360_ISDA);
    }

    private static Analysis priced(final Bond bond, final double price) {
        return bond.analyze(Quote.ofPrice(price, SETTLE, bond.getMarket()),
                Set.of(Measures.PRICE, Measures.ACCRUED, Measures.PRESENT_VALUE), Scenario.empty());
    }

    private static SettlementAmount settle(final Bond bond, final double price, final double faceAmount) {
        return SettlementAmount.of(bond, priced(bond, price), faceAmount);
    }

    @Test
    @DisplayName("a clean price and its accrued interest are each rounded, and then their sum for the face amount")
    void cleanPrice() {
        assertThat(settle(bond(100.0).build(), 99.126, 1_000_000.0))
                .isEqualTo(new SettlementAmount(99.13, 0.83, 999_600.0));
    }

    @Test
    @DisplayName("the rounding is per its own face, whatever the notional of the bond's price")
    void anotherPerFace() {
        final SettlementRounding perThousand = new SettlementRounding(Rounding.halfUp(2), Rounding.halfUp(1),
                Rounding.halfUp(2), 1000.0);
        final Bond bond = bond(100.0).build();

        assertThat(SettlementAmount.of(bond, priced(bond, 99.1234), 5000.0, perThousand))
                .isEqualTo(new SettlementAmount(991.23, 8.3, 4997.65));
    }

    /// The price per 100 is 100.005, a tie, or just below one. Dividing by the notional before multiplying, or working
    /// in doubles, gets one of them wrong.
    @ParameterizedTest(name = "notional {0}, price {1}")
    @CsvSource({"1000000, 1000050, 100.01", "1000000, 1000049.999999996, 100.00", "300, 300.015, 100.01",
            "300, 300.0149999, 100.00"})
    @DisplayName("a tie is a tie in decimals, and what is just below it is not")
    void ties(final double notional, final double price, final double rounded) {
        assertThat(settle(bond(notional).build(), price, 100.0).price()).isEqualTo(rounded);
    }

    /// Settled on the day interest starts, so the money is the price times the unit: 99.9 x 37,123.05 is 3,708,592.695.
    @ParameterizedTest(name = "a unit of {0} at {1}")
    @CsvSource({"37123.05, 99.9, 3708592.70", "37123.15, 99.9, 3708602.69", "37123.45, 100.3, 3723482.04",
            "39210.15, 98.1, 3846515.72", "8.5125, 99.6, 847.85"})
    @DisplayName("a price in a unit of account is settled at the unit's own value, in the tens of thousands too")
    void unitOfAccount(final double unit, final double price, final double money) {
        final Symbol<IndexPath> index = Symbol.of("TEST UF", IndexPath.class);
        final Bond bond = bond(100.0).setIndexation(IndexationTerms.builder().setIndex(index)
                .setReference(new UnitOfAccount()).setBase(new IndexBase.Level(1.0)).setRounding(IndexRounding.NONE)
                .setFloor(DeflationFloor.NONE).setUplift(UpliftPayment.AT_REDEMPTION).build())
                .setQuotation(Quotations.real(NominalSwitch.NONE)).build();
        final Analysis analysis = bond.analyze(Quote.ofPrice(price, START, bond.getMarket()),
                Set.of(Measures.PRICE, Measures.ACCRUED, Measures.PRESENT_VALUE),
                Scenario.of(index, DailyIndexPath.of(index, Map.of(START, unit))));

        assertThat(SettlementAmount.of(bond, analysis, 100.0).price()).isEqualTo(money);
    }

    @Test
    @DisplayName("a dirty price has its accrued interest in it")
    void dirtyPrice() {
        final Bond bond = bond(100.0).setPriceConvention(PriceConvention.DIRTY_PRICE).build();

        assertThat(settle(bond, 99.96, 1000.0)).isEqualTo(new SettlementAmount(99.96, 0.83, 999.6));
    }

    /// Quotes a price in units of two of the bond's currency.
    private record InPairs() implements Quotation {

        @Override
        public Optional<YieldView> view(final BondTerms terms, final LegCashflows cashflows) {
            return Optional.of((settleDate, scenario) -> YieldFlows.of(cashflows.schedule(),
                    cashflows.accruedInterest(settleDate, scenario)).withUnit(2.0));
        }
    }

    /// A price of 49.5625 is 99.125 in money, a tie.
    @ParameterizedTest
    @CsvSource({"CLEAN_PRICE, 49.5625, 99.13, 999.60", "DIRTY_PRICE, 49.5625, 99.13, 991.30",
            "CLEAN_PRICE, 0, 0, 8.30"})
    @DisplayName("a price quoted in another unit is settled in money")
    void anotherUnit(final String convention, final double price, final double money, final double amount) {
        final Bond bond = bond(100.0).setPriceConvention("CLEAN_PRICE".equals(convention)
                ? PriceConvention.CLEAN_PRICE : PriceConvention.DIRTY_PRICE).setQuotation(new InPairs()).build();

        assertThat(settle(bond, price, 1000.0)).isEqualTo(new SettlementAmount(money, 0.83, amount));
    }

    /// Quotes a price in an index ratio of twelve decimals, or in a third.
    private record InUnits(double unit) implements Quotation {

        @Override
        public Optional<YieldView> view(final BondTerms terms, final LegCashflows cashflows) {
            return Optional.of((settleDate, scenario) -> YieldFlows.of(cashflows.schedule(),
                    cashflows.accruedInterest(settleDate, scenario)).withUnit(unit));
        }
    }

    /// Three instalments of 300, one of them repaid by 15 March 2029, or one of the first two: with a third left,
    /// 99.015 is 33.005 in money, a tie, and what is a little less is below one. Two thirds of 99.0075 is 66.005. A
    /// repayment of 66.6666666667 leaves the decimal 0.333333333333, by which 99.015 is just below 33.005. One of 32.65
    /// leaves 0.6735, and 90 of it is 60.615, a tie; and one of 0.0123 leaves 0.999877 of 100, by which 5,000 is
    /// 4,999.385.
    @ParameterizedTest(name = "{0} repaid: {1} is {2}")
    @CsvSource({"66.66666666666667, 99.015, 33.01", "66.66666666666667, 99.0149999999988, 33.00",
            "33.333333333333336, 99.0075, 66.01", "66.6666666667, 99.015, 33.00", "32.65, 90.0, 60.62",
            "0.0123, 5000.0, 4999.39"})
    @DisplayName("a price for the notional outstanding is settled by the bond's own share of it")
    void outstandingShare(final double repaid, final double price, final double money) {
        final LocalDate date = LocalDate.of(2026, 1, 15);
        final Bond bond = bond(100.0).setQuotation(Quotations.OUTSTANDING).setPrincipal(new ScheduledPrincipal(
                List.of(new Repayment(date, repaid, 100.0), new Repayment(MATURITY, 100.0 - repaid, 100.0)))).build();
        final Analysis analysis = bond.analyze(Quote.ofPrice(price, LocalDate.of(2026, 3, 16), bond.getMarket()),
                Set.of(Measures.PRICE, Measures.ACCRUED, Measures.PRESENT_VALUE), Scenario.empty());

        assertThat(SettlementAmount.of(bond, analysis, 100.0).price()).isEqualTo(money);
    }

    /// Six instalments of which each leaves a sixth less, and level payments, whose shares are no fraction of a small
    /// denominator.
    @Test
    @DisplayName("equal instalments leave their fractions, and level payments what they are")
    void outstandingShareOfPatterns() {
        final Bond.Builder bond = bond(100.0).setCouponFrequency(Frequency.ANNUAL).setQuotation(Quotations.OUTSTANDING)
                .setMaturityDate(LocalDate.of(2031, 1, 15));
        final Bond equal = bond.copy().setPrincipal(new EqualInstalments(LocalDate.of(2026, 1, 15))).build();
        final LocalDate settle = LocalDate.of(2030, 3, 15);
        final Analysis tie = equal.analyze(Quote.ofPrice(99.03, settle, equal.getMarket()),
                Set.of(Measures.PRICE, Measures.ACCRUED, Measures.PRESENT_VALUE), Scenario.empty());
        // A sixth of 99.03 is 16.505.
        assertThat(SettlementAmount.of(equal, tie, 100.0).price()).isEqualTo(16.51);

        // The payment is 100 x 0.05/(1 - 1.05^-6) = 19.7017468, and 18.7635684 is left of it after the fifth.
        final Bond level = bond.setPrincipal(new LevelPayments()).build();
        final Analysis par = level.analyze(Quote.ofPrice(100.0, settle, level.getMarket()),
                Set.of(Measures.PRICE, Measures.ACCRUED, Measures.PRESENT_VALUE), Scenario.empty());
        assertThat(SettlementAmount.of(level, par, 100.0).price()).isEqualTo(18.76);
    }

    /// With half outstanding, 0.499999999999 of 100.01 is just below 50.005, which half of it is.
    @Test
    @DisplayName("a unit of the caller's own that is near the share outstanding is not taken for it")
    void unitNearTheShare() {
        final Bond bond = bond(100.0).setQuotation(new InUnits(0.499999999999)).setPrincipal(new ScheduledPrincipal(
                List.of(Repayment.atPar(LocalDate.of(2026, 1, 15), 50.0), Repayment.atPar(MATURITY, 50.0)))).build();
        final LocalDate settle = LocalDate.of(2026, 3, 16);

        assertThat(SettlementAmount.of(bond, pricedOn(bond, settle), 100.0).price()).isEqualTo(50.0);
        for (final Quotation quotation : List.of(Quotations.OUTSTANDING, Quotations.toStatedMaturity())) {
            final Bond outstanding = bond.toBuilder().setQuotation(quotation).build();
            assertThat(SettlementAmount.of(outstanding, pricedOn(outstanding, settle), 100.0).price())
                    .isEqualTo(50.01);
        }
    }

    private static Analysis pricedOn(final Bond bond, final LocalDate settle) {
        return bond.analyze(Quote.ofPrice(100.01, settle, bond.getMarket()),
                Set.of(Measures.PRICE, Measures.ACCRUED, Measures.PRESENT_VALUE), Scenario.empty());
    }

    /// With nothing repaid a unit of 0.333333333333 is that decimal, and not a third.
    @Test
    @DisplayName("a unit that is no share of the bond is a decimal")
    void decimalUnit() {
        final Bond bond = bond(100.0).setQuotation(new InUnits(0.333333333333)).build();

        assertThat(settle(bond, 99.015, 100.0).price()).isEqualTo(33.0);
        // One of more decimals than twelve is the ratio of the measures.
        assertThat(settle(bond.toBuilder().setQuotation(new InUnits(1.0 / 7.0)).build(), 98.0, 100.0).price())
                .isEqualTo(14.0);
    }

    @Test
    @DisplayName("a market with no rounding is refused by name, unless the caller gives one")
    void marketWithout() {
        final Bond bond = bond(100.0).setMarket(Markets.US_MUNICIPAL_BOND_MARKET).build();
        final Analysis analysis = priced(bond, 99.0);

        assertThatIllegalArgumentException().isThrownBy(() -> SettlementAmount.of(bond, analysis, 1000.0))
                .withMessageStartingWith("market").withMessageContaining("settlement rounding");
        assertThat(SettlementAmount.of(bond, analysis, 1000.0, TO_CENTS).price()).isEqualTo(99.0);
    }

    @Test
    @DisplayName("a rounding that truncates first rounds what is left")
    void truncates() {
        final SettlementRounding truncated = new SettlementRounding(new Rounding(OptionalInt.of(3), OptionalInt.of(2),
                RoundingMode.HALF_UP), Rounding.NONE, Rounding.halfUp(0), 100.0);
        final Bond bond = bond(100.0).build();

        assertThat(SettlementAmount.of(bond, priced(bond, 99.1249), 100.0, truncated).price()).isEqualTo(99.12);
        assertThat(SettlementAmount.of(bond, priced(bond, 99.1259), 100.0, truncated).price()).isEqualTo(99.13);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY})
    @DisplayName("a face amount that is not positive and finite is refused")
    void faceAmount(final double faceAmount) {
        final Bond bond = bond(100.0).build();
        final Analysis analysis = priced(bond, 99.0);

        assertThatIllegalArgumentException().isThrownBy(() -> SettlementAmount.of(bond, analysis, faceAmount))
                .withMessageStartingWith("faceAmount");
    }

    @Test
    @DisplayName("an analysis without the accrued interest is refused")
    void missingMeasure() {
        final Bond bond = bond(100.0).build();
        final Analysis analysis = bond.analyze(Quote.ofPrice(99.0, SETTLE, bond.getMarket()),
                Set.of(Measures.PRICE), Scenario.empty());

        assertThatIllegalArgumentException().isThrownBy(() -> SettlementAmount.of(bond, analysis, 100.0))
                .withMessageStartingWith("measure");
    }

    /// Quotes a price in the bond's own currency, through a view.
    private record InOnes() implements Quotation {

        @Override
        public Optional<YieldView> view(final BondTerms terms, final LegCashflows cashflows) {
            return Optional.of((settleDate, scenario) -> YieldFlows.of(cashflows.schedule(),
                    cashflows.accruedInterest(settleDate, scenario)));
        }
    }

    /// 60 days at 300% have accrued 50, beside which a price of 0.0025 keeps few digits in doubles. It is a tie.
    @Test
    @DisplayName("a price that is small beside the accrued interest is still a tie")
    void tieBesideLargeAccrued() {
        final SettlementRounding toThousandths = new SettlementRounding(Rounding.halfUp(3), Rounding.halfUp(2),
                Rounding.halfUp(3), 100.0);
        final Bond bond = bond(100.0).setCouponRate(3.0).setQuotation(new InOnes()).build();

        assertThat(SettlementAmount.of(bond, priced(bond, 0.0025), 100.0, toThousandths))
                .isEqualTo(new SettlementAmount(0.003, 50.0, 50.003));
    }

    @Test
    @DisplayName("a null argument is refused as one, in a market with no rounding too")
    void nullArguments() {
        final Bond bond = bond(100.0).setMarket(Markets.US_MUNICIPAL_BOND_MARKET).build();
        final Analysis analysis = priced(bond, 99.0);

        assertThatNullPointerException().isThrownBy(() -> SettlementAmount.of(bond, null, 1000.0))
                .withMessage("analysis");
        assertThatNullPointerException().isThrownBy(() -> SettlementAmount.of(null, analysis, 1000.0))
                .withMessage("bond");
    }
}
