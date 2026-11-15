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

package com.soliscode.quant.model.termstructure;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.common.collection.series.ParallelArraySeries;
import com.soliscode.common.collection.series.Series;
import com.soliscode.quant.instrument.FixedCouponBond;
import com.soliscode.quant.market.Markets;
import com.soliscode.quant.market.quote.Quote;
import com.soliscode.quant.rate.InterestRateBases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/// A yield term structure holds one term at each date, in ascending date order (#58).
@DisplayName("Tests for YieldTermStructure's terms")
public class YieldTermStructureTest {

    private static final LocalDate BASE = LocalDate.of(2019, 11, 1);

    private static FixedCouponBond bond(final int years) {
        return FixedCouponBond.builder().setFirstSettleDate(BASE).setMaturityDate(BASE.plusYears(years))
            .setAnnualRate(0.03).build();
    }

    @Test
    @DisplayName("the terms are in date order, whatever order they were added in")
    void termsAreInDateOrder() {
        YieldTermStructure terms = new YieldTermStructure.Builder()
            .setMarket(Markets.DEFAULT_BOND_MARKET)
            .setBaseDate(BASE)
            .addTerm(BASE.plusYears(2), bond(2), Quote.ofYield(0.03, BASE))
            .addTerm(BASE.plusYears(1), bond(1), Quote.ofYield(0.03, BASE))
            .build();
        assertThat(terms.getTerms().navigableKeySet()).containsExactly(BASE.plusYears(1), BASE.plusYears(2));
    }

    @Test
    @DisplayName("the builder refuses a second term at a date, naming the date")
    void builderRefusesASecondTermAtADate() {
        YieldTermStructure.Builder builder = new YieldTermStructure.Builder()
            .setMarket(Markets.DEFAULT_BOND_MARKET)
            .setBaseDate(BASE)
            .addTerm(BASE.plusYears(1), bond(1), Quote.ofYield(0.03, BASE));
        assertThatIllegalArgumentException()
            .isThrownBy(() -> builder.addTerm(BASE.plusYears(1), bond(1), Quote.ofYield(0.04, BASE)))
            .withMessage("date: a term was already added at " + BASE.plusYears(1));
    }

    @Test
    @DisplayName("a copy of the builder keeps its terms, and adding to the copy leaves the original alone")
    void builderCopyIsIndependent() {
        YieldTermStructure.Builder original = new YieldTermStructure.Builder()
            .setMarket(Markets.DEFAULT_BOND_MARKET)
            .setBaseDate(BASE)
            .addTerm(BASE.plusYears(2), bond(2), Quote.ofYield(0.03, BASE));
        YieldTermStructure.Builder copy = original.copy()
            .addTerm(BASE.plusYears(1), bond(1), Quote.ofYield(0.03, BASE));
        assertThat(copy.build().getTerms().navigableKeySet()).containsExactly(BASE.plusYears(1), BASE.plusYears(2));
        assertThat(original.build().getTerms().navigableKeySet()).containsExactly(BASE.plusYears(2));
    }

    @Test
    @DisplayName("a term structure refuses terms in descending date order, naming them")
    void refusesTermsInDescendingOrder() {
        Series<LocalDate, YieldTerm> terms = new ParallelArraySeries<>();
        terms.put(BASE.plusYears(1), new YieldTerm(bond(1), Quote.ofYield(0.03, BASE)));
        assertThatIllegalArgumentException()
            .isThrownBy(() -> new YieldTermStructure(BASE, terms.descendingMap(), InterestRateBases.DEFAULT))
            .withMessageStartingWith("termsArg: ");
    }
}
