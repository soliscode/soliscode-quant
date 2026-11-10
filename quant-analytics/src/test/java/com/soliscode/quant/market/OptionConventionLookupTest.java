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
package com.soliscode.quant.market;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.option.EmbeddedCallOption;
import com.soliscode.quant.option.EmbeddedFullCallOption;
import com.soliscode.quant.option.EmbeddedMandatoryTender;
import com.soliscode.quant.option.EmbeddedOption;
import com.soliscode.quant.option.EmbeddedOptionEval;
import com.soliscode.quant.option.EmbeddedPartialCallOption;
import com.soliscode.quant.option.EmbeddedPrerefunding;
import com.soliscode.quant.option.EmbeddedPutOption;
import com.soliscode.quant.option.ExerciseStrategy;
import com.soliscode.quant.option.style.EuropeanOptionStyle;
import com.soliscode.quant.option.style.OptionStyle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// Option conventions match an option by the nearest registered type in its class hierarchy (F-006 design section
/// 3.5), and include certain redemptions whatever they say.
@DisplayName("Option conventions match by type")
class OptionConventionLookupTest {

    private static final OptionStyle STYLE = new EuropeanOptionStyle(LocalDate.of(2027, 1, 15), 0);

    /// A subclass of a registered type that is not registered itself.
    private static final class MakeWholeCall extends EmbeddedFullCallOption {
        MakeWholeCall(final double price) {
            super(price, STYLE, false);
        }
    }

    private static final EmbeddedFullCallOption FULL = new EmbeddedFullCallOption(100.0, STYLE, false);
    private static final EmbeddedPartialCallOption PARTIAL = new EmbeddedPartialCallOption(100.0, 10.0, STYLE,
            false);
    private static final EmbeddedPutOption PUT = new EmbeddedPutOption(100.0, STYLE, false);

    @Test
    @DisplayName("a subclass of a registered type takes that type's strategy")
    void subclassTakesSuperclassStrategy() {
        final OptionConvention convention = OptionConvention.builder()
                .setDefaultStrategy(ExerciseStrategy.NEVER)
                .setFullCallStrategy(ExerciseStrategy.OPTIMAL)
                .build();
        assertEquals(ExerciseStrategy.OPTIMAL, convention.getStrategyForOption(new MakeWholeCall(101.0)));
        assertThat(convention.includeOption(new MakeWholeCall(101.0), List.of(new MakeWholeCall(101.0)))).isTrue();
        assertEquals(ExerciseStrategy.OPTIMAL, OptionConventions.ONLY_OPTIMAL_CALLS
                .getStrategyForOption(new MakeWholeCall(101.0)));
    }

    @Test
    @DisplayName("the nearest registered type wins over one further up")
    void nearestTypeWins() {
        final OptionConvention convention = OptionConvention.builder()
                .setDefaultStrategy(ExerciseStrategy.NEVER)
                .setStrategy(EmbeddedCallOption.class, ExerciseStrategy.ALWAYS)
                .setFullCallStrategy(ExerciseStrategy.OPTIMAL)
                .build();
        assertEquals(ExerciseStrategy.OPTIMAL, convention.getStrategyForOption(new MakeWholeCall(101.0)));
        assertEquals(ExerciseStrategy.OPTIMAL, convention.getStrategyForOption(FULL));
        assertEquals(ExerciseStrategy.ALWAYS, convention.getStrategyForOption(PARTIAL));
        assertEquals(ExerciseStrategy.NEVER, convention.getStrategyForOption(PUT));
    }

    @Test
    @DisplayName("the standard conventions resolve the existing option classes as before")
    void standardConventionsResolveAsBefore() {
        // Each convention's strategies, read from its definition in OptionConventions.
        final ExerciseStrategy n = ExerciseStrategy.NEVER;
        final ExerciseStrategy o = ExerciseStrategy.OPTIMAL;
        final ExerciseStrategy a = ExerciseStrategy.ALWAYS;
        final List<OptionConvention> conventions = List.of(OptionConventions.ALL_NEVER, OptionConventions.ALL_OPTIMAL,
                OptionConventions.ALL_ALWAYS, OptionConventions.FIRST_CALL, OptionConventions.FIRST_PUT,
                OptionConventions.ONLY_OPTIMAL_CALLS, OptionConventions.US_TREASURY, OptionConventions.US_MUNICIPAL);
        final List<List<ExerciseStrategy>> expected = List.of(
                // full call, partial call, put
                List.of(n, n, n), List.of(o, o, o), List.of(a, a, a), List.of(a, n, n), List.of(n, n, a),
                List.of(o, n, n), List.of(n, n, n), List.of(o, n, n));
        for (int i = 0; i < conventions.size(); i++) {
            final OptionConvention convention = conventions.get(i);
            assertEquals(expected.get(i), List.of(convention.getStrategyForOption(FULL),
                    convention.getStrategyForOption(PARTIAL), convention.getStrategyForOption(PUT)),
                    "convention " + i);
        }
    }

    @Test
    @DisplayName("the first-option rule of ALWAYS applies per type, not counting certain redemptions")
    void alwaysRuleAppliesPerType() {
        final EmbeddedPrerefunding prerefunding = new EmbeddedPrerefunding(LocalDate.of(2026, 1, 15), 100.0);
        final EmbeddedFullCallOption second = new EmbeddedFullCallOption(101.0, STYLE, false);
        final MakeWholeCall subclass = new MakeWholeCall(102.0);
        final List<EmbeddedOption> all = List.of(prerefunding, FULL, second, subclass, PUT);
        // FIRST_CALL registers the full call ALWAYS: the subclass counts under it, so only the first full call that
        // is a choice is included.
        assertThat(OptionConventions.FIRST_CALL.includeOption(FULL, all)).isTrue();
        assertThat(OptionConventions.FIRST_CALL.includeOption(second, all)).isFalse();
        assertThat(OptionConventions.FIRST_CALL.includeOption(subclass, all)).isFalse();
        assertThat(OptionConventions.FIRST_CALL.includeOption(PUT, all)).isFalse();
    }

    @Test
    @DisplayName("certain redemptions are included under every convention")
    void certainRedemptionsAlwaysIncluded() {
        final EmbeddedPrerefunding prerefunding = new EmbeddedPrerefunding(LocalDate.of(2026, 1, 15), 100.0);
        final EmbeddedMandatoryTender tender = new EmbeddedMandatoryTender(LocalDate.of(2026, 7, 15), 100.0);
        final List<EmbeddedOption> options = List.of(FULL, prerefunding, tender);
        final LocalDate trade = LocalDate.of(2025, 3, 1);
        assertEquals(List.of(prerefunding, tender), OptionConventions.ALL_NEVER.includedOptions(options));
        final List<EmbeddedOption> evaluated = EmbeddedOption.remainingEvaluations(options, trade,
                OptionConventions.ALL_NEVER).stream().map(EmbeddedOptionEval::getOption).collect(Collectors.toList());
        assertEquals(List.of(prerefunding, tender), evaluated);
    }

    @Test
    @DisplayName("on one date the issuer's options are ordered before the holder's")
    void issuerBeforeHolderOnOneDate() {
        final LocalDate trade = LocalDate.of(2025, 3, 1);
        final List<EmbeddedOptionEval> evals = EmbeddedOption.remainingEvaluations(List.of(PUT, FULL), trade,
                OptionConventions.ALL_OPTIMAL);
        assertEquals(List.of(FULL, PUT), evals.stream().map(EmbeddedOptionEval::getOption)
                .collect(Collectors.toList()));
    }

    @Test
    @DisplayName("a null option type or strategy is refused")
    void nullsRefused() {
        assertThrows(NullPointerException.class, () -> OptionConvention.builder()
                .setStrategy(EmbeddedFullCallOption.class, null));
        assertThrows(NullPointerException.class, () -> OptionConvention.builder().setPutStrategy(null));
    }
}
