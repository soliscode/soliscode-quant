package com.soliscode.quant.calc;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.termstructure.YieldTermStructure;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Test for CurveBootstrapCalcs")
public class CurveBootstrapCalcTest {
    private static final double ACCURACY = 0.0001;

    @Test
    @DisplayName(" that it can build a simple zero rate curve")
    void testBootstrapZeroRateCurve() {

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
            .addTerm(Quote.ofYield(0.035), builder.setMaturityDate(LocalDate.of(2020, 11, 1)).setAnnualRate(0.035))
            .addTerm(Quote.ofYield(0.040), builder.setMaturityDate(LocalDate.of(2021, 11, 1)).setAnnualRate(0.040))
            .addTerm(Quote.ofYield(0.045), builder.setMaturityDate(LocalDate.of(2022, 11, 1)).setAnnualRate(0.045))
            .build();

        ZeroRateCurve zeroCurve = CurveBootstrapCalculations.bootstrapZeroRateCurve(yieldTermStruct, Scenario.empty());

        assertEquals(0.03500, zeroCurve.forwardRate(0.0, 1.0), ACCURACY);
        assertEquals(0.04010, zeroCurve.forwardRate(0.0, 2.0), ACCURACY);
        assertEquals(0.04531, zeroCurve.forwardRate(0.0, 3.0), ACCURACY);
    }
}
