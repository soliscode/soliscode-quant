package com.soliscode.quant.model.curve.interpolate;

import com.soliscode.quant.model.curve.CurvePoint;

import java.util.List;

/**
 * Interface for interpolation method builder classes. Instances of these classes are provided to curve
 * builders so that the interpolation method can be specified while delaying the construction of the
 * interpolator instance until all the curve points are available. The curve points must be available
 * when the interpolator is created in order to support interpolators that need to fit to the curve points.
 * <p>
 * Instances of the various interpolation methods can be found in the {@link InterpolationMethods} utility class.
 *
 * @author evanbergstrom
 * @since 1.0.0
 */
public interface InterpolationMethod {

    /**
     * Builds an instance of the interpolator for this methodology.
     *
     * @param points the curve points to interpolate between.
     * @return an instance of the interpolator.
     */
    Interpolator build(List<? extends CurvePoint> points);
}
