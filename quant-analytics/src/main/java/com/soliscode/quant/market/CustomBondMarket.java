package com.soliscode.quant.market;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import org.jspecify.annotations.Nullable;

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
 * Used to define a bond market object that is not already defined in the class {@link Markets}.
 *
 * @author EvanBergstrom
 * @since 1.0.0
 */
public class CustomBondMarket extends AbstractBondMarket {

    /**
     * Fields constructor for {@code CustomBondMarket} objects. Consider using the builder
     * {@link BondMarket.Builder} instead of calling this constructor.
     *
     * @param name the name of the market;
     * @param defaultCalendar the default holiday calendar used by the market.
     * @param defaultSettleDelay the number of days between trade and settlement.
     * @param defaultYieldBasis the conventional basis used to compute the yield.
     * @param defaultCouponRateBasis the basis used to compute interest payments.
     * @param defaultCallNoticeDays the number of days a holder must be notified before a call is exercised.
     * @param dateAdjustment the adjustment used when payments fall on holidays.
     * @param defaultRollConvention the convention used when payments fall on the end of the month.
     * @param defaultOptionConvention the convention used when considering embedded options during calculations.
     * @param defaultPriceConvention the convention used when quoting the price.
     * @throws IllegalArgumentException if {@code defaultSettleDelay} is negative.
     */
    public CustomBondMarket(final String name, final Calendar defaultCalendar,
            final int defaultSettleDelay, final InterestRateBasis defaultYieldBasis,
            final InterestRateBasis defaultCouponRateBasis, final int defaultCallNoticeDays,
            final DateAdjustment dateAdjustment, final RollConvention defaultRollConvention,
            final OptionConvention defaultOptionConvention, final PriceConvention defaultPriceConvention) {
        super(name, defaultCalendar, defaultSettleDelay, defaultYieldBasis, defaultCouponRateBasis,
                defaultCallNoticeDays, dateAdjustment, defaultRollConvention, defaultOptionConvention,
                defaultPriceConvention);
    }

    /**
     * Fields constructor for {@code CustomBondMarket} objects with a payment calendar of their own. Consider using the
     * builder {@link BondMarket.Builder} instead of calling this constructor.
     *
     * @param name the name of the market;
     * @param defaultCalendar the default holiday calendar used by the market.
     * @param defaultPaymentCalendar the holiday calendar whose business days payments are made on.
     * @param defaultSettleDelay the number of days between trade and settlement.
     * @param defaultYieldBasis the conventional basis used to compute the yield.
     * @param defaultCouponRateBasis the basis used to compute interest payments.
     * @param defaultCallNoticeDays the number of days a holder must be notified before a call is exercised.
     * @param dateAdjustment the adjustment used when payments fall on holidays.
     * @param defaultRollConvention the convention used when payments fall on the end of the month.
     * @param defaultOptionConvention the convention used when considering embedded options during calculations.
     * @param defaultPriceConvention the convention used when quoting the price.
     * @throws NullPointerException if {@code defaultPaymentCalendar} is {@code null}.
     * @throws IllegalArgumentException if {@code defaultSettleDelay} is negative.
     */
    public CustomBondMarket(final String name, final Calendar defaultCalendar, final Calendar defaultPaymentCalendar,
            final int defaultSettleDelay, final InterestRateBasis defaultYieldBasis,
            final InterestRateBasis defaultCouponRateBasis, final int defaultCallNoticeDays,
            final DateAdjustment dateAdjustment, final RollConvention defaultRollConvention,
            final OptionConvention defaultOptionConvention, final PriceConvention defaultPriceConvention) {
        super(name, defaultCalendar, defaultPaymentCalendar, defaultSettleDelay, defaultYieldBasis,
                defaultCouponRateBasis, defaultCallNoticeDays, dateAdjustment, defaultRollConvention,
                defaultOptionConvention, defaultPriceConvention);
    }

    /**
     * Fields constructor for {@code CustomBondMarket} objects with a payment calendar and a yield convention (F-006).
     * Consider using the builder {@link BondMarket.Builder} instead of calling this constructor.
     *
     * @param name the name of the market;
     * @param defaultCalendar the default holiday calendar used by the market.
     * @param defaultPaymentCalendar the holiday calendar whose business days payments are made on.
     * @param defaultSettleDelay the number of days between trade and settlement.
     * @param defaultYieldBasis the conventional basis used to compute the yield.
     * @param defaultCouponRateBasis the basis used to compute interest payments.
     * @param defaultCallNoticeDays the number of days a holder must be notified before a call is exercised.
     * @param dateAdjustment the adjustment used when payments fall on holidays.
     * @param defaultRollConvention the convention used when payments fall on the end of the month.
     * @param defaultOptionConvention the convention used when considering embedded options during calculations.
     * @param defaultPriceConvention the convention used when quoting the price.
     * @param yieldConvention the market's yield convention, or {@code null} to discount by the yield basis.
     * @throws NullPointerException if {@code defaultPaymentCalendar} is {@code null}.
     * @throws IllegalArgumentException if {@code defaultSettleDelay} is negative.
     */
    public CustomBondMarket(final String name, final Calendar defaultCalendar, final Calendar defaultPaymentCalendar,
            final int defaultSettleDelay, final InterestRateBasis defaultYieldBasis,
            final InterestRateBasis defaultCouponRateBasis, final int defaultCallNoticeDays,
            final DateAdjustment dateAdjustment, final RollConvention defaultRollConvention,
            final OptionConvention defaultOptionConvention, final PriceConvention defaultPriceConvention,
            @Nullable final YieldConvention yieldConvention) {
        super(name, defaultCalendar, defaultPaymentCalendar, defaultSettleDelay, defaultYieldBasis,
                defaultCouponRateBasis, defaultCallNoticeDays, dateAdjustment, defaultRollConvention,
                defaultOptionConvention, defaultPriceConvention, yieldConvention);
    }

    /**
     * Creates a builder for {@code CustomBondMarket} objects.
     * @return An instance of the builder.
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Creates a builder for {@code CustomBondMarket} objects and initializes it from the fields in another
     * builder.
     * @param builder The builder to use to initialize new one.
     * @return An instance of the builder.
     */
    public static Builder builder(final Builder builder) {
        return new Builder(builder);
    }

    /**
     * Creates a builder for {@code CustomBondMarket} objects and initializes it from the fields in an existing market.
     * @param market The market to use to initialize the builder.
     * @return An instance of the builder.
     */
    public static Builder builder(final BondMarket market) {
        return new Builder(market);
    }

    /**
     * Builder for {@code CustomBondMarket} objects. This builder should be used when a bond market
     * is required that is not already defined in the class {@link Markets}.
     */
    public static class Builder implements com.soliscode.common.core.builder.Builder<Builder, CustomBondMarket> {

        private static final int DEFAULT_SETTLE_DELAY = 1;
        private static final int DEFAULT_CALL_NOTICE_DAYS = 0;

        private static final AtomicInteger NEXT_ID = new AtomicInteger(0);

        private Optional<String> nameOption;
        private Optional<Calendar> defaultCalendarOption;
        private Optional<Calendar> defaultPaymentCalendarOption;
        private Optional<Integer> defaultSettleDelayOption;
        private Optional<InterestRateBasis> defaultYieldBasisOption;
        private Optional<InterestRateBasis> defaultCouponRateBasisOption;
        private Optional<Integer> defaultCallNoticeDaysOption;
        private Optional<DateAdjustment> dateAdjustmentOption;
        private Optional<RollConvention> defaultRollConventionOption;
        private Optional<OptionConvention> defaultOptionConventionOption;
        private Optional<PriceConvention> defaultPriceConventionOption;
        private Optional<YieldConvention> yieldConventionOption;
        private boolean yieldConventionSet;

        /**
         * Creates a builder for {@code CustomBondMarket} objects.
         */
        public Builder() {
            nameOption = Optional.empty();
            defaultCalendarOption = Optional.empty();
            defaultPaymentCalendarOption = Optional.empty();
            defaultSettleDelayOption = Optional.empty();
            defaultYieldBasisOption = Optional.empty();
            defaultCouponRateBasisOption = Optional.empty();
            defaultCallNoticeDaysOption = Optional.empty();
            dateAdjustmentOption = Optional.empty();
            defaultRollConventionOption = Optional.empty();
            defaultOptionConventionOption = Optional.empty();
            defaultPriceConventionOption = Optional.empty();
            yieldConventionOption = Optional.empty();
        }

        /**
         * Creates a builder for {@code CustomBondMarket} objects and initializes it from the fields in another
         * builder.
         * @param other The builder to use to initialize new one.
\         */
        public Builder(final Builder other) {
            nameOption = other.nameOption;
            defaultCalendarOption = other.defaultCalendarOption;
            defaultPaymentCalendarOption = other.defaultPaymentCalendarOption;
            defaultSettleDelayOption = other.defaultSettleDelayOption;
            defaultYieldBasisOption = other.defaultYieldBasisOption;
            defaultCouponRateBasisOption = other.defaultCouponRateBasisOption;
            defaultCallNoticeDaysOption = other.defaultCallNoticeDaysOption;
            dateAdjustmentOption = other.dateAdjustmentOption;
            defaultRollConventionOption = other.defaultRollConventionOption;
            defaultOptionConventionOption = other.defaultOptionConventionOption;
            defaultPriceConventionOption = other.defaultPriceConventionOption;
            yieldConventionOption = other.yieldConventionOption;
            yieldConventionSet = other.yieldConventionSet;
        }

        /**
         * Creates a builder for {@code CustomBondMarket} objects and initializes it from the fields in an existing
         * market.
         * @param market The market to use to initialize the builder.
         */
        public Builder(final BondMarket market) {
            nameOption = Optional.of(market.getName());
            defaultCalendarOption = Optional.of(market.getDefaultCalendar());
            defaultPaymentCalendarOption = BondMarket.Builder.ownPaymentCalendar(market);
            defaultSettleDelayOption = Optional.of(market.getDefaultSettleDelay());
            defaultYieldBasisOption = Optional.of(market.getDefaultYieldBasis());
            defaultCouponRateBasisOption = Optional.of(market.getDefaultCouponRateBasis());
            defaultCallNoticeDaysOption = Optional.of(market.getDefaultCallNoticeDays());
            dateAdjustmentOption = Optional.of(market.getDefaultDateAdjustment());
            defaultRollConventionOption = Optional.of(market.getDefaultRollConvention());
            defaultOptionConventionOption = Optional.of(market.getDefaultOptionConvention());
            defaultPriceConventionOption = Optional.of(market.getDefaultPriceConvention());
            yieldConventionOption = market.getYieldConvention();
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
         * Creates an instance of {@link CustomBondMarket} based upon the values that have been set into the
         * builder.
         * @return An instance of {@code CustomBondMarket}.
         * @throws IllegalArgumentException if the default settle delay is negative.
         */
        @Override
        public CustomBondMarket build() {
            String name = nameOption.orElseGet(() -> "custom-bond-market-" + NEXT_ID.incrementAndGet());
            Calendar defaultCalendar = defaultCalendarOption.orElse(Calendars.DEFAULT);
            int defaultSettleDelay = defaultSettleDelayOption.orElse(DEFAULT_SETTLE_DELAY);
            InterestRateBasis defaultYieldBasis = defaultYieldBasisOption.orElse(InterestRateBases.DEFAULT);
            InterestRateBasis defaultCouponRateBasis = defaultCouponRateBasisOption.orElse(InterestRateBases.DEFAULT);
            int defaultCallNoticeDays = defaultCallNoticeDaysOption.orElse(DEFAULT_CALL_NOTICE_DAYS);
            DateAdjustment dateAdjustment = dateAdjustmentOption.orElse(DateAdjustments.DEFAULT);
            RollConvention defaultRollConvention = defaultRollConventionOption.orElse(RollConventions.DEFAULT);
            OptionConvention defaultOptionConvention = defaultOptionConventionOption
                    .orElse(OptionConventions.DEFAULT);
            PriceConvention defaultPriceConvention = defaultPriceConventionOption.orElse(PriceConvention.CLEAN_PRICE);

            Calendar defaultPaymentCalendar = defaultPaymentCalendarOption.orElse(defaultCalendar);

            return new CustomBondMarket(name, defaultCalendar, defaultPaymentCalendar, defaultSettleDelay,
                    defaultYieldBasis, defaultCouponRateBasis, defaultCallNoticeDays, dateAdjustment,
                    defaultRollConvention, defaultOptionConvention, defaultPriceConvention,
                    yieldConventionOption.orElse(null));
        }

        /**
         * Sets the calendar whose business days the market's payments are made on into the builder. If it is not
         * set, payments are made on the business days of the market's default calendar.
         * @param defaultPaymentCalendar the payment calendar.
         * @return an instance of the builder.
         * @throws NullPointerException if {@code defaultPaymentCalendar} is {@code null}.
         */
        public Builder setDefaultPaymentCalendar(final Calendar defaultPaymentCalendar) {
            this.defaultPaymentCalendarOption = Optional.of(
                Objects.requireNonNull(defaultPaymentCalendar, "defaultPaymentCalendar"));
            return self();
        }

        /**
         * Sets the market name into the builder.
         * @param name the name of the calendar.
         * @return an instance of the builder.
         */
        public Builder setName(final String name) {
            this.nameOption = Optional.of(name);
            return self();
        }

        /**
         * Sets the default calendar into the builder.
         * @param defaultCalendar the default calendar
         * @return An instance of the builder.
         */
        public Builder setDefaultCalendar(final Calendar defaultCalendar) {
            this.defaultCalendarOption = Optional.of(defaultCalendar);
            return self();
        }

        /**
         * Sets the default settlement delay.
         * @param defaultSettleDelay the default settlement delay.
         * @return An instance of the builder.
         */
        public Builder setDefaultSettleDelay(final Integer defaultSettleDelay) {
            this.defaultSettleDelayOption = Optional.of(defaultSettleDelay);
            return self();
        }

        /**
         * Sets the default yield basis.
         * @param defaultYieldBasis the default yield basis.
         * @return An instance of the builder.
         */
        public Builder setDefaultYieldBasis(final InterestRateBasis defaultYieldBasis) {
            if (!yieldConventionSet
                    && defaultYieldBasisOption.map(basis -> !basis.equals(defaultYieldBasis)).orElse(false)) {
                yieldConventionOption = Optional.empty();
            }
            this.defaultYieldBasisOption = Optional.of(defaultYieldBasis);
            return self();
        }

        /**
         * Sets the default coupon rate basis into the builder.
         *
         * @param defaultCouponRateBasis the default coupon rate basis to set.
         * @return An instance of the builder.
         */
        public Builder setDefaultCouponRateBasis(final InterestRateBasis defaultCouponRateBasis) {
            this.defaultCouponRateBasisOption = Optional.of(defaultCouponRateBasis);
            return self();
        }

        /**
         * Sets the default call notice days into the builder. If this is not set, the default call notice
         * days will be equal to {@value #DEFAULT_CALL_NOTICE_DAYS}.
         * @param defaultCallNoticeDays the default call notice days.
         * @return An instance of the builder.
         */
        public Builder setDefaultCallNoticeDays(final int defaultCallNoticeDays) {
            this.defaultCallNoticeDaysOption = Optional.of(defaultCallNoticeDays);
            return self();
        }

        /**
         * Sets the date adjustment into the builder. If this is not set, the default date adjustment will
         * be {@link DateAdjustments#FOLLOWING}.
         *
         * @param dateAdjustment the date adjustment to set.
         * @return An instance of the builder.
         * @throws NullPointerException if the dateAdjustment argument is {@code null}.
         */
        public Builder setDateAdjustment(final DateAdjustment dateAdjustment) {
            this.dateAdjustmentOption = Optional.of(dateAdjustment);
            return self();
        }

        /**
         * Sets the default roll convention into the builder.
         *
         * @param defaultRollConvention the default roll convention to set.
         * @return An instance of the builder.
         */
        public Builder setDefaultRollConvention(final RollConvention defaultRollConvention) {
            this.defaultRollConventionOption = Optional.of(defaultRollConvention);
            return self();
        }

        /**
         * Sets the default option convention into the builder.
         *
         * @param defaultOptionConvention the default option convention to set.
         * @return An instance of the builder.
         */
        public Builder setDefaultOptionConvention(final OptionConvention defaultOptionConvention) {
            this.defaultOptionConventionOption = Optional.of(defaultOptionConvention);
            return self();
        }

        /**
         * Sets the market's yield convention (F-006). A builder made from a market keeps the market's convention
         * until a different yield basis is set, which clears it; a convention set here is never cleared.
         *
         * @param yieldConvention the yield convention
         * @return An instance of the builder.
         * @throws NullPointerException if {@code yieldConvention} is {@code null}
         */
        public Builder setYieldConvention(final YieldConvention yieldConvention) {
            this.yieldConventionOption = Optional.of(Objects.requireNonNull(yieldConvention, "yieldConvention"));
            this.yieldConventionSet = true;
            return self();
        }

        /**
         * Sets the default price convention into the builder.
         *
         * @param defaultPriceConvention the default price convention to set.
         * @return An instance of the builder.
         */
        public Builder setDefaultPriceConvention(final PriceConvention defaultPriceConvention) {
            this.defaultPriceConventionOption = Optional.of(defaultPriceConvention);
            return self();
        }
    }
}
