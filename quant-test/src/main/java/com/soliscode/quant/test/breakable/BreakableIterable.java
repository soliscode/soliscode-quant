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
package com.soliscode.quant.test.breakable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.Spliterator;
import java.util.function.Consumer;

import org.jetbrains.annotations.NotNull;

import com.soliscode.quant.test.OptionalMethod;
import com.soliscode.quant.test.contract.support.CollectionProviderSupport;
import com.soliscode.quant.test.provider.CollectionProvider;
import com.soliscode.quant.test.provider.CollectionProviders;
import com.soliscode.quant.test.provider.ObjectProvider;
import com.soliscode.quant.test.util.IterableTestOps;

/// An iterable that can be broken in well-defined ways in order to test collection utilities or testing classes.
///
/// # Breaks
/// The breaks that are supported for this class are listed in the description of the method that they impact.
/// In addition it supports the breaks in the [BreakableIterator] and [BreakableSpliterator] classes. Any iterator or
/// spliterator breaks that are added to this iterable will be passes along to iterator or spliterator instances that
/// are created.
///
/// Any breaks that are not listed in the supported classes can be added to an instance of `BreakableIterable`, but will
/// not have any impact on how it functions.
///
/// # Builder
/// Builder methods are provided to make declaring a broken collection easier, for example:
/// ```java
///     BreakableIterator<Integer> broken = Breakable.iterableOf(1, 2)
///         .addBreak(FOR_EACH_DOES_NOT_CALL_ACTION)
///         .setCharacteristics(ORDERED | SIZED | SUBSIZED)
///         .build();
/// ```
///
/// @author evanbergstrom
/// @param <E> The elements type for the `Iterable`.
/// @since 1.0
public class BreakableIterable<E> extends AbstractBreakable implements Iterable<E> {

    /// The method `forEach` does not call the action on any of the elements.
    /// @see BreakableIterable#forEach(Consumer)
    public static final Break FOR_EACH_DOES_NOT_CALL_ACTION =
            new Break("The method `forEach` does not call the action on any of the elements");

    /// The `forEach` method does not call the action on the first element.
    /// @see BreakableIterable#forEach(Consumer)
    public static final Break FOR_EACH_SKIPS_FIRST_ELEMENT =
            new Break("The `forEach` method does not call the action on the first element");

    /// The method `forEach` does not call the action on the last element.
    /// @see BreakableIterable#forEach(Consumer)
    public static final Break FOR_EACH_SKIPS_LAST_ELEMENT =
            new Break("The method `forEach` does not call the action on the last element.");

    /// The method `forEach` throws the wrong exception when passes a `null` action argument.
    /// @see BreakableIterable#forEach(Consumer)
    public static final Break FOR_EACH_THROWS_WRONG_EXCEPTION_FOR_NULL_ARGUMENT =
            new Break("The method `forEach` throws the wrong exception when passes a `null` action argument.");

    /// The default capacity for collections created by breakable classes.
    protected static final int DEFAULT_CAPACITY = 10;

    private final @NotNull Iterable<E> iterable;
    private final int characteristics;

    /// Creates and empty breakable iterable with no breaks. The spliterator for this iterable will have no
    /// characteristics set.
    public BreakableIterable() {
        super();
        this.iterable = new ArrayList<>();
        this.characteristics = 0;
    }

    /// Creates a breakable iterable from an existing instance.
    /// @param other the breakable iterator to copy.
    public BreakableIterable(final @NotNull BreakableIterable<E> other) {
        super(other);
        this.iterable = IterableTestOps.newList(other.iterable);
        this.characteristics = other.characteristics;
    }

    /// Creates a breakable iterable from an iterable.
    /// @param collection the iterator to use for the elements.
    public BreakableIterable(final @NotNull Collection<E> collection) {
        this(new ArrayList<>(collection), new HashSet<>(), 0);
    }

    /// Creates a breakable iterable with a set of breaks
    /// @param breaks the set of breaks to include.
    public BreakableIterable(final @NotNull Set<Break> breaks) {
        this(new ArrayList<>(), breaks, 0);
    }

    /// Creates a breakable iterable from another iterable with a set of breaks and characteristics specified by the
    /// other arguments.
    /// @param i the iterable to use for the elements.
    /// @param breaks the set of breaks to include.
    /// @param characteristicsArg the characteristics of the iterable.
    public BreakableIterable(final @NotNull Iterable<E> i, final @NotNull Collection<Break> breaks,
                             final int characteristicsArg) {
        super(breaks);
        this.iterable = i;
        this.characteristics = characteristicsArg;
    }

    /// {@inheritDoc}
    @Override
    public boolean equals(final Object obj) {
        if (obj == this) {
            return true;
        } else if (obj instanceof BreakableIterable<?> other) {
            return IterableTestOps.equals(iterable, other.iterable) && characteristics == other.characteristics;
        } else {
            return false;
        }
    }

    /// {@inheritDoc}
    @Override
    public int hashCode() {
        return iterable.hashCode();
    }

    /// {@inheritDoc}
    @Override
    public String toString() {
        return iterable.toString();
    }

    /// Implements the [iterator][Iterable#iterator] method from the [Iterable] interface.
    ///
    /// #Breaks
    /// This method can be broken using any of the breaks found in the [BreakableIterator] class.
    ///
    /// A collection that has any of these breaks can be constructed using the builder:
    /// ```java
    ///     Iterable<Integer> iterable = Breakable.iterableOf(1,2,3,4,5)
    ///         .withBreak(BreakableIterator.ITERATOR_IS_ALWAYS_EMPTY)
    ///         .build();
    /// ```
    /// @return An `Iterator` over the elements in this collection.
    @Override
    public @NotNull Iterator<E> iterator() {
        final BreakableIterator<E> iterator = new BreakableIterator<>(iterable.iterator(), breaks(), characteristics);
        unsupportedMethods().forEach(iterator::doesNotSupportMethod);
        return iterator;
    }

    /// Implements the [forEach][Iterable#forEach] method from the [Iterable] interface. This method can be broken
    /// using the following collection breaks:
    /// - [FOR_EACH_DOES_NOT_CALL_ACTION][BreakableIterable#FOR_EACH_DOES_NOT_CALL_ACTION]
    /// - [FOR_EACH_SKIPS_FIRST_ELEMENT][BreakableIterable#FOR_EACH_SKIPS_FIRST_ELEMENT]
    /// - [FOR_EACH_SKIPS_LAST_ELEMENT][BreakableIterable#FOR_EACH_SKIPS_LAST_ELEMENT]
    /// - [#FOR_EACH_THROWS_WRONG_EXCEPTION_FOR_NULL_ARGUMENT]
    ///
    /// A collection that has any of these breaks can be constructed using the builder:
    /// ```java
    ///     Collection<Integer> collection = Breakable.iterableOf(1,2,3,4,5)
    ///         .withBreak(FOR_EACH_DOES_NOT_CALL_ACTION)
    ///         .build();
    /// ```
    /// @param action The action to be performed for each element
    /// @throws NullPointerException if the specified action is null
    @Override
    public void forEach(final Consumer<? super E> action) {
        if (action == null) {
            if (hasBreak(FOR_EACH_THROWS_WRONG_EXCEPTION_FOR_NULL_ARGUMENT)) {
                throw new RuntimeException();
            }
        }
        if (!hasBreak(FOR_EACH_DOES_NOT_CALL_ACTION)) {
            if (hasBreak(FOR_EACH_SKIPS_FIRST_ELEMENT)) {
                Iterator<E> iterator = this.iterable.iterator();
                if (iterator.hasNext()) {
                    iterator.next();
                }
                while (iterator.hasNext()) {
                    action.accept(iterator.next());
                }
            } else if (hasBreak(FOR_EACH_SKIPS_LAST_ELEMENT)) {
                Iterator<E> iterator = this.iterable.iterator();
                while (iterator.hasNext()) {
                    E element = iterator.next();
                    if (iterator.hasNext()) {
                        action.accept(element);
                    }
                }
            } else {
                iterable.forEach(action);
            }
        }
    }

    /// Implements the [iterator][Iterable#spliterator] method from the [Iterable] interface. This method can be broken
    ///  using the following collection breaks:
    ///
    /// #Breaks
    /// This method can be broken using any of the breaks found in the [BreakableSpliterator] class.
    ///
    /// A iterable that has any of these breaks can be constructed using the builder:
    /// ```java
    ///     Iterable<Integer> iterable = Breakable.iterableOf()
    ///         .addElements(1,2,3,4,5)
    ///         .withBreak(SPLITERATOR_IS_ALWAYS_EMPTY)
    ///         .build();
    /// ```
    /// @return a `Spliterator` over the elements in this collection.Ø
    @Override
    public Spliterator<E> spliterator() {
        return new BreakableSpliterator<>(iterable.spliterator(), breaks(), characteristics);
    }

    /// returns the elements as an unbroken instance of `Iterable'
    /// @return an unbroken iterable.
    public @NotNull Iterable<E> unbroken() {
        return iterable;
    }

    /// Utility class for use by subclasses of `BreakableIterator` to make implementing a builder class easier.
    /// @param <B> the builder type
    /// @param <C> the breakable iterable type
    /// @param <E> the element type
    /// @author evanbergstrom
    /// @since 1.0
    protected abstract static class AbstractBuilder<B extends AbstractBuilder<B, C, E>, C extends BreakableIterable<E>,
            E> {

        /// The elements of the iterable being built.
        protected final @NotNull Collection<E> elements;
        /// The breaks to apply to the iterable being built.
        protected final @NotNull Set<Break> breaks;
        /// The optional methods that the iterable being built does not support.
        protected final @NotNull Set<OptionalMethod> unsupportedMethods;
        /// The spliterator characteristics of the iterable being built.
        protected int characteristics;

        /// Creates a builder with no elements, no breaks and no characteristics.
        public AbstractBuilder() {
            this(new ArrayList<>());
        }

        /// Creates a builder that adds elements to the collection provided, with no breaks and no characteristics.
        /// @param elementsArg the collection that holds the elements of the iterable being built.
        public AbstractBuilder(final @NotNull Collection<E> elementsArg) {
            this.elements = elementsArg;
            this.breaks = new HashSet<>();
            this.unsupportedMethods = new HashSet<>();
            this.characteristics = 0;
        }

        /// Creates a builder with a copy of the elements, breaks, unsupported methods and characteristics of another.
        /// @param other the builder to copy.
        protected AbstractBuilder(final @NotNull AbstractBuilder<B, C, E> other) {
            this.elements = new ArrayList<>(other.elements);
            this.breaks = new HashSet<>(other.breaks);
            this.unsupportedMethods = new HashSet<>(other.unsupportedMethods);
            this.characteristics = other.characteristics;
        }

        /// Returns this builder as its concrete type.
        /// @return this builder.
        public abstract B self();

        /// Creates a copy of this builder.
        /// @return a new builder with the same settings as this one.
        public abstract B copy();

        /// Creates a breakable iterable from the settings of this builder.
        /// @return the breakable iterable.
        public abstract C build();

        /// Adds a break to the iterable being built.
        /// @param aBreak the break to add.
        /// @return this builder.
        public final B addBreak(final @NotNull Break aBreak) {
            breaks.add(aBreak);
            return self();
        }

        /// Adds spliterator characteristics to the iterable being built. The characteristics are combined with any
        /// already set.
        /// @param characteristicsArg the characteristics to add.
        /// @return this builder.
        public final B setCharacteristics(final int characteristicsArg) {
            this.characteristics = this.characteristics | characteristicsArg;
            return self();
        }

        /// Adds the elements of an iterable to the iterable being built.
        /// @param i the elements to add.
        /// @return this builder.
        public final B addElements(final @NotNull Iterable<E> i) {
            for(final E e : i) {
                elements.add(e);
            }
            return self();
        }

        /// Adds elements to the iterable being built.
        /// @param e the elements to add.
        /// @return this builder.
        @SafeVarargs
        public final B addElements(final E... e) {
            Collections.addAll(elements, e);
            return self();
        }

        /// Marks an optional method as not supported by the iterable being built.
        /// @param method the method that is not supported.
        /// @return this builder.
        public final B doesNotSupport(final @NotNull OptionalMethod method) {
            unsupportedMethods.add(method);
            return self();
        }
    }

    /// Builder class for `BreakableIterator`.
    /// @param <E> The type of the elements.
    /// @author evanbergstrom
    /// @since 1.0
    public static class Builder<E> extends AbstractBuilder<Builder<E>, BreakableIterable<E>, E> {

        /// Creates a builder for `BreakableIterator`.
        public Builder() {
            super();
        }

        /// Copies a builder for `BreakableIterator`.
        /// @param other the builder to copy.
        public Builder(final @NotNull Builder<E> other) {
            super(other);
        }

        /// {@inheritDoc}
        @Override
        public Builder<E> self() {
            return this;
        }

        /// {@inheritDoc}
        @Override
        public Builder<E> copy() {
            return new Builder<>(this);
        }

        @Override
        public BreakableIterable<E> build() {
            BreakableIterable<E> iterator = new BreakableIterable<>(elements, breaks, characteristics);
            unsupportedMethods.forEach(iterator::doesNotSupportMethod);
            return iterator;
        }
    }

    /// Creates a collection provider for breakable iterables that have no breaks.
    /// @param elementProvider the provider of the elements.
    /// @param <E> the element type.
    /// @return the collection provider.
    public static <E> @NotNull CollectionProvider<E, BreakableIterable<E>> iterableProvider(
            final @NotNull ObjectProvider<E> elementProvider) {
        return CollectionProviders.from(
                BreakableIterable::new,
                BreakableIterable::new,
                BreakableIterable::new,
                elementProvider
        );
    }

    /// Creates a collection provider for breakable iterables that have a set of breaks.
    /// @param elementProvider the provider of the elements.
    /// @param breaks the breaks for each iterable the provider creates.
    /// @param <E> the element type.
    /// @return the collection provider.
    public static <E> @NotNull CollectionProvider<E, BreakableIterable<E>> iterableProvider(
            final @NotNull ObjectProvider<E> elementProvider,
            final @NotNull Set<Break> breaks) {
        return CollectionProviders.from(
                () -> new BreakableIterable<E>(new ArrayList<>(), breaks, 0),
                (o) -> new BreakableIterable<E>(o.iterable, breaks, o.characteristics),
                (c) -> new BreakableIterable<E>(c, breaks, 0),
                elementProvider
        );
    }

    /// Mixin interface that adds an implementation of the `provider()` method that provides instances of
    /// `BreakableIterable` that do not have any breaks applied.
    /// @param <E> the element type.
    public interface WithProvider<E> extends CollectionProviderSupport<E, BreakableIterable<E>>  {
        @Override
        public default @NotNull CollectionProvider<E, BreakableIterable<E>> provider() {
            return BreakableIterable.iterableProvider(elementProvider());
        }
    }
}
