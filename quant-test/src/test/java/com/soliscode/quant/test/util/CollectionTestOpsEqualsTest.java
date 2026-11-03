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

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// The `Object` contract for the collections that `CollectionTestOps.preventNulls` returns: wrappers that are equal
/// have the same hash code.
@DisplayName("CollectionTestOps.preventNulls: equals and hashCode agree")
public class CollectionTestOpsEqualsTest {

    @Test
    @DisplayName("equal null-preventing collections have the same hash code")
    public void equalPreventNullsCollectionsHaveTheSameHashCode() {
        final Collection<Integer> a =
                CollectionTestOps.preventNulls((Collection<Integer>) new ArrayList<>(List.of(1, 2)));
        final Collection<Integer> b =
                CollectionTestOps.preventNulls((Collection<Integer>) new ArrayList<>(List.of(1, 2)));

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    @DisplayName("equal null-preventing lists have the same hash code")
    public void equalPreventNullsListsHaveTheSameHashCode() {
        final List<Integer> a = CollectionTestOps.preventNulls(new ArrayList<>(List.of(1, 2)));
        final List<Integer> b = CollectionTestOps.preventNulls(new ArrayList<>(List.of(1, 2)));

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }
}
