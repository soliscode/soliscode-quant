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

# The full verify, from clean, and the record of it that release.sh needs
# (docs/design/reference/build-and-test.md, "The record of a green build").
#
# Usage: scripts/verify.sh        (no arguments)

set -euo pipefail

die() { echo "verify.sh: $*" >&2; exit 1; }

[[ $# -eq 0 ]] || die "takes no arguments: the record must stand for the full verify"
[[ -z "${MAVEN_ARGS:-}" ]] || die "MAVEN_ARGS is set ('$MAVEN_ARGS'); Maven would add it to the build. Unset it."
[[ "${MAVEN_OPTS:-}" != *-D* ]] || die "MAVEN_OPTS sets a property ('$MAVEN_OPTS'), which could change the build. Unset it."

root=$(git rev-parse --show-toplevel)
cd "$root"
# shellcheck source=lib/records.sh
source "$root/scripts/lib/records.sh"

records=$(records_dir)
mkdir -p "$records/verified"
log="$records/verify.log"

tree=$(working_tree)
commit=$(git rev-parse HEAD)
echo "verify.sh: mvn -B clean verify, for tree $tree (HEAD $commit); log in $log"

if ! mvn -B clean verify > "$log" 2>&1; then
    grep -E '\[ERROR\]|Tests run:.*(Failures: [1-9]|Errors: [1-9])' "$log" | head -30 >&2 || true
    die "the build failed; nothing recorded. Log: $log"
fi

# The modules of the reactor, from the root POM's <modules>. Only their outputs count: a clone that built
# an older tree can hold the target/ of a module that is gone (quant-core, quant-collection and quant-test
# until #40), which git ignores and mvn clean no longer visits.
modules=$(python3 -I - "$root/pom.xml" <<'EOF'
import sys, xml.etree.ElementTree as ET
ns = {"m": "http://maven.apache.org/POM/4.0.0"}
print(" ".join(m.text.strip() for m in ET.parse(sys.argv[1]).getroot().findall("m:modules/m:module", ns)))
EOF
)
read -r -a modules <<< "$modules"
[[ ${#modules[@]} -gt 0 ]] || die "the root POM lists no modules"

# The test totals, from every module's Surefire XML.
totals=$(python3 -I - "$root" "${modules[@]}" <<'EOF'
import glob, sys, xml.etree.ElementTree as ET
t = f = e = s = 0
for p in [x for m in sys.argv[2:] for x in glob.glob(f"{sys.argv[1]}/{m}/target/surefire-reports/TEST-*.xml")]:
    r = ET.parse(p).getroot()
    t += int(r.get("tests", 0)); f += int(r.get("failures", 0))
    e += int(r.get("errors", 0)); s += int(r.get("skipped", 0))
print(t, f, e, s)
EOF
)
read -r tests failures errors skipped <<< "$totals"
[[ "$tests" -gt 0 ]] || die "the build ran no tests; nothing recorded"
[[ "$failures" -eq 0 && "$errors" -eq 0 ]] || die "the reports show $failures failures and $errors errors; nothing recorded"

# Every module with main code met its coverage check; none was skipped (no jacoco.exec, a skip flag).
expected=0
for m in "${modules[@]}"; do
    if [[ -d "$m/src/main/java" ]]; then expected=$((expected + 1)); fi
done
met=$(grep -c 'All coverage checks have been met.' "$log" || true)
[[ "$met" -eq "$expected" ]] || die "$met of $expected modules met a coverage check; nothing recorded"
if grep -q 'Skipping JaCoCo execution' "$log"; then
    die "a JaCoCo goal was skipped; nothing recorded"
fi

# No class in two of the modules' jars. The enforcer's banDuplicateClasses sees only a module's
# dependencies, so it never compares a module's own classes with those of a module that does not depend on it.
# quant-analytics is the only module today; the check keeps its meaning when quant-benchmarks (#31) joins it.
dups=$(for m in "${modules[@]}"; do
        for jar in "$m"/target/"$m"-*.jar; do
            [[ -e "$jar" ]] || continue
            unzip -Z1 "$jar" | grep '\.class$' | grep -v 'module-info' || true
        done
    done | sort | uniq -d)
[[ -z "$dups" ]] || die "classes in more than one module: $dups; nothing recorded"

after=$(working_tree)
[[ "$after" == "$tree" ]] || die "the working copy changed while the build ran ($tree, now $after); nothing recorded"

cat > "$records/verified/$tree" <<EOF
date=$(date -u +%Y-%m-%dT%H:%M:%SZ)
commit=$commit
tree=$tree
tests=$tests
failures=$failures
errors=$errors
skipped=$skipped
EOF
echo "verify.sh: green. Tests run: $tests, Failures: 0, Errors: 0, Skipped: $skipped. Recorded for tree $tree."
