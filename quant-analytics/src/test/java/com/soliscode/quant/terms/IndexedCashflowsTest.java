/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.calc.CashflowCalculations;
import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.cashflows.PrincipalPayment;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.instrument.CashflowKind;
import com.soliscode.quant.instrument.InstrumentCashflow;
import com.soliscode.quant.market.Rounding;
import com.soliscode.quant.model.ConstantRatePath;
import com.soliscode.quant.model.DailyIndexPath;
import com.soliscode.quant.model.PublishedIndexPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.YieldFlows;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

/// The cash flows and the accrued interest of an index-linked leg (F-002 requirements R-22 and R-25 to R-27). The
/// amounts are the ratio of the index, worked by hand, times the real ones, and for the BTP Italia the Ministry of
/// Economy and Finance's sheet of 2012 (`sources.md` part A section 1.6).
@DisplayName("An index-linked leg")
class IndexedCashflowsTest {

    private static final double EXACT = 1e-10;
    private static final double PRINTED = 5e-3;
    private static final LocalDate START = LocalDate.of(2025, 2, 15);
    private static final LocalDate MATURITY = LocalDate.of(2026, 2, 15);
    private static final LocalDate ITALY = LocalDate.of(2012, 3, 1);
    private static final ExCouponRule FIVE_DAYS = ExCouponRule.builder()
            .setCount(5, ExCouponRule.DayKind.CALENDAR_DAYS).setAnchor(ExCouponRule.Anchor.SCHEDULED_DATE)
            .setCalendar(Calendars.NONE).setFirstWithout(ExCouponRule.FirstWithout.ON_DATE).build();

    /// 4% a year, paid in August and on 15 February 2026, a Sunday, the first coupon on Friday 15 August.
    private static Leg.Builder leg(final LocalDate start, final LocalDate maturity) {
        return TestLegs.leg(start, maturity).addCoupons(new CouponSegment(start, TestLegs.fixed(0.04).build(),
                TestLegs.months(6).build()));
    }

    private static double amount(final Cashflow cashflow, final Scenario scenario) {
        return cashflow.getCashAmount(scenario, 100.0);
    }

    private static Cashflow coupon(final LegCashflows cashflows, final int number) {
        return TestLegs.interest(cashflows).get(number);
    }

    @Test
    @DisplayName("pays each coupon and its principal times the ratio of the day")
    void ratios() {
        final LegCashflows cashflows = CashflowGenerator.generate(leg(START, MATURITY).setIndexation(
                Linkers.indexation(new MonthReference(3), new IndexBase.Level(100.0)).build()).build());
        final Scenario scenario = Scenario.of(Linkers.INDEX, PublishedIndexPath.of(Linkers.INDEX,
                Map.of(YearMonth.of(2025, 5), 102.0, YearMonth.of(2025, 11), 105.0)));

        assertThat(amount(coupon(cashflows, 0), scenario)).isCloseTo(2.04, within(EXACT));
        assertThat(amount(coupon(cashflows, 1), scenario)).isCloseTo(2.1, within(EXACT));
        assertThat(amount(TestLegs.principal(cashflows), scenario)).isCloseTo(105.0, within(EXACT));
        assertThat(TestLegs.principal(cashflows).getNotionalAmount(scenario, 100.0)).isEqualTo(100.0);
        assertThat(cashflows.schedule().stream()).allSatisfy(cashflow -> {
            assertThat(cashflow.isCertain()).isFalse();
            assertThat(cashflow.isLimited()).isFalse();
            assertThat(cashflow.getScenarioSymbols()).containsExactly(Linkers.INDEX);
        });
        assertThat(cashflows.indexed().orElseThrow().realCashflows().stream().map(Cashflow::isCertain))
                .containsOnly(true);
    }

    @Test
    @DisplayName("takes the ratio of a coupon due on a Saturday on the Saturday, or on the Monday it is paid")
    void saturday() {
        final LocalDate saturday = LocalDate.of(2025, 11, 15);
        assertThat(saturday.getDayOfWeek()).isEqualTo(DayOfWeek.SATURDAY);
        final LocalDate start = LocalDate.of(2025, 5, 15);
        final IndexationTerms.Builder indexation = Linkers.indexation(Linkers.DAILY, new IndexBase.Level(100.0));
        // 130 for 1 November and 160 for 1 December: a point a day, so 144 on the 15th and 146 on the 17th.
        final Scenario scenario = Scenario.of(Linkers.INDEX, Linkers.monthly(YearMonth.of(2025, 8), 130.0, 160.0));
        final Leg.Builder leg = leg(start, LocalDate.of(2026, 11, 15));
        final Cashflow scheduled = coupon(CashflowGenerator.generate(leg.setIndexation(indexation.build()).build()),
                0);
        final Cashflow paid = coupon(CashflowGenerator.generate(leg.setIndexation(
                indexation.setIndexDate(IndexDate.PAYMENT).build()).build()), 0);

        assertThat(scheduled.getScheduledDate()).isEqualTo(saturday);
        assertThat(scheduled.getDate()).isEqualTo(saturday.plusDays(2));
        assertThat(amount(scheduled, scenario)).isCloseTo(2.0 * 1.44, within(EXACT));
        assertThat(paid.getDate()).isEqualTo(saturday.plusDays(2));
        assertThat(amount(paid, scenario)).isCloseTo(2.0 * 1.46, within(EXACT));
    }

    @Test
    @DisplayName("with a floor repays at least par, and its last coupon still falls")
    void principalFloor() {
        final LegCashflows cashflows = CashflowGenerator.generate(leg(START, MATURITY).setIndexation(
                Linkers.flat().toBuilder().setFloor(DeflationFloor.PRINCIPAL).build()).build());

        assertThat(amount(TestLegs.principal(cashflows), Linkers.at(90.0))).isEqualTo(100.0);
        assertThat(amount(coupon(cashflows, 1), Linkers.at(90.0))).isCloseTo(1.8, within(EXACT));
        assertThat(amount(TestLegs.principal(cashflows), Linkers.at(110.0))).isCloseTo(110.0, within(EXACT));
        assertThat(TestLegs.principal(cashflows).isLimited()).isTrue();
        assertThat(coupon(cashflows, 1).isLimited()).isFalse();
    }

    @Test
    @DisplayName("on a negative notional pays the negative of the amounts on the positive one")
    void negative() {
        final IndexationTerms floored = Linkers.flat().toBuilder().setFloor(DeflationFloor.PRINCIPAL).build();
        for (final double level : new double[] {90.0, 110.0}) {
            final LegCashflows received = CashflowGenerator.generate(leg(START, MATURITY).setIndexation(floored)
                    .build());
            final LegCashflows negative = CashflowGenerator.generate(leg(START, MATURITY).setNotional(-100.0)
                    .setIndexation(floored).build());
            for (int i = 0; i < received.schedule().size(); i++) {
                assertThat(negative.schedule().get(i).getCashAmount(Linkers.at(level), -100.0))
                        .isEqualTo(-amount(received.schedule().get(i), Linkers.at(level)));
            }
        }
    }

    /// 2% a year for four years from 1 March 2012, on 1,000 euros, with the sheet's index on each coupon date. The path
    /// has it three months before, and the index of January 2012 too.
    private static Bond btpItalia() {
        final Leg leg = TestLegs.leg(ITALY, ITALY.plusYears(4)).setNotional(1_000.0)
                .addCoupons(new CouponSegment(ITALY, TestLegs.fixed(0.02)
                        .setBasis(TestLegs.basis(DayCounts.ACTUAL_ACTUAL_ICMA)).build(), TestLegs.months(6).build()))
                .setIndexation(Linkers.indexation(Linkers.DAILY, new IndexBase.ReferenceDate(ITALY))
                        .setRounding(Linkers.TIPS_ROUNDING).setFloor(DeflationFloor.PRINCIPAL_AND_COUPONS_RATCHET)
                        .setUplift(UpliftPayment.WITH_COUPONS).build()).build();
        return Bond.builder().setMarket(Linkers.GILTS).setLeg(leg)
                .setQuotation(Quotations.real(NominalSwitch.NONE)).build();
    }

    private static Scenario italy(final double... onCouponDates) {
        final Map<YearMonth, Double> levels = new TreeMap<>(Map.of(YearMonth.of(2011, 12), 104.0,
                YearMonth.of(2012, 1), 104.4));
        for (int i = 0; i < onCouponDates.length; i++) {
            levels.put(YearMonth.of(2012, 6).plusMonths(6L * i), onCouponDates[i]);
        }
        return Scenario.of(Linkers.INDEX, PublishedIndexPath.of(Linkers.INDEX, levels));
    }

    private static double[] paid(final Scenario scenario, final int coupons) {
        return CashflowGenerator.generate(btpItalia().getTerms()).schedule().stream().filter(Cashflow::isInterest)
                .limit(coupons).mapToDouble(cashflow -> cashflow.getCashAmount(scenario, 1_000.0)).toArray();
    }

    @Test
    @DisplayName("is the Ministry's BTP Italia when prices rise: 16.80 and 23.50")
    void italyInflation() {
        assertThat(paid(italy(104.7, 106.1), 2)).containsExactly(new double[] {16.80, 23.50}, within(PRINTED));
    }

    @Test
    @DisplayName("is the Ministry's BTP Italia through deflation, its base the highest before: 10, 19.72, 10, 20.58")
    void italyDeflation() {
        final Scenario scenario = italy(103.6, 105.0, 104.7, 106.1);
        final IndexedLeg leg = CashflowGenerator.generate(btpItalia().getTerms()).indexed().orElseThrow();

        assertThat(paid(scenario, 4)).containsExactly(new double[] {10.00, 19.72, 10.00, 20.58}, within(PRINTED));
        // On the day itself the index has not passed its base of 104.0, so the next period starts below 1.
        assertThat(leg.settlementRatio(LocalDate.of(2012, 9, 1), scenario)).isEqualTo(0.99615);
        assertThat(leg.exerciseScale(LocalDate.of(2012, 9, 1), scenario)).isEqualTo(1.0);
        assertThat(leg.settlementRatio(LocalDate.of(2013, 3, 1), scenario)).isEqualTo(1.0);
    }

    @Test
    @DisplayName("is the Ministry's BTP Italia between coupons: 1.00012 and 1.00174")
    void italyRatios() {
        final IndexedLeg leg = CashflowGenerator.generate(btpItalia().getTerms()).indexed().orElseThrow();

        assertThat(leg.settlementRatio(LocalDate.of(2012, 3, 2), italy())).isEqualTo(1.00012);
        assertThat(leg.settlementRatio(LocalDate.of(2012, 3, 15), italy())).isEqualTo(1.00174);
    }

    @Test
    @DisplayName("is the Ministry's BTP Italia settled at par on 20 March 2014: 1.03 accrued, and 2.27 with the price")
    void italyAccrued() {
        // The index of January 2014 is the one that gives the sheet's ratio of 1.00227.
        final Scenario base = italy(103.6, 105.0, 104.7, 106.1);
        final PublishedIndexPath path = (PublishedIndexPath) base.requireFactor(Linkers.INDEX);
        final Map<YearMonth, Double> levels = new TreeMap<>(path.levels());
        levels.put(YearMonth.of(2014, 1), 106.493);
        final Scenario scenario = Scenario.of(Linkers.INDEX, PublishedIndexPath.of(Linkers.INDEX, levels));
        final LocalDate settle = LocalDate.of(2014, 3, 20);
        final Bond bond = btpItalia();
        final double accrued = Linkers.value(bond, Linkers.price(bond, settle, 1_000.0), scenario, Measures.ACCRUED);
        final double paid = Linkers.value(bond, Linkers.price(bond, settle, 1_000.0), scenario,
                Measures.PRESENT_VALUE);

        assertThat(CashflowGenerator.generate(bond.getTerms()).indexed().orElseThrow().settlementRatio(settle,
                scenario)).isEqualTo(1.00227);
        assertThat(accrued).isCloseTo(1.03, within(PRINTED));
        assertThat(paid - 1_000.0 - accrued).isCloseTo(2.27, within(PRINTED));
    }

    @Test
    @DisplayName("that pays its uplift with its coupons repays a nominal principal, known now")
    void italyPrincipal() {
        final Cashflow principal = TestLegs.principal(CashflowGenerator.generate(btpItalia().getTerms()));

        assertThat(principal.isCertain()).isTrue();
        assertThat(principal.getCashAmount(Scenario.empty(), 1_000.0)).isEqualTo(1_000.0);
        assertThat(CashflowGenerator.generate(btpItalia().getTerms()).schedule().get(0).isLimited()).isTrue();
    }

    @Test
    @DisplayName("lists its uplift beside the cash flow it is paid with")
    void listed() {
        final Bond linker = Bond.builder().setLeg(leg(START, MATURITY).setIndexation(Linkers.flat()).build()).build();
        final List<InstrumentCashflow> risen = linker.cashflows(Linkers.at(110.0));

        assertThat(risen).extracting(InstrumentCashflow::kind).containsExactly(CashflowKind.INTEREST,
                CashflowKind.INTEREST, CashflowKind.PRINCIPAL, CashflowKind.INDEX_UPLIFT);
        assertThat(risen.stream().mapToDouble(InstrumentCashflow::amount).toArray())
                .containsExactly(new double[] {2.2, 2.2, 100.0, 10.0}, within(EXACT));
        assertThat(risen.get(3).scheduledDate()).isEqualTo(MATURITY);
        assertThat(risen.get(3).certain()).isFalse();
        assertThat(linker.cashflows(Linkers.at(90.0)).get(3).amount()).isCloseTo(-10.0, within(EXACT));
        assertThat(linker.cashflows(Linkers.at(100.0))).hasSize(3);
        // 1 September 2012 pays 10 x 1.00673 of interest, and 6.73 of uplift.
        final List<InstrumentCashflow> italian = btpItalia().cashflows(italy(104.7, 106.1, 106.1, 106.1, 106.1, 106.1,
                106.1, 106.1));
        assertThat(italian.subList(0, 2)).extracting(InstrumentCashflow::kind).containsExactly(CashflowKind.INTEREST,
                CashflowKind.INDEX_UPLIFT);
        assertThat(italian.get(0).amount()).isCloseTo(10.0673, within(EXACT));
        assertThat(italian.get(1).amount()).isCloseTo(6.73, within(EXACT));
    }

    @Test
    @DisplayName("accrues at the ratio of settlement, or of the coupon where the reference says so, the whole coupon "
            + "taken off from its ex-coupon date")
    void accrued() {
        final LocalDate cum = LocalDate.of(2025, 5, 15);
        final LocalDate ex = LocalDate.of(2025, 8, 11);
        final Leg real = exCoupon().build();
        // Each month's index for three months on, so 1 May has 101.0, June 104.1, August 107.1 and September 110.2.
        final Scenario scenario = Scenario.of(Linkers.INDEX, Linkers.monthly(YearMonth.of(2025, 2), 101.0, 104.1,
                105.0, 107.1, 110.2));
        final LegCashflows daily = CashflowGenerator.generate(real.toBuilder().setIndexation(
                Linkers.indexation(Linkers.DAILY, new IndexBase.Level(100.0)).build()).build());
        final LegCashflows monthly = CashflowGenerator.generate(real.toBuilder().setIndexation(
                Linkers.indexation(new MonthReference(3), new IndexBase.Level(100.0)).build()).build());
        final double atMay = 1.01 + 0.031 * 14.0 / 31.0;
        final double atAugust = 1.071 + 0.031 * 10.0 / 31.0;

        // 30/360: 90 of the 180 days by 15 May, and 176 by 11 August.
        assertThat(daily.accruedInterest(cum, scenario)).isCloseTo(1.0 * atMay, within(EXACT));
        assertThat(daily.accruedInterest(ex, scenario)).isCloseTo((2.0 * 176.0 / 180.0 - 2.0) * atAugust,
                within(EXACT));
        // The schedule alone, as a caller's own instrument has it, gives the same.
        for (final LegCashflows leg : List.of(daily, monthly)) {
            assertThat(CashflowCalculations.accruedInterest(leg.schedule(), ex, scenario))
                    .isCloseTo(leg.accruedInterest(ex, scenario), within(EXACT));
        }
        assertThat(monthly.accruedInterest(cum, scenario)).isCloseTo(1.0 * 1.071, within(EXACT));
        assertThat(monthly.accruedInterest(ex, scenario)).isCloseTo((2.0 * 176.0 / 180.0 - 2.0) * 1.071,
                within(EXACT));
    }

    @Test
    @DisplayName("has one accrued interest in a view, its own and that of its cash flows, from an ex-coupon date too")
    void accruedInView() {
        final LocalDate ex = LocalDate.of(2025, 8, 11);
        final Scenario scenario = Scenario.of(Linkers.INDEX, Linkers.monthly(YearMonth.of(2025, 2), 101.0, 104.1,
                105.0, 107.1, 110.2, 110.3, 110.4, 110.5, 110.6, 110.7, 111.0, 112.0, 113.0))
                .overrideFactor(Floaters.INDEX, new ConstantRatePath(0.03, Floaters.ACT_360, 0.25));
        final Leg fixed = exCoupon().setIndexation(Linkers.flat()).build();
        final Leg floating = TestLegs.leg(START, MATURITY).addCoupons(new CouponSegment(START,
                Floaters.treasuryCoupon(0.01), TestLegs.months(6).setExCoupon(FIVE_DAYS).build()))
                .setIndexation(Linkers.flat()).build();
        final Map<Quotation, Leg> quoted = Map.of(Quotations.real(NominalSwitch.NONE), fixed,
                Quotations.real(NominalSwitch.WHEN_ALL_KNOWN), fixed, Quotations.realYield(), fixed,
                Quotations.OUTSTANDING, fixed, Quotations.discountMargin(), floating);

        quoted.forEach((quotation, leg) -> {
            final Bond bond = Bond.builder().setMarket(Linkers.GILTS).setLeg(leg).setQuotation(quotation).build();
            final YieldFlows view = quotation.view(bond.getTerms(), CashflowGenerator.generate(bond.getTerms()))
                    .orElseThrow().at(ex, scenario);

            assertThat(view.accruedInterest()).as(quotation.toString()).isNegative();
            assertThat(CashflowCalculations.accruedInterest(view.cashflows(), ex, scenario)).as(quotation.toString())
                    .isCloseTo(view.accruedInterest(), within(EXACT));
        });
    }

    @Test
    @DisplayName("needs no index for the interest of a day on which a coupon starts")
    void nothingAccrued() {
        final LegCashflows cashflows = CashflowGenerator.generate(leg(START, MATURITY).setIndexation(Linkers.flat())
                .build());

        assertThat(cashflows.accruedInterest(START, Scenario.empty())).isZero();
        assertThat(((InterestPayment) coupon(cashflows, 0)).accruedInterest(Scenario.empty(), START, 100.0)).isZero();
    }

    @Test
    @DisplayName("measures interest accrued on a coupon's own level from the base before it")
    void ratchetAccrual() {
        final IndexationTerms ratchet = Linkers.indexation(new MonthReference(3), new IndexBase.Level(100.0))
                .setFloor(DeflationFloor.PRINCIPAL_AND_COUPONS_RATCHET).setUplift(UpliftPayment.WITH_COUPONS).build();
        final LegCashflows cashflows = CashflowGenerator.generate(leg(START, MATURITY).setIndexation(ratchet).build());
        final Scenario scenario = Scenario.of(Linkers.INDEX, PublishedIndexPath.of(Linkers.INDEX,
                Map.of(YearMonth.of(2025, 5), 102.0, YearMonth.of(2025, 11), 107.1)));

        assertThat(cashflows.accruedInterest(LocalDate.of(2025, 5, 15), scenario)).isCloseTo(1.02, within(EXACT));
        assertThat(cashflows.accruedInterest(LocalDate.of(2025, 11, 15), scenario)).isCloseTo(1.05, within(EXACT));
    }

    @Test
    @DisplayName("without coupons is one payment of its indexed principal")
    void zero() {
        final LegCashflows cashflows = CashflowGenerator.generate(TestLegs.leg(START, MATURITY)
                .addCoupons(new CouponSegment(START, new NoCoupon(), TestLegs.months(6).build()))
                .setIndexation(Linkers.flat()).build());

        assertThat(cashflows.schedule().size()).isEqualTo(1);
        assertThat(cashflows.schedule().get(0)).isInstanceOf(PrincipalPayment.class);
        assertThat(amount(cashflows.schedule().get(0), Linkers.at(125.0))).isCloseTo(125.0, within(EXACT));
    }

    @Test
    @DisplayName("refuses an uplift without its floor, a floor without its uplift, and segments that cannot pay it")
    void refused() {
        final IndexationTerms.Builder indexation = Linkers.flat().toBuilder();
        refused(() -> indexation.copy().setUplift(UpliftPayment.WITH_COUPONS).build(), "uplift");
        refused(() -> indexation.copy().setFloor(DeflationFloor.PRINCIPAL_AND_COUPONS_RATCHET).build(), "uplift");
        final IndexationTerms ratchet = indexation.copy().setUplift(UpliftPayment.WITH_COUPONS)
                .setFloor(DeflationFloor.PRINCIPAL_AND_COUPONS_RATCHET).build();
        refused(() -> TestLegs.leg(START, MATURITY).addCoupons(new CouponSegment(START, new NoCoupon(),
                TestLegs.months(6).build())).setIndexation(ratchet).build(), "uplift");
        refused(() -> exCoupon().setIndexation(ratchet).build(), "exCoupon");
    }

    private static Leg.Builder exCoupon() {
        return TestLegs.leg(START, MATURITY).addCoupons(new CouponSegment(START, TestLegs.fixed(0.04).build(),
                TestLegs.months(6).setExCoupon(FIVE_DAYS).build()));
    }

    @Test
    @DisplayName("has no uplift in the coupon taken off the accrued interest of a schedule of the caller's own")
    void accruedWithoutUplift() {
        final LegCashflows real = CashflowGenerator.generate(exCoupon().build());
        final CashflowSchedule own = CashflowSchedule.of(real.schedule().stream().map(cashflow ->
                cashflow instanceof InterestPayment payment ? new WithUplift(payment) : cashflow).toList(), 100.0);
        final LocalDate settle = LocalDate.of(2025, 8, 12);
        final double accrued = CashflowCalculations.accruedInterest(real.schedule(), settle, Scenario.empty());

        assertThat(accrued).isNegative();
        assertThat(CashflowCalculations.accruedInterest(own, settle, Scenario.empty()))
                .isCloseTo(accrued, within(EXACT));
    }

    /// A coupon that pays 12% of the notional besides.
    private record WithUplift(InterestPayment payment) implements WrappedInterest {

        @Override
        public double getCashAmount(final Scenario scenario, final double notional) {
            return payment.getCashAmount(scenario, notional) + getIndexUplift(scenario, notional);
        }

        @Override
        public double getIndexUplift(final Scenario scenario, final double notional) {
            return 0.12 * notional;
        }
    }

    @Test
    @DisplayName("is set by either builder, beside no leg, and needs no offering yield")
    void settings() {
        final IndexationTerms indexation = Linkers.flat();
        final Bond.Builder builder = Bond.builder().setFirstSettleDate(START).setMaturityDate(MATURITY)
                .setAnnualRate(0.04).setIndexation(indexation);
        final Bond bond = builder.build();

        assertThat(bond.getTerms().leg().indexation()).contains(indexation);
        assertThat(bond.getTerms().offering().yield()).isEmpty();
        assertThat(builder.copy().getIndexation()).contains(indexation);
        assertThat(builder.copy().setMarket(Linkers.GILTS).getIndexation()).contains(indexation);
        assertThat(bond.toBuilder().build().getTerms()).isEqualTo(bond.getTerms());
        assertThat(builder.copy().setOfferingYield(0.01).build().getTerms().offering().yield()).hasValue(0.01);
        assertThat(builder.copy().setIndexation(Optional.empty()).build().getTerms().offering().yield())
                .hasValue(0.04);
        refused(() -> Bond.builder().setLeg(bond.getTerms().leg()).setIndexation(indexation).build(), "indexation");
    }

    @Test
    @DisplayName("of a unit of account pays what the unit is worth on the day")
    void unitOfAccount() {
        final LocalDate payment = LocalDate.of(2026, 2, 16);
        final LegCashflows cashflows = CashflowGenerator.generate(leg(START, MATURITY).setIndexation(
                Linkers.indexation(new UnitOfAccount(), new IndexBase.Level(1.0)).setIndexDate(IndexDate.PAYMENT)
                        .build()).build());
        final Scenario scenario = Scenario.of(Linkers.INDEX, DailyIndexPath.of(Linkers.INDEX, Map.of(payment, 8.5)));

        assertThat(amount(TestLegs.principal(cashflows), scenario)).isCloseTo(850.0, within(EXACT));
    }

    @Test
    @DisplayName("has a coupon in the ratchet's base from its scheduled date, at the level of the day it is paid")
    void ratchetOnPaymentDate() {
        final LocalDate sunday = LocalDate.of(2026, 2, 15);
        final LegCashflows cashflows = CashflowGenerator.generate(leg(START, LocalDate.of(2026, 8, 15)).setIndexation(
                Linkers.indexation(new UnitOfAccount(), new IndexBase.Level(1.0)).setIndexDate(IndexDate.PAYMENT)
                        .setFloor(DeflationFloor.PRINCIPAL_AND_COUPONS_RATCHET).setUplift(UpliftPayment.WITH_COUPONS)
                        .build()).build());
        final Scenario scenario = Scenario.of(Linkers.INDEX, DailyIndexPath.of(Linkers.INDEX,
                Map.of(LocalDate.of(2025, 8, 15), 1.0, sunday, 1.10, sunday.plusDays(1), 1.12)));
        final IndexedLeg leg = cashflows.indexed().orElseThrow();

        // The interest alone: 2, 2 x 1.12, and 2 once the index has not moved from its highest.
        assertThat(CashflowCalculations.totalInterestPayment(cashflows.schedule(), Scenario.of(Linkers.INDEX,
                DailyIndexPath.of(Linkers.INDEX, Map.of(LocalDate.of(2025, 8, 15), 1.0, sunday.plusDays(1), 1.12,
                        LocalDate.of(2026, 8, 17), 1.12))))).isCloseTo(2.0 + 2.24 + 2.0, within(EXACT));
        // 2 x 1.12 and 100 x 0.12, which the seller has on the Sunday, so nothing of it is left in the ratio.
        assertThat(amount(coupon(cashflows, 1), scenario)).isCloseTo(14.24, within(EXACT));
        assertThat(leg.settlementRatio(sunday, scenario)).isCloseTo(1.10 / 1.12, within(EXACT));
        assertThat(leg.exerciseScale(sunday, scenario)).isEqualTo(1.0);
        assertThat(leg.settlementRatio(sunday.plusDays(1), scenario)).isEqualTo(1.0);
    }

    @Test
    @DisplayName("refuses a base that its rounding leaves nothing of, naming it")
    void baseRoundedToZero() {
        final LegCashflows cashflows = CashflowGenerator.generate(leg(START, MATURITY).setIndexation(
                Linkers.indexation(Linkers.DAILY, new IndexBase.ReferenceDate(START))
                        .setRounding(new IndexRounding(Rounding.halfUp(0), Rounding.NONE)).build()).build());

        refused(() -> amount(TestLegs.principal(cashflows), Linkers.at(0.4)), "base");
    }

    @Test
    @DisplayName("refuses a level of a caller's own reference that is not positive and finite, floored or not")
    void levelOfAReference() {
        for (final double level : new double[] {-1.0, 0.0, Double.NaN, Double.POSITIVE_INFINITY}) {
            final IndexReference own = (index, date, rounding) -> level;
            for (final DeflationFloor floor : List.of(DeflationFloor.NONE, DeflationFloor.PRINCIPAL)) {
                final LegCashflows cashflows = CashflowGenerator.generate(leg(START, MATURITY).setIndexation(
                        Linkers.indexation(own, new IndexBase.Level(100.0)).setFloor(floor).build()).build());
                refused(() -> amount(TestLegs.principal(cashflows), Linkers.at(100.0)), "reference");
                refused(() -> cashflows.indexed().orElseThrow().settlementRatio(START, Linkers.at(100.0)),
                        "reference");
            }
            final LegCashflows based = CashflowGenerator.generate(leg(START, MATURITY).setIndexation(
                    Linkers.indexation((index, date, rounding) -> date.equals(START) ? level : 100.0,
                            new IndexBase.ReferenceDate(START)).build()).build());
            refused(() -> amount(TestLegs.principal(based), Linkers.at(100.0)), "base");
        }
    }

    @Test
    @DisplayName("refuses a ratio that its rounding leaves nothing of, or that is infinite, naming it")
    void ratioOfNothing() {
        final IndexRounding twoPlaces = new IndexRounding(Rounding.NONE, Rounding.halfUp(2));
        for (final DeflationFloor floor : List.of(DeflationFloor.NONE, DeflationFloor.PRINCIPAL)) {
            final LegCashflows small = CashflowGenerator.generate(leg(START, MATURITY).setIndexation(
                    Linkers.indexation(Linkers.DAILY, new IndexBase.Level(30_000.0)).setRounding(twoPlaces)
                            .setFloor(floor).build()).build());
            refused(() -> amount(TestLegs.principal(small), Linkers.at(104.7)), "rounding");
        }
        final LegCashflows large = CashflowGenerator.generate(leg(START, MATURITY).setIndexation(
                Linkers.indexation(Linkers.DAILY, new IndexBase.Level(1e-300)).build()).build());
        refused(() -> amount(TestLegs.principal(large), Linkers.at(1e300)), "rounding");
    }

    @Test
    @DisplayName("has as many real cash flows as money ones")
    void realCashflowsMatch() {
        final LegCashflows flows = CashflowGenerator.generate(
                leg(START, MATURITY).setIndexation(Linkers.flat()).build());
        final IndexedLeg shorter = new IndexedLeg(CashflowSchedule.of(List.of(TestLegs.principal(flows)), 100.0),
                Linkers.flat());

        refused(() -> new LegCashflows(flows.schedule(), flows.couponPeriods(), flows.regularDates(),
                flows.redemptionDate(), flows.tail(), Optional.of(shorter)), "indexed");
    }

    @Test
    @DisplayName("keeps its uplift apart from its interest in a quotation's view")
    void upliftInView() {
        final BondTerms italian = btpItalia().getTerms();
        final LegCashflows cashflows = CashflowGenerator.generate(italian);
        final LocalDate settle = LocalDate.of(2013, 3, 1);
        final Scenario scenario = italy(104.7, 104.0, 106.1, 106.1, 106.1, 106.1, 106.1, 106.1);
        final CashflowSchedule view = Quotations.real(NominalSwitch.WHEN_ALL_KNOWN).view(italian, cashflows)
                .orElseThrow().at(settle, scenario).cashflows();

        // The view's money is in units of the ratio at settlement, 104.0/104.7 to five places.
        assertThat(CashflowCalculations.totalInterestPayment(view, scenario)).isCloseTo(
                CashflowCalculations.totalInterestPayment(cashflows.schedule(), scenario) / 0.99331, within(1e-9));
        final Bond outstanding = Bond.builder().setMarket(Linkers.GILTS).setLeg(leg(START, MATURITY)
                .setPrincipal(new EqualInstalments(LocalDate.of(2025, 8, 15))).setIndexation(Linkers.flat()).build())
                .build();
        final Cashflow repaid = Quotations.OUTSTANDING.view(outstanding.getTerms(),
                CashflowGenerator.generate(outstanding.getTerms())).orElseThrow()
                .at(LocalDate.of(2025, 9, 1), Linkers.at(120.0)).cashflows().stream().filter(Cashflow::isPrincipal)
                .findFirst().orElseThrow();
        assertThat(repaid.getIndexUplift(Linkers.at(120.0), 100.0)).isCloseTo(20.0, within(EXACT));
        assertThat(repaid.isCertainBeforeUplift()).isTrue();
    }

    @Test
    @DisplayName("lists the principal itself, to the last bit and as certain, beside a projected uplift")
    void principalListed() {
        final Bond bond = Bond.builder().setMarket(Linkers.GILTS).setLeg(leg(START, MATURITY)
                .setIndexation(Linkers.flat()).build()).build();

        final List<InstrumentCashflow> flows = bond.cashflows(Linkers.at(158.74));
        assertThat(flows).filteredOn(flow -> flow.kind() == CashflowKind.PRINCIPAL).singleElement()
                .satisfies(principal -> assertThat(principal.amount()).isEqualTo(100.0))
                .satisfies(principal -> assertThat(principal.certain()).isTrue());
        assertThat(flows).filteredOn(flow -> flow.kind() != CashflowKind.PRINCIPAL)
                .noneMatch(InstrumentCashflow::certain);
    }

    private static void refused(final ThrowingCallable call, final String name) {
        assertThatIllegalArgumentException().isThrownBy(call).withMessageStartingWith(name);
    }
}
