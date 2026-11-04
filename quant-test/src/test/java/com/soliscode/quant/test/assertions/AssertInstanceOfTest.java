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

import static org.junit.jupiter.api.Assertions.assertThrows;

/// Tests for `Assertions.assertInstanceOf` and `Assertions.assertNotInstanceOf`.
public class AssertInstanceOfTest {

    private static final String TEST_MESSAGE = "Test message";

    @Test
    public void testAssertInstanceOfPassesOnAnInstance() {
        Assertions.assertInstanceOf(Number.class, 1, () -> TEST_MESSAGE);
        Assertions.assertInstanceOf(Integer.class, 1, () -> TEST_MESSAGE);
    }

    @Test
    public void testAssertInstanceOfFailsOnAnotherType() {
        assertThrows(AssertionFailedError.class,
                () -> Assertions.assertInstanceOf(String.class, 1, () -> TEST_MESSAGE));
    }

    @Test
    public void testAssertNotInstanceOfPassesOnAnotherType() {
        Assertions.assertNotInstanceOf(String.class, 1);
        Assertions.assertNotInstanceOf(String.class, 1, TEST_MESSAGE);
        Assertions.assertNotInstanceOf(String.class, 1, () -> TEST_MESSAGE);
    }

    @Test
    public void testAssertNotInstanceOfFailsOnAnInstance() {
        assertThrows(AssertionFailedError.class, () -> Assertions.assertNotInstanceOf(Number.class, 1));
        assertThrows(AssertionFailedError.class,
                () -> Assertions.assertNotInstanceOf(Number.class, 1, TEST_MESSAGE));
        assertThrows(AssertionFailedError.class,
                () -> Assertions.assertNotInstanceOf(Number.class, 1, () -> TEST_MESSAGE));
    }

    @Test
    public void testFailureMessageIsTheSuppliedOne() {
        AssertionFailedError e = assertThrows(AssertionFailedError.class,
                () -> Assertions.assertInstanceOf(String.class, 1, () -> TEST_MESSAGE));
        org.junit.jupiter.api.Assertions.assertTrue(e.getMessage().startsWith(TEST_MESSAGE), e.getMessage());
    }
}
