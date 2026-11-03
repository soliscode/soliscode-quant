package com.soliscode.quant.model.lattice;

import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

/**
 * A node in a binomial lattice of interest rates.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public class RateLatticeNode extends AbstractLatticeNode<Double, RateLatticeNode> {

    private double weight;
    private double forwardRate;
    private double discount;
    private double spotDiscount;

    /**
     * The fields constructor for a {@code RateLatticeNode} objects.
     *
     * @param id the id for the node.
     * @param date the date for the node.
     * @param timeInYears the time in years from the base date for the lattice to the node.
     * @param firstChild the first child of the node.
     * @param secondChild the second child of the node.
     */
    protected RateLatticeNode(final int id, final LocalDate date, final double timeInYears,
            final @Nullable RateLatticeNode firstChild, final @Nullable RateLatticeNode secondChild) {
        super(0.0, date, timeInYears, firstChild, secondChild, id);
    }

    /**
     * Gets the tim in years for the children of this node.
     *
     * @return the time in years for the children nodes.
     */
    public double childrenTimeInYears() {
        if (getChildren().isEmpty()) {
            return getTimeInYears();
        } else {
            return getChildren().getFirst().getTimeInYears();
        }
    }

    /**
     *  Gets the weight for a node. The weight is the total contribution of the node to the result for the level,
     *  which is measured as the fraction of the total number of paths back to the root node that begin at that
     *  level. The total weight for all nodes at each level will be 1.0.
     * <p>
     * The tree below shows the number of paths and weights for five levels:
     *  <pre>
     *                                         (1) 0.0625
     *                              (1) 0.125
     *                    (1) 0.25             (4) 0.25
     *           (1) 0.5            (3) 0.375
     *  (0) 1.0           (2) 0.5              (6) 0.375
     *           (1) 0.5            (3) 0.375
     *                    (1) 0.25             (4) 0.25
     *                              (1) 0.125
     *                                         (1) 0.0625
     *  </pre>
     * @return the weight for the node.
     */
    public double getWeight() {
        return weight;
    }

    /**
     * Sets the weight for the node. This should only be called from the {@link RateLattice#initNodes} method.
     * @param weightArg The weight to set for th node.
     */
    void setWeight(final double weightArg) {
        this.weight = weightArg;
    }

    /**
     * Gets the forward rate between this node and the children nodes. The forward rate is computed using the
     * rate curve for the lattice.
     *
     * @return the forward rate
     */
    public double getForwardRate() {
        return forwardRate;
    }

    /**
     * Sets the forward rate for this node.
     *
     * @param forwardRateArg the forward rate to set
     */
    void setForwardRate(final double forwardRateArg) {
        this.forwardRate = forwardRateArg;
    }

    /**
     * Get the discount factor for the node.
     *
     * @return the discount for the node.
     */
    public double getDiscount() {
        return discount;
    }

    /**
     * Set the discount factor for the node.
     *
     * @param discountArg the discount to set
     */
    void setDiscount(final double discountArg) {
        this.discount = discountArg;
    }

    /**
     * Get the spot discount factor for the node.
     *
     * @return the spot discount factor for the node.
     */
    public double getSpotDiscount() {
        return spotDiscount;
    }

    /**
     * Set the spot discount for the node.
     *
     * @param spotDiscountArg the spot discount factor to set
     */
    void setSpotDiscount(final double spotDiscountArg) {
        this.spotDiscount = spotDiscountArg;
    }
}
