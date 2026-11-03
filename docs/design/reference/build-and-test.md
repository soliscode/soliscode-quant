# Build and test

How to build and test, what each gate is, and what the build does not have yet. All commands run from the repository root. Each part is marked **Built** or **Designed** (with the issue that builds it).

## Prerequisites

- Maven 3.9 or later.
- Built (#3): JDK 25 on the `PATH` (`maven.compiler.release` 25), with no toolchains entry. No preview feature is used, so the build has no `--enable-preview`. The enforcer refuses an older JDK or Maven.
- Never print or change `~/.m2/settings.xml`. It holds credentials, and Maven reads it without being told to.

## Commands

Built (#3):

```bash
mvn -B -Djacoco.check.skip=true -DskipTests install   # the install gate: enforcer, Checkstyle, compile, tests compiled not run, Javadoc
scripts/verify.sh                                     # the full verify from clean, recorded for releases
mvn -B verify                                         # the same build, unrecorded: every test, the coverage checks
mvn -B install                                        # compile, test, install every module
mvn -B -pl <module> -am install                       # one module and the modules it needs
mvn -B -pl <module> -Dtest='Class#method' test
mvn -B -pl <module> checkstyle:check@validate         # Checkstyle alone, on one module's main and test sources
mvn -B dependency:analyze                             # libraries used but not declared, or declared but not used
scripts/install-git-hooks.sh                          # once per clone
```

Built (#4): Checkstyle at `validate`, so every build above runs it first (the `.mvn` directory marks the root, so that `${maven.multiModuleProjectDirectory}` finds `config/checkstyle/checkstyle.xml` from a module's directory too), and Javadoc at `verify`, which `install` passes through too. Built (#5): ErrorProne and NullAway at `compile`, so the install gate runs them too. The full verify takes about 30 seconds.

**Never run two Maven builds at once.** They share `target/` and `~/.m2`.

## Tests today

Built. 5,172 tests in four modules on 2026-11-03, on JUnit 6.1.3 since #3, and every one passes: 1,088 in `quant-test`, 22 in `quant-core`, 65 in `quant-collection` and 3,997 in `quant-analytics` (#4 added 6, for `equals` and `hashCode`; #5 added 26, for the faults its checks found). The 55 that failed at the import were fixed by #2, which gives the reason for each. `mvn install` stops at the first module with a failure; `mvn -Dmaven.test.failure.ignore=true install` shows every module's result. That flag is for looking only: no gate may use it.

Built (#3): Surefire 3.6.1, with the JUnit 5 tree reporter (2.2.0, which works with JUnit 6). Until #3 its `<includes>` held an `<exclude>` by mistake, which Maven read as one more include, of `**/Test*.java`, so helpers whose names began with `Test` ran as tests. `TestableIterableOnlyTestContract` was one, and it caused 34 of the 55 failures at the import (#2). Now Surefire runs the classes named `**/*Test.java` and no others; JUnit runs no abstract class. So a test class ends in `Test`, an abstract base class of tests that ends in `Test` begins with `Abstract` (`AbstractCalendarTest`), and a helper that is not a test does not end in `Test` (`*Contract`, `*Support`, `*TestData`, `*Utils`). #3 renamed the abstract base `ContractTest` in `quant-test`'s tests to `AbstractContractTest`, and removed two empty test classes (`CashfowScheduleTest` in `quant-analytics`, `CollectionOpsTest` in `quant-collection`). The helper `TestDataUtils` no longer matches; it held no tests, so no test was lost.

## Static-analysis gates

| Gate | Phase | State |
|------|-------|-------|
| Checkstyle 13.4.2, `config/checkstyle/checkstyle.xml` (the rules in [java-conventions.md](java-conventions.md)), main and test sources, severity error, `failsOnError` | `validate` | Built (#4). A finding prints as `[ERROR] <file>:<line>:<col>: <message> [<Rule>]` |
| Javadoc, `doclint` all, `failOnWarnings`, `javadoc-no-fork` on main sources; reads classic and Markdown `///` comments; the custom tags `apiNote`, `implSpec`, `implNote` and `complexity` are registered | `verify` | Built (#4). A finding prints as `<file>:<line>: warning:` or `error:` |
| ErrorProne 2.52.0 and NullAway 0.14.3, in every module, main sources, with JSpecify | `compile` | Built (#5). A finding prints as `[ERROR] <file>:[<line>,<col>] [<Check>] <message>` with an `errorprone.info` link. `-Werror` stops javac at the first, so a build shows one finding at a time |
| JaCoCo `check`, one minimum per module (`jacoco.minimum.coverage`) | `verify` | Built (#3) |
| Maven enforcer: Java 25, Maven 3.9, dependency convergence, no class twice on a module's classpath | `validate` | Built (#3). `scripts/verify.sh` also refuses a class in two modules' jars, which the enforcer cannot see |
| OWASP dependency-check, key from `NVD_API_KEY` | on request, as a profile | Built (#3). Advisory: reports, never fails the build |

### Definition of done

Once a gate is built, a change is done only with zero findings from it. ErrorProne findings print with an `errorprone.info` link and no `[WARNING]` prefix; count them with `grep -c 'errorprone.info' <log>`.

### Flags never to use

Without the user's approval in the current session: `-Dcheckstyle.skip=true`, `-P '!error-prone'` or an ErrorProne option that turns a check off or demotes it (`-XepAllErrorsAsWarnings`, `-Xep:<Check>:WARN|OFF`), `-Dmaven.test.skip=true`, `-Dmaven.test.failure.ignore=true` in a gate, `-Djacoco.haltOnFailure=false`, a `<SuppressionSingleFilter>` for one file, or `@SuppressWarnings("NullAway"|"checkstyle:...")` in main code. `-DskipTests` is fine for the install gate. The POM has no property that demotes a check, and none is added.

### When a gate fires on code you did not touch

Stop and tell the user the gate, the file and the count, and offer: (a) fix it in line, (b) a filed clean-up task (the default recommendation), (c) a narrow, time-boxed suppression with a filed task to remove it.

### ErrorProne in a module

Built (#5). A module opts in with an empty `.errorprone` file in its root, which activates the root POM's `error-prone` profile for it. Every module has opted in; `ls -a quant-*/.errorprone` lists them.

What the profile does:
- **Main sources only.** It configures the compiler's `default-compile` execution, so ErrorProne and NullAway run on `src/main/java`; `default-testCompile` is left as it is, and test sources are not checked. `-XepDisableWarningsInGeneratedCode` and `-XepExcludedPaths:.*/target/generated-sources/.*` leave out generated code. There is none today; they guard against a code generator added later.
- **Versions** are root-POM properties, like every other: `error-prone.version` (ErrorProne 2.52.0) and `nullaway.version` (NullAway 0.14.3), on the compiler's `annotationProcessorPaths`.
- **The compiler arguments** in `default-compile`: `-XDcompilePolicy=simple`, `--should-stop=ifError=FLOW`, and `-Xplugin:ErrorProne` with its options as one argument.
- **Every finding fails the build.** NullAway runs at ERROR (`-Xep:NullAway:ERROR`, `-XepOpt:NullAway:AnnotatedPackages=com.soliscode.quant`). ErrorProne's own checks keep their default severities. `default-compile` sets `<failOnWarning>true</failOnWarning>` (javac `-Werror`) and `<showWarnings>true</showWarnings>` as literal values, so `-Dmaven.compiler.failOnWarning=false` or `-Dmaven.compiler.showWarnings=false` cannot turn them off, and a WARNING-level check fails the build too. `-Werror` also fails on javac's own default warnings (`[removal]`, `[options]` and the like), which is intended: main sources have none. No check is turned off or demoted, with one exception the user approved on #5: `InvalidBlockTag` is off, because it flags the custom Javadoc tag `@complexity`, and the Javadoc gate already checks every block tag against the registered list. The profile is never turned off by hand (`-P '!error-prone'`); there is no `errorprone.severity` property.
- **The JDK's compiler internals.** ErrorProne runs inside javac and needs packages of `jdk.compiler` that the JDK does not export. The compiler runs in Maven's JVM (no fork), so `.mvn/jvm.config` holds the `--add-exports` and `--add-opens` options that ErrorProne's installation guide lists. The `.mvn` directory, not the file's content, marks the root for `${maven.multiModuleProjectDirectory}`.
- **Releases.** `RELEASES.md`, `## Unreleased`, records what users see: `org.jetbrains:annotations` is no longer a compile dependency; `org.jspecify:jspecify` 1.0.1 is; every package is `@NullMarked` (Kotlin and nullness checkers read its types as non-null); and each parameter or return that became `@Nullable` or now refuses null.
- **NullAway's mode.** NullAway runs in its standard mode, not its JSpecify mode (`JSpecifyMode`), which also checks the nullness of generic type arguments and which NullAway's documentation still describes as in development.

## Coverage

Built (#3). JaCoCo 0.8.16 prepares its agent for the tests, so each module's tests write `target/jacoco.exec`.
- Each module with main code runs JaCoCo's `report` (`target/site/jacoco/`) and `check` at `verify`, through the root POM's `coverage` profile, which a module's `src/main/java` turns on (the root has none). The check is on the module as a whole (`BUNDLE`): the `LINE` counter's covered ratio must be at least `jacoco.minimum.coverage`.
- Every module sets `jacoco.minimum.coverage` to its line coverage, measured after #3's Surefire changes and rounded down to 0.05. The root sets no default, so a module without one fails the check. The figures are JaCoCo's own, for the module as a whole (the `LINE` counter at the top of `target/site/jacoco/jacoco.xml`), measured on 2026-11-03:

  | Module | Lines covered | Lines | Coverage | `jacoco.minimum.coverage` |
  |--------|---------------|-------|----------|---------------------------|
  | `quant-test` | 2,006 | 2,829 | 70.9% | 0.70 |
  | `quant-core` | 74 | 114 | 64.9% | 0.60 |
  | `quant-collection` | 190 | 2,170 | 8.8% | 0.05 |
  | `quant-analytics` | 2,778 | 4,481 | 62.0% | 0.60 |

  A task that raises a module's coverage may raise its minimum; none lowers one without the user's word. (Summing the per-class rows of `jacoco.csv` gives a little more, because a class and its inner classes can share lines.)
- `jacoco.check.skip` is the root POM's own property, `false` by default and wired to the check's `skip`. `-Djacoco.check.skip=true` skips the check alone, for the install gate, which runs no tests and could otherwise check a stale `jacoco.exec`. The full verify never passes it. JaCoCo's own `-Djacoco.haltOnFailure=false` would demote the check to a warning, and is on the list of flags never to use.
- The root POM's `report-aggregate`, whose report was always empty (the root builds first and depends on no module), is removed. `mvn site` still lists it.

Measure performance with `-Djacoco.skip=true`, since the coverage agent slows the tests.

## Releases

Built (#3). The version scheme is in [RELEASES.md](../../../RELEASES.md). The POM's version is `${revision}`, `0.1-SNAPSHOT` by default; the flatten plugin (`resolveCiFriendliesOnly`) writes each installed POM with the version resolved.

### The record of a green build

`scripts/verify.sh` takes no arguments. It refuses to run if `MAVEN_ARGS` is set, since Maven would add it to the build. It runs the full verify from clean, `mvn -B clean verify`, with its log in `$(git rev-parse --git-common-dir)/soliscode/verify.log` (outside `target/`, which the `clean` deletes), and, if the build is green, records it:
- **Key:** the tree of the working copy when the build started: every tracked file, and every untracked file `.gitignore` does not exclude. The script names it with `git write-tree` from a temporary index (`git read-tree HEAD`, then `git add -A`), so the real index is not touched.
- **Where:** `$(git rev-parse --git-common-dir)/soliscode/verified/<tree>`, inside `.git`: local to the clone, shared by its worktrees, never committed.
- **What:** the date, the commit `HEAD` was at, and the test totals summed from every module's `target/surefire-reports/TEST-*.xml` (`Tests run: <n>, Failures: 0, Errors: 0, Skipped: <s>`). A build with no tests, or with a failure or error in the reports, is not recorded. Nor is one in which fewer modules than have `src/main/java` printed "All coverage checks have been met.", a JaCoCo goal was skipped, or a class is in two modules' jars (the enforcer's `banDuplicateClasses` sees only a module's dependencies, so it never compares `quant-analytics`'s own classes with the others'). It also refuses to run when `MAVEN_OPTS` sets a property.
- If the tree changed while the build ran, nothing is recorded, and the script says so.

A branch's green verify counts for its squash merge on `main` when the merge's tree is the branch's working copy: `main` has not moved since the branch was made from it, every untracked file the build saw was committed, and nothing changed after the verify. Otherwise there is no record for the merge (never a wrong one), and the `release` skill runs the verify once on `main`.

`mvn -B verify` run by hand is the same build but writes no record. The `gates` skill runs the full verify through `scripts/verify.sh`.

### `release.sh`

`scripts/release/release.sh --changes <file>`. `<file>` holds the release's changes as bullets, in the entry format's style, without a heading; the script adds `### Changes`, and refuses a file with a heading line. It runs with `set -euo pipefail`:
1. Refuses unless it runs on `main` with a clean working copy (`git status --porcelain` empty: no change to a tracked file, no untracked file `.gitignore` does not exclude), and `<file>` exists and is not empty.
2. Finds the version: `0.1.N`, one past the highest `v0.1.*` tag in numeric order (`git tag --list 'v0.1.*' --sort=-v:refname`, counting only tags of the form `v0.1.<digits>`), or `0.1.1` if there is none. Refuses if `v0.1.N` exists.
3. Refuses unless a record of a green build exists for `HEAD`'s tree (`git rev-parse 'HEAD^{tree}'`), and says to run `scripts/verify.sh`.
4. Builds and installs the release from clean: `mvn -B -Drevision=0.1.N -DskipTests -Djacoco.check.skip=true clean install`. The tests are not run again: the record shows them green for this tree. If the build fails, nothing has been written but `target/` and perhaps some of the release's artifacts in `~/.m2`, which a re-run overwrites.
5. Writes the release's entry to `RELEASES.md`, in the format `RELEASES.md` gives: the version and date, `HEAD`'s commit, the test totals from the record, the install coordinates, and `### Changes` followed by the contents of `<file>`. The entry replaces the `## Unreleased` section (up to the next `## ` heading or the end). If there is no `## Unreleased`, it goes above the newest release's entry. The line "No release has been made yet." is removed.
6. Commits `RELEASES.md` alone as `Release 0.1.N` (through the pre-commit hook, which normally runs no Maven for it: it builds every module if `HEAD`'s tree has no pre-commit record), then tags that commit `v0.1.N`, annotated. Nothing is pushed.

Failures: if step 5 or the commit fails, or the script is interrupted then, a trap restores `RELEASES.md` from `HEAD`, in the index and the working copy (`git checkout HEAD -- RELEASES.md`), so a re-run starts clean. If the tag fails after the commit, the script prints the `git tag -a v0.1.N -m "Release 0.1.N" <commit>` to run by hand; a re-run would be refused at step 3, since the release commit's tree has no record.

The `release` skill is the procedure: its preconditions are the script's, it writes the changes to the file, starting from `## Unreleased`'s bullets, and runs the script. The next task that changes something users see starts a new `## Unreleased` above the newest entry.

## Dependency check

Built (#3). First run on 2026-11-03: 15 dependencies scanned (compile and runtime scope; test scope is skipped by default), 0 vulnerabilities. The Sonatype OSS Index analyzer is off, since it now needs credentials; the NVD and the CISA known-exploited list are used. OWASP dependency-check is advisory, not a gate: it runs only on request, in the `dependency-check` profile, reports, and does not fail the build on a finding (`failBuildOnCVSS` 11, above the scale). Its findings go to the user, who decides what to do with them. No other build runs it, and `mvn site` no longer reports it. It reads the NVD API key from the `NVD_API_KEY` environment variable (`nvdApiKeyEnvironmentVariable`); the key is never written in a file in the repository. Its first run downloads the NVD database into `~/.m2`, which takes a long time; later runs update it.

```bash
NVD_API_KEY=<key> mvn -B -P dependency-check -DskipTests verify   # the aggregate goal, at the root: target/dependency-check-report.html
```

## Git hooks

Built (#3). `scripts/install-git-hooks.sh` points the clone at `scripts/git-hooks/` (`git config core.hooksPath scripts/git-hooks`). Run it once per clone. The hooks start Maven: don't commit while a background build is running (never two Maven builds at once).

- **pre-commit** finds the modules with staged changes: `git diff --cached --name-only` against `HEAD`, or, when `HEAD`'s tree has no pre-commit record (a commit made with `--no-verify`, which `git commit --amend` would otherwise pass unbuilt, or the first commit after the hooks are installed), every module. A staged root `pom.xml`, or a file under `config/`, also counts as every module. It runs `mvn -B -q -pl <modules> -am -amd -DskipTests -Djacoco.skip=true test-compile`: main and test sources, of the changed modules, the modules they need and the modules that need them. From #4 on, Checkstyle is bound to `validate`, so the same command runs it. Maven builds the working copy, not the index, so the hook refuses a commit that leaves a file under a module, `config/`, `.mvn/` or the root POM unstaged or untracked: the build would otherwise vouch for files the commit lacks. A staged `.mvn/` file counts as every module. A commit with no staged change under a module, `config/` or the root POM, on a `HEAD` with a record (a documentation-only commit, a release's `RELEASES.md`), runs no Maven. When the hook passes, with or without a build, it records the staged tree (`git write-tree`) in `$(git rev-parse --git-common-dir)/soliscode/pre-commit/<tree>`.
- **pre-push** looks at each ref pushed to `refs/heads/main`, and skips a deletion. It refuses the push unless every commit it sends to `main` (`git rev-list <remote>..<local>`, or every commit not on a remote branch when the remote has none) has a tree with a pre-commit record: unless each passed the pre-commit hook here. A commit made with `--no-verify` leaves no record, so it cannot be pushed to `main` until it is committed again with the hook (`git commit --amend --no-edit`, which, on a `HEAD` with no record, builds every module). A `--no-verify` commit below the tip needs `git reset --soft <the last pushed commit>` and one new commit: a rebase runs no pre-commit hook. Pushes to other refs are not checked; only `main` is pushed. The workflow makes no merge commits (`pre-merge-commit`, not `pre-commit`, runs for those), so a merge commit would be refused.

## Benchmarks

Designed (#31; the user's decision, #23). Goal 2 of the constitution (efficient, optimised calculations) is measured with JMH, in a `quant-benchmarks` module that is never deployed or released. Its benchmarks:
- `yieldFromPrice` on a 30-year semiannual bullet;
- OAS from price on a 30-year callable, with the tree's build and its walk measured separately;
- the curve fit;
- a 1,000-bond portfolio analysed on 1, 4 and 8 threads;
- and the allocation benchmarks F-001 adds, for its primitive path and a curve lookup (constitution section 3, goal 2).

Allocation is measured with them (`-prof gc`). A script runs them without the coverage agent and records the results under a machine-type key (CPU model, cores, JDK), in a file kept in the repository. **The benchmark gate** compares each run with the baseline for its machine type and fails when a benchmark is slower by more than a stated margin; on a machine type with no baseline, it records one and passes. #31 states the margin, how to record a new baseline, and which tasks must run the gate, here, in the `gates` skill and in `CLAUDE.md`.

## Site and reports

Configured, not checked since the import: `mvn site` is set up to produce Javadoc, a source cross-reference, the Checkstyle report (from `config/checkstyle/checkstyle.xml` since #4) and the JaCoCo report. It has not been run here. The Checkstyle report goal, run alone (`checkstyle:checkstyle`), fails on 2026-11-03 with the site skin (`Cannot use skin: has [1.11.1,2.0.0-M1) Doxia Sitetools prerequisite, but current is 2.0.0`); the gate, `checkstyle:check`, is not affected. #3 removed the script the Javadoc pages loaded from `polyfill.io` (a domain that served malicious code after it changed hands in 2024), and the OWASP report, which runs in its own profile now. The pages still load MathJax from `cdn.jsdelivr.net`. The Javadoc stylesheet is `src/main/javadoc/stylesheet.css`.

## What the build does not have

- No CI pipeline (`.gitlab-ci.yml`). The gates run locally.
- No benchmarks and no benchmark gate yet (#31, "Benchmarks" above).
- No deployment to a remote repository: releases are installed in `~/.m2` only.
