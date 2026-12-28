#!/usr/bin/env bash
# Copyright 2026 Evan Bergstrom
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

# Tests scripts/release/release.sh's choice of version (docs/design/reference/build-and-test.md, "release.sh"): the
# series from the POM's revision, the tags that count, the agreement with origin's tags, and the entry it writes in
# RELEASES.md. Maven is a stub; nothing is built or installed. After soliscode-common's test of its own release.sh.
# Usage: scripts/tests/test-release.sh

set -euo pipefail

root=$(git rev-parse --show-toplevel)
failures=0
ran=0
fail() { echo "FAIL: $*" >&2; failures=$((failures + 1)); }

scratch=$(mktemp -d "${TMPDIR:-/tmp}/test-release.XXXXXX")
trap 'rm -rf "$scratch"' EXIT

mkdir -p "$scratch/stubs"
printf '#!/usr/bin/env bash\nprintf "%%s\\n" "$@" >> "$MVN_ARGS_FILE"\n' > "$scratch/stubs/mvn"
chmod +x "$scratch/stubs/mvn"
echo '- A change.' > "$scratch/changes.md"

# A scratch repository on main, with an origin, a POM of the given revision, and the v0.1.2 release.
make_repo() {   # <dir> <revision>
    local repo=$1
    git init -q -b main "$repo"
    git -C "$repo" config user.email test@example.com
    git -C "$repo" config user.name test
    git -C "$repo" config commit.gpgSign false
    git -C "$repo" config tag.gpgSign false
    mkdir -p "$repo/scripts/release" "$repo/scripts/lib"
    cp "$root/scripts/release/release.sh" "$repo/scripts/release/"
    cp "$root/scripts/lib/records.sh" "$repo/scripts/lib/"
    printf '<project>\n  <properties>\n    <revision>%s</revision>\n  </properties>\n</project>\n' "$2" > "$repo/pom.xml"
    printf '# Releases\n\n## Unreleased\n\n- Pending.\n\n## 0.1.2 — 2026-11-22\n\nOld.\n' > "$repo/RELEASES.md"
    git -C "$repo" add -A
    git -C "$repo" commit -q -m one
    git -C "$repo" tag -a -m 0.1.2 v0.1.2
    git -C "$repo" tag v0.2.x-not-a-release
    git init -q --bare "$repo.origin.git"
    git -C "$repo" remote add origin "$repo.origin.git"
    git -C "$repo" push -q origin main --tags
}

# Records a green full verify for HEAD's tree, as verify.sh does.
verified() {
    local dir="$1/.git/soliscode/verified"
    mkdir -p "$dir"
    printf 'tests=7\n' > "$dir/$(git -C "$1" rev-parse 'HEAD^{tree}')"
}

# Runs release.sh in a repository; prints its output, and its exit status as the last line.
release() {
    local status=0 out
    rm -f "$scratch/mvn-args"
    out=$(cd "$1" && PATH="$scratch/stubs:$PATH" MVN_ARGS_FILE="$scratch/mvn-args" \
          bash scripts/release/release.sh --changes "$scratch/changes.md" 2>&1) || status=$?
    printf '%s\nexit=%s\n' "$out" "$status"
}

expect() {   # <name> <expected: 0 or fail> <text the output must hold> <output>
    ran=$((ran + 1))
    if [[ "$2" == 0 ]]; then
        [[ "$4" == *$'\nexit=0' ]] || { fail "$1: expected success, got: $4"; return; }
    else
        [[ "$4" != *$'\nexit=0' ]] || { fail "$1: expected a refusal, got: $4"; return; }
    fi
    [[ "$4" == *"$3"* ]] || fail "$1: the output lacks '$3': $4"
}

check() {   # <name> <command...>
    ran=$((ran + 1))
    local name=$1
    shift
    "$@" || fail "$name"
}
order() { awk -v a="$2" -v b="$3" 'index($0,a)==1{n=NR} index($0,b)==1{o=NR} END{exit !(n && o && n < o)}' "$1"; }
not_built() { [[ ! -e "$scratch/mvn-args" ]]; }

# --- The first release of the series is .0; v0.1.2 and v0.2.x-not-a-release do not count. ---
a="$scratch/a"
make_repo "$a" 0.2-SNAPSHOT
verified "$a"
expect "the first 0.2 release" 0 "released 0.2.0" "$(release "$a")"
check "the tag v0.2.0" git -C "$a" rev-parse -q --verify refs/tags/v0.2.0 > /dev/null
check "the build is 0.2.0" grep -qx -- '-Drevision=0.2.0' "$scratch/mvn-args"
check "the entry says alpha" grep -q '^An alpha release: ' "$a/RELEASES.md"
check "the entry has the changes" grep -qx -- '- A change.' "$a/RELEASES.md"
check "Unreleased stays above the entry" order "$a/RELEASES.md" '## Unreleased' '## 0.2.0 '
check "the entry is above 0.1.2" order "$a/RELEASES.md" '## 0.2.0 ' '## 0.1.2 '
check "Unreleased is emptied" bash -c '! grep -q Pending "$1"' _ "$a/RELEASES.md"

# --- One past the highest, numerically: 0.2.11 after 0.2.10, which sorts below 0.2.9 as text. ---
git -C "$a" push -q origin main refs/tags/v0.2.0
for n in 1 2 3 4 5 6 7 8 9 10; do git -C "$a" tag "v0.2.$n"; done
git -C "$a" push -q origin --tags
verified "$a"
expect "the release after 0.2.10" 0 "released 0.2.11" "$(release "$a")"

# --- Without an Unreleased section, the entry goes above the newest release. ---
b="$scratch/b"
make_repo "$b" 0.3-SNAPSHOT
printf '# Releases\n\n## 0.1.2 — 2026-11-22\n\nOld.\n' > "$b/RELEASES.md"
git -C "$b" commit -q -am "no unreleased"
verified "$b"
expect "a new series, no Unreleased section" 0 "released 0.3.0" "$(release "$b")"
check "the entry is above 0.1.2 without Unreleased" order "$b/RELEASES.md" '## 0.3.0 ' '## 0.1.2 '

# --- Agreement with origin. ---
d="$scratch/d"
make_repo "$d" 0.2-SNAPSHOT
verified "$d"
git -C "$d" tag v0.2.0
git -C "$d" push -q origin refs/tags/v0.2.0
git -C "$d" tag -d v0.2.0 > /dev/null
expect "a clone missing a tag on origin" fail "origin has the tag v0.2.0, which this clone lacks" "$(release "$d")"
check "nothing built for a stale clone" not_built
git -C "$d" commit -q --allow-empty -m other
git -C "$d" tag v0.2.0
expect "a tag at another commit on origin" fail "the tag v0.2.0 is at" "$(release "$d")"
git -C "$d" remote set-url origin "$scratch/no-such-origin.git"
expect "origin unreachable" fail "could not read origin's tags" "$(release "$d")"
f="$scratch/f"
make_repo "$f" 0.2-SNAPSHOT
verified "$f"
git -C "$f" tag v0.2.10
git -C "$f" push -q origin refs/tags/v0.2.10
git -C "$f" tag v0.2.1   # its name begins v0.2.10's, so the match must be whole
expect "a tag here and not on origin" fail "the tag v0.2.1 is here but not on origin" "$(release "$f")"
check "nothing built with a local-only tag" not_built

# --- No record of a green verify. ---
g="$scratch/g"
make_repo "$g" 0.2-SNAPSHOT
expect "no green verify" fail "no green full verify on record" "$(release "$g")"
check "nothing built without a record" not_built

# --- The working copy: on main, and clean. A failure while the entry is written puts RELEASES.md back. ---
h="$scratch/h"
make_repo "$h" 0.2-SNAPSHOT
verified "$h"
git -C "$h" checkout -q -b other
expect "a branch other than main" fail "not on main" "$(release "$h")"
check "nothing built on another branch" not_built
git -C "$h" checkout -q main
echo stray > "$h/stray"
expect "an untracked file" fail "the working copy is not clean" "$(release "$h")"
check "nothing built with an unclean copy" not_built
rm "$h/stray"
printf '#!/bin/sh\nexit 1\n' > "$h/.git/hooks/pre-commit"
chmod +x "$h/.git/hooks/pre-commit"
expect "a commit the hook refuses" fail "restoring RELEASES.md" "$(release "$h")"
check "RELEASES.md is put back" git -C "$h" diff --quiet HEAD -- RELEASES.md

# --- The revision: an alpha series only, 0.MINOR. ---
for bad in 1.0-SNAPSHOT 0.2.0 0.02-SNAPSHOT 0.2.0-alpha.1; do
    e="$scratch/e-$bad"
    make_repo "$e" "$bad"
    verified "$e"
    expect "the revision $bad" fail "is not 0.MINOR-SNAPSHOT" "$(release "$e")"
    check "nothing built for $bad" not_built
done

if [[ $failures -gt 0 ]]; then
    echo "test-release.sh: $failures of $ran checks failed" >&2
    exit 1
fi
echo "test-release.sh: all $ran checks passed"
