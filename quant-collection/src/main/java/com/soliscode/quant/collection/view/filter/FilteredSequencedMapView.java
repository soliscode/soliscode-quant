package com.soliscode.quant.collection.view.filter;

import java.util.Map;
import java.util.SequencedMap;
import java.util.function.Predicate;

import org.jetbrains.annotations.NotNull;

import com.soliscode.quant.collection.IterableOps;

/// A view of an underlying sequenced map that contains only the entries whose key satisfies a key filter and whose
/// value satisfies a value filter.
///
/// @param <K> the class of the keys in the map.
/// @param <V> the class of the values in the map.
public class FilteredSequencedMapView<K,V> extends FilteredMapView<K,V> implements SequencedMap<K,V> {

    private final SequencedMap<K, V> sequenced;

    /// Constructs a filtered view of the specified sequenced map using the provided key and value filters.
    ///
    /// @param sequencedArg the sequenced map that will be filtered.
    /// @param keyFilter the filter that the keys must satisfy.
    /// @param valueFilter the filter that the values must satisfy.
    /// @throws NullPointerException if the map or either filter is null.
    public FilteredSequencedMapView(final @NotNull SequencedMap<K, V> sequencedArg,
                                    final @NotNull Predicate<? super K> keyFilter,
                                    final @NotNull Predicate<? super V> valueFilter) {
        super(sequencedArg, keyFilter, valueFilter);
        this.sequenced = sequencedArg;
    }

    public SequencedMap<K, V> reversed() {
        return new FilteredSequencedMapView<>(sequenced.reversed(), getKeyFilter(), getValueFilter());
    }

    public Map.Entry<K, V> firstEntry() {
        return IterableOps.findFirst(entrySet(), this::applyEntryFilter);
    }

    public Map.Entry<K, V> lastEntry() {
        return IterableOps.findFirst(reversed().entrySet(), this::applyEntryFilter);
    }

    public Map.Entry<K, V> pollFirstEntry() {
        return IterableOps.pollFirst(entrySet(), this::applyEntryFilter);
    }

    public Map.Entry<K,V> pollLastEntry() {
        return IterableOps.pollFirst(reversed().entrySet(), this::applyEntryFilter);
    }

    // This could replace a value without returning it if the value does not satisfy the filter.
    public V putFirst(final K key, final V value) {
        if (applyFilter(key, value)) {
            V old = sequenced.putFirst(key, value);
            if (old != null && applyValueFilter(old)) {
                return old;
            }
            return null;
        }
        throw new IllegalArgumentException();
    }
}
