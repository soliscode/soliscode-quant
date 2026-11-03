# SolisCode Quant releases

No release has been made yet.

## The version scheme

- `main` is `0.1-SNAPSHOT`.
- A release is `0.1.N`: one past the highest `v0.1.*` tag, starting at `0.1.1`. It is tagged `v0.1.N`.
- A release is installed into the local Maven repository (`~/.m2`) as `com.soliscode:<module>:0.1.N`, with the modules `quant-core`, `quant-collection`, `quant-test` and `quant-analytics`.
- Releases are local. Nothing is deployed to a remote repository, and tags are pushed only when the user asks.
- A release is made only when the user runs `/release`, never on a merge (the `release` skill).

Designed (#3): the POM's `${revision}` with the flatten plugin, and `scripts/release/release.sh`, which makes and records a release. Until #3 is done, the POM's version is a fixed `0.1-SNAPSHOT` and no release can be made.

## Entry format

Each release gets an entry, newest first, written by `release.sh`:

```markdown
## 0.1.N — YYYY-MM-DD

Commit `<hash>`. Full verify: Tests run: <n>, Failures: 0, Errors: 0.

Install coordinates: `com.soliscode:<module>:0.1.N`.

### Changes
- **<What a user of the libraries sees, in one sentence> (T-####).** <Detail: the types and methods, the old and new behaviour.>
```

As a task merges, it adds what a user of the libraries will see differently under `## Unreleased`, below. That covers new or changed public API, a changed calculation result, a removed or deprecated type, and a new dependency. At a release, the `release` skill writes the release's changes to a file, starting from `## Unreleased`, and `release.sh --changes <file>` replaces `## Unreleased` with the release's entry made from that file.

## Unreleased

### Changes
- **The libraries are renamed (the import, commits `ef0ded7` and `7e499bf`).** The packages moved from `org.soliscode.*` to `com.soliscode.quant.*`, and the artifacts are now `com.soliscode:quant-core`, `quant-collection`, `quant-test` and `quant-analytics`. The builder, mutable, proxy and util packages moved from the collection module to `quant-core`. `SegmentedList` was removed, because it was unfinished.
- **`Builder.validate()` no longer throws by default (T-0002).** The default `com.soliscode.quant.core.builder.Builder.validate()` now performs no checks and returns `self()`, where it threw `UnsupportedOperationException`. A builder that can check its fields before building should override it.
- **`IndependenceDay.isObserved` is fixed (T-0002).** It returned `true` for July 4 on a weekend and `false` on a weekday, the reverse of the rule its `observedDateForYear` follows. `SifmaUSCalendar.isHoliday` used it for dates outside 2020–2060, so Independence Day was wrong there too.
- **`IterableTestOps.skipLastIterator` stops before the last element (T-0002).** It returned every element and then threw `NoSuchElementException`. `BreakableCollection`'s `CLEAR_SKIPS_LAST_ELEMENT` and `REMOVE_IF_SKIPS_LAST_ELEMENT` breaks use it.
- **`BreakableCollection` has two new breaks, and `removeIf` honours `CollectionMethods.RemoveIf` (T-0002).** `REMOVE_ALL_DOES_NOT_THROW_ON_NULL_COLLECTION` and `REMOVE_IF_DOES_NOT_THROW_ON_NULL_FILTER` make `removeAll(null)` and `removeIf(null)` return `false` instead of throwing. `removeIf` used to check support for `RemoveAll`. Its skip breaks now return `true` when they remove an element.
