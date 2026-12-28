/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.option;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.soliscode.common.core.builder.NestedAdder;

import static com.soliscode.quant.time.Dates.date;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/// An option is built into any [OptionHostBuilder], not only a bond's builder (#78), and takes its defaults from it:
/// its price from the host's original notional, its style's expiration from the host's maturity, and its style's
/// notice days from the host's default call notice days. The host here is not a bond, and each expected figure is
/// the value the host states.
@DisplayName("Tests for options built into an OptionHostBuilder")
class OptionHostBuilderTest {

    private static final LocalDate MATURITY = date(2030, 5, 1);
    private static final LocalDate FIRST_CALL = date(2025, 5, 1);

    /// A host that is not a bond, with the three values an option's builder reads.
    private static final class Host implements OptionHostBuilder {
        private final int noticeDays;
        private final List<EmbeddedOption> options = new ArrayList<>();

        Host(final int noticeDaysArg) {
            this.noticeDays = noticeDaysArg;
        }

        @Override
        public Optional<LocalDate> getMaturityDate() {
            return Optional.of(MATURITY);
        }

        @Override
        public Optional<Double> getOriginalNotional() {
            return Optional.of(102.0);
        }

        @Override
        public int getDefaultCallNoticeDays() {
            return noticeDays;
        }

        EmbeddedFullCallOption.Builder<Host> addFullCallOption() {
            return new EmbeddedFullCallOption.Builder<>(new NestedAdder<>(this, options::add));
        }
    }

    @Test
    @DisplayName("An option built into a host that is not a bond takes the host's notional, maturity and notice days")
    void optionTakesTheHostsDefaults() {
        Host host = new Host(15);

        host.addFullCallOption()
            .setAmericanOptionStyle()
                .setInitialExerciseDate(FIRST_CALL)
                .done()
            .done();

        EmbeddedFullCallOption option = (EmbeddedFullCallOption) host.options.get(0);
        assertThat(option.getPrice()).isEqualTo(102.0);
        assertThat(option.getExerciseStyle().getExpirationDate()).isEqualTo(MATURITY);
        assertThat(option.getExerciseStyle().getNoticeDays()).isEqualTo(15);
    }

    @Test
    @DisplayName("The option builder gives the host's default call notice days")
    void optionBuilderGivesTheHostsNoticeDays() {
        assertThat(new Host(15).addFullCallOption().getDefaultCallNoticeDays()).isEqualTo(15);
    }

    @Test
    @DisplayName("A style built on a host whose default notice days are negative is refused, naming noticeDays")
    void negativeNoticeDaysAreRefused() {
        Host host = new Host(-1);
        AmericanOptionStyle.Builder<EmbeddedFullCallOption.Builder<Host>> style = host.addFullCallOption()
            .setAmericanOptionStyle()
            .setInitialExerciseDate(FIRST_CALL);

        assertThatThrownBy(style::done)
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("noticeDays");
    }

    @ParameterizedTest
    @ValueSource(doubles = {-1.0, Double.NaN})
    @DisplayName("A call price that is negative or NaN is refused, naming price")
    void invalidCallPriceIsRefused(final double price) {
        EmbeddedFullCallOption.Builder<Host> option = new Host(15).addFullCallOption();

        assertThatThrownBy(() -> option.setPrice(price))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("price must be 0 or more");
    }
}
