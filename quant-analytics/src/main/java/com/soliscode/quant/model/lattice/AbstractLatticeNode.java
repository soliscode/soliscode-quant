/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.lattice;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * Base class for classes that implement the {@link LatticeNode} interface.
 *
 * @author evanbergstrom
 * @since 1.0.0
 * @param <F> the type of the value stored in the node.
 * @param <N> The node type.
 */
public abstract class AbstractLatticeNode<F, N extends AbstractLatticeNode<F, N>>
        implements LatticeNode<F, N> {

    private F value;
    private final LocalDate date;
    private final double timeInYears;
    private final List<N> children;
    private final int id;
    private double firstBranchProbability = 0.5;

    /**
     * Fields constructor for a lattice node.
     *
     * @param valueArg      The value for the node.
     * @param dateArg       The date for the node.
     * @param timeInYearsArg   The time in years from the base date of the lattice to the node.
     * @param firstChild    The first child of the node, or null if it has none.
     * @param secondChild   The second child of the node, or null if it has none.
     * @param idArg         The id for the node.
     */
    protected AbstractLatticeNode(final F valueArg, final LocalDate dateArg, final double timeInYearsArg,
            final @Nullable N firstChild, final @Nullable N secondChild, final int idArg) {
        this.value = valueArg;
        this.date = dateArg;
        this.timeInYears = timeInYearsArg;
        if (firstChild == null || secondChild == null) {
            this.children = Collections.emptyList();
        } else {
            this.children = List.of(firstChild, secondChild);
        }
        this.id = idArg;
    }

    /**
     * Sets the value for the node. This method should only be called by the subclass during construction.
     * After construction the node values should be immutable.
     *
     * @param newValue the value for the node.
     */
    protected void setValue(final F newValue) {
        this.value = newValue;
    }

    /**
     * Gets the value for the node.
     *
     * @return the value for the node.
     */
    @Override
    public F getValue() {
        return value;
    }

    /**
     * Get the date for the node. This will be the same date as all the other nodes on this level of the lattice.
     *
     * @return the date for the node.
     */
    @Override
    public LocalDate getDate() {
        return date;
    }

    /**
     * Gets the time in years from the base date of the lattice to the node. This will be the same time in years
     * as all the other nodes on this level of the lattice.
     *
     * @return the time in years for the node.
     */
    @Override
    public double getTimeInYears() {
        return timeInYears;
    }

    /**
     * {@inheritDoc}
     * If there are no children, this will return 0.0
     */
    @Override
    public double getForwardTimeInYears() {
        double childrenTimeInYears = hasChildren() ? getChildren().getFirst().getTimeInYears() : getTimeInYears();
        return childrenTimeInYears - timeInYears;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean hasChildren() {
        return !children.isEmpty();
    }

    /**
     * Gets the children of the node, if any. The first child will be in position 0 and the second child will be
     * in position 1.
     *
     * @return a list of the children of the node.
     */
    @Override
    public List<N> getChildren() {
        return children;
    }

    /**
     * {@inheritDoc}
     * The first branch's probability is the one its lattice set ({@link #setFirstBranchProbability}), 1/2 until it
     * is set, and the second branch's is 1 minus it.
     */
    @Override
    public double getBranchProbability(final int child) {
        if (child < 0 || child >= children.size()) {
            throw new IndexOutOfBoundsException("child: " + child + " is not a child of a node with "
                    + children.size() + " children");
        }
        return child == 0 ? firstBranchProbability : 1.0 - firstBranchProbability;
    }

    /**
     * Sets the probability of the branch to the first child, while the lattice is built. The second branch's is 1
     * minus it.
     *
     * @param probability the probability of the branch to the first child, in [0, 1].
     * @throws IllegalArgumentException if the probability is not finite or not in [0, 1].
     */
    protected void setFirstBranchProbability(final double probability) {
        if (!(probability >= 0.0 && probability <= 1.0)) {
            throw new IllegalArgumentException("probability: " + probability + " is not in [0, 1]");
        }
        this.firstBranchProbability = probability;
    }

    /**
     * Gets the date for this child nodes of this node. If there are no children, it returns the date for this node.
     * @return the date for the child nodes.
     */
    public LocalDate getChildDate() {
        return hasChildren() ? getChildren().getFirst().getDate() : getDate();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getId() {
       return id;
    }
}
