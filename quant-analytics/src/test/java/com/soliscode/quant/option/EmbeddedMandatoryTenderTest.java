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
package com.soliscode.quant.option;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.option.style.EuropeanOptionStyle;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// A mandatory tender (G-15(a)(i)(A)(5)(c)(iv)(C)): a certain full redemption on its date at its price, equal only to
/// another mandatory tender. Its pricing is in `CashflowPresentValueOptionsTest`.
@DisplayName("Tests for EmbeddedMandatoryTender")
class EmbeddedMandatoryTenderTest {

    @Test
    @DisplayName("its date and price, certain, always exercised, and not defeased")
    void dateAndExercise() {
        final EmbeddedMandatoryTender tender = new EmbeddedMandatoryTender(date(2027, 4, 1), 100.0);

        assertThat(tender.getRedemptionDate()).isEqualTo(date(2027, 4, 1));
        assertThat(tender.getPrice()).isEqualTo(100.0);
        assertThat(tender.isCertain()).isTrue();
        assertThat(tender.isDefeased()).isFalse();
        assertThat(tender.isFullRedemption()).isTrue();
        assertThat(tender.isExercised(0.0, ExerciseStrategy.NEVER, 100.0, 100.0, null)).isTrue();
        assertThat(tender.getExerciseDates(date(2027, 3, 1))).containsExactly(date(2027, 4, 1));
        assertThat(tender.toString()).contains("2027-04-01");
        assertThrows(NullPointerException.class, () -> new EmbeddedMandatoryTender(null, 100.0));
    }

    @Test
    @DisplayName("equality is symmetric with a full call and a pre-refunding on the same date and price")
    void equality() {
        final EmbeddedMandatoryTender tender = new EmbeddedMandatoryTender(date(2027, 4, 1), 100.0);
        final EmbeddedFullCallOption call = new EmbeddedFullCallOption(100.0,
                new EuropeanOptionStyle(date(2027, 4, 1), 0), false);
        final EmbeddedPrerefunding prerefunding = new EmbeddedPrerefunding(date(2027, 4, 1), 100.0);

        assertThat(tender).isEqualTo(new EmbeddedMandatoryTender(date(2027, 4, 1), 100.0));
        assertThat(tender.hashCode()).isEqualTo(new EmbeddedMandatoryTender(date(2027, 4, 1), 100.0).hashCode());
        assertThat(tender).isNotEqualTo(call);
        assertThat(call).isNotEqualTo(tender);
        assertThat(tender).isNotEqualTo(prerefunding);
        assertThat(prerefunding).isNotEqualTo(tender);
        assertThat(call.isCertain()).isFalse();
        assertThat(prerefunding.isCertain()).isTrue();
    }
}
