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

import java.util.Iterator;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.test.contract.CollectionMethods;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// Tests that the unsupported methods given to a breakable builder, through `doesNotSupport` or
/// `doesNotSupportMethod`, reach the object it builds.
@DisplayName("Tests for the breakable builders' unsupported methods")
public class BreakableBuilderTest {

    /// Test that a collection builder's unsupported methods, set either way, reach the built collection.
    @Test
    @DisplayName("BreakableCollection.Builder passes its unsupported methods to the collection")
    public void testCollectionBuilderUnsupportedMethods() {
        final BreakableCollection<Integer> c = Breakables.buildCollection(1, 2, 3)
                .doesNotSupportMethod(CollectionMethods.Add)
                .doesNotSupport(CollectionMethods.Remove)
                .build();
        assertFalse(c.supportsMethod(CollectionMethods.Add));
        assertFalse(c.supportsMethod(CollectionMethods.Remove));
        assertTrue(c.supportsMethod(CollectionMethods.Clear));
        assertThrows(UnsupportedOperationException.class, () -> c.add(4));
        assertThrows(UnsupportedOperationException.class, () -> c.remove(1));
        assertEquals(List.of(1, 2, 3), List.copyOf(c));
    }

    /// Test that a sequenced collection builder's unsupported methods, set either way, reach the built collection.
    @Test
    @DisplayName("BreakableSequencedCollection.Builder passes its unsupported methods to the collection")
    public void testSequencedCollectionBuilderUnsupportedMethods() {
        final BreakableSequencedCollection<Integer> c = Breakables.buildSequencedCollection(1, 2, 3)
                .doesNotSupportMethod(CollectionMethods.AddFirst)
                .doesNotSupport(CollectionMethods.RemoveLast)
                .build();
        assertFalse(c.supportsMethod(CollectionMethods.AddFirst));
        assertFalse(c.supportsMethod(CollectionMethods.RemoveLast));
        assertTrue(c.supportsMethod(CollectionMethods.AddLast));
        assertThrows(UnsupportedOperationException.class, () -> c.addFirst(0));
        assertThrows(UnsupportedOperationException.class, c::removeLast);
    }

    /// Test that an iterable builder's unsupported methods reach the built iterable and its iterators.
    @Test
    @DisplayName("BreakableIterable.Builder passes its unsupported methods to the iterable and its iterators")
    public void testIterableBuilderUnsupportedMethods() {
        final BreakableIterable<Integer> i = Breakables.buildIterable(1, 2, 3)
                .doesNotSupport(CollectionMethods.IteratorRemove)
                .build();
        assertFalse(i.supportsMethod(CollectionMethods.IteratorRemove));
        final Iterator<Integer> it = i.iterator();
        it.next();
        assertThrows(UnsupportedOperationException.class, it::remove);
    }

    /// Test that a copied builder keeps the unsupported methods.
    @Test
    @DisplayName("A copied builder keeps its unsupported methods")
    public void testCopiedBuilderKeepsUnsupportedMethods() {
        final BreakableCollection<Integer> c = Breakables.buildCollection(1, 2, 3)
                .doesNotSupportMethod(CollectionMethods.Add)
                .copy()
                .build();
        assertFalse(c.supportsMethod(CollectionMethods.Add));
    }
}
