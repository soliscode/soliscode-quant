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

package com.soliscode.quant.test.breakable;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// Tests that every [Break] constant in the breakable classes is distinct from every other. [Break] is a record, so
/// two constants with the same description are equal, and a breakable object given one of them has the other too.
@DisplayName("Tests for Break")
public class BreakTest {

    private static final List<Class<?>> BREAKABLE_CLASSES = List.of(
            BreakableIterable.class,
            BreakableIterator.class,
            BreakableSpliterator.class,
            BreakableCollection.class,
            BreakableSequencedCollection.class,
            BreakableList.class);

    /// Returns every public static [Break] constant of the breakable classes, by its qualified field name.
    private static Map<String, Break> constants() throws IllegalAccessException {
        final Map<String, Break> constants = new TreeMap<>();
        for (final Class<?> c : BREAKABLE_CLASSES) {
            for (final Field f : c.getDeclaredFields()) {
                final int m = f.getModifiers();
                if (f.getType() == Break.class && Modifier.isStatic(m) && Modifier.isPublic(m)) {
                    constants.put(c.getSimpleName() + "." + f.getName(), (Break) f.get(null));
                }
            }
        }
        return constants;
    }

    /// Test that no two break constants are equal.
    /// @throws IllegalAccessException if a constant cannot be read.
    @Test
    @DisplayName("Every break constant is distinct from every other")
    public void testBreakConstantsAreDistinct() throws IllegalAccessException {
        final Map<String, Break> constants = constants();
        assertTrue(constants.size() > 100, "expected the breakable classes' constants, found " + constants.size());

        final Map<Break, List<String>> byBreak = new HashMap<>();
        constants.forEach((name, b) -> byBreak.computeIfAbsent(b, k -> new ArrayList<>()).add(name));
        final List<List<String>> equalGroups = byBreak.values().stream().filter(names -> names.size() > 1).toList();
        assertEquals(List.of(), equalGroups, "break constants that are equal to each other");
    }

    /// Test that each break constant has a description.
    /// @throws IllegalAccessException if a constant cannot be read.
    @Test
    @DisplayName("Every break constant has a description")
    public void testBreakConstantsHaveDescriptions() throws IllegalAccessException {
        constants().forEach((name, b) -> assertFalse(b.description().isBlank(), name + " has no description"));
    }

    /// Test that an object with one break does not have another.
    @Test
    @DisplayName("A list with one break does not have another")
    public void testHasBreakIsSpecific() {
        final BreakableList<Integer> list = new BreakableList<>(new ArrayList<>(List.of(1, 2)),
                List.of(BreakableList.ADD_AT_INDEX_ADDS_AT_NEXT_POSITION), 0);
        assertTrue(list.hasBreak(BreakableList.ADD_AT_INDEX_ADDS_AT_NEXT_POSITION));
        assertFalse(list.hasBreak(BreakableList.ADD_AT_INDEX_ADDS_AT_PREVIOUS_POSITION));
        assertFalse(list.hasBreak(BreakableList.SORT_DOES_NOT_SORT_THE_ELEMENTS));
        assertFalse(list.hasBreak(BreakableSequencedCollection.GET_LAST_SKIPS_LAST_ELEMENT));
        assertFalse(list.hasBreak(
                BreakableSpliterator.SPLITERATOR_GET_EXACT_SIZE_IF_KNOWN_ALWAYS_RETURNS_NEGATIVE_ONE));
    }
}
