/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.market;

import java.time.LocalDate;
import java.util.Currency;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.rate.InterestRateBases;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConvention;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.DateAdjustment;
import com.soliscode.quant.time.calendar.catalog.Calendars;

/**
 * Contains the conventions and default values for a bond market. The predefined `BondMarket` instances can be
 * found in the utility class {@link com.soliscode.quant.market.catalog.Markets Markets}. Additional markets can be
 * defined by subclassing the `BondMarket`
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
 * @see com.soliscode.quant.market.catalog.Markets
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
     * Returns the parameters of the market's price, yield and accrued-interest convention (F-006 design section 4),
     * which its bonds take when they are built. A market with no convention of its own has
     * {@link MarketConvention#DEFAULT}, the calculation as it was before F-006.
     *
     * @return the market convention
     */
    default MarketConvention getMarketConvention() {
        return MarketConvention.DEFAULT;
    }

    /**
     * Returns the change of the market's settlement lag on a date, if it has one (F-002 requirements R-36).
     *
     * @return the change, or empty by default.
     */
    default Optional<SettlementChange> getSettlementChange() {
        return Optional.empty();
    }

    /**
     * {@inheritDoc} It is the market's {@link #getSettlementChange()}'s for the trade dates that applies to.
     */
    @Override
    default int getSettleDelay(final LocalDate tradeDate) {
        return getSettlementChange().filter(change -> change.appliesTo(tradeDate)).map(SettlementChange::offset)
                .orElseGet(this::getDefaultSettleDelay);
    }

    /**
     * Returns how the market rounds the amounts of a settlement, if a rule is known for it (F-002 requirements
     * R-37). No calculation reads it: they return unrounded values.
     *
     * @return the rule, or empty by default.
     */
    default Optional<SettlementRounding> getSettlementRounding() {
        return Optional.empty();
    }

    /**
     * Creates a new market based upon this one but with a different interest rate basis, as both its default yield
     * basis and its default coupon rate basis ({@link Builder#setBasis(InterestRateBasis)}).
     * <p>
     * A fixed coupon follows its coupon rate basis's compounding (F-006 design section 10.1), so a market derived
     * with a compounded basis pays compounded coupons, unlike a US market it came from, whose coupon basis is
     * {@code SIMPLE}: {@code US_TREASURY_BOND_MARKET.withBasis(InterestRateBases.US_TREASURY_BOND)} gives a
     * {@code PERIODIC} coupon basis, so a short first coupon pays (1 + R/2)<sup>2f</sup> &minus; 1. A market wanting
     * simple coupons sets the coupon basis apart ({@link Builder#setDefaultCouponRateBasis(InterestRateBasis)}).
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
        private Optional<MarketConvention> marketConventionOption;
        private Optional<Currency> currencyOption;
        private Optional<SettlementChange> settlementChangeOption = Optional.empty();
        // Whether the caller set the change, rather than the market the builder was made from.
        private boolean settlementChangeGiven;
        private Optional<SettlementRounding> settlementRoundingOption = Optional.empty();

        /**
         * Default constructor for {@code BondMarket.Builder} objects. It has no currency: one must be set before
         * {@link #build()}.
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
            this.marketConventionOption = Optional.empty();
            this.currencyOption = Optional.empty();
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
            this.marketConventionOption = other.marketConventionOption;
            this.currencyOption = other.currencyOption;
            this.settlementChangeOption = other.settlementChangeOption;
            this.settlementChangeGiven = other.settlementChangeGiven;
            this.settlementRoundingOption = other.settlementRoundingOption;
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
            this.marketConventionOption = Optional.of(market.getMarketConvention());
            this.currencyOption = Optional.of(market.getCurrency());
            this.settlementChangeOption = market.getSettlementChange();
            this.settlementRoundingOption = market.getSettlementRounding();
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
         * A change of the lag kept from the market the builder was made from is dropped, so that every trade settles
         * with this lag; one set with {@link #setSettlementChange(LocalDate, int)} stays.
         *
         * @param defaultSettlementDateOffset the settlement date offset.
         * @return An instance of the builder.
         */
        public Builder setDefaultSettlementDateOffset(final int defaultSettlementDateOffset) {
            this.defaultSettlementDateOffsetOption = Optional.of(defaultSettlementDateOffset);
            if (!settlementChangeGiven) {
                this.settlementChangeOption = Optional.empty();
            }
            return self();
        }

        /**
         * Sets the default yield basis and the default coupon rate basis into the builder. Most bond have the same
         * interest rate basis for both the yield convention and the interest payment calculation. This method allows
         * both to be set at the same time.
         * <p>
         * A fixed coupon follows its coupon rate basis's compounding (F-006 design section 10.1), so a basis with
         * compounding, such as {@link InterestRateBases#US_TREASURY_BOND} ({@code PERIODIC}), gives the market's
         * bonds compounded coupons: a short first coupon pays (1 + R/2)<sup>2f</sup> &minus; 1, f its fraction. The
         * US markets' own coupon bases are {@code SIMPLE} ({@link InterestRateBases#US_TREASURY_COUPON} and the
         * others). A market wanting simple coupons with a compounded yield basis sets the coupon basis apart, with
         * {@link #setDefaultCouponRateBasis(InterestRateBasis)}.
         *
         * @param basis the rate basis to set.
         * @return An instance of the builder.
         * @throws NullPointerException if the {@code basis} argument is null.
         */
        public Builder setBasis(final InterestRateBasis basis) {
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
         * @throws IncompleteBuilderException if no currency is set (F-001 requirements D-6).
         * @throws IllegalArgumentException if the default settlement date offset is negative.
         */
        @Override
        public BondMarket build() {
            final Currency currency = currencyOption.orElseThrow(
                    () -> new IncompleteBuilderException("currency is required: every market has a currency"));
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
                    marketConventionOption.orElse(MarketConvention.DEFAULT), currency, settlementChangeOption,
                    settlementRoundingOption);
        }

        /**
         * Sets the currency the market's instruments are denominated in (F-001 requirements D-6). It must be set:
         * {@link #build()} refuses a builder without one, unless the builder was made from a market, whose currency
         * it takes.
         *
         * @param currency the currency.
         * @return this builder.
         * @throws NullPointerException if {@code currency} is {@code null}.
         */
        public Builder setCurrency(final Currency currency) {
            this.currencyOption = Optional.of(Objects.requireNonNull(currency, "currency"));
            return self();
        }

        /**
         * Sets a change of the settlement lag on a date (F-002 requirements R-36): trades on or after it settle with
         * the new lag, and trades before it with the default one. If it is not set, a builder made from a market keeps
         * that market's change until its default lag is set; a new builder has none.
         *
         * @param firstTradeDate the first trade date with the new lag.
         * @param offset         the new lag, in business days after the trade date.
         * @return An instance of the builder.
         * @throws NullPointerException if {@code firstTradeDate} is {@code null}.
         * @throws IllegalArgumentException if {@code offset} is negative.
         */
        public Builder setSettlementChange(final LocalDate firstTradeDate, final int offset) {
            this.settlementChangeOption = Optional.of(new SettlementChange(firstTradeDate, offset));
            this.settlementChangeGiven = true;
            return self();
        }

        /**
         * Removes the change of the settlement lag, set or kept from a market, so that every trade settles with the
         * default lag.
         *
         * @return An instance of the builder.
         */
        public Builder clearSettlementChange() {
            this.settlementChangeOption = Optional.empty();
            this.settlementChangeGiven = false;
            return self();
        }

        /**
         * Sets how the market rounds the amounts of a settlement (F-002 requirements R-37). If it is not set, a
         * builder made from a market keeps that market's rule; a new builder has none.
         *
         * @param settlementRounding the rule.
         * @return An instance of the builder.
         * @throws NullPointerException if {@code settlementRounding} is {@code null}.
         */
        public Builder setSettlementRounding(final SettlementRounding settlementRounding) {
            this.settlementRoundingOption = Optional.of(
                    Objects.requireNonNull(settlementRounding, "settlementRounding"));
            return self();
        }

        /**
         * Sets the market's convention (F-006 design section 4). If it is not set, a builder made from a market keeps
         * that market's convention, whatever bases are set after, since none of its parameters depends on the yield
         * basis; a new builder's is {@link MarketConvention#DEFAULT}.
         *
         * @param marketConvention the market convention
         * @return this builder
         * @throws NullPointerException if {@code marketConvention} is {@code null}
         */
        public Builder setMarketConvention(final MarketConvention marketConvention) {
            marketConventionOption = Optional.of(Objects.requireNonNull(marketConvention, "marketConvention"));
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

        private static String getAnonymousMarketName() {
            return "market-" + ANONYMOUS_MARKET_NUMBER.getAndIncrement();
        }
    }
}
