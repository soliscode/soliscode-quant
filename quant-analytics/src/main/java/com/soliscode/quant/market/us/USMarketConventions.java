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
package com.soliscode.quant.market.us;

import com.soliscode.quant.math.solver.SolverConfig;

/// What the US markets' conventions share (F-006 design section 3.7).
final class USMarketConventions {

    /// The yield solver of every US market: an accuracy of 1e-12, finer than MSRB Rule G-33(d)'s four places of a
    /// percent and 31 CFR Part 356, Appendix B, VI.D.2's nine, and of 1e-8 of present value per 100 on the residual,
    /// within 200 evaluations, for yields from -50% to 100%. It names no method, so the yield's default is used
    /// (F-001 design section 12.4).
    static final SolverConfig YIELD_SOLVER_CONFIG = new SolverConfig(1e-12, 1e-8, 200, -0.5, 1.0);

    private USMarketConventions() {
    }
}
