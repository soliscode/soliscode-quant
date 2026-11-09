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
/// Each US bond market's formulas for price from yield and yield from price (F-006, task #29): the street convention
/// of the Securities Industry Association's *Standard Securities Calculation Methods* for Treasuries in the secondary
/// market and for corporates and agencies, MSRB Rule G-33 for municipals, the Treasury's formulas of 31 CFR Part 356,
/// Appendix B, for notes and bonds at auction and for bills, and the yield to worst of MSRB Rule G-15.
///
/// The design is `docs/design/features/006-market-yield-conventions/`.
@NullMarked
package com.soliscode.quant.calc.convention;

import org.jspecify.annotations.NullMarked;
