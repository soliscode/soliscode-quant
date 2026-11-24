/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.pricing;

import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Supplier;

/// A memo of what the engine computes for a call and can reuse in the next (F-001 requirements R-40, design
/// sections 14, 19.7 and 20.3): the compiled cash flows and the lattices the lattice model builds, each under a key
/// of every input it is computed from. **This is the engine's one mutable type.** It is thread-safe, bounded by a
/// stated number of entries, and optional: [#none()] holds nothing. A result never depends on whether a value came
/// from the cache, since the cache holds only values the engine's pure functions produce.
///
/// A value is computed in full, outside the map, before it is published, so another thread never sees half a
/// value; two threads that miss the same key at once each compute it, and both return the one published first. Once
/// full, the cache evicts the oldest entry, in insertion order.
public final class PricingCache {

    private static final PricingCache NONE = new PricingCache(0);

    private final int maxEntries;
    private final ConcurrentHashMap<Object, Object> entries = new ConcurrentHashMap<>();
    private final Queue<Object> order = new ConcurrentLinkedQueue<>();
    // Publication, eviction and clear() hold it, so that the map and its insertion order agree; a value is computed
    // outside it.
    private final Object lock = new Object();

    private PricingCache(final int maxEntriesArg) {
        this.maxEntries = maxEntriesArg;
    }

    /// Returns the cache that holds nothing: every lookup computes its value.
    ///
    /// @return the empty cache.
    public static PricingCache none() {
        return NONE;
    }

    /// Returns a new cache bounded by a number of entries.
    ///
    /// @param maxEntries the most entries it holds.
    /// @return the cache.
    /// @throws IllegalArgumentException naming `maxEntries` if it is less than 1.
    public static PricingCache bounded(final int maxEntries) {
        if (maxEntries < 1) {
            throw new IllegalArgumentException("maxEntries must be at least 1: " + maxEntries);
        }
        return new PricingCache(maxEntries);
    }

    /// Returns the most entries the cache holds.
    ///
    /// @return the bound, 0 for [#none()].
    public int getMaxEntries() {
        return maxEntries;
    }

    /// Returns the number of entries the cache holds now.
    ///
    /// @return the number of entries.
    public int size() {
        return entries.size();
    }

    /// Removes every entry.
    public void clear() {
        synchronized (lock) {
            entries.clear();
            order.clear();
        }
    }

    /// Returns the value under a key, computing and publishing it if the cache has none. A computation that throws
    /// publishes nothing.
    ///
    /// @param <V>     the type of the value.
    /// @param key     the key: every input the value is computed from, compared by `equals`.
    /// @param type    the type of the value.
    /// @param compute computes the value.
    /// @return the value.
    /// @throws NullPointerException if an argument is `null`, or `compute` gives `null`.
    /// @throws ClassCastException if the value under the key is not a `V`.
    public <V> V get(final Object key, final Class<V> type, final Supplier<? extends V> compute) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(compute, "compute");
        if (maxEntries == 0) {
            return Objects.requireNonNull(compute.get(), "compute");
        }
        final Object found = entries.get(key);
        if (found != null) {
            return type.cast(found);
        }
        final V computed = Objects.requireNonNull(compute.get(), "compute");
        synchronized (lock) {
            final Object published = entries.get(key);
            if (published != null) {
                return type.cast(published);
            }
            // Evict first, so that the map never holds more than the bound, even for a moment.
            while (entries.size() >= maxEntries) {
                final Object oldest = order.poll();
                if (oldest == null) {
                    break;
                }
                entries.remove(oldest);
            }
            entries.put(key, computed);
            order.add(key);
        }
        return computed;
    }
}
