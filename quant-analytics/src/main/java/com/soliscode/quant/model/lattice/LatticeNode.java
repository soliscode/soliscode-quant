/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.lattice;

import java.time.LocalDate;
import java.util.List;

/**
 * A node in a binomial al lattice.
 *
 * @param <F> The numeric type that represents the factor.
 * @param <N> The node type for the lattice.
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface LatticeNode<F, N extends LatticeNode<F, N>> {

    /**
     * Get the factor value for the node.
     *
     * @return the factor value.
     */
    F getValue();

    /**
     * Gets the date for the node.
     *
     * @return the date for the node.
     */
    LocalDate getDate();

    /**
     * Gets the time in years from the settlement date to the node date.
     * @return the time in years.
     */
    double getTimeInYears();

    /**
     * Gets the forward time between this node and it's children.
     * @return the time between this node and it's children.
     */
    double getForwardTimeInYears();

    /**
     * Determines is the node has any child nodes.
     * @return `true` if the node has children, `false` if it does not.
     */
    boolean hasChildren();

    /**
     * Get all the child nodes for this node.
     *
     * @return The child nodes.
     */
    List<N> getChildren();

    /**
     * Gets the probability of the branch from this node to one of its children, as the lattice's model gives it.
     * The probabilities of a node's branches sum to 1.
     *
     * @param child the index of the child in {@link #getChildren()}.
     * @return the probability of the branch to that child.
     * @throws IndexOutOfBoundsException if the node has no child at that index.
     */
    double getBranchProbability(int child);

    /**
     * Gets the id for the node. Ids will be increasing integers starting from 0.
     * @return the id for the node.
     */
    int getId();
}
