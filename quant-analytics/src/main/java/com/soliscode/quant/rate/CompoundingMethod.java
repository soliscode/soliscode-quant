package com.soliscode.quant.rate;

import java.util.Arrays;
import java.util.List;


/// This class contains static values representing each of the most common
/// interest compounding methods.
///
/// @author evanbergstrom
/// @since 1.0.0

public final class CompoundingMethod {

    private CompoundingMethod() {
    }

    /// The static value to be used when selecting the simple compounding method.
    /// @see SimpleCompounding

    public static final SimpleCompounding SIMPLE = new SimpleCompounding();

    /// The static value to be used when selecting the periodic compounding method.
    /// @see PeriodicCompounding
    public static final PeriodicCompounding PERIODIC = new PeriodicCompounding();

    /// The static value to be used when selecting the continuous compounding method.
    /// @see ContinuousCompounding
    public static final ContinuousCompounding CONTINUOUS = new ContinuousCompounding();

    /// A list of all the standard compounding methods
    public static final List<Compounding> VALUES = Arrays.asList(SIMPLE, PERIODIC, CONTINUOUS);
}
