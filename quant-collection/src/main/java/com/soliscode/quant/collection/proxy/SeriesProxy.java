package com.soliscode.quant.collection.proxy;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import com.soliscode.quant.collection.list.SortedList;
import com.soliscode.quant.collection.series.Series;

import java.util.*;

public class SeriesProxy<K,V> extends SortedListProxy<Series.Point<K,V>> implements Series<K,V>{

    private final @NotNull Series<K,V> series;

    public SeriesProxy(@NotNull Series<K, V> series) {
        super(series);
        this.series = series;
    }

    public Series<K,V> origin() {
        return series;
    }

    @Contract(pure = true)
    @Override
    public V get(@NotNull K key) {
        return series.get(key);
    }

    @Contract(pure = true)
    @Override
    public K getKey(int index) {
        return series.getKey(index);
    }

    @Contract(pure = true)
    @Override
    public V getValue(int index) {
        return series.getValue(index);
    }

    @Override
    public int indexOfKey(@NotNull K key) {
        return series.indexOfKey(key);
    }

    @Contract(mutates = "this")
    @Override
    public boolean add(@NotNull K key, V value) {
        return series.add(key, value);
    }

    @Contract(mutates = "this")
    @Override
    public V removeKey(@NotNull K key) {
        return series.removeKey(key);
    }

    @Contract(mutates = "this")
    @Override
    public boolean removeKeys(@NotNull Collection<K> keys) {
        return series.removeKeys(keys);
    }

    @Override
    public boolean retainKeys(@NotNull Collection<K> keys) {
        return series.retainKeys(keys);
    }

    @Contract(pure = true)
    @Override
    public boolean containsKey(@NotNull K key) {
        return series.containsKey(key);
    }

    @Contract(pure = true)
    @Override
    public Point<K, V> lowerPoint(@NotNull K key) {
        return series.lowerPoint(key);
    }

    @Contract(pure = true)
    @Override
    public K lowerKey(@NotNull K key) {
        return series.lowerKey(key);
    }

    @Contract(pure = true)
    @Override
    public int lowerKeyIndex(@NotNull K key) {
        return series.lowerKeyIndex(key);
    }

    @Contract(pure = true)
    @Override
    public Point<K, V> higherPoint(@NotNull K key) {
        return series.higherPoint(key);
    }

    @Contract(pure = true)
    @Override
    public K higherKey(@NotNull K key) {
        return series.higherKey(key);
    }

    @Contract(pure = true)
    @Override
    public int higherKeyIndex(@NotNull K key) {
        return series.higherKeyIndex(key);
    }

    @Contract(pure = true)
    @Override
    public Point<K, V> floorPoint(@NotNull K key) {
        return series.floorPoint(key);
    }

    @Contract(pure = true)
    @Override
    public K floorKey(@NotNull K key) {
        return series.floorKey(key);
    }

    @Contract(pure = true)
    @Override
    public int floorKeyIndex(@NotNull K key) {
        return series.floorKeyIndex(key);
    }

    @Contract(pure = true)
    @Override
    public Point<K, V> ceilingPoint(final @NotNull K key) {
        return series.ceilingPoint(key);
    }

    @Contract(pure = true)
    @Override
    public K ceilingKey(@NotNull K key) {
        return series.ceilingKey(key);
    }

    @Contract(pure = true)
    @Override
    public int ceilingKeyIndex(@NotNull K key) {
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
