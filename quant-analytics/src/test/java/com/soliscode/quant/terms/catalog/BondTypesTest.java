/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.terms.catalog;

import java.net.URI;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.FieldSource;

import com.soliscode.common.core.builder.IncompleteBuilderException;
import com.soliscode.quant.instrument.Bond;
import com.soliscode.quant.market.BondMarket;
import com.soliscode.quant.market.Rounding;
import com.soliscode.quant.market.SettlementRounding;
import com.soliscode.quant.market.catalog.Markets;
import com.soliscode.quant.schedule.RollConventions;
import com.soliscode.quant.terms.BondParts;
import com.soliscode.quant.terms.BulletPrincipal;
import com.soliscode.quant.terms.CouponSegment;
import com.soliscode.quant.terms.CouponTiming;
import com.soliscode.quant.terms.ExCouponRule;
import com.soliscode.quant.terms.Leg;
import com.soliscode.quant.terms.Quotations;
import com.soliscode.quant.terms.Side;
import com.soliscode.quant.time.adjust.DateAdjustments;
import com.soliscode.quant.time.calendar.Calendar;
import com.soliscode.quant.time.calendar.catalog.Calendars;
import com.soliscode.quant.time.daycount.DayCounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/// The types of bond, their sources, and what a bond of a type is refused for (F-002 requirements R-40 to R-45).
@DisplayName("The types of bond")
class BondTypesTest {

    static final List<BondType> TYPES = BondTypes.VALUES;

    private static final LocalDate START = LocalDate.of(2026, 1, 15);
    private static final LocalDate MATURITY = LocalDate.of(2031, 1, 15);
    private static final BondMarket MARKET = Markets.US_TREASURY_BOND_MARKET;

    private static final ExCouponRule EX_COUPON = ExCouponRule.builder()
            .setCount(7, ExCouponRule.DayKind.BUSINESS_DAYS).setAnchor(ExCouponRule.Anchor.PAYMENT_DATE)
            .setCalendar(Calendars.LONDON).setFirstWithout(ExCouponRule.FirstWithout.NEXT_DAY).build();

    private static Bond.Builder coupon(final BondType type) {
        return Bond.builder(type).setFirstSettleDate(START).setMaturityDate(MATURITY).setCouponRate(0.05);
    }

    /// The settings of a type that have no answer, or more than one: a source, no source, or an assumption.
    private static Set<TermsSetting> badlyAnswered(final BondType type) {
        final Set<TermsSetting> bad = EnumSet.noneOf(TermsSetting.class);
        for (final TermsSetting setting : TermsSetting.values()) {
            final long answers = type.getSources().stream().filter(source -> source.settings().contains(setting))
                    .count() + (type.getUnsourced().contains(setting) ? 1 : 0)
                    + (type.getAssumed().containsKey(setting) ? 1 : 0);
            final boolean asked = setting == TermsSetting.SETTLEMENT_ROUNDING
                    ? type.getMarket().getSettlementRounding().isPresent()
                    : setting.appliesTo(type.getCouponTiming());
            if (answers != (asked ? 1 : 0)) {
                bad.add(setting);
            }
        }
        return bad;
    }

    @ParameterizedTest
    @FieldSource("TYPES")
    @DisplayName("each convention of a type has a source, or is assumed, or is asked for: one of them and once")
    void everyConventionIsAnswered(final BondType type) {
        assertThat(badlyAnswered(type)).isEmpty();
        assertThat(type.getSources()).isNotEmpty();
        assertThat(type.getAssumed().values()).noneMatch(String::isBlank);
    }

    @Test
    @DisplayName("a type whose market rounds, with no source for it, fails that check")
    void roundingWithoutSource() {
        final BondMarket rounds = new BondMarket.Builder(MARKET).setSettlementRounding(
                new SettlementRounding(Rounding.halfUp(3), Rounding.NONE, Rounding.halfUp(2), 100.0)).build();
        final BondType type = BondType.builder("TEST", rounds).build();

        assertThat(badlyAnswered(type)).contains(TermsSetting.SETTLEMENT_ROUNDING);
        assertThat(badlyAnswered(BondType.builder("TEST", MARKET).build()))
                .doesNotContain(TermsSetting.SETTLEMENT_ROUNDING).contains(TermsSetting.YIELD_BASIS);
    }

    @ParameterizedTest
    @FieldSource("TYPES")
    @DisplayName("each type is found by its identifier and builds a bond of its market")
    void buildsABond(final BondType type) {
        assertThat(BondTypes.find(type.getId())).containsSame(type);
        assertThat(type).hasToString(type.getId());
        assertThat(type.getName()).startsWith("US ");
        final Bond.Builder builder = Bond.builder(type).setFirstSettleDate(START).setMaturityDate(MATURITY)
                .setOfferingYield(0.04);
        final Bond bond = switch (type.getCouponTiming()) {
            case PERIODIC -> builder.setCouponRate(0.05).build();
            case AT_MATURITY -> builder.setInterestAtMaturity(0.05).build();
            case NONE -> builder.build();
        };

        assertThat(bond.getMarket()).isSameAs(type.getMarket());
        assertThat(bond.getTerms().leg().coupons().getFirst().coupon().timing()).isEqualTo(type.getCouponTiming());
    }

    @Test
    @DisplayName("there are eight types, with an identifier each, and none is found by another")
    void find() {
        assertThat(TYPES).extracting(BondType::getId).containsExactly("US.TREASURY", "US.AGENCY", "US.CORPORATE",
                "US.MUNICIPAL", "US.MUNICIPAL_NOTE", "US.MUNICIPAL_ZERO", "US.BILL", "US.STRIPS");
        assertThat(BondTypes.find("GB.GILT")).isEmpty();
        assertThatNullPointerException().isThrownBy(() -> BondTypes.find(null)).withMessage("id");
    }

    @Test
    @DisplayName("a type with no source for a convention refuses a bond until the caller sets it")
    void unsourced() {
        final BondType type = BondType.builder("TEST", MARKET)
                .addUnsourced(TermsSetting.EX_COUPON, TermsSetting.COUPON_DAY_COUNT).build();

        assertThatIllegalArgumentException().isThrownBy(() -> coupon(type).build())
                .withMessageContaining("TEST").withMessageContaining("[COUPON_DAY_COUNT, EX_COUPON]");
        assertThatIllegalArgumentException().isThrownBy(() -> coupon(type).setExCoupon(EX_COUPON).build())
                .withMessageContaining("[COUPON_DAY_COUNT]");
        assertThat(coupon(type).setExCoupon(EX_COUPON).setCouponDayCount(DayCounts.ACTUAL_360).build().getMarket())
                .isSameAs(MARKET);
        assertThat(coupon(type).setExCoupon(Optional.empty()).setMarket(MARKET).build().getMarket())
                .isSameAs(MARKET);
    }

    /// Treasuries settle on SIFMA's calendar and are paid on the Federal Reserve's, so SIFMA's as the holiday calendar
    /// leaves the payments on the Federal Reserve's, which the type says has no source.
    @Test
    @DisplayName("a holiday calendar answers for the payment calendar only where the payments follow it")
    void holidayCalendarOfPayments() {
        final BondType type = BondType.builder("TEST", Markets.US_TREASURY_BOND_MARKET)
                .addUnsourced(TermsSetting.PAYMENT_CALENDAR).build();
        final Calendar settlement = Markets.US_TREASURY_BOND_MARKET.getDefaultCalendar();

        assertThatIllegalArgumentException().isThrownBy(() -> coupon(type).setHolidayCalendar(settlement).build())
                .withMessageContaining("[PAYMENT_CALENDAR]");
        assertThat(coupon(type).setHolidayCalendar(Calendars.LONDON).build().getCalendar())
                .isEqualTo(Calendars.LONDON);
        assertThat(coupon(type).setHolidayCalendar(settlement).setPaymentCalendar(settlement).build().getCalendar())
                .isEqualTo(settlement);
    }

    @Test
    @DisplayName("what a type sets itself does not answer for the caller")
    void defaultsAreNotAnswers() {
        final BondType type = BondType.builder("TEST", MARKET).addDefaults(settings -> settings
                .setExCoupon(EX_COUPON)).addUnsourced(TermsSetting.EX_COUPON).build();

        assertThatIllegalArgumentException().isThrownBy(() -> coupon(type).build())
                .withMessageContaining("[EX_COUPON]");
    }

    @Test
    @DisplayName("a leg given whole answers for the conventions it holds, and may pay another way than the type")
    void givenLeg() {
        final BondType type = BondType.builder("TEST", MARKET)
                .addUnsourced(TermsSetting.EX_COUPON, TermsSetting.COUPON_FREQUENCY).build();
        final Leg leg = Bond.builder().setFirstSettleDate(START).setMaturityDate(MATURITY).setOfferingYield(0.04)
                .build().getTerms().leg();

        assertThat(Bond.builder(type).setLeg(leg).build().getTerms().leg()).isEqualTo(leg);
        final BondType quoted = type.toBuilder().addUnsourced(TermsSetting.QUOTATION).build();
        assertThatIllegalArgumentException().isThrownBy(() -> Bond.builder(quoted).setLeg(leg).build())
                .withMessageContaining("[QUOTATION]");
        assertThat(Bond.builder(quoted).setLeg(leg).setQuotation(Quotations.NOMINAL).build().getTerms().leg()
                .principal()).isEqualTo(BulletPrincipal.AT_PAR);
        assertThat(leg.side()).isEqualTo(Side.RECEIVE);
        assertThat(leg.coupons()).extracting(CouponSegment::startDate).containsExactly(START);
    }

    @Test
    @DisplayName("each convention is answered by the settings that give it, and by no other")
    void answers() {
        assertAnswers(TermsSetting.COUPON_DAY_COUNT, "market", "couponDayCount", "maturityInterestDayCount");
        assertAnswers(TermsSetting.ACCRUAL_DAY_COUNT, "market", "couponDayCount", "accrualDayCount");
        assertAnswers(TermsSetting.COUPON_FREQUENCY, "market", "couponFrequency");
        assertAnswers(TermsSetting.YIELD_BASIS, "market", "yieldBasis");
        assertAnswers(TermsSetting.DATE_ADJUSTMENT, "market", "dateAdjustment");
        assertAnswers(TermsSetting.REDEMPTION_ADJUSTMENT, "redemptionAdjustment");
        assertAnswers(TermsSetting.ROLL_CONVENTION, "market", "rollConvention");
        assertAnswers(TermsSetting.PAYMENT_CALENDAR, "market", "holidayCalendar", "paymentCalendar");
        assertAnswers(TermsSetting.SETTLEMENT_LAG, "market");
        assertAnswers(TermsSetting.EX_COUPON, "exCoupon");
        assertAnswers(TermsSetting.QUOTATION, "quotation");
        assertAnswers(TermsSetting.SETTLEMENT_ROUNDING, "market");
    }

    private static void assertAnswers(final TermsSetting setting, final String... answers) {
        for (final String given : List.of("market", "couponDayCount", "maturityInterestDayCount", "accrualDayCount",
                "couponFrequency", "yieldBasis", "dateAdjustment", "redemptionAdjustment", "rollConvention",
                "holidayCalendar", "paymentCalendar", "exCoupon", "quotation", "settlementCalendar")) {
            assertThat(setting.isAnsweredBy(Set.of(given, "offeringPrice"), CouponTiming.PERIODIC))
                    .as(setting + " by " + given).isEqualTo(List.of(answers).contains(given));
        }
        assertThat(setting.isAnsweredBy(Set.of(), CouponTiming.PERIODIC)).isFalse();
    }

    @Test
    @DisplayName("only a market answers for the roll convention of a bond with no coupon")
    void rollConventionOfAZero() {
        final BondType type = BondType.builder("TEST", MARKET).setCouponTiming(CouponTiming.NONE)
                .addUnsourced(TermsSetting.ROLL_CONVENTION).build();
        final Bond.Builder zero = Bond.builder(type).setFirstSettleDate(START).setMaturityDate(MATURITY)
                .setOfferingYield(0.04);

        assertThatIllegalArgumentException().isThrownBy(
                () -> zero.copy().setRollConvention(RollConventions.END_OF_MONTH).build())
                .withMessageContaining("[ROLL_CONVENTION]");
        assertThat(zero.setMarket(MARKET).build().getMarket()).isSameAs(MARKET);
    }

    @Test
    @DisplayName("a type that makes a setting its bonds do not have is refused, naming the setting")
    void defaultsOfAnotherTiming() {
        final BondType zero = BondType.builder("TEST", MARKET).setCouponTiming(CouponTiming.NONE)
                .addDefaults(settings -> settings.setRollConvention(RollConventions.END_OF_MONTH)).build();
        final BondType coupon = BondType.builder("TEST", MARKET)
                .addDefaults(settings -> settings.setMaturityInterestDayCount(DayCounts.ACTUAL_360)).build();

        assertThatIllegalArgumentException().isThrownBy(() -> Bond.builder(zero))
                .withMessageStartingWith("rollConvention");
        assertThatIllegalArgumentException().isThrownBy(() -> Bond.builder(coupon))
                .withMessageStartingWith("maturityInterestDayCount");
    }

    @Test
    @DisplayName("a type cannot ask for what its bonds do not have, or for a rounding")
    void impossibleToAsk() {
        final BondType.Builder zero = BondType.builder("TEST", MARKET).setCouponTiming(CouponTiming.NONE);

        assertThatIllegalArgumentException().isThrownBy(
                () -> zero.copy().addUnsourced(TermsSetting.COUPON_FREQUENCY).build())
                .withMessageStartingWith("unsourced").withMessageContaining("COUPON_FREQUENCY");
        assertThatIllegalArgumentException().isThrownBy(
                () -> zero.copy().addUnsourced(TermsSetting.SETTLEMENT_ROUNDING).build())
                .withMessageContaining("SETTLEMENT_ROUNDING");
        assertThat(zero.addUnsourced(TermsSetting.YIELD_BASIS).build().getUnsourced())
                .containsExactly(TermsSetting.YIELD_BASIS);
    }

    @Test
    @DisplayName("a rate that the type's bonds need, or do not have, is asked for or refused")
    void rates() {
        final Bond.Builder treasury = Bond.builder(BondTypes.US_TREASURY).setFirstSettleDate(START)
                .setMaturityDate(MATURITY).setOfferingYield(0.04);
        final Bond.Builder note = Bond.builder(BondTypes.US_MUNICIPAL_NOTE).setFirstSettleDate(START)
                .setMaturityDate(MATURITY);

        assertThatExceptionOfType(IncompleteBuilderException.class).isThrownBy(treasury::build)
                .withMessageContaining("couponRate").withMessageContaining("US.TREASURY");
        assertThatExceptionOfType(IncompleteBuilderException.class).isThrownBy(note::build)
                .withMessageContaining("interestAtMaturity");
        assertThatIllegalArgumentException().isThrownBy(() -> note.copy().setCouponRate(0.05).build())
                .withMessageContaining("couponRate");
        assertThatIllegalArgumentException().isThrownBy(
                () -> treasury.copy().setCouponRate(0.05).setInterestAtMaturity(0.05).build())
                .withMessageContaining("interestAtMaturity");
        assertThatIllegalArgumentException().isThrownBy(() -> Bond.builder(BondTypes.US_STRIPS)
                .setFirstSettleDate(START).setMaturityDate(MATURITY).setCouponRate(0.05).build())
                .withMessageContaining("couponRate");
    }

    @Test
    @DisplayName("a type keeps its parts in a builder made from it, and in the builder's copy")
    void toBuilder() {
        final Source source = new Source("A rule", "An issuer", Optional.of(URI.create("https://example.com")),
                START, Set.of(TermsSetting.YIELD_BASIS));
        final BondType type = BondType.builder("TEST", MARKET).setName("A test's").setCouponTiming(
                CouponTiming.PERIODIC).addDefaults(settings -> settings.setExCoupon(EX_COUPON))
                .addSource(source).addUnsourced(TermsSetting.QUOTATION)
                .addAssumed("It is a test.", TermsSetting.ROLL_CONVENTION).build();

        for (final BondType same : List.of(type, type.toBuilder().build(), type.toBuilder().copy().build())) {
            assertThat(same.getId()).isEqualTo("TEST");
            assertThat(same.getName()).isEqualTo("A test's");
            assertThat(same.getMarket()).isSameAs(MARKET);
            assertThat(same.getCouponTiming()).isEqualTo(CouponTiming.PERIODIC);
            assertThat(same.getSources()).containsExactly(source);
            assertThat(same.getUnsourced()).containsExactly(TermsSetting.QUOTATION);
            assertThat(same.getAssumed()).containsOnlyKeys(TermsSetting.ROLL_CONVENTION);
            assertThat(BondParts.schedule(coupon(same).setQuotation(Quotations.NOMINAL).build()).exCoupon())
                    .contains(EX_COUPON);
        }
        assertThat(BondType.builder("TEST", MARKET).build().getName()).isEqualTo("TEST");
    }

    @Test
    @DisplayName("a bond's own setting wins over its type's, which wins over its market's")
    void orderOfSettings() {
        final BondType type = BondType.builder("TEST", MARKET).addDefaults(settings -> settings
                .setDateAdjustment(DateAdjustments.PRECEDING)).build();

        assertThat(BondParts.schedule(coupon(type).build()).couponAdjustment()).isEqualTo(DateAdjustments.PRECEDING);
        assertThat(BondParts.schedule(coupon(type).setDateAdjustment(DateAdjustments.NONE).build())
                .couponAdjustment()).isEqualTo(DateAdjustments.NONE);
        assertThat(BondParts.schedule(coupon(type).setMarket(MARKET).build()).couponAdjustment())
                .isEqualTo(MARKET.getDefaultDateAdjustment());
    }

    @Test
    @DisplayName("a setting of a coupon is refused for a type that pays none, and does not ask for a coupon's rate")
    void couponSettingsOfAZero() {
        final Bond.Builder bill = Bond.builder(BondTypes.US_BILL).setFirstSettleDate(START)
                .setMaturityDate(LocalDate.of(2026, 7, 16)).setOfferingYield(0.03);

        assertThatIllegalArgumentException().isThrownBy(() -> bill.copy().setCouponDayCount(DayCounts.ACTUAL_360)
                .build()).withMessageStartingWith("couponDayCount cannot be set");
        assertThatIllegalArgumentException().isThrownBy(() -> bill.copy()
                .setMaturityInterestDayCount(DayCounts.ACTUAL_360).build())
                .withMessageStartingWith("maturityInterestDayCount cannot be set");
        assertThat(bill.build().toBuilder().build().getTerms()).isEqualTo(bill.build().getTerms());
    }
}
