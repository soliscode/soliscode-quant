# Build and test

How to build and test, what each gate is, and what the build does not have yet. All commands run from the repository root. Each part is marked **Built** or **Designed** (with the issue that builds it).

## Prerequisites

- Maven 3.9 or later.
- Today, Built: JDK 23 from the Oracle vendor, found through Maven toolchains. `~/.m2/toolchains.xml` needs an entry with `<version>23</version>` and `<vendor>oracle</vendor>`. The compiler runs with `--enable-preview`, but no preview feature is used: no class file is marked as using one. The tests run without it.
- Designed (#3): JDK 25 on the `PATH`, with no toolchains entry.
- Never print or change `~/.m2/settings.xml`. It holds credentials, and Maven reads it without being told to.

## Commands

Built:

```bash
mvn -B install                         # compile, test, install every module
mvn -B -pl <module> -am install        # one module and the modules it needs
mvn -B -pl <module> -Dtest='Class#method' test
```

Designed (#3, #4, #5), once the gates exist:

```bash
mvn -B -Djacoco.check.skip=true -DskipTests install   # the install gate: compile, Checkstyle, ErrorProne/NullAway
mvn -B verify                                         # everything: every test, the coverage checks, Javadoc
mvn -B -pl <module> checkstyle:check@validate         # Checkstyle on one module
```

**Never run two Maven builds at once.** They share `target/` and `~/.m2`.

## Tests today

Built. 5,140 tests in four modules on 2026-11-03, and every one passes: 1,081 in `quant-test`, 22 in `quant-core`, 53 in `quant-collection` and 3,984 in `quant-analytics`. The 55 that failed at the import were fixed by #2, which gives the reason for each. `mvn install` stops at the first module with a failure; `mvn -Dmaven.test.failure.ignore=true install` shows every module's result. That flag is for looking only: no gate may use it.

Surefire is 3.0.0, with the JUnit 5 tree reporter. Its `<includes>` holds an `<exclude>` by mistake, which Maven reads as one more include, of `**/Test*.java` (#3). So helpers whose names begin with `Test` run as tests. `TestableIterableOnlyTestContract` was one, and it caused 34 of the 55 failures at the import. #2 removed it; `IterableOnlyTest` holds its tests now.

## Static-analysis gates

| Gate | Phase | State |
|------|-------|-------|
| Checkstyle, `config/checkstyle/checkstyle.xml`, main and test sources, severity error | `validate` | Designed (#4). Today a root `checkstyle.xml` (the Sun rules at severity warning) is configured but never runs in the build, only in the `mvn site` report |
| Javadoc, `doclint` all, `failOnWarnings` | `verify` | Designed (#4) |
| ErrorProne and NullAway, in every module, with JSpecify | `compile` | Designed (#5) |
| JaCoCo `check`, one minimum per module (`jacoco.minimum.coverage`) | `verify` | Designed (#3). Today JaCoCo only reports |
| Maven enforcer: Java 25, Maven 3.9, dependency convergence, no duplicate classes | `validate` | Designed (#3) |
| OWASP dependency-check, key from `NVD_API_KEY` | on request, as a profile | Designed (#3). Today it is a report plugin |

### Definition of done

Once a gate is built, a change is done only with zero findings from it. ErrorProne findings print with an `errorprone.info` link and no `[WARNING]` prefix; count them with `grep -c 'errorprone.info' <log>`.

### Flags never to use

Without the user's approval in the current session: `-Dcheckstyle.skip=true`, `-Derrorprone.severity=WARN`, `-Dmaven.test.skip=true`, `-Dmaven.test.failure.ignore=true` in a gate, a `<SuppressionSingleFilter>` for one file, or `@SuppressWarnings("NullAway"|"checkstyle:...")` in main code. `-DskipTests` is fine for the install gate. The POM has no property that demotes a check, and none is added.

### When a gate fires on code you did not touch

Stop and tell the user the gate, the file and the count, and offer: (a) fix it in line, (b) a filed clean-up task (the default recommendation), (c) a narrow, time-boxed suppression with a filed task to remove it.

### ErrorProne in a module

Designed (#5). A module opts in with an empty `.errorprone` file in its root, which activates the root POM's `error-prone` profile for it. Every module is to opt in; `ls -a quant-*/.errorprone` lists those that have.

## Coverage

Built: JaCoCo 0.8.12 prepares its agent for the tests, so each module's tests write `target/jacoco.exec`. The root POM also runs `report-aggregate` at `verify`, but its report (`target/site/jacoco-aggregate/`) is empty. The root is a `pom` module with no dependencies on the others, and it builds first, so it has nothing to aggregate. A module's coverage comes from its own `jacoco.exec`, through `mvn -pl <module> jacoco:report` or `mvn site`. Designed (#3): a `check` at `verify` with each module's minimum set at its measured coverage, rounded down to 0.05, recorded here.

Measure performance with `-Djacoco.skip=true`, since the coverage agent slows the tests.

## Releases

Designed (#3). The version scheme is in [RELEASES.md](../../../RELEASES.md). `scripts/release/release.sh --changes <file>` makes a release: the next `0.1.N` after the highest `v0.1.*` tag. It refuses to run without a green full verify on record for the tree being released, then:
- installs the release into `~/.m2` with `-Drevision=0.1.N`;
- adds the release's entry to `RELEASES.md` and commits `Release 0.1.N`;
- tags `v0.1.N`, locally only.

Where the record of a green build is kept, and what writes it, is to be decided in #3 and written here. The `release` skill is the procedure. It writes the release's changes to a file, starting from `## Unreleased` in `RELEASES.md`, and `release.sh --changes <file>` replaces `## Unreleased` with the release's entry made from that file.

## Git hooks

Designed (#3). `scripts/install-git-hooks.sh` installs:
- a pre-commit hook that runs Checkstyle and compiles the modules with staged changes;
- a pre-push hook that refuses a push to `main` whose tip was committed with `--no-verify`.

## Site and reports

Configured, not checked since the import: `mvn site` is set up to produce Javadoc, a source cross-reference, the Checkstyle report, the JaCoCo report and the OWASP report. It has not been run here. Its Javadoc runs with `-Xdoclint:all`, and the OWASP report needs `NVD_API_KEY` in the environment and runs with `autoUpdate` off, so either may fail. The Javadoc pages also load a script from `polyfill.io`, a domain that served malicious code after it changed hands in 2024. #3 removes it. The Javadoc stylesheet is `src/main/javadoc/stylesheet.css`.

## What the build does not have

- No CI pipeline (`.gitlab-ci.yml`). The gates run locally.
- No deployment to a remote repository: releases are installed in `~/.m2` only.
