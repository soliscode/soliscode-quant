package com.soliscode.quant.collection.view.mapping;

import org.jetbrains.annotations.NotNull;
import com.soliscode.quant.collection.list.AbstractSortedList;
import com.soliscode.quant.collection.list.SortedList;

import java.util.Comparator;
import java.util.function.Function;

public class MappedSortedListView<E, R> extends AbstractSortedList<R> {

    private final SortedList<E> list;
    private final Function<? super E, ? extends R> mapper;

    public MappedSortedListView(final SortedList<E> list, final Function<? super E, ? extends R> mapper) {
        this.list = list;
        this.mapper = mapper;
    }

    @Override
    public R get(int index) {
        return mapper.apply(list.get(index));
    }

    @Override
    public int size() {
        return list.size();
    }

    @Override
    public @NotNull Comparator<? super R> comparator() {
        throw new UnsupportedOperationException();
    }
}
