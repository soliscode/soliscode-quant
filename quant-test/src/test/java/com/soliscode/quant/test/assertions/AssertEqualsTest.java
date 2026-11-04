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

package com.soliscode.quant.test.assertions;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;

import com.soliscode.quant.test.interfaces.IterableOnly;

import static com.soliscode.quant.test.assertions.collection.CollectionAssertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// Tests for `CollectionAssertions.assertEquals`: the same elements in the same order, compared with `equals`.
public class AssertEqualsTest {

    private static final String TEST_MESSAGE = "Test message";

    @Test
    public void testPassesOnEqualElementsInOrder() {
        Iterable<Integer> expected = IterableOnly.of(1, 2, 3);
        Iterable<Integer> actual = IterableOnly.of(1, 2, 3);
        assertEquals(expected, actual);
        assertEquals(expected, actual, TEST_MESSAGE);
        assertEquals(expected, actual, () -> TEST_MESSAGE);
        assertEquals(new Integer[] {1, 2, 3}, actual);
        assertEquals(expected, new Integer[] {1, 2, 3});
        assertEquals(IterableOnly.of(), IterableOnly.of());
    }

    @Test
    public void testFailsOnDifferentElements() {
        Iterable<Integer> expected = IterableOnly.of(1, 2, 3);
        Iterable<Integer> different = IterableOnly.of(1, 2, 4);
        assertThrows(AssertionFailedError.class, () -> assertEquals(expected, different));
        assertThrows(AssertionFailedError.class, () -> assertEquals(expected, different, TEST_MESSAGE));
        assertThrows(AssertionFailedError.class, () -> assertEquals(expected, different, () -> TEST_MESSAGE));
        assertThrows(AssertionFailedError.class, () -> assertEquals(new Integer[] {1, 2, 3}, different));
        assertThrows(AssertionFailedError.class, () -> assertEquals(expected, new Integer[] {1, 2, 4}));
    }

    @Test
    public void testFailsOnDifferentOrder() {
        assertThrows(AssertionFailedError.class,
                () -> assertEquals(IterableOnly.of(1, 2, 3), IterableOnly.of(3, 2, 1)));
    }

    @Test
    public void testFailsOnDifferentLength() {
        assertThrows(AssertionFailedError.class,
                () -> assertEquals(IterableOnly.of(1, 2, 3), IterableOnly.of(1, 2)));
        assertThrows(AssertionFailedError.class,
                () -> assertEquals(IterableOnly.of(1, 2), IterableOnly.of(1, 2, 3)));
        assertThrows(AssertionFailedError.class,
                () -> assertEquals(IterableOnly.of(), IterableOnly.of(1)));
    }

    @Test
    public void testComparesWithEquals() {
        List<String> expected = List.of("a", "b");
        List<String> copies = List.of(new String("a"), new String("b"));
        assertEquals(expected, copies);
    }
}
