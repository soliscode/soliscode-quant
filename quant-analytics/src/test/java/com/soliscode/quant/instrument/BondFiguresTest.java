/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.instrument;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/// F-002 requirement R-56: a bond built by [Bond.Builder] has the figures that the classes `FixedCouponBond`,
/// `ZeroCouponBond`, `InterestAtMaturityBond` and the municipal ones gave it. The figures in `bond-figures.csv` are
/// those classes', recorded before #94 removed them, when every measure of every bond here was compared with them and
/// was the same bit for bit.
@DisplayName("The figures of the bond classes that Bond replaced")
class BondFiguresTest {

    /// Per 100 of notional (R-56).
    private static final double TOLERANCE = 1e-10;

    private static final Map<String, Bond> BONDS = BondCases.bonds();

    private static final Map<String, List<List<String>>> FIGURES = figures();

    private static Map<String, List<List<String>>> figures() {
        try (InputStream in = requireNonNull(BondFiguresTest.class.getResourceAsStream("bond-figures.csv"))) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(line -> !line.startsWith("#"))
                    .map(line -> List.of(line.split(";"))).collect(Collectors.groupingBy(List::getFirst));
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Stream<String> names() {
        return BONDS.keySet().stream();
    }

    @Test
    @DisplayName("every bond has figures on three trade dates")
    void everyBondHasFigures() {
        assertThat(FIGURES.keySet()).isEqualTo(BONDS.keySet());
        assertThat(FIGURES.values()).allSatisfy(lines -> assertThat(lines).hasSize(3));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("names")
    @DisplayName("the figures are the same")
    void sameFigures(final String name) {
        final Bond bond = BONDS.get(name);
        final double notional = bond.getOriginalNotional();
        for (final List<String> line : FIGURES.get(name)) {
            final LocalDate trade = LocalDate.parse(line.get(1));
            final List<String> expected = line.subList(2, line.size());
            final List<String> actual = BondFigures.of(bond, notional, trade, BondCases.scenario(bond, trade));

            assertThat(actual).hasSameSizeAs(expected);
            for (int i = 0; i < expected.size(); i++) {
                assertFigure(name + ", " + trade + ", figure " + i, actual.get(i), expected.get(i),
                        TOLERANCE * notional / 100.0);
            }
        }
    }

    private static void assertFigure(final String what, final String actual, final String expected,
            final double tolerance) {
        if (expected.matches("-?\\d+(\\.\\d+)?(E-?\\d+)?")) {
            assertThat(Double.parseDouble(actual)).as(what).isCloseTo(Double.parseDouble(expected), within(tolerance));
        } else {
            assertThat(actual).as(what).isEqualTo(expected);
        }
    }
}
