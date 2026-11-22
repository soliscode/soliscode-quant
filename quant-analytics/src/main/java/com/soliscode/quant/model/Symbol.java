/*
 * Copyright 2025 Evan Bergstrom
 * SPDX-License-Identifier: Apache-2.0
 */

package com.soliscode.quant.model;

import com.soliscode.common.collection.map.TypedKey;

/**
 * A key used to reference a market factor (*i.e.* instrument, curve, market data, *etc.*). Used by instruments
 * to access market factors from a {@link Scenario} during an analysis.
 *
 * @param <T> type of the market factor associated with the symbol.
 */
public class Symbol<T> extends TypedKey<String, T> {

    /**
     * Fields constructor for a {@code Symbol} object.
     * @param key the key.
     * @param valueClass the value class.
     */
    public Symbol(final String key, final Class<T> valueClass) {
        super(key, valueClass);
    }

    /**
     * Utility function for creating instances of `Symbol`.
     *
     * @param <V> the type of the value stored in the map for the key.
     * @param key the key.
     * @param valueClass The class object for the value class.
     * @return A new instance of `Symbol`
     * @throws NullPointerException if either the `name` or `valueClass` argument is null.
     */
    public static <V> Symbol<V> of(final String key, final Class<V> valueClass) {
        return new Symbol<>(key, valueClass);
    }

    /**
     * Creates a typed key for factors where the class is a generic type. This version of the method relaxes the
     * type checking for the class object, so the keys can be created for values where the type is a generic type.
     * <p>
     *
     * For example, trying to create a key with the `of()` method will fail:
     * ```java
     *      Symbol&lt;List&lt;Double>> key = Symbol.of("KeyName", List.class);
     * ```
     * Using his version of the method will succeed:
     * ```java
     *      Symbol&lt;List&lt;Double>> key = Symbol.ofGenericType("KeyName", List.class);
     * ```
     *
     * @param <V>        the type of the value stored in the map for the key.
     * @param key        the key.
     * @param valueClass the class that the value must be.
     * @return The typed key for the name and class.
     * @throws NullPointerException if either the {@code name} or {@code valueClass} argument is null.
     */
    @SuppressWarnings("unchecked")
    public static <V> Symbol<V> ofGenericType(final String key, final Class<?> valueClass) {
        return new Symbol<>(key, (Class<V>) valueClass);
    }
}
