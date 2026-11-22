---
name: release
description: Make a local release of the libraries (0.1.N) from main — installed in the local Maven repository, recorded in RELEASES.md and tagged, then main pushed (the tag stays local) and the Javadoc published to GitLab Pages. Only when the user runs /release.
disable-model-invocation: true
---

# Release

A release is made only when the user runs `/release`. Merging a task does not make one. The release pushes `main`, so that the Javadoc pipeline runs on the release commit; the tag stays local unless the user asks for it to be pushed.

**Built.** The release script, `scripts/release/release.sh`, and the `${revision}` version it sets were built by #3. `docs/design/reference/build-and-test.md`, "Releases", says what the script does, step by step, and what it does when a step fails.

The version scheme is in `RELEASES.md`: `main` is `0.1-SNAPSHOT`; a release is `0.1.N`, one past the highest `v0.1.*` tag, tagged `v0.1.N`. A release covers every task merged since the previous tag.

## Steps

1. **Preconditions.**
   - Be on `main` with a clean working copy, as the script requires: `git status --porcelain` prints nothing (no change to a tracked file, no untracked file `.gitignore` does not exclude). If the Java language server has modified Eclipse files (`.settings/`, `.classpath`, `.project`, `.factorypath`), or anything else is uncommitted, save it as a patch in the scratchpad, restore it, and reapply the patch at the end.
   - The git hooks are installed (`git config core.hooksPath` says `scripts/git-hooks`), and no other Maven build is running: the script builds, and its commit runs the pre-commit hook.
   - There must be at least one task merged since the last tag (`git log --first-parent --oneline $(git describe --tags --abbrev=0 --match 'v0.1.*')..HEAD`, or all of `main` before the first release). If there is none, say so and stop.
2. **Build record.** `release.sh` needs a green full verify on record for HEAD's tree: `scripts/verify.sh` writes it, in `$(git rev-parse --git-common-dir)/soliscode/verified/<tree>`. Check with `ls "$(git rev-parse --git-common-dir)/soliscode/verified/$(git rev-parse 'HEAD^{tree}')"`. A task branch's run counts when the squash merge's tree is identical to the branch's. If there is no record, run `scripts/verify.sh` once on `main`, in the background, and wait for it. If it is not green, stop and report the failures.
3. **Changes.** Write what a user of the libraries sees differently to a file in the scratchpad, as Markdown bullets in the entry format's style, with no heading (the script adds `### Changes`): new and changed public types and methods, changed results of a calculation, conventions, removed or deprecated API, new dependencies. Group them by task, and write "None." if nothing changes. If the user gave notes with `/release`, use those. If `RELEASES.md` has an `## Unreleased` section, start from its bullets (the tasks wrote them as they merged); `release.sh` replaces that section with the release's entry.
4. **Release:** `scripts/release/release.sh --changes <file>`.
5. **Push `main`:** `git push origin main` (the pre-push hook runs). Not the tag. The user's decision on #80 (2026-11-22): the publish's pipeline runs on `main` as GitLab has it. A failed push (the pre-push hook refuses, or `origin/main` has moved) does not undo the release either: never rebase, amend or re-tag the release commit. Report the hook's message and the cause, and push once it is fixed. Don't start step 6 until the push has succeeded: its pipeline runs on `main` as GitLab has it, which may lack `.gitlab-ci.yml` or the release commit. While the push is blocked, `scripts/publish-javadoc.sh --store-only 0.1.N` may build and store the version, which starts no pipeline.
6. **Publish the Javadoc:** `scripts/publish-javadoc.sh 0.1.N`, in the background (`run_in_background`), and wait for it. It builds the tag's Javadoc in a worktree of `v0.1.N`, stores it in the project's package registry, starts the `pages` pipeline and runs it on this Mac's project runner, then checks the site, `https://soliscode.gitlab.io/soliscode-quant/latest/` (`docs/design/reference/build-and-test.md`, "The published Javadoc"). It needs `glab` logged in, Docker running and the runner registered (`scripts/publish-javadoc.sh --check 0.1.N` says whether it is ready, and changes nothing). A failed publish does not undo the release: the tag, the release commit and the installed artifacts stand. Report the failure and its log, fix the cause, and run the script again, which skips a version already stored; never re-release. If the cause is in the tagged tree itself (0.1.1's `site.xml`, #80), every run fails the same way: that version stays unpublished, and the fix ships in the next release.
7. **Report** the version, the tag, the release commit, the tasks it covers, the summary of changes, the push, and the publish's result (the Pages URL, or the failure). The tag stays local unless the user asks for it to be pushed.
