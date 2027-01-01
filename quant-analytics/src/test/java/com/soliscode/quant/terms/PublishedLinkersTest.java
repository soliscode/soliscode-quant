/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.Period;
import java.time.YearMonth;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.model.DailyIndexPath;
import com.soliscode.quant.model.PublishedIndexPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.DayPeriodCompounding;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.terms.catalog.BondTypes;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// The prices that issuers publish for their index-linked bonds (F-002 requirements R-62), each from a bond made of
/// terms. `sources.md` part A has the documents and their figures, and design section 17 the tolerances.
@DisplayName("The published prices of index-linked bonds")
class PublishedLinkersTest {

    private static final double SIX_DECIMALS = 5e-7;

    private static void assertYield(final Bond bond, final LocalDate settle, final Scenario scenario,
            final Analysis priced, final double yield) {
        assertThat(Linkers.value(bond, Linkers.price(bond, settle, priced.get(Measures.PRICE)), scenario,
                Measures.YIELD)).isCloseTo(yield, within(1e-9));
    }

    @Test
    @DisplayName("is built as the user guide shows, and is at par in real terms at its coupon")
    void userGuide() {
        final LocalDate issue = LocalDate.of(2025, 1, 15);
        final Bond tips = Bond.builder(BondTypes.US_TREASURY).setFirstSettleDate(issue)
                .setMaturityDate(LocalDate.of(2035, 1, 15)).setAnnualRate(0.02125)
                .setIndexation(IndexationTerms.builder().setIndex(Linkers.INDEX)
                        .setReference(new InterpolatedReference(3, 1, MonthLength.ACTUAL))
                        .setBase(new IndexBase.ReferenceDate(issue)).setRounding(Linkers.TIPS_ROUNDING)
                        .setFloor(DeflationFloor.PRINCIPAL).setUplift(UpliftPayment.AT_REDEMPTION).build())
                .setQuotation(Quotations.real(NominalSwitch.NONE)).build();
        final Scenario scenario = Linkers.at(315.0);

        // At its coupon, on a coupon date, a bond is at par in real terms.
        assertThat(Linkers.value(tips, Linkers.yield(tips, LocalDate.of(2026, 1, 15), 0.02125), scenario,
                Measures.PRICE)).isCloseTo(100.0, within(1e-9));
    }

    @Test
    @DisplayName("TIPS, 3 7/8% of 2009 at 3.898%: 99.811030 on its issue date")
    void tips() {
        final LocalDate issue = LocalDate.of(1999, 1, 15);
        final Bond bond = Bond.builder().setMarket(Markets.US_TREASURY_BOND_MARKET).setFirstSettleDate(issue)
                .setMaturityDate(LocalDate.of(2009, 1, 15)).setAnnualRate(0.03875)
                .setIndexation(tipsIndexation(issue)).setQuotation(Quotations.real(NominalSwitch.NONE)).build();
        final Scenario scenario = Scenario.of(Linkers.INDEX, Linkers.monthly(YearMonth.of(1998, 10), 164.0, 164.0));
        final Analysis analysis = Linkers.analyze(bond, Linkers.yield(bond, issue, 0.03898), scenario,
                Measures.PRICE, Measures.PRESENT_VALUE);

        assertThat(analysis.get(Measures.PRICE)).isCloseTo(99.811030, within(SIX_DECIMALS));
        assertThat(analysis.get(Measures.PRESENT_VALUE)).isCloseTo(99.811030, within(SIX_DECIMALS));
        assertYield(bond, issue, scenario, analysis, 0.03898);
    }

    /// The reopening of 15 October 1998. The Treasury's own 99.797017 has simple interest to the first coupon, which is
    /// the auction's (R-38). The street's compounds it, and 99.801134 is its formula worked outside this library. The
    /// index and the accrued interest are the Treasury's.
    @Test
    @DisplayName("TIPS, 3 5/8% of 2008 at 3.65%: 99.801134 in the street's convention, with a ratio of 1.01074")
    void tipsReopened() {
        final LocalDate issue = LocalDate.of(1998, 1, 15);
        final LocalDate settle = LocalDate.of(1998, 10, 15);
        final Bond bond = Bond.builder().setMarket(Markets.US_TREASURY_BOND_MARKET).setFirstSettleDate(issue)
                .setMaturityDate(LocalDate.of(2008, 1, 15)).setAnnualRate(0.03625)
                .setIndexation(tipsIndexation(issue)).setQuotation(Quotations.real(NominalSwitch.NONE)).build();
        // The consumer price index of October and November 1997, and of July and August 1998.
        final Scenario scenario = Scenario.of(Linkers.INDEX, PublishedIndexPath.of(Linkers.INDEX, Map.of(
                YearMonth.of(1997, 10), 161.6, YearMonth.of(1997, 11), 161.5,
                YearMonth.of(1998, 7), 163.2, YearMonth.of(1998, 8), 163.4)));
        final IndexedLeg leg = CashflowGenerator.generate(bond.getTerms()).indexed().orElseThrow();
        final Analysis analysis = Linkers.analyze(bond, Linkers.yield(bond, settle, 0.0365), scenario,
                Measures.PRICE, Measures.ACCRUED, Measures.PRESENT_VALUE);

        assertThat(Linkers.DAILY.level(scenario.requireFactor(Linkers.INDEX), issue, Linkers.TIPS_ROUNDING))
                .isEqualTo(161.55484);
        assertThat(Linkers.DAILY.level(scenario.requireFactor(Linkers.INDEX), settle, Linkers.TIPS_ROUNDING))
                .isEqualTo(163.29032);
        assertThat(leg.settlementRatio(settle, scenario)).isEqualTo(1.01074);
        assertThat(analysis.get(Measures.PRICE)).isCloseTo(99.801134, within(SIX_DECIMALS));
        assertThat(analysis.get(Measures.ACCRUED)).isCloseTo(0.915983, within(SIX_DECIMALS));
        assertThat(analysis.get(Measures.PRESENT_VALUE)).isCloseTo(99.801134 * 1.01074 + 0.915983,
                within(2.0 * SIX_DECIMALS));
        assertYield(bond, settle, scenario, analysis, 0.0365);
    }

    private static IndexationTerms tipsIndexation(final LocalDate issue) {
        return Linkers.indexation(Linkers.DAILY, new IndexBase.ReferenceDate(issue))
                .setRounding(Linkers.TIPS_ROUNDING).setFloor(DeflationFloor.PRINCIPAL).build();
    }

    @Test
    @DisplayName("Sweden, loan 3111 at 0.180%: 126.239673, of which 0.124991 is accrued interest")
    void sweden() {
        final LocalDate settle = LocalDate.of(2023, 3, 15);
        final InterestRateBasis annual = new InterestRateBasis(DayCounts.THIRTY_E_360, CompoundingMethod.PERIODIC,
                Frequency.ANNUAL);
        final Bond bond = Bond.builder().setFirstSettleDate(LocalDate.of(2015, 6, 1))
                .setMaturityDate(LocalDate.of(2032, 6, 1)).setAnnualRate(0.00125).setCouponRateBasis(annual)
                .setYieldBasis(annual).setIndexation(Linkers.indexation(
                        new InterpolatedReference(3, 1, MonthLength.THIRTY_DAYS), new IndexBase.Level(310.75))
                        .setFloor(DeflationFloor.PRINCIPAL).build())
                .setQuotation(Quotations.realYield()).build();
        final Scenario scenario = Scenario.of(Linkers.INDEX, Linkers.monthly(YearMonth.of(2022, 12), 395.96, 391.50));
        final Analysis analysis = Linkers.analyze(bond, Linkers.yield(bond, settle, 0.0018), scenario,
                Measures.PRICE, Measures.ACCRUED, Measures.PRESENT_VALUE);

        assertThat(analysis.get(Measures.PRESENT_VALUE)).isCloseTo(126.239673, within(SIX_DECIMALS));
        assertThat(analysis.get(Measures.ACCRUED)).isCloseTo(0.124991, within(SIX_DECIMALS));
        assertThat(analysis.get(Measures.PRICE)).isCloseTo(126.115, within(5e-4));
        assertYield(bond, settle, scenario, analysis, 0.0018);
    }

    /// The AOFM's two examples, and a settlement on an interest date by its formula, 107.45/1.0031 per cent of
    /// [0.3125·a + 100·v^84]: 132.71401. An interest date is eight days after the last settlement with the interest.
    @ParameterizedTest(name = "settled {0}: {1}")
    @CsvSource({"2019-09-15, 132.835, 5e-4", "2019-11-15, 132.794, 5e-4", "2019-08-21, 132.71401, 5e-5"})
    @DisplayName("Australia, 1.25% of 2040 at 0.10%")
    void australia(final LocalDate settle, final double price, final double tolerance) {
        final LocalDate start = LocalDate.of(2015, 5, 21);
        final BondMarket market = new BondMarket.Builder(Linkers.GILTS).setBasis(new InterestRateBasis(
                DayCounts.ACTUAL_ACTUAL_ICMA, CompoundingMethod.PERIODIC, Frequency.QUARTERLY)).build();
        final Bond bond = Bond.builder().setMarket(market).setFirstSettleDate(start)
                .setMaturityDate(LocalDate.of(2040, 8, 21)).setAnnualRate(0.0125)
                .setExCoupon(ExCouponRule.builder().setCount(8, ExCouponRule.DayKind.CALENDAR_DAYS)
                        .setAnchor(ExCouponRule.Anchor.SCHEDULED_DATE).setCalendar(Calendars.NONE)
                        .setFirstWithout(ExCouponRule.FirstWithout.NEXT_DAY).build())
                .setIndexation(Linkers.indexation(new QuarterlyAverageReference(start, LocalDate.of(2015, 8, 21)),
                        new IndexBase.Level(100.0)).build())
                .setQuotation(Quotations.realYield()).build();
        final Scenario scenario = Scenario.of(Linkers.INDEX, IndexReferenceTest.australianIndex());
        final Analysis analysis = Linkers.analyze(bond, Linkers.yield(bond, settle, 0.001), scenario,
                Measures.PRICE, Measures.PRESENT_VALUE);

        assertThat(analysis.get(Measures.PRESENT_VALUE)).isCloseTo(price, within(tolerance));
        assertYield(bond, settle, scenario, analysis, 0.001);
    }

    @Test
    @DisplayName("Mexico, a Udibono of 8% at 8.25%: 98.30596 UDIs, and 98.772629 with its accrued interest")
    void mexico() {
        final LocalDate issue = LocalDate.of(2001, 1, 18);
        final LocalDate settle = LocalDate.of(2001, 2, 8);
        final Leg leg = TestLegs.leg(issue, issue.plusDays(3_640))
                .addCoupons(new CouponSegment(issue, TestLegs.fixed(0.08).setBasis(TestLegs.ACT_360).build(),
                        ScheduleTerms.builder().setPeriod(Period.ofDays(182)).setRoll(RollConventions.NONE)
                                .setCalendar(Calendars.NONE).setCouponAdjustment(DateAdjustments.NONE).build()))
                .setIndexation(Linkers.indexation(new UnitOfAccount(), new IndexBase.Level(1.0))
                        .setIndexDate(IndexDate.PAYMENT).build()).build();
        final Bond bond = Bond.builder().setLeg(leg).setYieldBasis(new InterestRateBasis(DayCounts.ACTUAL_364,
                new DayPeriodCompounding(182, 360), Frequency.SEMIANNUAL))
                .setQuotation(Quotations.real(NominalSwitch.NONE)).build();
        // A value of the UDI chosen for the test: the example is in UDIs, whatever one is worth.
        final double udi = 2.912345;
        final Scenario scenario = Scenario.of(Linkers.INDEX, DailyIndexPath.of(Linkers.INDEX, Map.of(settle, udi)));
        final Analysis analysis = Linkers.analyze(bond, Linkers.yield(bond, settle, 0.0825), scenario,
                Measures.PRICE, Measures.PRESENT_VALUE);

        assertThat(analysis.get(Measures.PRICE)).isCloseTo(98.30596, within(5e-6));
        assertThat(analysis.get(Measures.PRESENT_VALUE) / udi).isCloseTo(98.772629, within(SIX_DECIMALS));
        assertYield(bond, settle, scenario, analysis, 0.0825);
    }

    /// The Treasury's document counts calendar days between the 15ths, as its figure does. It truncates inside the
    /// formula, which this library does not (R-37).
    @Test
    @DisplayName("Brazil, the NTN-B of August 2010 at 8.29%: 1,678.012540 reais")
    void brazil() {
        final LocalDate settle = LocalDate.of(2008, 5, 21);
        final InterestRateBasis annual = new InterestRateBasis(DayCounts.BUS_252, CompoundingMethod.PERIODIC,
                Frequency.ANNUAL);
        final Bond bond = Bond.builder().setHolidayCalendar(Calendars.BRAZIL).setOriginalNotional(1_000.0)
                .setDateAdjustment(DateAdjustments.FOLLOWING).setFirstSettleDate(LocalDate.of(2007, 8, 15))
                .setMaturityDate(LocalDate.of(2010, 8, 15)).setAnnualRate(2.0 * (Math.sqrt(1.06) - 1.0))
                .setCouponRateBasis(TestLegs.THIRTY_360).setYieldBasis(annual)
                .setIndexation(Linkers.indexation(new GeometricReference(1, 15, Optional.empty()),
                        new IndexBase.Level(1_000.0)).build())
                .setQuotation(Quotations.realYield()).build();
        // The value of 15 May, and the 0.46% projected for the month to 15 June.
        final Scenario scenario = Scenario.of(Linkers.INDEX, Linkers.monthly(YearMonth.of(2008, 4), 1_726.926459,
                1_726.926459 * 1.0046));
        final IndexedLeg leg = CashflowGenerator.generate(bond.getTerms()).indexed().orElseThrow();
        final Analysis analysis = Linkers.analyze(bond, Linkers.yield(bond, settle, 0.0829), scenario,
                Measures.PRICE, Measures.PRESENT_VALUE);

        assertThat(leg.settlementRatio(settle, scenario)).isCloseTo(1.728461136, within(1e-9));
        assertThat(analysis.get(Measures.PRESENT_VALUE)).isCloseTo(1_678.012540, within(5e-3));
        assertYield(bond, settle, scenario, analysis, 0.0829);
    }
}
