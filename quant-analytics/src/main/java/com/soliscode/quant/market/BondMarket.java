package com.soliscode.quant.market;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import com.soliscode.quant.calc.convention.YieldConvention;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConvention;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.adjust.DateAdjustment;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.Calendars;

/**
 * Contains the conventions and default values for a bond market. The predefined `BondMarket` instances can be
 * found in the utility class {@link Markets}. Additional markets can be defined by subclassing the `BondMarket`
 * interface.
 * <p>
 * Instances of the `BondMarket` interface can be used to set all the default values for a market into an
 * instrument builder. The individual settings can then be overridden as needed.
 * ```java
 *      Bond bond = new FixedCouponBond.Builder()
 *          .setMarket(Markets.US_TREASURY_BOND_MARKET)
 *          // ...
 *          .build();
 * ```
 * Using the market to initialize the builder reduces the amount of code required and allows the developer to initialize
 * the instrument for a market without having to remember all the market conventions. If some of the values need to
 * be overridden, they should be set into the builder after setting the market.
 * ```java
 *      Bond bond = new FixedCouponBond.Builder()
 *          .setMarket(Markets.US_MUNICIPAL_BOND_MARKET)
 *      `   .setCallNoticeDays(20)   // Default is 30
 *          // ...
 *          .build();
 * ```
 *
 * @author evanbergstrom
 * @since 1.0.0
 * @see Markets
 */
public interface BondMarket extends Market {

    /**
     * The default interest rate basis for computing the yield.
     *
     * @return The default yield Basis.
     * @see InterestRateBasis
     */
    InterestRateBasis getDefaultYieldBasis();

    /**
     * Gets the default interest rate basis for computing the coupon interest.
     *
     * @return The default coupon interest rate basis.
     * @see InterestRateBasis
     */
    InterestRateBasis getDefaultCouponRateBasis();

    /**
     * Gets the default number of days of notice that are required before a call can be exercised.
     * <p>
     * The call notice period specifies the minimum time frame within which the issuer must notify
     * bondholders of their intention to call the bonds. It provides bondholders with sufficient
     * time to prepare for the potential redemption of their bonds and make necessary investment decisions.
     *
     * @return The default number of days of notice before a call.
     */
    int getDefaultCallNoticeDays();

    /**
     * Gets the default date adjustment method to use for moving payments that occur on holidays to business days.
     * Possible values can be found in {@link DateAdjustments DateAdjustments}.
     *
     * @return the default date adjustment method to use.
     * @see DateAdjustment
     */
    DateAdjustment getDefaultDateAdjustment();

    /**
     * Gets the holiday calendar whose business days the market's coupon and principal payments are made on. A
     * payment date that is not a business day of this calendar is moved by the market's date adjustment. It is the
     * market's default calendar unless the market says otherwise.
     *
     * @return the calendar for payment dates.
     */
    default Calendar getDefaultPaymentCalendar() {
        return getDefaultCalendar();
    }

    /**
     * Gets the default roll convention to use for moving payments that occur at the end of the month.
     * Possible values can be found in {@link RollConvention RollConvention}.
     *
     * @return the default roll convention to use.
     * @see RollConvention
     */
    RollConvention getDefaultRollConvention();

    /**
     * Gets the default option convention to use for calculating the value of a bond. The option convention
     * determines if and how we consider optional redemptions while calculating the present value.
     * Possible values can be found in {@link OptionConventions OptionConventions}.
     *
     * @return the default option convention to use.
     * @see OptionConvention
     */
    OptionConvention getDefaultOptionConvention();

    /**
     * Gets the default price quoting convention to use for calculating the price of a bond. The price convention
     * determines if the bond price is quoted as a clean price or a dirty price.
     * Possible values can be found in {@link PriceConvention PriceConvention}.
     *
     * @return the default price quoting convention to use.
     * @see PriceConvention
     */
    PriceConvention getDefaultPriceConvention();

    /**
     * Returns the market's formula for price from yield and yield from price (F-006, task #29). A bond in the market
     * whose yield basis is the market's default prices and yields by it; with none, bonds discount each cash flow by
     * the yield basis.
     *
     * @return the market's yield convention, or empty
     */
    default Optional<YieldConvention> getYieldConvention() {
        return Optional.empty();
    }

    @Override
    default LocalDate getSettleDate(final LocalDate tradeDate) {
        return getDefaultCalendar().plusBusinessDays(tradeDate, getDefaultSettleDelay());
    }

    /**
     * Creates a new market based upon this one but with a different interest rate basis.
     *
     * @param basis the interest rate basis for the new market.
     * @return A new instance of {@code BondMarket}
     */
    default BondMarket withBasis(final InterestRateBasis basis) {
        return new Builder(this).setBasis(basis).build();
    }

    /**
     * Creates a new market based upon this one but with a different number of call notice days.
     *
     * @param noticeDays the number of days of notice.
     * @return a new instance of Market.
     */
    default BondMarket withCallNoticeDays(final int noticeDays) {
        return new Builder(this).setDefaultCallNoticeDays(noticeDays).build();
    }

    /**
     * Creates a new builder for a `BondMarket` object.
     * @return a new instance of the builder.
     */
    static Builder builder() {
        return new Builder();
    }

    /**
     * Builder for {@link BondMarket} objects.
     */
    class Builder implements com.soliscode.common.core.builder.Builder<Builder, BondMarket> {

        private static final AtomicInteger ANONYMOUS_MARKET_NUMBER = new AtomicInteger();

        private Optional<String> nameOption;
        private Optional<Calendar> defaultCalendarOption;
        private Optional<Calendar> defaultPaymentCalendarOption;
        private Optional<Integer> defaultSettlementDateOffsetOption;
        private Optional<InterestRateBasis> defaultYieldBasisOption;
        private Optional<InterestRateBasis> defaultCouponRateBasisOption;
        private Optional<Integer> defaultCallNoticeDaysOption;
        private Optional<DateAdjustment> defaultDateAdjustmentOption;
        private Optional<RollConvention> defaultRollConventionOption;
        private Optional<PriceConvention> defaultPriceConventionOption;
        private Optional<OptionConvention> defaultOptionConventionOption;
        private Optional<YieldConvention> yieldConventionOption;
        private boolean yieldConventionSet;

        /**
         * Default constructor for {@code BondMarket.Builder} objects.
         */
        public Builder() {
            this.nameOption = Optional.empty();
            this.defaultCalendarOption = Optional.empty();
            this.defaultPaymentCalendarOption = Optional.empty();
            this.defaultSettlementDateOffsetOption = Optional.empty();
            this.defaultYieldBasisOption = Optional.empty();
            this.defaultCouponRateBasisOption = Optional.empty();
            this.defaultCallNoticeDaysOption = Optional.empty();
            this.defaultDateAdjustmentOption = Optional.empty();
            this.defaultRollConventionOption = Optional.empty();
            this.defaultPriceConventionOption = Optional.empty();
            this.defaultOptionConventionOption = Optional.empty();
            this.yieldConventionOption = Optional.empty();
        }

        /**
         * Copy constructor for {@code BondMarket.Builder} objects.
         *
         * @param other the builder to copy.
         */
        public Builder(final Builder other) {
            this.nameOption = other.nameOption;
            this.defaultCalendarOption = other.defaultCalendarOption;
            this.defaultPaymentCalendarOption = other.defaultPaymentCalendarOption;
            this.defaultSettlementDateOffsetOption = other.defaultSettlementDateOffsetOption;

            this.defaultYieldBasisOption = other.defaultYieldBasisOption;
            this.defaultCouponRateBasisOption = other.defaultCouponRateBasisOption;
            this.defaultCallNoticeDaysOption = other.defaultCallNoticeDaysOption;
            this.defaultDateAdjustmentOption = other.defaultDateAdjustmentOption;
            this.defaultRollConventionOption = other.defaultRollConventionOption;
            this.defaultPriceConventionOption = other.defaultPriceConventionOption;
            this.defaultOptionConventionOption = other.defaultOptionConventionOption;
            this.yieldConventionOption = other.yieldConventionOption;
            this.yieldConventionSet = other.yieldConventionSet;
        }

        /**
         * Creates a builder based upon the fields in a market object.
         * @param market the market object to use to initialize the builder.
         */
        public Builder(final BondMarket market) {
            this.nameOption = Optional.of(market.getName());
            this.defaultCalendarOption = Optional.of(market.getDefaultCalendar());
            this.defaultPaymentCalendarOption = ownPaymentCalendar(market);
            this.defaultSettlementDateOffsetOption = Optional.of(market.getDefaultSettleDelay());
            this.defaultYieldBasisOption = Optional.of(market.getDefaultYieldBasis());
            this.defaultCouponRateBasisOption = Optional.of(market.getDefaultCouponRateBasis());
            this.defaultCallNoticeDaysOption = Optional.of(market.getDefaultCallNoticeDays());
            this.defaultDateAdjustmentOption = Optional.of(market.getDefaultDateAdjustment());
            this.defaultRollConventionOption = Optional.of(market.getDefaultRollConvention());
            this.defaultPriceConventionOption = Optional.of(market.getDefaultPriceConvention());
            this.defaultOptionConventionOption = Optional.of(market.getDefaultOptionConvention());
            this.yieldConventionOption = market.getYieldConvention();
        }

        /**
         * The payment calendar of a market, if it has one of its own: a market whose payments follow its default
         * calendar gives none, so that a builder copied from it pays on the calendar it is later given.
         *
         * @param market the market.
         * @return the market's payment calendar, if it differs from its default calendar.
         */
        static Optional<Calendar> ownPaymentCalendar(final BondMarket market) {
            final Calendar payment = market.getDefaultPaymentCalendar();
            return payment.equals(market.getDefaultCalendar()) ? Optional.empty() : Optional.of(payment);
        }

        /**
         * Sets the calendar whose business days the market's payments are made on into the builder. If it is not
         * set, payments are made on the business days of the market's default calendar.
         *
         * @param defaultPaymentCalendar the payment calendar.
         * @return An instance of the builder.
         * @throws NullPointerException if {@code defaultPaymentCalendar} is {@code null}.
         */
        public Builder setDefaultPaymentCalendar(final Calendar defaultPaymentCalendar) {
            defaultPaymentCalendarOption = Optional.of(
                Objects.requireNonNull(defaultPaymentCalendar, "defaultPaymentCalendar"));
            return self();
        }

        /**
         * Sets the name of the market into the builder.
         *
         * @param name the name of the market.
         * @return An instance of the builder.
         */
        public Builder setName(final String name) {
            nameOption = Optional.of(name);
            return self();
        }

        /**
         * Sets the default holiday calendar into the builder. If no calendar is set, the market
         * will not have any holidays (see {@link Calendars#NONE})
         *
         * @param defaultCalendar the default holiday calendar to set.
         * @return An instance of the builder.
         * @throws NullPointerException if the {@code defaultCalendar} argument is null.
         */
        public Builder setDefaultCalendar(final Calendar defaultCalendar) {
            defaultCalendarOption = Optional.of(defaultCalendar);
            return self();
        }

        /**
         * Set the default settlement date offset into the builder. If it is not set, the value will
         * be 0 (i.e. same day settle).
         *
         * @param defaultSettlementDateOffset the settlement date offset.
         * @return An instance of the builder.
         */
        public Builder setDefaultSettlementDateOffset(final int defaultSettlementDateOffset) {
            this.defaultSettlementDateOffsetOption = Optional.of(defaultSettlementDateOffset);
            return self();
        }

        /**
         * Sets the default yield basis and the default coupon rate basis into the builder. Most bond have the same
         * interest rate basis for both the yield convention and the interest payment calculation. This method allows
         * both to be set at the same time.
         *
         * @param basis the rate basis to set.
         * @return An instance of the builder.
         * @throws NullPointerException if the {@code basis} argument is null.
         */
        public Builder setBasis(final InterestRateBasis basis) {
            clearConventionIfChanged(basis);
            defaultYieldBasisOption = Optional.of(basis);
            defaultCouponRateBasisOption = Optional.of(basis);
            return self();
        }

        /**
         * Sets the default yield basis into the builder. This will be the default interest rate basis for computing
         * the yield. If it is not set, the value off the coupon rate basis will be used. If neither of these fields is
         * set the default basis will be used: Semi-Annual, Actual/Actual (see {@link InterestRateBases#DEFAULT}).
         *
         * @param yieldBasis the yield basis to set.
         * @return An instance of the builder.
         * @throws NullPointerException if the {@code yieldBasis} argument is null.
         */
        public Builder setDefaultYieldBasis(final InterestRateBasis yieldBasis) {
            clearConventionIfChanged(yieldBasis);
            defaultYieldBasisOption = Optional.of(yieldBasis);
            return self();
        }

        /**
         * Sets the default coupon rate basis into the builder. This will be the default interest rate basis for
         * computing the coupon payments. If it is not set, the value off the yield basis will be used. If neither of
         * these fields is set the default basis will be used: Semi-Annual, Actual/Actual
         * (see {@link InterestRateBases#DEFAULT}).
         *
         * @param couponRateBasis the coupon rate basis to set.
         * @return An instance of the builder.
         * @throws NullPointerException if the {@code couponRateBasis} argument is null.
         */
        public Builder setDefaultCouponRateBasis(final InterestRateBasis couponRateBasis) {
            defaultCouponRateBasisOption = Optional.of(couponRateBasis);
            return self();
        }

        /**
         * Sets the default number of call notice days into the builder. If this value is not set, the default value
         * of 0 (same day notice) will be used.
         *
         * @param defaultCallNoticeDays the default number of call notice days.
         * @return An instance of the builder.
         */
        public Builder setDefaultCallNoticeDays(final int defaultCallNoticeDays) {
            defaultCallNoticeDaysOption = Optional.of(defaultCallNoticeDays);
            return self();
        }

        /**
         * Set the default date adjustment methodology for payments that occur on non-business days.
         * @param defaultDateAdjustment the default date adjustment methodology to use.
         * @return An instance of the builder.
         * @throws NullPointerException if the `defaultDateAdjustment` argument is null.
         */
        public Builder setDefaultDateAdjustment(final DateAdjustment defaultDateAdjustment) {
            defaultDateAdjustmentOption = Optional.of(defaultDateAdjustment);
            return self();
        }

        /**
         * Sets the default end of month roll convention into the builder.
         * @param defaultRollConvention the default roll convention to use.
         * @return An instance of the builder.
         * @throws NullPointerException if the `defaultRollConvention` argument is null.
         */
        public Builder setDefaultRollConvention(final RollConvention defaultRollConvention) {
            defaultRollConventionOption = Optional.of(defaultRollConvention);
            return self();
        }

        /**
         * Set the default price convention into the builder. If the price convention is not set, the
         * default value of {@link PriceConvention#CLEAN_PRICE} will be used.
         * @param defaultPriceConvention the default price convention.
         * @return An instance of the builder.
         */
        public Builder setDefaultPriceConvention(final PriceConvention defaultPriceConvention) {
            defaultPriceConventionOption = Optional.of(defaultPriceConvention);
            return self();
        }

        /**
         * Set the default option convention into the builder. If the option convention is not set, the
         * default value of {@link OptionConventions#FIRST_CALL} will be used.
         * @param defaultOptionConvention the default option convention.
         * @return An instance of the builder.
         */
        public Builder setDefaultOptionConvention(final OptionConvention defaultOptionConvention) {
            defaultOptionConventionOption = Optional.of(defaultOptionConvention);
            return self();
        }

        /**
         * Creates an instance of {@link CustomBondMarket} based upon the values that have been set into the
         * builder.
         * @return An instance of {@code BondMarket}.
         */
        @Override
        public BondMarket build() {
            String name = nameOption.orElse(getAnonymousMarketName());
            Calendar calendar = defaultCalendarOption.orElse(Calendars.NONE);
            int settlementDateOffset = defaultSettlementDateOffsetOption.orElse(0);

            InterestRateBasis yieldBasis = defaultYieldBasisOption.orElse(
                    defaultCouponRateBasisOption.orElse(InterestRateBases.DEFAULT));

            InterestRateBasis couponBasis = defaultCouponRateBasisOption.orElse(
                    defaultYieldBasisOption.orElse(InterestRateBases.DEFAULT));

            int callNoticeDays  = defaultCallNoticeDaysOption.orElse(0);
            DateAdjustment dateAdjustment = defaultDateAdjustmentOption.orElse(DateAdjustments.NONE);
            RollConvention rollConvention = defaultRollConventionOption.orElse(RollConventions.DEFAULT);
            PriceConvention priceConvention = defaultPriceConventionOption.orElse(PriceConvention.CLEAN_PRICE);
            OptionConvention optionConvention = defaultOptionConventionOption.orElse(OptionConventions.FIRST_CALL);

            Calendar paymentCalendar = defaultPaymentCalendarOption.orElse(calendar);

            return new CustomBondMarket(name, calendar, paymentCalendar, settlementDateOffset, yieldBasis, couponBasis,
                    callNoticeDays, dateAdjustment, rollConvention, optionConvention, priceConvention,
                    yieldConventionOption.orElse(null));
        }

        /**
         * Sets the market's yield convention (F-006). A builder made from a market keeps the market's convention
         * until a different yield basis is set, which clears it; a convention set here is never cleared.
         *
         * @param yieldConvention the yield convention
         * @return this builder
         * @throws NullPointerException if {@code yieldConvention} is {@code null}
         */
        public Builder setYieldConvention(final YieldConvention yieldConvention) {
            yieldConventionOption = Optional.of(Objects.requireNonNull(yieldConvention, "yieldConvention"));
            yieldConventionSet = true;
            return self();
        }

        /// Clears a convention inherited from a market when the yield basis changes from the market's: the convention
        /// is the market's formula for its own basis (F-006 R-25).
        private void clearConventionIfChanged(final InterestRateBasis yieldBasis) {
            if (!yieldConventionSet && defaultYieldBasisOption.map(basis -> !basis.equals(yieldBasis)).orElse(false)) {
                yieldConventionOption = Optional.empty();
            }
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

        private static String getAnonymousMarketName() {
            return "market-" + ANONYMOUS_MARKET_NUMBER.getAndIncrement();
        }
    }
}
