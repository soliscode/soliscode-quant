---
name: gates
description: Run the build and quality gates for what the current branch changed — the install gate (enforcer, licences, Checkstyle, compile with ErrorProne and NullAway, Javadoc) with its ErrorProne count, the touched modules' tests, and the full verify through scripts/verify.sh (every test, the architecture rules, the coverage checks, Javadoc) — one Maven build at a time, and report green or the failures. Use before saying a task is done or before "commit and merge".
argument-hint: "[install | verify | <module>…]"
---

# Run the gates

Checkstyle, Javadoc, ErrorProne, NullAway, the licence gate and the JaCoCo coverage check are gates, not advisories: a finding is a failure, like a compile error. Never pass `-Dcheckstyle.skip`, `-Dmaven.javadoc.skip`, `-Denforcer.skip`, a deactivated gate profile (`-P '!checkstyle-main'`, `'!checkstyle-test'`, `'!error-prone'`, `'!coverage'`, `'!license-main'`, `'!license-test'`), an ErrorProne option that demotes or turns off a check, `-Dmaven.test.skip`, `-DskipTests`, `-Dmaven.test.skip.exec` or `-Djacoco.skip` in the full verify, `-DforkCount=0` or a command-line `-DargLine`, `-DskipITs` or `-P '!soliscode-integration-test'` in the full verify, `-Dmaven.test.failure.ignore` or `-Djacoco.haltOnFailure=false` (`-DskipTests` is fine for the install gate; the full list is `CLAUDE.md`'s), and add no per-file suppression or main-code `@SuppressWarnings`, unless the user approves it in this session. If a gate fires on code the branch did not touch, stop and tell the user which gate, file and count, and offer: (a) fix in line, (b) file a clean-up task (recommended), (c) a narrow suppression paired with a filed task to remove it.

**Which gates exist today.** `CLAUDE.md`, "Static-analysis gates", marks each gate Built or Designed with the issue that builds it. Run what is built; for a gate still Designed, say in the report that it does not run yet. Don't treat a Designed gate's silence as a pass.

**Never run two Maven builds at once.** They share `target/` directories and `~/.m2`. Run each in the background with output to a log in the scratchpad, and wait for the notification.

1. **What changed**: `git diff --name-only main...HEAD` plus `git status --short`.
2. **Select**:

   | Changed | Run |
   |---|---|
   | Markdown, `.claude/**` only | Nothing from Maven; check links, and that the commands CLAUDE.md and build-and-test.md give still exist |
   | Java in one or a few modules | The install gate, then `mvn -pl <module> -am install` for each touched module (its tests and those of the modules it needs) |
   | A `pom.xml` (the parent's or a SolisCode library's version among them), `.mvn/**`, an `.errorprone` file, `scripts/**` | The install gate, then the full verify |

3. **Commands**:

   ```bash
   # The install gate: the enforcer, the licence gate and Checkstyle (validate), compile everything, tests compiled but not run,
   # ErrorProne and NullAway (compile, main sources of each module with an .errorprone file, Built #5), Javadoc (verify).
   # Every gate is soliscode-parent's (build-and-test.md, "Gates").
   # Checkstyle findings print as [ERROR] <file>:<line>:<col>: ... [Rule]; Javadoc's as <file>:<line>: warning|error:
   mvn -B -Djacoco.check.skip=true -DskipTests install > <log> 2>&1; echo "exit $?"
   grep -c 'errorprone.info' <log>    # ErrorProne findings print with this link and no [WARNING]: must be 0. -Werror stops at the first, so fix and re-run

   # The full verify, from clean: Checkstyle, every test, the architecture rules, the coverage checks, Javadoc.
   # verify.sh writes its own log and, when green, the record release.sh needs.
   scripts/verify.sh > <log> 2>&1; echo "exit $?"
   tail -3 <log>; grep -E 'Tests run:.*Fail|BUILD|ERROR|Rule violated' "$(git rev-parse --git-common-dir)/soliscode/verify.log" | tail -20
   ```

   Run the full verify last, once nothing else is to change: its record is keyed by the working copy's tree, so an edit after it leaves the merge without a record. A coverage check that fails (`Rule violated for bundle SolisCode Quant Analytics: lines covered ratio is ...`, the bundle named by the module's `<name>`) is a gate failure: add tests, never lower the module's `jacoco.minimum.coverage` without the user's word.

4. **Report** each gate green or red with its first failing lines and the ErrorProne count. Re-run a failed test once on its own (`mvn -pl <module> -Dtest='Class#method' test`); if it then passes, report it as flaky with the failure, never as green.
