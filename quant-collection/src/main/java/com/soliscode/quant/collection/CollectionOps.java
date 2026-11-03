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

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import com.soliscode.quant.collection.array.ArrayOps;
import com.soliscode.quant.collection.set.IdentitySet;

import java.util.*;
import java.util.function.Predicate;


/// This class consists exclusively of static utility methods that operate on or return collections.
///
/// @author evanbergstrom
/// @since 1.0.0
public final class CollectionOps {

    // TODO: Need to test to see what the max scan size should be.
    private static final int MAX_SCAN_SIZE = 3;

    private CollectionOps() {
    }

    // Collection operations

    /// Returns the number of elements in this iterable.  If this iterable contains more than `Integer.MAX_VALUE`
    /// elements, returns `Integer.MAX_VALUE`.
    ///
    /// @param i The iterable.
    /// @return the number of elements in this iterable.
    public static int size(final Iterable<?> i) {
        if (i instanceof Collection<?> c) {
            return c.size();
        } else {
            return IteratorOps.remainingSize(i.iterator());
        }
    }

    /// Returns `true` if the iterable contains no elements.
    ///
    /// @param i The iterable.
    /// @return `true` if the iterable contains no elements, `false` otherwise.
    public static boolean isEmpty(final Iterable<?> i) {
        if (i instanceof Collection<?> c) {
            return c.isEmpty();
        } else {
            return IteratorOps.isEmpty(i.iterator());
        }
    }

    public static Object[] toArray(final @NotNull Iterable<?> iterable) {
        if (iterable instanceof Collection<?> collection) {
            return collection.toArray();
        } else {
            final Object[] array = new Object[size(iterable)];
            ArrayOps.fill(array, iterable.iterator());
            return array;
         }
    }

    @SuppressWarnings("unchecked")
    public static <T> T[] toArray(final @NotNull Iterable<T> iterable, T[] array) {
        if (iterable instanceof Collection<?> collection) {
            return collection.toArray(array);
        } else {
            T[] result = array;
            int length = size(iterable);
            if (array.length < length) {
                result = (T[])java.lang.reflect.Array.newInstance(array.getClass().getComponentType(), length);
            }

            int end = ArrayOps.fill(result, iterable.iterator());
            if (end < result.length) {
                if (end < array.length) {
                    result[end] = null;
                }
            }
            return result;
        }
    }

    /// Returns `true` if this iterable contains the specified element. Returns `true` if and only if this
    /// iterable contains at least one element `e` such that `Objects.equals(o, e)`.
    ///
    /// @param i The iterable.
    /// @param o element whose presence in this iterable is to be tested
    /// @return {@code true} if this iterable contains the specified element, `false` otherwise.
    /// @throws ClassCastException if the type of the specified element is incompatible with this collection
    /// @throws NullPointerException if the specified element is null and this iterable does not permit null elements
    public static boolean contains(final Iterable<?> i, final Object o) {
        if (i instanceof Collection<?> c) {
            return c.contains(o);
        } else {
            return IteratorOps.contains(i.iterator(), o);
        }
    }

    /// Returns `true` if this iterable contains the specified element. Returns `true` if and only if this
    /// iterable contains this element by identity.
    ///
    /// @param i The iterable.
    /// @param o element whose presence in this iterable is to be tested
    /// @return `true` if this iterable contains the specified element, `false` otherwise.
    /// @throws ClassCastException if the type of the specified element is incompatible with this collection
    /// @throws NullPointerException if the specified element is null and this iterable does not permit null elements
    public static boolean containsByIdentity(final @NotNull Iterable<?> i, final Object o) {
        if (i instanceof IdentitySet<?> identity) {
            return identity.remove(o);
        }
        return IteratorOps.containsByIdentity(i.iterator(), o);
    }

    public static boolean containsAll(final @NotNull Iterable<?> iterable, @NotNull Collection<?> c) {
        if (iterable instanceof Collection<?> collection) {
            c = useFastContains(c);
            return collection.containsAll(c);
        }
        return IteratorOps.containsAll(iterable.iterator(), c);
    }

    public static boolean containsAllByIdentity(final @NotNull Iterable<?> iterable, final @NotNull Collection<?> c) {
        if (iterable instanceof IdentitySet<?> identity) {
            return identity.containsAll(c);
        }
        Collection<?> remaining = new IdentitySet<>(c);
        for(Object e : iterable) {
            remaining.remove(e);
        }
        return remaining.isEmpty();
    }

    @Contract(mutates="param1")
    public static boolean remove(final @NotNull Iterable<?> iterable, Object o) {
        if (iterable instanceof Collection<?> collection) {
            return collection.remove(o);
        }
        return  IteratorOps.remove(iterable.iterator(), o);
    }

    public static boolean removeAll(final @NotNull Iterable<?> iterable, @NotNull Collection<?> c) {
        c = useFastContains(c);
        if (iterable instanceof Collection<?> collection) {
            return collection.removeAll(c);
        }
        return IteratorOps.removeAll(iterable.iterator(), c);
    }

    /// Removed all the elements in a collection that have the same identity as the elements in another collection.
    /// @param iterable the iterable to remove the elements from
    /// @param c the collection of elements to remove.
    /// @return `true` if the collection was modified, `false` otherwise.
    public static boolean removeAllByIdentity(final @NotNull Iterable<?> iterable,
                                              final @NotNull Collection<?> c) {
        if (iterable instanceof IdentitySet<?> identity) {
            return identity.removeAll(c);
        }
        return IteratorOps.removeAllByIdentity(iterable.iterator(), c);
    }

    @Contract(mutates="param1")
    public static <E> boolean removeIf(final @NotNull Iterable<E> iterable,
                                       final @NotNull Predicate<? super E> filter) {
        if (iterable instanceof Collection<E> collection) {
            return collection.removeIf(filter);
        }
        return IteratorOps.removeIf(iterable.iterator(), filter);
    }

    public static <E> boolean retainAll(final @NotNull Iterable<E> iterable,
                                        @NotNull Collection<?> c) {
        if (iterable instanceof Collection<E> collection) {
            c = useFastContains(c);
            collection.retainAll(c);
        }
        return IteratorOps.retainAll(iterable.iterator(), c);
    }

    @Contract(mutates="param1")
    public static <E> boolean retainIf(final @NotNull Iterable<E> iterable,
                                       final @NotNull Predicate<? super E> filter) {
        if (iterable instanceof Collection<E> collection) {
            return collection.removeIf(Predicate.not(filter));
        }
        return IteratorOps.retainIf(iterable.iterator(), filter);
    }

    private static void clear(final @NotNull Iterable<?> iterable) {
        if (iterable instanceof Collection<?> collection) {
            collection.clear();
            return;
        }
        IteratorOps.clear(iterable.iterator());
    }

    // SequencedCollection operations

    public static <E> E getFirst(final @NotNull Iterable<E> iterable) {
        if (iterable instanceof SequencedCollection<E> sequenced) {
            return sequenced.getFirst();
        }
        return IteratorOps.getFirst(iterable.iterator());
    }

    public static <E> E getLast(final @NotNull Iterable<E> iterable) {
        if (iterable instanceof SequencedCollection<E> sequenced) {
            return sequenced.getLast();
        }
        return IteratorOps.getLast(iterable.iterator());
    }

    public static <E> E removeFirst(final @NotNull Iterable<E> iterable) {
        if (iterable instanceof SequencedCollection<E> sequenced) {
            return sequenced.removeFirst();
        }
        return IteratorOps.removeFirst(iterable.iterator());
    }

    // other operations

    public static <E> E findFirst(final @NotNull Iterable<E> iterable, final @NotNull Predicate<E> condition) {
        return IteratorOps.findFirst(iterable.iterator(), condition);
    }

    public static <E> E findLast(final @NotNull Iterable<E> iterable, final @NotNull Predicate<E> condition) {
        if (iterable instanceof SequencedCollection<E> sequenced) {
            return findFirst(sequenced.reversed(), condition);
        }
        return IteratorOps.findLast(iterable.iterator(), condition);
    }

    public static <E> E removeFirst(final @NotNull Iterable<E> iterable, final @NotNull Predicate<E> condition) {
        return IteratorOps.removeFirst(iterable.iterator(), condition);
    }


    // internal operations

    static <E> Collection<E> useFastContains(final @NotNull Collection<E> c) {
        if (!c.isEmpty() && !(c instanceof Set<?>) && c.size() <= MAX_SCAN_SIZE) {
            return new HashSet<>(c);
        }
        return c;
    }
}
