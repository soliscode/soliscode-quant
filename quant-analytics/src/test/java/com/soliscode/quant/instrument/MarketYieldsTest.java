/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.instrument;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.calc.CashflowYieldCalculations;
import com.soliscode.quant.calc.YieldAnalysis;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.EmbeddedPrerefunding;
import com.soliscode.quant.option.style.EuropeanOptionStyle;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.time.daycount.DayCounts;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// Bonds price and yield by their market's convention (F-006 R-25): each bond is built in its market and priced
/// through its own methods. The expected figures are those of the convention tests, from 31 CFR 356 Appendix B or
/// worked outside this code with Python's `decimal` module (task #29's reference script), here for a notional of
/// 100, so prices per notional are prices per 100.
@DisplayName("Tests for bonds priced by their market's yield convention")
class MarketYieldsTest {

    private static final double WORKED = 1e-9;
    private static final Scenario NONE = Scenario.empty();

    @Test
    @DisplayName("A Treasury note prices by the street convention on actual days: 101.449016 at 4.3%")
    void testTreasuryNote() {
        final BondMarket market = Markets.US_TREASURY_BOND_MARKET;
        final FixedCouponBond bond = FixedCouponBond.builder()
                .setMarket(market)
                .setFirstSettleDate(date(2023, 5, 15))
                .setMaturityDate(date(2033, 5, 15))
                .setAnnualRate(0.045)
                .setOriginalNotional(100.0)
                .build();
        final LocalDate settle = date(2024, 7, 22);

        final double price = bond.priceFromYield(new YieldQuote(0.043, date(2024, 7, 19), settle, market), NONE);

        assertThat(price).isCloseTo(101.449016289885, within(WORKED));
        assertThat(bond.yieldFromPrice(new PriceQuote(101.449016289885, date(2024, 7, 19), settle, market), NONE))
                .isCloseTo(0.043, within(1e-10));
        // 68 of 184 days of a 2.25 coupon.
        assertThat(bond.accruedInterest(settle, NONE)).isCloseTo(2.25 * 68 / 184, within(1e-12));
    }

    @Test
    @DisplayName("A corporate bond prices by the street convention on 30/360: 103.841528 at 4.25%")
    void testCorporateBond() {
        final BondMarket market = Markets.US_CORPORATE_BOND_MARKET;
        final FixedCouponBond bond = FixedCouponBond.builder()
                .setMarket(market)
                .setFirstSettleDate(date(2020, 1, 15))
                .setMaturityDate(date(2030, 1, 15))
                .setAnnualRate(0.05)
                .setOriginalNotional(100.0)
                .build();

        final double price = bond.priceFromYield(new YieldQuote(0.0425, date(2024, 3, 8), date(2024, 3, 10),
                market), NONE);

        assertThat(price).isCloseTo(103.841528364433, within(WORKED));
    }

    @Test
    @DisplayName("A callable municipal bond prices to the lower of call and maturity: 103.114771 to its 2026 call")
    void testCallableMunicipal() {
        final BondMarket market = Markets.US_MUNICIPAL_BOND_MARKET;
        final FixedCouponBond bond = municipalCallable(market);
        final YieldQuote quote = new YieldQuote(0.032, date(2024, 6, 12), date(2024, 6, 14), market);

        final YieldAnalysis analysis = bond.priceAnalysisFromYield(quote, NONE);

        assertThat(bond.priceFromYield(quote, NONE)).isCloseTo(103.114771144841, within(WORKED));
        assertThat(analysis.getPrice()).isCloseTo(103.114771144841, within(WORKED));
        assertThat(analysis.getPriceToDate()).isEqualTo(date(2026, 4, 1));
    }

    @Test
    @DisplayName("The analysis's derivative in the yield matches a finite difference of the present value")
    void testAnalysisDerivative() {
        final BondMarket market = Markets.US_MUNICIPAL_BOND_MARKET;
        final FixedCouponBond bond = municipalCallable(market);
        final double h = 1e-6;

        final double derivative = bond.priceAnalysisFromYield(quote(0.032, market), NONE)
                .getPresentValueDerivatives().getPartialDerivative(1);
        final double difference = (bond.presentValueFromYield(quote(0.032 + h, market), NONE)
                - bond.presentValueFromYield(quote(0.032 - h, market), NONE)) / (2 * h);

        // A central difference with h = 1e-6 is accurate to about h² times the third derivative, far below 1e-4.
        assertThat(derivative).isCloseTo(difference, within(1e-4));
    }

    @Test
    @DisplayName("A pre-refunded municipal bond prices only to its pre-refunding: 104.774995 to 2027-04-01")
    void testPrerefundedMunicipal() {
        final BondMarket market = Markets.US_MUNICIPAL_BOND_MARKET;
        final FixedCouponBond bond = FixedCouponBond.builder()
                .setMarket(market)
                .setFirstSettleDate(date(2016, 4, 1))
                .setMaturityDate(date(2031, 4, 1))
                .setAnnualRate(0.05)
                .setOriginalNotional(100.0)
                .addOption(new EmbeddedPrerefunding(date(2027, 4, 1), 100.0))
                .build();

        assertThat(bond.priceFromYield(quote(0.032, market), NONE)).isCloseTo(104.774994699113, within(WORKED));
    }

    @Test
    @DisplayName("A Treasury zero within a year of issue is a bill and yields its investment rate: VI.D.2, 8.237%")
    void testTreasuryBill() {
        final BondMarket market = Markets.US_TREASURY_BOND_MARKET;
        final ZeroCouponBond bill = new ZeroCouponBond.BuilderBase()
                .setMarket(market)
                .setFirstSettleDate(date(1990, 6, 7))
                .setMaturityDate(date(1991, 6, 6))
                .setOriginalNotional(100.0)
                .setOfferingYield(0.08)
                .build();

        final double yield = bill.yieldFromPrice(new PriceQuote(92.265, date(1990, 6, 7), date(1990, 6, 7), market),
                NONE);

        assertThat(yield).isCloseTo(0.082373244, within(1e-9));
    }

    @Test
    @DisplayName("A municipal note prices by G-33(b)(i)(A) on its actual/365 basis: 100.175562 at 2.9%")
    void testMunicipalNote() {
        final BondMarket market = Markets.US_MUNICIPAL_BOND_MARKET;
        final InterestAtMaturityBond note = InterestAtMaturityBond.newBuilder()
                .setMarket(market)
                .setFirstSettleDate(date(2024, 7, 1))
                .setMaturityDate(date(2025, 6, 30))
                .setAnnualRate(0.0325)
                .setDayCount(DayCounts.ACTUAL_365_FIXED)
                .setOriginalNotional(100.0)
                .setOfferingYield(0.0325)
                .build();

        final double price = note.priceFromYield(new YieldQuote(0.029, date(2024, 11, 27), date(2024, 12, 2),
                market), NONE);

        assertThat(price).isCloseTo(100.175561701422, within(WORKED));
    }

    @Test
    @DisplayName("A bond given a yield basis other than its market's keeps day-count discounting")
    void testOtherYieldBasisKeepsTodaysPath() {
        final BondMarket market = Markets.US_TREASURY_BOND_MARKET;
        final FixedCouponBond bond = FixedCouponBond.builder()
                .setMarket(market)
                .setFirstSettleDate(date(2023, 5, 15))
                .setMaturityDate(date(2033, 5, 15))
                .setAnnualRate(0.045)
                .setOriginalNotional(100.0)
                .setYieldBasis(InterestRateBases.DEFAULT)
                .build();
        final YieldQuote quote = new YieldQuote(0.043, date(2024, 7, 19), date(2024, 7, 22), market);

        final double expected = CashflowYieldCalculations.priceFromYield(bond.getCashflows(), quote.getTradeDate(),
                quote.getSettleDate(), 0.043, InterestRateBases.DEFAULT, bond.getOptions(), bond.getOptionConvention(),
                PriceConvention.CLEAN_PRICE, NONE);

        assertThat(bond.priceFromYield(quote, NONE)).isEqualTo(expected);
    }

    @Test
    @DisplayName("An explicit first regular date keeps the schedule's grid, counted back from maturity")
    void testExplicitFirstRegularDate() {
        // The schedule anchors the regular dates at maturity, 2030-08-30, so the coupons fall on 28 February and 30
        // August, counted by FINRA's 30/360: Excel PRICE on that grid, A = 167 days of 180.
        final BondMarket market = Markets.US_CORPORATE_BOND_MARKET;
        final FixedCouponBond bond = FixedCouponBond.builder()
                .setMarket(market)
                .setFirstSettleDate(date(2025, 1, 15))
                .setFirstRegularDate(date(2025, 2, 28))
                .setMaturityDate(date(2030, 8, 30))
                .setAnnualRate(0.05)
                .setOriginalNotional(100.0)
                .build();
        final LocalDate settle = date(2025, 8, 15);

        assertThat(bond.accruedInterest(settle, NONE)).isCloseTo(2.319444444444, within(WORKED));
        assertThat(bond.priceFromYield(new YieldQuote(0.05, date(2025, 8, 14), settle, market), NONE))
                .isCloseTo(99.997924528209, within(WORKED));
    }

    @Test
    @DisplayName("An explicit last regular date makes an odd last period: 99.078137 settled before it at 4.6%")
    void testExplicitLastRegularDate() {
        final BondMarket market = Markets.US_CORPORATE_BOND_MARKET;
        final FixedCouponBond bond = FixedCouponBond.builder()
                .setMarket(market)
                .setFirstSettleDate(date(2020, 3, 1))
                .setLastRegularDate(date(2028, 9, 1))
                .setMaturityDate(date(2028, 12, 20))
                .setAnnualRate(0.04)
                .setOriginalNotional(100.0)
                .build();

        assertThat(bond.priceFromYield(new YieldQuote(0.046, date(2027, 5, 7), date(2027, 5, 10), market), NONE))
                .isCloseTo(99.078137415900, within(WORKED));
    }

    @Test
    @DisplayName("An end-of-month bond paying 28 February and 31 August counts SF E.1's 30/360: 103.328966 at 4.5%")
    void testEndOfMonthRoll() {
        final BondMarket market = Markets.US_CORPORATE_BOND_MARKET;
        final FixedCouponBond bond = FixedCouponBond.builder()
                .setMarket(market)
                .setFirstSettleDate(date(2021, 8, 31))
                .setMaturityDate(date(2031, 8, 31))
                .setAnnualRate(0.05)
                .setOriginalNotional(100.0)
                .build();

        assertThat(bond.priceFromYield(new YieldQuote(0.045, date(2023, 8, 28), date(2023, 8, 29), market), NONE))
                .isCloseTo(103.328965629958, within(WORKED));
    }

    @Test
    @DisplayName("A notional of 1,000,000 and a dirty price: the price scales, and yield and analysis round-trip")
    void testNotionalAndDirtyPrice() {
        final BondMarket market = Markets.US_TREASURY_BOND_MARKET;
        final FixedCouponBond bond = FixedCouponBond.builder()
                .setMarket(market)
                .setFirstSettleDate(date(2023, 5, 15))
                .setMaturityDate(date(2033, 5, 15))
                .setAnnualRate(0.045)
                .setOriginalNotional(1_000_000.0)
                .setPriceConvention(PriceConvention.DIRTY_PRICE)
                .build();
        final LocalDate trade = date(2024, 7, 19);
        final LocalDate settle = date(2024, 7, 22);
        // The clean 101.449016289885 per 100, plus 68 of 184 days of 2.25, times 10,000.
        final double dirty = (101.449016289885 + 2.25 * 68 / 184) * 10_000.0;

        assertThat(bond.accruedInterest(settle, NONE)).isCloseTo(2.25 * 68 / 184 * 10_000.0, within(1e-8));
        assertThat(bond.priceFromYield(new YieldQuote(0.043, trade, settle, market), NONE))
                .isCloseTo(dirty, within(1e-5));
        assertThat(bond.yieldFromPrice(new PriceQuote(dirty, trade, settle, market), NONE))
                .isCloseTo(0.043, within(1e-10));
        final YieldAnalysis analysis = bond.yieldAnalysisFromPrice(new PriceQuote(dirty, trade, settle, market), NONE);
        assertThat(analysis.getYield()).isCloseTo(0.043, within(1e-10));
        assertThat(analysis.getPrice()).isCloseTo(dirty, within(1e-5));
        assertThat(analysis.getPriceToDate()).isEqualTo(date(2033, 5, 15));
    }

    @Test
    @DisplayName("A call priced for a notional of 1,000,000 is a call at 100 per 100: 103.114771 to it, per 100")
    void testCallPriceScaling() {
        final BondMarket market = Markets.US_MUNICIPAL_BOND_MARKET;
        final FixedCouponBond bond = FixedCouponBond.builder()
                .setMarket(market)
                .setFirstSettleDate(date(2016, 4, 1))
                .setMaturityDate(date(2031, 4, 1))
                .setAnnualRate(0.05)
                .setOriginalNotional(1_000_000.0)
                .addFullCallOption()
                    .setPrice(1_000_000.0)
                    .setExerciseStyle(new EuropeanOptionStyle(date(2026, 4, 1), 30))
                    .done()
                .build();

        assertThat(bond.priceFromYield(quote(0.032, market), NONE)).isCloseTo(1_031_147.71144841, within(1e-4));
    }

    private static FixedCouponBond municipalCallable(final BondMarket market) {
        return FixedCouponBond.builder()
                .setMarket(market)
                .setFirstSettleDate(date(2016, 4, 1))
                .setMaturityDate(date(2031, 4, 1))
                .setAnnualRate(0.05)
                .setOriginalNotional(100.0)
                .addFullCallOption()
                    .setPrice(100.0)
                    .setExerciseStyle(new EuropeanOptionStyle(date(2026, 4, 1), 30))
                    .done()
                .build();
    }

    private static YieldQuote quote(final double yield, final BondMarket market) {
        return new YieldQuote(yield, date(2024, 6, 12), date(2024, 6, 14), market);
    }
}
