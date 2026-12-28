---
name: release
description: Make an alpha release of the library (0.MINOR.N, from the POM's revision) from main — installed in the local Maven repository, recorded in RELEASES.md and tagged, main and the tag pushed to GitHub with a GitHub release marked a pre-release, and its Javadoc published to GitHub Pages. Never a 1.0. Only when the user runs /release.
disable-model-invocation: true
---

# Release

A release is made only when the user runs `/release`. Merging a task does not make one.

**Every release is an alpha** (the user's decision, #89): the library is not ready for 1.0, so a release is `0.MINOR.N`, and the documents, its `RELEASES.md` entry and its GitHub release say so. `release.sh` refuses a `revision` of 1.0 or later. If the user asks for a 1.0, that is a decision about the version scheme and a task of its own, not a run of this skill. The version has no `-alpha` suffix: the parent's Javadoc publishing takes numeric versions only.

**Built.** The release script, `scripts/release/release.sh`, and the `${revision}` version it sets were built by #3; the series from `revision` and the check of `origin`'s tags by #89. `docs/design/reference/build-and-test.md`, "Releases", says what the script does, step by step, and what it does when a step fails.

The version scheme is in `RELEASES.md`: `main` is `0.2-SNAPSHOT`; a release is one past the highest tag of the series in `revision`, `v0.2.N`, from `0.2.0`. A release covers every task merged since the previous release tag. Nothing is deployed to Maven Central.

## Steps

1. **Preconditions.**
   - Be on `main` with a clean working copy, as the script requires: `git status --porcelain` prints nothing (no change to a tracked file, no untracked file `.gitignore` does not exclude). If the Java language server has modified Eclipse files (`.settings/`, `.classpath`, `.project`, `.factorypath`), or anything else is uncommitted, save it as a patch in the scratchpad, restore it, and reapply the patch at the end.
   - The git hooks are installed (`git config core.hooksPath` says `scripts/git-hooks`), and no other Maven build is running: the script builds, and its commit runs the pre-commit hook.
   - The tags are fetched (`git fetch --tags origin`): `release.sh` refuses a clone whose tags of the series differ from `origin`'s.
   - There must be at least one task merged since the last release tag (`git log --first-parent --oneline $(git tag --list 'v[0-9]*' --sort=-v:refname | head -1)..HEAD`). If there is none, say so and stop.
2. **Build record.** `release.sh` needs a green full verify on record for HEAD's tree: `scripts/verify.sh` writes it, in `$(git rev-parse --git-common-dir)/soliscode/verified/<tree>`. Check with `ls "$(git rev-parse --git-common-dir)/soliscode/verified/$(git rev-parse 'HEAD^{tree}')"`. A task branch's run counts when the squash merge's tree is identical to the branch's. If there is no record, run `scripts/verify.sh` once on `main`, in the background, and wait for it. If it is not green, stop and report the failures.
3. **Changes.** Write what a user of the library sees differently to a file in the scratchpad, as Markdown bullets in the entry format's style, with no heading (the script adds `### Changes`): new and changed public types and methods, changed results of a calculation, conventions, removed or deprecated API, new dependencies. Group them by task, and write "None." if nothing changes. If the user gave notes with `/release`, use those. Start from the bullets under `RELEASES.md`'s `## Unreleased` (the tasks wrote them as they merged); `release.sh` puts the release's entry in place of that section's contents, and leaves an empty `## Unreleased` above it.
4. **Release:** `scripts/release/release.sh --changes <file>`. It prints the version it made.
5. **Push `main` and the tag:** `git push origin main` (the pre-push hook runs), then `git push origin refs/tags/v<version>`. The Javadoc's publish needs both on GitHub. A failed push (the pre-push hook refuses, or `origin/main` has moved) does not undo the release: never rebase, amend or re-tag the release commit. Report the hook's message and the cause, and push once it is fixed. Don't start step 6 until both pushes have succeeded.
6. **Make the GitHub release, a pre-release:** `gh release create v<version> --verify-tag --prerelease --title "SolisCode Quant <version> (alpha)" --notes "An alpha release: any release before 1.0 may change the public API. See RELEASES.md."`. Make it before step 7: `publish-javadoc.sh` makes one that is not marked a pre-release if there is none.
7. **Publish the Javadoc:** `scripts/publish-javadoc.sh <version>`, in the background (`run_in_background`), and wait for it. It builds the tag's Javadoc in a worktree of the tag, stores it on the tag's GitHub release, runs the `pages` workflow, then checks the site, `https://soliscode.github.io/soliscode-quant/latest/` (`docs/design/reference/build-and-test.md`, "The published Javadoc"). It needs `gh` logged in (`scripts/publish-javadoc.sh --check <version>` says whether the repository is ready, and changes nothing). A failed publish does not undo the release: the tag, the release commit and the installed artifacts stand. Report the failure and its log, fix the cause, and run the script again, which skips a version already stored; never re-release. If the cause is in the tagged tree itself (0.1.1's `site.xml`, #80), every run fails the same way: that version stays unpublished, and the fix ships in the next release.
   **Once, at the first publish after #89:** the site then exists, so mark it Built in `CLAUDE.md` and `build-and-test.md`, take the "The site is new" sentence out of `docs/user-guide/reference/api.md`, and delete this paragraph, in the next task.
8. **Report** the version, that it is an alpha, the tag, the release commit, the tasks it covers, the summary of changes, the pushes, and the publish's result (the Pages URL, or the failure). The user guide still describes the version before it (`grep -rnE 'next release|newest release|on .main.|<the version before it>' docs/user-guide` lists where): the release's commit changes only `RELEASES.md`, so the next task moves it.
