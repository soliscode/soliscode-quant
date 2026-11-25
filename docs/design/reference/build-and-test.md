# Build and test

How to build and test, what each gate is here, and what the build does not have yet. All commands run from the repository root. Each part is marked **Built**, **Partly built** or **Designed**, with the issue that builds it.

Since #40 the gates, their switches and the flags never to use are soliscode-parent's, and every SolisCode library inherits them: [soliscode-parent's build-and-test.md](https://gitlab.com/soliscode/soliscode-parent/-/blob/v0.1.17/docs/design/reference/build-and-test.md) defines them, and its "What a child adds" says what a child must add. This document says what this project adds and how the gates stand here. Before #40 the root POM held the whole build: #3 built the enforcer, the coverage checks, the version scheme and the git hooks, #4 Checkstyle and Javadoc, #5 ErrorProne and NullAway; #40 moved them to the parent, unchanged but for what "Gates" notes; #76 moved to the parent's 0.1.13, whose 0.1.9 to 0.1.13 added the architecture rules, the method complexity and length limits, the per-method coverage rule and the copyright header; #79 moved to 0.1.14, which changes no gate (it adds the documentation templates and the Javadoc publishing, both optional); #85 moved to 0.1.17, which changes no gate either (it adds two optional properties for the published Javadoc, which this project leaves empty, and changes `publish-javadoc.sh`). Related: [java-conventions.md](java-conventions.md), [dependency-management.md](dependency-management.md).

## Prerequisites

- Maven 3.9 or later.
- Built (#3): JDK 25 on the `PATH`, with no toolchains entry. No preview feature is used, so the build has no `--enable-preview`. The enforcer refuses an older JDK or Maven.
- Built (#40, the versions #58's, #76's, #79's and #85's): in `~/.m2`, `com.soliscode:soliscode-parent:0.1.17` with `soliscode-build-tools:0.1.17` and `soliscode-architecture:0.1.17`, `com.soliscode:common-core:0.1.3` and `common-collection:0.1.3`, and `com.soliscode:soliscode-test:0.1.3`, with the parent POMs those name: `com.soliscode:soliscode-common:0.1.3` (the parent of `common-core` and `common-collection`), whose parent, like soliscode-test's, is `soliscode-parent` 0.1.8, which must be there too. None is on Maven Central: a release of each, made in its own clone (soliscode-parent, soliscode-common, soliscode-test), installs it. The root POM names the parent with an empty `<relativePath/>`, so Maven never looks for it in a sibling directory.
- Never print or change `~/.m2/settings.xml`. It holds credentials, and Maven reads it without being told to.

## Commands

Built (#3, #40):

```bash
mvn -B -Djacoco.check.skip=true -DskipTests install   # the install gate: enforcer, licences, Checkstyle, compile with ErrorProne and NullAway, tests compiled not run, Javadoc
scripts/verify.sh                                     # the full verify from clean, recorded for releases
mvn -B clean verify                                   # the same build, unrecorded: every gate, every test
mvn -B install                                        # build, test and install (0.1-SNAPSHOT) into ~/.m2
mvn -B -pl quant-analytics -Dtest='Class#method' test # one test
mvn -B -pl quant-analytics checkstyle:check@soliscode-checkstyle   # Checkstyle alone, on main and test sources
mvn -B dependency:analyze                             # libraries used but not declared, or declared but not used
scripts/install-git-hooks.sh                          # once per clone
```

**Never run two Maven builds at once.** They share `target/` and `~/.m2`.

The full verify takes about a minute. `quant-analytics` is the only module; the root is an aggregator with no code, so that `quant-benchmarks` (#31) can join it.

## Gates

Built (#40, #76, #79, #85). Every gate is inherited from soliscode-parent 0.1.17 (0.1.14 until #85, 0.1.13 until #79, 0.1.8 until #76, 0.1.4 until #58). This project configures none of them itself, and each passes with no finding.

| Gate | Phase | State here |
|------|-------|------------|
| Maven enforcer: Java 25, Maven 3.9, dependency convergence, no class twice on the module's class path, no `system`-scope dependency, `jacoco.minimum.coverage` set in each module with main code; the parent's gate guard refuses a POM that changes a gate's configuration | `validate` | Built (#3, the parent's since #40). Passes. `scripts/verify.sh` also refuses a class in two of the modules' jars, which the enforcer cannot see |
| Licences: every dependency, in any scope, transitive ones included, names an OSI-approved licence (the MojoHaus License Maven Plugin, `add-third-party`; it writes `quant-analytics/target/generated-sources/license/THIRD-PARTY.txt`) | `validate` | Built (soliscode/soliscode-parent#3; here #40). Passes: 22 dependencies, each Apache-2.0, EPL-2.0 (JUnit's six) or MIT (`slf4j-api`, which ArchUnit brings, #76) |
| Checkstyle, the parent's rules (`soliscode/checkstyle.xml` from soliscode-build-tools; [java-conventions.md](java-conventions.md)), main and test sources, severity error | `validate` | Built (#4, the parent's since #40). Passes. A finding prints as `[ERROR] <file>:<line>:<col>: <message> [<Rule>]`. The parent's rules are quant's of #4 with `[TestMethodName]` (soliscode/soliscode-parent#2), which `quant-analytics`'s tests already met, and, since #76: `[CyclomaticComplexity]` at most 15, each `case` counted, `[NPathComplexity]` at most 500 and `[MethodLength]` at most 200 lines (parent 0.1.9), for which #76 split nine methods, and `[CopyrightHeader]` (parent 0.1.13), the header every file begins with ([java-conventions.md](java-conventions.md)) |
| ErrorProne 2.52.0 and NullAway 0.14.3, at ERROR, `failOnWarning`, main sources, activated by `quant-analytics/.errorprone`; NullAway's annotated packages are `com.soliscode` and `org.soliscode` | `compile` | Built (#5, the parent's since #40). Passes. A finding prints with an `errorprone.info` link: count them with `grep -c 'errorprone.info' <log>`. `InvalidBlockTag` is off (the user's decision, #5): it flags the custom Javadoc tag `@complexity`, and the Javadoc gate checks every block tag |
| Javadoc, `doclint` all, `failOnWarnings`, main sources, classic and Markdown `///` comments, the custom tags `apiNote`, `implSpec`, `implNote` and `complexity` | `verify` | Built (#4, the parent's since #40). Passes. A finding prints as `<file>:<line>: warning:` or `error:` |
| JaCoCo `check`: the module's line coverage at least its `jacoco.minimum.coverage`, and each method's missed complexity (JaCoCo's `COMPLEXITY` `MISSEDCOUNT`) at most 3 | `verify` | Built (#3, the parent's since #40; the per-method rule, parent 0.1.9, since #76). Passes ("Coverage" below). A method over the limit prints `Rule violated for method <class>.<method>(<parameter types>): complexity missed count is <n>, but expected maximum is 3`; #76 gave the twelve it named tests of their missed branches, or removed a branch that could not change the result |
| Architecture: the parent's eight ArchUnit 1.5.1 rules (`com.soliscode:soliscode-architecture`) on the main classes: no cycle between packages, no `System.out`, `System.err` or `java.lang.IO`, no `java.util.logging`, no `Throwable`, `Exception` or `RuntimeException` created, no field injection, no Joda-Time, no `internal` package used from outside its tree, no test framework in main code | `prepare-package`, Surefire's execution `soliscode-architecture` (so `mvn test` does not run it, and `-DskipTests` skips it) | Built (parent 0.1.9; here #76). Passes. A finding prints as `SolisCodeArchitectureTest.<rule>` with ArchUnit's message. `noPackageCycles` passes since #77 and #78 broke the two tangles (architecture.md section 3) |
| OWASP dependency-check, key from `NVD_API_KEY` | on request, `-P dependency-check` | Built (#3, the parent's since #40). Advisory: reports, never fails the build ("Dependency check" below) |

### Definition of done

A change is done only with zero findings from every gate. ErrorProne findings print with an `errorprone.info` link; count them with `grep -c 'errorprone.info' <log>`.

### Flags never to use

The parent's list ("Flags never to use" in its build-and-test.md, at v0.1.17) holds here in full, and `CLAUDE.md`, "Static-analysis gates", gives it. Without the user's approval in the current session, among them: `-Dcheckstyle.skip=true`, `-Dmaven.javadoc.skip=true`, `-Denforcer.skip=true`; a gate's profile deactivated (`-P '!checkstyle-main'`, `'!checkstyle-test'`, `'!error-prone'`, `'!coverage'`, `'!license-main'`, `'!license-test'`), which the gate guard cannot catch; an ErrorProne option that turns a check off or demotes it (`-XepAllErrorsAsWarnings`, `-Xep:<Check>:WARN|OFF`); `-Dmaven.test.skip=true`, and `-DskipTests`, `-Dmaven.test.skip.exec=true` (the parent's since 0.1.15) or `-Djacoco.skip=true` in a full verify; `-DforkCount=0` or a command-line `-DargLine`; in a POM here, a gate plugin's version or setting, an execution of a gate's id, a property that narrows a gate, a configuration of the guard's own executions (`soliscode-guard*`), a plugin that writes under `target/license/`, a `<build><directory>` outside `target/`, or a `system`-scope dependency; `-Dmaven.test.failure.ignore=true` in a gate, `-Djacoco.haltOnFailure=false`, a `<SuppressionSingleFilter>` for one file, or `@SuppressWarnings("NullAway"|"checkstyle:...")` in main code. `-DskipTests` is fine for the install gate. No POM here sets a property that demotes a check, and none is added; the parent's gate guard refuses one.

### When a gate fires on code you did not touch

Stop and tell the user the gate, the file and the count, and offer: (a) fix it in line, (b) a filed clean-up task (the default recommendation), (c) a narrow, time-boxed suppression with a filed task to remove it.

## What this project adds

Built (#40). What the parent's "What a child adds" asks for, and what a multi-module child adds:
1. The parent, `com.soliscode:soliscode-parent:0.1.17`, with `<relativePath/>`, in the root POM, `com.soliscode:soliscode-quant`; `quant-analytics`'s parent is the root.
2. `revision` `0.1-SNAPSHOT` in the root `pom.xml`; the root's and the module's version is `${revision}`.
3. `.mvn/jvm.config`, exactly the parent's ten `--add-exports` and `--add-opens` lines, which ErrorProne needs since it runs inside javac in Maven's JVM.
4. An empty `quant-analytics/.errorprone`, which turns ErrorProne and NullAway on for the module. The root has none, since it has no sources.
5. `jacoco.minimum.coverage` in `quant-analytics`: 0.60.
6. The module's dependencies, without versions; the root's `dependencyManagement` names `common-core`, `common-collection` and soliscode-test, at the properties `soliscode-common.version` and `soliscode-test.version` ([dependency-management.md](dependency-management.md)).
7. `.flattened-pom.xml` in `.gitignore`.
8. The root's `<modules>`: `quant-analytics`.

It adds no Surefire, Javadoc, JaCoCo or Checkstyle configuration, and no plugin. `quant-analytics`'s POM keeps a `<reporting>` section of its own, for `mvn site`: the Surefire report not aggregated. JaCoCo's `report` comes from the parent (#40 removed the module's own, which ran it twice).

## Tests

Built. 9,978 tests in `quant-analytics` on 2026-11-10 (9,780 on 2026-11-09, 9,672 on 2026-11-08, before #29), on JUnit 6.1.3 since #3, and every one passes: as many as `quant-analytics` ran on `main` before #40 (at `4b76c3a`). The 55 that failed at the import were fixed by #2, which gives the reason for each. Before #40 the project's other modules ran 1,226 more (1,139 in `quant-test`, 22 in `quant-core`, 65 in `quant-collection`), which now run in soliscode-test and soliscode-common.

The parent's Surefire runs the classes named `**/*Test.java` and no others, and JUnit runs no abstract class. So a test class ends in `Test`, an abstract base class of tests that ends in `Test` begins with `Abstract` (`AbstractCalendarTest`), and a helper that is not a test does not end in `Test` (`*Contract`, `*Support`, `*TestData`, `*Utils`). Until #3, Surefire's `<includes>` held an `<exclude>` by mistake, which Maven read as one more include, of `**/Test*.java`, so helpers whose names began with `Test` ran as tests; #3 fixed it, and removed the empty `CashfowScheduleTest`.

Built (#43): the price↔yield tests of F-006 ([features/006-market-yield-conventions](../features/006-market-yield-conventions/design.md), section 7) are part of the full verify. They reproduce 31 CFR 356 Appendix B's worked examples (Sections I.D, VI.D, and II's Example A, settled on a coupon date) and work each other rule's formula step by step outside the code, each citing its source; none takes a figure from Excel. They are, in `quant-analytics`: the market conventions and the bonds built from them (`market.MarketConventionTest`, `instrument.MarketConventionBondTest`, `market.us.USCorporateBondMarketTest`, `instrument.FixedCouponBondScheduleTest` for Appendix B I.D, and the market tests under `instrument.convention`, among them `TreasuryAppendixBTest`); the present value and its option walk (`calc.CashflowPresentValueWalkTest`, `calc.CashflowPresentValueOptionsTest`, `calc.CashflowPresentValueBugsTest`); the coupons and principal payments (`cashflows.FixedCouponAccrualTest`, `cashflows.PrincipalPaymentScheduledDateTest`); the day counts and compoundings (`time.daycount.CouponPeriodDayCountTest`, `time.daycount.ActualOverYDayCountTest`, `time.daycount.IssueDateDayCountTest`, `rate.SimpleFractionCompoundingTest`, `rate.SimpleDiscountCompoundingTest`, `rate.InterestRateBasisFinalPeriodTest`); the options (`option.OptionConventionLookupTest`, `option.EmbeddedMandatoryTenderTest`, `option.OptionStyleNoticeAfterTradeTest`); and the quote's basis and the rounding (`market.quote.YieldQuoteBasisTest`, `market.us.MsrbRoundingTest`). They must stay green: later work (the pricing engine, #34; Hipparchus, #30; the benchmark work, #31) that changes a figure they hold has broken a market's convention, not the test. #29's tests (`calc.convention`'s, `instrument.MarketYieldsTest`, `market.YieldConventionBuilderTest`) were removed with its engine by #43.

`mvn -Dmaven.test.failure.ignore=true install` shows every test's result past a failure. That flag is for looking only: no gate may use it.

## Coverage

Built (#3, the parent's since #40). The parent's `coverage` profile, which a module's `src/main/java` turns on (the root has none), runs JaCoCo's `report` (`target/site/jacoco/`) and `check` at `verify`: the `LINE` covered ratio of the module as a whole (`BUNDLE`) must be at least its `jacoco.minimum.coverage`; and, since #76 (parent 0.1.9), each method's missed complexity (`METHOD`, `COMPLEXITY` `MISSEDCOUNT`) must be at most 3, a limit no property raises. The root sets no default, so a module without one fails the enforcer at `validate`.

| Module | Lines covered | Lines | Coverage | `jacoco.minimum.coverage` |
|--------|---------------|-------|----------|---------------------------|
| `quant-analytics` | 3,529 | 4,963 | 71.1% | 0.60 |

Measured on 2026-11-08 (the `LINE` counter at the end of `quant-analytics/target/site/jacoco/jacoco.xml`). The minimum was set by #3 to the coverage then (62.0%), rounded down to 0.05. A task that raises a module's coverage may raise its minimum; none lowers one without the user's word.

`jacoco.check.skip` is the parent's property, `false` by default and wired to the check's `skip`. `-Djacoco.check.skip=true` skips the check alone, for the install gate, which runs no tests and could otherwise check a stale `jacoco.exec`. The full verify never passes it. JaCoCo's own `-Djacoco.haltOnFailure=false` would demote the check to a warning, and is on the list of flags never to use. Measure performance with `-Djacoco.skip=true`, since the coverage agent slows the tests.

## Releases

Built (#3). The version scheme is in [RELEASES.md](../../../RELEASES.md). The POM's version is `${revision}`, `0.1-SNAPSHOT` by default; the parent's flatten plugin (`resolveCiFriendliesOnly`) writes each installed POM, the root's and the module's, with the version resolved.

### The record of a green build

`scripts/verify.sh` takes no arguments. It refuses to run if `MAVEN_ARGS` is set, since Maven would add it to the build, or if `MAVEN_OPTS` sets a property. It runs the full verify from clean, `mvn -B clean verify`, with its log in `$(git rev-parse --git-common-dir)/soliscode/verify.log` (outside `target/`, which the `clean` deletes), and, if the build is green, records it:
- **Key:** the tree of the working copy when the build started: every tracked file, and every untracked file `.gitignore` does not exclude. The script names it with `git write-tree` from a temporary index (`git read-tree HEAD`, then `git add -A`), so the real index is not touched.
- **Where:** `$(git rev-parse --git-common-dir)/soliscode/verified/<tree>`, inside `.git`: local to the clone, shared by its worktrees, never committed.
- **What:** the date, the commit `HEAD` was at, and the test totals summed from `<module>/target/surefire-reports/TEST-*.xml` for each module the root POM's `<modules>` lists (`Tests run: <n>, Failures: 0, Errors: 0, Skipped: <s>`). A build with no tests, or with a failure or error in the reports, is not recorded. Nor is one in which fewer modules than have `src/main/java` printed "All coverage checks have been met.", a JaCoCo goal was skipped, or a class is in two modules' jars (`<module>/target/<module>-*.jar`; the enforcer's `banDuplicateClasses` sees only a module's dependencies, so it never compares a module's own classes with another's. With one module today the check finds nothing; it keeps its meaning when `quant-benchmarks` joins). Only the modules the root POM lists count, so the `target/` a clone kept from a module that is gone (`quant-core`, `quant-collection` and `quant-test`, from a build before #40; git ignores it and `mvn clean` no longer visits it) is never read.
- If the tree changed while the build ran, nothing is recorded, and the script says so.

A branch's green verify counts for its squash merge on `main` when the merge's tree is the branch's working copy: `main` has not moved since the branch was made from it, every untracked file the build saw was committed, and nothing changed after the verify. Otherwise there is no record for the merge (never a wrong one), and the `release` skill runs the verify once on `main`.

`mvn -B verify` run by hand is the same build but writes no record. The `gates` skill runs the full verify through `scripts/verify.sh`.

### `release.sh`

`scripts/release/release.sh --changes <file>`. `<file>` holds the release's changes as bullets, in the entry format's style, without a heading; the script adds `### Changes`, and refuses a file with a heading line. It runs with `set -euo pipefail`:
1. Refuses unless it runs on `main` with a clean working copy (`git status --porcelain` empty: no change to a tracked file, no untracked file `.gitignore` does not exclude), and `<file>` exists and is not empty.
2. Finds the version: `0.1.N`, one past the highest `v0.1.*` tag in numeric order (`git tag --list 'v0.1.*' --sort=-v:refname`, counting only tags of the form `v0.1.<digits>`), or `0.1.1` if there is none. Refuses if `v0.1.N` exists.
3. Refuses unless a record of a green build exists for `HEAD`'s tree (`git rev-parse 'HEAD^{tree}'`), and says to run `scripts/verify.sh`.
4. Builds and installs the release from clean: `mvn -B -Drevision=0.1.N -DskipTests -Djacoco.check.skip=true clean install`, the root POM `soliscode-quant` and `quant-analytics`. The tests are not run again: the record shows them green for this tree. If the build fails, nothing has been written but `target/` and perhaps some of the release's artifacts in `~/.m2`, which a re-run overwrites.
5. Writes the release's entry to `RELEASES.md`, in the format `RELEASES.md` gives: the version and date, `HEAD`'s commit, the test totals from the record, the install coordinates (`com.soliscode:quant-analytics:0.1.N`, with its parent POM `com.soliscode:soliscode-quant:0.1.N`), and `### Changes` followed by the contents of `<file>`. The entry replaces the `## Unreleased` section (up to the next `## ` heading or the end). If there is no `## Unreleased`, it goes above the newest release's entry. The line "No release has been made yet." is removed.
6. Commits `RELEASES.md` alone as `Release 0.1.N` (through the pre-commit hook, which normally runs no Maven for it: it builds every module if `HEAD`'s tree has no pre-commit record), then tags that commit `v0.1.N`, annotated. The script pushes nothing; the `release` skill pushes `main` after it (below).

Failures: if step 5 or the commit fails, or the script is interrupted then, a trap restores `RELEASES.md` from `HEAD`, in the index and the working copy (`git checkout HEAD -- RELEASES.md`), so a re-run starts clean. If the tag fails after the commit, the script prints the `git tag -a v0.1.N -m "Release 0.1.N" <commit>` to run by hand; a re-run would be refused at step 3, since the release commit's tree has no record.

The `release` skill is the procedure: its preconditions are the script's, it writes the changes to the file, starting from `## Unreleased`'s bullets, and runs the script. Then it pushes `main` (`git push origin main`; the tag stays local) and publishes the release's Javadoc (below), both the user's decisions on #80. The next task that changes something users see starts a new `## Unreleased` above the newest entry.

### The published Javadoc

Built (#80). Each release's Javadoc, from 0.1.2, is on GitLab Pages, at `https://soliscode.gitlab.io/soliscode-quant/<version>/`, and the newest at `https://soliscode.gitlab.io/soliscode-quant/latest/`, readable by the project's members only while the project is private (Pages access `private`). The mechanism is soliscode-parent's, its `docs/design/reference/documentation.md`, section 3, at the tag `v0.1.17` (`v0.1.14` until #85); this project has copies of its two files, unchanged, and `docs/.doc-templates-version` names the tag they came from. A move of the parent replaces both from the new tag (the parent's `soliscode:docs` skill, "Update").
- **`scripts/publish-javadoc.sh <version>`**: refuses unless the tag `v<version>` exists, no `-D` is set in `MAVEN_OPTS` and its kin, `MAVEN_ARGS` is unset and no other Maven build runs; refuses a Pages site or package registry that reaches wider than the repository; builds `mvn -B -Drevision=<version> -DskipTests -Dmaven.test.skip.exec=true package site` in a temporary worktree of the tag (the working copy is untouched; the tests are not run, since the release ran them); stores the root's aggregate `target/site/en/apidocs/` as the generic package `javadoc/<version>/javadoc.zip`, unless that version is stored already; starts a pipeline on the project's default branch (`main`) with every stored version as its `versions` input, runs its one job on this Mac's project runner, and checks the site over HTTP (on a members-only site, that a stranger is sent to sign in), each read with a 10-second connect and 30-second total timeout and the wait for the deployment bounded at two minutes, so a stalled site fails the publish. `--check <version>` prints the project's settings (the pipeline branch among them), the runner's readiness (a runner paused in GitLab is not ready, and a publish refuses it) and the verdict and changes nothing; `--store-only <version>` stops after storing; `--register-runner` creates and registers the project runner (`soliscode-quant-88456548-pages-<host>`, tag `soliscode-pages`, Docker executor) without printing its token. It needs `glab`, logged in, `zip`, `curl`, Python 3.11 or later, `gitlab-runner` and Docker.
- **`.gitlab-ci.yml`**: one job, `pages`, run only for a pipeline created through the API (no push or merge request starts one), on the runner tagged `soliscode-pages`, never GitLab's instance runners. It downloads each stored version, unzips it into `public/<version>/`, copies the newest to `public/latest/` and writes an index page. It builds nothing and runs no gate. `glab ci lint` checks it.
- **In a release**: the `release` skill runs `scripts/publish-javadoc.sh 0.1.N` after it pushes `main`, in the background. A failed publish does not undo the release; running the script again skips the stored version.
- **Set up once** (#80, each setting the user's approval): Pages on, members only; Pages' unique domain off, so the URL is the one above; the project runner registered on the publisher's Mac. A second publisher registers a runner of their own. Publish from one place at a time, and give no one the Guest role while the site is members only (a Guest can read it): both are the parent's stated limits (`documentation.md` section 3.2).

## Dependency check

Built (#3, the parent's since #40). First run on 2026-11-03: 15 dependencies scanned (compile and runtime scope; test scope is skipped by default), 0 vulnerabilities; not run since #40. The Sonatype OSS Index analyzer is off, since it now needs credentials; the NVD and the CISA known-exploited list are used. OWASP dependency-check is advisory, not a gate: it runs only on request, in the parent's `dependency-check` profile, reports, and does not fail the build on a finding. Its findings go to the user, who decides what to do with them. It reads the NVD API key from the `NVD_API_KEY` environment variable; the key is never written in a file in the repository. Its first run downloads the NVD database into `~/.m2`, which takes a long time; later runs update it.

```bash
NVD_API_KEY=<key> mvn -B -P dependency-check -DskipTests verify   # target/dependency-check-report.html
```

## Git hooks

Built (#3). `scripts/install-git-hooks.sh` points the clone at `scripts/git-hooks/` (`git config core.hooksPath scripts/git-hooks`). Run it once per clone. The scripts share `scripts/lib/records.sh`, which says where the records live and names a working copy's tree. The hooks start Maven: don't commit while a background build is running (never two Maven builds at once).

- **pre-commit** finds the modules with staged changes: `git diff --cached --name-only` against `HEAD`, or, when `HEAD`'s tree has no pre-commit record (a commit made with `--no-verify`, which `git commit --amend` would otherwise pass unbuilt, or the first commit after the hooks are installed), every module. A staged root `pom.xml` or `.mvn/` file also counts as every module. It runs `mvn -B -q -pl <modules> -am -amd -DskipTests -Djacoco.skip=true test-compile`: main and test sources, of the changed modules, the modules they need and the modules that need them, which runs everything bound to `validate` and `compile` (the enforcer, the licence gate, Checkstyle, ErrorProne and NullAway). Maven builds the working copy, not the index, so the hook refuses a commit that leaves a file under a module (`quant-*/`), `.mvn/` or the root POM unstaged or untracked: the build would otherwise vouch for files the commit lacks. A commit with no staged change under a module, `.mvn/` or the root POM, on a `HEAD` with a record (a documentation-only commit, a release's `RELEASES.md`), runs no Maven. When the hook passes, with or without a build, it records the staged tree (`git write-tree`) in `$(git rev-parse --git-common-dir)/soliscode/pre-commit/<tree>`.
- **pre-push** looks at each ref pushed to `refs/heads/main`, and skips a deletion. It refuses the push unless every commit it sends to `main` (`git rev-list <remote>..<local>`, or every commit not on a remote branch when the remote has none) has a tree with a pre-commit record: unless each passed the pre-commit hook here. A commit made with `--no-verify` leaves no record, so it cannot be pushed to `main` until it is committed again with the hook (`git commit --amend --no-edit`, which, on a `HEAD` with no record, builds every module). A `--no-verify` commit below the tip needs `git reset --soft <the last pushed commit>` and one new commit: a rebase runs no pre-commit hook. Pushes to other refs are not checked; only `main` is pushed. The workflow makes no merge commits (`pre-merge-commit`, not `pre-commit`, runs for those), so a merge commit would be refused.

## Benchmarks

Designed (#31; the user's decision, #23). #31 was superseded on 2026-11-18 by soliscode/soliscode-parent#21 (the user's decision D-7 there): the framework and the gate are built once in the parent, with baselines per host architecture and configuration, which is the machine-type key below. A quant task, filed on the user's word once soliscode/soliscode-parent#24 is released, revises this section and adds the benchmarks. Until then the rest of this section is #31's design. Goal 2 of the constitution (efficient, optimised calculations) is measured with JMH, in a `quant-benchmarks` module that is never deployed or released. Its benchmarks:
- `yieldFromPrice` on a 30-year semiannual bullet;
- OAS from price on a 30-year callable, with the tree's build and its walk measured separately;
- the curve fit;
- a 1,000-bond portfolio analysed on 1, 4 and 8 threads;
- and the allocation benchmarks F-001 adds, for its primitive path and a curve lookup (constitution section 3, goal 2).

Allocation is measured with them (`-prof gc`). A script runs them without the coverage agent and records the results under a machine-type key (CPU model, cores, JDK), in a file kept in the repository. **The benchmark gate** compares each run with the baseline for its machine type and fails when a benchmark is slower by more than a stated margin; on a machine type with no baseline, it records one and passes. #31 states the margin, how to record a new baseline, and which tasks must run the gate, here, in the `gates` skill and in `CLAUDE.md`. soliscode-parent manages JMH since its 0.1.10 (`jmh.version`, with the `soliscode-benchmark` execution of `exec-maven-plugin`), and has the performance gate since 0.1.11, opt-in by a module's `.performance` file; this project turns neither on (#68 turns the gate on).

## Site and reports

Inherited; built at each release by `scripts/publish-javadoc.sh`, which takes its Javadoc (#80). `mvn -B package site` produces the project reports, Javadoc (with the build-tools stylesheet, and MathJax loaded from `cdn.jsdelivr.net`), the Surefire, Checkstyle and JaCoCo reports and the source cross-reference, as the parent configures them. The root's `src/site/site.xml` and `quant-analytics/src/site/site.xml` are this project's own: the site 2.0.0 descriptor with `maven-fluido-skin` 2.1.0, since #80. Until then they named fluido 1.12.0, a Doxia 1 skin that the parent's `maven-site-plugin` 3.22.0 (Doxia Sitetools 2) refuses, so no site built from #40 to 0.1.1, and 0.1.1's Javadoc is not published. The Javadoc's glossary page is `quant-analytics/src/main/java/com/soliscode/quant/doc-files/glossary.html`, which `option.ExercisePolicy` links to (#40 moved it from the root's `src/main/javadoc/`, where its path did not match the link). Nothing in this repository publishes the site; only its Javadoc is published ("The published Javadoc", above).

## What the build does not have

- No CI build. `.gitlab-ci.yml` holds only the Javadoc's `pages` job ("The published Javadoc"); the gates run locally.
- No benchmarks and no benchmark gate yet (#31, "Benchmarks" above).
- No deployment of Maven artifacts to a remote repository: releases are installed in `~/.m2` only (the Javadoc's zip goes to GitLab's package registry, for Pages).
