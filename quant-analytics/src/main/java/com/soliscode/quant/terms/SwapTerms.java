/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.util.Currency;
import java.util.List;
import java.util.Objects;

import com.soliscode.quant.market.Market;
import com.soliscode.quant.time.calendar.Calendar;

/// The terms of an interest-rate swap (F-002 requirements R-01 and R-39): its legs, of which the holder receives at
/// least one and pays at least one, all in one currency.
///
/// A leg of a swap does not usually repay its notional ([NotionalOnly]). Legs that do are allowed: two with the same
/// repayments are an amortizing swap, whose repayments cancel.
///
/// @param market             the market it trades in, whose discount curve values it.
/// @param legs               what each side pays, in an order that is kept: the par rate is of the first leg that it
///                           can be of.
/// @param settlementCalendar the calendar that settlement is counted on.
public record SwapTerms(Market market, List<Leg> legs, Calendar settlementCalendar) {

    /// Checks that the legs go together, and copies them.
    ///
    /// @param market             the market it trades in.
    /// @param legs               what each side pays.
    /// @param settlementCalendar the calendar that settlement is counted on.
    /// @throws NullPointerException if an argument or a leg is `null`.
    /// @throws IllegalArgumentException naming `legs` if there are fewer than two, or none on one side; `currency` if
    ///         one is not in the market's currency; `indexation` if the payments of one follow a price index;
    ///         `maturity` if one is perpetual; or `exCoupon` if the coupons of one go ex-coupon.
    public SwapTerms {
        Objects.requireNonNull(market, "market");
        legs = List.copyOf(Objects.requireNonNull(legs, "legs"));
        Objects.requireNonNull(settlementCalendar, "settlementCalendar");
        if (legs.size() < 2) {
            throw new IllegalArgumentException("legs: a swap has at least two, not " + legs.size());
        }
        for (final Side side : Side.values()) {
            if (legs.stream().noneMatch(leg -> leg.side() == side)) {
                throw new IllegalArgumentException("legs: a swap has a leg on each side, and this has none to " + side);
            }
        }
        for (final Leg leg : legs) {
            check(leg, market.getCurrency());
        }
    }

    private static void check(final Leg leg, final Currency currency) {
        if (!leg.currency().equals(currency)) {
            throw new IllegalArgumentException("currency: a leg in " + leg.currency() + " cannot be discounted on the "
                    + "curve of a market in " + currency);
        }
        if (leg.indexation().isPresent()) {
            throw new IllegalArgumentException("indexation: a swap's leg cannot follow a price index");
        }
        if (leg.maturity() instanceof Maturity.Perpetual) {
            throw new IllegalArgumentException("maturity: a swap's leg cannot be perpetual");
        }
        if (leg.coupons().stream().anyMatch(segment -> segment.schedule().exCoupon().isPresent())) {
            throw new IllegalArgumentException("exCoupon: a swap's payments do not go ex-coupon");
        }
    }

    /// Returns the terms of a swap settled on its market's calendar.
    ///
    /// @param market the market it trades in.
    /// @param legs   what each side pays.
    /// @return the terms.
    /// @throws NullPointerException if an argument or a leg is `null`.
    /// @throws IllegalArgumentException as the constructor does.
    public static SwapTerms of(final Market market, final Leg... legs) {
        return new SwapTerms(Objects.requireNonNull(market, "market"), List.of(legs), market.getDefaultCalendar());
    }

    /// Returns the currency of the legs.
    ///
    /// @return the currency.
    public Currency currency() {
        return legs.getFirst().currency();
    }
}
