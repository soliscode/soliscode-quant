# SolisCode Quant releases

No release has been made yet.

## The version scheme

- `main` is `0.1-SNAPSHOT`.
- A release is `0.1.N`: one past the highest `v0.1.*` tag, starting at `0.1.1`. It is tagged `v0.1.N`.
- A release is installed into the local Maven repository (`~/.m2`) as `com.soliscode:<module>:0.1.N`, with the modules `quant-core`, `quant-collection`, `quant-test` and `quant-analytics`.
- Releases are local. Nothing is deployed to a remote repository, and tags are pushed only when the user asks.
- A release is made only when the user runs `/release`, never on a merge (the `release` skill).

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
- **New versions of the compile-scope libraries (T-0003).** Apache Commons Lang 3.21.0 (was 3.13.0), StreamEx 0.9.0 (was 0.8.1) and the JetBrains annotations 26.1.0 (was 24.1.0). Apache Commons Math stays at 3.6.1.
