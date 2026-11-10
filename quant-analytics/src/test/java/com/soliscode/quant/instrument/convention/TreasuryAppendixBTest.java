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
package com.soliscode.quant.instrument.convention;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.instrument.ZeroCouponBond;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// The worked examples of 31 CFR Part 356, Appendix B (F-006 `sources.md`, section 5), through bonds built in the
/// Treasury market (F-006 requirements R-10 to R-12 and R-23). Section VI's examples are reproduced to the places
/// they print; Section VI.A's and VI.C's are in `MarketConventionBondTest`. Every other figure is worked from the
/// section's formula with Python's `decimal` at 40 digits, outside the code; the working is in each test's comment.
@DisplayName("31 CFR Part 356, Appendix B, through Treasury bonds and bills")
class TreasuryAppendixBTest {

    /// The double arithmetic of a price or yield worked from a closed formula, far finer than any figure printed.
    private static final double TOLERANCE = 1e-12;

    /// Half a unit in the sixth place: Appendix B rounds prices per 100 to six places ("Purchase prices per $100 are
    /// rounded to six decimal places, using normal rounding procedures").
    private static final double SIX_PLACES = 5e-7;

    /// Half a unit in the ninth place, the places of VI.D.2's printed investment rate.
    private static final double NINE_PLACES = 5e-10;

    /// A bill's discount rate: simple discount on Actual/360 (VI.A and VI.C).
    private static final InterestRateBasis DISCOUNT_RATE = new InterestRateBasis(DayCounts.ACTUAL_360,
        CompoundingMethod.SIMPLE_DISCOUNT, Frequency.SEMIANNUAL);

    /// The "simple-interest money market yield computed on an actual/360 basis" (Section I.C).
    private static final InterestRateBasis MONEY_MARKET = new InterestRateBasis(DayCounts.ACTUAL_360,
        CompoundingMethod.SIMPLE, Frequency.SEMIANNUAL);

    private static ZeroCouponBond bill(final LocalDate issue, final LocalDate maturity) {
        return ZeroCouponBond.newBuilder()
            .setMarket(Markets.US_TREASURY_BOND_MARKET)
            .setFirstSettleDate(issue)
            .setMaturityDate(maturity)
            .setOfferingYield(0.08)
            .build();
    }

    private static PriceQuote price(final double value, final LocalDate settle) {
        return new PriceQuote(value, settle.minusDays(1), settle, Markets.US_TREASURY_BOND_MARKET);
    }

    private static YieldQuote yieldQuote(final double value, final LocalDate settle) {
        return new YieldQuote(value, settle.minusDays(1), settle, Markets.US_TREASURY_BOND_MARKET);
    }

    private static YieldQuote yieldQuote(final double value, final LocalDate settle, final InterestRateBasis basis) {
        return new YieldQuote(value, settle.minusDays(1), settle, Markets.US_TREASURY_BOND_MARKET, basis);
    }

    @Test
    @DisplayName("VI.D.1: a cash management bill's investment rate, price from discount rate and money-market yield")
    void billOfNotMoreThanHalfAYear() {
        // VI.D.1's example: "a cash management bill issued June 1, 1990, due June 21, 1990, with a price of
        // $99.559444 (computed from a discount rate of 7.930%) ... y = 365. ... (3) i = .080756. (4) i = 8.076%."
        final LocalDate issue = LocalDate.of(1990, 6, 1);
        final ZeroCouponBond bill = bill(issue, LocalDate.of(1990, 6, 21));

        // VI.A's formula gives the printed price: r = 20, P = 100(1 - .0793 * 20/360) = 99.559444 (six places).
        assertEquals(99.559444, bill.priceFromYield(yieldQuote(0.0793, issue, DISCOUNT_RATE), Scenario.empty()),
            SIX_PLACES);

        // i = ((100 - P)/P)(y/r) = (0.440556/99.559444)(365/20) = 0.08075725091433817 unrounded. The example rounds
        // its step (100 - P)/P to six places, .004425, and .004425 * 365/20 = .08075625 gives the printed .080756:
        // the printed figure holds within that step's rounding, 1.3e-6, and its percent, 8.076%, to three places.
        final double i = bill.yieldFromPrice(price(99.559444, issue), Scenario.empty());
        assertEquals(0.08075725091433817, i, TOLERANCE);
        assertEquals(0.080756, i, 1.3e-6);
        assertEquals(8.076, i * 100, 5e-4);

        // Price from the investment rate, VI.D.1 solved for P: P = 100/(1 + i * r/y) at the printed i = .080756,
        // 100/(1 + .080756 * 20/365) = 99.55945079406436.
        assertEquals(99.55945079406436, bill.priceFromYield(yieldQuote(0.080756, issue), Scenario.empty()), TOLERANCE);

        // The money-market yield (I.C), ((100 - P)/P)(360/r) = (0.440556/99.559444)(360/20) = 0.07965098720318285.
        assertEquals(0.07965098720318285, bill.yieldFromPrice(price(99.559444, issue), MONEY_MARKET,
            Scenario.empty()), TOLERANCE);
    }

    @Test
    @DisplayName("VI.D.2: a 52-week bill's investment rate, its price from it, and its discount rate")
    void billOfMoreThanHalfAYear() {
        // VI.D.2's example: "a 52-week bill issued June 7, 1990, due June 6, 1991, with a price of $92.265000
        // (computed from a discount rate of 7.65%) ... r = 364 ... y = 365. ... (5) i = .082373244 or (6) i =
        // 8.237%." The root i = (-b + sqrt(b^2 - 4ac))/2a, a = r/2y - .25, b = r/y, c = (P - 100)/P, is
        // 0.08237324412482056.
        final LocalDate issue = LocalDate.of(1990, 6, 7);
        final ZeroCouponBond bill = bill(issue, LocalDate.of(1991, 6, 6));
        final double i = bill.yieldFromPrice(price(92.265, issue), Scenario.empty());
        assertEquals(0.082373244, i, NINE_PLACES);
        assertEquals(0.08237324412482056, i, 1e-11);

        // Price from the investment rate, VI.D.2's P[1 + (r - y/2)(i/y)](1 + i/2) = 100 solved for P at the printed
        // i: 100/((1 + 182.5 * .082373244/365)(1 + .082373244/2)) = 92.26500001103189, the printed 92.265000 to six
        // places.
        final double p = bill.priceFromYield(yieldQuote(0.082373244, issue), Scenario.empty());
        assertEquals(92.26500001103189, p, 1e-10);
        assertEquals(92.265, p, SIX_PLACES);

        // The discount rate the price was computed from (VI.C): ((100 - P)/100)(360/r) = 7.735/100 * 360/364 =
        // .0765 exactly.
        assertEquals(0.0765, bill.yieldFromPrice(price(92.265, issue), DISCOUNT_RATE, Scenario.empty()), TOLERANCE);
    }

    @Test
    @DisplayName("VI.D: y is 366 when the year after the issue date holds 29 February")
    void yearOf366Days() {
        // VI.D.1's definition of y: "Now suppose the issue date of a 26-week bill is March 1, 2019. The date 1 year
        // ahead is March 1, 2020. That 1-year period from the issue date of the bill contains 'February 29,'
        // therefore y = 366." To 30 August 2019, r = 182: at 98.75, i = (1.25/98.75)(366/182) =
        // 0.02545555710112672.
        final LocalDate issue = LocalDate.of(2019, 3, 1);
        final ZeroCouponBond bill = bill(issue, LocalDate.of(2019, 8, 30));
        assertEquals(0.02545555710112672, bill.yieldFromPrice(price(98.75, issue), Scenario.empty()), TOLERANCE);
    }

    @Test
    @DisplayName("Section II Example A: settled on a coupon date, the secondary-market price is the auction's")
    void sectionTwoExampleA() {
        // Section II.A's example: an 8 3/4% bond issued 15 May 1990, due 15 May 2020, at a yield of 8.84% gives
        // P = 99.057893. Settled on its issue date, a coupon date, r/s = 0 in P[1 + (r/s)(i/2)] = (C/2)(r/s) +
        // (C/2)a_n + 100v^n with n = 60, so P = 4.375 a_60 + 100 v^60 = 99.05789263398987 at v = 1/1.0442, which is
        // SSCM's periodic formula with A = 0 (requirements R-01; D-10 leaves the auction rule out, and here the two
        // agree).
        final LocalDate issue = LocalDate.of(1990, 5, 15);
        final FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(Markets.US_TREASURY_BOND_MARKET)
            .setFirstSettleDate(issue)
            .setMaturityDate(LocalDate.of(2020, 5, 15))
            .setAnnualRate(0.0875)
            .build();
        final double p = bond.priceFromYield(yieldQuote(0.0884, issue), Scenario.empty());
        assertEquals(99.057893, p, SIX_PLACES);
        assertEquals(99.05789263398987, p, 1e-10);
        // And the yield back from the printed price: dP/di is about -950 here, so the price's six places hold the
        // yield to 1e-9.
        assertEquals(0.0884, bond.yieldFromPrice(price(99.057893, issue), Scenario.empty()), 1e-9);
    }

    @Test
    @DisplayName("Section I.D.3: a long first coupon accrues in two half-year periods, each by its own daily decimal")
    void accruedInterestOverTwoHalfYears() {
        // I.D.3: "If a reopened bond or note has a long first interest payment period ... the accrued interest will
        // fall into two separate half-year periods. A separate daily interest decimal must be multiplied by the
        // respective number of days in each half-year period during which interest has accrued." The 8 1/2% note of
        // Section II's Example C, dated 1 March 1990 with its first coupon on 15 November 1990, settled 1 August
        // 1990: 75 days of the half-year 15 November 1989 to 15 May 1990 (181 days) and 78 of the half-year 15 May
        // to 15 November 1990 (184 days), so 4.25 * (75/181 + 78/184) = 3.562680158539515. (I.D.4's rounding to
        // five places for $1,000 par is a presentation step the calculation leaves out.)
        final FixedCouponBond note = FixedCouponBond.builder()
            .setMarket(Markets.US_TREASURY_BOND_MARKET)
            .setFirstSettleDate(LocalDate.of(1990, 3, 1))
            .setMaturityDate(LocalDate.of(1995, 5, 15))
            .setFirstRegularDate(LocalDate.of(1990, 11, 15))
            .setAnnualRate(0.085)
            .build();
        assertEquals(3.562680158539515, note.accruedInterest(LocalDate.of(1990, 8, 1), Scenario.empty()),
            TOLERANCE);
    }
}
