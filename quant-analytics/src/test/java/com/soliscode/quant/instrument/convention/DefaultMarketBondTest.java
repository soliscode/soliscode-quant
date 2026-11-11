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
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.calc.DiscountBondYieldCalculations;
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.instrument.ZeroCouponBond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.OptionConventions;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.rate.InterestRateBases;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// A market with no convention of its own prices as it did before F-006 (design section 4: `MarketConvention`'s
/// default "reproduces the calculation as it was before this feature"), with coupons as they were before #26 (design
/// section 10.1): the default market's coupon basis, `InterestRateBases.DEFAULT`, is `PERIODIC` semiannual on
/// Actual/Actual (ISDA), and a fixed coupon follows its basis's compounding, as in the imported code. The figures are
/// worked by hand with Python's `decimal` at 40 digits: each coupon pays 100 &middot; (1.025^(2f) &minus; 1), f its
/// period's Actual/Actual (ISDA) fraction, accrues as a straight line over the period by the same day count, and is
/// discounted to its payment date by the yield basis's own day count, (1 + Y/2)^(-2t), t the Actual/Actual (ISDA)
/// years from settlement.
@DisplayName("The default market prices as before F-006")
class DefaultMarketBondTest {

    private static final BondMarket DEFAULT = Markets.DEFAULT_BOND_MARKET;

    @Test
    @DisplayName("a fixed-coupon bond's price and yield by day-count discounting to payment dates")
    void defaultMarketPriceAndYield() {
        // A 5% bond, 15 January 2025 to 15 January 2028, semiannual, settled 2 March 2026. The default market makes
        // no business-day adjustment, so each coupon is paid on its date (15 January 2028 is a Saturday). The
        // coupons from settlement, 100 * (1.025^(2f) - 1), f the Actual/Actual (ISDA) fraction of their periods:
        //   15 July 2026     f = 181/365                    2.4791994303702253
        //   15 January 2027  f = 169/365 + 15/365           2.5208047915957866
        //   15 July 2027     f = 181/365                    2.4791994303702253
        //   15 January 2028  f = 169/365 + 15/366           2.5202741979959642
        // Accrued from 15 January 2026, the straight line 2.4791994303702253 * 46/181 = 0.6300727834090075. At 4%,
        // P = sum of each coupon times 1.02^(-2t), t the Actual/Actual (ISDA) years from 2 March 2026 to its date,
        // plus 100 * 1.02^(-2t) at maturity, less the accrued = 101.78360275961107.
        final FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(DEFAULT)
            .setFirstSettleDate(LocalDate.of(2025, 1, 15))
            .setMaturityDate(LocalDate.of(2028, 1, 15))
            .setAnnualRate(0.05)
            .build();
        final LocalDate settle = LocalDate.of(2026, 3, 2);
        assertEquals(2.5202741979959642, bond.getCashflows().get(5).getCashAmount(Scenario.empty(), 100.0), 1e-12);
        assertEquals(0.6300727834090075, bond.accruedInterest(settle, Scenario.empty()), 1e-12);
        // The double arithmetic of a few discount factors, far finer than any printed figure.
        assertEquals(101.78360275961107, bond.priceFromYield(new YieldQuote(0.04, settle.minusDays(1), settle,
            DEFAULT), Scenario.empty()), 1e-10);
        // The yield back from that price, within the accuracy of the default market's solver, 1e-5
        // (BondCalculations.DEFAULT_YIELD_SOLVER_CONFIG, unchanged by F-006).
        assertEquals(0.04, bond.yieldFromPrice(new PriceQuote(101.78360275961107, settle.minusDays(1), settle,
            DEFAULT), Scenario.empty()), 1e-5);
    }

    @Test
    @DisplayName("A default-market zero yielding beyond the default solver's bounds gets its closed-form yield")
    void defaultMarketZeroYieldIsNotBounded() {
        // The default market sets no yield solver configuration (F-006 design section 3.7), so an option-free zero's
        // closed-form yield is returned whatever it is, as before F-006, though the default solver's bounds are -10%
        // to 20%. A zero due 1 January 2030, settled 1 January 2027, three years of Actual/Actual (ISDA) on the
        // market's semiannual yield basis: at 25%, P = 100/1.125^6 = 49.32701842725721, and the yield back is 25%.
        final ZeroCouponBond zero = ZeroCouponBond.newBuilder()
            .setMarket(DEFAULT)
            .setFirstSettleDate(LocalDate.of(2025, 1, 1))
            .setMaturityDate(LocalDate.of(2030, 1, 1))
            .setOfferingYield(0.25)
            .build();
        final LocalDate settle = LocalDate.of(2027, 1, 1);
        assertEquals(49.32701842725721, zero.priceFromYield(new YieldQuote(0.25, settle.minusDays(1), settle,
            DEFAULT), Scenario.empty()), 1e-10);
        assertEquals(0.25, zero.yieldFromPrice(new PriceQuote(49.32701842725721, settle.minusDays(1), settle,
            DEFAULT), Scenario.empty()), 1e-10);
    }

    @Test
    @DisplayName("The calculation's signatures from before F-006 return a zero's closed-form yield whatever the bounds")
    void preFeatureSignatureYieldIsNotBounded() {
        // The zero of defaultMarketZeroYieldIsNotBounded through DiscountBondYieldCalculations' signature without the
        // trade date, given bounds of 0 to 1%: with no option, the yield is the closed form, 25%, as before F-006.
        assertEquals(0.25, DiscountBondYieldCalculations.yieldFromPrice(LocalDate.of(2030, 1, 1), 100.0,
            49.32701842725721, InterestRateBases.DEFAULT, LocalDate.of(2027, 1, 1), List.of(),
            OptionConventions.ALL_NEVER, new SolverConfig(1e-12, 200, 0.0, 0.01)), 1e-10);
    }

    @Test
    @DisplayName("A zero settled on its maturity date is worth nothing to the buyer")
    void zeroSettledOnMaturityIsWorthNothing() {
        // The redemption on the settlement date is the seller's, so nothing is left to discount: 0, exactly.
        final LocalDate maturity = LocalDate.of(2030, 1, 1);
        assertEquals(0.0, DiscountBondYieldCalculations.presentValueFromYield(maturity, 100.0, 0.05,
                InterestRateBases.DEFAULT, maturity, List.of(), OptionConventions.ALL_NEVER), 0.0);
    }
}
