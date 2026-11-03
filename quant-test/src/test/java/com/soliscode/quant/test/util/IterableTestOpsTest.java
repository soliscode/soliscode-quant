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
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// Tests for the skipping iterators of [IterableTestOps].
@DisplayName("Tests for IterableTestOps")
public class IterableTestOpsTest {

    private static <E> List<E> drain(final Iterator<E> iterator) {
        final List<E> list = new ArrayList<>();
        while (iterator.hasNext()) {
            list.add(iterator.next());
        }
        return list;
    }

    /// Tests that `skipFirstIterator` returns every element except the first.
    @Test
    @DisplayName("skipFirstIterator returns every element but the first")
    public void testSkipFirstIterator() {
        assertEquals(List.of(2, 3, 4), drain(IterableTestOps.skipFirstIterator(List.of(1, 2, 3, 4))));
        assertEquals(List.of(), drain(IterableTestOps.skipFirstIterator(List.of(1))));
        assertEquals(List.of(), drain(IterableTestOps.skipFirstIterator(List.of())));
    }

    /// Tests that `skipLastIterator` returns every element except the last, and then reports that it has no more.
    @Test
    @DisplayName("skipLastIterator returns every element but the last")
    public void testSkipLastIterator() {
        assertEquals(List.of(1, 2, 3), drain(IterableTestOps.skipLastIterator(List.of(1, 2, 3, 4))));
        assertEquals(List.of(), drain(IterableTestOps.skipLastIterator(List.of(1))));
        assertEquals(List.of(), drain(IterableTestOps.skipLastIterator(List.of())));
    }

    /// Tests that `skipLastIterator` throws `NoSuchElementException` once it has returned all but the last element.
    @Test
    @DisplayName("skipLastIterator throws when next is called past the end")
    public void testSkipLastIteratorThrowsPastTheEnd() {
        final Iterator<Integer> iterator = IterableTestOps.skipLastIterator(List.of(1, 2));
        assertEquals(1, iterator.next());
        assertFalse(iterator.hasNext());
        assertThrows(NoSuchElementException.class, iterator::next);
    }

    /// Tests that removing through `skipLastIterator` removes every element except the last.
    @Test
    @DisplayName("skipLastIterator removes every element but the last")
    public void testSkipLastIteratorRemove() {
        final List<Integer> list = new ArrayList<>(List.of(1, 2, 3, 4));
        final Iterator<Integer> iterator = IterableTestOps.skipLastIterator(list);
        while (iterator.hasNext()) {
            iterator.next();
            iterator.remove();
        }
        assertEquals(List.of(4), list);
    }

    /// Tests that `forEachRemaining` on `skipLastIterator` stops before the last element.
    @Test
    @DisplayName("skipLastIterator.forEachRemaining stops before the last element")
    public void testSkipLastIteratorForEachRemaining() {
        final List<Integer> list = new ArrayList<>();
        final Iterator<Integer> iterator = IterableTestOps.skipLastIterator(List.of(1, 2, 3));
        iterator.next();
        iterator.forEachRemaining(list::add);
        assertEquals(List.of(2), list);
    }
}
