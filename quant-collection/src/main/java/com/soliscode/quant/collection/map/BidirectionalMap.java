package com.soliscode.quant.collection.map;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.function.BiFunction;
import java.util.function.Function;

public interface BidirectionalMap<K,V> extends Map<K,V> {

    K getKey(Object value);

    void removeValue(Object key);

    Set<V> valueSet();

    K getKeyOrDefault(Object value, K defaultKey);

    boolean replaceKey(V value, K oldKey, K newKey);

    K computeKeyIfAbsent(V value, Function<? super K, ? extends V> mappingFunction);

    K computeKeyIfPresent(V value, BiFunction<? super V, ? super K, ? extends K> remappingFunction);

    @Contract(mutates="this")
    default K computeKey(final V value, final @NotNull BiFunction<? super V, ? super K, ? extends K> remappingFunction) {
        Objects.requireNonNull(remappingFunction);
        K oldKey = getKey(value);

        K newKey = remappingFunction.apply(value, oldKey);
        if (newKey == null) {
            if (oldKey != null || containsValue(value)) {
                removeValue(value);
                return null;
            } else {
                return null;
            }
        } else {
            put(newKey, value);
            return newKey;
        }
    }

    @Contract(mutates="this")
    default K mergeKey(final V value, final K key,
                       final @NotNull BiFunction<? super K, ? super K, ? extends K> remappingFunction) {
        Objects.requireNonNull(remappingFunction);
        Objects.requireNonNull(value);
        K oldKey = getKey(value);
        K newKey = (oldKey == null) ? key :
                remappingFunction.apply(oldKey, key);
        if (newKey == null) {
            removeValue(value);
        } else {
            put(newKey, value);
        }
        return newKey;
    }
}
