#!/usr/bin/env bash
# Rebuild demo-extension.jar from DemoExtension.java, against the suite as it
# is compiled in its tree (build/, which the suite's ./build.sh or ./test.sh
# makes). Run this from anywhere.
#
#   ./build.sh /path/to/open-suite
#   OPENSUITE_HOME=/path/to/open-suite ./build.sh
#
# No path is assumed. Without the suite's path, without javac and jar, or
# without build/opensuite in the suite, this says what is missing and fails.
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"

SUITE="${1:-${OPENSUITE_HOME:-}}"
if [ -z "$SUITE" ]; then
    echo "usage: $0 /path/to/open-suite" >&2
    echo "   or: OPENSUITE_HOME=/path/to/open-suite $0" >&2
    exit 2
fi
if [ ! -d "$SUITE" ]; then
    echo "No suite at $SUITE; pass the suite's tree as the first argument, or set OPENSUITE_HOME to it" >&2
    exit 1
fi
SUITE="$(cd "$SUITE" && pwd)"

for tool in javac jar; do
    command -v "$tool" >/dev/null 2>&1 || { echo "$tool is not on the PATH; a JDK is needed (Java 25)" >&2; exit 1; }
done
[ -d "$SUITE/build/opensuite" ] || { echo "No compiled suite under $SUITE/build; run ./build.sh in the suite first" >&2; exit 1; }

OUT="$(mktemp -d)"
trap 'rm -rf "$OUT"' EXIT
javac -nowarn -d "$OUT" -cp "$SUITE/build" "$HERE/src/DemoExtension.java"
jar --create --file "$HERE/demo-extension.jar" -C "$OUT" demo
echo "Built $HERE/demo-extension.jar ($(du -h "$HERE/demo-extension.jar" | cut -f1))"
