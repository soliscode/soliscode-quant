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

package com.soliscode.quant.collection.view.filter;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import com.soliscode.quant.collection.view.mapping.MappedCollectionView;

import java.util.*;
import java.util.function.Predicate;

public class FilteredMapView<K,V> implements Map<K,V> {

    private final @NotNull Map<K,V> map;
    private final @NotNull Predicate<? super K> keyFilter;
    private final @NotNull Predicate<? super V> valueFilter;

    public FilteredMapView(final @NotNull Map<K, V> map, final @NotNull Predicate<? super K> keyFilter,
                           final @NotNull Predicate<? super V> valueFilter) {
        this.map = Objects.requireNonNull(map);
        this.keyFilter = Objects.requireNonNull(keyFilter);
        this.valueFilter = Objects.requireNonNull(valueFilter);
    }

    @Override
    public int size() {
        return entrySet().size();
    }

    @Override
    public boolean isEmpty() {
        return map.isEmpty() || entrySet().isEmpty();
    }

    @Override
    public boolean containsKey(Object key) {
        return  get(key) != null;
    }

    @Override
    public boolean containsValue(Object value) {
        return entrySet().stream().anyMatch((e) -> e.getValue().equals(value));
    }

    @Override
    public V get(Object key) {
        if (applyKeyFilter(key)) {
            V value = map.get(key);
            if (applyValueFilter(value)) {
                return value;
            }
        }
        return null;
    }

    @Override
    public V remove(Object key) {
        if (get(key) != null) {
            return map.remove(key);
        }
        return null;
    }

    @Override
    public void clear() {
        entrySet().clear();
    }

    @Override
    public @NotNull Set<K> keySet() {
        return new FilteredSetView<>(map.keySet(), this::applyKeyFilter);
    }

    @Override
    public @NotNull Collection<V> values() {
        return new MappedCollectionView<>(entrySet(), Entry::getValue);
    }

    @Override
    public @NotNull Set<Entry<K,V>> entrySet() {
        return new FilteredSetView<>(map.entrySet(), new EntryFilter());
    }

    @Override
    public boolean equals(Object o) {
        if (o == this) {
            return true;
        }
        if (o instanceof Map<?, ?> m) {
            return entrySet().equals(m.entrySet());
        }
        return false;
    }

    @Override
    public int hashCode() {
        int code = 0;
        for (Entry<K, V> entry : entrySet())
            code += entry.hashCode();
        return code;
    }

    @Override
    public void putAll(@NotNull Map<? extends K, ? extends V> m) {
        m.forEach(this::put);
    }

    @Nullable
    @Override
    public V put(K key, V value) {
        if (applyFilter(key, value)) {
            return map.put(key, value);
        }
        throw new IllegalArgumentException();
    }

    public @NotNull Predicate<? super K> getKeyFilter() {
        return keyFilter;
    }

    public @NotNull Predicate<? super V> getValueFilter() {
        return valueFilter;
    }

    protected boolean applyFilter(K k, V v) {
        return applyKeyFilter(k) && applyValueFilter(v);
    };

    @SuppressWarnings("unchecked")
    protected boolean applyKeyFilter(Object o) {
        try {
            return keyFilter.test((K) o);
        } catch (ClassCastException _) {
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    protected boolean applyValueFilter(Object o) {
        try {
            return valueFilter.test((V) o);
        } catch (ClassCastException _) {
            return false;
        }
    }

    protected boolean applyEntryFilter(Map.Entry<K,V> entry) {
        return keyFilter.test(entry.getKey()) && valueFilter.test(entry.getValue());
    }

    private class EntryFilter implements Predicate<Map.Entry<? super K,? super V>> {
        @Override
        public boolean test(Entry<? super K, ? super V> entry) {
            return applyKeyFilter(entry.getKey()) && applyValueFilter(entry.getValue());
        }
    }
}


