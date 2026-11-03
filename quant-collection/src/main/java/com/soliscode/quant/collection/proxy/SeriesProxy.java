package com.soliscode.quant.collection.proxy;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import com.soliscode.quant.collection.list.SortedList;
import com.soliscode.quant.collection.series.Series;

/// This class proxies an original [Series] and passes all of the method calls through to it. Classes that extend it
/// only need to implement the methods where the behavior differs from the original series.
///
/// @param <K> the type of the keys
/// @param <V> the type of the values
public class SeriesProxy<K,V> extends SortedListProxy<Series.Point<K,V>> implements Series<K,V>{

    private final @NotNull Series<K,V> series;

    /// Creates a proxy that passes all methods called through to the original series.
    ///
    /// @param seriesArg the original series being proxied
    public SeriesProxy(final @NotNull Series<K, V> seriesArg) {
        super(seriesArg);
        this.series = seriesArg;
    }

    /// Returns the original series being proxied.
    ///
    /// @return the original series being proxied
    public Series<K,V> origin() {
        return series;
    }

    @Contract(pure = true)
    @Override
    public V get(final @NotNull K key) {
        return series.get(key);
    }

    @Contract(pure = true)
    @Override
    public K getKey(final int index) {
        return series.getKey(index);
    }

    @Contract(pure = true)
    @Override
    public V getValue(final int index) {
        return series.getValue(index);
    }

    @Override
    public int indexOfKey(final @NotNull K key) {
        return series.indexOfKey(key);
    }

    @Contract(mutates = "this")
    @Override
    public boolean add(final @NotNull K key, final V value) {
        return series.add(key, value);
    }

    @Contract(mutates = "this")
    @Override
    public V removeKey(final @NotNull K key) {
        return series.removeKey(key);
    }

    @Contract(mutates = "this")
    @Override
    public boolean removeKeys(final @NotNull Collection<K> keys) {
        return series.removeKeys(keys);
    }

    @Override
    public boolean retainKeys(final @NotNull Collection<K> keys) {
        return series.retainKeys(keys);
    }

    @Contract(pure = true)
    @Override
    public boolean containsKey(final @NotNull K key) {
        return series.containsKey(key);
    }

    @Contract(pure = true)
    @Override
    public Point<K, V> lowerPoint(final @NotNull K key) {
        return series.lowerPoint(key);
    }

    @Contract(pure = true)
    @Override
    public K lowerKey(final @NotNull K key) {
        return series.lowerKey(key);
    }

    @Contract(pure = true)
    @Override
    public int lowerKeyIndex(final @NotNull K key) {
        return series.lowerKeyIndex(key);
    }

    @Contract(pure = true)
    @Override
    public Point<K, V> higherPoint(final @NotNull K key) {
        return series.higherPoint(key);
    }

    @Contract(pure = true)
    @Override
    public K higherKey(final @NotNull K key) {
        return series.higherKey(key);
    }

    @Contract(pure = true)
    @Override
    public int higherKeyIndex(final @NotNull K key) {
        return series.higherKeyIndex(key);
    }

    @Contract(pure = true)
    @Override
    public Point<K, V> floorPoint(final @NotNull K key) {
        return series.floorPoint(key);
    }

    @Contract(pure = true)
    @Override
    public K floorKey(final @NotNull K key) {
        return series.floorKey(key);
    }

    @Contract(pure = true)
    @Override
    public int floorKeyIndex(final @NotNull K key) {
        return series.floorKeyIndex(key);
    }

    @Contract(pure = true)
    @Override
    public Point<K, V> ceilingPoint(final @NotNull K key) {
        return series.ceilingPoint(key);
    }

    @Contract(pure = true)
    @Override
    public K ceilingKey(final @NotNull K key) {
        return series.ceilingKey(key);
    }

    @Contract(pure = true)
    @Override
    public int ceilingKeyIndex(final @NotNull K key) {
        return series.ceilingKeyIndex(key);
    }

    @Override
    public @NotNull Series<K, V> subSeries(final int fromIndex, final int toIndex) {
        return series.subSeries(fromIndex, toIndex);
    }

    @Override
    public @NotNull Series<K, V> subSeries(final @NotNull K fromKey, final @NotNull K toKey) {
        return series.subSeries(fromKey, toKey);
    }

    @Override
    public @NotNull Series<K, V> subSeries(final @NotNull K fromKey, final boolean fromInclusive,
                                           final @NotNull K toKey, final boolean toInclusive) {
        return series.subSeries(fromKey, fromInclusive, toKey, toInclusive);
    }

    @Override
    public @NotNull Series<K, V> headSeries(final @NotNull K fromKey) {
        return series.headSeries(fromKey);
    }

    @Override
    public @NotNull Series<K, V> headSeries(final @NotNull K fromKey, final boolean inclusive) {
        return series.headSeries(fromKey, inclusive);
    }

    @Override
    public @NotNull Series<K, V> tailSeries(final @NotNull K toKey) {
        return series.tailSeries(toKey);
    }

    @Override
    public @NotNull Series<K, V> tailSeries(final @NotNull K toKey, final boolean inclusive) {
        return series.tailSeries(toKey, inclusive);
    }

    @Override
    public @NotNull SortedList<K> keys() {
        return series.keys();
    }

    @Override
    public @NotNull List<V> values() {
        return series.values();
    }

    @Override
    public @NotNull Comparator<? super K> keyComparator() {
        return series.keyComparator();
    }
}
