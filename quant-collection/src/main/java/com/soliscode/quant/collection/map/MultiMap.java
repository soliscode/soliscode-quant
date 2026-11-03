package com.soliscode.quant.collection.map;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.io.Serializable;
import java.util.*;

/// An object that maps keys to collections of values.
///
/// @param <K> the type of keys maintained by this map
/// @param <V> the type of mapped values
/// @author evanbergstrom
/// @since 1.0
public interface MultiMap<K, V> {

    /// Returns the number of key to value collection mappings in this map.  If the map contains more than
    /// `Integer.MAX_VALUE` keys, returns `Integer.MAX_VALUE`.
    ///
    /// @return the number of key-value mappings in this map
    /// @complexity _constant time_
    @Contract(pure=true)
    int size();

    /// Returns `true` if this map contains no key to value collection mappings.
    ///
    /// @return `true` if this map contains no key to value collection mappings.
    /// @complexity _constant time_
    @Contract(pure=true)
    boolean isEmpty();

    /// Checks if this map contains a mapping for the specified key.
    ///
    /// @param key the key whose presence in this map is to be tested
    /// @return `true` if this map contains a mapping for the specified key, `false` otherwise
    /// @throws ClassCastException if the specified key's type is incompatible with this map
    /// @throws NullPointerException if the specified key is `null` and this map does not allow `null` keys
    boolean containsKey(Object key);

    /// Returns `true` if this map contains one or more keys mapped to the specified value.
    ///
    /// @param value the value whose presence in this map is to be tested
    /// @return `true` if this map maps one or more keys to the specified value, `false` otherwise
    /// @throws ClassCastException if the specified value's type is incompatible with this map.
    /// @throws NullPointerException if the specified value is `null` and this map does not permit `null` values.
    boolean containsValue(Object value);

    boolean containsMapping(Object key, Object value);

    /// Returns all of the values to which the specified key is mapped, or an empty collection if this map contains no
    /// mapping for the key.
    /// @param key the key whose associated value is to be returned
    /// @return the values to which the specified key is mapped, or an empty collection if this map contains no mapping
    /// for the key
    /// @throws ClassCastException if the key is of an inappropriate type for this map.
    /// @throws NullPointerException if the specified key is null and this map does not permit null keys.
    @NotNull Collection<V> get(Object key);

    @Contract(mutates="this")
    void put(K key, V value);

    void putAll(K key, Collection<V> value);

    Collection<V> remove(Object key);

    Collection<V> removeMapping(Object key, Object value);

    void putAll(MultiMap<? extends K, ? extends V> m);

    void clear();

    @NotNull Set<K> keySet();

    @NotNull Collection<V> values();

    @NotNull Set<MultiMap.Entry<K,V>> entrySet();

    interface Entry<K,V> {

        K getKey();

        Collection<V> getValues();

        boolean equals(Object o);

        int hashCode();

        static <K extends Comparable<? super K>, V> Comparator<Map.Entry<K, V>> comparingByKey() {
            return (Comparator<Map.Entry<K, V>> & Serializable)
                    (c1, c2) -> c1.getKey().compareTo(c2.getKey());
        }

        static <K, V extends Comparable<? super V>> Comparator<Map.Entry<K, V>> comparingByValue() {
            return (Comparator<Map.Entry<K, V>> & Serializable)
                    (c1, c2) -> c1.getValue().compareTo(c2.getValue());
        }
    }

    boolean equals(Object o);

    int hashCode();


}
