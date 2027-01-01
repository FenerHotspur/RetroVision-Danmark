#!/usr/bin/env bash
# Pure-Java unit tests (no Android SDK needed). Used by CI and by anyone with a JDK 17+.
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
SRC=app/src/main/java/dk/sefblood/retrovision
javac -encoding UTF-8 -d "$OUT" "$SRC/XmlTime.java" "$SRC/Txt.java" "$SRC/Variety.java" "$SRC/Redact.java" "$SRC/Backoff.java" "$SRC/Adult.java" "$SRC/HealthCore.java" "$SRC/Play.java" "$SRC/Subs.java" tests/*.java
java -cp "$OUT" XmlTimeTest
java -cp "$OUT" TxtTest
java -cp "$OUT" VarietyTest
java -cp "$OUT" CoreTest
java -cp "$OUT" PlayTest
echo "ALL JVM TESTS PASSED"
