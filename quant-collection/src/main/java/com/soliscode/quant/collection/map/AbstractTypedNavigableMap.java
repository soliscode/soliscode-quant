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

import java.util.*;

/// Utility class to implement the [TypedNavigableMap] interface.
///
/// @param <K> The type of the keys for the map.
/// @author evanbergstrom
/// @since 1.0
public abstract class AbstractTypedNavigableMap<K> extends AbstractTypedSortedMap<K> implements TypedNavigableMap<K> {


    @Override
    protected abstract NavigableMap<TypedKey<K, ?>, Object> internalMap();

    @Override
    public Map.Entry<TypedKey<K, ?>, Object> lowerEntry(TypedKey<K, ?> key) {
        return internalMap().lowerEntry(key);
    }

    @Override
    public TypedKey<K, ?> lowerKey(TypedKey<K, ?> key) {
        return internalMap().lowerKey(key);
    }

    @Override
    public Map.Entry<TypedKey<K, ?>, ?> floorEntry(TypedKey<K, ?> key) {
        return internalMap().floorEntry(key);
    }

    @Override
    public TypedKey<K, ?> floorKey(TypedKey<K, ?> key) {
        return internalMap().floorKey(key);
    }

    @Override
    public Map.Entry<TypedKey<K, ?>, ?> ceilingEntry(TypedKey<K, ?> key) {
        return internalMap().ceilingEntry(key);
    }

    @Override
    public TypedKey<K, ?> ceilingKey(TypedKey<K, ?> key) {
        return internalMap().ceilingKey(key);
    }

    @Override
    public Map.Entry<TypedKey<K, ?>, ?> higherEntry(TypedKey<K, ?> key) {
        return internalMap().higherEntry(key);
    }

    @Override
    public TypedKey<K, ?> higherKey(TypedKey<K, ?> key) {
        return internalMap().higherKey(key);
    }

    @Override
    public TypedNavigableMap<K> descendingMap() {
        return null;
    }

    @Override
    public NavigableSet<TypedKey<K, ?>> navigableKeySet() {
        return internalMap().navigableKeySet();
    }

    @Override
    public NavigableSet<TypedKey<K, ?>> descendingKeySet() {
        return internalMap().descendingKeySet();
    }

    @Override
    public TypedNavigableMap<K> subMap(TypedKey<K, ?> fromKey, boolean fromInclusive, TypedKey<K, ?> toKey, boolean toInclusive) {
        return new TypedNavigableMapView<>(internalMap().subMap(fromKey, fromInclusive, toKey, toInclusive));
    }

    @Override
    public TypedNavigableMap<K> headMap(TypedKey<K, ?> toKey, boolean inclusive) {
        return new TypedNavigableMapView<>(internalMap().headMap(toKey, inclusive));
    }

    @Override
    public TypedNavigableMap<K> tailMap(TypedKey<K, ?> fromKey, boolean inclusive) {
        return new TypedNavigableMapView<>(internalMap().headMap(fromKey, inclusive));
    }

    private static class TypedNavigableMapView<K> extends AbstractTypedNavigableMap<K> {

        private final NavigableMap<TypedKey<K, ?>, Object> map;

        public TypedNavigableMapView(NavigableMap<TypedKey<K, ?>, Object> map) {
            this.map = map;
        }

        @Override
        protected NavigableMap<TypedKey<K, ?>, Object> internalMap() {
            return map;
        }

        @Override
        public TypedNavigableMap<K> subMap(TypedKey<K, ?> fromKey, boolean fromInclusive, TypedKey<K, ?> toKey, boolean toInclusive) {
            return new TypedNavigableMapView<>(map.subMap(fromKey, fromInclusive, toKey, toInclusive));
        }

        @Override
        public TypedNavigableMap<K> headMap(TypedKey<K, ?> toKey, boolean inclusive) {
            return new TypedNavigableMapView<>(map.headMap(toKey, inclusive));
        }

        @Override
        public TypedNavigableMap<K> tailMap(TypedKey<K, ?> fromKey, boolean inclusive) {
            return new TypedNavigableMapView<>(map.headMap(fromKey, inclusive));
        }

    }
}
