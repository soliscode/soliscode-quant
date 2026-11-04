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

import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;

import static com.soliscode.quant.test.assertions.Assertions.assertLessThan;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// Tests for `Assertions.assertLessThan(limit, actual)`, which passes when `actual` is less than `limit`: the
/// reference value first and the value tested second, as in the other assertions.
public class AssertLessThanTest {

    private static final String TEST_MESSAGE = "Test message";

    @Test
    public void testPassesWhenActualIsLessThanLimit() {
        assertLessThan(2, 1);
        assertLessThan(2, 1, TEST_MESSAGE);
        assertLessThan(2, 1, () -> TEST_MESSAGE);
        assertLessThan("b", "a");
    }

    @Test
    public void testFailsWhenActualIsGreaterThanLimit() {
        assertThrows(AssertionFailedError.class, () -> assertLessThan(1, 2));
        assertThrows(AssertionFailedError.class, () -> assertLessThan(1, 2, TEST_MESSAGE));
        assertThrows(AssertionFailedError.class, () -> assertLessThan(1, 2, () -> TEST_MESSAGE));
    }

    @Test
    public void testFailsWhenActualEqualsLimit() {
        assertThrows(AssertionFailedError.class, () -> assertLessThan(1, 1));
        assertThrows(AssertionFailedError.class, () -> assertLessThan(1, 1, TEST_MESSAGE));
        assertThrows(AssertionFailedError.class, () -> assertLessThan(1, 1, () -> TEST_MESSAGE));
    }
}
