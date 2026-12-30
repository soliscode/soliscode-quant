/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.Currency;
import java.util.List;
import java.util.Set;

import org.assertj.core.api.recursive.comparison.RecursiveComparisonConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.ConstantRatePath;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PricingTerms;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.terms.FloatingLastCoupon;
import com.soliscode.quant.terms.PrincipalPeriods;
import com.soliscode.quant.terms.PrincipalTerms;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.within;

/// The cash flows of an instrument in money, and `analyze`, which every instrument has from the interface. The amounts
/// are worked by hand, a fixed coupon's on 30/360.
@DisplayName("An instrument's cash flows in money")
class InstrumentCashflowsTest {

    private static final Currency USD = Currency.getInstance("USD");
    private static final double CENTS = 1e-9;

    /// 15 November 2025 and 15 November 2026 are a Saturday and a Sunday.
    private static final LocalDate START = LocalDate.of(2025, 5, 15);
    private static final LocalDate MATURITY = LocalDate.of(2026, 11, 15);

    private static Bond.Builder fixed() {
        return Bond.builder().setHolidayCalendar(Calendars.WEEKENDS_ONLY).setFirstSettleDate(START)
                .setMaturityDate(MATURITY).setCouponRate(0.06).setOriginalNotional(1000.0)
                .setCouponDayCount(DayCounts.THIRTY_360_ISDA).setDateAdjustment(DateAdjustments.FOLLOWING);
    }

    /// Repays 40% of the notional at the second coupon and the rest at the maturity.
    private record InTwoParts() implements PrincipalTerms {

        @Override
        public List<PrincipalPayment> payments(final PrincipalPeriods periods) {
            final LocalDate middle = LocalDate.of(2026, 5, 15);
            return List.of(new PartialPrincipalPayment(periods.paymentDate(middle), periods.scheduledDate(middle),
                            400.0, 400.0),
                    new FullPrincipalPayment(periods.redemptionPaymentDate(), periods.redemptionDate()));
        }
    }

    private static InstrumentCashflow flow(final LocalDate paid, final LocalDate due, final double amount,
            final CashflowKind kind) {
        return new InstrumentCashflow(paid, due, amount, USD, kind, 0, true);
    }

    private static void assertFlows(final List<InstrumentCashflow> actual, final InstrumentCashflow... expected) {
        assertThat(actual).usingRecursiveFieldByFieldElementComparator(
                RecursiveComparisonConfiguration.builder()
                        .withEqualsForType((a, b) -> Math.abs(a - b) <= CENTS, Double.class).build())
                .containsExactly(expected);
    }

    @Test
    @DisplayName("a bond pays its coupons on business days and its notional at the end")
    void fixedBond() {
        assertFlows(fixed().build().cashflows(Scenario.empty()),
                flow(LocalDate.of(2025, 11, 17), LocalDate.of(2025, 11, 15), 30.0, CashflowKind.INTEREST),
                flow(LocalDate.of(2026, 5, 15), LocalDate.of(2026, 5, 15), 30.0, CashflowKind.INTEREST),
                flow(LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 15), 30.0, CashflowKind.INTEREST),
                flow(LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 15), 1000.0, CashflowKind.PRINCIPAL));
        assertThatNullPointerException().isThrownBy(() -> fixed().build().cashflows(null))
                .withMessage("scenario");
    }

    @Test
    @DisplayName("after a part of the notional is repaid, interest is on what is left")
    void amortizingBond() {
        final Bond bullet = fixed().build();
        final Bond bond = Bond.of(bullet.getTerms().toBuilder().setLeg(bullet.getTerms().leg().toBuilder()
                .setPrincipal(new InTwoParts()).build()).build());

        assertFlows(bond.cashflows(Scenario.empty()),
                flow(LocalDate.of(2025, 11, 17), LocalDate.of(2025, 11, 15), 30.0, CashflowKind.INTEREST),
                flow(LocalDate.of(2026, 5, 15), LocalDate.of(2026, 5, 15), 30.0, CashflowKind.INTEREST),
                flow(LocalDate.of(2026, 5, 15), LocalDate.of(2026, 5, 15), 400.0, CashflowKind.PRINCIPAL),
                flow(LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 15), 18.0, CashflowKind.INTEREST),
                flow(LocalDate.of(2026, 11, 16), LocalDate.of(2026, 11, 15), 600.0, CashflowKind.PRINCIPAL));
    }

    /// The last coupon is the index's 4% plus 1%, compounded each half-year over 184 days of 365 (Actual/Actual ISDA):
    /// 1,000 x (1.025^(2 x 184/365) - 1) = 25.208048.
    @Test
    @DisplayName("a coupon on an index is projected from the scenario, and is not certain")
    void floatingCoupon() {
        final Bond bond = FloatingLastCoupon.of(fixed().build(), "index");
        final Scenario scenario = Scenario.of(Symbol.of("index", RatePath.class),
                new ConstantRatePath(0.04, InterestRateBases.DEFAULT, 0.5));

        final List<InstrumentCashflow> flows = bond.cashflows(scenario);
        assertThat(flows).extracting(InstrumentCashflow::certain).containsExactly(true, true, false, true);
        assertThat(flows.get(2).amount()).isCloseTo(25.208048, within(5e-7));
        assertThatExceptionOfType(MissingFactorException.class).isThrownBy(() -> bond.cashflows(Scenario.empty()));
    }

    @Test
    @DisplayName("a leg given in another currency than the market's keeps its own, in the flows and the analysis")
    void currencyOfTheLeg() {
        final Currency eur = Currency.getInstance("EUR");
        final Bond bond = Bond.builder().setLeg(fixed().build().getTerms().leg().toBuilder().setCurrency(eur).build())
                .build();

        assertThat(bond.getMarket().getCurrency()).isEqualTo(USD);
        assertThat(bond.cashflows(Scenario.empty())).extracting(InstrumentCashflow::currency).containsOnly(eur);
        assertThat(bond.analyze(Quote.ofPrice(1010.0, LocalDate.of(2026, 1, 15), bond.getMarket()),
                Set.of(Measures.YIELD), Scenario.empty()).getCurrency()).isEqualTo(eur);
    }

    @Test
    @DisplayName("a zero pays its notional once")
    void zero() {
        final Bond zero = Bond.builder().setFirstSettleDate(START).setMaturityDate(MATURITY).setOfferingYield(0.04)
                .build();

        assertFlows(zero.cashflows(Scenario.empty()), flow(MATURITY, MATURITY, 100.0, CashflowKind.PRINCIPAL));
    }

    @Test
    @DisplayName("a caller's own instrument has both methods from the interface")
    void ownInstrument() {
        final Bond bond = fixed().build();
        final Wrapped own = new Wrapped(bond);
        final Quote quote = Quote.ofPrice(1010.0, LocalDate.of(2026, 1, 15), Markets.DEFAULT_BOND_MARKET);
        final Set<Measure<?>> measures = Set.of(Measures.YIELD, Measures.ACCRUED, Measures.PRESENT_VALUE);

        assertThat(own.cashflows(Scenario.empty())).isEqualTo(bond.cashflows(Scenario.empty()));
        final Analysis analysis = own.analyze(quote, measures, Scenario.empty());
        final Analysis expected = bond.analyze(quote, measures, Scenario.empty());
        assertThat(analysis.getDouble(Measures.YIELD)).isEqualTo(expected.getDouble(Measures.YIELD));
        assertThat(analysis.getDouble(Measures.PRESENT_VALUE)).isEqualTo(expected.getDouble(Measures.PRESENT_VALUE));
    }

    /// An instrument that says only what the interface leaves to it.
    private record Wrapped(Bond bond) implements Instrument<BondMarket> {

        @Override
        public BondMarket getMarket() {
            return bond.getMarket();
        }

        @Override
        public Calendar getCalendar() {
            return bond.getCalendar();
        }

        @Override
        public LocalDate settleDate(final LocalDate tradeDate) {
            return bond.settleDate(tradeDate);
        }

        @Override
        public PricingTerms getPricingTerms() {
            return bond.getPricingTerms();
        }

        @Override
        public double presentValue(final LocalDate tradeDate, final Scenario scenario) {
            return bond.presentValue(tradeDate, scenario);
        }

        @Override
        public double presentValueFromQuote(final Quote quote, final Scenario scenario) {
            return bond.presentValueFromQuote(quote, scenario);
        }
    }

    @Test
    @DisplayName("a cash flow's leg is numbered from 0")
    void legNumber() {
        assertThatIllegalArgumentException().isThrownBy(
                () -> new InstrumentCashflow(START, START, 1.0, USD, CashflowKind.INTEREST, -1, true))
                .withMessageStartingWith("leg");
    }
}
