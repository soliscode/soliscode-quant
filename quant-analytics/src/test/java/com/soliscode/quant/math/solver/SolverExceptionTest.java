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
package com.soliscode.quant.math.solver;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// Tests for [SolverException] (F-001 requirements R-28).
class SolverExceptionTest {

    @Test
    @DisplayName("It carries its reason, variable, last bracket and evaluations, and names them in its message")
    void carriesItsParts() {
        final SolverException e = new SolverException(SolverException.Reason.MAX_EVALUATIONS, "yield", -0.1, 0.2, 20,
                "the evaluations ran out at 20");
        assertEquals(SolverException.Reason.MAX_EVALUATIONS, e.getReason());
        assertEquals("yield", e.getVariable());
        assertEquals(-0.1, e.getLower(), 0.0);
        assertEquals(0.2, e.getUpper(), 0.0);
        assertEquals(20, e.getEvaluations());
        assertEquals("MAX_EVALUATIONS solving for the yield in [-0.1, 0.2] after 20 evaluations: the evaluations ran"
                + " out at 20", e.getMessage());
        assertTrue(e instanceof RuntimeException);
    }

    @Test
    @DisplayName("A null reason, variable or detail is refused")
    void refusesNulls() {
        assertThrows(NullPointerException.class,
                () -> new SolverException(null, "yield", 0.0, 1.0, 0, "detail"));
        assertThrows(NullPointerException.class,
                () -> new SolverException(SolverException.Reason.NO_BRACKET, null, 0.0, 1.0, 0, "detail"));
        assertThrows(NullPointerException.class,
                () -> new SolverException(SolverException.Reason.NO_BRACKET, "yield", 0.0, 1.0, 0, null));
    }

    @Test
    @DisplayName("It survives serialization with its parts")
    void serializes() throws IOException, ClassNotFoundException {
        final SolverException e = new SolverException(SolverException.Reason.NOT_FINITE, "OAS", 0.01, 0.02, 7,
                "f(0.015) = NaN");
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(e);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            final SolverException read = (SolverException) in.readObject();
            assertEquals(e.getReason(), read.getReason());
            assertEquals(e.getVariable(), read.getVariable());
            assertEquals(e.getLower(), read.getLower(), 0.0);
            assertEquals(e.getUpper(), read.getUpper(), 0.0);
            assertEquals(e.getEvaluations(), read.getEvaluations());
            assertEquals(e.getMessage(), read.getMessage());
        }
    }
}
