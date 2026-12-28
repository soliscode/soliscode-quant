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

# Makes an alpha release, 0.MINOR.N (docs/design/reference/build-and-test.md, "release.sh"; RELEASES.md). The series
# 0.MINOR is the POM's revision's. Installs it into the local Maven repository, writes its entry in RELEASES.md, commits
# "Release <version>" and tags v<version>. Nothing is deployed, and the script pushes nothing: the release skill does.
#
# Usage: scripts/release/release.sh --changes <file>
#   <file> holds the release's changes as Markdown bullets, without a heading.

set -euo pipefail

die() { echo "release.sh: $*" >&2; exit 1; }

changes=""
while [[ $# -gt 0 ]]; do
    case "$1" in
        --changes) [[ $# -ge 2 ]] || die "--changes needs a file"; changes="$2"; shift 2 ;;
        *) die "unknown argument '$1'. Usage: release.sh --changes <file>" ;;
    esac
done
[[ -n "$changes" ]] || die "usage: release.sh --changes <file>"
[[ -s "$changes" ]] || die "the changes file '$changes' does not exist or is empty"
if grep -qE '^ {0,3}#' "$changes"; then
    die "the changes file has a heading; it holds the bullets only (the script adds ### Changes)"
fi
changes=$(cd "$(dirname "$changes")" && pwd)/$(basename "$changes")

root=$(git rev-parse --show-toplevel)
cd "$root"
# shellcheck source=../lib/records.sh
source "$root/scripts/lib/records.sh"

# 1. On main, with a clean working copy.
[[ "$(git symbolic-ref --short -q HEAD || true)" == "main" ]] || die "not on main"
[[ -z "$(git status --porcelain)" ]] || die "the working copy is not clean (git status)"

# 2. The version: the series from the POM's revision (0.2-SNAPSHOT gives 0.2), and one past the series' highest
#    v<series>.<digits> tag, or <series>.0 if it has none. The series' tags must agree with origin's, so that a clone
#    missing a release tag cannot pick a version already released.
revision=$(sed -n 's:.*<revision>\(.*\)</revision>.*:\1:p' pom.xml | head -1)
# Major 0 only: every release is an alpha until the user decides on 1.0 (#89), which changes this check with it.
[[ "$revision" =~ ^(0\.(0|[1-9][0-9]*))-SNAPSHOT$ ]] \
    || die "the POM's revision '$revision' is not 0.MINOR-SNAPSHOT: every release before 1.0 is an alpha, 0.MINOR.N (RELEASES.md)"
series="${BASH_REMATCH[1]}"
series_re="^v${series//./\\.}\.(0|[1-9][0-9]*)$"

# The series' tags here and on origin, each with its peeled commit. A failed lookup stops the script: an unreachable
# origin must not read as one with no tags.
local_tags=$(git tag --list "v$series.*" | grep -E "$series_re" || true)
remote_refs=$(git ls-remote --tags origin) \
    || die "could not read origin's tags (git ls-remote --tags origin); the version is chosen only against origin's"
while read -r sha ref; do
    [[ -n "$ref" ]] || continue
    name=${ref#refs/tags/}
    [[ "$name" =~ $series_re ]] || continue
    peeled=$(awk -v r="$ref^{}" '$2 == r {print $1}' <<< "$remote_refs")
    remote_commit=${peeled:-$sha}
    local_commit=$(git rev-parse -q --verify "refs/tags/$name^{commit}" || true)
    [[ -n "$local_commit" ]] \
        || die "origin has the tag $name, which this clone lacks. Fetch the tags (git fetch --tags origin) and run again."
    [[ "$local_commit" == "$remote_commit" ]] \
        || die "the tag $name is at $local_commit here and at $remote_commit on origin. Reconcile it before releasing."
done <<< "$remote_refs"
# The reverse: a tag of the series only here would move the version past origin's.
while read -r name; do
    [[ -n "$name" ]] || continue
    grep -qE "[[:space:]]refs/tags/${name//./\\.}$" <<< "$remote_refs" \
        || die "the tag $name is here but not on origin. Push it if it is a release (git push origin refs/tags/$name), or delete it (git tag -d $name), and run again."
done <<< "$local_tags"

last=$(sort -t. -k3,3n <<< "$local_tags" | tail -1)
if [[ -z "$last" ]]; then
    n=0
else
    n=$(( ${last##*.} + 1 ))
fi
version="$series.$n"
tag="v$version"
git rev-parse -q --verify "refs/tags/$tag" > /dev/null && die "the tag $tag exists already"

# 3. A green full verify on record for HEAD's tree.
tree=$(git rev-parse 'HEAD^{tree}')
record="$(records_dir)/verified/$tree"
[[ -f "$record" ]] || die "no green full verify on record for HEAD's tree $tree. Run scripts/verify.sh on main first."
tests=$(sed -n 's/^tests=//p' "$record")
commit=$(git rev-parse HEAD)
short=$(git rev-parse --short HEAD)

# 4. Build and install the release. The record shows the tests green for this tree.
echo "release.sh: building and installing $version from $short"
mvn -B -Drevision="$version" -DskipTests -Djacoco.check.skip=true clean install

# 5. The entry in RELEASES.md. From here, a failure restores RELEASES.md from HEAD.
restore() {
    echo "release.sh: failed; restoring RELEASES.md from HEAD" >&2
    git checkout HEAD -- RELEASES.md
}
trap restore ERR INT TERM

python3 -I - "$root/RELEASES.md" "$changes" "$version" "$(date +%Y-%m-%d)" "$short" "$tests" <<'EOF'
import re, sys
path, changes_path, version, date, commit, tests = sys.argv[1:]
text = open(path, encoding="utf-8").read()
changes = open(changes_path, encoding="utf-8").read().strip()
entry = (
    f"## {version} — {date}\n\n"
    f"An alpha release: before 1.0, any release may change the public API.\n\n"
    f"Commit `{commit}`. Full verify: Tests run: {tests}, Failures: 0, Errors: 0.\n\n"
    f"Install coordinates: `com.soliscode:quant-analytics:{version}`, with its parent POM "
    f"`com.soliscode:soliscode-quant:{version}`.\n\n"
    f"### Changes\n{changes}\n\n"
)
text = text.replace("No release has been made yet.\n\n", "", 1)
unreleased = re.search(r"^## Unreleased\n.*?(?=^## |\Z)", text, flags=re.M | re.S)
if unreleased:
    # An empty "## Unreleased" stays above the new entry, for the next tasks' changes.
    text = text[:unreleased.start()] + "## Unreleased\n\n" + entry + text[unreleased.end():]
else:
    newest = re.search(r"^## \d+\.\d+\.\d+ ", text, flags=re.M)
    if newest:
        text = text[:newest.start()] + entry + text[newest.start():]
    else:
        text = text.rstrip("\n") + "\n\n" + entry
open(path, "w", encoding="utf-8").write(text.rstrip("\n") + "\n")
EOF

# 6. Commit and tag, locally.
git add RELEASES.md
git commit -q -m "Release $version"
trap - ERR INT TERM
release_commit=$(git rev-parse HEAD)
if ! git tag -a "$tag" -m "Release $version" "$release_commit"; then
    die "the release commit is made, but tagging failed. Tag it by hand: git tag -a $tag -m \"Release $version\" $release_commit"
fi
echo "release.sh: released $version (commit $(git rev-parse --short HEAD), tag $tag), built from $commit. Nothing pushed."
