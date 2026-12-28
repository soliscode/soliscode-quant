/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model.lattice;

import java.time.LocalDate;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.soliscode.common.collection.array.ArrayOps;
import com.soliscode.common.core.util.Preconditions;
import com.soliscode.quant.time.daycount.DayCount;

/**
 * The base class implementation for classes that implement the {@link Lattice} interface. The base class
 * is responsible for constructing the lattice, including linking the nodes and computing the time in years to
 * node. The subclass is responsible for computing the factor value and any additional data for each node.
 * <p>
 * The nodes are provided by the {@link #createNode} method. Subclasses can provide custom nodes by overriding
 * this method. The nodes are constructed by the base class, but initialized by the subclass after construction.
 * They need to be mutable during the construction phase, but should be immutable after construction.
 *
 * @param <F> The numeric class that represents the factor.
 * @param <N> The node type for the lattice.
  * @author evanbergstrom
 * @since 1.0.0
 */
public abstract class AbstractLattice<F, N extends LatticeNode<F, N>> implements Lattice<F, N> {

    // Set by buildLattice(), which a subclass calls once its constructor has set what createNode needs.
    private @Nullable N rootNode;
    private final List<LocalDate> levelDates;
    private @Nullable List<Double> levelYears;
    private final DayCount dayCount;
    private N @Nullable [][] latticeArray;

    /**
     * Constructs a lattice from a list of dates and a day count convention. The lattice will be constructed with
     * on level for each date, and the day count convention will be used to compute the time in years to each
     * level. The lattice keeps its own copy of the dates, so a change to the list given does not reach it.
     * @param levelDatesArg the dates to use for each level of the lattice.
     * @param dayCountArg the day count convention to use to convert the dates to time in years.
     * @throws NullPointerException if the {@code levelDates} or {@code dayCount} arguments are null, or a date is.
     * @throws IllegalArgumentException if the levelDates list is empty, or its dates are not strictly increasing.
     */
    protected AbstractLattice(final List<LocalDate> levelDatesArg, final DayCount dayCountArg) {
        Preconditions.notNull(levelDatesArg, "levelDates");
        Preconditions.notNull(dayCountArg, "dayCount");
        final List<LocalDate> dates = List.copyOf(levelDatesArg);
        Preconditions.notEmpty(dates, "levelDates");
        for (int i = 1; i < dates.size(); i++) {
            if (!dates.get(i).isAfter(dates.get(i - 1))) {
                throw new IllegalArgumentException("levelDates: the dates must be strictly increasing, but "
                        + dates.get(i) + " follows " + dates.get(i - 1));
            }
        }
        this.levelDates = dates;
        this.dayCount = dayCountArg;
    }

    /**
     * Build the node structure that forms the lattice based upon the level dates for the lattice. This method
     * builds all the nodes, sets their dates and time in years (based upon the base date for the lattice) and
     * connects each node to its child nodes.
     */
    protected void buildLattice() {
        N[][] levels = buildLattice(levelDates, dayCount);
        this.latticeArray = levels;
        this.rootNode = levels[0][0];
    }

    private N[][] buildLattice(final List<LocalDate> dates, final DayCount dc) {
        LocalDate settleDate = dates.getFirst();
        List<Double> years = levelDates.stream().map(d -> dc.yearFraction(settleDate, d)).toList();
        levelYears = years;
        int lastLevel = years.size() - 1;

        N sampleNode = createNode(settleDate, 0.0, 0, 0, null, null, 0);
        N[][] levels = ArrayOps.triangularArray(sampleNode.getClass(), years.size());

        int ids = 0;
        // Build in reverse order so the children are available when we build the parent.
        for (int lvl = lastLevel; lvl >= 0; lvl--) {
            for (int pos = 0; pos <= lvl; pos++) {
                LocalDate lvlDate = levelDates.get(lvl);
                double lvlYears = years.get(lvl);
                if (lvl == lastLevel) {
                    // Nodes in the last level have no child nodes.
                    levels[lvl][pos] = createNode(lvlDate, lvlYears, lvl, pos, null, null, ids++);
                } else {
                    N firstChild = levels[lvl + 1][pos];
                    N secondChild = levels[lvl + 1][pos + 1];
                    levels[lvl][pos] = createNode(lvlDate, lvlYears, lvl, pos, firstChild, secondChild, ids++);
                }
            }
        }

        // Allow the subclass to initialize the built nodes.
        initNodes(levels);

        return levels;
    }

    /**
     * Creates a node for the lattice. This method can be overridden by subclasses in order to provide custom
     * lattice nodes. The nodes are constructed by the base class, but initialized by the subclass after construction.
     * They need to be mutable during the construction phase, but should be immutable after construction.
     *
     * @param date          The date for the level the node will be placed in.
     * @param timeInYears   The time in years for the level the node will be placed in.
     * @param level         The index of the level the node will be in.
     * @param position      The index of the nodes position in the level.
     * @param firstChild    The first child of the node, {@code null} if there are no children.
     * @param secondChild   The second child of the node, {@code null} if there are no children.
     * @param id            The id for the node.
     * @return The newly constructed node.
     */
    protected abstract N createNode(LocalDate date, double timeInYears, int level, int position,
            @Nullable N firstChild, @Nullable N secondChild, int id);

    /**
     * Initializes the nodes after construction. This method can be overridden by subclasses if the nodes
     * require initialization after the lattice is constructed.
     * <p>
     * During construction, the lattice is represented by a two-dimensional jagged (triangular) array of nodes.
     * This allows the initialization to easily work across all the nodes on a level of the lattice, as well
     * as access the parent and child nodes. The array coordinates for the nodes of a four level lattice are
     * shown below:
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
     * The first coordinate of the children will always be one higher that the parent. The first child of a node
     * will have the same second coordinate as the parent, and the second child will have a second coordinate one
     * higher than the parent.
     *
     * @param levels a triangular array containing the nodes. The first dimension is the level of the lattice.
     */
    protected void initNodes(final N[][] levels) {
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalStateException if the subclass has not called {@link #buildLattice()}.
     */
    @Override
    public N getRoot() {
        N root = rootNode;
        if (root == null) {
            throw notBuilt();
        }
        return root;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void accept(final LatticeVisitor<F, N> visitor) {
        accept(visitor, getRoot());
    }

    private void accept(final LatticeVisitor<F, N> visitor, final N node) {
        if (visitor.shouldVisit(node)) {
            node.getChildren().forEach(n -> accept(visitor, n));
            visitor.visit(node);
        }
    }

    /**
     * Gets the day counting convention used to compute the number of years for the lattice levels and nodes.
     *
     * @return the day count convention.
     */
    @Override
    public DayCount getDayCount() {
        return dayCount;
    }

    /**
     * Gets the date for the lattice level.
     *
     * @param level the level to get the date for.
     * @return the date for the level.
     */
    protected LocalDate getLevelDate(final int level) {
        return levelDates.get(level);
    }

    /**
     * Gets the dates for all the levels of the lattice in order. The list cannot be changed.
     * @return the level dates
     */
    public List<LocalDate> getLevelDates() {
        return levelDates;
    }

    /**
     * Get the time in years for the lattice level.
     * @param level the level to get the time in years for.
     * @return the time in years for the level.
     */
    protected double getLevelYears(final int level) {
        List<Double> years = levelYears;
        if (years == null) {
            throw notBuilt();
        }
        return years.get(level);
    }

    /**
     * Gets the number of level in the lattice.
     *
     * @return the number of levels.
     */
    @Override
    public int getLevels() {
        return levelDates.size();
    }

    /**
     * Gets the number of nodes in the lattice: n(n + 1)/2 for n levels, the level k having k + 1 nodes.
     * @return the number of nodes in the lattice.
     */
    public int getNumberOfNodes() {
        final int n = levels().length;
        return n * (n + 1) / 2;
    }

    /**
     * Get a node from a level by its position. In the lattice below, each node is represented by its
     * coordinates in the lattice as {@code [level, position]}.
     * <pre>
     *                          [3,0]
     *                   [2,0]
     *            [1,0]         [3,1]
     *     [0,0]         [2,1]
     *            [1,1]         [3,2]
     *                   [2,2]
     *                          [3,3]
     * </pre>
     * @param level the level of the node.
     * @param position the position for the node.
     * @return the node.
     * @throws ArrayIndexOutOfBoundsException if the {@code level} or {@code position} arguments are invalid
     *         coordinates for the lattice.
     */
    @Override
    public N getNode(final int level, final int position) {
        return levels()[level][position];
    }

    private N[][] levels() {
        N[][] levels = latticeArray;
        if (levels == null) {
            throw notBuilt();
        }
        return levels;
    }

    private static IllegalStateException notBuilt() {
        return new IllegalStateException("The lattice is not built: the subclass has not called buildLattice()");
    }
 }
