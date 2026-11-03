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

package com.soliscode.quant.collection;

import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;


/// This class consists exclusively of static methods that operate on or return iterables.
///
/// The methods of this class all throw a [NullPointerException] if the iterables or class objects provided to
/// them are `null`.
///
/// @author evanbergstrom
/// @since 1.0.0
public final class IterableOps {

    private IterableOps() {
    }


    public static <E> Stream<E> stream(final Iterable<E> i, boolean parallel) {
        return  StreamSupport.stream(i.spliterator(), parallel);
    }

    public static <E> Iterable<E> empty() {
        return new EmptyIterable<>();
    }

    private static class EmptyIterable<E> implements Iterable<E> {
        @Override
        @NotNull
        public Iterator<E> iterator() {
            return Collections.emptyIterator();
        }
    }


    public static <E> E findFirst(final @NotNull Iterable<E> iterable, final @NotNull Predicate<E> condition) {
        for (E e : iterable) {
            if (condition.test(e)) {
                return e;
            }
        }
        return null;
    }

    public static <E> E pollFirst(final @NotNull Iterable<E> iterable, final @NotNull Predicate<E> condition) {
        Iterator<E> i = iterable.iterator();
        while(i.hasNext()) {
            E e = i.next();
            if (condition.test(e)) {
                i.remove();
                return e;
            }
        }
        return null;
    }



    public static <E> Collection<E> asCollection(final Iterable<E> i) {
        if (i instanceof Collection) {
            return (Collection<E>) i;
        } else {
            Collection<E> s = new ArrayList<>();
            i.forEach(s::add);
            return s;
        }
    }

    public static <E> Set<E> asSet(final Iterable<E> i) {
        if (i instanceof Set) {
            return (Set<E>) i;
        } else {
        Set<E> s = new HashSet<>();
            i.forEach(s::add);
            return s;
        }
    }
}
