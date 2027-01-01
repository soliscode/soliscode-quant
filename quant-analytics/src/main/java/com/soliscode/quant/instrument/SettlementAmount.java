/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.market.SettlementRounding;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.pricing.Analysis;
import com.soliscode.quant.pricing.Measures;
import com.soliscode.quant.terms.Quotation;
import com.soliscode.quant.terms.Quotations;

/// What a trade of a bond settles for, rounded as its market rounds it (F-002 requirements R-37, design section 5). The
/// measures of an [Analysis] are not rounded, and no calculation calls this.
///
/// The price and the accrued interest are for the face amount that the rule rounds them per
/// ([SettlementRounding#perFace()]), such as 100. A face amount is of original face, so that a bond partly repaid needs
/// no factor from the caller. Every step is in decimal, each number read by its shortest decimal form, and nothing is
/// rounded but by the rule. A price for the notional outstanding ([Quotations#OUTSTANDING] and
/// [Quotations#toStatedMaturity()]) is settled by the share outstanding, from the bond's own repayments. Where a
/// quotation of another kind has another unit, that unit is recovered from the analysis, as a number of at most 12
/// decimals and 13 digits. Any other has the last bits of the measures in it, which can decide a tie.
///
/// @param price   the money price per `perFace`, rounded. It leaves out the accrued interest or not, as the bond's
///                price convention has it.
/// @param accrued the accrued interest per `perFace`, rounded.
/// @param amount  what the buyer pays: the price, with the accrued interest where the price leaves it out, times the
///                face amount over `perFace`, rounded.
public record SettlementAmount(double price, double accrued, double amount) {

    /// The most decimal places of a quotation's unit, such as an index ratio of five.
    private static final int UNIT_PLACES = 12;

    /// The most digits of a unit in all, of the 15 to 17 that a `double` has: a unit of account may be in the tens of
    /// thousands.
    private static final int UNIT_DIGITS = 13;

    /// How far the unit may be from its rounding to those places, as a part of it, for the last bits of the measures.
    private static final BigDecimal UNIT_TOLERANCE = new BigDecimal("1e-14");

    /// How far the share may be from its fraction, for the last bit of each repayment. It is less than any share of at
    /// most 12 decimals can be from a fraction of these denominators that it is not.
    private static final BigDecimal FRACTION_TOLERANCE = new BigDecimal("5e-16");

    /// The largest denominator of a share outstanding that is taken as a fraction.
    private static final int MAX_DENOMINATOR = 1000;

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
        final BigDecimal price = rounding.price().round(moneyPrice(bond, analysis).scaled(perFace, notional));
        final BigDecimal accrued = rounding.accrued().round(
                scaled(BigDecimal.valueOf(analysis.getDouble(Measures.ACCRUED)), perFace, notional));
        final BigDecimal whole = isClean(bond) ? price.add(accrued) : price;
        final BigDecimal amount = rounding.amount().round(scaled(whole, BigDecimal.valueOf(faceAmount), perFace));
        return new SettlementAmount(price.doubleValue(), accrued.doubleValue(), amount.doubleValue());
    }

    private static boolean isClean(final Bond bond) {
        return bond.getPriceConvention() == PriceConvention.CLEAN_PRICE;
    }

    /// The price in money for the original notional. Where the bond is quoted in another unit, that unit is recovered
    /// from the present value, so that the last bits of a sum decide no tie (F-002 design section 5).
    private static Quotient moneyPrice(final Bond bond, final Analysis analysis) {
        final BigDecimal price = BigDecimal.valueOf(analysis.getDouble(Measures.PRICE));
        if (bond.getPricingTerms().getYieldView().isEmpty()) {
            return Quotient.of(price);
        }
        final BigDecimal presentValue = BigDecimal.valueOf(analysis.getDouble(Measures.PRESENT_VALUE));
        final BigDecimal money = isClean(bond)
                ? presentValue.subtract(BigDecimal.valueOf(analysis.getDouble(Measures.ACCRUED))) : presentValue;
        if (price.signum() == 0) {
            return Quotient.of(money);
        }
        if (isForOutstanding(bond.getTerms().quotation())) {
            final Quotient share = outstandingShare(bond, analysis);
            return new Quotient(price.multiply(share.value()), share.over());
        }
        final BigDecimal unit = money.divide(price, MathContext.DECIMAL128);
        final BigDecimal rounded = unit.setScale(
                Math.min(UNIT_PLACES, UNIT_DIGITS - (unit.precision() - unit.scale())), RoundingMode.HALF_UP);
        return Quotient.of(rounded.subtract(unit).abs().compareTo(unit.abs().multiply(UNIT_TOLERANCE)) <= 0
                ? rounded.multiply(price) : money);
    }

    /// Whether a quotation's unit is the share outstanding. It is asked of the quotation, since another's unit may be
    /// as near to the share as can be told and not be it.
    private static boolean isForOutstanding(final Quotation quotation) {
        return quotation.equals(Quotations.OUTSTANDING) || quotation.equals(Quotations.toStatedMaturity());
    }

    /// The share of a bond that is outstanding. It is what the repayments leave, each read by its shortest decimal
    /// form, over the notional; or its fraction, where it is one but for the last bits of the repayments, as a third
    /// is.
    private static Quotient outstandingShare(final Bond bond, final Analysis analysis) {
        final BigDecimal notional = BigDecimal.valueOf(bond.getOriginalNotional());
        BigDecimal left = notional;
        // By scheduled date, as the engine redeems them: a payment lag may have them paid in another order.
        for (final Cashflow repayment : bond.getCashflows().stream()
                .filter(cashflow -> cashflow.isPrincipal()
                        && !cashflow.getScheduledDate().isAfter(analysis.getSettleDate()))
                .sorted(Comparator.comparing(Cashflow::getScheduledDate)).toList()) {
            left = left.subtract(BigDecimal.valueOf(
                    repayment.getNotionalAmount(Scenario.empty(), left.doubleValue())));
        }
        final BigDecimal share = left.divide(notional, MathContext.DECIMAL128);
        return fraction(share).orElse(new Quotient(left, notional));
    }

    /// The fraction of a small denominator that a share is, by the convergents of its continued fraction. Two such
    /// fractions are further apart than the tolerance, so there is at most one.
    private static Optional<Quotient> fraction(final BigDecimal share) {
        long numerator = 1;
        long denominator = 0;
        long lastNumerator = 0;
        long lastDenominator = 1;
        double rest = share.doubleValue();
        while (rest <= MAX_DENOMINATOR) {
            final long whole = (long) Math.floor(rest);
            final long nextNumerator = whole * numerator + lastNumerator;
            final long nextDenominator = whole * denominator + lastDenominator;
            if (nextDenominator > MAX_DENOMINATOR) {
                break;
            }
            final Quotient convergent = new Quotient(BigDecimal.valueOf(nextNumerator),
                    BigDecimal.valueOf(nextDenominator));
            if (convergent.value().divide(convergent.over(), MathContext.DECIMAL128).subtract(share).abs()
                    .compareTo(FRACTION_TOLERANCE) <= 0) {
                return Optional.of(convergent);
            }
            lastNumerator = numerator;
            lastDenominator = denominator;
            numerator = nextNumerator;
            denominator = nextDenominator;
            rest = 1.0 / (rest - whole);
        }
        return Optional.empty();
    }

    /// A number that may not end, kept as two that do.
    ///
    /// @param value the number divided.
    /// @param over  what it is divided by.
    private record Quotient(BigDecimal value, BigDecimal over) {

        static Quotient of(final BigDecimal value) {
            return new Quotient(value, BigDecimal.ONE);
        }

        BigDecimal scaled(final BigDecimal numerator, final BigDecimal denominator) {
            return SettlementAmount.scaled(value, numerator, denominator.multiply(over));
        }
    }

    /// A value times a number over another. It is multiplied first, since the quotient may not end.
    private static BigDecimal scaled(final BigDecimal value, final BigDecimal numerator,
            final BigDecimal denominator) {
        return value.multiply(numerator).divide(denominator, MathContext.DECIMAL128);
    }
}
