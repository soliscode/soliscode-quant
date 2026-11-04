# SolisCode Quant releases

No release has been made yet.

## The version scheme

- `main` is `0.1-SNAPSHOT`.
- A release is `0.1.N`: one past the highest `v0.1.*` tag, starting at `0.1.1`. It is tagged `v0.1.N`.
- A release is installed into the local Maven repository (`~/.m2`) as `com.soliscode:<module>:0.1.N`, with the modules `quant-core`, `quant-collection`, `quant-test` and `quant-analytics`.
- Releases are local. Nothing is deployed to a remote repository, and tags are pushed only when the user asks.
- A release is made only when the user runs `/release`, never on a merge (the `release` skill).
- Until 0.1.1, public API may be broken freely where a task or its feature design calls for it, and each break is recorded under `## Unreleased` (the user's decision, #23; [java-conventions.md](docs/design/reference/java-conventions.md), "Public API").

Built (#3): the POM's version is `${revision}`, `0.1-SNAPSHOT` unless a release sets it, and the flatten plugin installs each POM with the version resolved. `scripts/release/release.sh` makes and records a release; it needs a green full verify recorded by `scripts/verify.sh` for the tree it releases ([build-and-test.md](docs/design/reference/build-and-test.md), "Releases").

## Entry format

Each release gets an entry, newest first, written by `release.sh`:

```markdown
## 0.1.N — YYYY-MM-DD

Commit `<hash>`. Full verify: Tests run: <n>, Failures: 0, Errors: 0.

Install coordinates: `com.soliscode:<module>:0.1.N`.

### Changes
- **<What a user of the libraries sees, in one sentence> (T-####).** <Detail: the types and methods, the old and new behaviour.>
```

As a task merges, it adds what a user of the libraries will see differently under `## Unreleased`, below. That covers new or changed public API, a changed calculation result, a removed or deprecated type, and a new dependency. At a release, the `release` skill writes the release's changes to a file, as bullets without a heading, starting from those under `## Unreleased`, and `release.sh --changes <file>` replaces `## Unreleased` with the release's entry made from that file.

## Unreleased

### Changes
- **The libraries are renamed (the import, commits `ef0ded7` and `7e499bf`).** The packages moved from `org.soliscode.*` to `com.soliscode.quant.*`, and the artifacts are now `com.soliscode:quant-core`, `quant-collection`, `quant-test` and `quant-analytics`. The builder, mutable, proxy and util packages moved from the collection module to `quant-core`. `SegmentedList` was removed, because it was unfinished.
- **`Builder.validate()` no longer throws by default (T-0002).** The default `com.soliscode.quant.core.builder.Builder.validate()` now performs no checks and returns `self()`, where it threw `UnsupportedOperationException`. A builder that can check its fields before building should override it.
- **`IndependenceDay.isObserved` is fixed (T-0002).** It returned `true` for July 4 on a weekend and `false` on a weekday, the reverse of the rule its `observedDateForYear` follows. `SifmaUSCalendar.isHoliday` used it for dates outside 2020–2060, so Independence Day was wrong there too.
- **`IterableTestOps.skipLastIterator` stops before the last element (T-0002).** It returned every element and then threw `NoSuchElementException`. `BreakableCollection`'s `CLEAR_SKIPS_LAST_ELEMENT` and `REMOVE_IF_SKIPS_LAST_ELEMENT` breaks use it.
- **`BreakableCollection` has two new breaks, and `removeIf` honours `CollectionMethods.RemoveIf` (T-0002).** `REMOVE_ALL_DOES_NOT_THROW_ON_NULL_COLLECTION` and `REMOVE_IF_DOES_NOT_THROW_ON_NULL_FILTER` make `removeAll(null)` and `removeIf(null)` return `false` instead of throwing. `removeIf` used to check support for `RemoveAll`. Its skip breaks now return `true` when they remove an element.
- **The libraries need Java 25 (T-0003).** The class files are Java 25's (`maven.compiler.release` 25, was 23), built without `--enable-preview`.
- **`ReverseListView.equals` follows the `List` contract (T-0004).** A reversed view (`Views.reverseList`, and `ReverseSortedListView`) used to compare equal to the list it reverses, while its hash code was that of the reversed order. It now equals a list with its own elements in its own order, the reverse of the original.
- **Utility and holder classes are `final` (T-0004).** `BondSpecs` (`quant-analytics`) is now `final` with a private constructor, so `new BondSpecs()` no longer compiles. `SetOps`, `MutableBoolean`, `MutableInteger` and `quant-test`'s `Assertions`, `AssertNotInstanceOf` and `AssertThrowsDifferent` are now `final`; they had only private constructors, so no caller could extend them.
- **`CollectionContractSupport.DEFAULT_SIZE` moved to `CollectionContractConfig` (T-0004).** `CollectionContractSupport` extends `CollectionContractConfig`, so `CollectionContractSupport.DEFAULT_SIZE` still compiles.
- **Constructor and setter parameters are renamed to `<name>Arg` (T-0004)**, where they had a field's name. Java callers are unaffected; the names show in the Javadoc.
- **`quant-test` moves to JUnit 6 (T-0003).** `quant-test` depends at compile scope on JUnit 6.1.3 (was 5.10.1): `junit-jupiter`, `junit-jupiter-api`, `junit-jupiter-params`, `junit-platform-commons` and `opentest4j` 1.3.0, now each declared. Its users' tests need JUnit 6. It no longer depends on the JUnit Platform test kit, which it did not use, and so no longer brings AssertJ with it.
- **JSpecify nullness replaces the JetBrains annotations (T-0005).** `org.jetbrains:annotations` is no longer a dependency; `org.jspecify:jspecify` 1.0.1 is, at compile scope. Every package is `@NullMarked`, so Kotlin and nullness checkers read unannotated types as non-null. What may be null is `@Nullable`: the not-found results of `SortedList` (`lower`, `floor`, `ceiling`, `higher`), `Series`, `TypedMap` and its navigable and sequenced forms, `BidirectionalMap`'s key lookups, `IterableOps`, `IteratorOps` and `CollectionOps` (`getFirst`, `getLast`, `findFirst`, `findLast`, `removeFirst`, `pollFirst`), `Scenario.getFactor`, and the methods of `quant-test`'s breakable collections whose breaks return null. `CollectionTestOps.listOf` takes null elements.
- **`Scenario.requireFactor` (T-0005).** New: it returns a factor the scenario holds, or throws `NoSuchElementException` naming the symbol. The bond, spread-quote and floating-payment analytics use it, so a scenario that lacks a factor they need is refused there instead of failing later with a `NullPointerException`. The OAS analysis of a bond with no options still needs no volatility: `OASAnalysis.getVolatility` is `@Nullable`, and null there.
- **Builders work without their optional settings (T-0005).** `ZeroCouponBond`'s and `MunicipalZeroCouponBond`'s builders without an option convention, and `YieldTermStructure.Builder` without a market, threw `NullPointerException`; they now build. `AbstractBond.Builder(BondSpec)` and `AbstractInstrument.Builder(InstrumentSpec)` start from the defaults the other constructors set, where they left every field null.
- **Yield to worst from a dirty price (T-0005).** The yield-to-worst calculations from a price ignored the price convention and always treated the price as clean, so a dirty price gave a wrong yield. They now use the convention; clean prices give the same results.
- **`AbstractLattice` before it is built (T-0005).** Reading a lattice before `buildLattice()` throws `IllegalStateException`, where `getRoot` returned null and the other getters threw `NullPointerException`. `AbstractCalendar`'s holiday index is published only once it is complete, so a calendar is safe to share between threads.
- **Option conventions compare options by value (T-0005).** Under `ExerciseStrategy.ALWAYS`, `CustomOptionConvention` exercises the first option of each class; an option equal to that first one now counts as it, where only the same instance did.
- **Hash codes of single-field values changed (T-0005).** Rates, option styles, embedded options, date adjustments, calendars and `YieldQuote` hash their one field directly instead of through `Objects.hash`. Equal values still have equal hash codes; the numbers differ.
- **Collection fixes (T-0005).** The default `Series.get` (used by subseries views and `SeriesProxy`) returns null, as documented, when no point is at or before the key, where it threw `NullPointerException`. `PreventNullsList.listIterator` returned null; it now returns an iterator that refuses null, and `replaceAll` works. `PreventNullsList` equals any list with the same elements, as `List.equals` requires, and `PreventNullsCollection` equals only itself, as `Collections.unmodifiableCollection` does. `TypedNavigableMap.descendingMap` returned null; it returns the map in descending order. `CollectonAsSet.removeAll` removed the argument as one element; it removes each of its elements. Two `SortedArrayList` constructors use the default capacity their Javadoc gives.
- **Removed (T-0005).** The protected no-argument constructor of `AbstractSeries.Point`, which left the key and value null, and `SegmentedArray.arrayCopy`, which always threw. Neither had callers.
- **`quant-test` changes (T-0005).** `SpliteratorContract.CHARACTERISTIC_VALUES` is an unmodifiable `List<Integer>`, where it was a public `int[]` any caller could change. `BreakableCollection`'s builders honour `doesNotSupport`, which they ignored. `test.util.IdentitySet.add` and `remove` return whether the set changed, where `add` always returned `true` and `remove` returned `true` for an element it did not hold.
- **`quant-test` assertion fixes (T-0019).** `CollectionAssertions.assertEquals` and `assertEqualsByIdentity` compared the expected elements with themselves, so they never failed; they now compare with `actual`. `Assertions.assertInstanceOf(Class, Object, Supplier)` asserted the opposite; it now asserts an instance-of, and the missing `assertNotInstanceOf(Class, Object, Supplier)` is added. The `Assertions.assertInstanceOfOnly` overloads are renamed `assertImplementsOnly`, the name of the overloads without a message, since they make the same check. `assertLessThan`'s parameters are renamed `(limit, actual)`: it passes when `actual` is less than `limit`, as before.
- **`SpliteratorContract` follows `Spliterator` (T-0019).** After `trySplit`, it requires each part's estimated size to be at most the size before (it required the remainder to be strictly smaller, which fails a spliterator of unknown size), gathers an ORDERED spliterator's split-off prefix first and checks its order, and checks only the elements, not their order, of a spliterator that is not ORDERED. It compares elements with `equals`, as `IteratorContract` does. `StreamContract` likewise checks the order of `stream()` and `parallelStream()` only when the collection's spliterator is ORDERED; it compared by identity, and in practice checked nothing.
- **Removed from `quant-test` (T-0019).** `CollectionTestOps.getGenericParameter`, which cannot find a generic parameter from an instance (generic types are erased) and returned the collection's own class, and `BreakableCollection`'s incompatible-type setting (`permitsIncompatibleTypes`, `setPermitsIncompatibleTypes`, the builders' `doesNotPermitIncompatibleTypes`), which relied on it, refused the wrong arguments and had no callers.
- **New versions of the compile-scope libraries (T-0003).** Apache Commons Lang 3.21.0 (was 3.13.0), StreamEx 0.9.0 (was 0.8.1) and the JetBrains annotations 26.1.0 (was 24.1.0). Apache Commons Math stays at 3.6.1.
