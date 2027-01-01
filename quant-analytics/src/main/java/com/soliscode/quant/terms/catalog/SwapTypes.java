/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms.catalog;

import java.time.Period;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.quant.market.SwapMarket;
import com.soliscode.quant.market.catalog.SwapMarkets;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Symbol;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.terms.FixedCouponTerms;
import com.soliscode.quant.terms.FixingTime;
import com.soliscode.quant.terms.FloatingCouponTerms;
import com.soliscode.quant.terms.IndexedRate;
import com.soliscode.quant.terms.OvernightObservation;
import com.soliscode.quant.terms.RateObservation;
import com.soliscode.quant.terms.ScheduleTerms;
import com.soliscode.quant.terms.TermRateObservation;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCount;
import com.soliscode.quant.time.daycount.DayCounts;

/// The types of interest-rate swap that the library knows (F-002 requirements R-40, design section 11). Each has its
/// sources, and the settings that a caller must make where none was found.
///
/// Every leg takes interest to the end of its period once that is moved to a business day, and rolls on the maturity's
/// day of the month, with a short first period where the term is not a whole number of them. An overnight swap of under
/// a year so pays once, at its end.
///
/// A scenario holds the discount curve under the market's symbol, and the index's path under that of the floating
/// coupon: `USD.SOFR`, `GBP.SONIA`, `EUR.ESTR`, `JPY.TONA`, `CHF.SARON`, `EUR.EURIBOR_3M` or `EUR.EURIBOR_6M`.
public final class SwapTypes {

    /// US dollar swaps on SOFR: annual payments on Actual/360, two business days after the period. The calendar and the
    /// date adjustment have no source, since they were read only for the Fed Funds swaps before them: set them with
    /// `setHolidayCalendar` and `setDateAdjustment`.
    ///
    /// Sources: the Financial Conduct Authority's PS25/2, table 1; the Alternative Reference Rates Committee's
    /// comparison chart of SOFR conventions, for the payment; the International Swaps and Derivatives Association's
    /// *Documenting RFR derivatives using different approaches*, for the compounding; and the ICE Swap Rate, for the
    /// fixed leg. That interest runs to the adjusted end of a period, and that periods end on the maturity's day of the
    /// month, is assumed from the other currencies' templates ([SwapType#getAssumed()]).
    public static final SwapType USD_SOFR_OIS = overnight("USD.SOFR.OIS", "US dollar SOFR overnight index swap",
            SwapMarkets.USD, "USD.SOFR", DayCounts.ACTUAL_360, 2, Calendars.SIFMA_US)
            .addSource(SwapSources.SOFR_TERMS)
            .addSource(SwapSources.SOFR_PAYMENT)
            .addSource(SwapSources.COMPOUNDING)
            .addSource(SwapSources.FIXED_LEGS)
            .addUnsourced(TermsSetting.PAYMENT_CALENDAR, TermsSetting.DATE_ADJUSTMENT)
            .addAssumed(SwapSources.LIKE_THE_OTHERS, TermsSetting.ACCRUAL_DATES, TermsSetting.ROLL_CONVENTION)
            .build();

    /// Sterling swaps on SONIA: annual payments on Actual/365 Fixed, at the end of the period, and a start on the trade
    /// date.
    ///
    /// Sources: TP ICAP's IRP MTF contract template for sterling overnight index swaps, and the ICE Swap Rate, for the
    /// fixed leg.
    public static final SwapType GBP_SONIA_OIS = overnight("GBP.SONIA.OIS", "Sterling SONIA overnight index swap",
            SwapMarkets.GBP, "GBP.SONIA", DayCounts.ACTUAL_365_FIXED, 0, Calendars.LONDON)
            .addSource(SwapSources.template("GBP"))
            .addSource(SwapSources.FIXED_LEGS)
            .build();

    /// Euro swaps on €STR: annual payments on Actual/360, one business day after the period. The calendar, the spot lag
    /// and the date adjustment have no source, since they were read only for the EONIA swaps before them: set them with
    /// `setMarket` and `setDateAdjustment`.
    ///
    /// Sources: LCH's *Product Eligibility EUR*, October 2019, for the day count and the payment; the International
    /// Swaps and Derivatives Association's *Documenting RFR derivatives using different approaches*, for the
    /// compounding; and the ICE Swap Rate, for the fixed leg. That interest runs to the adjusted end of a period, and
    /// that periods end on the maturity's day of the month, is assumed from the other currencies' templates
    /// ([SwapType#getAssumed()]).
    public static final SwapType EUR_ESTR_OIS = overnight("EUR.ESTR.OIS", "Euro €STR overnight index swap",
            SwapMarkets.EUR, "EUR.ESTR", DayCounts.ACTUAL_360, 1, Calendars.TARGET)
            .addSource(SwapSources.ESTR_TERMS)
            .addSource(SwapSources.COMPOUNDING)
            .addSource(SwapSources.FIXED_LEGS)
            .addUnsourced(TermsSetting.PAYMENT_CALENDAR, TermsSetting.DATE_ADJUSTMENT, TermsSetting.SETTLEMENT_LAG)
            .addAssumed(SwapSources.LIKE_THE_OTHERS, TermsSetting.ACCRUAL_DATES, TermsSetting.ROLL_CONVENTION)
            .build();

    /// Yen swaps on TONA: annual payments on Actual/365 Fixed, two business days after the period.
    ///
    /// Sources: TP ICAP's IRP MTF contract template for yen overnight index swaps, and the Japan Securities Clearing
    /// Corporation's requirements for eligible transactions.
    public static final SwapType JPY_TONA_OIS = overnight("JPY.TONA.OIS", "Yen TONA overnight index swap",
            SwapMarkets.JPY, "JPY.TONA", DayCounts.ACTUAL_365_FIXED, 2, Calendars.TOKYO)
            .addSource(SwapSources.template("JPY"))
            .addSource(SwapSources.TONA_CLEARING)
            .build();

    /// Swiss franc swaps on SARON: annual payments on Actual/360, two business days after the period.
    ///
    /// Source: TP ICAP's IRP MTF contract template for Swiss franc overnight index swaps.
    public static final SwapType CHF_SARON_OIS = overnight("CHF.SARON.OIS", "Swiss franc SARON overnight index swap",
            SwapMarkets.CHF, "CHF.SARON", DayCounts.ACTUAL_360, 2, Calendars.ZURICH)
            .addSource(SwapSources.template("CHF"))
            .build();

    /// Euro swaps on three-month EURIBOR, the market's for a term of a year: annual fixed payments on 30/360 against
    /// quarterly ones on Actual/360.
    ///
    /// EURIBOR is fixed two TARGET days before the period it is for. Its path in the scenario should be one made by
    /// [com.soliscode.quant.model.ForwardRatePath#startingAfter] with those two days, or its forwards start too early.
    /// A short first period has the three-month rate.
    ///
    /// Sources: Regulation (EU) 2017/2417, annex, table 1; TP ICAP's IRP MTF contract template for euro interest-rate
    /// swaps, for the dates of the payments and the fixing; and the ICE Swap Rate, for the fixed leg. That interest
    /// runs to the adjusted end of a period, and that periods end on the maturity's day of the month, is assumed from
    /// the other currencies' templates ([SwapType#getAssumed()]).
    public static final SwapType EUR_EURIBOR_3M = euribor("EUR.EURIBOR_3M", "Euro three-month EURIBOR swap", 3);

    /// Euro swaps on six-month EURIBOR, the market's for a term of more than a year: annual fixed payments on 30/360
    /// against semiannual ones on Actual/360. The path, a short first period, the sources and what is
    /// assumed are as for [#EUR_EURIBOR_3M].
    public static final SwapType EUR_EURIBOR_6M = euribor("EUR.EURIBOR_6M", "Euro six-month EURIBOR swap", 6);

    /// Every type here.
    public static final List<SwapType> VALUES = List.of(USD_SOFR_OIS, GBP_SONIA_OIS, EUR_ESTR_OIS, JPY_TONA_OIS,
            CHF_SARON_OIS, EUR_EURIBOR_3M, EUR_EURIBOR_6M);

    private SwapTypes() {
    }

    /// Returns the type with an identifier.
    ///
    /// @param id the identifier, such as `GBP.SONIA.OIS`.
    /// @return the type, or empty if the library has none of that identifier.
    /// @throws NullPointerException if `id` is `null`.
    public static Optional<SwapType> find(final String id) {
        Objects.requireNonNull(id, "id");
        return VALUES.stream().filter(type -> type.getId().equals(id)).findFirst();
    }

    private static SwapType.Builder overnight(final String id, final String name, final SwapMarket market,
            final String index, final DayCount dayCount, final int paymentLag, final Calendar fixingCalendar) {
        final ScheduleTerms schedule = schedule(market, Period.ofYears(1), paymentLag);
        return SwapType.builder(id, market).setName(name)
                .setFixedCoupon(fixed(dayCount))
                .setFixedSchedule(schedule)
                .setFloatingCoupon(floating(index, dayCount, OvernightObservation.compounded(fixingCalendar)))
                .setFloatingSchedule(schedule);
    }

    private static SwapType euribor(final String id, final String name, final int months) {
        return SwapType.builder(id, SwapMarkets.EUR).setName(name)
                .setFixedCoupon(fixed(DayCounts.THIRTY_360_ISDA))
                .setFixedSchedule(schedule(SwapMarkets.EUR, Period.ofYears(1), 0))
                .setFloatingCoupon(floating(id, DayCounts.ACTUAL_360,
                        new TermRateObservation(2, Calendars.TARGET, FixingTime.IN_ADVANCE)))
                .setFloatingSchedule(schedule(SwapMarkets.EUR, Period.ofMonths(months), 0))
                .addSource(SwapSources.EURIBOR_TERMS)
                .addSource(SwapSources.EURIBOR_TEMPLATE)
                .addSource(SwapSources.FIXED_LEGS)
                .addAssumed(SwapSources.LIKE_THE_OTHERS, TermsSetting.ACCRUAL_DATES, TermsSetting.ROLL_CONVENTION)
                .build();
    }

    private static FixedCouponTerms fixed(final DayCount dayCount) {
        return FixedCouponTerms.builder().setRate(0.0).setBasis(simple(dayCount)).build();
    }

    private static FloatingCouponTerms floating(final String index, final DayCount dayCount,
            final RateObservation observation) {
        return new FloatingCouponTerms(IndexedRate.of(Symbol.of(index, RatePath.class), 0.0), simple(dayCount),
                observation);
    }

    private static InterestRateBasis simple(final DayCount dayCount) {
        return new InterestRateBasis(dayCount, CompoundingMethod.SIMPLE, Frequency.ANNUAL);
    }

    private static ScheduleTerms schedule(final SwapMarket market, final Period period, final int paymentLag) {
        return ScheduleTerms.builder().setPeriod(period).setRoll(RollConventions.NONE)
                .setCalendar(market.getDefaultCalendar()).setCouponAdjustment(DateAdjustments.MODIFIED_FOLLOWING)
                .setInterestFollowsAdjustment(true).setPaymentLag(paymentLag).build();
    }
}
