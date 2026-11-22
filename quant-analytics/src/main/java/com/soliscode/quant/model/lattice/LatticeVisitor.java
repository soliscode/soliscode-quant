/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.lattice;

/**
 * Interface for a class that visits the nodes of a binomial lattice.
 *
 * @param <F> The numeric class that represents the factor.
 * @param <N> The node class for the lattice.
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface LatticeVisitor<F, N extends LatticeNode<F, N>> {

    /**
     * Determines if the visitor should visit a node.
     * @param node the node that would be visited.
     * @return {@code true} if the visitor should visit the node, {@code false} if not.
     */
    boolean shouldVisit(N node);

    /**
     * Method called for each node visited.
     * @param node the node to visit.
     */
    void visit(N node);
}
