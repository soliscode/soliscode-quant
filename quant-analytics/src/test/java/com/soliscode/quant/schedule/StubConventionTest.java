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
package com.soliscode.quant.schedule;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("StubConvention")
class StubConventionTest {

    @Test
    @DisplayName("generates initial stubs backward and final stubs forward")
    void testDirection() {
        assertThat(StubConvention.NONE.isBackward()).isTrue();
        assertThat(StubConvention.SHORT_INITIAL.isBackward()).isTrue();
        assertThat(StubConvention.LONG_INITIAL.isBackward()).isTrue();
        assertThat(StubConvention.SHORT_FINAL.isBackward()).isFalse();
        assertThat(StubConvention.LONG_FINAL.isBackward()).isFalse();
    }

    @Test
    @DisplayName("knows which stubs are long and which allow a stub")
    void testLongAndAllowed() {
        assertThat(StubConvention.LONG_INITIAL.isLong()).isTrue();
        assertThat(StubConvention.LONG_FINAL.isLong()).isTrue();
        assertThat(StubConvention.SHORT_INITIAL.isLong()).isFalse();
        assertThat(StubConvention.SHORT_FINAL.isLong()).isFalse();
        assertThat(StubConvention.NONE.allowsStub()).isFalse();
        assertThat(StubConvention.SHORT_INITIAL.allowsStub()).isTrue();
    }

    @Test
    @DisplayName("defaults to SHORT_INITIAL")
    void testDefault() {
        assertThat(StubConvention.DEFAULT).isEqualTo(StubConvention.SHORT_INITIAL);
    }
}
