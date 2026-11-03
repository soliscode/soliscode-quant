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

package com.soliscode.quant.test.util;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// Tests for [IdentitySet]: `add` and `remove` report whether the set changed, as [java.util.Set] requires. Before
/// #5 both always returned `true`.
@DisplayName("Tests for IdentitySet")
public class IdentitySetTest {

    @Test
    @DisplayName("add returns true for a new element and false for one already in the set")
    public void testAddReportsChange() {
        final IdentitySet<String> set = new IdentitySet<>();
        final String a = new String("a");
        assertTrue(set.add(a));
        assertFalse(set.add(a));
        assertEquals(1, set.size());
    }

    @Test
    @DisplayName("add compares by identity: an equal but distinct element is added")
    public void testAddComparesByIdentity() {
        final IdentitySet<String> set = new IdentitySet<>();
        assertTrue(set.add(new String("a")));
        assertTrue(set.add(new String("a")));
        assertEquals(2, set.size());
    }

    @Test
    @DisplayName("remove returns true for an element in the set and false for one that is not")
    public void testRemoveReportsChange() {
        final String a = new String("a");
        final IdentitySet<String> set = new IdentitySet<>(List.of(a));
        assertFalse(set.remove(new String("a")));
        assertTrue(set.remove(a));
        assertFalse(set.remove(a));
        assertTrue(set.isEmpty());
    }
}
