package com.soliscode.quant.calc;

import java.time.LocalDate;

import org.jetbrains.annotations.NotNull;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.CashflowSchedule;
import com.soliscode.quant.cashflows.FixedInterestPayment;
import com.soliscode.quant.cashflows.FloatingInterestPayment;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.collection.series.ArraySeries;
import com.soliscode.quant.model.RatePath;
import com.soliscode.quant.model.Scenario;

/// This utility class contains non-valuation calculations based upon the instrument cashflows.
///
/// @author evanbergstrom
/// @since 1.0.0
public final class CashflowCalculations {

    private CashflowCalculations() {
    }

    /// Calculates the accrued interest at the settlement date based upon the current coupon period in
    /// the cashflow schedule. This calculation only handles fixed interest payments.
    ///
    /// @param cashflows   The cashflows for the instrument.
    /// @param settleDate  The settlement date to compute the accrued interest for.
    /// @return The accrued interest at the settlement date.
    /// @throws NullPointerException if any of the parameters are `null`.
    /// @see FixedInterestPayment
    /// @complexity _linear time_ based on the number of cashflows.
    public static double accruedFixedInterest(final @NotNull CashflowSchedule cashflows,
                                              final @NotNull LocalDate settleDate) {
        return cashflows.stream()
                .select(FixedInterestPayment.class)
                .filter(cp -> cp.isInPeriod(settleDate))
                .map(cp -> {
                    final double notionalAtAccrualStart = remainingNotional(cashflows, cp.getAccrualStartDate(),
                        Scenario.empty());
                    return cp.accruedInterest(settleDate, notionalAtAccrualStart);
                })
                .reduce(Double::sum)
                .orElse(0.0);
    }

    /// Calculates the accrued interest at the settlement date based upon the current coupon period in
    /// the cashflow schedule. This calculation only handles floating interest payments.
    ///
    /// @param cashflows          The cashflows for the instrument.
    /// @param settleDate         The settlement date to compute the accrued interest for.
    /// @param benchmarkRatePath  The benchmark rate that the coupons float on.
    /// @return The accrued interest at the settlement date.
    /// @throws NullPointerException if any of the parameters are `null`.
    /// @see FloatingInterestPayment
    /// @complexity _linear time_ based on the number of cashflows.
    public static double accrueFloatingInterest(final @NotNull CashflowSchedule cashflows,
                                                final @NotNull LocalDate settleDate,
                                                final @NotNull RatePath benchmarkRatePath) {
        return cashflows.stream()
                .select(FloatingInterestPayment.class)
                .filter(cp -> cp.isInPeriod(settleDate))
                .map(cp -> {
                    final double notionalAtAccrualStart = remainingNotional(cashflows, cp.getAccrualStartDate(),
                            Scenario.empty());
                    return cp.accruedInterest(settleDate, benchmarkRatePath, notionalAtAccrualStart);
                })
                .reduce(Double::sum)
                .orElse(0.0);
    }

    /// Calculates the accrued interest at the settlement date based upon the current coupon period in
    /// the cashflow schedule. This calculation works for any interest payments. A market scenario must be provided
    /// to calculate floating or indexed cashflows.
    ///
    /// @param cashflows          The cashflows for the instrument.
    /// @param settleDate         The settlement date to compute the accrued interest for.
    /// @param scenario           The market scenario to use.
    /// @throws NullPointerException if any of the parameters are `null`.
    /// @return The accrued interest at the settlement date.
    /// @complexity _linear time_ based on the number of cashflows.
    public static double accruedInterest(final @NotNull CashflowSchedule cashflows, final @NotNull LocalDate settleDate,
                                         final @NotNull Scenario scenario) {
        return cashflows.stream()
                .select(InterestPayment.class)
                .filter(cp -> cp.isInPeriod(settleDate))
                .map(cp -> {
                    final double notionalAtAccrualStart = remainingNotional(cashflows, cp.getAccrualStartDate(),
                            scenario);
                    return cp.accruedInterest(scenario, settleDate, notionalAtAccrualStart);
                })
                .reduce(Double::sum)
                .orElse(0.0);
    }

    /// Calculates the current notional amount based upon the origin notional for the instrument and any
    /// principal payments that have been made prior to or on the settlement date.
    ///
    /// @param cashflows   The cashflows for the instrument.
    /// @param settleDate  The settlement date to compute the notional amount for.
    /// @param scenario    The market scenario to use.
    /// @throws NullPointerException if any of the parameters are `null`.
    /// @return The notional amount at settle.
    /// @complexity _linear time_ based on the number of cashflows.
    public static double remainingNotional(final @NotNull CashflowSchedule cashflows,
                                           final @NotNull LocalDate settleDate,
                                           final @NotNull Scenario scenario) {

        double remainingNotional = cashflows.getOriginalNotional();
        for (final Cashflow cf : cashflows) {
            if (cf.isPrincipal() && cf.getDate().isBefore(settleDate)) {
                final double principalAmount = cf.getNotionalAmount(scenario, remainingNotional);
                remainingNotional -= principalAmount;
            }
        }
        return remainingNotional;
    }

    static ArraySeries<LocalDate, Double> remainingNotionalPath(final @NotNull CashflowSchedule remainingCashflows,
                                                                final @NotNull LocalDate settleDate,
                                                                final @NotNull Scenario scenario) {
        final ArraySeries<LocalDate, Double> notionalSeries = new ArraySeries<>();
        double notional = remainingCashflows.getOriginalNotional();
        notionalSeries.add(settleDate, notional);
        for (final Cashflow cf : remainingCashflows) {
            if (cf.isPrincipal()) {
                notional -= cf.getNotionalAmount(scenario, notional);
                notionalSeries.add(cf.getDate(), notional);
            }
        }
        return notionalSeries;
    }

    /// Calculates the total amount of interest payments over the lifetime of the instrument. This method does not
    /// consider the potential exercise of any options.
    ///
    /// @param cashflows  The cashflows for the instrument.
    /// @param scenario    The market scenario to use.
    /// @return The total interest amount.
    /// @complexity _linear time_ based on the number of cashflows.
    public static double totalInterestPayment(final @NotNull CashflowSchedule cashflows,
                                              final @NotNull Scenario scenario) {

        double totalInterest = 0.0;
        double remainingNotional = cashflows.getOriginalNotional();
        for (final Cashflow cf : cashflows) {
            if (cf.isPrincipal()) {
                final double cfNotionalAmount = cf.getNotionalAmount(scenario, remainingNotional);
                remainingNotional -= cfNotionalAmount;
            } else if (cf.isInterest()) {
                final double cfCashAmount = cf.getCashAmount(scenario, remainingNotional);
                totalInterest += cfCashAmount;
            }
        }
        return totalInterest;
    }

}
