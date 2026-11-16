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

/// Immutable time series keyed by date: [DoubleDateSeries], with primitive `double` values, and [DateSeries], with
/// values of any type. Each holds its dates as sorted epoch days and is copied when it is built, so a lookup is a
/// binary search over a primitive array that allocates nothing.
@NullMarked
package com.soliscode.quant.time.series;

import org.jspecify.annotations.NullMarked;
