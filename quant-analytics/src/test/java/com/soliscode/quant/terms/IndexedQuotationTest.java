/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Rounding;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.market.quote.ZSpreadQuote;
import com.soliscode.quant.model.ConstantRatePath;
import com.soliscode.quant.model.DailyIndexPath;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.PublishedIndexPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.MeasureErrorKind;
import com.soliscode.quant.pricing.MeasureNote;
import com.soliscode.quant.pricing.MeasureResult;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PreparedInstrument;
import com.soliscode.quant.pricing.PricingContext;
import com.soliscode.quant.pricing.PricingEngine;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

/// The quotations of index-linked bonds (F-002 requirements R-30, design section 5). The gilts' prices are the formulas
/// of the UK Debt Management Office's *Formulae for Calculating Gilt Prices from Yields*, 4th edition, worked here,
/// since it prints no price.
@DisplayName("The quotation of an index-linked bond")
class IndexedQuotationTest {

    private static final double DMO = 1e-9;
    private static final LocalDate START = LocalDate.of(2015, 11, 22);
    private static final LocalDate MATURITY = LocalDate.of(2027, 11, 22);
    private static final LocalDate CALL = LocalDate.of(2026, 5, 22);
    private static final LocalDate SETTLED = LocalDate.of(2025, 2, 10);
    private static final YearMonth FIRST = YearMonth.of(2015, 1);
    private static final IndexRounding FIVE = new IndexRounding(Rounding.halfUp(5), Rounding.halfUp(5));
    private static final double C = 1.25;
    private static final double Y = 0.0137;
    private static final double PI = 0.03;
    /// A 7-business-day ex-dividend rule, as the DMO's.
    private static final ExCouponRule EX = ExCouponRule.builder().setCount(7, ExCouponRule.DayKind.BUSINESS_DAYS)
            .setAnchor(ExCouponRule.Anchor.SCHEDULED_DATE).setCalendar(Calendars.LONDON)
            .setFirstWithout(ExCouponRule.FirstWithout.NEXT_BUSINESS_DAY).build();

    /// 1.25% of 22 November 2027, which pays each May and November.
    private static Bond gilt(final IndexReference reference, final IndexRounding rounding,
            final Quotation quotation) {
        return Bond.builder().setMarket(Linkers.GILTS).setFirstSettleDate(START).setMaturityDate(MATURITY)
                .setAnnualRate(C / 100.0).setExCoupon(EX).setIndexation(Linkers.indexation(reference,
                        new IndexBase.ReferenceDate(START)).setRounding(rounding).build())
                .setQuotation(quotation).build();
    }

    private static Bond threeMonths(final NominalSwitch nominal) {
        return gilt(Linkers.DAILY, FIVE, Quotations.real(nominal));
    }

    private static Bond eightMonths(final NominalSwitch nominal) {
        return gilt(new MonthReference(8), IndexRounding.NONE, Quotations.assumedInflation(PI, nominal));
    }

    /// An index that wanders upwards, published from January 2015 to a month, with no projection.
    private static PublishedIndexPath rpi(final YearMonth last) {
        final Map<YearMonth, Double> levels = new TreeMap<>();
        for (YearMonth month = FIRST; !month.isAfter(last); month = month.plusMonths(1)) {
            levels.put(month, level(month));
        }
        return PublishedIndexPath.of(Linkers.INDEX, levels);
    }

    private static double level(final YearMonth month) {
        final long n = FIRST.until(month, ChronoUnit.MONTHS);
        return Math.round(10.0 * (250.0 * Math.pow(1.035, n / 12.0) + Math.sin(n))) / 10.0;
    }

    private static Scenario published(final YearMonth last) {
        return Scenario.of(Linkers.INDEX, rpi(last));
    }

    /// The reference index with a lag of 3 months, to 5 decimals.
    private static double reference(final LocalDate date) {
        final YearMonth month = YearMonth.from(date).minusMonths(3);
        final double first = level(month);
        return five(first + (date.getDayOfMonth() - 1.0) / date.lengthOfMonth() * (level(month.plusMonths(1)) - first));
    }

    private static double ratio(final LocalDate date) {
        return five(reference(date) / reference(START));
    }

    private static double five(final double value) {
        return Math.round(value * 1e5) / 1e5;
    }

    private static double dirty(final Bond bond, final LocalDate settle, final double yield,
            final Scenario scenario) {
        return Linkers.value(bond, Linkers.yield(bond, settle, yield), scenario, Measures.PRESENT_VALUE);
    }

    private static void assertRoundTrip(final Bond bond, final LocalDate settle, final double yield,
            final Scenario scenario) {
        final double price = Linkers.value(bond, Linkers.yield(bond, settle, yield), scenario, Measures.PRICE);
        assertThat(Linkers.value(bond, Linkers.price(bond, settle, price), scenario, Measures.YIELD))
                .isCloseTo(yield, within(DMO));
    }

    @Test
    @DisplayName("with a lag of 3 months is the DMO's real price, times the ratio at settlement")
    void threeMonthGilt() {
        final LocalDate settle = LocalDate.of(2026, 2, 10);
        final Bond bond = threeMonths(NominalSwitch.WHEN_ALL_KNOWN);
        final Scenario scenario = published(YearMonth.of(2026, 1));
        // 101 of the 181 days to 22 May, and then three whole periods to November 2027.
        final double w = 1.0 / (1.0 + Y / 2.0);
        final double real = Math.pow(w, 101.0 / 181.0) * (C / 2.0 + C / 2.0 * w
                + C * w * w / (2.0 * (1.0 - w)) * (1.0 - Math.pow(w, 2.0)) + 100.0 * Math.pow(w, 3.0));
        final Analysis analysis = Linkers.analyze(bond, Linkers.yield(bond, settle, Y), scenario, Measures.PRICE,
                Measures.ACCRUED, Measures.PRESENT_VALUE);

        assertThat(analysis.get(Measures.PRESENT_VALUE)).isCloseTo(real * ratio(settle), within(DMO));
        assertThat(analysis.get(Measures.ACCRUED)).isCloseTo(C / 2.0 * 80.0 / 181.0 * ratio(settle), within(1e-10));
        assertThat(analysis.get(Measures.PRICE)).isCloseTo(real - C / 2.0 * 80.0 / 181.0, within(DMO));
        assertRoundTrip(bond, settle, Y, scenario);
    }

    @Test
    @DisplayName("with a lag of 3 months turns nominal once the redemption's index is published")
    void threeMonthSwitch() {
        final LocalDate settle = LocalDate.of(2027, 10, 20);
        final Bond bond = threeMonths(NominalSwitch.WHEN_ALL_KNOWN);
        // 22 November reads August and September.
        final double paid = (C / 2.0 + 100.0) * ratio(MATURITY);
        final double share = 33.0 / 184.0;
        final double nominal = Math.pow(1.0 + Y / 2.0, -share) * paid;
        final double real = Math.pow(1.0 + Y / 2.0, -share) * (C / 2.0 + 100.0) * ratio(settle);

        assertThat(dirty(bond, settle, Y, published(YearMonth.of(2027, 9)))).isCloseTo(nominal, within(DMO));
        assertThat(dirty(bond, settle, Y, published(YearMonth.of(2027, 8)))).isCloseTo(real, within(DMO));
        assertThat(dirty(threeMonths(NominalSwitch.NONE), settle, Y, published(YearMonth.of(2027, 9))))
                .isCloseTo(real, within(DMO));
        // The price stays in real terms: the DMO's P(real) is the money over the ratio at settlement.
        final double accrued = C / 2.0 * 151.0 / 184.0;
        assertThat(Linkers.value(bond, Linkers.yield(bond, settle, Y), published(YearMonth.of(2027, 9)),
                Measures.PRICE)).isCloseTo(nominal / ratio(settle) - accrued, within(DMO));
        assertRoundTrip(bond, settle, Y, published(YearMonth.of(2027, 9)));
    }

    /// The DMO's u, its discounting of half a year's assumed inflation.
    private static double u() {
        return 1.0 / Math.sqrt(1.0 + PI);
    }

    /// The level eight months before a dividend, over the base.
    private static double known(final LocalDate dividend) {
        return level(YearMonth.from(dividend).minusMonths(8)) / level(YearMonth.from(START).minusMonths(8));
    }

    /// The DMO's a: the last index published over the base, taken back to the next dividend's.
    private static double a(final YearMonth last, final int k) {
        return level(last) / level(YearMonth.from(START).minusMonths(8)) * Math.pow(u(), 2.0 * k / 12.0);
    }

    /// Settled on 20 April 2026, 32 of the 181 days before the dividend of 22 May, whose index is of September 2025.
    /// With that of March 2026 the November dividend is known too, and with that of January only the next one is.
    @ParameterizedTest(name = "published to {0}")
    @CsvSource({"2026-03, 6", "2026-01, 4"})
    @DisplayName("with a lag of 8 months is the DMO's price at an assumed 3%")
    void eightMonthGilt(final YearMonth last, final int k) {
        final LocalDate settle = LocalDate.of(2026, 4, 20);
        final LocalDate next = LocalDate.of(2026, 5, 22);
        final double a = a(last, k);
        final double w = 1.0 / (1.0 + Y / 2.0);
        final double d1 = C / 2.0 * known(next);
        final double d2 = k == 6 ? C / 2.0 * known(LocalDate.of(2026, 11, 22)) : C / 2.0 * a / u();
        final double share = 32.0 / 181.0;
        final int n = 3;
        final double expected = (d1 + d2 * u() * w
                + a * C * w * w / (2.0 * (1.0 - w)) * (1.0 - Math.pow(w, n - 1.0))) * Math.pow(u() * w, share)
                + 100.0 * a * Math.pow(u(), share) * Math.pow(w, share + n);
        final Bond bond = eightMonths(NominalSwitch.WHEN_ALL_KNOWN);

        assertThat(dirty(bond, settle, Y, published(last))).isCloseTo(expected, within(DMO));
        assertThat(Linkers.value(bond, Linkers.yield(bond, settle, Y), published(last), Measures.ACCRUED))
                .isCloseTo(d1 * 149.0 / 181.0, within(1e-10));
        assertRoundTrip(bond, settle, Y, published(last));
    }

    /// Settled on 14 May 2027, 8 of the 181 days before the dividend of 22 May, which is the seller's: its index is of
    /// September 2026, and the redemption's of March 2027 is not published.
    @Test
    @DisplayName("with a lag of 8 months is the DMO's price of one unknown payment in the last ex-dividend period but "
            + "one")
    void eightMonthLastUnknown() {
        final LocalDate settle = LocalDate.of(2027, 5, 14);
        final double share = 8.0 / 181.0;
        final double expected = (100.0 + C / 2.0) * a(YearMonth.of(2027, 2), 5) / u()
                * Math.pow(u() / (1.0 + Y / 2.0), share + 1.0);
        final Bond bond = eightMonths(NominalSwitch.WHEN_ALL_KNOWN);

        assertThat(dirty(bond, settle, Y, published(YearMonth.of(2027, 2)))).isCloseTo(expected, within(DMO));
        // Ex-dividend, the interest accrued is less the whole dividend: (t/s - 1) x d1.
        assertThat(Linkers.value(bond, Linkers.yield(bond, settle, Y), published(YearMonth.of(2027, 2)),
                Measures.ACCRUED)).isCloseTo(-share * C / 2.0 * known(LocalDate.of(2027, 5, 22)), within(1e-10));
    }

    @Test
    @DisplayName("with a lag of 8 months turns nominal once every payment left is known, with one or two of them")
    void eightMonthSwitch() {
        final LocalDate penultimate = LocalDate.of(2027, 5, 22);
        final double v = 1.0 / (1.0 + Y / 2.0);
        final double last = (C / 2.0 + 100.0) * known(MATURITY);
        final Bond bond = eightMonths(NominalSwitch.WHEN_ALL_KNOWN);
        final Scenario scenario = published(YearMonth.of(2027, 3));

        // 22 April is 30 of 181 days before the dividend of May, and 1 June 174 of 184 before the redemption.
        assertThat(dirty(bond, LocalDate.of(2027, 4, 22), Y, scenario))
                .isCloseTo((C / 2.0 * known(penultimate) + last * v) * Math.pow(v, 30.0 / 181.0), within(DMO));
        assertThat(dirty(bond, LocalDate.of(2027, 5, 14), Y, scenario))
                .isCloseTo(last * Math.pow(v, 8.0 / 181.0 + 1.0), within(DMO));
        assertThat(dirty(bond, LocalDate.of(2027, 6, 1), Y, scenario))
                .isCloseTo(last * Math.pow(v, 174.0 / 184.0), within(DMO));
        assertRoundTrip(bond, LocalDate.of(2027, 6, 1), Y, scenario);
    }

    @Test
    @DisplayName("with a lag of 3 months accrues the ratio of settlement after the ex-dividend date too")
    void threeMonthExDividend() {
        final LocalDate settle = LocalDate.of(2026, 5, 15);
        final Bond bond = threeMonths(NominalSwitch.NONE);

        assertThat(Linkers.value(bond, Linkers.yield(bond, settle, Y), published(YearMonth.of(2026, 3)),
                Measures.ACCRUED)).isCloseTo(-7.0 / 181.0 * C / 2.0 * ratio(settle), within(1e-10));
    }

    @Test
    @DisplayName("needs no projection to ask whether the payments are known")
    void publishedAlone() {
        final LocalDate settle = LocalDate.of(2026, 4, 20);
        final Scenario scenario = published(YearMonth.of(2026, 3));

        assertThat(dirty(threeMonths(NominalSwitch.WHEN_ALL_KNOWN), settle, Y, scenario))
                .isEqualTo(dirty(threeMonths(NominalSwitch.NONE), settle, Y, scenario));
        assertThat(dirty(eightMonths(NominalSwitch.WHEN_ALL_KNOWN), settle, Y, scenario))
                .isEqualTo(dirty(eightMonths(NominalSwitch.NONE), settle, Y, scenario));
    }

    @Test
    @DisplayName("of a unit of account stays real until the month of the last payment is complete")
    void dailySwitch() {
        final Leg leg = threeMonths(NominalSwitch.NONE).getTerms().leg().toBuilder().setIndexation(
                Linkers.indexation(new UnitOfAccount(), new IndexBase.Level(1.0)).build()).build();
        final Bond bond = Bond.builder().setMarket(Linkers.GILTS).setLeg(leg)
                .setQuotation(Quotations.real(NominalSwitch.WHEN_ALL_KNOWN)).build();
        final LocalDate settle = LocalDate.of(2027, 11, 1);
        final Map<LocalDate, Double> values = new TreeMap<>();
        settle.datesUntil(LocalDate.of(2027, 11, 26)).forEach(date ->
                values.put(date, 2.0 + date.getDayOfMonth() / 100.0));
        final Scenario part = Scenario.of(Linkers.INDEX, DailyIndexPath.of(Linkers.INDEX, values));
        LocalDate.of(2027, 11, 26).datesUntil(LocalDate.of(2027, 12, 1)).forEach(date -> values.put(date, 2.5));
        final Scenario whole = Scenario.of(Linkers.INDEX, DailyIndexPath.of(Linkers.INDEX, values));
        final double discounted = (C / 2.0 + 100.0) * Math.pow(1.0 + Y / 2.0, -21.0 / 184.0);

        // The bond is ex-dividend from 12 November, so at the 1st both the coupon and the principal are to come.
        assertThat(dirty(bond, settle, Y, part)).isCloseTo(discounted * 2.01, within(DMO));
        assertThat(dirty(bond, settle, Y, whole)).isCloseTo(discounted * 2.22, within(DMO));
    }

    /// Each of the three, for a bond whose payments grow with an index of 2.4% a year that the scenario projects.
    static List<Quotation> quotations() {
        return List.of(Quotations.real(NominalSwitch.NONE), Quotations.real(NominalSwitch.WHEN_ALL_KNOWN),
                Quotations.realYield(), Quotations.assumedInflation(0.024, NominalSwitch.NONE),
                Quotations.assumedInflation(0.024, NominalSwitch.WHEN_ALL_KNOWN));
    }

    /// Those of the money cash flows.
    static List<Quotation> nominalQuotations() {
        return List.of(Quotations.NOMINAL, Quotations.OUTSTANDING,
                Quotations.formulaAccrual(DayCounts.ACTUAL_ACTUAL_ICMA, DayCounts.ACTUAL_365_FIXED));
    }

    private static Bond.Builder seven(final Quotation quotation, final LocalDate maturity) {
        return Bond.builder().setMarket(Linkers.GILTS).setFirstSettleDate(START).setMaturityDate(maturity)
                .setAnnualRate(0.07).setIndexation(Linkers.indexation(Linkers.DAILY,
                        new IndexBase.ReferenceDate(START)).build()).setQuotation(quotation);
    }

    private static Scenario growing(final YearMonth last) {
        return Scenario.of(Linkers.INDEX, rpi(last).withAnnualGrowth(0.024));
    }

    /// A bond called at par in real terms is worth what one that matures on the day is. Before the switch and after,
    /// the yields of both are of one kind, since the index to November 2027 is known in the second.
    @ParameterizedTest
    @MethodSource({"quotations", "nominalQuotations"})
    @DisplayName("prices a call at the real par as it does a maturity on the day")
    void called(final Quotation quotation) {
        final Bond callable = seven(quotation, MATURITY).addOption(new EmbeddedFullCallOption(100.0,
                new EuropeanOptionStyle(CALL, 0), false)).build();
        final Bond matures = seven(quotation, CALL).build();
        for (final YearMonth last : List.of(YearMonth.of(2024, 12), YearMonth.of(2027, 9))) {
            final Scenario scenario = growing(last);

            assertThat(Linkers.value(callable, Linkers.yield(callable, SETTLED, Y), scenario,
                    Measures.PRICE_TO_WORST)).isCloseTo(Linkers.value(matures, Linkers.yield(matures, SETTLED, Y),
                            scenario, Measures.PRICE), within(DMO));
            assertThat(spread(callable, scenario)).isCloseTo(spread(matures, scenario), within(DMO));
        }
    }

    @Test
    @DisplayName("on what is outstanding is the bond's without the index times its ratio, its call price too")
    void calledAfterRepayment() {
        final Bond.Builder builder = Bond.builder().setMarket(Linkers.GILTS).setFirstSettleDate(START)
                .setMaturityDate(MATURITY).setAnnualRate(0.07)
                .setPrincipal(new EqualInstalments(LocalDate.of(2024, 11, 22))).setQuotation(Quotations.OUTSTANDING)
                .addOption(new EmbeddedFullCallOption(100.0, new EuropeanOptionStyle(CALL, 0), false));
        final Bond plain = builder.copy().build();
        final Bond indexed = builder.copy().setIndexation(Linkers.flat()).build();

        final double worst = toWorst(plain, SETTLED, Linkers.at(120.0));
        assertThat(worst).isLessThan(toWorst(builder.copy().setOptions(List.of()).build(), SETTLED,
                Linkers.at(120.0)) - 0.1);
        assertThat(toWorst(indexed, SETTLED, Linkers.at(120.0))).isCloseTo(1.2 * worst, within(DMO));
    }

    @Test
    @DisplayName("on a discount margin is a floater's times its ratio, its call price too")
    void calledFloater() {
        final Leg leg = Floaters.leg(START, MATURITY, Floaters.treasuryCoupon(0.01), Calendars.WEEKENDS_ONLY);
        final EmbeddedFullCallOption option = new EmbeddedFullCallOption(100.0, new EuropeanOptionStyle(CALL, 0),
                false);
        final Bond plain = Floaters.note(leg).toBuilder().addOption(option).build();
        final Bond indexed = Floaters.note(leg.toBuilder().setIndexation(Linkers.flat()).build()).toBuilder()
                .addOption(option).build();
        final Scenario scenario = Linkers.at(120.0).overrideFactor(Floaters.INDEX,
                new ConstantRatePath(0.03, Floaters.ACT_360, 0.25));

        // Worth more than par at 2% than to the call, so the call is the worst.
        final double worst = Linkers.value(plain, Linkers.yield(plain, SETTLED, 0.02), scenario,
                Measures.PRICE_TO_WORST);
        assertThat(worst).isLessThan(Linkers.value(plain, Linkers.yield(plain, SETTLED, 0.02), scenario,
                Measures.PRICE) - 0.1);
        assertThat(Linkers.value(indexed, Linkers.yield(indexed, SETTLED, 0.02), scenario, Measures.PRICE_TO_WORST))
                .isCloseTo(1.2 * worst, within(DMO));
    }

    /// The money value on a curve of 3%, at no spread.
    private static double spread(final Bond bond, final Scenario scenario) {
        final BondMarket market = bond.getMarket();
        final Scenario curve = scenario.overrideFactor(market.getDiscountCurveSymbol(),
                new ZeroRateCurve.Builder().setBaseDate(SETTLED).setBasis(InterestRateBases.DEFAULT)
                        .addPoint(0.5, 0.03).addPoint(40.0, 0.03).build());
        return Linkers.value(bond, new ZSpreadQuote(0.0, market.getDiscountCurveSymbol(), SETTLED, SETTLED, market),
                curve, Measures.PRESENT_VALUE);
    }

    /// A call 61 of 181 days into a period, on 22 July 2026: 7% of a real 100 for the days gone, and par, all at the
    /// ratio of the day. On the DMO's time the day is 1 + 61/184 periods after 22 May.
    @Test
    @DisplayName("counts the interest due at a call inside a period at the ratio of the day")
    void calledInsidePeriod() {
        final LocalDate settle = LocalDate.of(2026, 5, 22);
        final LocalDate call = LocalDate.of(2026, 7, 22);
        final double periods = 61.0 / 184.0;
        final double due = 100.0 + 3.5 * periods;
        final double real = due * Math.pow(1.0 + Y / 2.0, -periods);
        final Scenario scenario = published(YearMonth.of(2026, 3));
        final EmbeddedFullCallOption option = new EmbeddedFullCallOption(100.0, new EuropeanOptionStyle(call, 0),
                false);

        final Bond quotedReal = seven(Quotations.real(NominalSwitch.NONE), MATURITY).addOption(option).build();
        assertThat(toWorst(quotedReal, settle, scenario)).isCloseTo(real, within(DMO));

        final Bond quotedNominal = seven(Quotations.realYield(), MATURITY).addOption(option).build();
        assertThat(toWorst(quotedNominal, settle, scenario)).isCloseTo(real * ratioOf(settle), within(DMO));

        // July reads the indexes of April and May, one and two months after the last published.
        final Bond assumed = seven(Quotations.assumedInflation(PI, NominalSwitch.NONE), MATURITY).addOption(option)
                .build();
        final double april = level(YearMonth.of(2026, 3)) * Math.pow(1.03, 1.0 / 12.0);
        final double may = level(YearMonth.of(2026, 3)) * Math.pow(1.03, 2.0 / 12.0);
        final double projected = (april + 21.0 / 31.0 * (may - april)) / unrounded(START);
        assertThat(toWorst(assumed, settle, scenario))
                .isCloseTo(real * projected * Math.pow(1.03, -periods / 2.0), within(DMO));
    }

    private static double toWorst(final Bond bond, final LocalDate settle, final Scenario scenario) {
        return Linkers.value(bond, Linkers.yield(bond, settle, Y), scenario, Measures.PRICE_TO_WORST);
    }

    private static double unrounded(final LocalDate date) {
        final YearMonth month = YearMonth.from(date).minusMonths(3);
        return level(month) + (date.getDayOfMonth() - 1.0) / date.lengthOfMonth()
                * (level(month.plusMonths(1)) - level(month));
    }

    private static double ratioOf(final LocalDate date) {
        return unrounded(date) / unrounded(START);
    }

    /// The index at its base, so each of the three is the bond without it.
    @ParameterizedTest(name = "at {0} of the base")
    @ValueSource(doubles = {1.0, 1.3})
    @DisplayName("with an index that stands still is the nominal bond's, in real terms or times its ratio")
    void still(final double ratio) {
        final Bond nominal = Bond.builder().setMarket(Linkers.GILTS).setFirstSettleDate(START)
                .setMaturityDate(MATURITY).setAnnualRate(0.0125).build();
        final double price = Linkers.value(nominal, Linkers.yield(nominal, CALL.minusDays(30), Y), Scenario.empty(),
                Measures.PRICE);
        final Scenario scenario = Linkers.at(100.0 * ratio);
        final Bond.Builder linker = nominal.toBuilder().setIndexation(Linkers.flat());

        assertPriced(linker.setQuotation(Quotations.real(NominalSwitch.NONE)).build(), scenario, price, price * ratio);
        assertPriced(linker.setQuotation(Quotations.realYield()).build(), scenario, price * ratio, price * ratio);
        assertPriced(linker.setQuotation(Quotations.assumedInflation(0.0, NominalSwitch.NONE)).build(), scenario,
                price * ratio, price * ratio);
        assertPriced(linker.setQuotation(Quotations.NOMINAL).build(), scenario, price * ratio, price * ratio);
    }

    private static void assertPriced(final Bond bond, final Scenario scenario, final double price,
            final double money) {
        final Analysis analysis = Linkers.analyze(bond, Linkers.yield(bond, CALL.minusDays(30), Y), scenario,
                Measures.PRICE, Measures.PRESENT_VALUE, Measures.ACCRUED);
        assertThat(analysis.get(Measures.PRICE)).isCloseTo(price, within(DMO));
        assertThat(analysis.get(Measures.PRESENT_VALUE) - analysis.get(Measures.ACCRUED)).isCloseTo(money,
                within(DMO));
    }

    @Test
    @DisplayName("of a bond without coupons is of its one indexed payment")
    void zero() {
        final Bond nominal = Bond.builder().setMarket(Linkers.GILTS).setFirstSettleDate(START)
                .setMaturityDate(MATURITY).setOfferingYield(Y).build();
        final double price = Linkers.value(nominal, Linkers.yield(nominal, CALL, Y), Scenario.empty(), Measures.PRICE);
        for (final Quotation quotation : List.of(Quotations.realYield(), Quotations.real(NominalSwitch.NONE),
                Quotations.assumedInflation(0.0, NominalSwitch.NONE))) {
            final Bond strip = nominal.toBuilder().setIndexation(Linkers.flat()).setQuotation(quotation).build();

            assertThat(dirty(strip, CALL, Y, Linkers.at(130.0))).isCloseTo(1.3 * price, within(DMO));
        }
    }

    @Test
    @DisplayName("keeps the growth of assumed inflation on the bond's basis for a yield on another")
    void otherBasis() {
        final Bond bond = eightMonths(NominalSwitch.NONE);
        final LocalDate settle = LocalDate.of(2027, 6, 1);
        final double amount = (C / 2.0 + 100.0) * level(YearMonth.of(2027, 2))
                / level(YearMonth.from(START).minusMonths(8)) * Math.pow(1.03, 1.0 / 12.0);
        final YieldQuote quote = new YieldQuote(Y, settle, settle, bond.getMarket(),
                TestLegs.basis(DayCounts.ACTUAL_365_FIXED));

        // 174 days, on simple interest by the calendar, and 174/184 of a half-year for the growth.
        // The coupon's own index is not published either, so the scenario projects it for the accrued interest, which
        // is in the money and in the price alike.
        final Scenario scenario = Scenario.of(Linkers.INDEX, rpi(YearMonth.of(2027, 2)).withAnnualGrowth(0.05));
        assertThat(Linkers.value(bond, quote, scenario, Measures.PRESENT_VALUE))
                .isCloseTo(amount * Math.pow(1.03, -174.0 / 368.0) / (1.0 + Y * 174.0 / 365.0), within(DMO));
    }

    @Test
    @DisplayName("fails as MISSING_DATA where a month it needs is not published")
    void missingMonth() {
        final Bond bond = threeMonths(NominalSwitch.NONE);
        final MeasureResult<?> result = Linkers.analyze(bond, Linkers.yield(bond, LocalDate.of(2026, 4, 20), Y),
                published(YearMonth.of(2026, 1)), Measures.PRICE).result(Measures.PRICE);

        assertThat(failure(result)).isEqualTo(MeasureErrorKind.MISSING_DATA);
        assertThat(result.toString()).contains("TEST CPI").contains("2026-02");
    }

    @Test
    @DisplayName("leaves a base that the assumed inflation projects unrounded, as it does the level over it")
    void projectedBase() {
        final LocalDate base = LocalDate.of(2026, 6, 1);
        final IndexedLeg leg = new IndexedLeg(CashflowGenerator.generate(threeMonths(NominalSwitch.NONE).getTerms()
                .leg()).indexed().orElseThrow().realCashflows(), Linkers.indexation(new MonthReference(0),
                        new IndexBase.ReferenceDate(base)).setRounding(new IndexRounding(Rounding.halfUp(0),
                                Rounding.halfUp(2))).build());
        final Scenario assumed = Scenario.of(Linkers.INDEX, new AssumedPath(PublishedIndexPath.of(Linkers.INDEX,
                Map.of(YearMonth.of(2026, 5), 100.4)), 0.03));

        assertThat(leg.paymentRatio(base, assumed)).isEqualTo(1.0);
        assertThat(leg.paymentRatio(base.plusYears(1), assumed)).isCloseTo(1.03, within(1e-12));
        // The published level is rounded to 100, and the ratio of it to the projected base is not.
        assertThat(leg.paymentRatio(LocalDate.of(2026, 5, 1), assumed))
                .isCloseTo(100.0 / (100.4 * Math.pow(1.03, 1.0 / 12.0)), within(1e-12));
    }

    @Test
    @DisplayName("fails as MISSING_DATA where the accrued interest needs a month that only an assumption has")
    void accruedNotAssumed() {
        final Bond bond = eightMonths(NominalSwitch.NONE);
        final MeasureResult<?> result = Linkers.analyze(bond, Linkers.yield(bond, LocalDate.of(2027, 6, 1), Y),
                published(YearMonth.of(2027, 2)), Measures.PRICE).result(Measures.PRICE);

        assertThat(failure(result)).isEqualTo(MeasureErrorKind.MISSING_DATA);
        assertThat(result.toString()).contains("TEST CPI");
    }

    @ParameterizedTest
    @EnumSource(NominalSwitch.class)
    @DisplayName("assumes inflation of a monthly index only, whether or not every value is published")
    void dailyReference(final NominalSwitch nominal) {
        final Leg leg = threeMonths(NominalSwitch.NONE).getTerms().leg().toBuilder().setIndexation(
                Linkers.indexation(new UnitOfAccount(), new IndexBase.Level(1.0)).build()).build();
        final Bond bond = Bond.builder().setMarket(Linkers.GILTS).setLeg(leg)
                .setQuotation(Quotations.assumedInflation(PI, nominal)).build();
        final LocalDate settle = LocalDate.of(2027, 6, 1);
        final DailyIndexPath some = DailyIndexPath.of(Linkers.INDEX, Map.of(settle, 2.0));
        final DailyIndexPath all = DailyIndexPath.of(Linkers.INDEX, Map.of(settle, 2.0, MATURITY, 2.0,
                LocalDate.of(2027, 11, 30), 2.0));
        // Without the settlement date's own value, which the accrued interest reads.
        final DailyIndexPath none = DailyIndexPath.of(Linkers.INDEX, Map.of(settle.minusDays(1), 2.0));

        for (final DailyIndexPath path : List.of(some, all, none)) {
            final MeasureResult<?> result = Linkers.analyze(bond, Linkers.yield(bond, settle, Y),
                    Scenario.of(Linkers.INDEX, path), Measures.PRICE).result(Measures.PRICE);

            assertThat(failure(result)).isEqualTo(MeasureErrorKind.INVALID_INPUT);
            assertThat(result.toString()).contains("reference");
        }
    }

    private static MeasureErrorKind failure(final MeasureResult<?> result) {
        assertThat(result.isValue()).as(result.toString()).isFalse();
        return ((MeasureResult.Failure<?>) result).kind();
    }

    @Test
    @DisplayName("notes a deflation floor where the value counts it, and not for a real yield")
    void notes() {
        final Bond.Builder builder = Bond.builder().setMarket(Linkers.GILTS).setFirstSettleDate(START)
                .setMaturityDate(MATURITY).setAnnualRate(0.0125).setIndexation(Linkers.flat().toBuilder()
                        .setFloor(DeflationFloor.PRINCIPAL).build());
        final Bond amortizing = builder.copy().setPrincipal(new EqualInstalments(LocalDate.of(2024, 11, 22)))
                .setQuotation(Quotations.OUTSTANDING).build();

        assertThat(notes(builder.copy().setQuotation(Quotations.real(NominalSwitch.NONE)).build(), 101.0))
                .doesNotContain(MeasureNote.INTRINSIC_LIMITS);
        assertThat(notes(builder.copy().setQuotation(Quotations.real(NominalSwitch.WHEN_ALL_KNOWN)).build(),
                101.0))
                .doesNotContain(MeasureNote.INTRINSIC_LIMITS);
        assertThat(notes(builder.copy().setQuotation(Quotations.assumedInflation(PI, NominalSwitch.NONE)).build(),
                145.0))
                .contains(MeasureNote.INTRINSIC_LIMITS);
        assertThat(notes(builder.copy().build(), 121.0)).contains(MeasureNote.INTRINSIC_LIMITS);
        assertThat(notes(amortizing, 121.0)).contains(MeasureNote.INTRINSIC_LIMITS);
        final Bond real = builder.copy().setQuotation(Quotations.real(NominalSwitch.NONE)).build();
        final Measure<Double> price = Measures.PRICE;
        assertThat(Linkers.analyze(real, Linkers.yield(real, CALL, Y), Linkers.at(120.0), price).getNotes(price))
                .doesNotContain(MeasureNote.INTRINSIC_LIMITS);
        final Measure<Double> value = Measures.PRESENT_VALUE;
        assertThat(Linkers.analyze(real, Linkers.yield(real, CALL, Y), Linkers.at(120.0), value).getNotes(value))
                .doesNotContain(MeasureNote.INTRINSIC_LIMITS);
        final BondMarket market = real.getMarket();
        final Scenario curve = Linkers.at(120.0).overrideFactor(market.getDiscountCurveSymbol(),
                Floaters.curve(CALL, 0.03, 0.03));
        assertThat(Linkers.analyze(real, new ZSpreadQuote(0.0, market.getDiscountCurveSymbol(), CALL, CALL, market),
                curve, value).getNotes(value)).contains(MeasureNote.INTRINSIC_LIMITS);
    }

    /// The notes of a yield that was found.
    private static Set<MeasureNote> notes(final Bond bond, final double price) {
        final Analysis analysis = Linkers.analyze(bond, Linkers.price(bond, CALL, price), Linkers.at(120.0),
                Measures.YIELD);
        assertThat(analysis.get(Measures.YIELD)).isFinite();
        return analysis.getNotes(Measures.YIELD);
    }

    @Test
    @DisplayName("refuses a bond that it cannot be of, naming the part")
    void refused() {
        final Bond.Builder nominal = Bond.builder().setMarket(Linkers.GILTS).setFirstSettleDate(START)
                .setMaturityDate(MATURITY).setAnnualRate(0.0125);
        for (final Quotation quotation : quotations()) {
            refused(() -> nominal.copy().setQuotation(quotation).build(), "indexation");
        }
        final Bond.Builder linker = nominal.copy().setIndexation(Linkers.flat());
        refused(() -> linker.copy().setQuotation(Quotations.toStatedMaturity()).build(), "indexation");
        refused(() -> linker.copy().setQuotation(Quotations.simpleYield(DayCounts.ACTUAL_365_FIXED,
                DayCounts.ACTUAL_365_FIXED)).build(), "indexation");
        refused(() -> nominal.copy().setIndexation(Linkers.flat().toBuilder().setUplift(UpliftPayment.WITH_COUPONS)
                .setFloor(DeflationFloor.PRINCIPAL_AND_COUPONS_RATCHET).build())
                .setQuotation(Quotations.assumedInflation(PI, NominalSwitch.NONE)).build(), "uplift");
        final BondTerms terms = linker.build().getTerms();
        refused(() -> Bond.of(new BondTerms(terms.market(), terms.leg(), List.of(), Optional.empty(),
                terms.priceConvention(), Quotations.assumedInflation(PI, NominalSwitch.NONE),
                terms.settlementCalendar(), terms.offering())), "yieldBasis");
        refused(() -> Quotations.assumedInflation(-1.0, NominalSwitch.NONE), "annual");
        refused(() -> Quotations.assumedInflation(Double.NaN, NominalSwitch.NONE), "annual");
        refused(() -> Quotations.assumedInflation(Double.POSITIVE_INFINITY, NominalSwitch.NONE), "annual");
    }

    private static void refused(final ThrowingCallable call, final String name) {
        assertThatIllegalArgumentException().isThrownBy(call).withMessageStartingWith(name);
    }

    /// A 2% gilt-like linker of 2020 to 2030, quoted in real terms.
    private static Bond.Builder tenYears(final NominalSwitch nominalSwitch) {
        return Bond.builder().setMarket(Linkers.GILTS).setFirstSettleDate(LocalDate.of(2020, 1, 15))
                .setMaturityDate(LocalDate.of(2030, 1, 15)).setAnnualRate(0.02).setIndexation(Linkers.flat())
                .setQuotation(Quotations.real(nominalSwitch));
    }

    /// Levels published from October 2019 to a month, each 0.2 above the one before it.
    private static Map<YearMonth, Double> publishedTo(final YearMonth last) {
        final Map<YearMonth, Double> levels = new TreeMap<>();
        for (YearMonth month = YearMonth.of(2019, 10); !month.isAfter(last); month = month.plusMonths(1)) {
            levels.put(month, 100.0 + 0.2 * levels.size());
        }
        return levels;
    }

    private static Scenario published(final Map<YearMonth, Double> levels) {
        return Scenario.of(Linkers.INDEX, PublishedIndexPath.of(Linkers.INDEX, levels));
    }

    @Test
    @DisplayName("a prepared bond is priced on its real yield from published levels, and only its z-spread needs more")
    void preparedOnPublishedLevels() {
        final LocalDate settle = LocalDate.of(2025, 1, 15);
        final Bond bond = tenYears(NominalSwitch.NONE).build();
        final Scenario scenario = published(publishedTo(YearMonth.of(2024, 11))).overrideFactor(
                bond.getMarket().getDiscountCurveSymbol(), Floaters.curve(settle, 0.03, 0.03));
        final PreparedInstrument prepared = PricingEngine.of(PricingContext.forInstrument(bond, scenario))
                .prepare(bond, settle, settle);

        assertThat(prepared.priceFromYield(0.015)).isEqualTo(Linkers.value(bond, Linkers.yield(bond, settle, 0.015),
                scenario, Measures.PRICE));
        assertThat(prepared.yieldFromPrice(prepared.priceFromYield(0.015))).isCloseTo(0.015, within(1e-9));
        assertThatExceptionOfType(MissingFactorException.class).isThrownBy(() -> prepared.priceFromZSpread(0.01));
        assertThatExceptionOfType(MissingFactorException.class).isThrownBy(() -> prepared.zSpreadFromPrice(100.0));
    }

    @Test
    @DisplayName("a zero that has matured is worth nothing, whether or not its redemption's level is known")
    void maturedZero() {
        final LocalDate settle = LocalDate.of(2030, 3, 1);
        final Bond zero = Bond.builder().setMarket(Linkers.GILTS).setFirstSettleDate(LocalDate.of(2020, 1, 15))
                .setMaturityDate(LocalDate.of(2030, 1, 15)).setOfferingYield(0.01).setIndexation(Linkers.flat())
                .build();

        assertThat(Linkers.value(zero, Linkers.yield(zero, settle, 0.02), Scenario.empty(), Measures.PRICE)).isZero();
    }

    @Test
    @DisplayName("the yield stays real while the level that a call would pay is missing")
    void switchNeedsTheLevelOfACall() {
        final LocalDate settle = LocalDate.of(2025, 1, 15);
        final Map<YearMonth, Double> known = publishedTo(YearMonth.of(2029, 12));
        final Map<YearMonth, Double> gap = new TreeMap<>(known);
        gap.remove(YearMonth.of(2027, 1));

        // The levels of the call of 1 April 2027 are January's and February's, which no payment reads.
        final EmbeddedFullCallOption call = new EmbeddedFullCallOption(100.0,
                new EuropeanOptionStyle(LocalDate.of(2027, 4, 1), 0), false);
        assertThat(toWorst(NominalSwitch.WHEN_ALL_KNOWN, call, settle, gap))
                .isEqualTo(toWorst(NominalSwitch.NONE, call, settle, gap));
        assertThat(toWorst(NominalSwitch.WHEN_ALL_KNOWN, call, settle, known))
                .isNotCloseTo(toWorst(NominalSwitch.NONE, call, settle, known), within(0.01));
        // One that can no longer be exercised needs none.
        final LocalDate later = LocalDate.of(2027, 7, 15);
        assertThat(toWorst(NominalSwitch.WHEN_ALL_KNOWN, call, later, gap))
                .isEqualTo(toWorst(NominalSwitch.WHEN_ALL_KNOWN, call, later, known));
        // Nor does a defeased one.
        final EmbeddedFullCallOption defeased = new EmbeddedFullCallOption(100.0,
                new EuropeanOptionStyle(LocalDate.of(2027, 4, 1), 0), true);
        assertThat(toWorst(NominalSwitch.WHEN_ALL_KNOWN, defeased, settle, gap))
                .isEqualTo(toWorst(NominalSwitch.WHEN_ALL_KNOWN, defeased, settle, known));
        // Nor does one after the last payment, which the walk leaves out.
        final EmbeddedFullCallOption late = new EmbeddedFullCallOption(100.0,
                new EuropeanOptionStyle(LocalDate.of(2031, 4, 1), 0), false);
        assertThat(toWorst(NominalSwitch.WHEN_ALL_KNOWN, late, settle, known))
                .isEqualTo(toWorst(NominalSwitch.WHEN_ALL_KNOWN, defeased, settle, known));
    }

    private static double toWorst(final NominalSwitch nominalSwitch, final EmbeddedFullCallOption call,
            final LocalDate settle, final Map<YearMonth, Double> levels) {
        final Bond bond = tenYears(nominalSwitch).addOption(call).build();
        return Linkers.value(bond, Linkers.yield(bond, settle, 0.01), published(levels), Measures.PRICE_TO_WORST);
    }
}
