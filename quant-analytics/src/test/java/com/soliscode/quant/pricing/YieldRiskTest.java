/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.model.Scenario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// The yield-based risk measures (F-001 requirements R-17, D-2; design section 19.9). The source is B. Tuckman and
/// A. Serrat, *Fixed Income Securities*, 3rd ed., Wiley, 2012, chapter 4: DV01 = −(1/10,000)·dP/dy, duration
/// D = −(1/P)·dP/dy and convexity C = (1/P)·d²P/dy², with P the full price. The edition is not to hand, so the test
/// works those formulas by hand from F-006's price, SSCM's (Mayle, *Standard Securities Calculation Methods*, vol. 1,
/// 1993): for a semiannual bond with n coupons left and w the fraction of the current period still to run (days to
/// the next coupon over days in the period, Actual/Actual), P = Σ CFᵢ·v^(i−1+w) with v = 1/(1 + y/2), so
/// dP/dy = −Σ CFᵢ·((i−1+w)/2)·v^(i+w) and d²P/dy² = Σ CFᵢ·((i−1+w)(i+w)/4)·v^(i+1+w), each summed here from the
/// cash flows, independently of the code.
@DisplayName("Yield-based risk (Tuckman and Serrat, chapter 4)")
class YieldRiskTest {

    private static final LocalDate FIRST_SETTLE = LocalDate.of(2025, 2, 15);
    private static final LocalDate MATURITY = LocalDate.of(2035, 2, 15);
    private static final double COUPON = 0.05;

    private static FixedCouponBond bond() {
        return FixedCouponBond.builder()
                .setMarket(Markets.US_TREASURY_BOND_MARKET)
                .setFirstSettleDate(FIRST_SETTLE)
                .setMaturityDate(MATURITY)
                .setAnnualRate(COUPON)
                .build();
    }

    @ParameterizedTest(name = "settled {0} at {1}")
    @CsvSource({
        // On a coupon date: w = 1, every period whole.
        "2026-02-15, 0.06",
        // Between coupons: SSCM's fractional exponent.
        "2026-05-15, 0.06",
        "2026-05-15, 0.03"})
    @DisplayName("MODIFIED_DURATION, MODIFIED_CONVEXITY and DV01 are the hand-summed formulas, to 1e-12 relative")
    void byHand(final LocalDate settle, final double yield) {
        final FixedCouponBond bond = bond();
        final Market market = bond.getMarket();
        // The first coupon after settlement, from the regular semiannual dates: one paid on settlement is the
        // seller's (#54).
        LocalDate next = MATURITY;
        while (next.minusMonths(6).isAfter(settle)) {
            next = next.minusMonths(6);
        }
        final LocalDate previous = next.minusMonths(6);
        final double w = (double) ChronoUnit.DAYS.between(settle, next) / ChronoUnit.DAYS.between(previous, next);
        final int n = (int) (ChronoUnit.MONTHS.between(next, MATURITY) / 6) + 1;

        final double v = 1.0 / (1.0 + yield / 2.0);
        double price = 0.0;
        double first = 0.0;
        double second = 0.0;
        for (int i = 1; i <= n; i++) {
            final double cashflow = 100.0 * COUPON / 2.0 + (i == n ? 100.0 : 0.0);
            final double e = i - 1 + w;
            price += cashflow * Math.pow(v, e);
            first -= cashflow * e / 2.0 * Math.pow(v, e + 1.0);
            second += cashflow * e * (e + 1.0) / 4.0 * Math.pow(v, e + 2.0);
        }

        final YieldQuote quote = new YieldQuote(yield, settle, settle, market);
        final Analysis analysis = PricingEngine.of(PricingContext.builder(Scenario.empty()).build())
                .analyze(bond, quote, Measures.PRESENT_VALUE, Measures.MODIFIED_DURATION,
                        Measures.MODIFIED_CONVEXITY, Measures.DV01);
        assertThat(analysis.getDouble(Measures.PRESENT_VALUE)).isCloseTo(price, within(price * 1e-12));
        final double duration = -first / price;
        final double convexity = second / price;
        final double dv01 = -first / 10_000.0;
        assertThat(analysis.getDouble(Measures.MODIFIED_DURATION)).isCloseTo(duration, within(duration * 1e-12));
        assertThat(analysis.getDouble(Measures.MODIFIED_CONVEXITY)).isCloseTo(convexity, within(convexity * 1e-12));
        assertThat(analysis.getDouble(Measures.DV01)).isCloseTo(dv01, within(dv01 * 1e-12));
    }

    @ParameterizedTest(name = "settled {0} at {1}")
    @CsvSource({"2026-02-15, 0.06", "2026-05-15, 0.03"})
    @DisplayName("each agrees with a central difference of the engine's own present value from yield (section 17)")
    void againstCentralDifferences(final LocalDate settle, final double yield) {
        final FixedCouponBond bond = bond();
        final PricingEngine engine = PricingEngine.of(PricingContext.builder(Scenario.empty()).build());
        final double pv = presentValue(engine, bond, settle, yield);
        final double h1 = 1e-6;
        final double slope = (presentValue(engine, bond, settle, yield + h1)
                - presentValue(engine, bond, settle, yield - h1)) / (2 * h1);
        final double h2 = 1e-4;
        final double curvature = (presentValue(engine, bond, settle, yield + h2) - 2 * pv
                + presentValue(engine, bond, settle, yield - h2)) / (h2 * h2);
        final Analysis analysis = engine.analyze(bond, new YieldQuote(yield, settle, settle, bond.getMarket()),
                Measures.MODIFIED_DURATION, Measures.MODIFIED_CONVEXITY);
        final double duration = -slope / pv;
        final double convexity = curvature / pv;
        assertThat(analysis.getDouble(Measures.MODIFIED_DURATION)).isCloseTo(duration, within(duration * 1e-6));
        assertThat(analysis.getDouble(Measures.MODIFIED_CONVEXITY)).isCloseTo(convexity, within(convexity * 1e-5));
    }

    private static double presentValue(final PricingEngine engine, final FixedCouponBond bond, final LocalDate settle,
            final double yield) {
        return engine.analyze(bond, new YieldQuote(yield, settle, settle, bond.getMarket()), Measures.PRESENT_VALUE)
                .getDouble(Measures.PRESENT_VALUE);
    }
}
