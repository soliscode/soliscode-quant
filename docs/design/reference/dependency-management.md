# Dependency management

Where versions are set, what the project depends on, and how to change or add a dependency.

Related: [soliscode-parent's dependency-management.md](https://github.com/soliscode/soliscode-parent/blob/v1.1.0/docs/design/reference/dependency-management.md), which lists what the parent manages, and [build-and-test.md](build-and-test.md).

## Where versions are set

Built (#3, moved by #40). Four places, each for its own kind of version:
- **soliscode-parent 1.1.0** (0.1.19 until #89, 0.1.17 until #87, 0.1.14 until #85, 0.1.13 until #79, 0.1.8 until #76, 0.1.4 until #58, each move at the same versions of what this project uses; 0.1.9 to 0.1.13 added ArchUnit, JMH and the performance gate's libraries; 0.1.14 to 0.1.19 manage no new library this project uses; 0.1.19 adds maven-failsafe-plugin 3.6.1, which runs here and finds no `*IT` class) sets every third-party version but those only this project uses (the root POM's, below): its properties hold each library's and plugin's version, its `dependencyManagement` names each library (JUnit's through its BOM, `org.junit:junit-bom`, imported, so that the Jupiter and Platform artifacts agree), and its `pluginManagement` names each plugin, with `maven.compiler.release` 25. It manages one SolisCode library, its own `soliscode-performance-api`, which soliscode-test brings here at test scope, and adds its `soliscode-architecture` to every module at test scope for its architecture rules (since 0.1.9; build-and-test.md, "Gates"). Until #40 the root POM held all of this; the parent took it over at the same versions.
- **The root `pom.xml`** (`com.soliscode:soliscode-quant`) sets this project's own versions: `revision` (`0.2-SNAPSHOT`, see [RELEASES.md](../../../RELEASES.md)), the parent's `1.1.0`, and, in its `dependencyManagement`, the SolisCode libraries it uses: `com.soliscode:common-core` and `common-collection` at `${soliscode-common.version}` (1.0.0) and `com.soliscode:soliscode-test` at `${soliscode-test.version}` (1.0.0). Built (#30): it also manages the third-party libraries that no other child of soliscode-parent uses, each at a version property of its own: Hipparchus (`org.hipparchus:hipparchus-core`) at `${hipparchus.version}` (4.0.3). The rule (the user's decision, #30): a third-party library that only one child of soliscode-parent uses is managed in that project's root POM; one that several use is managed in the parent.
- **The module POM** names its dependencies without versions, and sets no plugin version or compiler level. It sets its `jacoco.minimum.coverage`, and a `<reporting>` section for `mvn site` (build-and-test.md, "What this project adds").
- **`.github/workflows/pages.yml`** names the versions outside Maven (Built, #89): the runner's image, `ubuntu-24.04`, and three GitHub actions, each pinned by its commit (`actions/checkout`, `upload-pages-artifact` and `deploy-pages`, by GitHub, with the version in a comment). It is not part of the build. It is the parent's, copied unchanged from its `v1.1.0` with `scripts/publish-javadoc.sh` and `scripts/pages-site.sh`, and changes with the next copy from the parent (`build-and-test.md`, "The published Javadoc"), never here alone. Until #89 `.gitlab-ci.yml` named the Javadoc job's image (#80).

The parent's enforcer, at `validate`, refuses a build on a JDK older than 25 or a Maven older than 3.9, a dependency graph that does not converge (`dependencyConvergence`: two paths reaching different versions of one artifact), and a class found in two artifacts on one module's class path (`banDuplicateClasses`, from `org.codehaus.mojo:extra-enforcer-rules`, a plugin dependency, not one the libraries carry). Since parent 0.1.19 (#87) it also refuses, in every scope and transitively, a dependency resolved older than one something depending on it asks for (`requireUpperBoundDeps`), a `LATEST`, `RELEASE` or version range (`banDynamicVersions`; a snapshot and a range with identical bounds, `[1.0]`, are allowed), and the banned artifacts (`commons-logging`, Log4j 1.x, JUnit 4 and Vintage, Joda-Time, the `javax.*` APIs that moved to `jakarta.*`); this project passes each. `requireUpperBoundDeps` fails when the resolved graph selects a version of a dependency below one that a path to it asks for, such as a version the parent manages that is older than one a SolisCode library, released on a newer parent, asks for. So a SolisCode library's version moves with `<parent>` or after it, never before: keep `<parent>` at least the parent that library was released with (the parent's own ordering rule for a move). The rule sees a module's dependencies, not its own classes, so `scripts/verify.sh` also checks that no class is in two of the modules' jars.

## What the project depends on

Built. `quant-analytics` declares each library its code uses, at the version the parent or the root sets:

| Library | Version | Scope | Why |
|---------|---------|-------|-----|
| `com.soliscode:common-core` (soliscode-common) | 1.0.0 (was 0.1.3, #89) | compile | `Preconditions`, `Initializer`, the builders (`Builder`, `NestedBuilder`, `NestedAdder`, `IncompleteBuilderException`). Was this project's `quant-core` until #40 |
| `com.soliscode:common-collection` (soliscode-common) | 1.0.0 (was 0.1.3, #89) | compile | `TypedHashMap`, `TypedKey`, `Views`, `ArrayOps`, `MappedListCursor`, `Compare` (and `Series` and `ParallelArraySeries` until #33, `ArraySeries` and `DateSeries` until #58). Was `quant-collection` until #40 |
| Hipparchus (`org.hipparchus:hipparchus-core`) | 4.0.3, the root POM's `hipparchus.version` (#30) | compile | The solvers, derivatives (`DerivativeStructure`) and their exceptions, in place of Apache Commons Math 3.6.1 (#30) |
| JSpecify (`org.jspecify:jspecify`) | 1.0.1 | compile | `@NullMarked` and `@Nullable` ([java-conventions.md](java-conventions.md), "Nullness"); at compile scope so that users' tools see them. Replaced the JetBrains annotations in #5 |
| `com.soliscode:soliscode-test` | 1.0.0 (was 0.1.3, #89) | test | Declared for the tests (architecture.md section 2), which do not use it yet. It replaces this project's `quant-test` (#40), which they did not use either |
| JUnit Jupiter (`junit-jupiter`, `-api`, `-params`), from `org.junit:junit-bom` | 6.1.3 (was 5.10.1; the user's decision on #3) | test | The tests; `junit-jupiter` is declared for its engine, which the tests need only at run time |
| AssertJ (`org.assertj:assertj-core`) | 3.27.7 (was 3.24.2, #3) | test | The tests' assertions |

Transitive, not declared: OpenTest4J 1.3.0, `apiguardian-api` 1.1.2, `junit-jupiter-engine` 6.1.3 (from `junit-jupiter`), and JUnit Platform Commons and Engine 6.1.3 (from JUnit and soliscode-test, which carries JUnit at compile scope as a test library), and Byte Buddy 1.18.3 (from AssertJ), and, since #76, the parent's `soliscode-architecture` (0.1.14 since #79, 0.1.17 since #85, 0.1.19 since #87, 1.1.0 since #89) with ArchUnit 1.5.1 (`archunit`, `archunit-junit5` and its `-api`, `-engine` and `-engine-api`) and `slf4j-api` 2.0.19, which ArchUnit brings, and, since #89, `soliscode-performance-api` 1.1.0 and HdrHistogram 2.2.2, which soliscode-test brings; all on the test class path only. A user of `quant-analytics` gets `common-core`, `common-collection`, Hipparchus and JSpecify; Hipparchus has no dependencies of its own. The licence gate lists all 24 dependencies, each Apache-2.0, EPL-2.0, MIT (`slf4j-api`) or BSD-2-Clause (HdrHistogram) (build-and-test.md, "Gates").

No main source imports soliscode-test, JUnit or AssertJ. `mvn -B dependency:analyze` lists what is used but not declared, or declared but not used; the parent's configuration of it ignores `junit-jupiter` (declared for its engine). On 2026-11-16 (#30) it reports one thing, the known case: soliscode-test is declared but not used.

Every dependency comes from Maven Central, and so, since #89, do the SolisCode artifacts: the parent (with `soliscode-build-tools`, which its gates read, and `soliscode-architecture`, its architecture rules), `common-core` and `common-collection`, and soliscode-test (build-and-test.md, "Prerequisites"; constitution section 5). Their `0.1.N` releases, which this project used until then, were installed in `~/.m2` only.

Built (#30), the user's decisions of the design review of 2026-11-03 (#23):
- **Hipparchus replaces Apache Commons Math 3.** Commons Math 3 has had no release since 3.6.1, in 2016; Hipparchus is its maintained fork, under the same Apache 2.0 licence. `hipparchus-core` 4.0.3, its latest release on Maven Central on 2026-11-16, is at compile scope in `quant-analytics`. No other child of soliscode-parent uses it, so its version is the root POM's ("Where versions are set"; the user's decision, #30). The public signatures that carried Commons Math types carry Hipparchus's (`DerivativeStructure`, which Hipparchus makes through a `DSFactory`, and `UnivariateDifferentiableFunction`, whose derivative method is generic over `Derivative`), and the solvers threw Hipparchus's `MathIllegalArgumentException` and `MathIllegalStateException`, told apart by their `LocalizedCoreFormats` specifier (the user's decision, #30), until F-001's #69 gave them `SolverException` (F-001 R-28); each is recorded in `RELEASES.md`. Hipparchus's least-squares optimisers, in `hipparchus-optim`, are the ones F-003's zero-OAS curve fit is to use (#36).
- **Apache Commons Lang and StreamEx are removed from `quant-analytics`**, replaced with the JDK. `common-core` no longer uses Commons Lang since its 0.1.3 (#58), so neither reaches `quant-analytics`'s users.

Designed, the user's decision of the same review:
- **JMH**, at its latest release, in the `quant-benchmarks` module only (#31). That module is never deployed or released, so JMH is no dependency of the libraries' users. JMH's licence is GPL 2.0 with the Classpath Exception, acceptable for that reason: nothing that carries it is distributed. The parent's licence gate and its management of JMH are #31's to settle in soliscode-parent.

## Changing a version

A third-party version the parent manages changes in soliscode-parent, not here:
1. The parent changes the version's property and releases a new `1.1.N`, by its own procedure.
2. This project moves to that release by changing `<parent>`'s `<version>` in the root `pom.xml`.
3. Read the library's release notes for changes in behaviour, and say what they are in the task.
4. Run the full verify (the `gates` skill).
5. Record it under `## Unreleased` in [RELEASES.md](../../../RELEASES.md) when it reaches users: a changed version of a compile-scope dependency does.

A SolisCode library's version changes here, in the root `pom.xml`'s `soliscode-common.version` or `soliscode-test.version`, to a release on Maven Central, with steps 3 to 5 above. So does a third-party library only this project uses, in its root-POM property (`hipparchus.version`), to a release on Maven Central. A change this project needs in soliscode-common, soliscode-test or soliscode-parent is made there: a task in that project, a release of it, and then a task here that moves to the release.

## Adding a dependency

A new compile-scope dependency is a decision for the user: it becomes a dependency of everyone who uses the libraries. Propose it with the reason, the licence and the alternatives, and prefer the JDK. A test-scope dependency needs only the task's agreement.

Built (soliscode/soliscode-parent#3; here #40). Every dependency, at any scope and with its transitive ones, must name an OSI-approved licence in its POM: the parent's licence gate fails the build at `validate` otherwise (build-and-test.md, "Gates"), and its allowed list and exceptions are in soliscode-build-tools, where this project cannot change them. A dependency the gate refuses needs an exception in soliscode-parent, in a task there, with its reason. The enforcer refuses a `system`-scope dependency, which the licence gate cannot check.

To add one, once agreed:
1. If the parent does not manage it and another child of soliscode-parent uses it too, it is added to the parent first (soliscode-parent's "Adding a managed dependency"), and released; then this project moves to that release. A library only this project uses, and a SolisCode library, is managed in the root `dependencyManagement` instead, with its version a root property (the user's decision, #30). If a second child comes to use it, it moves to the parent.
2. Declare it in the module that uses it, without a version, at the narrowest scope that works (`<scope>test</scope>` for a library only the tests use).
3. Run `mvn -B dependency:analyze` and the full verify. The enforcer's convergence rule and the licence gate must still pass.
4. Record a compile-scope addition under `## Unreleased` in `RELEASES.md`.

## Security

Built (#3, the parent's since #40): OWASP dependency-check, advisory, in the parent's `dependency-check` profile, reading the NVD key from the `NVD_API_KEY` environment variable (build-and-test.md, "Dependency check"). A key is never written in a file in the repository.
