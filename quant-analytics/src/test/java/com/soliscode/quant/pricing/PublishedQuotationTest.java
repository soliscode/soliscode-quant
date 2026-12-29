/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.DayPeriodCompounding;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.CouponPeriodDayCount;
import com.soliscode.quant.time.daycount.DayCount;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// The published examples of three markets, each quoted through a [YieldView] written here over raw cash flows (F-002
/// requirements R-30, R-31 and R-34; `sources.md` has the documents):
/// - Mexico: Banco de México's technical descriptions of the Bonos M and the Udibonos, priced per 100 to five
///   decimals;
/// - Peru: a sovereign bond of 5.40% due 12 August 2034 at an annual effective yield of 6.3529%, priced per 100 to
///   four decimals;
/// - Canada: the IIAC's *Canadian Conventions in Fixed Income Markets*, release 1.3, whose accrued interest in money is
///   on actual/365 and whose price formula takes it on actual/actual.
///
/// The tolerance is half a unit of the last published decimal. A figure to more decimals is the published formula
/// worked apart from this library, to 1e-7.
@DisplayName("Published prices through a yield view")
class PublishedQuotationTest {

    private static final double FIVE_DECIMALS = 5e-6;
    private static final double FOUR_DECIMALS = 5e-5;
    private static final double WORKED = 1e-7;
    private static final FixedRate UNUSED = new FixedRate(0.0, new InterestRateBasis(DayCounts.ACTUAL_360,
            CompoundingMethod.SIMPLE, Frequency.SEMIANNUAL));

    /// A market that settles on the trade date, so that a quote's trade date is its settlement date.
    private static final BondMarket SAME_DAY = new BondMarket.Builder(Markets.DEFAULT_BOND_MARKET)
            .setDefaultCalendar(Calendars.WEEKENDS_ONLY).setDefaultSettlementDateOffset(0).build();

    private static FixedRate rate(final double annualRate, final DayCount dayCount) {
        return new FixedRate(annualRate, UNUSED.getBasis().withDayCount(dayCount));
    }

    private static CashflowSchedule bond(final List<LocalDate> dates, final FixedRate rate, final DayCount accrual,
            final double notional) {
        final List<Cashflow> flows = new ArrayList<>();
        for (int i = 1; i < dates.size(); i++) {
            flows.add(new FixedCoupon(rate, dates.get(i - 1), dates.get(i), accrual));
        }
        flows.add(new FullPrincipalPayment(dates.getLast()));
        return CashflowSchedule.of(flows, notional);
    }

    private static List<LocalDate> semiannual(final LocalDate first, final LocalDate last) {
        return first.datesUntil(last.plusDays(1), java.time.Period.ofMonths(6)).toList();
    }

    /// The dates of 182-day coupons, the first of them `elapsed` days before settlement.
    private static List<LocalDate> every182Days(final LocalDate settle, final int elapsed, final int coupons) {
        final List<LocalDate> dates = new ArrayList<>();
        for (int k = 0; k <= coupons; k++) {
            dates.add(settle.minusDays(elapsed).plusDays(182L * k));
        }
        return dates;
    }

    private static Analysis analyze(final CashflowInstrument instrument, final Quote quote) {
        return PricingEngine.of(PricingContext.builder(Scenario.empty()).build()).analyze(instrument, quote,
                Measures.PRICE, Measures.PRESENT_VALUE, Measures.ACCRUED, Measures.YIELD);
    }

    private static void assertPriced(final CashflowInstrument instrument, final LocalDate settle, final double yield,
            final double clean, final double tolerance) {
        final Analysis fromYield = analyze(instrument, Quote.ofYield(yield, settle, SAME_DAY));
        assertThat(fromYield.getDouble(Measures.PRICE)).isCloseTo(clean, within(tolerance));
        final Analysis fromPrice = analyze(instrument, Quote.ofPrice(clean, settle, SAME_DAY));
        // A price per 100 moves by more than the yield does, so the price's tolerance bounds the yield's.
        assertThat(fromPrice.getDouble(Measures.YIELD)).isCloseTo(yield, within(tolerance));
        final PreparedInstrument prepared = PricingEngine.of(PricingContext.builder(Scenario.empty()).build())
                .prepare(instrument, settle, settle);
        assertThat(prepared.priceFromYield(yield)).isCloseTo(clean, within(tolerance));
        assertThat(prepared.yieldFromPrice(clean)).isCloseTo(yield, within(tolerance));
    }

    @Test
    @DisplayName("Mexico: a Bono M of 7% with 1,036 days left, at 8%, is 97.45968")
    void bonosM() {
        final LocalDate settle = LocalDate.of(2026, 3, 11);
        final InterestRateBasis basis = new InterestRateBasis(DayCounts.ACTUAL_364, new DayPeriodCompounding(182, 360),
                Frequency.SEMIANNUAL);
        final CashflowSchedule flows = bond(every182Days(settle, 56, 6), rate(0.07, DayCounts.ACTUAL_360),
                DayCounts.ACTUAL_360, 100.0);
        assertThat(flows.maxDate()).contains(settle.plusDays(1_036));
        final CashflowInstrument bono = CashflowInstrument.builder(flows, SAME_DAY, basis, PriceConvention.CLEAN_PRICE)
                .setYieldView((date, scenario) -> YieldFlows.of(flows, 100.0 * 0.07 * 56 / 360)).build();

        assertPriced(bono, settle, 0.08, 97.45968, FIVE_DECIMALS);
        final Analysis analysis = analyze(bono, Quote.ofYield(0.08, settle, SAME_DAY));
        assertThat(analysis.getDouble(Measures.PRESENT_VALUE)).isCloseTo(98.54857, within(FIVE_DECIMALS));
        assertThat(analysis.getDouble(Measures.ACCRUED)).isCloseTo(1.08889, within(FIVE_DECIMALS));
    }

    @Test
    @DisplayName("Mexico: a Udibono of 8% settled on 8 February 2001, at a real 8.25%, is 98.30596 UDIs")
    void udibonos() {
        final LocalDate settle = LocalDate.of(2001, 2, 8);
        final InterestRateBasis basis = new InterestRateBasis(DayCounts.ACTUAL_364, new DayPeriodCompounding(182, 360),
                Frequency.SEMIANNUAL);
        final List<LocalDate> dates = every182Days(settle, 21, 20);
        assertThat(dates.getFirst()).isEqualTo(LocalDate.of(2001, 1, 18));
        // A value of the UDI chosen for the test: the published example is in UDIs, whatever one is worth.
        final double udi = 2.5;
        final CashflowSchedule inUdis = bond(dates, rate(0.08, DayCounts.ACTUAL_360), DayCounts.ACTUAL_360, 100.0);
        final CashflowSchedule inPesos = bond(dates, rate(0.08, DayCounts.ACTUAL_360), DayCounts.ACTUAL_360,
                100.0 * udi);
        final CashflowInstrument udibono = CashflowInstrument.builder(inPesos, SAME_DAY, basis,
                PriceConvention.CLEAN_PRICE)
                .setYieldView((date, scenario) -> YieldFlows.of(inUdis, 100.0 * 0.08 * 21 / 360).withUnit(udi))
                .build();

        assertPriced(udibono, settle, 0.0825, 98.30596, FIVE_DECIMALS);
        final Analysis analysis = analyze(udibono, Quote.ofYield(0.0825, settle, SAME_DAY));
        assertThat(analysis.getDouble(Measures.ACCRUED)).isCloseTo(0.46666667 * udi, within(WORKED));
        assertThat(analysis.getDouble(Measures.PRESENT_VALUE)).isCloseTo(98.77262877 * udi, within(WORKED));
    }

    @Test
    @DisplayName("Peru: the 5.40% of 2034 settled on 30 September 2026, at 6.3529%, is 94.1947")
    void peru() {
        final LocalDate settle = LocalDate.of(2026, 9, 30);
        final CashflowSchedule flows = bond(semiannual(LocalDate.of(2026, 2, 12), LocalDate.of(2034, 8, 12)),
                rate(0.054, DayCounts.THIRTY_360_ISDA), DayCounts.THIRTY_360_ISDA, 100.0);
        // The yield is an annual effective rate on actual/360, which the view gives; the terms' own basis is another.
        final InterestRateBasis effective = new InterestRateBasis(DayCounts.ACTUAL_360, CompoundingMethod.PERIODIC,
                Frequency.ANNUAL);
        final CashflowInstrument soberano = CashflowInstrument.builder(flows, SAME_DAY, UNUSED.getBasis(),
                PriceConvention.CLEAN_PRICE)
                .setYieldView((date, scenario) -> YieldFlows.of(flows, 2.7 * 49 / 184).withBasis(effective)).build();

        assertPriced(soberano, settle, 0.063529, 94.1947, FOUR_DECIMALS);
        assertThat(analyze(soberano, Quote.ofYield(0.063529, settle, SAME_DAY)).getDouble(Measures.PRICE))
                .isCloseTo(94.19472937, within(WORKED));
    }

    /// The IIAC's 5% bond with a coupon on 1 August 2005: the accrued interest is the paper's, to four decimals, and
    /// the price of a maturity of 1 August 2010 at 4% its formula's, whose accrued interest is on actual/actual.
    @ParameterizedTest(name = "settled {0}")
    @CsvSource({"2005-12-01, 122, 1.6712, 104.21470132", "2006-01-31, 183, 2.4863, 104.08323535"})
    @DisplayName("Canada: accrued interest in money on actual/365, and in the price on actual/actual")
    void canada(final LocalDate settle, final int days, final double accrued, final double price) {
        final CashflowInstrument canada = canada(LocalDate.of(2010, 8, 1), 2.5 * days / 184);
        assertPriced(canada, settle, 0.04, price, WORKED);
        final Analysis analysis = analyze(canada, Quote.ofYield(0.04, settle, SAME_DAY));
        assertThat(analysis.getDouble(Measures.ACCRUED)).isCloseTo(accrued, within(FOUR_DECIMALS));
        assertThat(analysis.getDouble(Measures.PRESENT_VALUE)).isCloseTo(price + accrued, within(FOUR_DECIMALS));
    }

    @Test
    @DisplayName("Canada: in the last period simple interest and accrued interest are both on actual/365")
    void canadaLastPeriod() {
        // 102.5/(1 + 0.04 × 62/365) − 5 × 122/365.
        assertPriced(canada(LocalDate.of(2006, 2, 1), 5.0 * 122 / 365), LocalDate.of(2005, 12, 1), 0.04, 100.13702880,
                WORKED);
    }

    private static CashflowInstrument canada(final LocalDate maturity, final double formulaAccrued) {
        final LocalDate lastCoupon = LocalDate.of(2005, 8, 1);
        final CashflowSchedule flows = bond(semiannual(lastCoupon, maturity), rate(0.05, DayCounts.THIRTY_360_ISDA),
                DayCounts.ACTUAL_365_CANADIAN, 100.0);
        final InterestRateBasis finalPeriod = new InterestRateBasis(DayCounts.ACTUAL_365_FIXED,
                CompoundingMethod.SIMPLE, Frequency.SEMIANNUAL);
        final InterestRateBasis basis = new InterestRateBasis(new CouponPeriodDayCount(lastCoupon, 6, 1,
                DayCounts.ACTUAL_ACTUAL_ICMA, CouponPeriodDayCount.PeriodLength.COUNTED), CompoundingMethod.PERIODIC,
                Frequency.SEMIANNUAL, finalPeriod);
        return CashflowInstrument.builder(flows, SAME_DAY, basis, PriceConvention.CLEAN_PRICE)
                .setYieldView((date, scenario) -> YieldFlows.of(flows, formulaAccrued)).build();
    }
}
