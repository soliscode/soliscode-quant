/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument.convention;

import java.time.LocalDate;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.instrument.ZeroCouponBond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.pricing.PricingContext;
import com.soliscode.quant.pricing.TestEngines;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// The street convention (SSCM, F-006 requirements R-01 to R-08) through Treasury and corporate bonds built in their
/// markets. Each figure is worked outside the code from the formula of the requirement it tests, with Python's
/// `decimal` at 40 digits: v = 1/(1 + Y/M), A and E counted by hand (actual days for Treasuries, 31 CFR Part 356,
/// Appendix B's "r" and "s"; FINRA Rule 11620(b)'s 30/360 with E = 360/M = 180 for corporates). The working is in
/// each test's comment.
@DisplayName("The street convention, through Treasury and corporate bonds")
class StreetConventionBondTest {

    /// The double arithmetic of a price summed over a few dozen discount factors, far finer than any printed figure.
    private static final double PRICE_TOLERANCE = 1e-10;

    /// R-08: the yield back from a price, to within 1e-10 of the yield priced. The US markets solve to 1e-12 (F-006
    /// design section 3.7), and the price's last bits move the yield by less than 1e-13.
    private static final double YIELD_TOLERANCE = 1e-10;

    private static final BondMarket TREASURY = Markets.US_TREASURY_BOND_MARKET;
    private static final BondMarket CORPORATE = Markets.US_CORPORATE_BOND_MARKET;

    private static YieldQuote yieldQuote(final double yield, final LocalDate settle, final BondMarket market) {
        return new YieldQuote(yield, settle.minusDays(1), settle, market);
    }

    private static PriceQuote priceQuote(final double price, final LocalDate settle, final BondMarket market) {
        return new PriceQuote(price, settle.minusDays(1), settle, market);
    }

    private static FixedCouponBond.Builder bond(final BondMarket market, final LocalDate dated,
            final LocalDate maturity, final double rate) {
        return FixedCouponBond.builder()
            .setMarket(market)
            .setFirstSettleDate(dated)
            .setMaturityDate(maturity)
            .setAnnualRate(rate);
    }

    /// A 6% corporate bond, 15 March 2025 to 15 March 2030, semiannual.
    private static FixedCouponBond corporate() {
        return bond(CORPORATE, LocalDate.of(2025, 3, 15), LocalDate.of(2030, 3, 15), 0.06).build();
    }

    /// Asserts the price at a yield and the yield back from that price (R-08).
    private static void assertPriceAndYield(final FixedCouponBond bond, final LocalDate settle, final double yield,
            final double expectedPrice) {
        final double price = bond.priceFromQuote(yieldQuote(yield, settle, bond.getMarket()), Scenario.empty());
        assertEquals(expectedPrice, price, PRICE_TOLERANCE);
        assertEquals(yield, bond.yieldFromQuote(priceQuote(expectedPrice, settle, bond.getMarket()),
            Scenario.empty()), YIELD_TOLERANCE);
    }

    @Test
    @DisplayName("R-01, R-08: a corporate bond with more than one period to redemption, and its yield back")
    void corporateMoreThanOnePeriod() {
        // Settled 21 June 2027 in the period 15 March to 15 September 2027: A = 30*3 + 6 = 96 by 30/360, E = 180,
        // N = 6 coupons of 3. At 5.5%, P = 100 v^(5 + 84/180) + sum_{K=1..6} 3 v^(K - 1 + 84/180) - 3 * 96/180 =
        // 101.24287353149026.
        assertPriceAndYield(corporate(), LocalDate.of(2027, 6, 21), 0.055, 101.24287353149026);
    }

    @Test
    @DisplayName("R-02, R-08: a corporate bond in its final period is priced by simple interest")
    void corporateFinalPeriod() {
        // Settled 10 December 2029 in the final period 15 September 2029 to 15 March 2030: A = 85, E = 180.
        // P = 103/(1 + (95/180)(0.0275)) - 3 * 85/180 = 100.10978962739864.
        assertPriceAndYield(corporate(), LocalDate.of(2029, 12, 10), 0.055, 100.10978962739864);
    }

    @Test
    @DisplayName("R-03: a Treasury note's short first coupon is prorated and discounted over the fraction to it")
    void treasuryShortFirst() {
        // A 4% note dated 3 June 2025, first coupon 15 November 2025, due 15 November 2027. SSCM: "the first coupon
        // is prorated, 100*(C/f)*(days in odd period / E). Discount it using the fractional period DSC/E." E is the
        // quasi-coupon period 15 May to 15 November 2025, 184 days, and the odd period 165 days, so the first coupon
        // is 2 * 165/184 = 1.7934782608695652. Settled 10 July 2025: DSC = 128 days, A = 37 days from the dated date
        // (R-03's reading). At 4.25%, P = 2(165/184) v^(128/184) + sum_{K=2..5} 2 v^(K - 1 + 128/184)
        // + 100 v^(4 + 128/184) - 2 * 37/184 = 99.44549886223004.
        final FixedCouponBond note = bond(TREASURY, LocalDate.of(2025, 6, 3), LocalDate.of(2027, 11, 15), 0.04)
            .build();
        final LocalDate settle = LocalDate.of(2025, 7, 10);
        assertEquals(1.7934782608695652, note.getCashflows().getFirst().getCashAmount(Scenario.empty(), 100.0),
            PRICE_TOLERANCE);
        assertEquals(0.40217391304347826, note.accruedInterest(settle, Scenario.empty()), PRICE_TOLERANCE);
        assertPriceAndYield(note, settle, 0.0425, 99.44549886223004);
    }

    @Test
    @DisplayName("R-03, R-07: a corporate bond's short first coupon on 30/360 with E = 180")
    void corporateShortFirst() {
        // A 6% bond dated 10 June 2025, first coupon 15 September 2025, due 15 September 2028. The odd period is
        // 95 days by 30/360, so the first coupon is 3 * 95/180 = 1.5833333333333333. Settled 1 July 2025: A = 21
        // from the dated date, DSC = 74 (106 days from the quasi-coupon date 15 March). At 5.5%,
        // P = 3(95/180) v^(74/180) + sum_{K=2..7} 3 v^(K - 1 + 74/180) + 100 v^(6 + 74/180) - 3 * 21/180 =
        // 101.45712533494907.
        final FixedCouponBond bond = bond(CORPORATE, LocalDate.of(2025, 6, 10), LocalDate.of(2028, 9, 15), 0.06)
            .build();
        final LocalDate settle = LocalDate.of(2025, 7, 1);
        assertEquals(1.5833333333333333, bond.getCashflows().getFirst().getCashAmount(Scenario.empty(), 100.0),
            PRICE_TOLERANCE);
        assertEquals(0.35, bond.accruedInterest(settle, Scenario.empty()), PRICE_TOLERANCE);
        assertPriceAndYield(bond, settle, 0.055, 101.45712533494907);
    }

    @Test
    @DisplayName("R-04: a Treasury note's long first coupon accrues across each quasi-coupon period")
    void treasuryLongFirst() {
        // A 4% note dated 3 March 2025, first coupon 15 November 2025, due 15 November 2027. SSCM: "split the period
        // into 'quasi-coupon' periods. Accrue across each one, and discount the long coupon over the combined
        // fraction." The quasi-coupon periods are 15 November 2024 to 15 May 2025 (181 days, of which 73 from the
        // dated date) and 15 May to 15 November 2025 (184), so the first coupon is 2(73/181 + 1) =
        // 2.806629834254144.
        final FixedCouponBond note = bond(TREASURY, LocalDate.of(2025, 3, 3), LocalDate.of(2027, 11, 15), 0.04)
            .setFirstRegularDate(LocalDate.of(2025, 11, 15))
            .build();
        assertEquals(2.806629834254144, note.getCashflows().getFirst().getCashAmount(Scenario.empty(), 100.0),
            PRICE_TOLERANCE);

        // Settled 1 April 2025, in the first quasi-coupon period, 137 days into it and 29 from the dated date: the
        // first coupon is 1 + 44/181 periods away. At 4.25%, P = c1 v^(1 + 44/181) + sum_{k=1..4} 2 v^(1 + 44/181
        // + k) + 100 v^(5 + 44/181) - 2 * 29/181 = 99.3714603806961.
        final LocalDate april = LocalDate.of(2025, 4, 1);
        assertEquals(0.32044198895027624, note.accruedInterest(april, Scenario.empty()), PRICE_TOLERANCE);
        assertPriceAndYield(note, april, 0.0425, 99.3714603806961);

        // Settled 1 August 2025, 78 days into the second: accrued 2(73/181 + 78/184) = 1.6544559212106654, and the
        // first coupon 106/184 periods away: P = c1 v^(106/184) + sum_{k=1..4} 2 v^(106/184 + k)
        // + 100 v^(4 + 106/184) - 1.6544559212106654 = 99.44551658726782.
        final LocalDate august = LocalDate.of(2025, 8, 1);
        assertEquals(1.6544559212106654, note.accruedInterest(august, Scenario.empty()), PRICE_TOLERANCE);
        assertPriceAndYield(note, august, 0.0425, 99.44551658726782);
    }

    @Test
    @DisplayName("R-04, R-07: a corporate bond's long first coupon on 30/360")
    void corporateLongFirst() {
        // A 6% bond dated 20 January 2025, first coupon 15 September 2025, due 15 September 2028. The quasi-coupon
        // periods are 15 September 2024 to 15 March 2025, 55 days of it from the dated date by 30/360, and 15 March
        // to 15 September 2025, so the first coupon is 3(55/180 + 1) = 3.9166666666666667. Settled 10 February
        // 2025, 145 days into the first quasi-coupon period and 20 from the dated date: at 5.5%,
        // P = c1 v^(1 + 35/180) + sum_{k=1..6} 3 v^(1 + 35/180 + k) + 100 v^(7 + 35/180) - 3 * 20/180 =
        // 101.5920726951896.
        final FixedCouponBond bond = bond(CORPORATE, LocalDate.of(2025, 1, 20), LocalDate.of(2028, 9, 15), 0.06)
            .setFirstRegularDate(LocalDate.of(2025, 9, 15))
            .build();
        final LocalDate settle = LocalDate.of(2025, 2, 10);
        assertEquals(3.9166666666666667, bond.getCashflows().getFirst().getCashAmount(Scenario.empty(), 100.0),
            PRICE_TOLERANCE);
        assertEquals(0.3333333333333333, bond.accruedInterest(settle, Scenario.empty()), PRICE_TOLERANCE);
        assertPriceAndYield(bond, settle, 0.055, 101.5920726951896);
    }

    @Test
    @DisplayName("R-05: a Treasury note's odd last period, settled in it and before it")
    void treasuryOddLast() {
        // A 4% note from 15 May 2025, last regular coupon 15 May 2027, due 31 August 2027. SSCM: "treat it as a
        // fractional final period. The final cash flow is RV plus the prorated coupon, discounted with simple
        // interest if settlement falls within that period." The quasi-coupon period 15 May to 15 November 2027 is
        // 184 days and the odd period 108, so the final cash flow is 100 + 2 * 108/184 = 101.17391304347826.
        final FixedCouponBond note = bond(TREASURY, LocalDate.of(2025, 5, 15), LocalDate.of(2027, 8, 31), 0.04)
            .setLastRegularDate(LocalDate.of(2027, 5, 15))
            .build();

        // Settled in it, 30 June 2027, A = 46: P = 101.17391304347826/(1 + (62/184)(0.02125)) - 2 * 46/184 =
        // 99.95462517031581.
        assertPriceAndYield(note, LocalDate.of(2027, 6, 30), 0.0425, 99.95462517031581);

        // Settled before it, 20 August 2026, A = 97 of 184 in the period 15 May to 15 November 2026 (the reading of
        // R-05): P = 2 v^(87/184) + 2 v^(1 + 87/184) + 101.17391304347826 v^(1 + 87/184 + 108/184) - 2 * 97/184 =
        // 99.75030569165251.
        assertPriceAndYield(note, LocalDate.of(2026, 8, 20), 0.0425, 99.75030569165251);
    }

    @Test
    @DisplayName("R-05, R-07: a corporate bond's odd last period on 30/360, settled in it")
    void corporateOddLast() {
        // A 6% bond from 15 March 2025, last regular coupon 15 March 2028, due 1 July 2028: the odd period is 106
        // days by 30/360, the final cash flow 100 + 3 * 106/180. Settled 20 April 2028, A = 35: at 5.5%,
        // P = (100 + 3 * 106/180)/(1 + (71/180)(0.0275)) - 3 * 35/180 = 100.09129328625145.
        final FixedCouponBond bond = bond(CORPORATE, LocalDate.of(2025, 3, 15), LocalDate.of(2028, 7, 1), 0.06)
            .setLastRegularDate(LocalDate.of(2028, 3, 15))
            .build();
        assertPriceAndYield(bond, LocalDate.of(2028, 4, 20), 0.055, 100.09129328625145);
    }

    @Test
    @DisplayName("R-06: a call between coupon dates ends an odd last period and pays the coupon accrued to it")
    void callBetweenCouponDates() {
        // A 4% note, 15 May 2025 to 15 May 2030, callable at 100 on 15 August 2028, priced to the lower of call and
        // maturity (ONLY_OPTIMAL_CALLS, set in the pricing context: the Treasury market's own convention never calls,
        // F-001 R-07). At 2% the call is the lower. The call pays 100 plus 2 * 92/184 = 1 accrued
        // from 15 May 2028 (92 of the 184 days to 15 November 2028).
        final FixedCouponBond note = bond(TREASURY, LocalDate.of(2025, 5, 15), LocalDate.of(2030, 5, 15), 0.04)
            .addFullCallOption()
                .setPrice(100.0)
                .setEuropeanOptionStyle()
                    .setExpirationDate(LocalDate.of(2028, 8, 15))
                    .setNoticeDays(0)
                    .done()
                .done()
            .build();
        final PricingContext toLower = TestEngines.withConvention(note, Scenario.empty(),
            OptionConventions.ONLY_OPTIMAL_CALLS);

        // Settled 20 August 2027 (A = 97, E = 184): to the call, P = 2 v^(87/184) + 2 v^(1 + 87/184) + 101 v^(1 +
        // 87/184 + 92/184) - 2 * 97/184 = 101.94384407525397; to maturity, sum_{k=0..5} 2 v^(87/184 + k) +
        // 100 v^(5 + 87/184) - 2 * 97/184 = 105.2975426977854.
        final LocalDate settle = LocalDate.of(2027, 8, 20);
        final Analysis toCall = TestEngines.analyze(toLower, note, yieldQuote(0.02, settle, TREASURY),
            Measures.PRICE, Measures.REDEMPTION_DATE);
        assertEquals(101.94384407525397, toCall.getDouble(Measures.PRICE), PRICE_TOLERANCE);
        assertEquals(LocalDate.of(2028, 8, 15), toCall.get(Measures.REDEMPTION_DATE));
        assertEquals(0.02, TestEngines.value(toLower, note, priceQuote(101.94384407525397, settle, TREASURY),
            Measures.YIELD), YIELD_TOLERANCE);

        // Settled 1 June 2028 in the call's period, A = 17: simple interest to the call (R-05 applied by R-06),
        // P = 101/(1 + (75/184)(0.01)) - 2 * 17/184 = 100.40520385950462, against 103.81274643858278 to maturity.
        final LocalDate june = LocalDate.of(2028, 6, 1);
        final Analysis inPeriod = TestEngines.analyze(toLower, note, yieldQuote(0.02, june, TREASURY), Measures.PRICE,
            Measures.REDEMPTION_DATE);
        assertEquals(100.40520385950462, inPeriod.getDouble(Measures.PRICE), PRICE_TOLERANCE);
        assertEquals(LocalDate.of(2028, 8, 15), inPeriod.get(Measures.REDEMPTION_DATE));
        assertEquals(103.81274643858278, TestEngines.value(TestEngines.withConvention(note, Scenario.empty(),
            OptionConventions.ALL_NEVER), note, yieldQuote(0.02, june, TREASURY), Measures.PRICE), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("R-01: settled on a coupon date, the buyer does not receive that date's coupon and pays no accrued")
    void corporateSettledOnCouponDate() {
        // The 6% corporate bond settled on its coupon date 15 September 2027: the coupon of that date goes to the
        // seller, A = 0, and N = 5 coupons remain (15 March 2028 to 15 March 2030), each a whole number of periods
        // away. At 5.5%, R-01 gives P = 100 v^(5 - 1 + 1) + sum_{K=1..5} 3 v^(K - 1 + 1) - 0 =
        // 101.15314546604603.
        final FixedCouponBond bond = corporate();
        final LocalDate settle = LocalDate.of(2027, 9, 15);
        assertEquals(0.0, bond.accruedInterest(settle, Scenario.empty()), PRICE_TOLERANCE);
        assertPriceAndYield(bond, settle, 0.055, 101.15314546604603);
    }

    @Test
    @DisplayName("R-01: a Treasury note settled on a coupon date is priced without that date's coupon")
    void treasurySettledOnCouponDate() {
        // A 4% note, 15 May 2025 to 15 May 2030, settled on its coupon date 15 November 2027 (a Monday): A = 0, and
        // N = 5 coupons remain, 15 May 2028 to 15 May 2030. At 4.25%, R-01 gives P = 100 v^5 + sum_{K=1..5} 2 v^K
        // = 99.41294902496503.
        final FixedCouponBond note = bond(TREASURY, LocalDate.of(2025, 5, 15), LocalDate.of(2030, 5, 15), 0.04)
            .build();
        final LocalDate settle = LocalDate.of(2027, 11, 15);
        assertEquals(0.0, note.accruedInterest(settle, Scenario.empty()), PRICE_TOLERANCE);
        assertPriceAndYield(note, settle, 0.0425, 99.41294902496503);
    }

    @Test
    @DisplayName("Settled on or after maturity nothing is left: no value and no redemption price")
    void nothingLeftAtOrAfterMaturity() {
        // The 6% corporate bond settled on its maturity date 15 March 2030, whose last coupon and principal are the
        // seller's, and the day after: the buyer receives nothing, so the value and the redemption price are zero
        // (PVAnalysis#getRedemptionPrice: "zero when there is no redemption: ... none left").
        for (final LocalDate settle : new LocalDate[] {LocalDate.of(2030, 3, 15), LocalDate.of(2030, 3, 16)}) {
            final Analysis analysis = corporate().analyze(yieldQuote(0.055, settle, CORPORATE),
                Set.of(Measures.PRESENT_VALUE, Measures.REDEMPTION_PRICE), Scenario.empty());
            assertEquals(0.0, analysis.getDouble(Measures.PRESENT_VALUE), PRICE_TOLERANCE);
            assertEquals(0.0, analysis.getDouble(Measures.REDEMPTION_PRICE), PRICE_TOLERANCE);
        }
    }

    @Test
    @DisplayName("R-02, R-05: settled on the last regular coupon date, the odd last period is priced simply")
    void corporateOddLastSettledOnItsStart() {
        // The odd-last bond of corporateOddLast settled on its last regular coupon date 15 March 2028: settlement is
        // in the final period [15 March 2028, 1 July 2028) with A = 0, so R-02: P = (100 + 3 * 106/180)/(1 +
        // (106/180)(0.0275)) - 0 = 100.14487603531695.
        final FixedCouponBond bond = bond(CORPORATE, LocalDate.of(2025, 3, 15), LocalDate.of(2028, 7, 1), 0.06)
            .setLastRegularDate(LocalDate.of(2028, 3, 15))
            .build();
        assertPriceAndYield(bond, LocalDate.of(2028, 3, 15), 0.055, 100.14487603531695);
    }

    @Test
    @DisplayName("R-06: settled on the coupon date that starts a call's period, the call is priced by simple interest")
    void callSettledOnStartOfItsPeriod() {
        // The callable note of callBetweenCouponDates settled on 15 May 2028, the start of the call's period: A = 0,
        // and to the call P = 101/(1 + (92/184)(0.01)) = 100.49751243781095, against sum_{K=1..4} 2 v^K + 100 v^4 =
        // 103.90196555171837 to maturity at 2%.
        final FixedCouponBond note = bond(TREASURY, LocalDate.of(2025, 5, 15), LocalDate.of(2030, 5, 15), 0.04)
            .addFullCallOption()
                .setPrice(100.0)
                .setEuropeanOptionStyle()
                    .setExpirationDate(LocalDate.of(2028, 8, 15))
                    .setNoticeDays(0)
                    .done()
                .done()
            .build();
        final LocalDate settle = LocalDate.of(2028, 5, 15);
        final Analysis toCall = TestEngines.analyze(TestEngines.withConvention(note, Scenario.empty(),
            OptionConventions.ONLY_OPTIMAL_CALLS), note, yieldQuote(0.02, settle, TREASURY), Measures.PRICE,
            Measures.REDEMPTION_DATE);
        assertEquals(100.49751243781095, toCall.getDouble(Measures.PRICE), PRICE_TOLERANCE);
        assertEquals(LocalDate.of(2028, 8, 15), toCall.get(Measures.REDEMPTION_DATE));
        assertEquals(103.90196555171837, TestEngines.value(TestEngines.withConvention(note, Scenario.empty(),
            OptionConventions.ALL_NEVER), note, yieldQuote(0.02, settle, TREASURY), Measures.PRICE), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("R-18a: a zero settled on a quasi-coupon date is priced to a call in that period by simple interest")
    void zeroSettledOnQuasiCouponDateBeforeCall() {
        // A corporate zero, 15 March 2025 to 15 March 2030, callable at 90 on 15 August 2028, priced to the lower
        // (the corporate market's ONLY_OPTIMAL_CALLS). Settled on the quasi-coupon date 15 March 2028, the call's
        // final half-year is [15 March 2028, 15 September 2028), so it is discounted by simple interest over its
        // 150 days (30/360) of 180: at 5%, P = 90/(1 + (150/180)(0.025)) = 88.16326530612245, below 100 v^4 =
        // 90.59506447997548 to maturity. Periodic discounting would give 90 v^(150/180) = 88.16697794328096.
        final ZeroCouponBond zero = ZeroCouponBond.newBuilder()
            .setMarket(CORPORATE)
            .setFirstSettleDate(LocalDate.of(2025, 3, 15))
            .setMaturityDate(LocalDate.of(2030, 3, 15))
            .setOfferingYield(0.05)
            .addFullCallOption()
                .setPrice(90.0)
                .setEuropeanOptionStyle()
                    .setExpirationDate(LocalDate.of(2028, 8, 15))
                    .setNoticeDays(0)
                    .done()
                .done()
            .build();
        final LocalDate settle = LocalDate.of(2028, 3, 15);
        final Analysis analysis = zero.analyze(yieldQuote(0.05, settle, CORPORATE),
            Set.of(Measures.PRICE, Measures.REDEMPTION_DATE), Scenario.empty());
        assertEquals(88.16326530612245, analysis.getDouble(Measures.PRICE), PRICE_TOLERANCE);
        assertEquals(LocalDate.of(2028, 8, 15), analysis.get(Measures.REDEMPTION_DATE));
        assertEquals(90.59506447997548, TestEngines.value(TestEngines.withConvention(zero, Scenario.empty(),
            OptionConventions.ALL_NEVER), zero, yieldQuote(0.05, settle, CORPORATE), Measures.PRICE), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("R-07: a corporate bond paying on month ends counts from the 30th after the end of February")
    void corporateMonthEndPrice() {
        // A 6% bond paying on 28/29 February and 31 August, 31 August 2025 to 31 August 2030, settled 15 March 2027:
        // FINRA Rule 11620(b)'s 30/360 with TBMA SF E.1's rule that a period starting on the last day of February
        // starts on the 30th, A = 15, E = 180, N = 7. At 5%, P = 100 v^(6 + 165/180) + sum_{K=1..7} 3 v^(K - 1 +
        // 165/180) - 3 * 15/180 = 103.13721827783711. Each regular coupon pays exactly 3, though 28 February to 31
        // August is 183 days by 30/360 ISDA.
        final FixedCouponBond bond = bond(CORPORATE, LocalDate.of(2025, 8, 31), LocalDate.of(2030, 8, 31), 0.06)
            .build();
        assertPriceAndYield(bond, LocalDate.of(2027, 3, 15), 0.05, 103.13721827783711);
        assertEquals(3.0, bond.getCashflows().get(3).getCashAmount(Scenario.empty(), 100.0), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("Duration and convexity are the derivatives of the bond's own price in its yield")
    void durationAndConvexityByFiniteDifferences() {
        // Central differences of the price: dP/dy ~ (P(y + h) - P(y - h))/2h with h = 1e-5, whose truncation error
        // P'''h^2/6 is below 1e-6 here and whose rounding error 1e-13/h is 1e-8, so 1e-6; and d2P/dy2 ~ (P(y + h)
        // - 2P(y) + P(y - h))/h^2 with h = 1e-4, truncation P''''h^2/12 below 1e-3 and rounding 1e-13/h^2 = 1e-5, so
        // 1e-3 on a convexity of some thousands. The accrued interest does not depend on the yield, so the clean
        // price's derivatives are the present value's.
        assertDerivatives(corporate(), LocalDate.of(2027, 6, 21), 0.055);
        assertDerivatives(corporate(), LocalDate.of(2029, 12, 10), 0.055);
        assertDerivatives(bond(TREASURY, LocalDate.of(2025, 3, 3), LocalDate.of(2027, 11, 15), 0.04)
            .setFirstRegularDate(LocalDate.of(2025, 11, 15)).build(), LocalDate.of(2025, 4, 1), 0.0425);
    }

    private static void assertDerivatives(final FixedCouponBond bond, final LocalDate settle, final double yield) {
        final BondMarket market = bond.getMarket();
        // The raw dP/dy and d2P/dy2, -PV x duration and PV x convexity (F-001 R-17).
        final Analysis analysis = bond.analyze(yieldQuote(yield, settle, market), Set.of(Measures.PRICE,
            Measures.PRESENT_VALUE, Measures.MODIFIED_DURATION, Measures.MODIFIED_CONVEXITY), Scenario.empty());
        final double h1 = 1e-5;
        final double slope = (bond.priceFromQuote(yieldQuote(yield + h1, settle, market), Scenario.empty())
            - bond.priceFromQuote(yieldQuote(yield - h1, settle, market), Scenario.empty())) / (2 * h1);
        assertEquals(slope, TestEngines.rawDuration(analysis, Measures.MODIFIED_DURATION), 1e-6);
        final double h2 = 1e-4;
        final double curvature = (bond.priceFromQuote(yieldQuote(yield + h2, settle, market), Scenario.empty())
            - 2 * analysis.getDouble(Measures.PRICE)
            + bond.priceFromQuote(yieldQuote(yield - h2, settle, market), Scenario.empty())) / (h2 * h2);
        assertEquals(curvature, TestEngines.rawConvexity(analysis, Measures.MODIFIED_CONVEXITY), 1e-3);
    }
}
