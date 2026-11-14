# Dependency management

Where versions are set, what the project depends on, and how to change or add a dependency.

Related: [soliscode-parent's dependency-management.md](https://gitlab.com/soliscode/soliscode-parent/-/blob/v0.1.8/docs/design/reference/dependency-management.md), which lists what the parent manages, and [build-and-test.md](build-and-test.md).

## Where versions are set

Built (#3, moved by #40). Three places, each for its own kind of version:
- **soliscode-parent 0.1.8** (0.1.4 until #58, at the same third-party versions) sets every third-party version: its properties hold each library's and plugin's version, its `dependencyManagement` names each library (JUnit's through its BOM, `org.junit:junit-bom`, imported, so that the Jupiter and Platform artifacts agree), and its `pluginManagement` names each plugin, with `maven.compiler.release` 25. It manages no SolisCode library. Until #40 the root POM held all of this; the parent took it over at the same versions.
- **The root `pom.xml`** (`com.soliscode:soliscode-quant`) sets this project's own versions: `revision` (`0.1-SNAPSHOT`, see [RELEASES.md](../../../RELEASES.md)), the parent's `0.1.8`, and, in its `dependencyManagement`, the SolisCode libraries it uses: `com.soliscode:common-core` and `common-collection` at `${soliscode-common.version}` (0.1.3) and `com.soliscode:soliscode-test` at `${soliscode-test.version}` (0.1.3).
- **The module POM** names its dependencies without versions, and sets no plugin version or compiler level. It sets its `jacoco.minimum.coverage`, and a `<reporting>` section for `mvn site` (build-and-test.md, "What this project adds").

The parent's enforcer, at `validate`, refuses a build on a JDK older than 25 or a Maven older than 3.9, a dependency graph that does not converge (`dependencyConvergence`: two paths reaching different versions of one artifact), and a class found in two artifacts on one module's class path (`banDuplicateClasses`, from `org.codehaus.mojo:extra-enforcer-rules`, a plugin dependency, not one the libraries carry). The rule sees a module's dependencies, not its own classes, so `scripts/verify.sh` also checks that no class is in two of the modules' jars.

## What the project depends on

Built. `quant-analytics` declares each library its code uses, at the version the parent or the root sets:

| Library | Version | Scope | Why |
|---------|---------|-------|-----|
| `com.soliscode:common-core` (soliscode-common) | 0.1.3 (was 0.1.2, #58) | compile | `Preconditions`, `Initializer`, the builders (`Builder`, `NestedBuilder`, `NestedAdder`, `IncompleteBuilderException`). Was this project's `quant-core` until #40 |
| `com.soliscode:common-collection` (soliscode-common) | 0.1.3 (was 0.1.2, #58) | compile | `Series`, `ParallelArraySeries` (`ArraySeries` and `DateSeries` until #58), `TypedHashMap`, `TypedKey`, `Views`, `ArrayOps`, `MappedListCursor`, `Compare`. Was `quant-collection` until #40 |
| Apache Commons Lang (`org.apache.commons:commons-lang3`) | 3.21.0 (was 3.13.0, #3) | compile | `math.algebra.DoubleCollectors`, its one use (the test that used it, `InitializerTest`, moved to soliscode-common); `common-core` no longer depends on it, since its 0.1.3 |
| Apache Commons Math (`org.apache.commons:commons-math3`) | 3.6.1 | compile | The solvers and derivatives (20 main source files, 10 tests) |
| StreamEx (`one.util:streamex`) | 0.9.0 (was 0.8.1, #3); only `StreamEx.of` is used | compile | 4 main source files and 2 tests |
| JSpecify (`org.jspecify:jspecify`) | 1.0.1 | compile | `@NullMarked` and `@Nullable` ([java-conventions.md](java-conventions.md), "Nullness"); at compile scope so that users' tools see them. Replaced the JetBrains annotations in #5 |
| `com.soliscode:soliscode-test` | 0.1.3 (was 0.1.1, #58) | test | Declared for the tests (architecture.md section 2), which do not use it yet. It replaces this project's `quant-test` (#40), which they did not use either |
| JUnit Jupiter (`junit-jupiter`, `-api`, `-params`), from `org.junit:junit-bom` | 6.1.3 (was 5.10.1; the user's decision on #3) | test | The tests; `junit-jupiter` is declared for its engine, which the tests need only at run time |
| AssertJ (`org.assertj:assertj-core`) | 3.27.7 (was 3.24.2, #3) | test | The tests' assertions |

Transitive, not declared: OpenTest4J 1.3.0, `apiguardian-api` 1.1.2, `junit-jupiter-engine` 6.1.3 (from `junit-jupiter`), and JUnit Platform Commons and Engine 6.1.3 (from JUnit and soliscode-test, which carries JUnit at compile scope as a test library), and Byte Buddy 1.18.3 (from AssertJ), all on the test class path only. A user of `quant-analytics` gets `common-core`, `common-collection`, Commons Lang, Commons Math, StreamEx and JSpecify. The licence gate lists all 17 dependencies, each Apache-2.0 or EPL-2.0 (build-and-test.md, "Gates").

No main source imports soliscode-test, JUnit or AssertJ. `mvn -B dependency:analyze` lists what is used but not declared, or declared but not used; the parent's configuration of it ignores `junit-jupiter` (declared for its engine). On 2026-11-08 (#40) it reports one thing, the known case: soliscode-test is declared but not used.

Every third-party dependency comes from Maven Central. The SolisCode artifacts are released in `~/.m2` only: the parent (with `soliscode-build-tools`, which its gates read), `common-core` and `common-collection`, and soliscode-test (build-and-test.md, "Prerequisites"; constitution section 5).

Designed, the user's decisions of the design review of 2026-11-03 (#23):
- **Hipparchus replaces Apache Commons Math 3** (#30). Commons Math 3 has had no release since 3.6.1, in 2016; Hipparchus is its maintained fork, under the same Apache 2.0 licence. #30 takes its latest release on Maven Central, at compile scope in `quant-analytics`. The parent does not manage it, so #30 adds it there first ("Adding a dependency"). Public signatures that carry Commons Math types change (`DerivativeStructure`, which Hipparchus makes through a `DSFactory`, and `UnivariateDifferentiableFunction`); each is recorded in `RELEASES.md`. Hipparchus's least-squares optimisers are the ones F-003's zero-OAS curve fit uses (#36).
- **Apache Commons Lang and StreamEx are removed from `quant-analytics`** (#30), replaced with the JDK. `common-core` no longer uses Commons Lang since its 0.1.3 (#58), so once #30 removes it here, it reaches `quant-analytics`'s users no more.
- **JMH**, at its latest release, in the `quant-benchmarks` module only (#31). That module is never deployed or released, so JMH is no dependency of the libraries' users. JMH's licence is GPL 2.0 with the Classpath Exception, acceptable for that reason: nothing that carries it is distributed. The parent's licence gate and its management of JMH are #31's to settle in soliscode-parent.

## Changing a version

A third-party version changes in soliscode-parent, not here:
1. The parent changes the version's property and releases a new `0.1.N`, by its own procedure.
2. This project moves to that release by changing `<parent>`'s `<version>` in the root `pom.xml`.
3. Read the library's release notes for changes in behaviour, and say what they are in the task.
4. Run the full verify (the `gates` skill).
5. Record it under `## Unreleased` in [RELEASES.md](../../../RELEASES.md) when it reaches users: a changed version of a compile-scope dependency does.

A SolisCode library's version changes here, in the root `pom.xml`'s `soliscode-common.version` or `soliscode-test.version`, to a release installed in `~/.m2`, with steps 3 to 5 above. A change this project needs in soliscode-common, soliscode-test or soliscode-parent is made there: a task in that project, a release of it, and then a task here that moves to the release.

## Adding a dependency

A new compile-scope dependency is a decision for the user: it becomes a dependency of everyone who uses the libraries. Propose it with the reason, the licence and the alternatives, and prefer the JDK. A test-scope dependency needs only the task's agreement.

Built (soliscode/soliscode-parent#3; here #40). Every dependency, at any scope and with its transitive ones, must name an OSI-approved licence in its POM: the parent's licence gate fails the build at `validate` otherwise (build-and-test.md, "Gates"), and its allowed list and exceptions are in soliscode-build-tools, where this project cannot change them. A dependency the gate refuses needs an exception in soliscode-parent, in a task there, with its reason. The enforcer refuses a `system`-scope dependency, which the licence gate cannot check.

To add one, once agreed:
1. If the parent does not manage it, it is added to the parent first (soliscode-parent's "Adding a managed dependency"), and released; then this project moves to that release. A SolisCode library is managed in the root `dependencyManagement` instead, with its version a root property.
2. Declare it in the module that uses it, without a version, at the narrowest scope that works (`<scope>test</scope>` for a library only the tests use).
3. Run `mvn -B dependency:analyze` and the full verify. The enforcer's convergence rule and the licence gate must still pass.
4. Record a compile-scope addition under `## Unreleased` in `RELEASES.md`.

## Security

Built (#3, the parent's since #40): OWASP dependency-check, advisory, in the parent's `dependency-check` profile, reading the NVD key from the `NVD_API_KEY` environment variable (build-and-test.md, "Dependency check"). A key is never written in a file in the repository.
