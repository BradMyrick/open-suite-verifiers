#!/usr/bin/env bash
# Print what a result from CHECKLIST.md is to be read against, for a report:
# the suite's path, its commit and branch, the Java version, and the SHA-256
# of demo-extension.jar. Needs bash, git, a JDK and sha256sum (or shasum).
#
#   ./versions.sh /path/to/open-suite
#   OPENSUITE_HOME=/path/to/open-suite ./versions.sh
set -uo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
JAR="$HERE/demo-extension.jar"

SUITE="${1:-${OPENSUITE_HOME:-}}"
if [ -z "$SUITE" ]; then
    echo "usage: $0 /path/to/open-suite" >&2
    echo "   or: OPENSUITE_HOME=/path/to/open-suite $0" >&2
    exit 2
fi
if [ -d "$SUITE" ]; then
    SUITE="$(cd "$SUITE" && pwd)"
    echo "suite path: $SUITE"
else
    echo "suite path: $SUITE (not a directory)"
fi

# "not known" rather than a failure: the rest of the report is still worth having.
if COMMIT="$(git -C "$SUITE" rev-parse HEAD 2>/dev/null)"; then
    BRANCH="$(git -C "$SUITE" rev-parse --abbrev-ref HEAD 2>/dev/null)"
    CHANGES=""
    [ -z "$(git -C "$SUITE" status --porcelain 2>/dev/null)" ] || CHANGES=" (with uncommitted changes)"
    echo "suite commit: $COMMIT$CHANGES"
    echo "suite branch: $BRANCH"
else
    echo "suite commit: not known (no git repository at $SUITE)"
    echo "suite branch: not known"
fi

echo "java version:"
if command -v java >/dev/null 2>&1; then
    java -version 2>&1 | sed 's/^/  /'
else
    echo "  not known (java is not on the PATH)"
fi

if [ ! -f "$JAR" ]; then
    echo "demo-extension.jar sha256: not known (no $JAR)"
elif command -v sha256sum >/dev/null 2>&1; then
    echo "demo-extension.jar sha256: $(sha256sum "$JAR" | cut -d' ' -f1)"
elif command -v shasum >/dev/null 2>&1; then
    echo "demo-extension.jar sha256: $(shasum -a 256 "$JAR" | cut -d' ' -f1)"
else
    echo "demo-extension.jar sha256: not known (no sha256sum or shasum on the PATH)"
fi
