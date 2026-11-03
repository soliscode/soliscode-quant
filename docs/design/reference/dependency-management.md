# Dependency management

Where versions are set, what the project depends on, and how to change a version.

## Where versions are set

Built (#3). The root `pom.xml` sets every version, and only it:
- its properties hold each library's and plugin's version (`<commons-lang3.version>` and the like);
- its `dependencyManagement` names every library, and the sibling modules at `${project.version}`; JUnit's versions come from its BOM (`org.junit:junit-bom`, imported), so the Jupiter and Platform artifacts agree;
- its `pluginManagement` names every plugin;
- the module POMs name artifacts without versions, and set no compiler level (`maven.compiler.release` 25 is the root's);
- the version itself is `${revision}`, `0.1-SNAPSHOT` (see [RELEASES.md](../../../RELEASES.md)).

Each module declares the libraries its code uses, at the scope it uses them; `mvn -B dependency:analyze` is clean but for what the root POM's configuration of it names, and one known case:
- `junit-jupiter` is declared for its engine, which the tests need only at run time;
- `quant-test` carries `junit-jupiter-params` at compile scope for its users, though its own main code does not use it;
- `quant-analytics` declares `quant-test` at test scope (architecture.md section 2) but its tests do not use it yet.

The Maven enforcer, at `validate`, refuses a build on a JDK older than 25 or a Maven older than 3.9, a dependency graph that does not converge (`dependencyConvergence`: two paths reaching different versions of one artifact), and a class found in two artifacts on one module's classpath (`banDuplicateClasses`, from `org.codehaus.mojo:extra-enforcer-rules`, a plugin dependency, not one the libraries carry). The rule sees a module's dependencies, not its own classes, so `scripts/verify.sh` also checks that no class is in two of the modules' jars.

## What the project depends on

Built. As of 2026-11-03, each at its current release on Maven Central (#3):

| Library | Version | Used by | Scope |
|---------|---------|---------|-------|
| Apache Commons Lang (`org.apache.commons:commons-lang3`) | 3.21.0 (was 3.13.0) | `quant-core`, `quant-analytics` | compile |
| Apache Commons Math (`org.apache.commons:commons-math3`) | 3.6.1 | `quant-analytics` | compile |
| StreamEx (`one.util:streamex`) | 0.9.0 (was 0.8.1); only `StreamEx.of` is used | `quant-analytics` | compile |
| JSpecify (`org.jspecify:jspecify`) | 1.0.1 | every module | compile. Replaced the JetBrains annotations in #5; also lifts the 1.0.0 that JUnit 6.1.3 brings |
| JUnit (`junit-jupiter`, `-api`, `-params`, `junit-platform-commons`), from `org.junit:junit-bom` | 6.1.3 (was 5.10.1; the user's decision on #3) | `quant-test` (compile: it is a test library), the others (test) | |
| OpenTest4J (`org.opentest4j:opentest4j`) | 1.3.0, the version JUnit 6.1.3 uses | `quant-test` | compile |
| AssertJ (`org.assertj:assertj-core`) | 3.27.7 (was 3.24.2) | the tests of `quant-core`, `quant-collection` and `quant-analytics` | test |

Before #3, `quant-test`'s main code used AssertJ (two calls of `org.assertj.core.util.Lists.newArrayList`, now `java.util.ArrayList`), and `quant-core` and `quant-collection` used it without declaring it: it reached them through the JUnit Platform test kit, which nothing used and #3 removed. Moving to JUnit 6 changed one test helper, `TestDataUtils` in `quant-analytics` (JUnit 6 makes `DefaultArgumentsAccessor` through `create`). Six of `quant-test`'s assertion classes (`AssertContains`, `AssertContainsAll`, `AssertContainsAllByIdentity`, `AssertContainsNone`, `AssertContainsNoneByIdentity`, `AssertDoesNotContain`) use `org.junit.platform.commons.util.StringUtils`, which JUnit marks internal.

Designed, the user's decisions of the design review of 2026-11-03 (#23):
- **Hipparchus replaces Apache Commons Math 3** (#30). Commons Math 3 has had no release since 3.6.1, in 2016; Hipparchus is its maintained fork, under the same Apache 2.0 licence. #30 takes its latest release on Maven Central, at compile scope in `quant-analytics`, the only module that uses Commons Math (20 main source files), with its version a root-POM property. Public signatures that carry Commons Math types change (`DerivativeStructure`, which Hipparchus makes through a `DSFactory`, and `UnivariateDifferentiableFunction`); each is recorded in `RELEASES.md`. Hipparchus's least-squares optimisers are the ones F-003's zero-OAS curve fit uses (#36).
- **Apache Commons Lang and StreamEx are removed** (#30), replaced with the JDK: Commons Lang is used in 2 main source files (`core.util.Initializer`, `math.algebra.DoubleCollectors`) and 1 test, StreamEx in 4 main source files and 2 tests.
- **JMH**, at its latest release, in the `quant-benchmarks` module only (#31). That module is never deployed or released, so JMH is no dependency of the libraries' users. JMH's licence is GPL 2.0 with the Classpath Exception, acceptable for that reason: nothing that carries it is distributed.

Plugins, Built (#3), at their current releases (the newest that are not Maven 4 betas): clean 3.5.0, resources 3.5.0, compiler 3.16.0, Surefire and its report 3.6.1 with the JUnit 5 tree reporter 2.2.0, jar 3.5.1, install 3.2.0, deploy 3.2.0, site 3.22.0, project-info-reports 3.9.0, Javadoc 3.12.0, Checkstyle plugin 3.6.0, JXR 3.6.0, dependency 3.11.0, enforcer 3.7.0 with extra-enforcer-rules 1.12.1, flatten 1.8.0, JaCoCo 0.8.16, OWASP dependency-check 13.0.0. The toolchains plugin is gone.

Every dependency comes from Maven Central. Nothing depends on another local project or a path outside the repository (constitution section 5).

## Changing a version

1. Change the version's property in the root POM only.
2. Read the library's release notes for changes in behaviour, and say what they are in the task.
3. Run the full verify (the `gates` skill).
4. If the change reaches users of the libraries (a new compile-scope dependency, or a changed version of one), record it under `## Unreleased` in `RELEASES.md`.

## Adding a dependency

A new compile-scope dependency is a decision for the user: it becomes a dependency of everyone who uses the libraries. Propose it with the reason, the licence and the alternatives. Test-scope dependencies need only the task's agreement.

## Security

Built (#3): OWASP dependency-check, advisory, in the `dependency-check` profile, reading the NVD key from the `NVD_API_KEY` environment variable (build-and-test.md, "Dependency check"). A key is never written in a file in the repository.
