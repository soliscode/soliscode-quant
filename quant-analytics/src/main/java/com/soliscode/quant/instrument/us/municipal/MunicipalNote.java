/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument.us.municipal;

import java.time.LocalDate;
import java.util.Optional;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.instrument.InterestAtMaturityBond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.rate.Compounding;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.DateAdjustment;
import com.soliscode.quant.time.daycount.DayCount;

/**
 * A short dated interest at maturity bond issues by a U.S. municipality.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class MunicipalNote extends InterestAtMaturityBond {

    /**
     * Fields constructor for {@code MunicipalNote} objects. Instances of municipal not should be constructed
     * using the builder {@code MunicipalNote.Builder} class.
     *
     * @param market                Market the bonds trades in.
     * @param firstSettleDate       Date the bond can settle after issuance.
     * @param maturityDate          Date the bond matures and the final principal payment is made.
     * @param accrualRate           Interest accrual rate expressed as a decimal (e.g. 5% = 0.05).
     * @param notional              Notional amount (face value) of the bond.
     * @param calendar              Calendar used to define the business days for the market.
     * @param yieldBasis            Basis used for computing the yield, or empty to take it from the market's
     *                              convention.
     * @param offeringYield         Yield of the bond based upon it;s offering price.
     * @param offeringPrice         Price at issuance.
     * @param priceConvention       The convention used to quote the price of the bond.
     */
    protected MunicipalNote(final BondMarket market, final LocalDate firstSettleDate, final LocalDate maturityDate,
            final FixedRate accrualRate, final double notional,
            final Calendar calendar, final Optional<InterestRateBasis> yieldBasis, final double offeringYield,
            final double offeringPrice, final PriceConvention priceConvention) {
        super(market, firstSettleDate, maturityDate, accrualRate, notional, calendar, yieldBasis,
                offeringYield, offeringPrice, priceConvention);
    }

    /**
     * Fields constructor for {@code MunicipalNote} objects paid at maturity on the date the date adjustment given
     * moves it to (F-006 design section 11.1); otherwise as the constructor without it, which takes the market's
     * default date adjustment. Instances of municipal not should be constructed using the builder
     * {@code MunicipalNote.Builder} class.
     *
     * @param market                Market the bonds trades in.
     * @param firstSettleDate       Date the bond can settle after issuance.
     * @param maturityDate          Date the bond matures and the final principal payment is scheduled.
     * @param accrualRate           Interest accrual rate expressed as a decimal (e.g. 5% = 0.05).
     * @param notional              Notional amount (face value) of the bond.
     * @param calendar              Calendar used to define the business days for the market.
     * @param dateAdjustment        The date adjustment that moves the payment at maturity to a business day.
     * @param yieldBasis            Basis used for computing the yield, or empty to take it from the market's
     *                              convention.
     * @param offeringYield         Yield of the bond based upon it;s offering price.
     * @param offeringPrice         Price at issuance.
     * @param priceConvention       The convention used to quote the price of the bond.
     * @throws NullPointerException if an argument is {@code null}.
     */
    protected MunicipalNote(final BondMarket market, final LocalDate firstSettleDate, final LocalDate maturityDate,
            final FixedRate accrualRate, final double notional, final Calendar calendar,
            final DateAdjustment dateAdjustment, final Optional<InterestRateBasis> yieldBasis,
            final double offeringYield, final double offeringPrice, final PriceConvention priceConvention) {
        super(market, firstSettleDate, maturityDate, accrualRate, notional, calendar, dateAdjustment, yieldBasis,
                offeringYield, offeringPrice, priceConvention);
    }

    /**
     * Creates a builder for a {@code MunicipalNote}, its market {@link Markets#US_MUNICIPAL_BOND_MARKET}.
     *
     * @return a new builder.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Builder class for {@code MunicipalNote} objects.
     */
    public static class Builder extends InterestAtMaturityBond.AbstractBuilder<Builder, MunicipalNote> {

        /**
         * Default constructor for {@code MunicipalNote#Builder} objects.
         */
        Builder() {
            super();
            setMarket(Markets.US_MUNICIPAL_BOND_MARKET);
        }

        /**
         * Copy constructor for {@code MunicipalNote#Builder} objects.
         *
         * @param other the builder to copy.
         */
        Builder(final Builder other) {
            super(other);
        }

        /**
         * Constructor to initialize a builder from an existing bond.
         *
         * @param bond the bond to initialize the builder with.
         */
        Builder(final MunicipalNote bond) {
            super(bond);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final Builder self() {
            return this;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public final Builder copy() {
            return new Builder(this);
        }

        /**
         * {@inheritDoc}
         * Reseting the market for a municipal note is not allowed. It must always be an instance of
         * {@link Markets#US_MUNICIPAL_BOND_MARKET}, so it sets nothing: a date adjustment not set is that market's when
         * the note is built.
         *
         * @throws UnsupportedOperationException if called.
         */
        @Override
        public final Builder setMarket(final BondMarket market) {
            if (!market.equals(Markets.US_MUNICIPAL_BOND_MARKET)) {
                throw new UnsupportedOperationException("Cannot change the market for a municipal note to " + market);
            }
            return self();
        }

        /**
         * Builds an instance of {@code MunicipalNote} based upon the fields set into the builder.
         *
         * @return a new municipal note.
         */
        @Override
        public final MunicipalNote build() {
            BondMarket market = Markets.US_MUNICIPAL_BOND_MARKET;

            LocalDate firstSettleDate = getFirstSettleDate().orElseThrow(() ->
                    new IncompleteBuilderException("Missing first settle date"));
            LocalDate maturityDate = getMaturityDate().orElseThrow(() ->
                    new IncompleteBuilderException("Missing maturity date"));

            double originalNotional = getOriginalNotional().orElse(DEFAULT_ORIGINAL_NOTIONAL);

            double annualRate = getAnnualRate().orElseThrow(() ->
                    new IncompleteBuilderException("Missing annual coupon rate"));

            Frequency frequency = getAccrualFrequency().orElse(market.getDefaultCouponRateBasis().getFrequency());
            // An accrual compounding the caller did not give is the market convention's (G-33(b)(i)(A): simple).
            Compounding compounding = getCompounding().orElseGet(() -> market.getMarketConvention()
                    .getInterestAtMaturityAccrualCompounding()
                    .orElse(market.getDefaultCouponRateBasis().getCompounding()));
            DayCount dayCounter = getDayCount().orElse(market.getDefaultCouponRateBasis().getDayCount());
            FixedRate accrualRate = new FixedRate(annualRate,
                new InterestRateBasis(dayCounter, compounding, frequency));

            Calendar calendar = getHolidayCalendar().orElse(market.getDefaultCalendar());

            DayCount yieldDayCount = getYieldDayCount().orElse(market.getDefaultYieldBasis().getDayCount());
            Frequency yieldFrequency = getYieldFrequency().orElse(market.getDefaultYieldBasis().getFrequency());
            Compounding yieldCompounding = getYieldCompounding().orElse(market.getDefaultYieldBasis().getCompounding());
            // A yield basis the caller set is used as given; any other is taken from the market's convention: under
            // MSRB Rule G-33(b)(i)(A), simple interest on the issuer's day count from the issue date (F-006 R-15).
            Optional<InterestRateBasis> yieldBasis = isYieldBasisGiven()
                ? Optional.of(new InterestRateBasis(yieldDayCount, yieldCompounding, yieldFrequency,
                    getYieldFinalPeriodBasis().orElse(null)))
                : Optional.empty();

            double offeringYield = getOfferingYield().orElse(annualRate);
            double offeringPrice = getOfferingPrice().orElse(originalNotional);

            PriceConvention priceConvention = getPriceConvention().orElse(market.getDefaultPriceConvention());

            DateAdjustment dateAdjustment = getDateAdjustment().orElse(market.getDefaultDateAdjustment());

            return new MunicipalNote(market, firstSettleDate, maturityDate, accrualRate, originalNotional,
                    calendar, dateAdjustment, yieldBasis, offeringYield, offeringPrice, priceConvention);
        }
    }
}
