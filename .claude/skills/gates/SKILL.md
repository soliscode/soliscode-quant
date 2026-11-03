---
name: gates
description: Run the build and quality gates for what the current branch changed — the install gate (compile, Checkstyle, ErrorProne/NullAway) with its ErrorProne count, the touched modules' tests, and the full verify (every test, coverage checks, Javadoc) — one Maven build at a time, and report green or the failures. Use before saying a task is done or before "commit and merge".
argument-hint: "[install | verify | <module>…]"
---

# Run the gates

Checkstyle, Javadoc, ErrorProne, NullAway and the JaCoCo coverage check are gates, not advisories: a finding is a failure, like a compile error. Never pass `-Dcheckstyle.skip`, `-Derrorprone.severity=WARN`, `-Dmaven.test.skip` or `-Dmaven.test.failure.ignore` (`-DskipTests` is fine for the install gate), and add no per-file suppression or main-code `@SuppressWarnings`, unless the user approves it in this session. If a gate fires on code the branch did not touch, stop and tell the user which gate, file and count, and offer: (a) fix in line, (b) file a clean-up task (recommended), (c) a narrow suppression paired with a filed task to remove it.

**Which gates exist today.** `CLAUDE.md`, "Static-analysis gates", marks each gate Built or Designed with the issue that builds it. Run what is built; for a gate still Designed, say in the report that it does not run yet. Don't treat a Designed gate's silence as a pass.

**Until #2 is done, 55 tests fail before any change.** #2 lists them. The other three modules test with `quant-test`, which holds 37 of them, so `-am` builds always stop there, and so does the full verify. Until #2 is closed:
- install every module without its tests (`mvn -B -DskipTests install`);
- then run the tests of the touched module on their own (`mvn -B -pl <module> test`), and of each module downstream of it, one at a time: for `quant-core`, `quant-test` or a POM, that is every module (`quant-test`, `quant-core`, `quant-collection`, `quant-analytics`), and for `quant-collection` it adds `quant-analytics`;
- compare its failures with #2's list. Only a failure not on the list is new, and only a new failure is the branch's to fix or report.

Say in the report that the comparison was made. Once #2 is closed, delete this paragraph.

**Never run two Maven builds at once.** They share `target/` directories and `~/.m2`. Run each in the background with output to a log in the scratchpad, and wait for the notification.

1. **What changed**: `git diff --name-only main...HEAD` plus `git status --short`.
2. **Select**:

   | Changed | Run |
   |---|---|
   | Markdown, `.claude/**` only | Nothing from Maven; check links, and that the commands CLAUDE.md and build-and-test.md give still exist |
   | Java in one or a few modules | The install gate, then `mvn -pl <module> -am install` for each touched module (its tests and those of the modules it needs) |
   | `quant-core` or `quant-test` (every module depends on them), a `pom.xml`, `config/**` | The install gate, then the full verify |

3. **Commands**:

   ```bash
   # The install gate: compile everything, Checkstyle, ErrorProne/NullAway, tests compiled but not run
   mvn -B -Djacoco.check.skip=true -DskipTests install > <log> 2>&1; echo "exit $?"
   grep -c 'errorprone.info' <log>    # ErrorProne findings print with this link and no [WARNING]: must be 0

   # The full verify: every test, the coverage checks, Javadoc
   mvn -B verify > <log> 2>&1; echo "exit $?"
   grep -E 'Tests run:.*Fail|BUILD|ERROR' <log> | tail -20
   ```

4. **Report** each gate green or red with its first failing lines and the ErrorProne count. Re-run a failed test once on its own (`mvn -pl <module> -Dtest='Class#method' test`); if it then passes, report it as flaky with the failure, never as green.
