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

package com.soliscode.quant.collection.map;

import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.function.BiFunction;
import java.util.function.Function;

public interface TypedMap<K> {

    /// Returns the number of key-value mappings in this map.  If the map contains more than `Integer.MAX_VALUE`
    /// elements, returns `Integer.MAX_VALUE`
    ///
    /// @return the number of key-value mappings in this map
    int size();

    boolean isEmpty();

    boolean containsKey(@NotNull TypedKey<K, ?> key);

    boolean containsValue(Object value);

    <V> V get(@NotNull TypedKey<K, V> key);

    <V> V put(@NotNull TypedKey<K, V> key, V value);

    <V> V remove(@NotNull TypedKey<K, V> key);

    void putAll(@NotNull TypedHashMap<K> other);

    void clear();

    @NotNull Set<TypedKey<K, ?>> keySet();

    @NotNull Collection<Object> values();

    @NotNull Set<Map.Entry<TypedKey<K, ?>, Object>> entrySet();

    <V> @NotNull Set<Map.Entry<TypedKey<K, ?>, V>> entrySet(@NotNull Class<V> valueClass);

    default <V> V getOrDefault(final @NotNull TypedKey<K, V> key, final V defaultValue) {
        final V v = get(key);
        return ((v != null) || containsKey(key)) ? v : defaultValue;
    }

    default <V> V putIfAbsent(final @NotNull TypedKey<K, V> key, final V value) {
        V v = get(key);
        if (v == null) {
            v = put(key, value);
        }
        return v;
    }

    default <V> boolean remove(final @NotNull TypedKey<K, V> key, final V value) {
        final Object currentValue = get(key);
        if (!Objects.equals(currentValue, value) || (currentValue == null && !containsKey(key))) {
            return false;
        } else {
            remove(key);
            return true;
        }
    }

    default <V> boolean replace(final @NotNull TypedKey<K, V> key, V oldValue, V newValue) {
        Object curValue = get(key);
        if (!Objects.equals(curValue, oldValue) || (curValue == null && !containsKey(key))) {
            return false;
        } else {
            put(key, newValue);
            return true;
        }
    }

    default <V> V replace(final @NotNull TypedKey<K, V> key, V value) {
        V currentValue = get(key);
        if ((currentValue != null) || containsKey(key)) {
            currentValue = put(key, value);
        }
        return currentValue;
    }

    default <V> V computeIfAbsent(final @NotNull TypedKey<K, V> key,
                                  @NotNull Function<? super K, ? extends V> mappingFunction) {
        Objects.requireNonNull(mappingFunction);
        final V value = get(key);
        if (value == null) {
            V newValue = mappingFunction.apply(key.getKey());
            if (newValue != null) {
                put(key, newValue);
                return newValue;
            }
        }
        return value;
    }

    default <V> V computeIfPresent(final @NotNull TypedKey<K, V> key,
                                   final @NotNull BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
        Objects.requireNonNull(remappingFunction);
        final V oldValue = get(key);
        if (oldValue != null) {
            V newValue = remappingFunction.apply(key.getKey(), oldValue);
            if (newValue != null) {
                put(key, newValue);
                return newValue;
            } else {
                remove(key);
                return null;
            }
        } else {
            return null;
        }
    }

    default <V> V compute(final @NotNull TypedKey<K, V> key,
                          final @NotNull BiFunction<? super K, ? super V, ? extends V> remappingFunction) {
        Objects.requireNonNull(remappingFunction);
        V oldValue = get(key);
        V newValue = remappingFunction.apply(key.getKey(), oldValue);
        if (newValue == null) {
            if (oldValue != null || containsKey(key)) {
                remove(key);
            }
            return null;
        } else {
            put(key, newValue);
            return newValue;
        }
    }
}
