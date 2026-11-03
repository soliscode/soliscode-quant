package com.soliscode.quant.test.contract.sequenced;

import java.util.SequencedCollection;

import com.soliscode.quant.test.contract.CollectionMethods;
import com.soliscode.quant.test.contract.collection.CollectionContract;

/// Test suite for classes that implement the [SequencedCollection] interface.
///
/// @param <E> The element type being tested.s
/// @param <C> The collection type being tested.
/// @author evanbergstrom
/// @see SequencedCollection
/// @since 1.0
public interface SequencedCollectionContract<E, C extends SequencedCollection<E>>
        extends CollectionContract<E, C>,
        AddFirstContract<E, C>,
        AddLastContract<E, C>,
        GetFirstContract<E, C>,
        GetLastContract<E, C>,
        RemoveFirstContract<E, C>,
        RemoveLastContract<E, C>,
        ReversedContract<E, C> {


    /// This method can be called when testing collection classes that do not permit modification.
    @Override
    default void doesNotSupportModification() {
        CollectionContract.super.doesNotSupportModification();
        doesNotSupportMethod(CollectionMethods.AddFirst);
        doesNotSupportMethod(CollectionMethods.AddLast);
        doesNotSupportMethod(CollectionMethods.RemoveFirst);
        doesNotSupportMethod(CollectionMethods.RemoveLast);
    }
}
