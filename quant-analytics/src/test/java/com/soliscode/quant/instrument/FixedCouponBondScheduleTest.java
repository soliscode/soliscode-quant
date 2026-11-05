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
package com.soliscode.quant.instrument;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.cashflows.Cashflow;
import com.soliscode.quant.cashflows.InterestPayment;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.model.Scenario;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.time.calendar.Calendars;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

/// The coupon dates of fixed-coupon bonds: the roll and business-day conventions applied to the dates, explicit
/// regular dates, and the payment of coupons and principal on business days.
@DisplayName("FixedCouponBond's schedule")
class FixedCouponBondScheduleTest {

    private static List<InterestPayment> coupons(final Bond bond) {
        return bond.getCashflows().stream()
            .filter(InterestPayment.class::isInstance).map(InterestPayment.class::cast).toList();
    }

    /// A bond on the terms of the 5-year Treasury note V-2030, CUSIP 91282CMQ1 (Treasury offering announcement,
    /// February 20, 2025): dated February 28, 2025, maturing February 28, 2030, "Interest Payment Dates: Last calendar
    /// day of August and February". The rate here is 4%.
    private static FixedCouponBond v2030() {
        return FixedCouponBond.builder()
            .setMarket(Markets.US_TREASURY_BOND_MARKET)
            .setFirstSettleDate(LocalDate.of(2025, 2, 28))
            .setMaturityDate(LocalDate.of(2030, 2, 28))
            .setAnnualRate(0.04)
            .build();
    }

    @Test
    @DisplayName("a Treasury note maturing at a month end accrues to the last calendar day of each month")
    void testTreasuryMonthEndAccrual() {
        assertThat(coupons(v2030())).extracting(InterestPayment::getAccrualEndDate).containsExactly(
            LocalDate.of(2025, 8, 31), LocalDate.of(2026, 2, 28), LocalDate.of(2026, 8, 31), LocalDate.of(2027, 2, 28),
            LocalDate.of(2027, 8, 31), LocalDate.of(2028, 2, 29), LocalDate.of(2028, 8, 31), LocalDate.of(2029, 2, 28),
            LocalDate.of(2029, 8, 31), LocalDate.of(2030, 2, 28));
    }

    /// 31 CFR 356.30(a): a payment date that is not a business day is paid "on the next business day", "without
    /// additional interest". 31 August 2025 is a Sunday and 1 September Labor Day; 28 February 2026 is a Saturday and
    /// 28 February 2027 a Sunday.
    @Test
    @DisplayName("a Treasury note's coupons are paid on the next business day")
    void testTreasuryPaymentDates() {
        assertThat(coupons(v2030())).extracting(Cashflow::getDate).containsExactly(
            LocalDate.of(2025, 9, 2), LocalDate.of(2026, 3, 2), LocalDate.of(2026, 8, 31), LocalDate.of(2027, 3, 1),
            LocalDate.of(2027, 8, 31), LocalDate.of(2028, 2, 29), LocalDate.of(2028, 8, 31), LocalDate.of(2029, 2, 28),
            LocalDate.of(2029, 8, 31), LocalDate.of(2030, 2, 28));
        // A regular coupon pays half the annual rate, however late (31 CFR 356.30(a)).
        assertEquals(2.0, coupons(v2030()).getFirst().getCashAmount(Scenario.empty(), 100.0), 1e-12);
    }

    /// Settling on 2 September 2025, when the 31 August coupon is paid, the buyer gets no part of it: it is owed to
    /// the holder on 31 August. Interest accrues to the buyer from 31 August, 2 of the 181 days to 28 February 2026
    /// (31 CFR Part 356, Appendix B, Section I.D.2: days accrued over the days in the full half-year).
    @Test
    @DisplayName("settling on the day a late coupon is paid, the coupon is not owed and the next one accrues")
    void testSettlingOnTheLatePaymentDate() {
        FixedCouponBond bond = v2030();
        LocalDate settle = LocalDate.of(2025, 9, 2);

        assertEquals(100.0 * 0.02 * 2 / 181, bond.accruedInterest(settle, Scenario.empty()), 1e-12);
        assertEquals(LocalDate.of(2026, 3, 2), bond.getCashflows().remaining(settle, Scenario.empty()).getFirst()
            .getDate());
    }

    /// 31 CFR 356.30(a) moves a payment only from "a Saturday, Sunday, or other day on which the Federal Reserve
    /// System is not open for business". Good Friday, 15 April 2022, is not a Federal Reserve holiday (the Federal
    /// Reserve Banks close on the federal holidays only), though SIFMA closes the bond market, so a Treasury coupon
    /// due that day is paid that day. Saturday 15 October 2022 is paid on Monday the 17th.
    @Test
    @DisplayName("a Treasury coupon due on Good Friday is paid that day, by the Federal Reserve's calendar")
    void testTreasuryGoodFriday() {
        FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(Markets.US_TREASURY_BOND_MARKET)
            .setFirstSettleDate(LocalDate.of(2021, 10, 15))
            .setMaturityDate(LocalDate.of(2023, 4, 15))
            .setAnnualRate(0.04)
            .build();

        assertThat(Calendars.SIFMA_US.isBusinessDay(LocalDate.of(2022, 4, 15))).isFalse();
        assertEquals(Calendars.SIFMA_US, bond.getCalendar());
        assertThat(coupons(bond)).extracting(Cashflow::getDate).containsExactly(
            LocalDate.of(2022, 4, 15), LocalDate.of(2022, 10, 17), LocalDate.of(2023, 4, 17));
        assertEquals(LocalDate.of(2023, 4, 17), bond.getCashflows().getLast().getDate());
    }

    /// A market made from the Treasury market keeps its payment calendar, so the Good Friday coupon above is still
    /// paid that day.
    @Test
    @DisplayName("a Treasury coupon due on Good Friday is paid that day on a market made from the Treasury market")
    void testTreasuryGoodFridayOnACopiedMarket() {
        FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(Markets.US_TREASURY_BOND_MARKET.withCallNoticeDays(30))
            .setFirstSettleDate(LocalDate.of(2021, 10, 15))
            .setMaturityDate(LocalDate.of(2023, 4, 15))
            .setAnnualRate(0.04)
            .build();

        assertEquals(LocalDate.of(2022, 4, 15), coupons(bond).getFirst().getDate());
    }

    /// A bond given its own calendar is paid on that calendar's business days: on a weekends-only calendar, Sunday 31
    /// August 2025 is paid on Monday 1 September, Labor Day.
    @Test
    @DisplayName("a bond with its own calendar is paid on that calendar's business days")
    void testOwnCalendar() {
        FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(Markets.US_TREASURY_BOND_MARKET)
            .setHolidayCalendar(Calendars.WEEKENDS_ONLY)
            .setFirstSettleDate(LocalDate.of(2025, 2, 28))
            .setMaturityDate(LocalDate.of(2030, 2, 28))
            .setAnnualRate(0.04)
            .build();

        assertEquals(LocalDate.of(2025, 9, 1), coupons(bond).getFirst().getDate());
    }

    /// 31 CFR 356.30(a) applies to "any principal or interest payment date": a note maturing on Saturday 31 May 2031
    /// repays its principal, with its last coupon, on Monday 2 June 2031.
    @Test
    @DisplayName("principal due on a non-business day is paid on the next business day")
    void testPrincipalOnBusinessDay() {
        FixedCouponBond bond = FixedCouponBond.builder()
            .setMarket(Markets.US_TREASURY_BOND_MARKET)
            .setFirstSettleDate(LocalDate.of(2026, 6, 1))
            .setMaturityDate(LocalDate.of(2031, 5, 31))
            .setAnnualRate(0.04)
            .build();

        Cashflow last = bond.getCashflows().getLast();
        assertThat(last.isFinalRedemption()).isTrue();
        assertEquals(LocalDate.of(2031, 6, 2), last.getDate());
        assertEquals(LocalDate.of(2031, 6, 2), coupons(bond).getLast().getDate());
        assertEquals(LocalDate.of(2031, 5, 31), coupons(bond).getLast().getAccrualEndDate());
    }

    /// Worked by hand: with a last regular date of 15 July 2026, the semiannual regular periods run back from it to
    /// the dated date, 15 January 2025, and 15 July 2026 to 15 March 2027 is the final stub.
    @Test
    @DisplayName("the builder's last regular date sets the last regular date")
    void testLastRegularDate() {
        FixedCouponBond bond = FixedCouponBond.builder()
            .setFirstSettleDate(LocalDate.of(2025, 1, 15))
            .setMaturityDate(LocalDate.of(2027, 3, 15))
            .setLastRegularDate(LocalDate.of(2026, 7, 15))
            .setAnnualRate(0.05)
            .build();

        assertEquals(Optional.of(LocalDate.of(2026, 7, 15)), bond.getLastRegularDate());
        assertEquals(Optional.empty(), bond.getFirstRegularDate());
        assertThat(coupons(bond)).extracting(InterestPayment::getAccrualStartDate).containsExactly(
            LocalDate.of(2025, 1, 15), LocalDate.of(2025, 7, 15), LocalDate.of(2026, 1, 15), LocalDate.of(2026, 7, 15));
        assertEquals(LocalDate.of(2027, 3, 15), coupons(bond).getLast().getAccrualEndDate());
    }

    /// Worked by hand: a first regular date of 15 May 2025 makes 1 March to 15 May 2025 the initial stub; the
    /// regular periods run semiannually from it to the maturity date.
    @Test
    @DisplayName("the builder's first regular date sets the first regular date")
    void testFirstRegularDate() {
        FixedCouponBond bond = FixedCouponBond.builder()
            .setFirstSettleDate(LocalDate.of(2025, 3, 1))
            .setMaturityDate(LocalDate.of(2026, 11, 15))
            .setFirstRegularDate(LocalDate.of(2025, 5, 15))
            .setAnnualRate(0.05)
            .build();

        assertEquals(Optional.of(LocalDate.of(2025, 5, 15)), bond.getFirstRegularDate());
        assertThat(coupons(bond)).extracting(InterestPayment::getAccrualEndDate).containsExactly(
            LocalDate.of(2025, 5, 15), LocalDate.of(2025, 11, 15), LocalDate.of(2026, 5, 15),
            LocalDate.of(2026, 11, 15));
    }

    @Test
    @DisplayName("every bond market defaults to the one default roll convention")
    void testMarketDefaults() {
        assertEquals(RollConventions.DEFAULT, Markets.DEFAULT_BOND_MARKET.getDefaultRollConvention());
        assertEquals(RollConventions.DEFAULT, Markets.US_TREASURY_BOND_MARKET.getDefaultRollConvention());
        assertEquals(RollConventions.DEFAULT, Markets.US_MUNICIPAL_BOND_MARKET.getDefaultRollConvention());
    }
}
