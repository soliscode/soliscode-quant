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

/// A pre-refunding (F-006 R-23): a full call always exercised on its one date, equal only to another pre-refunding.
@DisplayName("Tests for EmbeddedPrerefunding")
class EmbeddedPrerefundingTest {

    @Test
    @DisplayName("Its date and price, always exercised, and not defeased")
    void testDateAndExercise() {
        final EmbeddedPrerefunding prerefunding = new EmbeddedPrerefunding(date(2027, 4, 1), 100.0);

        assertThat(prerefunding.getRedemptionDate()).isEqualTo(date(2027, 4, 1));
        assertThat(prerefunding.getPrice()).isEqualTo(100.0);
        assertThat(prerefunding.isDefeased()).isFalse();
        assertThat(prerefunding.isFullRedemption()).isTrue();
        assertThat(prerefunding.isExercised(0.0, null, 100.0, 100.0, null)).isTrue();
        assertThat(prerefunding.toString()).contains("2027-04-01");
    }

    @Test
    @DisplayName("Equality is symmetric with a full call on the same date and price, which it does not equal")
    void testEquality() {
        final EmbeddedPrerefunding prerefunding = new EmbeddedPrerefunding(date(2027, 4, 1), 100.0);
        final EmbeddedFullCallOption call = new EmbeddedFullCallOption(100.0,
                new EuropeanOptionStyle(date(2027, 4, 1), 0), false);

        assertThat(prerefunding).isEqualTo(new EmbeddedPrerefunding(date(2027, 4, 1), 100.0));
        assertThat(prerefunding.hashCode()).isEqualTo(new EmbeddedPrerefunding(date(2027, 4, 1), 100.0).hashCode());
        assertThat(prerefunding).isNotEqualTo(call);
        assertThat(call).isNotEqualTo(prerefunding);
        assertThat(prerefunding).isNotEqualTo(new EmbeddedPrerefunding(date(2028, 4, 1), 100.0));
    }
}
