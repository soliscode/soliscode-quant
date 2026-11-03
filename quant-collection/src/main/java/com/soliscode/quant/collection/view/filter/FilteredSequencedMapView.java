package com.soliscode.quant.collection.view.filter;

import org.jetbrains.annotations.NotNull;
import com.soliscode.quant.collection.IterableOps;

import java.util.Map;
import java.util.SequencedMap;
import java.util.function.Predicate;

public class FilteredSequencedMapView<K,V> extends FilteredMapView<K,V> implements SequencedMap<K,V> {

    private final SequencedMap<K, V> sequenced;

    public FilteredSequencedMapView(final @NotNull SequencedMap<K, V> sequenced,
                                    final @NotNull Predicate<? super K> keyFilter,
                                    final @NotNull Predicate<? super V> valueFilter) {
        super(sequenced, keyFilter, valueFilter);
        this.sequenced = sequenced;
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
    public V putFirst(K key, V value) {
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
