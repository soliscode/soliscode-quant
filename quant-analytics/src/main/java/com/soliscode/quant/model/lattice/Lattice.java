/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.lattice;

import com.soliscode.quant.time.daycount.DayCount;

/**
 * Binomial lattice model of future values.
 *
 * @param <F> The numeric class that represents the factor.
 * @param <N> The node type for the lattice.
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface Lattice<F, N extends LatticeNode<F, N>> {

    /**
     * Gets the root node of the lattice. From this node, all the other nodes in the tree can be traversed.
     *
     * @return the root node.
     */
    N getRoot();

    /**
     * Applies a visitor object to all the nodes of the tree. The traversal of all the nodes proceeds in
     * depth-first order.
     *
     * @param visitor the visitor object that will traverse all the nodes.
     */
    void accept(LatticeVisitor<F, N> visitor);

    /**
     * Gets the day counting convention used to compute the number of years for the lattice levels and nodes.
     *
     * @return the day count convention.
     */
    DayCount getDayCount();

    /**
     * Returns the number of levels in the lattice.
     * @return the number of levels;
     */
    int getLevels();

    /**
     * Gets the node on a lattice level at a specified position. The coordinates are arranged as the indices in
     * a triangular (jagged) array.
     * <p>
     * For example, the array coordinates for the nodes of a four level lattice are shown below:
     * <pre>
     *     Shown as a Lattice             Shown as a Triangular Array
     *
     *                          [3,0]     [0,0]  [1,0]  [2,0]   [3,0]
     *                   [2,0]                   [1,1]  [2,1]   [3,1]
     *            [1,0]         [3,1]                   [2,2]   [3,2]
     *     [0,0]         [2,1]                                  [3,3]
     *            [1,1]         [3,2]
     *                   [2,2]
     *                          [3,3]
     * </pre>
     * @param level     The level of the lattice.
     * @param position  The node position in the level.
     * @return  The node at the specified level and position.
     */
    N getNode(int level, int position);
}
