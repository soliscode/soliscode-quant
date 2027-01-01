/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.pricing.YieldFlows;
import com.soliscode.quant.pricing.YieldView;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCount;

/// The library's quotations.
public final class Quotations {

    /// A price for the bond's cash flows themselves, on its original notional.
    public static final Quotation NOMINAL = new Nominal();

    /// A price for the bond's original notional of what is outstanding, as amortizing and sinking-fund bonds are
    /// quoted: a bond of 100 with 60 left is at par at 100, and is worth 60 in money. With O the notional left after
    /// the repayments due by settlement, N the original one and u = O/N, the price is the money price over u. The yield
    /// is the one that [#NOMINAL] gives for the same money, on the bond's scheduled cash flows.
    ///
    /// It refuses a settlement date with nothing outstanding, naming `settleDate`.
    public static final Quotation OUTSTANDING = new OutstandingNotional.Scheduled();

    private Quotations() {
    }

    /// Returns the quotation of a market whose formula for the price takes off accrued interest on another day count
    /// than the buyer pays it on. A Government of Canada bond's buyer pays it on Actual/365 (Canadian), and the formula
    /// takes it off on Actual/Actual, or on Actual/365 in the last coupon period (Investment Industry Association of
    /// Canada, *Canadian Conventions in Fixed Income Markets*, release 1.3).
    ///
    /// The accrued interest that the buyer pays stays the bond's own. The last coupon period runs from the day its
    /// interest starts, that day included.
    ///
    /// @param regular     the day count of the formula's accrued interest before the last coupon period.
    /// @param finalPeriod its day count in the last coupon period.
    /// @return the quotation. It refuses a bond without coupons, or with a coupon that is not a [FixedCouponTerms],
    ///         naming `coupons`.
    /// @throws NullPointerException if an argument is `null`.
    public static Quotation formulaAccrual(final DayCount regular, final DayCount finalPeriod) {
        return new FormulaAccrual(regular, finalPeriod);
    }

    /// Returns the quotation of a bond by its simple yield, as Japanese government bonds are: with T the years to the
    /// maturity and c the coupon rate, both per 100, a yield of y gives the clean price (100 + cT)/(1 + yT)
    /// (Japannext, *Trading Rules (Bonds)*, 2.01). Nothing is reinvested or discounted on the way.
    ///
    /// @param overOneYear   the day count of T.
    /// @param withinOneYear its day count where the maturity is before the first anniversary of settlement.
    /// @return the quotation. It refuses a bond with no maturity, with options, with an indexation, not repaid once, at
    ///         par and at its maturity, with a coupon that is not one fixed rate each period, or with a dirty price,
    ///         naming that part of its terms.
    /// @throws NullPointerException if an argument is `null`.
    public static Quotation simpleYield(final DayCount overOneYear, final DayCount withinOneYear) {
        return new SimpleYield(overOneYear, withinOneYear);
    }

    /// Returns the quotation of a floating-rate note by its discount margin
    /// ([com.soliscode.quant.pricing.Measures#DISCOUNT_MARGIN]). The index is held at its value for settlement, and
    /// each cash flow is discounted period by period at that index plus the margin: with r the index, m the margin and
    /// τ the length of each period on the note's day count, the factor is Π(1 + (r + m)·τ), the first period from
    /// settlement (31 CFR 356 Appendix B, section IV).
    ///
    /// The value for settlement is that of [RateObservation#observedFor(LocalDate)], and the days up to
    /// [RateObservation#lastObserved(LocalDate)] keep the rates of the index's own path. So the current coupon is what
    /// has accrued on known rates and the held rate from then on, and a rate fixed by settlement stays. The coupons'
    /// limits apply to the held rate.
    ///
    /// The bond's yield is then the index plus the margin, on this discounting. A caller who wants a yield on the
    /// coupons as the index's path projects them uses [#NOMINAL].
    ///
    /// A margin must leave every period's factor above zero, which is a yield above -1/τ of the longest period. Solver
    /// bounds that reach below it are refused, and the measures are `NOT_CONVERGED`: with the default bounds of -10%
    /// to 20% that takes a period of some ten years, and a caller then sets the yield's bounds in the pricing context.
    ///
    /// The index is held as it is quoted. A note that compounds an overnight rate in arrears pays interest on that
    /// interest, which the discounting does not count, so at a price of par its margin is above its spread by about
    /// r²·τ/2: 3 basis points at 5% paid quarterly.
    ///
    /// @return the quotation. It refuses a bond with no [FloatingCouponTerms], or with those of two indexes, naming
    ///         `coupons`.
    public static Quotation discountMargin() {
        return new DiscountMargin();
    }

    /// Returns the quotation of a sinking-fund bond by its yield to stated maturity, with the fund ignored: the coupons
    /// on the whole notional outstanding, repaid once, at the maturity, at the price of the bond's last repayment. One
    /// of at most 1e-9 of the notional is taken for the rounding of those before it, and not for the last. The price is
    /// for the original notional, as [#OUTSTANDING]'s is. The Municipal Securities Rulemaking Board has a yield
    /// computed so for a sinking fund, which is not an "in whole" call (interpretation of Rule G-15 of 15 August 1989).
    ///
    /// Only the scheduled payments are ignored. The bond's options stay: a call as ever, and an extra payment of the
    /// fund ([com.soliscode.quant.option.EmbeddedSinkingOption]) under an option convention that exercises it and
    /// redeems a part of the holder's bonds by it, which none of the library's does.
    ///
    /// @return the quotation. It refuses a bond with no maturity, naming `maturity`, whose notional is not repaid,
    ///         naming `principal`, or whose payments follow an index, naming `indexation`, and a settlement date with
    ///         nothing outstanding, naming `settleDate`.
    public static Quotation toStatedMaturity() {
        return new OutstandingNotional.StatedMaturity();
    }

    /// Returns the quotation of an index-linked bond by a real price and a real yield, as most are: US TIPS (31 CFR 356
    /// Appendix B, I.B and III), UK gilts with a lag of 3 months, and those of Germany, Mexico and Italy's BTP
    /// Italia. The yield discounts the cash flows as if the index stayed at its base, and a price of 1 is worth the
    /// index ratio at settlement in money.
    ///
    /// @param nominalSwitch when the yield becomes a nominal one. The price then stays in the same unit, and the yield
    ///                      discounts the money cash flows, over the index ratio at settlement.
    /// @return the quotation. It refuses a bond whose leg has no indexation, naming `indexation`.
    /// @throws NullPointerException if `nominalSwitch` is `null`.
    public static Quotation real(final NominalSwitch nominalSwitch) {
        return new IndexedQuotation.Real(nominalSwitch);
    }

    /// Returns the quotation of an index-linked bond by a real yield and a price in money: the real cash flows are
    /// discounted at the yield and multiplied by the index ratio at settlement. Australia's Treasury Indexed Bonds,
    /// Brazil's NTN-B and Sweden's index-linked bonds are quoted so (Australian Office of Financial Management,
    /// *Treasury Indexed Bonds*; Tesouro Nacional; Swedish National Debt Office).
    ///
    /// @return the quotation. It refuses a bond whose leg has no indexation, naming `indexation`.
    public static Quotation realYield() {
        return new IndexedQuotation.RealYield();
    }

    /// Returns the quotation of an index-linked bond by a price in money and a real yield at an assumed rate of
    /// inflation, as UK gilts with a lag of 8 months are, at 3% (UK Debt Management Office, *Formulae for Calculating
    /// Gilt Prices from Yields*, 4th edition, section 3). The index grows at that rate from its last published month,
    /// whatever the scenario projects, and each cash flow is divided by the growth from settlement to the date it is
    /// discounted to, so that a real yield discounts it. The time of that growth is the bond's own yield basis', also
    /// for a quote on another. A ratio that reads such a month is not rounded.
    ///
    /// For one cash flow left that is not yet known, on or after the last coupon date but one, the office's formula has
    /// the index half a year further on than its own estimate of a cash flow has it. The estimate is followed.
    ///
    /// The accrued interest is the money that the buyer pays, so it is read from the scenario and not from the assumed
    /// index. Where it needs a month that is not published, as for a last coupon whose index is still to come, the
    /// scenario must project it, or the price and the yield are missing data.
    ///
    /// The office takes the last month's index as revised, and the others as first published. A path has one level
    /// for a month, so the caller chooses.
    ///
    /// @param annual        the inflation assumed, a year, as a decimal: 0.03 is 3%.
    /// @param nominalSwitch when the yield becomes a nominal one, of the money cash flows themselves.
    /// @return the quotation. It refuses a bond whose leg has no indexation, naming `indexation`, one that pays its
    ///         uplift with its coupons, naming `uplift`, and terms with no yield basis, naming `yieldBasis`. A bond
    ///         whose [IndexReference] reads the value of a day has no quote, and is refused naming `reference` when one
    ///         is asked for.
    /// @throws NullPointerException if `nominalSwitch` is `null`.
    /// @throws IllegalArgumentException naming `annual` if it is not finite and above -1.
    public static Quotation assumedInflation(final double annual, final NominalSwitch nominalSwitch) {
        return new IndexedQuotation.AssumedInflation(annual, nominalSwitch);
    }

    private record Nominal() implements Quotation {

        @Override
        public Optional<YieldView> view(final BondTerms terms, final LegCashflows cashflows) {
            Objects.requireNonNull(terms, "terms");
            Objects.requireNonNull(cashflows, "cashflows");
            return Optional.empty();
        }
    }

    /// See [#formulaAccrual(DayCount, DayCount)].
    ///
    /// @param regular     the day count before the last coupon period.
    /// @param finalPeriod the day count in it.
    private record FormulaAccrual(DayCount regular, DayCount finalPeriod) implements Quotation {

        FormulaAccrual {
            Objects.requireNonNull(regular, "regular");
            Objects.requireNonNull(finalPeriod, "finalPeriod");
        }

        @Override
        public Optional<YieldView> view(final BondTerms terms, final LegCashflows cashflows) {
            Objects.requireNonNull(terms, "terms");
            if (cashflows.couponPeriods().isEmpty()) {
                throw new IllegalArgumentException("coupons: a bond without coupons accrues no interest to take off "
                        + "its price");
            }
            // A full first coupon accrues from before its period, so the start is the coupon's own.
            final LocalDate finalStart = cashflows.schedule().stream().filter(InterestPayment.class::isInstance)
                    .map(InterestPayment.class::cast).map(InterestPayment::getAccrualStartDate)
                    .max(Comparator.naturalOrder()).orElseThrow();
            // A perpetual leg's coupons run past the bond's last option, as the bond's own do.
            final LegCashflows before = CashflowGenerator.generate(accruing(terms.leg(), regular),
                    terms.options());
            final LegCashflows within = CashflowGenerator.generate(accruing(terms.leg(), finalPeriod),
                    terms.options());
            return Optional.of((settleDate, scenario) -> cashflows.withExerciseScale(YieldFlows.of(
                    cashflows.schedule(),
                    (settleDate.isBefore(finalStart) ? before : within).accruedInterest(settleDate, scenario))));
        }

        /// The leg with its interest accrued on another day count.
        private static Leg accruing(final Leg leg, final DayCount dayCount) {
            return leg.toBuilder().setCoupons(leg.coupons().stream().map(segment -> new CouponSegment(
                    segment.startDate(), accruing(segment.coupon(), dayCount), segment.schedule())).toList()).build();
        }

        private static CouponTerms accruing(final CouponTerms coupon, final DayCount dayCount) {
            if (coupon instanceof FixedCouponTerms fixed) {
                return fixed.accruingOn(dayCount);
            }
            if (coupon.timing() == CouponTiming.NONE) {
                return coupon;
            }
            throw new IllegalArgumentException("coupons: only a fixed coupon can accrue on another day count, not "
                    + coupon);
        }
    }

    /// See [#simpleYield(DayCount, DayCount)].
    ///
    /// @param overOneYear   the day count of a maturity a year or more away.
    /// @param withinOneYear the day count of a nearer one.
    private record SimpleYield(DayCount overOneYear, DayCount withinOneYear) implements Quotation {

        SimpleYield {
            Objects.requireNonNull(overOneYear, "overOneYear");
            Objects.requireNonNull(withinOneYear, "withinOneYear");
        }

        @Override
        public boolean givesYieldBasis() {
            return true;
        }

        @Override
        public Optional<YieldView> view(final BondTerms terms, final LegCashflows cashflows) {
            if (terms.leg().maturity() instanceof Maturity.Perpetual) {
                throw new IllegalArgumentException("maturity: a simple yield is to the maturity, and the bond has "
                        + "none");
            }
            if (!terms.options().isEmpty()) {
                throw new IllegalArgumentException("options: a simple yield is to the maturity, so the bond can have "
                        + "none");
            }
            if (terms.priceConvention() != PriceConvention.CLEAN_PRICE) {
                throw new IllegalArgumentException("priceConvention: a simple yield gives a clean price");
            }
            if (cashflows.indexed().isPresent()) {
                throw new IllegalArgumentException("indexation: a simple yield is of a repayment whose amount is "
                        + "known, and an index changes it");
            }
            final double notional = terms.leg().notional();
            final List<Cashflow> principal = cashflows.schedule().stream().filter(Cashflow::isPrincipal).toList();
            if (principal.size() != 1 || principal.getFirst().getCashAmount(Scenario.empty(), notional) != notional
                    || !principal.getFirst().getScheduledDate().equals(cashflows.redemptionDate())) {
                throw new IllegalArgumentException("principal: a simple yield is of a bond repaid once, at par, at its "
                        + "maturity");
            }
            final double rate = rate(terms.leg());
            final LocalDate maturity = cashflows.redemptionDate();
            return Optional.of((settleDate, scenario) -> {
                final DayCount dayCount = maturity.isBefore(settleDate.plusYears(1)) ? withinOneYear : overOneYear;
                final double redeemed = notional * (1.0 + rate * dayCount.yearFraction(settleDate, maturity));
                return YieldFlows.of(CashflowSchedule.of(List.of(new FullPrincipalPayment(maturity, maturity)),
                                redeemed), 0.0)
                        .withBasis(new InterestRateBasis(dayCount, CompoundingMethod.SIMPLE, Frequency.ANNUAL));
            });
        }

        /// The one annual rate of a leg, 0 where it has no coupon.
        private static double rate(final Leg leg) {
            if (leg.coupons().size() == 1) {
                final CouponTerms coupon = leg.coupons().getFirst().coupon();
                if (coupon.timing() == CouponTiming.NONE) {
                    return 0.0;
                }
                if (coupon instanceof FixedCouponTerms fixed && fixed.rates().size() == 1) {
                    return fixed.rates().getFirst().rate();
                }
            }
            throw new IllegalArgumentException("coupons: a simple yield is of a bond with one fixed rate each period, "
                    + "or none");
        }
    }
}
