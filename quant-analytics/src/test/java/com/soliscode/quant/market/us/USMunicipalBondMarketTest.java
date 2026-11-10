package com.soliscode.quant.market.us;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.OptionConventions;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.Symbols;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendars;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Tests for USMunicipalBondMarket")
public class USMunicipalBondMarketTest {

    private BondMarket market = new USMunicipalBondMarket();

    @Test
    public void testToString() {
        assertThat(market.toString()).isEqualTo(market.getName());
    }

    @Test
    @SuppressWarnings("unlikely-arg-type")
    public void testEquals() {
        assertTrue(market.equals(market));
        assertTrue(market.equals(new USMunicipalBondMarket()));
        assertFalse(market.equals(new USTreasuryBondMarket()));
        assertFalse(market.equals("Not a Market"));
        assertFalse(market.equals(null));
    }

    @Test
    public void testGetDefaultCalendar() {
        assertThat(market.getDefaultCalendar()).isEqualTo(Calendars.SIFMA_US);
    }

    @Test
    public void testGetDefaultSettlementDateOffset() {
        // T+1: MSRB Rules G-12(b) and G-15(b), as amended effective 28 May 2024 (T+2 before then).
        assertThat(market.getDefaultSettleDelay()).isEqualTo(1);
    }

    @Test
    public void testGetDefaultYieldBasis() {
        assertThat(market.getDefaultYieldBasis()).isEqualTo(InterestRateBases.US_MUNI_BOND);
    }

    @Test
    public void testGetDefaultCouponRateBasis() {
        assertThat(market.getDefaultCouponRateBasis()).isEqualTo(InterestRateBases.US_MUNI_BOND);
    }

    @Test
    public void testgGetDefaultCallNoticeDays() {
        assertThat(market.getDefaultCallNoticeDays()).isEqualTo(30);
    }

    @Test
    public void testGetDefaultDateAdjustment() {
        assertThat(market.getDefaultDateAdjustment()).isEqualTo(DateAdjustments.FOLLOWING);
    }

    @Test
    public void testGetDefaultRollConvention() {
        assertThat(market.getDefaultRollConvention()).isEqualTo(RollConventions.DEFAULT);
    }

    @Test
    public void testGetDefaultOptionConvention() {
        assertThat(market.getDefaultOptionConvention()).isEqualTo(OptionConventions.US_MUNICIPAL);
    }

    @Test
    public void testGetDefaultPriceConvention() {
        assertThat(market.getDefaultPriceConvention()).isEqualTo(PriceConvention.CLEAN_PRICE);
    }

    @Test
    public void testGetDiscountCurveSymbol() {
        assertThat(market.getDiscountCurveSymbol()).isEqualTo(Symbols.defaultDiscountSymbol(market.getName()));
    }

    @Test
    public void testGetVolatilitySymbol() {
        assertThat(market.getVolatilitySymbol()).isEqualTo(Symbols.defaultVolatilitySymbol(market.getName()));
    }
}
