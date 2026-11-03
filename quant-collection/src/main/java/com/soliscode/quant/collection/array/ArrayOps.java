/*
 * Copyright 2024 Evan Bergstrom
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

package com.soliscode.quant.collection.array;

import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Array;
import java.util.Iterator;
import java.util.function.IntFunction;

/// Utility class for arrays. This contains methods not available in {@link java.util.Arrays}
///
/// @author evanbergstrom
/// @since 1.0.0
public final class ArrayOps {

    private ArrayOps() {
    }

    @SuppressWarnings("unchecked")
    public static <T> IntFunction<T[]> generator(Class<T> componentType) {
        return size -> (T[]) Array.newInstance(componentType, size);
    }

    @SuppressWarnings("unchecked")
    public static <T> IntFunction<T[]> generator(T[] example) {
        return size -> (T[]) Array.newInstance(example.getClass().getComponentType(), size);
    }

    public static <T> void fill(@NotNull T[] array, T value) {
        fill(array, 0, array.length, value);
    }

    public static <T> void fill(@NotNull T[] array, int start, int end, T value) {
        for (int i=0; i < end; i++) {
            array[i] = value;
        }
    }

    public static <T> int fill(@NotNull T[] array, Iterator<? extends T> source) {
        return fill(array, 0, source);
    }

    @SuppressWarnings("unchecked")
    public static <T> int fill(@NotNull T[] array, int start, Iterator<? extends T> source) {
        int i = start;
        while (source.hasNext()) {
            array[i] = source.next();
            i++;
        }
        return i;
    }

    public static <T> T[] reverse(T[] a) {
        int limit = a.length / 2;
        for (int i = 0, j = a.length - 1; i < limit; i++, j--) {
            T t = a[i];
            a[i] = a[j];
            a[j] = t;
        }
        return a;
    }

    /// Creates a jagged array that is "triangular". The number of elements in each array in the second dimension is
    /// the same as it's position (starting from 1) in the first dimension.
    ///
    /// For example for an array of size four, the equivalent code would be:
    /// ```java
    ///     E[4][] = new E[4][];
    ///     E[0][] = new E[1];
    ///     E[1][] = new E[2];
    ///     E[2][] = new E[3];
    ///     E[3][] = new E[4];
    /// ```
    ///
    /// The elements in the arrays will not be initialized with objects.
    ///
    /// @param <E>       The array element type
    /// @param type      The type of the array element.
    /// @param height    The height (first dimension) of the triangular array
    /// @return          A Triangular (jagged) array.
    @SuppressWarnings("unchecked")
    public static <E> E[][] triangularArray(final Class<?> type, final int height) {
        // This is technically not safe.
        E[][] levels =  (E[][]) Array.newInstance(type.arrayType(), height);
        for (int i = 0; i < height; i++) {
            levels[i] = (E[]) Array.newInstance(type, i + 1);
        }
        return levels;
    }
}
