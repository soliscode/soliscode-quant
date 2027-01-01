/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.market.catalog.SwapMarkets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.ForwardRatePath;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.DiscountingModel;
import com.soliscode.quant.pricing.Measure;
import com.soliscode.quant.pricing.MeasureErrorKind;
import com.soliscode.quant.pricing.MeasureException;
import com.soliscode.quant.pricing.MeasureResult;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PreparedInstrument;
import com.soliscode.quant.pricing.PricingContext;
import com.soliscode.quant.pricing.PricingEngine;
import com.soliscode.quant.terms.Floaters;
import com.soliscode.quant.terms.Leg;
import com.soliscode.quant.terms.Side;
import com.soliscode.quant.terms.catalog.SwapTypes;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;
import com.soliscode.quant.time.series.DoubleDateSeries;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.within;

/// A swap's value, cash flows and measures (F-002 requirements R-39 and R-55, design sections 8.2 and 16). The figures
/// are worked from discount factors outside the library.
@DisplayName("Swap")
class SwapTest {

    private static final LocalDate TRADE = LocalDate.of(2026, 1, 13);
    /// A Thursday.
    private static final LocalDate START = LocalDate.of(2026, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2028, 1, 15);
    private static final double ROUNDING = 1e-12;

    /// The ends of a SOFR swap's periods, and their payments two business days later: 18 January 2027 and 17 January
    /// 2028 are holidays, and 15 January 2028 is a Saturday.
    private static final LocalDate END_1 = LocalDate.of(2027, 1, 15);
    private static final LocalDate PAID_1 = LocalDate.of(2027, 1, 20);
    private static final LocalDate END_2 = LocalDate.of(2028, 1, 18);
    private static final LocalDate PAID_2 = LocalDate.of(2028, 1, 20);

    private static final Symbol<RatePath> SOFR = Symbol.of("USD.SOFR", RatePath.class);

    private static Swap.Builder sofr() {
        return Swap.builder(SwapTypes.USD_SOFR_OIS).setHolidayCalendar(Calendars.US_FEDERAL_RESERVE)
                .setDateAdjustment(DateAdjustments.MODIFIED_FOLLOWING).setStartDate(START).setMaturityDate(MATURITY)
                .setFixedSide(Side.PAY).setFixedRate(0.04);
    }

    /// Discounted on zero rates of 3% to 5%, and projected on 3.2% to 5.1%, both from a date.
    private static Scenario twoCurves(final LocalDate date) {
        return Scenario.of(SwapMarkets.USD.getDiscountCurveSymbol(), Floaters.curve(date, 0.03, 0.05))
                .overrideFactor(SOFR, ForwardRatePath.overnight(SOFR, Floaters.curve(date, 0.032, 0.051),
                        DayCounts.ACTUAL_360, DoubleDateSeries.builder().build(), Calendars.SIFMA_US, date));
    }

    private static double discount(final LocalDate date) {
        return Swaps.factor(TRADE, 0.03, 0.05, date);
    }

    /// What one of the index's periods pays for a unit of notional.
    private static double compounded(final LocalDate from, final LocalDate to) {
        return Swaps.factor(TRADE, 0.032, 0.051, from) / Swaps.factor(TRADE, 0.032, 0.051, to) - 1.0;
    }

    private static double floatingValue() {
        return compounded(START, END_1) * discount(PAID_1) + compounded(END_1, END_2) * discount(PAID_2);
    }

    /// The value of a fixed rate of 1, on Actual/360 over 365 and 368 days.
    private static double annuity() {
        return 365.0 / 360.0 * discount(PAID_1) + 368.0 / 360.0 * discount(PAID_2);
    }

    private static MeasureResult.Failure<?> failure(final Analysis analysis, final Measure<?> measure) {
        return (MeasureResult.Failure<?>) analysis.result(measure);
    }

    /// A swap from 1 January 2026, of a fixed 5% a year against the index each quarter.
    private static Swap simple(final Side fixedSide, final int years) {
        final LocalDate maturity = Swaps.START.plusYears(years);
        return Swaps.swap(Swaps.leg(fixedSide, Swaps.START, maturity, Swaps.fixed(0.05),
                        Swaps.every(Period.ofYears(1))),
                Swaps.leg(fixedSide == Side.PAY ? Side.RECEIVE : Side.PAY, Swaps.START, maturity,
                        Swaps.floating(Floaters.INDEX, 0.0), Swaps.every(Period.ofMonths(3))));
    }

    @Test
    @DisplayName("With two curves and a payment lag, the value and the par rate are those worked from the factors")
    void twoCurvesAndALag() {
        final Scenario scenario = twoCurves(TRADE);
        final Swap swap = sofr().setNotional(10_000_000.0).build();

        assertThat(swap.parRate(TRADE, scenario)).isCloseTo(floatingValue() / annuity(), within(ROUNDING));
        assertThat(swap.presentValue(TRADE, scenario) / 100_000.0)
                .isCloseTo(100.0 * (floatingValue() - 0.04 * annuity()), within(1e-10));
        assertThat(swap.toBuilder().setFloatingSpread(0.001).build().parRate(TRADE, scenario))
                .isCloseTo(floatingValue() / annuity() + 0.001, within(ROUNDING));
    }

    @Test
    @DisplayName("A sterling swap on one curve, paid with no lag, has [P(T0) − P(Tn)] / Σ τP")
    void sonia() {
        final Symbol<RatePath> sonia = Symbol.of("GBP.SONIA", RatePath.class);
        final ZeroRateCurve curve = Floaters.curve(TRADE, 0.03, 0.05);
        final Scenario scenario = Scenario.of(SwapMarkets.GBP.getDiscountCurveSymbol(), curve).overrideFactor(sonia,
                ForwardRatePath.overnight(sonia, curve, DayCounts.ACTUAL_365_FIXED,
                        DoubleDateSeries.builder().build(), Calendars.LONDON, TRADE));
        final Swap swap = Swap.builder(SwapTypes.GBP_SONIA_OIS).setStartDate(START).setMaturityDate(MATURITY)
                .setFixedSide(Side.RECEIVE).setFixedRate(0.03).build();
        final LocalDate last = LocalDate.of(2028, 1, 17);

        assertThat(swap.parRate(TRADE, scenario)).isCloseTo((discount(START) - discount(last))
                / (discount(END_1) + 367.0 / 365.0 * discount(last)), within(ROUNDING));
    }

    /// EURIBOR's deposits start and end with the swap's periods once its path starts them two TARGET days after the
    /// fixing, so the floating leg is worth P(T0) − P(Tn). The fixed periods have 360 and 362 days on 30/360.
    @Test
    @DisplayName("A EURIBOR swap on one curve has [P(T0) − P(Tn)] / Σ τP, with its forwards from the reset")
    void euribor() {
        final Symbol<RatePath> euribor = Symbol.of("EUR.EURIBOR_6M", RatePath.class);
        final ZeroRateCurve curve = Floaters.curve(TRADE, 0.03, 0.05);
        final Scenario scenario = Scenario.of(SwapMarkets.EUR.getDiscountCurveSymbol(), curve).overrideFactor(euribor,
                Swaps.path(euribor, curve, Period.ofMonths(6)).startingAfter(2, Calendars.TARGET,
                        DateAdjustments.MODIFIED_FOLLOWING));
        final Swap swap = Swap.builder(SwapTypes.EUR_EURIBOR_6M).setStartDate(START).setMaturityDate(MATURITY)
                .setFixedSide(Side.PAY).setFixedRate(0.03).build();
        final LocalDate last = LocalDate.of(2028, 1, 17);

        assertThat(swap.parRate(TRADE, scenario)).isCloseTo((discount(START) - discount(last))
                / (discount(END_1) + 362.0 / 360.0 * discount(last)), within(ROUNDING));
    }

    @Test
    @DisplayName("A swap is worth minus its mirror, and is settled on the trade date")
    void mirror() {
        final Scenario scenario = twoCurves(TRADE);
        final Swap swap = sofr().build();
        final Swap mirror = swap.toBuilder().setFixedSide(Side.RECEIVE).build();

        assertThat(mirror.presentValue(TRADE, scenario)).isEqualTo(-swap.presentValue(TRADE, scenario));
        assertThat(mirror.parRate(TRADE, scenario)).isCloseTo(swap.parRate(TRADE, scenario), within(ROUNDING));
        assertThat(swap.settleDate(TRADE)).isEqualTo(TRADE);
        assertThat(swap.getCurrency()).isEqualTo(SwapMarkets.USD.getCurrency());
    }

    @Test
    @DisplayName("A period's payments are in the value on its last day and the day after, until they are made")
    void paymentsDueAfterTheirPeriod() {
        final Swap swap = sofr().setMaturityDate(END_1).build();
        for (final LocalDate date : List.of(END_1, END_1.plusDays(1))) {
            final DoubleDateSeries.Builder fixings = DoubleDateSeries.builder();
            for (LocalDate day = START; day.isBefore(date); day = day.plusDays(1)) {
                fixings.add(day, 0.03);
            }
            final Scenario scenario = Scenario.of(SwapMarkets.USD.getDiscountCurveSymbol(),
                    Floaters.curve(date, 0.03, 0.05)).overrideFactor(SOFR, ForwardRatePath.overnight(SOFR,
                    Floaters.curve(date, 0.03, 0.05), DayCounts.ACTUAL_360, fixings.build(), Calendars.SIFMA_US,
                    date));

            assertThat(swap.presentValue(date, scenario)).as(date.toString()).isCloseTo(100.0
                    * (compoundedAtThreePercent() - 0.04 * 365.0 / 360.0) * Swaps.factor(date, 0.03, 0.05, PAID_1),
                    within(1e-10));
        }
        assertThat(swap.presentValue(PAID_1, twoCurves(PAID_1))).isZero();
    }

    /// What the first period pays for a unit of notional where each business day's rate is 3%, held to the next.
    private static double compoundedAtThreePercent() {
        double factor = 1.0;
        LocalDate day = START;
        while (day.isBefore(END_1)) {
            LocalDate next = day.plusDays(1);
            while (!Calendars.SIFMA_US.isBusinessDay(next)) {
                next = next.plusDays(1);
            }
            factor *= 1.0 + 0.03 * ChronoUnit.DAYS.between(day, next) / 360.0;
            day = next;
        }
        return factor - 1.0;
    }

    @Test
    @DisplayName("A payment of a period that has ended needs its fixings")
    void fixingsOfAPastPeriod() {
        final Swap swap = sofr().setMaturityDate(END_1).build();

        assertThatExceptionOfType(MeasureException.class)
                .isThrownBy(() -> swap.presentValue(END_1, twoCurves(END_1)))
                .withCauseInstanceOf(MissingFactorException.class).withMessageContaining("USD.SOFR")
                .satisfies(e -> assertThat(e.getKind()).isEqualTo(MeasureErrorKind.MISSING_DATA));
    }

    @Test
    @DisplayName("After the last payment the value and its change are 0, and no ratio to it is given")
    void afterTheLastPayment() {
        final LocalDate date = Swaps.START.plusYears(1);
        final Scenario scenario = Swaps.scenario(Swaps.MARKET, Swaps.curveThrough(date, 0.95), Swaps.constant(0.03));
        final Swap swap = simple(Side.PAY, 1);
        final Analysis analysis = swap.analyze(Quote.ofOAS(0.0, date, Swaps.MARKET), Set.of(Measures.PRESENT_VALUE,
                Measures.EFFECTIVE_DV01, Measures.PAR_RATE, Measures.EFFECTIVE_DURATION,
                Measures.EFFECTIVE_CONVEXITY), scenario);

        assertThat(analysis.getDouble(Measures.PRESENT_VALUE)).isZero();
        assertThat(analysis.getDouble(Measures.EFFECTIVE_DV01)).isZero();
        assertThat(failure(analysis, Measures.PAR_RATE).kind()).isEqualTo(MeasureErrorKind.INVALID_INPUT);
        assertThat(failure(analysis, Measures.EFFECTIVE_DURATION).kind()).isEqualTo(MeasureErrorKind.NOT_APPLICABLE);
        assertThat(failure(analysis, Measures.EFFECTIVE_CONVEXITY).kind())
                .isEqualTo(MeasureErrorKind.NOT_APPLICABLE);
    }

    @Test
    @DisplayName("The curve measures are those of the swap's value on curves a basis point away")
    void curveMeasures() {
        final LocalDate date = Swaps.START;
        final ZeroRateCurve curve = Floaters.curve(date, 0.03, 0.05);
        final Scenario scenario = Swaps.scenario(Swaps.MARKET, curve, Swaps.path(Floaters.INDEX, curve,
                Period.ofMonths(3)));
        final Analysis analysis = simple(Side.PAY, 2).analyze(Quote.ofOAS(0.0, date, Swaps.MARKET),
                Set.of(Measures.PRICE, Measures.PRESENT_VALUE, Measures.EFFECTIVE_DV01, Measures.EFFECTIVE_DURATION,
                        Measures.EFFECTIVE_CONVEXITY, Measures.KEY_RATE_DV01), scenario);
        final double value = simpleValue(0.0);

        assertThat(analysis.getDouble(Measures.PRESENT_VALUE)).isCloseTo(value, within(1e-10));
        assertThat(analysis.getDouble(Measures.PRICE)).isEqualTo(analysis.getDouble(Measures.PRESENT_VALUE));
        assertThat(analysis.getDouble(Measures.EFFECTIVE_DV01))
                .isCloseTo((simpleValue(-0.0001) - simpleValue(0.0001)) / 2.0, within(1e-10));
        assertThat(analysis.getDouble(Measures.EFFECTIVE_DURATION))
                .isCloseTo((simpleValue(-0.0025) - simpleValue(0.0025)) / (2.0 * value * 0.0025), within(1e-8));
        assertThat(analysis.getDouble(Measures.EFFECTIVE_CONVEXITY)).isCloseTo((simpleValue(-0.0025)
                + simpleValue(0.0025) - 2.0 * value) / (value * 0.0025 * 0.0025), within(1e-5));
        // The key rates' shifts add up to a parallel one, and so do their first-order effects.
        assertThat(analysis.get(Measures.KEY_RATE_DV01).sum())
                .isCloseTo((simpleValue(-0.0001) - simpleValue(0.0001)) / 2.0, within(1e-7));
    }

    /// Two years of the index for a fixed 5%, paid: 100·[1 − P(2)] − 5·[P(1) + P(2)].
    private static double simpleValue(final double shift) {
        final double one = Swaps.factor(Swaps.START, 0.03 + shift, 0.05 + shift, Swaps.START.plusYears(1));
        final double two = Swaps.factor(Swaps.START, 0.03 + shift, 0.05 + shift, Swaps.START.plusYears(2));
        return 100.0 * (1.0 - two) - 5.0 * (one + two);
    }

    @Test
    @DisplayName("A yield, a spread and a life do not measure a swap")
    void notApplicable() {
        final Analysis analysis = simple(Side.PAY, 2).analyze(Quote.ofOAS(0.0, Swaps.START, Swaps.MARKET),
                Set.of(Measures.YIELD, Measures.Z_SPREAD, Measures.OAS, Measures.OAS_DURATION, Measures.DV01,
                        Measures.PRICE_TO_WORST, Measures.AVERAGE_LIFE, Measures.MAXIMUM_LIFE,
                        Measures.REDEMPTION_DATE, Measures.REDEMPTION_PRICE, Measures.Z_SPREAD_REDEMPTION_DATE),
                constants());

        for (final Measure<?> measure : analysis.getMeasures()) {
            assertThat(failure(analysis, measure).kind()).as(measure.getName())
                    .isEqualTo(MeasureErrorKind.NOT_APPLICABLE);
        }
    }

    private static Scenario constants() {
        return Swaps.scenario(Swaps.MARKET, Swaps.curveThrough(Swaps.START, 0.95, 0.90), Swaps.constant(0.03));
    }

    @Test
    @DisplayName("A price and a spread of 0 are quotes of a swap; another spread is invalid, and a yield gives nothing")
    void quotes() {
        final Swap swap = simple(Side.PAY, 2);
        final Scenario scenario = constants();
        final LocalDate date = Swaps.START;
        final double value = swap.presentValue(date, scenario);

        assertThat(swap.presentValueFromQuote(Quote.ofPrice(-1.5, date, Swaps.MARKET), scenario)).isEqualTo(-1.5);
        assertThat(swap.presentValueFromQuote(Quote.ofZSpread(0.0, date, Swaps.MARKET), scenario)).isEqualTo(value);
        assertThat(swap.presentValueFromQuote(Quote.ofOAS(0.0, date, Swaps.MARKET), scenario)).isEqualTo(value);
        for (final Quote quote : List.of(Quote.ofZSpread(0.01, date, Swaps.MARKET),
                Quote.ofOAS(0.01, date, Swaps.MARKET))) {
            assertThat(failure(swap.analyze(quote, Set.of(Measures.PRESENT_VALUE), scenario),
                    Measures.PRESENT_VALUE).kind()).isEqualTo(MeasureErrorKind.INVALID_INPUT);
        }
        for (final Quote quote : List.of(Quote.ofYield(0.04, date, Swaps.MARKET),
                Quote.ofSpread(0.01, Floaters.INDEX, date, Swaps.MARKET))) {
            assertThat(failure(swap.analyze(quote, Set.of(Measures.PRESENT_VALUE), scenario),
                    Measures.PRESENT_VALUE).kind()).isEqualTo(MeasureErrorKind.NOT_APPLICABLE);
        }
        // The effective measures are of the value on the curves, whatever price is quoted.
        final Measure<Double> dv01 = Measures.EFFECTIVE_DV01;
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(Swaps.scenario(Swaps.MARKET,
                Swaps.curveThrough(date, 0.95, 0.90), Swaps.path(Floaters.INDEX, Swaps.curveThrough(date, 0.95,
                        0.90), Period.ofMonths(3)))).setModel(DiscountingModel.INSTANCE).build());
        assertThat(engine.analyze(swap, Quote.ofPrice(-1.5, date, Swaps.MARKET), dv01).getDouble(dv01))
                .isEqualTo(engine.analyze(swap, Quote.ofOAS(0.0, date, Swaps.MARKET), dv01).getDouble(dv01));
    }

    @Test
    @DisplayName("The prepared swap prices at a spread of 0 alone, and refuses a yield")
    void prepared() {
        final Swap swap = simple(Side.PAY, 2);
        final Scenario scenario = constants();
        final PreparedInstrument prepared = PricingEngine.of(PricingContext.builder(scenario).build()).prepare(swap,
                Swaps.START, Swaps.START);

        assertThat(prepared.priceFromZSpread(0.0)).isCloseTo(swap.presentValue(Swaps.START, scenario),
                within(ROUNDING));
        assertThatIllegalArgumentException().isThrownBy(() -> prepared.priceFromZSpread(0.01))
                .withMessageStartingWith("spread");
        assertThatIllegalStateException().isThrownBy(() -> prepared.zSpreadFromPrice(1.0));
        assertThatIllegalStateException().isThrownBy(() -> prepared.priceFromYield(0.04));
        assertThatIllegalStateException().isThrownBy(() -> prepared.yieldFromPrice(1.0));
        assertThatIllegalStateException().isThrownBy(() -> prepared.discountMarginFromPrice(1.0));
        assertThatIllegalStateException().isThrownBy(() -> prepared.priceFromDiscountMargin(0.0));
    }

    @Test
    @DisplayName("The accrued interest is the legs', each on its side")
    void accrued() {
        final LocalDate date = Swaps.START.plusDays(30);
        final Scenario scenario = Swaps.scenario(Swaps.MARKET, Swaps.curveThrough(date, 0.95, 0.90),
                Swaps.constant(0.03));
        final Swap swap = simple(Side.PAY, 2);
        final Analysis analysis = swap.analyze(Quote.ofOAS(0.0, date, Swaps.MARKET), Set.of(Measures.ACCRUED,
                Measures.PRICE, Measures.PRESENT_VALUE), scenario);

        // To 31 January is 30 days, on Actual/360 and on 30/360 from the 1st.
        assertThat(analysis.getDouble(Measures.ACCRUED)).isCloseTo(100.0 * (0.03 - 0.05) * 30.0 / 360.0,
                within(ROUNDING));
        assertThat(analysis.getDouble(Measures.PRICE)).isEqualTo(analysis.getDouble(Measures.PRESENT_VALUE));
    }

    @Test
    @DisplayName("Its cash flows are each leg's in money, in the order they are paid, with the leg's number and sign")
    void cashflows() {
        final Swap swap = sofr().setNotional(1_000.0).build();
        final List<InstrumentCashflow> flows = swap.cashflows(twoCurves(TRADE));

        assertThat(flows).isSortedAccordingTo(Comparator.comparing(InstrumentCashflow::paymentDate));
        assertThat(flows).extracting(InstrumentCashflow::leg).containsExactly(0, 1, 0, 1);
        assertThat(flows).extracting(InstrumentCashflow::paymentDate).containsExactly(PAID_1, PAID_1, PAID_2, PAID_2);
        assertThat(flows).extracting(InstrumentCashflow::scheduledDate).containsExactly(END_1, END_1, END_2, END_2);
        assertThat(flows).extracting(InstrumentCashflow::kind).containsOnly(CashflowKind.INTEREST);
        assertThat(flows.get(0).amount()).isCloseTo(-40.0 * 365.0 / 360.0, within(1e-10));
        assertThat(flows.get(1).amount()).isCloseTo(1_000.0 * compounded(START, END_1), within(1e-10));
        assertThat(flows.get(2).amount()).isCloseTo(-40.0 * 368.0 / 360.0, within(1e-10));
        assertThat(flows.get(3).amount()).isCloseTo(1_000.0 * compounded(END_1, END_2), within(1e-10));
        assertThatNullPointerException().isThrownBy(() -> swap.cashflows(null)).withMessage("scenario");
    }

    @Test
    @DisplayName("The engine sees one schedule, in which no cash flow is principal or repays anything")
    void engineSchedule() {
        final Leg fixed = Swaps.worthPar(Side.PAY, Swaps.START, Swaps.START.plusYears(1));
        final Swap swap = Swaps.swap(fixed, Swaps.oneYear(Side.RECEIVE, Swaps.fixed(0.05)));
        final Scenario scenario = constants();

        assertThat(swap.getPricingTerms().getCashflows().stream()).hasSize(6).allSatisfy(flow -> {
            assertThat(flow.isPrincipal()).isFalse();
            assertThat(flow.getNotionalAmount(scenario, 100.0)).isZero();
            assertThat(flow.getScheduledDate()).isEqualTo(flow.getDate());
        });
        assertThat(swap.getPricingTerms().getCashflows().stream().mapToDouble(
                flow -> flow.getCashAmount(scenario, 7.0)).sum())
                .isCloseTo(5.0 - 100.0 - 3.0 * 365.0 / 360.0, within(ROUNDING));
        assertThat(swap.getPricingTerms().isSpreadMeasured()).isFalse();
        assertThat(swap.getPricingTerms().isNotionalRepaid()).isFalse();
    }
}
