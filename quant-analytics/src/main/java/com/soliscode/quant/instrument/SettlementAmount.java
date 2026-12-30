/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Objects;

import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.SettlementRounding;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measures;

/// What a trade of a bond settles for, rounded as its market rounds it (F-002 requirements R-37, design section 5). The
/// measures of an [Analysis] are not rounded, and no calculation calls this.
///
/// The price and the accrued interest are for the face amount that the rule rounds them per
/// ([SettlementRounding#perFace()]), such as 100. A face amount is of original face, so that a bond partly repaid needs
/// no factor from the caller. Every step is in decimal, each number read by its shortest decimal form, and nothing is
/// rounded but by the rule.
///
/// @param price   the money price per `perFace`, rounded. It leaves out the accrued interest or not, as the bond's
///                price convention has it.
/// @param accrued the accrued interest per `perFace`, rounded.
/// @param amount  what the buyer pays: the price, with the accrued interest where the price leaves it out, times the
///                face amount over `perFace`, rounded.
public record SettlementAmount(double price, double accrued, double amount) {

    /// The decimal places of a quotation's unit, such as an index ratio of five.
    private static final int UNIT_PLACES = 12;

    /// Returns the settlement amount of a trade by the rounding of the bond's market.
    ///
    /// @param bond       the bond.
    /// @param analysis   its analysis, with [Measures#PRICE] and [Measures#ACCRUED], and [Measures#PRESENT_VALUE] too
    ///                   where the bond's quotation has a view of its own.
    /// @param faceAmount the face amount traded, of original face.
    /// @return the settlement amount.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming the market if it has no rounding, `faceAmount` if it is not positive and
    ///         finite, or a measure that the analysis was not asked for.
    /// @throws com.soliscode.quant.pricing.MeasureException if a measure it needs failed.
    public static SettlementAmount of(final Bond bond, final Analysis analysis, final double faceAmount) {
        Objects.requireNonNull(bond, "bond");
        Objects.requireNonNull(analysis, "analysis");
        final SettlementRounding rounding = bond.getMarket().getSettlementRounding().orElseThrow(() ->
                new IllegalArgumentException("market: " + bond.getMarket() + " has no settlement rounding; give one"));
        return of(bond, analysis, faceAmount, rounding);
    }

    /// Returns the settlement amount of a trade by a rounding of the caller's own.
    ///
    /// @param bond       the bond.
    /// @param analysis   its analysis, as for [#of(Bond, Analysis, double)].
    /// @param faceAmount the face amount traded, of original face.
    /// @param rounding   the rule.
    /// @return the settlement amount.
    /// @throws NullPointerException if an argument is `null`.
    /// @throws IllegalArgumentException naming `faceAmount` if it is not positive and finite, or a measure that the
    ///         analysis was not asked for.
    /// @throws com.soliscode.quant.pricing.MeasureException if a measure it needs failed.
    public static SettlementAmount of(final Bond bond, final Analysis analysis, final double faceAmount,
            final SettlementRounding rounding) {
        Objects.requireNonNull(bond, "bond");
        Objects.requireNonNull(analysis, "analysis");
        Objects.requireNonNull(rounding, "rounding");
        if (!(faceAmount > 0.0) || Double.isInfinite(faceAmount)) {
            throw new IllegalArgumentException("faceAmount must be positive and finite: " + faceAmount);
        }
        final BigDecimal perFace = BigDecimal.valueOf(rounding.perFace());
        final BigDecimal notional = BigDecimal.valueOf(bond.getOriginalNotional());
        final BigDecimal price = rounding.price().round(scaled(moneyPrice(bond, analysis), perFace, notional));
        final BigDecimal accrued = rounding.accrued().round(
                scaled(BigDecimal.valueOf(analysis.getDouble(Measures.ACCRUED)), perFace, notional));
        final BigDecimal whole = isClean(bond) ? price.add(accrued) : price;
        final BigDecimal amount = rounding.amount().round(scaled(whole, BigDecimal.valueOf(faceAmount), perFace));
        return new SettlementAmount(price.doubleValue(), accrued.doubleValue(), amount.doubleValue());
    }

    private static boolean isClean(final Bond bond) {
        return bond.getPriceConvention() == PriceConvention.CLEAN_PRICE;
    }

    /// The price in money for the original notional. Where the bond is quoted in another unit, that unit is found from
    /// the present value and rounded, so that the last bits of a sum decide no tie.
    private static BigDecimal moneyPrice(final Bond bond, final Analysis analysis) {
        final BigDecimal price = BigDecimal.valueOf(analysis.getDouble(Measures.PRICE));
        if (bond.getPricingTerms().getYieldView().isEmpty()) {
            return price;
        }
        final BigDecimal presentValue = BigDecimal.valueOf(analysis.getDouble(Measures.PRESENT_VALUE));
        final BigDecimal money = isClean(bond)
                ? presentValue.subtract(BigDecimal.valueOf(analysis.getDouble(Measures.ACCRUED))) : presentValue;
        return price.signum() == 0 ? money
                : money.divide(price, UNIT_PLACES, RoundingMode.HALF_UP).multiply(price);
    }

    /// A value times a number over another. It is multiplied first, since the quotient may not end.
    private static BigDecimal scaled(final BigDecimal value, final BigDecimal numerator,
            final BigDecimal denominator) {
        return value.multiply(numerator).divide(denominator, MathContext.DECIMAL128);
    }
}
