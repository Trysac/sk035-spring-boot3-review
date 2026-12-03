#!/bin/sh
# Full local validation: build, unit + e2e tests, binary exit codes, determinism, lite skill scripts.
set -eu
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT INT TERM

echo "== build"
javac -d "$tmp/cls" src/main/java/sb3review/*.java src/test/java/sb3review/TestMain.java

echo "== unit tests"
java -cp "$tmp/cls" sb3review.TestMain unit > "$tmp/unit.txt" || { cat "$tmp/unit.txt"; exit 1; }
grep 'tests passed' "$tmp/unit.txt"

echo "== e2e tests"
java -cp "$tmp/cls" sb3review.TestMain e2e > "$tmp/e2e.txt" || { cat "$tmp/e2e.txt"; exit 1; }
grep 'tests passed' "$tmp/e2e.txt"

echo "== binary exit codes"
rc=0; java -cp "$tmp/cls" sb3review.Main check testdata/clean > /dev/null || rc=$?
[ "$rc" -eq 0 ] || { echo "clean should exit 0, got $rc"; exit 1; }
rc=0; java -cp "$tmp/cls" sb3review.Main check testdata/r05-permitall > /dev/null || rc=$?
[ "$rc" -eq 1 ] || { echo "findings should exit 1, got $rc"; exit 1; }
rc=0; java -cp "$tmp/cls" sb3review.Main check testdata/empty > /dev/null 2>&1 || rc=$?
[ "$rc" -eq 2 ] || { echo "empty dir should exit 2, got $rc"; exit 1; }

echo "== determinism"
java -cp "$tmp/cls" sb3review.Main check testdata/r08-secrets --format json > "$tmp/a.json" || true
java -cp "$tmp/cls" sb3review.Main check testdata/r08-secrets --format json > "$tmp/b.json" || true
cmp "$tmp/a.json" "$tmp/b.json"

echo "== lite skill script"
scan=skill/spring-boot3-review/scripts/scan.sh
for f in skill/spring-boot3-review/scripts/*.sh; do sh -n "$f"; done
rc=0; sh "$scan" testdata/clean > "$tmp/l.txt" || rc=$?
[ "$rc" -eq 0 ] || { echo "lite scan: clean should exit 0, got $rc"; cat "$tmp/l.txt"; exit 1; }
for pair in r01-private:R01 r03-eager:R03 r05-permitall:R05 r06-post:R06 r08-secrets:R08; do
  dir=${pair%%:*}; id=${pair##*:}
  rc=0; sh "$scan" "testdata/$dir" > "$tmp/l.txt" || rc=$?
  [ "$rc" -eq 1 ] || { echo "lite scan: $dir should exit 1, got $rc"; exit 1; }
  grep -q "SK035-$id" "$tmp/l.txt" || { echo "lite scan: $dir missing $id"; exit 1; }
done
rc=0; sh "$scan" testdata/nope > /dev/null 2>&1 || rc=$?
[ "$rc" -eq 2 ] || { echo "lite scan: missing path should exit 2, got $rc"; exit 1; }

echo "== pro pack"
pro=../sk-agensi-packs/sk035/spring-boot3-review/tests/run.sh
if [ -f "$pro" ]; then sh "$pro"; fi

echo "check ok"
