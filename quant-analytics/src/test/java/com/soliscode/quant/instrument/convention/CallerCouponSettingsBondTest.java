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
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;

/// A bond's own coupon settings win over its market's convention (F-006 requirements D-12, design section 10): the
/// coupon basis's compounding (10.1), a coupon day count the caller sets (10.2), and periods that are not 1 to 12
/// whole months (10.3). Each figure is worked outside the code with Python's `decimal` at 40 digits from the rule
/// the test cites; the working is in each test's comment. Under SSCM's periodic formula (requirements R-01),
/// v = 1/(1 + Y/2) and the clean price is the sum of each cash flow times v^(its distance from settlement in coupon
/// periods) less the accrued interest; on the year-fraction path each cash flow is discounted by (1 + Y/2)^(-2t), t
/// the yield basis's year fraction from settlement to its scheduled date.
@DisplayName("A bond's own coupon settings win over its market's convention")
class CallerCouponSettingsBondTest {

    /// The double arithmetic of a coupon or accrued interest per 100: a product, a quotient or one power.
    private static final double AMOUNT_TOLERANCE = 1e-12;

    /// The double arithmetic of a price summed over a few discount factors.
    private static final double PRICE_TOLERANCE = 1e-10;

    private static final BondMarket TREASURY = Markets.US_TREASURY_BOND_MARKET;
    private static final BondMarket MUNICIPAL = Markets.US_MUNICIPAL_BOND_MARKET;
    private static final BondMarket DEFAULT = Markets.DEFAULT_BOND_MARKET;

    /// The settlement of the 10.2 tests, 20 August 2027.
    private static final LocalDate SETTLE = LocalDate.of(2027, 8, 20);

    private static double cleanPrice(final FixedCouponBond bond, final double yield, final LocalDate settle) {
        return bond.priceFromYield(new YieldQuote(yield, settle.minusDays(1), settle, bond.getMarket()),
            Scenario.empty());
    }

    private static double coupon(final FixedCouponBond bond, final int index) {
        return bond.getCashflows().get(index).getCashAmount(Scenario.empty(), 100.0);
    }

    // ---------------------------------------------------------------------------------------------------------------
    // 10.1: the coupon basis's compounding
    // ---------------------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("a Treasury bond given the PERIODIC basis compounds its short first coupon and accrues it straight")
    void treasuryPeriodicCouponBasis() {
        // A 5% Treasury note dated 1 March 2023, first coupon 15 May 2023, maturing 15 May 2025, given
        // setCouponRateBasis(US_TREASURY_BOND), PERIODIC semiannual on Actual/Actual (ICMA). The caller set the coupon
        // day count (design 10.2), so the stub's f is its ICMA fraction against the regular period 15 November 2022
        // to 15 May 2023: 75 days of 181, f = 75/362, and it pays 100 x (1.025^(2 x 75/362) - 1) =
        // 1.0284268839120018, not the simple 2.5 x 75/181 = 1.0359116. A regular coupon has f = 1/2 and pays
        // 1.025 - 1, 2.5. Accrued at 3 April 2023 is the straight line over the stub, 33 of its 75 days:
        // 1.0284268839120018 x 33/75 = 0.4525078289212808. The discount time is the convention's coupon periods:
        // 42 of the 181 days of the quasi-coupon period are left to 15 May, so at 4.5%
        // P = c0 v^(42/181) + sum_{k=1..4} 2.5 v^(42/181 + k) + 100 v^(4 + 42/181) - 0.4525078289212808
        //   = 100.99695334357727736.
        final FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(TREASURY)
            .setFirstSettleDate(LocalDate.of(2023, 3, 1))
            .setFirstRegularDate(LocalDate.of(2023, 5, 15))
            .setMaturityDate(LocalDate.of(2025, 5, 15))
            .setAnnualRate(0.05)
            .setCouponRateBasis(InterestRateBases.US_TREASURY_BOND)
            .build();
        final LocalDate settle = LocalDate.of(2023, 4, 3);
        assertEquals(CompoundingMethod.PERIODIC, bond.getCouponBasis().getCompounding());
        assertEquals(1.028426883912001792, coupon(bond, 0), AMOUNT_TOLERANCE);
        assertEquals(2.5, coupon(bond, 1), AMOUNT_TOLERANCE);
        assertEquals(0.4525078289212807884, bond.accruedInterest(settle, Scenario.empty()), AMOUNT_TOLERANCE);
        assertEquals(100.99695334357727736, cleanPrice(bond, 0.045, settle), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("the same Treasury bond on its market's SIMPLE coupon basis pays SSCM's prorated stub")
    void treasurySimpleCouponBasis() {
        // With nothing set the bond takes the market's coupon basis, US_TREASURY_COUPON (SIMPLE), and the
        // convention's coupons (design 3.3): the stub pays "100 (C/f) (days in odd period / E)", 2.5 x 75/181 =
        // 1.0359116022099448, and accrues (A/E)(R/M), 2.5 x 33/181 = 0.4558011049723757.
        final FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(TREASURY)
            .setFirstSettleDate(LocalDate.of(2023, 3, 1))
            .setFirstRegularDate(LocalDate.of(2023, 5, 15))
            .setMaturityDate(LocalDate.of(2025, 5, 15))
            .setAnnualRate(0.05)
            .build();
        assertEquals(InterestRateBases.US_TREASURY_COUPON, bond.getCouponBasis());
        assertEquals(1.0359116022099448, coupon(bond, 0), AMOUNT_TOLERANCE);
        assertEquals(0.4558011049723757, bond.accruedInterest(LocalDate.of(2023, 4, 3), Scenario.empty()),
            AMOUNT_TOLERANCE);
    }

    @Test
    @DisplayName("a default-market bond's odd first coupon compounds, as in the imported code")
    void defaultMarketOddCouponCompounds() {
        // The default market's coupon basis is InterestRateBases.DEFAULT, PERIODIC semiannual on Actual/Actual
        // (ISDA). A 5% bond dated 1 March 2025, first coupon 15 July 2025: 136 days of 2025, f = 136/365, so the
        // stub pays 100 x (1.025^(2 x 136/365) - 1) = 1.8571413123204385, not the simple 5 x 136/365 = 1.8630137.
        final FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(DEFAULT)
            .setFirstSettleDate(LocalDate.of(2025, 3, 1))
            .setFirstRegularDate(LocalDate.of(2025, 7, 15))
            .setMaturityDate(LocalDate.of(2028, 1, 15))
            .setAnnualRate(0.05)
            .build();
        assertEquals(1.857141312320438535, coupon(bond, 0), AMOUNT_TOLERANCE);
    }

    // ---------------------------------------------------------------------------------------------------------------
    // 10.2: a coupon day count the caller sets
    // ---------------------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("a Treasury bond given Actual/365 Fixed pays and accrues its coupons by it")
    void treasuryCallerDayCount() {
        // A 4% Treasury note, 15 February 2025 to 15 February 2030, given Actual/365 Fixed, settled 20 August 2027:
        // A = 5 of the period's 184 days (15 August 2027 to 15 February 2028). ICMA Rule 251.1, "annual coupon rate
        // x number of days accrued/number of days in year", on the market's SIMPLE coupon basis: each coupon pays
        // 4 x days/365, the one due 15 February 2028 4 x 184/365 = 2.0164383561643836, and those after it
        // 4 x (182, 184, 181, 184)/365; accrued is 4 x 5/365 = 0.0547945205479452. The discount time is unchanged,
        // coupon periods on the caller's day count, 179/184 of a period to the next coupon. At 4.25%,
        // P = sum_{k=0..4} c_k v^(179/184 + k) + 100 v^(4 + 179/184) - 4 x 5/365 = 99.44095120348409173.
        final FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(TREASURY)
            .setFirstSettleDate(LocalDate.of(2025, 2, 15))
            .setMaturityDate(LocalDate.of(2030, 2, 15))
            .setAnnualRate(0.04)
            .setCouponDayCount(DayCounts.ACTUAL_365_FIXED)
            .build();
        assertEquals(2.016438356164383562, coupon(bond, 5), AMOUNT_TOLERANCE);
        assertEquals(0.05479452054794520548, bond.accruedInterest(SETTLE, Scenario.empty()), AMOUNT_TOLERANCE);
        assertEquals(99.44095120348409173, cleanPrice(bond, 0.0425, SETTLE), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("the same Treasury bond with nothing set keeps the convention's coupons")
    void treasuryMarketDayCount() {
        // SSCM: each coupon pays 4/2 = 2, accrued (A/E)(R/M) = 2 x 5/184 = 0.05434782608695652; at 4.25%
        // P = sum_{k=0..4} 2 v^(179/184 + k) + 100 v^(4 + 179/184) - 2 x 5/184 = 99.41542157706780289.
        final FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(TREASURY)
            .setFirstSettleDate(LocalDate.of(2025, 2, 15))
            .setMaturityDate(LocalDate.of(2030, 2, 15))
            .setAnnualRate(0.04)
            .build();
        assertEquals(2.0, coupon(bond, 5), AMOUNT_TOLERANCE);
        assertEquals(0.05434782608695652174, bond.accruedInterest(SETTLE, Scenario.empty()), AMOUNT_TOLERANCE);
        assertEquals(99.41542157706780289, cleanPrice(bond, 0.0425, SETTLE), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("a municipal bond given Actual/365 Fixed pays and accrues its coupons by it, not 30/360")
    void municipalCallerDayCount() {
        // A 5% municipal bond, 15 January 2025 to 15 January 2030, given Actual/365 Fixed, settled 20 August 2027:
        // A = 36 actual days of the period's 184 (15 July 2027 to 15 January 2028). ICMA Rule 251.1 on the
        // market's SIMPLE coupon basis: the coupon due 15 January 2028 pays 5 x 184/365 = 2.5205479452054795, those
        // after it 5 x (182, 184, 181, 184)/365, and accrued is 5 x 36/365 = 0.4931506849315068, in place of
        // G-33(a)'s 30/360 over 360. The discount time is coupon periods on the caller's day count, E counted:
        // 148/184 of a period to the next coupon. At 4.5%,
        // P = sum_{k=0..4} c_k v^(148/184 + k) + 100 v^(4 + 148/184) - 5 x 36/365 = 101.15059658220159861.
        final FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(MUNICIPAL)
            .setFirstSettleDate(LocalDate.of(2025, 1, 15))
            .setMaturityDate(LocalDate.of(2030, 1, 15))
            .setAnnualRate(0.05)
            .setCouponDayCount(DayCounts.ACTUAL_365_FIXED)
            .build();
        assertEquals(2.520547945205479452, coupon(bond, 5), AMOUNT_TOLERANCE);
        assertEquals(0.4931506849315068493, bond.accruedInterest(SETTLE, Scenario.empty()), AMOUNT_TOLERANCE);
        assertEquals(101.15059658220159861, cleanPrice(bond, 0.045, SETTLE), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("the same municipal bond with nothing set keeps G-33's coupons and accrual")
    void municipalMarketDayCount() {
        // G-33(b)(i)(B): each coupon pays 100 R/M = 2.5; G-33(a): accrued is 5 x 35/360 = 0.4861111111111111
        // (30/360 ISDA, 15 July to 20 August is 35 days), E = 180. At 4.5%,
        // P = sum_{k=0..4} 2.5 v^(145/180 + k) + 100 v^(4 + 145/180) - 5 x 35/360 = 101.12241242128010850.
        final FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(MUNICIPAL)
            .setFirstSettleDate(LocalDate.of(2025, 1, 15))
            .setMaturityDate(LocalDate.of(2030, 1, 15))
            .setAnnualRate(0.05)
            .build();
        assertEquals(2.5, coupon(bond, 5), AMOUNT_TOLERANCE);
        assertEquals(0.4861111111111111111, bond.accruedInterest(SETTLE, Scenario.empty()), AMOUNT_TOLERANCE);
        assertEquals(101.12241242128010850, cleanPrice(bond, 0.045, SETTLE), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("a municipal bond given 30/360 ISDA pays a period from 28 February by its days, not 100 R/M")
    void municipalThirty360FromEndOfFebruary() {
        // A 5% municipal bond on month ends, 28 February 2025 to 28 February 2030, given 30/360 ISDA. The day count
        // the caller sets is the one the coupon is counted by (design 10.2, the user's decision): 30/360 ISDA counts
        // 28 February to 31 August 2025 as 183 days (D1 = 28 is not moved, so D2 = 31 stays) and 31 August 2025 to
        // 28 February 2026 as 178 (D1 = 31 becomes 30), so the coupons pay 5 x 183/360 = 2.5416666666666667 and
        // 5 x 178/360 = 2.4722222222222222. Accrued at 10 April 2025, 42 days of 30/360: 5 x 42/360 =
        // 0.5833333333333333, which G-33(a) gives too. With nothing set each regular coupon pays 2.5 (G-33(b)).
        final FixedCouponBond.Builder builder = FixedCouponBond.builder()
            .setMarket(MUNICIPAL)
            .setFirstSettleDate(LocalDate.of(2025, 2, 28))
            .setMaturityDate(LocalDate.of(2030, 2, 28))
            .setAnnualRate(0.05)
            .setRollConvention(RollConventions.END_OF_MONTH);
        final FixedCouponBond market = builder.copy().build();
        final FixedCouponBond given = builder.setCouponDayCount(DayCounts.THIRTY_360_ISDA).build();
        assertEquals(LocalDate.of(2025, 8, 31), given.getCashflows().get(0).getScheduledDate());
        assertEquals(LocalDate.of(2026, 2, 28), given.getCashflows().get(1).getScheduledDate());
        assertEquals(2.541666666666666667, coupon(given, 0), AMOUNT_TOLERANCE);
        assertEquals(2.472222222222222222, coupon(given, 1), AMOUNT_TOLERANCE);
        assertEquals(0.5833333333333333333, given.accruedInterest(LocalDate.of(2025, 4, 10), Scenario.empty()),
            AMOUNT_TOLERANCE);
        assertEquals(2.5, coupon(market, 0), AMOUNT_TOLERANCE);
        assertEquals(2.5, coupon(market, 1), AMOUNT_TOLERANCE);
    }

    // ---------------------------------------------------------------------------------------------------------------
    // 10.3: periods that are not 1 to 12 whole months
    // ---------------------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("a weekly Treasury bond given Actual/Actual (ISDA) builds and is priced on the year-fraction path")
    void weeklyTreasury() {
        // A 4% bond paying weekly, 1 July to 26 August 2026 (Wednesdays), given Actual/Actual (ISDA), settled Friday
        // 10 July 2026. The year-fraction path (design 10.3): each coupon pays 4 x 7/365 = 0.07671232876712329 (ICMA
        // Rule 251.1, the market's SIMPLE coupon basis), accrued from 8 July is 4 x 2/365 = 0.02191780821917808, and
        // the yield basis is the market's, Actual/Actual (ICMA) semiannual, whose two-date year fraction from 10 July
        // 2026 is days/365. Seven coupons and the principal are left: at 4.5%,
        // P = sum_j c (1.0225)^(-2 d_j/365) + 100 (1.0225)^(-2 x 47/365) - 4 x 2/365 = 99.94197904948701331, d_j the
        // days to 15 July, 22 July, ..., 26 August.
        final FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(TREASURY)
            .setFirstSettleDate(LocalDate.of(2026, 7, 1))
            .setMaturityDate(LocalDate.of(2026, 8, 26))
            .setAnnualRate(0.04)
            .setCouponFrequency(Frequency.WEEKLY)
            .setCouponDayCount(DayCounts.ACTUAL_ACTUAL_ISDA)
            .build();
        final LocalDate settle = LocalDate.of(2026, 7, 10);
        assertEquals(InterestRateBases.US_TREASURY_BOND, bond.getYieldBasis());
        assertEquals(0.07671232876712328767, coupon(bond, 1), AMOUNT_TOLERANCE);
        assertEquals(0.02191780821917808219, bond.accruedInterest(settle, Scenario.empty()), AMOUNT_TOLERANCE);
        assertEquals(99.94197904948701331, cleanPrice(bond, 0.045, settle), PRICE_TOLERANCE);
        assertEquals(0.045, bond.yieldFromPrice(new PriceQuote(99.94197904948701331, settle.minusDays(1), settle,
            TREASURY), Scenario.empty()), 1e-10);
    }

    @Test
    @DisplayName("a daily Treasury bond given Actual/Actual (ISDA) builds and is priced on the year-fraction path")
    void dailyTreasury() {
        // A 4% bond paying daily, 1 to 11 July 2026, given Actual/Actual (ISDA), settled 6 July 2026, a coupon date,
        // so nothing has accrued in the period that starts on it. Each coupon pays 4 x 1/365 =
        // 0.010958904109589041; the five due 7 to 11 July and the principal, discounted to their scheduled dates by
        // (1.0225)^(-2 d/365): at 4.5%, P = 99.99383248795264014.
        final FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(TREASURY)
            .setFirstSettleDate(LocalDate.of(2026, 7, 1))
            .setMaturityDate(LocalDate.of(2026, 7, 11))
            .setAnnualRate(0.04)
            .setCouponFrequency(Frequency.DAILY)
            .setCouponDayCount(DayCounts.ACTUAL_ACTUAL_ISDA)
            .build();
        final LocalDate settle = LocalDate.of(2026, 7, 6);
        assertEquals(0.01095890410958904110, coupon(bond, 0), AMOUNT_TOLERANCE);
        assertEquals(0.0, bond.accruedInterest(settle, Scenario.empty()), AMOUNT_TOLERANCE);
        assertEquals(99.99383248795264014, cleanPrice(bond, 0.045, settle), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("a weekly municipal bond builds and is priced on the year-fraction path, accruing by G-33(a)")
    void weeklyMunicipal() {
        // A 5% municipal bond paying weekly, 1 July to 26 August 2026, settled 10 July 2026. The year-fraction
        // path: each coupon pays 5 x (its 30/360 ISDA days)/360, 7 days but 29 July to 5 August, which counts 6;
        // the coupon due 15 July pays 5 x 7/360 = 0.09722222222222222. Accrued under the convention's G-33(a) day
        // count, 5 x 2/360 = 0.02777777777777778. The yield basis is the market's, 30/360 semiannual: at 4.5%,
        // P = sum_j c_j (1.0225)^(-2 d_j/360) + 100 (1.0225)^(-2 x 46/360) - 5 x 2/360 = 100.06978378919772237, d_j
        // the 30/360 days from 10 July.
        final FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(MUNICIPAL)
            .setFirstSettleDate(LocalDate.of(2026, 7, 1))
            .setMaturityDate(LocalDate.of(2026, 8, 26))
            .setAnnualRate(0.05)
            .setCouponFrequency(Frequency.WEEKLY)
            .build();
        final LocalDate settle = LocalDate.of(2026, 7, 10);
        assertEquals(InterestRateBases.US_MUNI_BOND, bond.getYieldBasis());
        assertEquals(0.09722222222222222222, coupon(bond, 1), AMOUNT_TOLERANCE);
        assertEquals(5.0 * 6 / 360, coupon(bond, 4), AMOUNT_TOLERANCE);
        assertEquals(0.02777777777777777778, bond.accruedInterest(settle, Scenario.empty()), AMOUNT_TOLERANCE);
        assertEquals(100.06978378919772237, cleanPrice(bond, 0.045, settle), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("a daily municipal bond builds and is priced on the year-fraction path")
    void dailyMunicipal() {
        // A 5% municipal bond paying daily, 1 to 11 July 2026, settled 6 July 2026, a coupon date. Each coupon pays
        // 5 x 1/360 = 0.013888888888888889 (30/360 ISDA); the five due 7 to 11 July and the principal, discounted by
        // (1.0225)^(-2 d/360): at 4.5%, P = 100.00763054696335361.
        final FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(MUNICIPAL)
            .setFirstSettleDate(LocalDate.of(2026, 7, 1))
            .setMaturityDate(LocalDate.of(2026, 7, 11))
            .setAnnualRate(0.05)
            .setCouponFrequency(Frequency.DAILY)
            .build();
        final LocalDate settle = LocalDate.of(2026, 7, 6);
        assertEquals(0.01388888888888888889, coupon(bond, 0), AMOUNT_TOLERANCE);
        assertEquals(0.0, bond.accruedInterest(settle, Scenario.empty()), AMOUNT_TOLERANCE);
        assertEquals(100.00763054696335361, cleanPrice(bond, 0.045, settle), PRICE_TOLERANCE);
    }

    @Test
    @DisplayName("a weekly Treasury bond on the market's Actual/Actual (ICMA) is refused when built, naming the remedy")
    void weeklyTreasuryRefused() {
        // Actual/Actual (ICMA) needs a coupon frequency, which a week does not give (the user's decision, #44).
        final FixedCouponBond.Builder builder = FixedCouponBond.builder()
            .setMarket(TREASURY)
            .setFirstSettleDate(LocalDate.of(2026, 7, 1))
            .setMaturityDate(LocalDate.of(2026, 8, 26))
            .setAnnualRate(0.04)
            .setCouponFrequency(Frequency.WEEKLY);
        assertThatThrownBy(builder::build)
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("shorter than half a month")
            .hasMessageContaining("Actual/Actual (ISDA)");
    }
}
