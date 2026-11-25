/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.model.Scenario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/// The bumps (F-001 requirements R-25, D-4; design section 21.2): the defaults the user decided, the builder's
/// refusals, and the context's setting.
@DisplayName("The bumps")
class BumpsTest {

    @Test
    @DisplayName("the defaults are D-4's: 25bp, 1bp, the ten key tenors and 0.01 of volatility")
    void defaults() {
        final Bumps bumps = Bumps.DEFAULT;
        assertThat(bumps.getParallelShift()).isEqualTo(0.0025);
        assertThat(bumps.getDv01Shift()).isEqualTo(0.0001);
        assertThat(bumps.getKeyTenors()).containsExactly(0.25, 0.5, 1.0, 2.0, 3.0, 5.0, 7.0, 10.0, 20.0, 30.0);
        assertThat(bumps.getVolatilityShift()).isEqualTo(0.01);
        assertThat(Bumps.builder().build()).isEqualTo(bumps).hasSameHashCodeAs(bumps);
    }

    @Test
    @DisplayName("each setting is kept, the tenors copied in and out, and toBuilder copies them all")
    void settings() {
        final double[] tenors = {1.0, 5.0};
        final Bumps bumps = Bumps.builder().setParallelShift(0.001).setDv01Shift(0.0005).setKeyTenors(tenors)
                .setVolatilityShift(0.02).build();
        tenors[0] = 2.0;
        assertThat(bumps.getKeyTenors()).containsExactly(1.0, 5.0);
        bumps.getKeyTenors()[0] = 2.0;
        assertThat(bumps.getKeyTenors()).containsExactly(1.0, 5.0);
        assertThat(bumps.getParallelShift()).isEqualTo(0.001);
        assertThat(bumps.getDv01Shift()).isEqualTo(0.0005);
        assertThat(bumps.getVolatilityShift()).isEqualTo(0.02);
        assertThat(bumps.toBuilder().build()).isEqualTo(bumps);
        assertThat(bumps).isNotEqualTo(Bumps.DEFAULT);
        assertThat(bumps.toString()).contains("dv01Shift=5.0E-4");
    }

    @Test
    @DisplayName("two bumps are equal only with every setting equal")
    void equality() {
        final Bumps bumps = Bumps.DEFAULT;
        assertThat(bumps).isEqualTo(bumps).isNotEqualTo("bumps").isNotEqualTo(null)
                .isNotEqualTo(bumps.toBuilder().setParallelShift(0.001).build())
                .isNotEqualTo(bumps.toBuilder().setDv01Shift(0.0002).build())
                .isNotEqualTo(bumps.toBuilder().setKeyTenors(1.0, 2.0).build())
                .isNotEqualTo(bumps.toBuilder().setVolatilityShift(0.02).build());
    }

    @Test
    @DisplayName("each setter refuses what R-25 refuses, naming its setting")
    void refusals() {
        for (final double bad : new double[] {0.0, -0.0001, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThatIllegalArgumentException().isThrownBy(() -> Bumps.builder().setParallelShift(bad))
                    .withMessageContaining("parallelShift");
            assertThatIllegalArgumentException().isThrownBy(() -> Bumps.builder().setDv01Shift(bad))
                    .withMessageContaining("dv01Shift");
            assertThatIllegalArgumentException().isThrownBy(() -> Bumps.builder().setVolatilityShift(bad))
                    .withMessageContaining("volatilityShift");
            assertThatIllegalArgumentException().isThrownBy(() -> Bumps.builder().setKeyTenors(1.0, bad))
                    .withMessageContaining("keyTenors");
        }
        assertThatIllegalArgumentException().isThrownBy(() -> Bumps.builder().setKeyTenors())
                .withMessageContaining("keyTenors");
        assertThatIllegalArgumentException().isThrownBy(() -> Bumps.builder().setKeyTenors(2.0, 1.0))
                .withMessageContaining("keyTenors");
        assertThatIllegalArgumentException().isThrownBy(() -> Bumps.builder().setKeyTenors(1.0, 1.0))
                .withMessageContaining("keyTenors");
        assertThatNullPointerException().isThrownBy(() -> Bumps.builder().setKeyTenors((double[]) null))
                .withMessageContaining("keyTenors");
    }

    @Test
    @DisplayName("a context's bumps are the default unless set, and toBuilder and withScenario keep them")
    void context() {
        assertThat(PricingContext.builder(Scenario.empty()).build().getBumps()).isSameAs(Bumps.DEFAULT);
        final Bumps bumps = Bumps.builder().setDv01Shift(0.0002).build();
        final PricingContext context = PricingContext.builder(Scenario.empty()).setBumps(bumps).build();
        assertThat(context.getBumps()).isSameAs(bumps);
        assertThat(context.toBuilder().build().getBumps()).isSameAs(bumps);
        assertThat(context.withScenario(Scenario.empty()).getBumps()).isSameAs(bumps);
        assertThatNullPointerException().isThrownBy(() -> PricingContext.builder(Scenario.empty()).setBumps(null))
                .withMessageContaining("bumps");
    }
}
