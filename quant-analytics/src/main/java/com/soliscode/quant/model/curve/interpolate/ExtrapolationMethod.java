package com.soliscode.quant.model.curve.interpolate;

import java.util.List;

import com.soliscode.quant.model.curve.CurvePoint;

/**
 * Interface for extrapolation method builder classes. Instances of these classes are provided to curve
 * builders so that the extrapolation method can be specified while delaying the construction of the
 * extrapolator instance until all the curve points are available. The curve points must be available
 * when the extrapolator is created in order to support extrapolators that need to fit to the curve points.
 * <p>
 * Instances of the various extrapolation methods can be found in the {@link ExtrapolationMethods} utility class.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface ExtrapolationMethod {

    /**
     * Builds an instance of the extrapolator for this methodology.
     *
     * @param points the curve points to extrapolate between.
     * @return an instance of the extrapolator.
     */
    Extrapolator build(List<? extends CurvePoint> points);
}
