/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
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
