package com.soliscode.quant.instrument.us.municipal;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import org.jetbrains.annotations.NotNull;

import com.soliscode.quant.core.builder.IncompleteBuilderException;
import com.soliscode.quant.instrument.ZeroCouponBond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.daycount.DayCount;

/// A zero coupon bond in the U.S. municipal bond market.
public class MunicipalZeroCouponBond extends ZeroCouponBond {

    MunicipalZeroCouponBond(final BondMarket market, final LocalDate firstSettlementDate,
            final LocalDate maturityDate, final Calendar calendar,
            final InterestRateBasis yieldBasis, final double notional, final double offeringYield,
            final double offeringPrice, final PriceConvention priceConvention, final List<EmbeddedOption> options,
            final OptionConvention optionStrategy) {

            super(market, firstSettlementDate, maturityDate, calendar, yieldBasis, notional,
                    offeringYield, offeringPrice, priceConvention, options, optionStrategy);
    }

    /// A builder for `MunicipalZeroCouponBond` objects. Its market is set to
    /// [Markets#US_MUNICIPAL_BOND_MARKET] when it is created.
    public static class Builder extends ZeroCouponBond.AbstractBuilder<Builder, ZeroCouponBond> {

        Builder() {
            super();
            setMarket(Markets.US_MUNICIPAL_BOND_MARKET);
        }

        Builder(final Builder other) {
            super(other);
        }

        @Override
        public Builder self() {
            return this;
        }

        @Override
        public @NotNull Builder copy() {
            return new Builder(this);
        }

        @Override
        public Builder setMarket(final BondMarket market) {
            throw new UnsupportedOperationException("Cannot change the market for a municipal bond to " + market);
        }

        @Override
        public @NotNull MunicipalZeroCouponBond build() {
            BondMarket market = Markets.US_MUNICIPAL_BOND_MARKET;

            LocalDate firstSettleDate = getFirstSettleDate().orElse(LocalDate.now());
            LocalDate maturityDate = getMaturityDate().orElseThrow(() ->
                    new IncompleteBuilderException("Missing maturity date"));

            double originalNotional = getOriginalNotional().orElse(DEFAULT_ORIGINAL_NOTIONAL);

            Calendar calendar = getHolidayCalendar().orElse(market.getDefaultCalendar());

            DayCount yieldDayCount = getYieldDayCount().orElse(market.getDefaultYieldBasis().getDayCount());
            Frequency yieldFrequency = getYieldFrequency().orElse(market.getDefaultYieldBasis().getFrequency());
            Compounding yieldCompounding = getYieldCompounding().orElse(market.getDefaultYieldBasis().getCompounding());
            InterestRateBasis yieldBasis = new InterestRateBasis(yieldDayCount, yieldCompounding, yieldFrequency);

            double offeringYield = getOfferingYield().orElseThrow(() ->
                new IncompleteBuilderException("Missing offering yield"));

            double offeringPrice = getOfferingPrice().orElse(originalNotional);

            PriceConvention priceConvention = getPriceConvention().orElse(market.getDefaultPriceConvention());
            OptionConvention optionStrategy = getOptionConvention().orElse(market.getDefaultOptionConvention());

            List<EmbeddedOption> options = Collections.unmodifiableList(getOptions());

            return new MunicipalZeroCouponBond(market, firstSettleDate, maturityDate, calendar,
                    yieldBasis, originalNotional, offeringYield, offeringPrice, priceConvention, options,
                    optionStrategy);
        }
    }
}
