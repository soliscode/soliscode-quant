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
package com.soliscode.quant.market;

import java.time.Period;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.market.us.USCorporateBondMarket;
import com.soliscode.quant.market.us.USMunicipalBondMarket;
import com.soliscode.quant.market.us.USTreasuryBondMarket;
import com.soliscode.quant.math.solver.SolverConfig;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.CouponPeriodDayCount;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/// The market convention (F-006 design section 4): its default reproduces the calculation before F-006, each US
/// market has the values of section 4's table, and the market builders set and keep it.
@DisplayName("Tests for MarketConvention")
class MarketConventionTest {

    @Test
    @DisplayName("The default is the calculation before F-006")
    void defaultIsThePreFeatureCalculation() {
        final MarketConvention convention = MarketConvention.DEFAULT;

        assertThat(convention.getDiscountTime()).isEqualTo(MarketConvention.DiscountTime.YEAR_FRACTION);
        assertThat(convention.getShortFirstPeriod())
            .isEqualTo(CouponPeriodDayCount.ShortFirstPeriod.QUASI_COUPON_PERIOD);
        assertThat(convention.getFinalPeriodCompounding()).isEmpty();
        assertThat(convention.getMonthEndDayCount()).isEmpty();
        assertThat(convention.getAccrual()).isEqualTo(MarketConvention.Accrual.COUPON_DAY_COUNT);
        assertThat(convention.getAccrualDayCount()).isEmpty();
        assertThat(convention.getDiscountTo()).isEqualTo(MarketConvention.DiscountTo.PAYMENT_DATE);
        assertThat(convention.getNoticeAfterTradeDays()).isZero();
        assertThat(convention.getZeroCouponConvention()).isEqualTo(ZeroCouponConvention.DEFAULT);
        assertThat(convention.getZeroCouponConvention().getDiscountTime())
            .isEqualTo(MarketConvention.DiscountTime.YEAR_FRACTION);
        assertThat(convention.getZeroCouponConvention().getShortTermLimit()).isEmpty();
        assertThat(convention.getZeroCouponConvention().getShortTermBasis()).isEmpty();
        assertThat(convention.getZeroCouponConvention().getCompounding()).isEmpty();
        assertThat(convention.getZeroCouponConvention().getPeriodDayCount()).isEmpty();
        assertThat(convention.getInterestAtMaturityBasis()).isEmpty();
        assertThat(convention.getInterestAtMaturityAccrualCompounding()).isEmpty();
        assertThat(convention.getYieldSolverConfig()).isEmpty();
        assertThat(Markets.DEFAULT_BOND_MARKET.getMarketConvention()).isEqualTo(MarketConvention.DEFAULT);
        assertThat(BondMarket.builder().build().getMarketConvention()).isEqualTo(MarketConvention.DEFAULT);
        assertThat(CustomBondMarket.builder().build().getMarketConvention()).isEqualTo(MarketConvention.DEFAULT);
    }

    @Test
    @DisplayName("The Treasury market: coupon periods, E counted, simple final period, bills on Appendix B VI")
    void treasury() {
        final MarketConvention convention = Markets.US_TREASURY_BOND_MARKET.getMarketConvention();

        assertThat(convention.getDiscountTime()).isEqualTo(MarketConvention.DiscountTime.COUPON_PERIODS);
        assertThat(convention.getPeriodLength()).isEqualTo(CouponPeriodDayCount.PeriodLength.COUNTED);
        assertThat(convention.getShortFirstPeriod())
            .isEqualTo(CouponPeriodDayCount.ShortFirstPeriod.QUASI_COUPON_PERIOD);
        assertThat(convention.getFinalPeriodCompounding()).contains(CompoundingMethod.SIMPLE);
        assertThat(convention.getAccrual()).isEqualTo(MarketConvention.Accrual.COUPON_PERIOD_FRACTION);
        assertThat(convention.getDiscountTo()).isEqualTo(MarketConvention.DiscountTo.SCHEDULED_DATE);
        assertThat(convention.getNoticeAfterTradeDays()).isZero();
        assertThat(convention.getMonthEndDayCount()).isEmpty();
        final ZeroCouponConvention zeros = convention.getZeroCouponConvention();
        assertThat(zeros.getShortTermLimit()).contains(Period.ofYears(1));
        assertThat(zeros.getShortTermBasis())
            .contains(YieldBasisRule.actualOverY(CompoundingMethod.SIMPLE_FRACTION));
        assertThat(zeros.getCompounding()).contains(CompoundingMethod.PERIODIC);
        assertUsInterestAtMaturity(convention);
        assertThat(zeros.getDiscountTime()).isEqualTo(MarketConvention.DiscountTime.COUPON_PERIODS);
        assertThat(zeros.getFrequency()).isEqualTo(Frequency.SEMIANNUAL);
        assertThat(zeros.getFinalPeriodCompounding()).contains(CompoundingMethod.SIMPLE);
        assertUsSolver(convention.getYieldSolverConfig().orElseThrow());
    }

    @Test
    @DisplayName("The corporate and agency markets: E fixed at 360/M, 30/360 PSA at month ends")
    void corporateAndAgency() {
        final MarketConvention convention = Markets.US_CORPORATE_BOND_MARKET.getMarketConvention();

        assertThat(Markets.US_AGENCY_BOND_MARKET.getMarketConvention()).isEqualTo(convention);
        assertThat(convention.getDiscountTime()).isEqualTo(MarketConvention.DiscountTime.COUPON_PERIODS);
        assertThat(convention.getPeriodLength()).isEqualTo(CouponPeriodDayCount.PeriodLength.NOMINAL);
        assertThat(convention.getShortFirstPeriod())
            .isEqualTo(CouponPeriodDayCount.ShortFirstPeriod.QUASI_COUPON_PERIOD);
        assertThat(convention.getMonthEndDayCount()).contains(DayCounts.THIRTY_360_PSA);
        assertThat(convention.getFinalPeriodCompounding()).contains(CompoundingMethod.SIMPLE);
        assertThat(convention.getAccrual()).isEqualTo(MarketConvention.Accrual.COUPON_PERIOD_FRACTION);
        assertThat(convention.getDiscountTo()).isEqualTo(MarketConvention.DiscountTo.SCHEDULED_DATE);
        assertThat(convention.getNoticeAfterTradeDays()).isZero();
        assertThat(convention.getZeroCouponConvention().getShortTermLimit()).isEmpty();
        assertThat(convention.getZeroCouponConvention().getDiscountTime())
            .isEqualTo(MarketConvention.DiscountTime.COUPON_PERIODS);
        assertThat(convention.getZeroCouponConvention().getCompounding()).contains(CompoundingMethod.PERIODIC);
        assertUsInterestAtMaturity(convention);
        assertUsSolver(convention.getYieldSolverConfig().orElseThrow());
    }

    @Test
    @DisplayName("The municipal market: E counted, own-length short first, 30/360 ISDA accrual, notice after trade + 1")
    void municipal() {
        final MarketConvention convention = Markets.US_MUNICIPAL_BOND_MARKET.getMarketConvention();

        assertThat(convention.getDiscountTime()).isEqualTo(MarketConvention.DiscountTime.COUPON_PERIODS);
        assertThat(convention.getPeriodLength()).isEqualTo(CouponPeriodDayCount.PeriodLength.COUNTED);
        assertThat(convention.getShortFirstPeriod()).isEqualTo(CouponPeriodDayCount.ShortFirstPeriod.OWN_LENGTH);
        assertThat(convention.getFinalPeriodCompounding()).contains(CompoundingMethod.SIMPLE);
        assertThat(convention.getAccrual()).isEqualTo(MarketConvention.Accrual.ACCRUAL_DAY_COUNT);
        assertThat(convention.getAccrualDayCount()).contains(DayCounts.THIRTY_360_ISDA);
        assertThat(convention.getDiscountTo()).isEqualTo(MarketConvention.DiscountTo.SCHEDULED_DATE);
        assertThat(convention.getNoticeAfterTradeDays()).isEqualTo(1);
        assertThat(convention.getMonthEndDayCount()).isEmpty();
        assertThat(convention.getZeroCouponConvention().getFrequency()).isEqualTo(Frequency.SEMIANNUAL);
        assertThat(convention.getZeroCouponConvention().getShortTermLimit()).isEmpty();
        assertThat(convention.getZeroCouponConvention().getCompounding()).contains(CompoundingMethod.PERIODIC);
        assertUsInterestAtMaturity(convention);
        assertUsSolver(convention.getYieldSolverConfig().orElseThrow());
    }

    /// MSRB Rule G-33(b)(i)(A): simple interest accrued, and a simple yield from the issue date.
    private static void assertUsInterestAtMaturity(final MarketConvention convention) {
        assertThat(convention.getInterestAtMaturityBasis())
            .contains(YieldBasisRule.fromIssueDate(CompoundingMethod.SIMPLE));
        assertThat(convention.getInterestAtMaturityAccrualCompounding()).contains(CompoundingMethod.SIMPLE);
    }

    private static void assertUsSolver(final SolverConfig config) {
        assertThat(config.getAccuracy()).isEqualTo(1e-12);
        assertThat(config.getMaxEvals()).isEqualTo(200);
        assertThat(config.getMinValue()).isEqualTo(-0.5);
        assertThat(config.getMaxValue()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("Equality, hash code and string cover every parameter; the builder checks its arguments")
    void equalityAndBuilder() {
        final MarketConvention built = MarketConvention.builder()
            .setDiscountTime(MarketConvention.DiscountTime.COUPON_PERIODS)
            .setAccrualDayCount(DayCounts.THIRTY_360_ISDA)
            .setNoticeAfterTradeDays(1)
            .setYieldSolverConfig(new SolverConfig(1e-12, 200, -0.5, 1.0))
            .build();

        assertThat(built.toBuilder().build()).isEqualTo(built).hasSameHashCodeAs(built);
        assertThat(built.toBuilder().setYieldSolverConfig(new SolverConfig(1e-12, 200, -0.5, 1.0)).build())
            .isEqualTo(built);
        assertThat(built.toBuilder().setYieldSolverConfig(new SolverConfig(1e-10, 200, -0.5, 1.0)).build())
            .isNotEqualTo(built);
        final MarketConvention unset = built.toBuilder().clearYieldSolverConfig().build();
        assertThat(unset).isNotEqualTo(built);
        assertThat(unset.toBuilder().build()).isEqualTo(unset).hasSameHashCodeAs(unset);
        assertThat(unset.toString()).contains("yieldSolverConfig=none");
        assertThat(built.toBuilder().setAccrualByCouponPeriodFraction().build().getAccrualDayCount()).isEmpty();
        assertThat(built.toBuilder().setNoticeAfterTradeDays(0).build()).isNotEqualTo(built);
        final MarketConvention ownLength = built.toBuilder()
            .setShortFirstPeriod(CouponPeriodDayCount.ShortFirstPeriod.OWN_LENGTH).build();
        assertThat(ownLength).isNotEqualTo(built);
        assertThat(ownLength.toBuilder().build()).isEqualTo(ownLength).hasSameHashCodeAs(ownLength);
        assertThat(ownLength.toString()).contains("shortFirstPeriod=OWN_LENGTH");
        assertThatNullPointerException().isThrownBy(() -> MarketConvention.builder().setShortFirstPeriod(null))
            .withMessageContaining("shortFirstPeriod");
        assertThat(USTreasuryBondMarket.MARKET_CONVENTION.toBuilder().clearFinalPeriodCompounding().build()
            .getFinalPeriodCompounding()).isEmpty();
        assertThat(USCorporateBondMarket.MARKET_CONVENTION.toBuilder().clearMonthEndDayCount().build()
            .getMonthEndDayCount()).isEmpty();
        assertThat(built.toString()).contains("noticeAfterTradeDays=1").contains("30/360 (ISDA)");
        assertThatIllegalArgumentException().isThrownBy(() -> MarketConvention.builder().setNoticeAfterTradeDays(-1))
            .withMessageContaining("noticeAfterTradeDays");
        assertThatNullPointerException().isThrownBy(() -> MarketConvention.builder().setDiscountTo(null))
            .withMessageContaining("discountTo");
        assertThatIllegalArgumentException().isThrownBy(() -> ZeroCouponConvention.builder()
            .setFrequency(Frequency.WEEKLY)).withMessageContaining("frequency");
        assertThatIllegalArgumentException().isThrownBy(() -> ZeroCouponConvention.builder()
            .setShortTerm(Period.ZERO, YieldBasisRule.of(DayCounts.ACTUAL_365_FIXED, CompoundingMethod.SIMPLE)))
            .withMessageContaining("limit");
        assertThat(built.toBuilder().setInterestAtMaturityBasis(YieldBasisRule.fromIssueDate(CompoundingMethod.SIMPLE))
            .build()).isNotEqualTo(built);
        assertThat(USMunicipalBondMarket.MARKET_CONVENTION.toBuilder().clearInterestAtMaturityBasis()
            .clearInterestAtMaturityAccrualCompounding().build().getInterestAtMaturityBasis()).isEmpty();
        final ZeroCouponConvention zeros = USTreasuryBondMarket.MARKET_CONVENTION.getZeroCouponConvention();
        assertThat(zeros.toBuilder().build()).isEqualTo(zeros).hasSameHashCodeAs(zeros);
        assertThat(zeros.toBuilder().clearShortTerm().build().getShortTermBasis()).isEmpty();
        assertThat(zeros.toBuilder().setPeriodDayCount(DayCounts.ACTUAL_365_FIXED).build()).isNotEqualTo(zeros);
        assertThat(zeros.toBuilder().clearCompounding().clearPeriodDayCount().build().getCompounding()).isEmpty();
        assertThat(zeros.toString()).contains("shortTermBasis=YieldBasisRule[dayCountRule=ACTUAL_OVER_Y");
    }

    @Test
    @DisplayName("A market built from another keeps its convention whatever basis is set; one can be set")
    void marketBuildersSetAndKeepTheConvention() {
        final BondMarket fromMuni = new BondMarket.Builder(Markets.US_MUNICIPAL_BOND_MARKET)
            .setDefaultYieldBasis(InterestRateBases.US_TREASURY_BOND).build();
        assertThat(fromMuni.getMarketConvention()).isEqualTo(USMunicipalBondMarket.MARKET_CONVENTION);

        final CustomBondMarket custom = CustomBondMarket.builder(Markets.US_TREASURY_BOND_MARKET)
            .setDefaultYieldBasis(InterestRateBases.US_MUNI_BOND).build();
        assertThat(custom.getMarketConvention()).isEqualTo(USTreasuryBondMarket.MARKET_CONVENTION);

        final MarketConvention configured = MarketConvention.builder().setNoticeAfterTradeDays(2).build();
        assertThat(BondMarket.builder().setMarketConvention(configured).build().getMarketConvention())
            .isEqualTo(configured);
        assertThat(CustomBondMarket.builder().setMarketConvention(configured).build().getMarketConvention())
            .isEqualTo(configured);
        assertThat(CustomBondMarket.builder(CustomBondMarket.builder().setMarketConvention(configured)).build()
            .getMarketConvention()).isEqualTo(configured);
        // two markets that differ only in their convention are not equal
        assertThat(CustomBondMarket.builder().setName("m").setMarketConvention(configured).build())
            .isNotEqualTo(CustomBondMarket.builder().setName("m").build());
    }
}
