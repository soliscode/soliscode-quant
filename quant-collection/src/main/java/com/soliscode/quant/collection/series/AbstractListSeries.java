package com.soliscode.quant.collection.series;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.ListIterator;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import com.soliscode.quant.collection.CollectionOps;
import com.soliscode.quant.collection.list.ListOps;
import com.soliscode.quant.collection.list.SortedList;
import com.soliscode.quant.collection.view.Views;

/// This class provides a partial implementation of the [Series] interface using a SortedList as the underlying data
/// store. It is used to minimize the effort required to implement this interface.
///
/// The programmer should generally provide a void (no argument) and collection constructor, as per the recommendation
/// in the {@link Collection} interface specification.
///
/// @param <K> The type of the key
/// @param <V> The type of the values
/// @author evanbergstrom
/// @since 1.0
public abstract class AbstractListSeries<K,V> extends AbstractSeries<K,V> {

    /// The sorted list that stores the points of this series.
    protected final @NotNull SortedList<Series.Point<K,V>> points;

    /// Creates a series stored in the given sorted list, with its points ordered by the natural ordering of their
    /// keys.
    ///
    /// @param pointsArg the sorted list that stores the points
    protected AbstractListSeries(final @NotNull SortedList<Series.Point<K,V>> pointsArg) {
        super();
        this.points = pointsArg;
    }

    /// Creates a series stored in the given sorted list, with its points ordered by their keys using the given
    /// comparator.
    ///
    /// @param pointsArg the sorted list that stores the points
    /// @param keyComparator the comparator that orders the keys
    protected AbstractListSeries(final @NotNull SortedList<Series.Point<K,V>> pointsArg,
                                 final @NotNull Comparator<? super K> keyComparator) {
        super(keyComparator);
        this.points = pointsArg;
    }

    @Override
    public int size() {
        return points.size();
    }

    /// {@inheritDoc}
    @Override
    public String toString() {
        return points.toString();
    }

    /// Adds a point to the series while maintain the ordering of the points by their coordinate.
    /// This will add the new point in the series while maintaining the sorted order of the
    /// points by their coordinate. If the point is added to the end of the series (i.e. the {@code coordinate} argument
    /// is higher than the coordinate for the last point in the series) it will add the point in \( O(1) \)
    /// (constant-time.) if the point is not at the end of the series, this method perform a binary search to find the
    /// insertion location, so will it will run in \( O(log(N)) \) time.
    ///
    /// @param p the new point to add.
    /// @return `true`
    /// @throws NullPointerException if the `point` argument is null.
    @Override
    public boolean add(final Series.Point<K,V> p) {
        return points.add(asPoint(p));
    }

    /// {@inheritDoc}
    @Override
    public boolean remove(final Object o) {
        return points.remove(o);
    }

    /// {@inheritDoc}
    @Override
    public boolean containsAll(@NotNull final Collection<?> c) {
        return CollectionOps.containsAll(points, c);
    }

    @Override
    public boolean removeAll(@NotNull final Collection<?> c) {
        return CollectionOps.removeAll(points, c);
    }

    @Override
    public boolean retainAll(@NotNull final Collection<?> c) {
        return CollectionOps.retainAll(points, c);
    }

    @Override
    public Series.Point<K,V> get(final int index) {
        return points.get(index);
    }

    @Override
    public Series.Point<K,V> set(final int index, final Series.Point<K,V> p) {
        return points.set(index, asPoint(p));
    }

    @Override
    public void add(final int index, final Series.Point<K,V> p) {
        points.add(index, asPoint(p));
    }

    @Override
    public Series.Point<K,V> remove(final int index) {
        return points.remove(index);
    }

    @Override
    @NotNull
    public ListIterator<Series.Point<K,V>> listIterator() {
        return points.listIterator();
    }

    @Override
    @NotNull
    public ListIterator<Series.Point<K,V>> listIterator(final int index) {
        return points.listIterator(index);
    }

    @Override
    public int indexOfKey(final @NotNull K key) {
        List<K> keyList = Views.mappedList(points, Series.Point::getKey);
        return ListOps.binarySearch(keyList, key, keyComparator());
    }

    @Contract(pure = true)
    @Override
    public int lowerKeyIndex(final @NotNull K key) {
        List<K> keyList = Views.mappedList(points, Series.Point::getKey);
        return ListOps.binaryLowerIndexSearch(keyList, key, keyComparator());
    }

    @Contract(pure = true)
    @Override
    public int higherKeyIndex(final @NotNull K key) {
        List<K> keyList = Views.mappedList(points, Series.Point::getKey);
        return ListOps.binaryHigherIndexSearch(keyList,key, keyComparator());
    }

    @Contract(pure = true)
    @Override
    public int floorKeyIndex(final @NotNull K key) {
        List<K> keyList = Views.mappedList(points, Series.Point::getKey);
        return ListOps.binaryFloorIndexSearch(keyList, key, keyComparator());
    }

    @Contract(pure = true)
    @Override
    public int ceilingKeyIndex(final @NotNull K key) {
        List<K> keyList = Views.mappedList(points, Series.Point::getKey);
        return ListOps.binaryCeilingIndexSearch(keyList, key, keyComparator());
    }
}
