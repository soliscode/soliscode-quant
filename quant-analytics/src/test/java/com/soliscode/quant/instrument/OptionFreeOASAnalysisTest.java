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

import com.soliscode.quant.calc.OASAnalysis;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.termstructure.YieldTermStructure;

import static org.assertj.core.api.Assertions.assertThat;

/// The OAS analysis of a bond with no embedded options, which needs no rate volatility.
@DisplayName("Tests for the OAS analysis of a bond with no options")
public class OptionFreeOASAnalysisTest {

    private static final LocalDate SETTLE = LocalDate.of(2026, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2031, 1, 15);

    /// With no options, the OAS analysis is the z-spread analysis, and a scenario that holds only the discount curve
    /// is enough: the analysis carries no volatility. #5 keeps this working (a missing volatility is not refused here).
    @Test
    @DisplayName("an option-free bond's OAS analysis needs no volatility in the scenario")
    public void testOASAnalysisWithoutVolatility() {
        final ZeroCouponBond bond = new ZeroCouponBond.BuilderBase()
                .setFirstSettleDate(SETTLE)
                .setMaturityDate(MATURITY)
                .setOfferingYield(0.04)
                .build();
        final ZeroRateCurve curve = new YieldTermStructure.Builder()
                .setBaseDate(SETTLE)
                .addFixedCouponTerm(MATURITY, 0.04, Quote.ofYield(0.04))
                .build()
                .getZeroRateCurve(Scenario.empty());
        final Scenario scenario = Scenario.empty()
                .overrideFactor(bond.getMarket().getDiscountCurveSymbol(), curve);

        assertThat(scenario.hasFactor(bond.getMarket().getVolatilitySymbol())).isFalse();

        final OASAnalysis analysis = bond.oasAnalysisFromQuote(Quote.ofOAS(0.001, SETTLE, bond.getMarket()), scenario);

        assertThat(analysis.getVolatility()).isNull();
    }
}
