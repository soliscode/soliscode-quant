/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.calc;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.hipparchus.analysis.differentiation.DSFactory;
import org.hipparchus.analysis.differentiation.DerivativeStructure;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedCoupon;
import com.soliscode.quant.cashflows.FullPrincipalPayment;
import com.soliscode.quant.cashflows.PartialPrincipalPayment;
import com.soliscode.quant.market.MarketConvention;
import com.soliscode.quant.market.PriceConvention;
import com.soliscode.quant.model.ConstantFactorPath;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.model.curve.ZeroRateCurve;
import com.soliscode.quant.model.lattice.RateLattice;
import com.soliscode.quant.model.lattice.RateLatticeNode;
import com.soliscode.quant.option.EmbeddedDeliveryOption;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedSinkingOption;
import com.soliscode.quant.option.EuropeanOptionStyle;
import com.soliscode.quant.option.ExerciseStrategy;
import com.soliscode.quant.option.OptionConvention;
import com.soliscode.quant.option.OptionConventions;
import com.soliscode.quant.rate.CompoundingMethod;
import com.soliscode.quant.rate.FixedRate;
import com.soliscode.quant.rate.InterestRateBasis;
import com.soliscode.quant.time.Frequency;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// The issuer's two rights in a sinking fund, valued on the lattice and in the walk that models no rates (F-002
/// requirement R-19, design section 7). The figures are worked by hand from the rule each test states, on 30/360 (ISDA
/// 2006 section 4.16(f)), on which every period is a whole number of years.
@DisplayName("A sinking fund's delivery option and extra payments")
class SinkingFundOptionsTest {

    private static final double TOLERANCE = 1e-10;

    private static final InterestRateBasis ANNUAL = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
            CompoundingMethod.PERIODIC, Frequency.ANNUAL);
    private static final FixedRate COUPON = new FixedRate(0.05, ANNUAL.withCompounding(CompoundingMethod.SIMPLE));

    private static final LocalDate SETTLE = LocalDate.of(2025, 1, 15);
    private static final LocalDate FIRST = LocalDate.of(2026, 1, 15);
    private static final LocalDate SECOND = LocalDate.of(2027, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2028, 1, 15);

    private static ZeroRateCurve flat(final double rate) {
        return new ZeroRateCurve.Builder().setBaseDate(SETTLE).setBasis(ANNUAL).addPoint(0.25, rate)
                .addPoint(30.0, rate).build();
    }

    /// 5% a year on the notional outstanding, with repayments of `sign` times the amounts at par on the first dates.
    private static CashflowSchedule bond(final double sign, final double... amounts) {
        final List<LocalDate> dates = List.of(SETTLE, FIRST, SECOND, MATURITY);
        final List<Cashflow> flows = new ArrayList<>();
        for (int i = 1; i < dates.size(); i++) {
            flows.add(new FixedCoupon(COUPON, dates.get(i - 1), dates.get(i)));
            if (i <= amounts.length) {
                flows.add(new PartialPrincipalPayment(dates.get(i), sign * amounts[i - 1]));
            }
        }
        flows.add(new FullPrincipalPayment(MATURITY));
        return CashflowSchedule.of(flows, sign * 100.0);
    }

    private static double lattice(final CashflowSchedule bond, final double rate, final double volatility,
            final OptionConvention convention, final EmbeddedOption... options) {
        return CashflowOASCalculations.priceFromOAS(bond, SETTLE, SETTLE, 0.0, flat(rate),
                new ConstantFactorPath<>(volatility), List.of(options), convention, Scenario.empty(),
                PriceConvention.DIRTY_PRICE);
    }

    private static double curve(final CashflowSchedule bond, final double rate, final OptionConvention convention,
            final EmbeddedOption... options) {
        return CashflowZSpreadCalculations.presentValueFromZSpread(bond, SETTLE, SETTLE, 0.0, flat(rate),
                List.of(options), convention, Scenario.empty());
    }

    private static OptionConvention extra(final ExerciseStrategy strategy) {
        return OptionConvention.builder().setDefaultStrategy(ExerciseStrategy.OPTIMAL)
                .setStrategy(EmbeddedSinkingOption.class, strategy).build();
    }

    /// 20 is repayable on the first date, and 80 is left. At a node of the rate r on that date the 80 is worth the
    /// value of its coupons and redemption, V for each unit, and the issuer pays the lower of 1 and V. So the option is
    /// worth 20 x max(1 - V, 0) at the node, times its state price.
    @Test
    @DisplayName("one repayment date: the option takes n max(P - V, 0) at each node, at the node's state price")
    void deliveryByHand() {
        final CashflowSchedule bond = bond(1.0, 20.0);
        final RateLattice lattice = CashflowOASCalculations.lattice(bond, SETTLE, SETTLE, List.of(),
                OptionConventions.ALL_NEVER, Scenario.empty(), flat(0.05), new ConstantFactorPath<>(0.3));
        final double[] values = new double[2];
        double option = 0.0;
        final double root = lattice.getNode(0, 0).getForwardRate();
        for (int j = 0; j < 2; j++) {
            final RateLatticeNode node = lattice.getNode(1, j);
            double next = 0.0;
            for (int c = 0; c < 2; c++) {
                // 84 at the maturity, after a coupon of 4 a year before it.
                next += node.getBranchProbability(c)
                        * (4.0 + 84.0 / (1.0 + lattice.getNode(2, j + c).getForwardRate()));
            }
            values[j] = next / (1.0 + node.getForwardRate()) / 80.0;
            option += lattice.getNode(0, 0).getBranchProbability(j) / (1.0 + root)
                    * 20.0 * Math.max(1.0 - values[j], 0.0);
        }

        // One node delivers and the other pays.
        assertThat(Math.min(values[0], values[1])).isLessThan(0.99);
        assertThat(Math.max(values[0], values[1])).isGreaterThan(1.0);
        assertThat(lattice(bond, 0.05, 0.3, OptionConventions.ALL_OPTIMAL,
                new EmbeddedDeliveryOption(List.of(FIRST))))
                .isCloseTo(lattice(bond, 0.05, 0.3, OptionConventions.ALL_OPTIMAL) - option, within(TOLERANCE));
    }

    /// 100 outstanding, 3 of interest, 20 repayable at par, and the rest worth 0.98 a unit on the date. The issuer
    /// delivers, 3 + 0.98 x 100 = 101 in all, unless a call at 97 pays 97 + 3 for everything. A delivery taken after
    /// the call would leave 99.6.
    @ParameterizedTest(name = "callable at {0}")
    @CsvSource({"100, 101.0", "97, 100.0"})
    @DisplayName("a call on the date replaces the repayment and its delivery together")
    void deliveryBeforeTheCall(final double callPrice, final double value) {
        final FixedRate three = new FixedRate(0.03, COUPON.getBasis());
        final CashflowSchedule bond = CashflowSchedule.of(List.of(new FixedCoupon(three, SETTLE, FIRST),
                new PartialPrincipalPayment(FIRST, 20.0), new FullPrincipalPayment(SECOND, 98.0 * 1.04, 100.0)), 100.0);
        final EmbeddedOption call = new EmbeddedFullCallOption(callPrice, new EuropeanOptionStyle(FIRST, 0), false);
        final EmbeddedOption delivery = new EmbeddedDeliveryOption(List.of(FIRST));

        for (final EmbeddedOption[] options : List.of(new EmbeddedOption[] {call, delivery},
                new EmbeddedOption[] {delivery, call})) {
            assertThat(1.04 * lattice(bond, 0.04, 0.0, OptionConventions.ALL_OPTIMAL, options))
                    .isCloseTo(value, within(TOLERANCE));
        }
    }

    @Test
    @DisplayName("delivery is worth nothing where the bond is above its price, or the convention is not optimal")
    void deliveryWorthNothing() {
        final CashflowSchedule bond = bond(1.0, 20.0, 30.0);
        final EmbeddedOption delivery = new EmbeddedDeliveryOption(List.of(FIRST, SECOND));

        assertThat(lattice(bond, 0.03, 0.0, OptionConventions.ALL_OPTIMAL, delivery))
                .isCloseTo(lattice(bond, 0.03, 0.0, OptionConventions.ALL_OPTIMAL), within(TOLERANCE));
        for (final OptionConvention convention : List.of(OptionConventions.ONLY_OPTIMAL_CALLS,
                OptionConventions.ALL_NEVER, OptionConventions.FIRST_CALL)) {
            assertThat(lattice(bond, 0.09, 0.2, convention, delivery)).isEqualTo(lattice(bond, 0.09, 0.2, convention));
        }
        assertThat(curve(bond, 0.09, OptionConventions.ALL_OPTIMAL, delivery))
                .isEqualTo(curve(bond, 0.09, OptionConventions.ALL_OPTIMAL));
    }

    /// 20 is due on the first date and paid 90 days of 30/360 later, so at 4% it costs 20/1.04^0.25 = 19.805 on the
    /// date. The rest is worth 0.995 a unit, by which 20 is 19.9. That is less than 20 and more than the cash costs, so
    /// the issuer pays.
    @Test
    @DisplayName("a payment made later is discounted to its date before it is compared")
    void deliveryAgainstALaterPayment() {
        final CashflowSchedule bond = CashflowSchedule.of(List.of(
                new PartialPrincipalPayment(LocalDate.of(2026, 4, 15), FIRST, 20.0, 20.0),
                new FullPrincipalPayment(SECOND, 99.5 * 1.04, 100.0)), 100.0);

        assertThat(1.04 * lattice(bond, 0.04, 0.0, OptionConventions.ALL_OPTIMAL,
                new EmbeddedDeliveryOption(List.of(FIRST))))
                .isCloseTo(20.0 / Math.pow(1.04, 0.25) + 0.995 * 80.0, within(TOLERANCE));
        // Worth 0.98 a unit, it is delivered.
        final CashflowSchedule cheaper = CashflowSchedule.of(List.of(bond.get(0),
                new FullPrincipalPayment(SECOND, 98.0 * 1.04, 100.0)), 100.0);
        assertThat(1.04 * lattice(cheaper, 0.04, 0.0, OptionConventions.ALL_OPTIMAL,
                new EmbeddedDeliveryOption(List.of(FIRST)))).isCloseTo(98.0, within(TOLERANCE));
    }

    /// 1.1 less 1.0 and 0.1 leaves a little by rounding, and no bond to deliver.
    @Test
    @DisplayName("a delivery on the date that repays the last of the notional is worth nothing")
    void nothingLeftToDeliver() {
        final CashflowSchedule bond = CashflowSchedule.of(List.of(new PartialPrincipalPayment(FIRST, 1.0),
                new PartialPrincipalPayment(SECOND, 0.1)), 1.1);

        assertThat(1.1 - 1.0 - 0.1).isPositive();
        assertThat(lattice(bond, 0.09, 0.2, OptionConventions.ALL_OPTIMAL, new EmbeddedDeliveryOption(List.of(SECOND))))
                .isEqualTo(lattice(bond, 0.09, 0.2, OptionConventions.ALL_OPTIMAL));
    }

    /// The two nodes of the first date are those of the test by hand: one delivers and the other pays.
    @Test
    @DisplayName("the derivatives in the OAS are those of the values")
    void derivatives() {
        final CashflowSchedule bond = bond(1.0, 20.0);
        final List<EmbeddedOption> options = List.of(new EmbeddedDeliveryOption(List.of(FIRST)));
        final RateLattice lattice = CashflowOASCalculations.lattice(bond, SETTLE, SETTLE, options,
                OptionConventions.ALL_OPTIMAL, Scenario.empty(), flat(0.05), new ConstantFactorPath<>(0.3));
        final CashflowOASCalculations.LatticeWalk walk = CashflowOASCalculations.walk(bond, SETTLE, SETTLE, lattice,
                options, OptionConventions.ALL_OPTIMAL, Scenario.empty());
        final DerivativeStructure value = walk.presentValue(new DSFactory(1, 2).variable(0, 0.0));
        final double h = 1e-3;
        final double up = walk.presentValue(h);
        final double middle = walk.presentValue(0.0);
        final double down = walk.presentValue(-h);

        // The difference quotients are off by about h^2 of the next even derivatives.
        assertThat(value.getValue()).isCloseTo(middle, within(TOLERANCE));
        assertThat(value.getPartialDerivative(1)).isCloseTo((up - down) / (2.0 * h), within(1e-2));
        assertThat(value.getPartialDerivative(2)).isCloseTo((up - 2.0 * middle + down) / (h * h), within(1e-1));
    }

    /// 20 on the first date and 30 on the second, at 9% and no volatility. The last 50 is worth 52.5/1.09 the year
    /// before, and that is what each unit repaid on the second date costs.
    @Test
    @DisplayName("a delivery on each of two dates, the later one in the value of the earlier")
    void twoDeliveries() {
        final double second = 52.5 / 1.09 / 50.0;
        final double first = (80.0 * second + 4.0) / 1.09 / 80.0;

        assertThat(lattice(bond(1.0, 20.0, 30.0), 0.09, 0.0, OptionConventions.ALL_OPTIMAL,
                new EmbeddedDeliveryOption(List.of(FIRST, SECOND))))
                .isCloseTo((100.0 * first + 5.0) / 1.09, within(TOLERANCE));
        // On the first date alone, the second repayment is at par.
        final double alone = (30.0 + 52.5 / 1.09 + 4.0) / 1.09 / 80.0;
        assertThat(lattice(bond(1.0, 20.0, 30.0), 0.09, 0.0, OptionConventions.ALL_OPTIMAL,
                new EmbeddedDeliveryOption(List.of(FIRST)))).isCloseTo((100.0 * alone + 5.0) / 1.09,
                        within(TOLERANCE));
    }

    /// Of 100, 5 is due and 0.05 of the 95 it leaves is redeemed beside it: 9.75, and 90.25 is left.
    @Test
    @DisplayName("an extra payment is a fraction of what the scheduled one leaves")
    void extraPayment() {
        final CashflowSchedule bond = bond(1.0, 5.0);
        final CashflowSchedule both = bond(1.0, 9.75);
        final EmbeddedOption extra = new EmbeddedSinkingOption(List.of(FIRST), List.of(0.05), List.of(100.0));
        final OptionConvention always = extra(ExerciseStrategy.ALWAYS_PROPORTIONAL);

        assertThat(curve(bond, 0.03, always, extra)).isCloseTo(curve(both, 0.03, always), within(TOLERANCE));
        assertThat(lattice(bond, 0.03, 0.2, always, extra)).isCloseTo(lattice(both, 0.03, 0.2, always),
                within(TOLERANCE));
        // By default the convention's portion is none of the holder's bonds.
        assertThat(curve(bond, 0.03, extra(ExerciseStrategy.ALWAYS), extra)).isEqualTo(curve(bond, 0.03, always));
    }

    /// Every bond left is redeemed on the first date, by a fraction of 1 or by a strategy that takes the holder's whole
    /// position, as by a call of the bond at the same price. The date is in the final period, whose basis is another.
    @ParameterizedTest(name = "{0} of what is left, {1}, at a scale of {2}")
    @CsvSource({"1.0, ALWAYS_PROPORTIONAL, 1.0", "0.1, ALWAYS_FULL, 1.0",
            "1.0, ALWAYS_PROPORTIONAL, 0.3333333333333333", "0.1, ALWAYS_FULL, 0.7", "0.1, ALWAYS_FULL, 0.1"})
    @DisplayName("an extra payment of all that is left is the redemption that the walk reports")
    void extraPaymentOfEverything(final double fraction, final ExerciseStrategy strategy, final double scale) {
        final var redeemed = analysis(strategy, scale,
                new EmbeddedSinkingOption(List.of(FIRST), List.of(fraction), List.of(102.0)));
        final var called = analysis(ExerciseStrategy.ALWAYS, scale,
                new EmbeddedFullCallOption(102.0, new EuropeanOptionStyle(FIRST, 0), false));

        // 107 a year from settlement, at a yield of 4% compounded twice a year.
        assertThat(redeemed.getPresentValue()).isCloseTo(107.0 / (1.02 * 1.02), within(TOLERANCE));
        assertThat(redeemed.getPresentValue()).isCloseTo(called.getPresentValue(), within(TOLERANCE));
        assertThat(redeemed.getRedemptionDate()).isEqualTo(FIRST);
        assertThat(redeemed.getRedemptionPrice()).isCloseTo(102.0, within(TOLERANCE));
        assertThat(redeemed.getAverageLife()).isCloseTo(1.0, within(TOLERANCE));

        final var part = analysis(ExerciseStrategy.ALWAYS_PROPORTIONAL, scale,
                new EmbeddedSinkingOption(List.of(FIRST), List.of(0.5), List.of(102.0)));
        assertThat(part.getRedemptionDate()).isEqualTo(MATURITY);
        assertThat(part.getRedemptionPrice()).isCloseTo(100.0, within(TOLERANCE));
        assertThat(part.getAverageLife()).isCloseTo(2.0, within(TOLERANCE));
    }

    private static CashflowPresentValueCalculations.PVAnalysis<Double> analysis(final ExerciseStrategy strategy,
            final double scale, final EmbeddedOption option) {
        final OptionConvention convention = OptionConvention.builder().setDefaultStrategy(strategy).build();
        final CompiledCashflows walk = CompiledCashflows.compile(bond(1.0), SETTLE, SETTLE, List.of(option), convention,
                Scenario.empty(), Cashflow::getDate, List.of(SETTLE, FIRST, SECOND, MATURITY),
                DayCounts.THIRTY_360_ISDA, MarketConvention.FinalPeriodStart.LAST_REGULAR_DATE, date -> 1.0, scale);
        final InterestRateBasis semiannual = new InterestRateBasis(DayCounts.THIRTY_360_ISDA,
                CompoundingMethod.PERIODIC, Frequency.SEMIANNUAL);
        return walk.analysis(walk.yieldDiscounting(ANNUAL, semiannual), 0.04);
    }

    @Test
    @DisplayName("an optimal extra payment is made where the bond is worth more than its date's price")
    void optimalExtraPayment() {
        final CashflowSchedule bond = bond(1.0);
        final OptionConvention optimal = extra(ExerciseStrategy.OPTIMAL_PROPORTIONAL);
        // At 3% the bond is worth 103.8 on the first date and 101.9 on the second: only the second's price is below.
        final EmbeddedOption extra = new EmbeddedSinkingOption(List.of(FIRST, SECOND), List.of(0.5, 0.25),
                List.of(104.0, 101.0));
        final double second = 0.75 * 105.0 / 1.03 + 0.25 * 101.0 + 5.0;
        final double worked = (second / 1.03 + 5.0) / 1.03;

        assertThat(curve(bond, 0.03, optimal, extra)).isCloseTo(worked, within(TOLERANCE));
        assertThat(lattice(bond, 0.03, 0.0, optimal, extra)).isCloseTo(worked, within(TOLERANCE));
        assertThat(curve(bond, 0.07, optimal, extra)).isEqualTo(curve(bond, 0.07, optimal));
    }

    @ParameterizedTest
    @EnumSource(value = ExerciseStrategy.class, names = {"OPTIMAL_PROPORTIONAL", "ALWAYS_PROPORTIONAL"})
    @DisplayName("a bond of negative notional is minus its mirror, with either option")
    void negativeNotional(final ExerciseStrategy strategy) {
        final EmbeddedOption delivery = new EmbeddedDeliveryOption(List.of(FIRST, SECOND));
        final EmbeddedOption extra = new EmbeddedSinkingOption(List.of(FIRST, SECOND), List.of(0.1, 0.2),
                List.of(100.0, 100.0));
        for (final double rate : new double[] {0.03, 0.05, 0.08}) {
            for (final EmbeddedOption option : List.of(delivery, extra)) {
                assertThat(lattice(bond(-1.0, 20.0, 30.0), rate, 0.3, extra(strategy), option)).isCloseTo(
                        -lattice(bond(1.0, 20.0, 30.0), rate, 0.3, extra(strategy), option), within(TOLERANCE));
            }
        }
    }

    /// Both at once at 9%: the extra 0.1 of the 80 left makes 28 retired. The share 0.1 of the 100 is paid at par, and
    /// the 18 left of the scheduled payment is met by delivery.
    @Test
    @DisplayName("a forced extra payment is at its price, and delivery applies to the rest")
    void bothOptions() {
        final double rest = (84.0 / 1.09 + 4.0) / 1.09 / 80.0;
        final double share = 0.1;
        final double onFirst = (1.0 - share) * 100.0 * rest + share * 100.0 + 5.0;

        assertThat(lattice(bond(1.0, 20.0), 0.09, 0.0, extra(ExerciseStrategy.ALWAYS_PROPORTIONAL),
                new EmbeddedDeliveryOption(List.of(FIRST)),
                new EmbeddedSinkingOption(List.of(FIRST), List.of(0.1), List.of(100.0))))
                .isCloseTo(onFirst / 1.09, within(TOLERANCE));
    }
}
