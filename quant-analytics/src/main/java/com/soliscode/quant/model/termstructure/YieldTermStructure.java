package com.soliscode.quant.model.termstructure;

import java.time.LocalDate;
import java.util.Optional;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.calc.CurveBootstrapCalculations;
import com.soliscode.quant.calc.CurveBootstrapException;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Market;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.Curve;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.series.DateSeries;

/**
 * A term structure of yields for debt instruments. A yield term structure represents the rates
 * in a market using the yields of debt instruments (e.g. bonds, bills, notes, etc.) with various
 * redemption dates.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class YieldTermStructure extends AbstractTermStructure<YieldTerm> {

    private final InterestRateBasis basis;

    /**
     * Fields constructor for a {@code YieldTermStructure}. Consider using the builder class
     * {@link YieldTermStructure.Builder} instead of this constructor.
     *
     * @param baseDate the base date for the term structure.
     * @param terms the terms for the term structure.
     * @param basisArg the interest rate basis for the term structure.
     * @throws NullPointerException if the {@code baseDate}, {@code terms}, or {@code basis} arguments are null.
     */
    protected YieldTermStructure(final LocalDate baseDate, final DateSeries<YieldTerm> terms,
            final InterestRateBasis basisArg) {
        super(baseDate, terms);
        Preconditions.notNull(basisArg);
        this.basis = basisArg;
    }

    /**
     * Creates a zero rate curve based upon the instruments in the term structure and the related quotes. This is done
     * using a bootstrapping methodology for each maturity date in the term structure.
     *
     * @param scenario the scenario to use for any instruments with uncertain cashflows.
     * @return the zero rate curve.
     * @throws NullPointerException if the {@code scenario} argument is null.
     * @throws CurveBootstrapException if the curve cannot reprice an instrument of the term structure.
     * @throws IllegalArgumentException if two terms are at the same number of years in the term structure's day
     *         count.
     * @see CurveBootstrapCalculations#bootstrapZeroRateCurve
     */
    public ZeroRateCurve getZeroRateCurve(final Scenario scenario) {
        return CurveBootstrapCalculations.bootstrapZeroRateCurve(this, scenario);
    }

    /**
     * Creates a zero rate curve based upon the instruments in the term structure and the related quotes. This is done
     * using a bootstrapping methodology for each maturity date in the term structure. This method allows the
     * specification of the builder to use to create the underlying curve representation for the zero rate curve.
     *
     * @param scenario the scenario to use for any instruments with uncertain cashflows.
     * @param builder the builder to use for the underlying curve representation.
     * @return the zero rate curve.
     * @throws NullPointerException if the {@code scenario} argument is null.
     * @throws CurveBootstrapException if the curve cannot reprice an instrument of the term structure.
     * @throws IllegalArgumentException if {@code builder} holds a point at or after the first term, or two terms are
     *         at the same number of years in the term structure's day count.
     * @see CurveBootstrapCalculations#bootstrapZeroRateCurve
     */
    public ZeroRateCurve getZeroRateCurve(final Scenario scenario, final Curve.Builder builder) {
        return CurveBootstrapCalculations.bootstrapZeroRateCurve(this, scenario, builder);
    }

    /**
     * Gets the interest rate basis for the term structure.
     * @return the interest rate basis.
     */
    public InterestRateBasis getBasis() {
        return basis;
    }

    /**
     * Builder class for {@link YieldTermStructure} objects.
     *
     * @author evanbergstrom
     * @since 1.0.0
     */
    public static class Builder extends AbstractTermStructure.Builder<YieldTerm, Builder, YieldTermStructure> {

        private Optional<BondMarket> marketOption = Optional.empty();
        private final Optional<Bond.Builder<?, ?>> builderOption;

        /**
         * Default constructor for {@code YieldTermStructure.Builder} objects.
         */
        public Builder() {
            super();
            this.builderOption = Optional.empty();
        }

        /**
         * Constructor for {@code YieldTermStructure.Builder} objects that allows specification of
         * the builder the bonds. This builder will be used when adding a term based upon the maturity date.
         *
         * @param builder the builder for the bonds.
         */
        public Builder(final Bond.Builder<?, ?> builder) {
            super();
            this.builderOption = Optional.of(builder);
        }

        /**
         * Copy constructor for the builder.
         *
         * @param other the builder to copy.
         */
        public Builder(final Builder other) {
            super(other);
            this.builderOption = other.builderOption;
            this.marketOption = other.marketOption;
        }

        /**
         * Sets the market for the instruments into the builder.
         *
         * @param market the market the instruments are traded in.
         * @return An instance of the builder.
         * @throws NullPointerException if the {@code market} argument is null.
         */
        public Builder setMarket(final BondMarket market) {
            this.marketOption = Optional.of(market);
            return this;
        }

        /**
         * Adds a term to the builder based upon a date, a bond for that date, and a quote for the bond.
         * @param date the date for the term.
         * @param bond the bond for the term.
         * @param quote a market quote for the bond.
         * @return An instance of the builder.
         * @throws IllegalArgumentException if a term was already added at {@code date}.
         */
        public Builder addTerm(final LocalDate date, final Bond bond, final Quote quote) {
            addTerm(date, new YieldTerm(bond, quote));
            return self();
        }

        /**
         * Adds a term to the builder based upon a quote and a builder to use to create the bond. The date for the term
         * will be the maturity date for the bond.
         *
         * @param <B> The type of the builder
         * @param <I> The type of the bond.
         * @param quote A quote for the bond.
         * @param termBuilder An instance of the bond builder.
         * @return An instance of the term structure builder.
         * @throws IllegalArgumentException if a term was already added at the bond's maturity date.
         */
        public <B extends Bond.Builder<B, I>, I extends Bond> Builder addTerm(final Quote quote, final B termBuilder) {
            I bond = termBuilder.build();
            addTerm(bond.getMaturityDate(), new YieldTerm(bond, quote));
            return self();
        }

        /**
         * Adds a term to the term structure for a given maturity date. the bond builder used to create this term
         * structure builder will be used to create the bond given the maturity date. This method is useful when
         * creating a term structure for a set of bond with identical characteristics.
         *
         * @param maturityDate the maturity date for the bond.
         * @param quote a quote for the bond.
         * @return An instance of the builder.
         * @throws IllegalArgumentException if a term was already added at {@code maturityDate}.
         */
        public Builder addTerm(final LocalDate maturityDate, final Quote quote) {
            Bond.Builder<?, ?> builder = builderOption.orElseThrow(
                    () -> new IncompleteBuilderException("Must have a bond builder to use this method."));

            Bond bond = builder.setMaturityDate(maturityDate).build();
            addTerm(maturityDate, new YieldTerm(bond, quote));
            return self();
        }

        /**
         * A convenience function to add a fixed coupon bond asa term in the term structure. The bond will have the
         * same basis as the term structure, no embedded options and will otherwise have the normal default values for
         * {@link FixedCouponBond} and the {@link Market} if it has been set into the builder. The bond's first settle
         * date is the term structure's base date, which must be set first.
         *
         * @param maturityDate the maturity date for the bond.
         * @param couponRate   the coupon rate for the bond.
         * @param quote        a market quote for the bond.
         * @return An instance of the builder.
         * @throws IllegalArgumentException if a term was already added at {@code maturityDate}.
         * @throws IncompleteBuilderException if the base date is not set.
         */
        public Builder addFixedCouponTerm(final LocalDate maturityDate, final double couponRate, final Quote quote) {
            FixedCouponBond.Builder bondBuilder = FixedCouponBond.builder()
                .setFirstSettleDate(getBaseDate().orElseThrow(
                    () -> new IncompleteBuilderException("Must set the base date to use this method.")))
                .setMaturityDate(maturityDate)
                .setAnnualRate(couponRate);

            marketOption.ifPresent(bondBuilder::setMarket);

            FixedCouponBond bond = bondBuilder.build();

            addTerm(maturityDate, new YieldTerm(bond, quote));
            return self();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Builder self() {
            return this;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Builder copy() {
            return new Builder(this);
        }

        /**
         * Creates an instance of {@code YieldTermStructure} based upon the fields set into the builder.
         *
         * @return A new instance of {@code YieldTermStructure}
         */
        @Override
        public YieldTermStructure build() {
            LocalDate baseDate = getBaseDate().orElseThrow(() ->
                new IncompleteBuilderException("Must have a base date"));

            InterestRateBasis basis = marketOption.orElse(Markets.DEFAULT_BOND_MARKET).getDefaultYieldBasis();

            return new YieldTermStructure(baseDate, getTerms(), basis);
        }
    }
}
