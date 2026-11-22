/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument.us.municipal;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.instrument.ZeroCouponBond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.DateAdjustment;
import com.soliscode.quant.time.daycount.DayCount;

/// A zero coupon bond in the U.S. municipal bond market.
public class MunicipalZeroCouponBond extends ZeroCouponBond {

    MunicipalZeroCouponBond(final BondMarket market, final LocalDate firstSettlementDate,
            final LocalDate maturityDate, final Calendar calendar, final DateAdjustment dateAdjustment,
            final Optional<InterestRateBasis> yieldBasis, final double notional, final double offeringYield,
            final double offeringPrice, final PriceConvention priceConvention, final List<EmbeddedOption> options,
            final OptionConvention optionStrategy) {

            super(market, firstSettlementDate, maturityDate, calendar, dateAdjustment, yieldBasis, notional,
                    offeringYield, offeringPrice, priceConvention, options, optionStrategy);
    }

    /// Creates a builder for a `MunicipalZeroCouponBond`, its market [Markets#US_MUNICIPAL_BOND_MARKET].
    ///
    /// @return a new builder.
    public static Builder builder() {
        return new Builder();
    }

    /// A builder for `MunicipalZeroCouponBond` objects. Its market is set to
    /// [Markets#US_MUNICIPAL_BOND_MARKET] when it is created, and cannot be changed.
    public static class Builder extends ZeroCouponBond.AbstractBuilder<Builder, MunicipalZeroCouponBond> {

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
        public Builder copy() {
            return new Builder(this);
        }

        /// Sets the market, which for a municipal bond is always [Markets#US_MUNICIPAL_BOND_MARKET]: setting it again
        /// sets its defaults again, and any other market is refused.
        ///
        /// @param market the market, [Markets#US_MUNICIPAL_BOND_MARKET].
        /// @return this builder.
        /// @throws UnsupportedOperationException if `market` is another market.
        @Override
        public Builder setMarket(final BondMarket market) {
            if (!market.equals(Markets.US_MUNICIPAL_BOND_MARKET)) {
                throw new UnsupportedOperationException("Cannot change the market for a municipal bond to " + market);
            }
            return super.setMarket(market);
        }

        /// Builds a municipal zero-coupon bond from the fields set.
        ///
        /// @return a new municipal zero-coupon bond.
        /// @throws IncompleteBuilderException if the first settle date, maturity date or offering yield is not set.
        @Override
        public MunicipalZeroCouponBond build() {
            BondMarket market = Markets.US_MUNICIPAL_BOND_MARKET;

            LocalDate firstSettleDate = getFirstSettleDate().orElseThrow(() ->
                    new IncompleteBuilderException("Missing first settle date"));
            LocalDate maturityDate = getMaturityDate().orElseThrow(() ->
                    new IncompleteBuilderException("Missing maturity date"));

            double originalNotional = getOriginalNotional().orElse(DEFAULT_ORIGINAL_NOTIONAL);

            Calendar calendar = getHolidayCalendar().orElse(market.getDefaultCalendar());

            DayCount yieldDayCount = getYieldDayCount().orElse(market.getDefaultYieldBasis().getDayCount());
            Frequency yieldFrequency = getYieldFrequency().orElse(market.getDefaultYieldBasis().getFrequency());
            Compounding yieldCompounding = getYieldCompounding().orElse(market.getDefaultYieldBasis().getCompounding());
            // A yield basis the caller set is used as given; any other is taken from the market's zero-coupon
            // convention (F-006 requirements R-18).
            Optional<InterestRateBasis> yieldBasis = isYieldBasisGiven()
                ? Optional.of(new InterestRateBasis(yieldDayCount, yieldCompounding, yieldFrequency,
                    getYieldFinalPeriodBasis().orElse(null)))
                : Optional.empty();

            double offeringYield = getOfferingYield().orElseThrow(() ->
                new IncompleteBuilderException("Missing offering yield"));

            double offeringPrice = getOfferingPrice().orElse(originalNotional);

            PriceConvention priceConvention = getPriceConvention().orElse(market.getDefaultPriceConvention());
            OptionConvention optionStrategy = getOptionConvention().orElse(market.getDefaultOptionConvention());

            DateAdjustment dateAdjustment = getDateAdjustment().orElse(market.getDefaultDateAdjustment());

            List<EmbeddedOption> options = List.copyOf(getOptions());

            return new MunicipalZeroCouponBond(market, firstSettleDate, maturityDate, calendar, dateAdjustment,
                    yieldBasis, originalNotional, offeringYield, offeringPrice, priceConvention, options,
                    optionStrategy);
        }
    }
}
