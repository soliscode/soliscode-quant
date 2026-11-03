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

package com.soliscode.quant.model.lattice;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.soliscode.quant.time.daycount.DayCounts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// Tests the two-phase construction of [AbstractLattice]: a subclass builds the lattice with
/// [AbstractLattice#buildLattice()] once its own constructor has run.
@DisplayName("Test for AbstractLattice")
class AbstractLatticeTest {

    private static final List<LocalDate> DATES =
            List.of(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1), LocalDate.of(2028, 1, 1));

    /// A lattice of plain nodes that builds itself only when asked to.
    private static final class TestLattice extends AbstractLattice<Double, RateLatticeNode> {

        TestLattice(final boolean build) {
            super(DATES, DayCounts.THIRTY_360_ISDA);
            if (build) {
                buildLattice();
            }
        }

        @Override
        protected RateLatticeNode createNode(final LocalDate date, final double timeInYears, final int level,
                final int position, final RateLatticeNode firstChild, final RateLatticeNode secondChild,
                final int id) {
            return new RateLatticeNode(id, date, timeInYears, firstChild, secondChild);
        }
    }

    @Test
    @DisplayName("a built lattice links the nodes, and the last level has no children")
    void testBuilt() {
        TestLattice lattice = new TestLattice(true);

        assertEquals(3, lattice.getLevels());
        assertSame(lattice.getNode(0, 0), lattice.getRoot());
        assertEquals(List.of(lattice.getNode(1, 0), lattice.getNode(1, 1)), lattice.getRoot().getChildren());
        assertTrue(lattice.getNode(1, 1).hasChildren());
        for (int pos = 0; pos < 3; pos++) {
            assertFalse(lattice.getNode(2, pos).hasChildren());
        }
        // 30/360: one year from 2026-01-01 to 2027-01-01
        assertEquals(1.0, lattice.getNode(1, 0).getTimeInYears(), 1e-12);
    }

    @Test
    @DisplayName("a lattice whose subclass has not called buildLattice() refuses to be read")
    void testNotBuilt() {
        TestLattice lattice = new TestLattice(false);

        assertThrows(IllegalStateException.class, lattice::getRoot);
        assertThrows(IllegalStateException.class, () -> lattice.getNode(0, 0));
        assertThrows(IllegalStateException.class, lattice::getNumberOfNodes);
        assertThrows(IllegalStateException.class, () -> lattice.getLevelYears(0));
        assertThrows(IllegalStateException.class, () -> lattice.accept(new LatticeVisitor<>() {
            @Override
            public boolean shouldVisit(final RateLatticeNode node) {
                return true;
            }

            @Override
            public void visit(final RateLatticeNode node) {
            }
        }));
    }
}
