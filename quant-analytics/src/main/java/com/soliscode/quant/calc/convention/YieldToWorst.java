/*
 * Copyright 2026 Evan Bergstrom
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.soliscode.quant.calc.convention;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import com.soliscode.quant.option.EmbeddedCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedPrerefunding;
import com.soliscode.quant.option.style.AmericanOptionStyle;
import com.soliscode.quant.option.style.OptionStyle;

/// The price and yield to the lower of call and maturity (F-006 R-16, R-23).
///
/// For a yield, the price to each candidate redemption is computed and the lowest wins; for a price, the yield to
/// each, and the lowest wins: MSRB Rule G-15(a)(i)(A)(5)(c)(i) for municipals, and SSCM's yield to worst for
/// corporates and agencies. Ties go to the earlier date. The candidates ([#candidates]), with G-15(a)(i)(A)(5)
/// abbreviated G-15:
/// - a pre-refunded or escrowed bond only at its pre-refunding date and price (G-15(c)(iv)(E));
/// - otherwise maturity at par, and each remaining date of each in-whole issuer call that has not been defeased,
///   at its price (G-15(c)(ii): partial calls, such as sinking funds, are not candidates);
/// - a call's earliest date is the day after the trade date plus its notice days (G-15(c)(iv)(B)); a continuously
///   callable (American) call is a candidate on its earliest date.
public final class YieldToWorst {

    private YieldToWorst() {
    }

    /// The lowest price to the candidates at a yield.
    ///
    /// @param convention  the market's convention
    /// @param terms       the bond's terms
    /// @param redemptions the candidate redemptions, at least one
    /// @param settle      the settlement date
    /// @param yield       the yield, a decimal
    /// @return the lowest price, with its redemption
    /// @throws IllegalArgumentException if there is no candidate
    public static YieldResult priceFromYield(final YieldConvention convention, final CouponTerms terms,
            final List<Redemption> redemptions, final LocalDate settle, final double yield) {
        YieldResult worst = null;
        for (final Redemption redemption : sorted(redemptions)) {
            final double price = convention.priceFromYield(terms, settle, redemption, yield);
            if (worst == null || price < worst.price()) {
                worst = new YieldResult(yield, price, convention.accruedInterest(terms, settle), redemption);
            }
        }
        return Objects.requireNonNull(worst);
    }

    /// The lowest yield to the candidates at a price.
    ///
    /// @param convention  the market's convention
    /// @param terms       the bond's terms
    /// @param redemptions the candidate redemptions, at least one
    /// @param settle      the settlement date
    /// @param price       the clean price per 100 of par
    /// @return the lowest yield, with its redemption
    /// @throws IllegalArgumentException if there is no candidate
    /// @throws YieldNotFoundException if no yield gives the price to a candidate
    public static YieldResult yieldFromPrice(final YieldConvention convention, final CouponTerms terms,
            final List<Redemption> redemptions, final LocalDate settle, final double price) {
        YieldResult worst = null;
        for (final Redemption redemption : sorted(redemptions)) {
            final double yield = convention.yieldFromPrice(terms, settle, redemption, price);
            if (worst == null || yield < worst.yieldRate()) {
                worst = new YieldResult(yield, price, convention.accruedInterest(terms, settle), redemption);
            }
        }
        return Objects.requireNonNull(worst);
    }

    /// The candidate redemptions of a bond, as the class description lists them.
    ///
    /// @param maturityDate     the maturity date
    /// @param options          the bond's embedded options, an [EmbeddedPrerefunding] among them if it has one
    /// @param originalNotional the notional the call prices are given for
    /// @param tradeDate        the trade date
    /// @param settle           the settlement date
    /// @return the candidates, earliest first
    public static List<Redemption> candidates(final LocalDate maturityDate, final List<EmbeddedOption> options,
            final double originalNotional, final LocalDate tradeDate, final LocalDate settle) {
        Objects.requireNonNull(maturityDate, "maturityDate");
        Objects.requireNonNull(options, "options");
        Objects.requireNonNull(tradeDate, "tradeDate");
        Objects.requireNonNull(settle, "settle");
        for (final EmbeddedOption option : options) {
            if (option instanceof EmbeddedPrerefunding prerefunding
                    && prerefunding.getRedemptionDate().isAfter(settle)) {
                return List.of(new Redemption(prerefunding.getRedemptionDate(),
                        prerefunding.getPrice() / originalNotional * 100.0));
            }
        }
        final List<Redemption> candidates = new ArrayList<>();
        candidates.add(Redemption.atPar(maturityDate));
        for (final EmbeddedOption option : options) {
            if (option instanceof EmbeddedCallOption call && call.isIssuerOption() && call.isFullRedemption()
                    && !call.isDefeased()) {
                final double price = call.getPrice() / originalNotional * 100.0;
                for (final LocalDate date : callDates(call, tradeDate)) {
                    if (date.isAfter(settle) && date.isBefore(maturityDate)) {
                        candidates.add(new Redemption(date, price));
                    }
                }
            }
        }
        return sorted(candidates);
    }

    /// Maturity at par alone: with [#yieldFromPrice], the yield to maturity that SEC Rule 10b-10(a)(5)(ii) requires
    /// on the confirmation of a trade made on a dollar price.
    ///
    /// @param maturityDate the maturity date
    /// @return the one candidate
    public static List<Redemption> maturityOnly(final LocalDate maturityDate) {
        return List.of(Redemption.atPar(maturityDate));
    }

    private static List<LocalDate> callDates(final EmbeddedCallOption call, final LocalDate tradeDate) {
        final OptionStyle style = call.getExerciseStyle();
        final LocalDate earliest = tradeDate.plusDays(1L + style.getNoticeDays());
        if (style instanceof AmericanOptionStyle) {
            final LocalDate first = earliest.isAfter(style.getInitialExerciseDate()) ? earliest
                    : style.getInitialExerciseDate();
            return first.isAfter(style.getExpirationDate()) ? List.of() : List.of(first);
        }
        return style.getExerciseDates(tradeDate).stream()
                .filter(date -> !date.isBefore(earliest))
                .toList();
    }

    private static List<Redemption> sorted(final List<Redemption> redemptions) {
        if (redemptions.isEmpty()) {
            throw new IllegalArgumentException("redemptions must not be empty");
        }
        return redemptions.stream().sorted(Comparator.comparing(Redemption::date)).toList();
    }
}
