/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.lattice;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.calc.BondCalculations;
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.termstructure.CurveBootstrapCalculations;
import com.soliscode.quant.model.termstructure.YieldTermStructure;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Test for RateLattice")
public class RateLatticeTest {

    @Test
    @DisplayName("Constructs a lattice from a rate curve")
    public void testConstructor() {
        final double accuracy = BondCalculations.DEFAULT_SPREAD_SOLVER_CONFIG.getAccuracy();

        LocalDate referenceDate = LocalDate.of(2019, 11, 1);
        InterestRateBasis basis = new InterestRateBasis(
                DayCounts.THIRTY_360_ISDA,
                CompoundingMethod.PERIODIC,
                Frequency.ANNUAL);

        FixedCouponBond.Builder builder = FixedCouponBond.builder()
            .setBasis(basis)
            .setFirstSettleDate(referenceDate);

        YieldTermStructure yieldTermStruct =  new YieldTermStructure.Builder()
            .setMarket(Markets.DEFAULT_BOND_MARKET.withBasis(basis))
            .setBaseDate(referenceDate)
            .addTerm(Quote.ofYield(0.035, referenceDate),
                builder.setMaturityDate(LocalDate.of(2020, 11, 1)).setAnnualRate(0.035))
            .addTerm(Quote.ofYield(0.040, referenceDate),
                builder.setMaturityDate(LocalDate.of(2021, 11, 1)).setAnnualRate(0.040))
            .addTerm(Quote.ofYield(0.045, referenceDate),
                builder.setMaturityDate(LocalDate.of(2022, 11, 1)).setAnnualRate(0.045))
            .build();

        ZeroRateCurve zeroRateCurve = CurveBootstrapCalculations.bootstrapZeroRateCurve(yieldTermStruct,
                Scenario.empty());

        assertThat(zeroRateCurve.forwardRate(0.0, 1.0)).isCloseTo(0.03500, within(accuracy));
        assertThat(zeroRateCurve.forwardRate(1.0, 1.0)).isCloseTo(0.04523, within(accuracy));
        assertThat(zeroRateCurve.forwardRate(2.0, 1.0)).isCloseTo(0.05580, within(accuracy));

        List<LocalDate> latticeDates = List.of(
            referenceDate,
            referenceDate.plusYears(1),
            referenceDate.plusYears(2),
            referenceDate.plusYears(3)
        );

        FactorPath<Double> volatilityPath = new ConstantFactorPath<Double>(0.10);
        RateLattice lattice = new RateLattice(latticeDates, zeroRateCurve, volatilityPath);

        //assertEquals(lattice.getLevels(), latticeDates.size() + 1);

        assertThat(lattice.getNode(0, 0).getForwardRate()).isCloseTo(0.03500, within(accuracy));
        assertEquals(0.96618, lattice.getNode(0, 0).getDiscount(), accuracy);
        assertEquals(1.0, lattice.getNode(0, 0).getWeight(), accuracy);

        assertEquals(0.04976, lattice.getNode(1, 0).getForwardRate(), accuracy);
        //assertEquals(0.95260, lattice.getNode(1, 0).getDiscount(), accuracy);
        assertEquals(0.5, lattice.getNode(1, 0).getWeight(), accuracy);

        assertEquals(0.04074, lattice.getNode(1, 1).getForwardRate(), accuracy);
        assertEquals(0.5, lattice.getNode(1, 1).getWeight(), accuracy);

        assertEquals(0.06757, lattice.getNode(2, 0).getForwardRate(), accuracy);
        assertEquals(0.25, lattice.getNode(2, 0).getWeight(), accuracy);

        assertEquals(0.05532, lattice.getNode(2, 1).getForwardRate(), accuracy);
        assertEquals(0.50, lattice.getNode(2, 1).getWeight(), accuracy);

        assertEquals(0.04530, lattice.getNode(2, 2).getForwardRate(), accuracy);
        assertEquals(0.25, lattice.getNode(2, 2).getWeight(), accuracy);
    }
}
