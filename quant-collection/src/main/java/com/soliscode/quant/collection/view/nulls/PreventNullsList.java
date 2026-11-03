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

package com.soliscode.quant.collection.view.nulls;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.ListIterator;
import java.util.Objects;
import java.util.function.UnaryOperator;

import org.jetbrains.annotations.NotNull;

import com.soliscode.quant.collection.view.Views;

/// A view of an underlying list that refuses `null` elements.
///
/// @param <E> the class of the elements in the list.
public class PreventNullsList<E> extends PreventNullsCollection<E> implements List<E> {

    final List<E> list;

    /// Constructs a view of the specified list that refuses `null` elements.
    ///
    /// @param listArg the list to view.
    public PreventNullsList(final List<E> listArg) {
        super(listArg);
        this.list = listArg;
    }


    @Override
    public boolean addAll(final int index, final @NotNull Collection<? extends E> c) {
        return list.addAll(index, Views.filteredCollection(c, Objects::nonNull));
    }

    @Override
    public void replaceAll(final UnaryOperator<E> operator) {
        List.super.replaceAll(operator);
    }

    @Override
    public void sort(final Comparator<? super E> c) {
        list.sort(c);
    }

    @Override
    public E get(final int index) {
        // This could return a null.
        return list.get(index);
    }

    @Override
    public E set(final int index, final E element) {
        Objects.requireNonNull(element);
        return list.set(index, element);
    }

    @Override
    public void add(final int index, final E element) {
        Objects.requireNonNull(element);
        list.add(index, element);
    }

    @Override
    public E remove(final int index) {
        return list.remove(index);
    }

    @Override
    public int indexOf(final Object o) {
        Objects.requireNonNull(o);
        return list.indexOf(o);
    }

    @Override
    public int lastIndexOf(final Object o) {
        Objects.requireNonNull(o);
        return list.lastIndexOf(o);
    }

    @NotNull
    @Override
    public ListIterator<E> listIterator() {
        return null;
    }

    @NotNull
    @Override
    public ListIterator<E> listIterator(final int index) {
        return null;
    }

    @NotNull
    @Override
    public List<E> subList(final int fromIndex, final int toIndex) {
        return new PreventNullsList<>(list.subList(fromIndex, toIndex));
    }

    @Override
    public void addFirst(final E e) {
        Objects.requireNonNull(e);
        list.addFirst(e);
    }

    @Override
    public void addLast(final E e) {
        Objects.requireNonNull(e);
        list.addLast(e);
    }

    @Override
    public E getFirst() {
        // This could return a null.
        return list.getFirst();
    }

    @Override
    public E getLast() {
        // This could return a null.
        return list.getLast();
    }

    @Override
    public E removeFirst() {
        return list.removeFirst();
    }

    @Override
    public E removeLast() {
        return list.removeLast();
    }

    @Override
    public List<E> reversed() {
        return new PreventNullsList<>(list.reversed());
    }
}
