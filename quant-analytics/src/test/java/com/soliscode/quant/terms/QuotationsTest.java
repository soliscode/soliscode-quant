/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// The two quotations that take a formula of their own, through bonds (F-002 requirement R-30):
/// - Canada: the Investment Industry Association of Canada's *Canadian Conventions in Fixed Income Markets*, release
///   1.3, whose 5% bond has a coupon on 1 August 2005. It gives the accrued interest, to four decimals. The prices are
///   its formulas worked apart from this library;
/// - Japan: Japannext's *Trading Rules (Bonds)*, 2.01, whose formula each test works.
@DisplayName("Quotations by a formula of the market's own")
class QuotationsTest {

    private static final double PUBLISHED = 5e-5;
    private static final double WORKED = 1e-7;

    private static final Quotation CANADA = Quotations.formulaAccrual(DayCounts.ACTUAL_ACTUAL_ICMA,
            DayCounts.ACTUAL_365_FIXED);
    private static final Quotation JAPAN = Quotations.simpleYield(DayCounts.NL_365, DayCounts.ACTUAL_365_FIXED);

    private static final LocalDate START = LocalDate.of(2025, 9, 20);
    private static final LocalDate MATURITY = LocalDate.of(2031, 9, 20);

    /// A market that settles on the trade date, and prices and accrues as Canada's does.
    private static final BondMarket CANADIAN = new BondMarket.Builder(Markets.DEFAULT_BOND_MARKET)
            .setDefaultCalendar(Calendars.WEEKENDS_ONLY).setDefaultSettlementDateOffset(0)
            .setDefaultCouponRateBasis(new InterestRateBasis(DayCounts.ACTUAL_ACTUAL_ICMA,
                    CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL))
            .setMarketConvention(MarketConvention.builder()
                    .setDiscountTime(MarketConvention.DiscountTime.COUPON_PERIODS)
                    .setAccrualDayCount(DayCounts.ACTUAL_365_CANADIAN)
                    .setFinalPeriodDayCount(DayCounts.ACTUAL_365_FIXED)
                    .setFinalPeriodCompounding(CompoundingMethod.SIMPLE).build())
            .build();

    private static final BondMarket SAME_DAY = new BondMarket.Builder(Markets.DEFAULT_BOND_MARKET)
            .setDefaultCalendar(Calendars.WEEKENDS_ONLY).setDefaultSettlementDateOffset(0).build();

    private static Bond canada(final LocalDate maturity) {
        return Bond.builder().setMarket(CANADIAN).setFirstSettleDate(LocalDate.of(2005, 8, 1))
                .setMaturityDate(maturity).setCouponRate(0.05).setQuotation(CANADA).build();
    }

    private static Bond.Builder japan() {
        return Bond.builder().setMarket(SAME_DAY).setFirstSettleDate(START).setMaturityDate(MATURITY)
                .setCouponRate(0.015).setQuotation(JAPAN);
    }

    private static Analysis fromYield(final Bond bond, final double yield, final LocalDate settle) {
        return bond.analyze(Quote.ofYield(yield, settle, bond.getMarket()),
                Set.of(Measures.PRICE, Measures.ACCRUED, Measures.PRESENT_VALUE), Scenario.empty());
    }

    private static void refused(final Executable build, final String name) {
        assertThat(assertThrows(IllegalArgumentException.class, build).getMessage()).startsWith(name);
    }

    @ParameterizedTest(name = "settled {0}")
    @CsvSource({"2005-12-01, 1.6712, 104.21470132", "2006-01-31, 2.4863, 104.08323535"})
    @DisplayName("Canada: the buyer pays accrued interest on Actual/365, and the formula takes it off on another")
    void canada(final LocalDate settle, final double accrued, final double price) {
        final Bond bond = canada(LocalDate.of(2010, 8, 1));
        final Analysis analysis = fromYield(bond, 0.04, settle);

        assertThat(analysis.getDouble(Measures.ACCRUED)).isCloseTo(accrued, within(PUBLISHED));
        assertThat(analysis.getDouble(Measures.PRICE)).isCloseTo(price, within(WORKED));
        assertThat(analysis.getDouble(Measures.PRESENT_VALUE)).isCloseTo(price + accrued, within(PUBLISHED));
        assertThat(bond.yieldFromPrice(settle, price)).isCloseTo(0.04, within(WORKED));
    }

    /// 102.5/(1 + 4% x 62/365) - 5 x 122/365.
    @Test
    @DisplayName("Canada: in the last period the formula takes accrued interest off on Actual/365")
    void canadaLastPeriod() {
        assertThat(canada(LocalDate.of(2006, 2, 1)).priceFromYield(0.04, LocalDate.of(2005, 12, 1)))
                .isCloseTo(100.13702880, within(WORKED));
    }

    /// The last period of the bond starts on 1 February 2010, a day it includes. From 1 February the formula accrues
    /// nothing on either day count, so the day after is what tells them apart: 5 x 1/365 is 0.01369863 and 2.5 x 1/181
    /// is 0.01381215. The bond pays 102.5 on 1 August 2010, 181 days on, 180 after the day after.
    @ParameterizedTest(name = "settled {0}")
    @CsvSource({"2010-02-01, 100.50639372", "2010-02-02, 100.50349643"})
    @DisplayName("Canada: the last period begins on the day its interest does")
    void canadaLastPeriodStart(final LocalDate settle, final double price) {
        assertThat(canada(LocalDate.of(2010, 8, 1)).priceFromYield(0.04, settle)).isCloseTo(price, within(WORKED));
    }

    /// A short first period from 2 May to 15 July 2025, 74 days of the 181 from 15 January. Its coupon is by the
    /// market's accrual, 5 x 74/365, whatever the formula accrues on. From the ex-coupon date of 5 July the formula
    /// takes off the interest less that coupon: on 10 July, 2.5 x 69/181 of interest by the regular count of the ICMA,
    /// and 5 x 69/365 on Actual/365. So the two clean prices differ by the difference of the two accruals, and by
    /// nothing of the coupon.
    @Test
    @DisplayName("Canada: a formula's accrual leaves the coupon of a short first period as the bond pays it")
    void canadaExCouponStub() {
        final LocalDate settle = LocalDate.of(2025, 7, 10);
        final Bond.Builder stub = Bond.builder().setMarket(CANADIAN).setCouponRate(0.05)
                .setCouponCompounding(CompoundingMethod.SIMPLE).setFirstSettleDate(LocalDate.of(2025, 5, 2))
                .setMaturityDate(LocalDate.of(2035, 1, 15)).setExCoupon(ExCouponRule.builder()
                        .setCount(10, ExCouponRule.DayKind.CALENDAR_DAYS)
                        .setAnchor(ExCouponRule.Anchor.SCHEDULED_DATE).setCalendar(Calendars.WEEKENDS_ONLY)
                        .setFirstWithout(ExCouponRule.FirstWithout.ON_DATE).build());
        final double icma = stub.copy().setQuotation(CANADA).build().priceFromYield(0.04, settle);
        final double actual = stub.setQuotation(Quotations.formulaAccrual(DayCounts.ACTUAL_365_FIXED,
                DayCounts.ACTUAL_365_FIXED)).build().priceFromYield(0.04, settle);

        assertThat(actual - icma).isCloseTo(2.5 * 69 / 181 - 5.0 * 69 / 365, within(1e-10));
    }

    /// One period, from 15 March to 15 July 2025, that pays the whole coupon from 15 January. Before the issue, on 3
    /// March, the coupon is already in its last period, so the interest taken off is 5 x 47/365 on either regular
    /// count.
    @Test
    @DisplayName("Canada: a full first coupon that is the last has the last period's count from where it accrues")
    void canadaFullFirstCouponIsLast() {
        final Leg leg = TestLegs.leg(LocalDate.of(2025, 3, 15), LocalDate.of(2025, 7, 15),
                TestLegs.fixed(0.05).setFirstCoupon(FirstCoupon.FULL).build(), TestLegs.months(6).build());
        final Bond.Builder bond = Bond.builder().setMarket(SAME_DAY).setLeg(leg);
        final LocalDate settle = LocalDate.of(2025, 3, 3);
        final double icma = bond.copy().setQuotation(CANADA).build().priceFromYield(0.04, settle);
        final double actual = bond.setQuotation(Quotations.formulaAccrual(DayCounts.ACTUAL_365_FIXED,
                DayCounts.ACTUAL_365_FIXED)).build().priceFromYield(0.04, settle);

        assertThat(icma).isEqualTo(actual);
    }

    /// (100 + 1.5 T)/(1 + 1% T), with T of 2,009/365 (29 February 2028 left out), 1 (a year to the day, by the same
    /// count), 243/365, and 244/365 (within a year 29 February counts).
    @ParameterizedTest(name = "due {1}, settled {0}")
    @CsvSource({"2026-03-20, 2031-09-20, 102.608481134280", "2027-09-20, 2028-09-20, 100.495049504950",
            "2031-01-20, 2031-09-20, 100.330675230656", "2028-01-20, 2028-09-20, 100.332026997605"})
    @DisplayName("Japan: the simple yield, on days without 29 February from a year up")
    void japan(final LocalDate settle, final LocalDate maturity, final double price) {
        final Bond bond = japan().setMaturityDate(maturity).build();

        assertThat(bond.priceFromYield(0.01, settle)).isCloseTo(price, within(1e-10));
        assertThat(bond.yieldFromPrice(settle, price)).isCloseTo(0.01, within(1e-10));
        final Analysis analysis = fromYield(bond, 0.01, settle);
        assertThat(analysis.getDouble(Measures.PRESENT_VALUE))
                .isCloseTo(price + analysis.getDouble(Measures.ACCRUED), within(1e-10));
        assertThat(analysis.getDouble(Measures.ACCRUED)).isEqualTo(bond.accruedInterest(settle));
    }

    /// 1,000 and no coupon, at 1% for one year: 1,000/1.01.
    @Test
    @DisplayName("Japan: a bond with no coupon, on its own notional")
    void japanWithoutCoupon() {
        final Bond bond = Bond.builder().setMarket(SAME_DAY).setFirstSettleDate(START).setMaturityDate(MATURITY)
                .setOriginalNotional(1000.0).setOfferingYield(0.01).setQuotation(JAPAN).build();

        assertThat(bond.priceFromYield(0.01, LocalDate.of(2030, 9, 20))).isCloseTo(990.09900990, within(WORKED));
    }

    @Test
    @DisplayName("a formula's accrual is refused where there is no fixed coupon to accrue")
    void formulaAccrualRefusals() {
        final Bond.Builder zero = Bond.builder().setFirstSettleDate(START).setMaturityDate(MATURITY)
                .setOfferingYield(0.04).setQuotation(CANADA);
        refused(zero::build, "coupons");
        refused(() -> zero.copy().setInterestAtMaturity(0.04).build(), "coupons");
        final BondTerms floating = FloatingLastCoupon.of(japan().setQuotation(Quotations.NOMINAL).build(), "index")
                .getTerms().toBuilder().setQuotation(CANADA).build();
        refused(() -> Bond.of(floating), "coupons");
    }

    @Test
    @DisplayName("a simple yield is refused for a bond with options, a dirty price or a coupon of another kind")
    void simpleYieldRefusals() {
        refused(() -> japan().addOption(new EmbeddedFullCallOption(100.0,
                new EuropeanOptionStyle(LocalDate.of(2029, 9, 20), 0), false)).build(), "options");
        refused(() -> japan().setPriceConvention(PriceConvention.DIRTY_PRICE).build(), "priceConvention");
        refused(() -> leg(new FloatingLastCoupon(TestLegs.fixed(0.015).build(), "index"), BulletPrincipal.AT_PAR),
                "coupons");
        refused(() -> leg(TestLegs.fixed(0.015).setRates(List.of(new RateStep(START, 0.015),
                new RateStep(LocalDate.of(2028, 9, 20), 0.02))).build(), BulletPrincipal.AT_PAR), "coupons");
        refused(() -> leg(new InterestAtMaturityTerms(0.015, TestLegs.ACT_360), BulletPrincipal.AT_PAR), "coupons");
    }

    @Test
    @DisplayName("a simple yield is refused for a bond not repaid once, at par and at its maturity")
    void simpleYieldOfOtherPrincipal() {
        final CouponTerms coupon = TestLegs.fixed(0.015).build();

        refused(() -> leg(coupon, new Repaid(List.of(new FullPrincipalPayment(MATURITY, 101.0, 100.0)))),
                "principal");
        refused(() -> leg(coupon, new Repaid(List.of(
                new PartialPrincipalPayment(LocalDate.of(2028, 9, 20), 40.0),
                new FullPrincipalPayment(MATURITY)))), "principal");
        refused(() -> leg(coupon, new Repaid(List.of(new FullPrincipalPayment(LocalDate.of(2028, 9, 20))))),
                "principal: a simple yield");
    }

    private static Bond leg(final CouponTerms coupon, final PrincipalTerms principal) {
        return Bond.builder().setMarket(SAME_DAY).setQuotation(JAPAN).setLeg(TestLegs.leg(START, MATURITY, coupon,
                TestLegs.months(6).build()).toBuilder().setPrincipal(principal)
                .build()).build();
    }

    private record Repaid(List<PrincipalPayment> given) implements PrincipalTerms {

        @Override
        public List<PrincipalPayment> payments(final PrincipalPeriods periods) {
            return given;
        }
    }
}
