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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.test.contract.CollectionMethods;

import static com.soliscode.quant.test.breakable.BreakableList.ADD_AT_INDEX_ADDS_AT_NEXT_POSITION;
import static com.soliscode.quant.test.breakable.BreakableList.ADD_AT_INDEX_ADDS_AT_PREVIOUS_POSITION;
import static com.soliscode.quant.test.breakable.BreakableList.ADD_AT_INDEX_DOES_NOT_ADD_THE_ELEMENT;
import static com.soliscode.quant.test.breakable.BreakableList.ADD_AT_INDEX_THROWS_WRONG_EXCEPTION_ON_BAD_INDEX;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// Tests for the [BreakableList#add(int, Object)] method: that each of its breaks does what it says, and that it is
/// controlled by [CollectionMethods#AddAtIndex].
///
/// @see BreakableList
@DisplayName("Tests for BreakableList")
public class BreakableListTest {

    private static BreakableList<Integer> list(final Break... breaks) {
        return new BreakableList<>(new ArrayList<>(List.of(1, 2, 3, 4)), List.of(breaks), 0);
    }

    /// Test that an unbroken list adds the element at the index.
    @Test
    @DisplayName("add(int, E) with no break adds at the index")
    public void testAddAtIndexWithNoBreak() {
        final BreakableList<Integer> list = list();
        list.add(2, 9);
        assertEquals(List.of(1, 2, 9, 3, 4), List.copyOf(list));
    }

    /// Test that the `ADD_AT_INDEX_ADDS_AT_NEXT_POSITION` break adds the element one place after the index.
    @Test
    @DisplayName("add(int, E) with ADD_AT_INDEX_ADDS_AT_NEXT_POSITION adds after the index")
    public void testAddAtIndexAddsAtNextPositionBreak() {
        final BreakableList<Integer> list = list(ADD_AT_INDEX_ADDS_AT_NEXT_POSITION);
        list.add(2, 9);
        assertEquals(List.of(1, 2, 3, 9, 4), List.copyOf(list));
    }

    /// Test that the `ADD_AT_INDEX_ADDS_AT_PREVIOUS_POSITION` break adds the element one place before the index.
    @Test
    @DisplayName("add(int, E) with ADD_AT_INDEX_ADDS_AT_PREVIOUS_POSITION adds before the index")
    public void testAddAtIndexAddsAtPreviousPositionBreak() {
        final BreakableList<Integer> list = list(ADD_AT_INDEX_ADDS_AT_PREVIOUS_POSITION);
        list.add(2, 9);
        assertEquals(List.of(1, 9, 2, 3, 4), List.copyOf(list));
    }

    /// Test that the `ADD_AT_INDEX_DOES_NOT_ADD_THE_ELEMENT` break leaves the list unchanged.
    @Test
    @DisplayName("add(int, E) with ADD_AT_INDEX_DOES_NOT_ADD_THE_ELEMENT does not add")
    public void testAddAtIndexDoesNotAddTheElementBreak() {
        final BreakableList<Integer> list = list(ADD_AT_INDEX_DOES_NOT_ADD_THE_ELEMENT);
        list.add(2, 9);
        assertEquals(List.of(1, 2, 3, 4), List.copyOf(list));
    }

    /// Test that the `ADD_AT_INDEX_THROWS_WRONG_EXCEPTION_ON_BAD_INDEX` break throws `IllegalArgumentException` for an
    /// index out of range, where an unbroken list throws `IndexOutOfBoundsException`.
    @Test
    @DisplayName("add(int, E) with ADD_AT_INDEX_THROWS_WRONG_EXCEPTION_ON_BAD_INDEX throws the wrong exception")
    public void testAddAtIndexThrowsWrongExceptionOnBadIndexBreak() {
        assertThrows(IllegalArgumentException.class,
                () -> list(ADD_AT_INDEX_THROWS_WRONG_EXCEPTION_ON_BAD_INDEX).add(5, 9));
        assertThrows(IllegalArgumentException.class,
                () -> list(ADD_AT_INDEX_THROWS_WRONG_EXCEPTION_ON_BAD_INDEX).add(-1, 9));
        assertThrows(IndexOutOfBoundsException.class, () -> list().add(5, 9));
        assertThrows(IndexOutOfBoundsException.class, () -> list().add(-1, 9));
    }

    /// Test that index `size()` is valid for `add(int, E)`, which appends there by the [List#add(int, Object)]
    /// contract, so the bad-index break does not fire on it.
    @Test
    @DisplayName("add(int, E) at size() appends, even with ADD_AT_INDEX_THROWS_WRONG_EXCEPTION_ON_BAD_INDEX")
    public void testAddAtIndexAtSizeIsNotABadIndex() {
        final BreakableList<Integer> list = list(ADD_AT_INDEX_THROWS_WRONG_EXCEPTION_ON_BAD_INDEX);
        list.add(4, 9);
        assertEquals(List.of(1, 2, 3, 4, 9), List.copyOf(list));
    }

    /// Test that a list that does not support `AddAtIndex` throws `UnsupportedOperationException` from `add(int, E)`.
    @Test
    @DisplayName("add(int, E) throws UnsupportedOperationException when AddAtIndex is not supported")
    public void testAddAtIndexNotSupported() {
        final BreakableList<Integer> list = list();
        list.doesNotSupportMethod(CollectionMethods.AddAtIndex);
        assertThrows(UnsupportedOperationException.class, () -> list.add(2, 9));
        assertEquals(List.of(1, 2, 3, 4), List.copyOf(list));
    }

    /// Test that `add(int, E)` does not depend on whether `Set` is supported.
    @Test
    @DisplayName("add(int, E) works when Set is not supported")
    public void testAddAtIndexDoesNotDependOnSet() {
        final BreakableList<Integer> list = list();
        list.doesNotSupportMethod(CollectionMethods.Set);
        list.add(2, 9);
        assertEquals(List.of(1, 2, 9, 3, 4), List.copyOf(list));
    }
}
