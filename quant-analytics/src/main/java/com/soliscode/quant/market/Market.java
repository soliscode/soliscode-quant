package com.soliscode.quant.market;

import java.time.LocalDate;

import com.soliscode.quant.model.FactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.time.calendar.Calendar;

/**
 * Contains the conventions and default values for a financial market. The predefined {@code Market} instances can be
 * found in the utility class {@link Markets}. Additional markets can be defined by subclassing the {@code Market}
 * interface.
 * <p>
 * Instances of the {@code Market} interface can be used to set all the default values for a market into a instrument
 * builder. The individual settings can then be overridden as needed.
 * ```java
 *      Bond bond = new FixedCouponBond.Builder()
 *          .setMarket(Markets.US_TREASURY_BOND_MARKET)
 *          // ...
 *          .build();
 * ```
 * Using the market to initialize the builder reduces the amount of code required and allows the developer to initialize
 * the instrument for a market without having to remember all the market conventions.
 *
 * @author evanbergstrom
 * @since 1.0.0
 * @see Markets
 */
public interface Market {

    /**
     * Gets the name of the market.
     *
     * @return the name of the market.
    */
    String getName();

    /**
     * Gets the default holiday calendar used to determine business days for the market.
     *
     * @return the default holiday calendar.
     */
    Calendar getDefaultCalendar();

    /**
     * Gets the default settlement date offset. The settlement date offset is the time between the trade date and
     * the settlement date.
     *
     * @return the default settlement date offset.
     */
    int getDefaultSettleDelay();

    /**
     * Gets the symbol used to retrieve the discount curve used for calculating the present value future cashflows from
     * a market {@link Scenario}.
     *
     * @return The symbol for the discount curve.
     */
    Symbol<ZeroRateCurve> getDiscountCurveSymbol();

    /**
     * Gets the symbol used to retrieve the lattice used for calculating the present value future cashflows from
     * a market {@link Scenario} when using a common lattice for multiple instruments.
     *
     * @return The symbol for the lattice
     */
    default Symbol<RateLattice> getDiscountLatticeSymbol() {
        return Symbol.of(getDiscountCurveSymbol().getKey(), RateLattice.class);
    }

    /**
     * Gets the symbol used to retrieve the volatility for calculating the present value future cashflows from
     * a market {@link Scenario}.
     *
     * @return The symbol for the volatility.
     */
    Symbol<FactorPath<Double>> getVolatilitySymbol();

    /**
     * Gets the default settlement date for a trade date for the market.
     * @param tradeDate the date the instrument is traded.
     * @return the date the instrument settles.
     */
    default LocalDate getSettleDate(final LocalDate tradeDate) {
        return tradeDate.plusDays(getDefaultSettleDelay());
    }

    /**
     * Gets the default settlement date for a trade date for the market.
     * @param tradeDate the date the instrument is traded.
     * @param settleDelay the number of days after the trade that settlement occurs.
     * @return the date the instrument settles.
     */
    default LocalDate getSettleDate(final LocalDate tradeDate, final int settleDelay) {
        return tradeDate.plusDays(settleDelay);
    }
}
