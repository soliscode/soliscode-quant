package com.soliscode.quant.instrument;

import java.time.LocalDate;

import com.soliscode.quant.calc.YieldAnalysis;
import com.soliscode.quant.calc.ZSpreadAnalysis;
import com.soliscode.quant.market.OptionConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.quote.PriceQuote;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.market.quote.QuoteTypeNotSupported;
import com.soliscode.quant.market.quote.SpreadQuote;
import com.soliscode.quant.market.quote.YieldQuote;
import com.soliscode.quant.market.quote.ZSpreadQuote;
import com.soliscode.quant.model.MissingFactorException;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;

/**
 * This is the interface for bonds that pay a fixed rate of interest. This does not mean that the accrual rate cannot
 * change over the life of the bond, but that the accrual for any period is fixed and know at the time of issuance of
 * the bond. This contrasts with a floating rate bond where the rate of accrual can vary based upon market conditions
 * and is not known at the time of issuance.
 *
 * Because the rate is known, these calculations do not need any parameters to facilitate calculation of the accrual
 * rate over time, such as an index path or rate path.
 *
 */
public interface FixedRateBond extends Bond {

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Present Value
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculates the present value of the bond from a market quote.
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for fixed rate bonds that do not need any market factors for
     * calculation. If it is called on a bond that does need market factors (*e.g.* convertible bonds), it will
     * throw a {@link MissingFactorException}.
     *
     * @param quote The quote for the instrument in the market.
     * @return The present value of the instrument.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     * @throws QuoteTypeNotSupported if the quote is not a supported type (i.e. {@link PriceQuote},
     *                               {@link YieldQuote}, {@link SpreadQuote}).
     * @see Bond#presentValueFromQuote(Quote, Scenario)
     */
    default double presentValueFromQuote(final Quote quote) {
        return presentValueFromQuote(quote, Scenario.empty());
    }

    /**
     * Computes the present value from the price. The present value will be the price minus any accrued interest. For
     * discount bonds, the present value will be equal to the price, since they have no coupon payments that would
     * result in  accrued interest.
     *
     * This method is provided for convenience for fixed rate bonds that do not need any market factors for
     * calculation. If it is called on a bond that does need market factors (*e.g.* convertible bonds), it will
     * throw a {@link MissingFactorException}.
     *
     * @param price       The price of the bond for the settlement date.
     * @param tradeDate    The date the bond would trade.
     * @return The present value of the bond.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default double presentValueFromPrice(final LocalDate tradeDate, final double price) {
        final PriceQuote quote = Quote.ofPrice(price, tradeDate, getMarket());
        return presentValueFromPrice(quote, Scenario.empty());
    }

    /**
     * Calculate the present value from the yield for a settlement date. The yield is the rate of return used to
     * calculate the present value of all the cashflows.
     *
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     * This method is provided for convenience for fixed rate bonds that do not need any market factors for
     * calculation. If it is called on a bond that does need market factors (*e.g.* convertible bonds), it will
     * throw a {@link MissingFactorException}.
     *
     * @param tradeDate    The date the bond would trade.
     * @param yield        The yield of the bond for the settlement date.
     * @return The price of the bond.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default double presentValueFromYield(final LocalDate tradeDate, final double yield) {
        final YieldQuote quote = Quote.ofYield(yield, tradeDate, getMarket());
        return presentValueFromYield(quote, Scenario.empty());
    }

    /**
     * Calculate the present value from the spread to the zero-rate curve (z-spread) for the bond. Each cashflow will
     * be discounted to the settlement date using the z-spread applied to the zero rate curve. Any embedded options
     * will be considered based upon the option convention convention for the bond.
     *
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     * This method is provided for convenience for fixed rate bonds that do not need any market factors for
     * calculation. If it is called on a bond that does need market factors (*e.g.* convertible bonds), it will
     * throw a {@link MissingFactorException}.
     *
     * @param tradeDate    The date the bond would trade.
     * @param zSpread     The spread to the zero rate curve to use.
     * @param zeroCurve   The zero-rate curve used to discount the cashflows.
     * @return the present value.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default double presentValueFromZSpread(final LocalDate tradeDate, final double zSpread,
            final ZeroRateCurve zeroCurve) {
        final ZSpreadQuote quote = Quote.ofZSpread(zSpread, getMarket().getDiscountCurveSymbol(), tradeDate);
        final Scenario scenario = Scenario.of(getMarket().getDiscountCurveSymbol(), zeroCurve);
        return presentValueFromZSpread(quote, scenario);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Price
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculates the price of the bond from a market quote and a market scenario. This method is provided for fixed
     * rate bonds that do not need any market factors for calculation.
     *
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     * This method is provided for convenience for fixed rate bonds that do not need any market factors for
     * calculation. If it is called on a bond that does need market factors (*e.g.* convertible bonds), it will
     * throw a {@link MissingFactorException}.
     *
     * @param quote       The quote for the instrument in the market.
     * @return The present value of the instrument.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     * @throws QuoteTypeNotSupported if the quote is not a supported type (i.e. {@link PriceQuote},
     *                               {@link YieldQuote}, {@link SpreadQuote}).
     */
    default double priceFromQuote(final Quote quote) {
        return priceFromQuote(quote, Scenario.empty());
    }

    /**
     * Calculate the price from the yield for a trade date. The yield is the rate of return used to calculate the
     * present value of all the cashflows. The price will be calculated from the present value based upon the accrued
     * interest (for coupon paying bonds) and the {@link PriceConvention} that will
     * determine if the accrued interest is included in the price (i.e. dirty price) or not (i.e. clean price).
     *
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     *
     * This method is provided for convenience for fixed rate bonds that do not need any market factors for
     * calculation. If it is called on a bond that does need market factors (*e.g.* convertible bonds), it will
     * throw a {@link MissingFactorException}.
     *
     * @param tradeDate The date that the bond is traded.
     * @param yield     The yield of the bond at the time of the trade.
     * @return The price of the bond at the time of the trade.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default double priceFromYield(final double yield, final LocalDate tradeDate) {
        final YieldQuote quote = Quote.ofYield(yield, tradeDate, getMarket());
        return priceFromYield(quote, Scenario.empty());
    }

    /**
     * Analyze the price and the yield for a trade date. The yield is the rate of return used to calculate the present
     * value of all the cashflows. The price will be calculated from the present value based upon the accrued
     * interest (for coupon paying bonds) and the {@link PriceConvention} that will
     * determine if the accrued interest is included in the price (i.e. dirty price) or not (i.e. clean price). The
     * analysis object that is returned will contain other related measures for the bond at that price. See
     * {@link YieldAnalysis}.
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for fixed rate bonds that do not need any market factors for
     * calculation. If it is called on a bond that does need market factors (e.g. convertible bonds), it will
     * throw a {@link MissingFactorException}.
     *
     * @param tradeDate The date that the bond is traded.
     * @param yield     The yield of the bond at the time of the trade.
     * @return An analysis object that contains related measures in addition to the price and yield.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default YieldAnalysis priceFromYieldAnalysis(final LocalDate tradeDate, final double yield) {
        final YieldQuote quote = Quote.ofYield(yield, tradeDate, getMarket());
        return priceAnalysisFromYield(quote, Scenario.empty());
    }

    /**
     * Calculate the price from the z-spread for the bond. Each cashflow will be discounted to the settlement
     * date using the z-spread applied to the rate curve.
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for fixed rate bonds that do not need any market factors for
     * calculation. If it is called on a bond that does need market factors (e.g. convertible bonds), it will
     * throw a {@link MissingFactorException}.
     *
     * @param zSpread     The z-spread used to calculate the discount rate.
     * @param tradeDate   The settlement date to discount the cashflows to.
     * @param zeroCurve   The zero-rate curve used to discount the cashflows.
     * @return the price for the bond based upon the z-spread.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default double priceFromZSpread(final LocalDate tradeDate, final double zSpread,
            final ZeroRateCurve zeroCurve) {
        final ZSpreadQuote quote = ZSpreadQuote.builder(this).setSpread(zSpread).setTradeDate(tradeDate).build();
        final Scenario scenario = Scenario.of(getMarket().getDiscountCurveSymbol(), zeroCurve);
        return priceFromZSpread(quote, scenario);
    }

    /**
     * Analyze the price and the z-spread for the bond. Each cashflow will be discounted to the settlement
     * date using the z-spread applied to the rate curve.
     * <p>
     * The analysis object that is returned will contain other related measures for the bond at that z-spread. For a
     * complete description of the measures see {@link ZSpreadAnalysis}.
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for fixed rate bonds that do not need any market factors for
     * calculation. If it is called on a bond that does need market factors (e.g. convertible bonds), it will
     * throw a {@link MissingFactorException}.
     *
     * @param zSpread     The z-spread used to calculate the discount rate.
     * @param tradeDate   The settlement date to discount the cashflows to.
     * @param zeroCurve   The zero-rate curve used to discount the cashflows.
     * @return the price for the bond based upon the z-spread.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default ZSpreadAnalysis priceFromZSpreadAnalysis(final LocalDate tradeDate, final double zSpread,
            final ZeroRateCurve zeroCurve) {
        final ZSpreadQuote quote = ZSpreadQuote.builder(this).setSpread(zSpread).setTradeDate(tradeDate).build();
        final Scenario scenario = Scenario.of(getMarket().getDiscountCurveSymbol(), zeroCurve);
        return priceAnalysisFromZSpread(quote, scenario);
    }


    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Yield
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculates the price of the bond from a market quote and a market scenario. This method is provided for fixed
     * rate bonds that do not need any market factors for calculation.
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for fixed rate bonds that do not need any market factors for
     * calculation. If it is called on a bond that does need market factors (e.g. convertible bonds), it will
     * throw a {@link MissingFactorException}.
     *
     * @param quote      The quote for the instrument in the market.
     * @return the yield.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     * @throws QuoteTypeNotSupported if the quote is not a supported type (i.e. {@link PriceQuote},
     *                               {@link YieldQuote}, {@link SpreadQuote}).
     */
    default double yieldFromQuote(final Quote quote) {
        return yieldFromQuote(quote, Scenario.empty());
    }

    /**
     * Calculate the yield from the price for a trade date. The yield is the rate of return used to calculate the
     * present value of all the cashflows. The yield will be calculated from the present value based upon the price
     * and accrued interest (for coupon paying bonds) and the {@link PriceConvention} that
     * will determine if the accrued interest is included in the price (i.e. dirty price) or not (i.e. clean price).
     * This method is provided for fixed rate bonds that do not need any market factors for calculation.
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for fixed rate bonds that do not need any market factors for
     * calculation. If it is called on a bond that does need market factors (e.g. convertible bonds), it will
     * throw a {@link MissingFactorException}.
     *
     * @param tradeDate The date that the bond is traded.
     * @param price     The price of the bond at the time of the trade.
     * @return The yield of the bond at the time of the trade.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default double yieldFromPrice(final LocalDate tradeDate, final double price) {
        final PriceQuote quote = PriceQuote.builder(this).setTradeDate(tradeDate).setPrice(price).build();
        return yieldFromPrice(quote, Scenario.empty());
    }

    /**
     * Calculate the yield from the price for a trade date. The yield is the rate of return used to calculate the
     * present value of all the cashflows. The yield will be calculated from the present value based upon the price
     * and accrued interest (for coupon paying bonds) and the {@link PriceConvention} that
     * will determine if the accrued interest is included in the price (i.e. dirty price) or not (i.e. clean price).
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for fixed rate bonds that do not need any market factors for
     * calculation. If it is called on a bond that does need market factors (e.g. convertible bonds), it will
     * throw a {@link MissingFactorException}.
     *
     * @param tradeDate The date that the bond is traded.
     * @param price     The price of the bond at the time of the trade.
     * @return The yield of the bond at the time of the trade.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default YieldAnalysis yieldFromPriceAnalysis(final LocalDate tradeDate, final double price) {
        final PriceQuote quote = PriceQuote.builder(this).setTradeDate(tradeDate).setPrice(price).build();
        return yieldAnalysisFromPrice(quote, Scenario.empty());
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Z-Spread
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculate the z-spread from the price for the bond. Each cashflow will be discounted to the settlement
     * date using the spread applied to the rate curve.
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for fixed rate bonds that do not need any market factors for
     * calculation. If it is called on a bond that does need market factors (e.g. convertible bonds), it will
     * throw a {@link MissingFactorException}.
     * <p>
     * For most sets of cashflows, there is no closed-form solution to calculate the z-spread, so a numerical solver
     * will be used. This will make this calculation typically take 4-6 times longer than the calculation of price from
     * the z-spread.
     *
     * @param tradeDate   The date that the bond would trade on.
     * @param price       The price to use to calculate the yield.
     * @param zeroCurve   The zero-rate curve used to discount the cashflows.
     * @return the price for the cashflows based upon the z-spread.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default double zSpreadFromPrice(final LocalDate tradeDate, final double price, final ZeroRateCurve zeroCurve) {
        final PriceQuote quote = PriceQuote.builder(this).setTradeDate(tradeDate).setPrice(price).build();
        final Scenario scenario = Scenario.of(getMarket().getDiscountCurveSymbol(), zeroCurve);
        return zSpreadFromPrice(quote, scenario);
    }

    /**
     * Analyze the z-spread from the price for the bond and calculate the present value and other associated
     * values. For a list of the associated values, see {@link ZSpreadAnalysis}. Each
     * cashflow will be discounted to the settlement date using the z-spread applied to the rate curve. Any embedded
     * options will be considered based upon the provided option convention.
     * <p>
     * Any embedded options that exist will be considered when calculating the present value based upon the
     * {@link OptionConvention} for the bond. To use a different option convention, create a copy of the bond with an
     * overridden option convention using {@link #withOptionConvention(OptionConvention)}.
     * <p>
     * This method is provided for convenience for fixed rate bonds that do not need any market factors for
     * calculation. If it is called on a bond that does need market factors (e.g. convertible bonds), it will
     * throw a {@link MissingFactorException}.
     * <p>
     * For most sets of cashflows, there is no closed-form solution to calculate the yield, so a numerical solver will
     * be used. This will make this calculation typically take 4-6 times longer than the calculation of price from the
     * yield.
     *
     * @param tradeDate   The date that the bond would trade on.
     * @param price       The price to use to calculate the yield.
     * @param zeroCurve   The zero-rate curve used to discount the cashflows.
     * @return An analysis object containing the z-spread and associated values.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default ZSpreadAnalysis zSpreadFromPriceAnalysis(final LocalDate tradeDate, final double price,
            final ZeroRateCurve zeroCurve) {
        final PriceQuote quote = PriceQuote.builder(this).setTradeDate(tradeDate).setPrice(price).build();
        final Scenario scenario = Scenario.of(getMarket().getDiscountCurveSymbol(), zeroCurve);
        return zSpreadAnalysisFromPrice(quote, scenario);
    }

    // ----------------------------------------------------------------------------------------------------------------
    // Calculations: Accrued Interest
    // ----------------------------------------------------------------------------------------------------------------

    /**
     * Calculate the accrued interest for the bond. For discount bonds that do not pay coupons, this will always return
     * zero. This method is provided for fixed rate bonds that do not need any market factors for calculation.
     *
     * @param settleDate The settlement date.
     * @return The accrued interest paid by the purchaser to the seller on the settlement date.
     * @throws MissingFactorException if the bond required other market factors for calculation.
     */
    default double accruedInterest(final LocalDate settleDate) {
        return accruedInterest(settleDate, Scenario.empty());
    }
}
