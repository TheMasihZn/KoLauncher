#!/usr/bin/env bash
# Tests for mine/koreader/plugins/estekhareh.koplugin/rand.sh
# Run: bash tests/test_rand.sh   (exit 0 = all passed)
set -u
here="$(cd "$(dirname "$0")" && pwd)"
script="$here/../mine/koreader/plugins/estekhareh.koplugin/rand.sh"
pass=0; fail=0
ok()   { pass=$((pass + 1)); echo "ok   - $1"; }
bad()  { fail=$((fail + 1)); echo "FAIL - $1"; }
check() { if [ "$2" = "$3" ]; then ok "$1"; else bad "$1 (expected '$3', got '$2')"; fi; }

tmp="$(mktemp -d)"; trap 'rm -rf "$tmp"' EXIT
printf 'filename,a,b\n3.html,x3,y3\n1.html, x1 , y1\n' > "$tmp/small.csv"

# A requested index selects n.html, not the n-th row
out="$(bash "$script" 1)";         check "index 1 exits 0" "$?" 0
check "index 1 prints n first" "$(echo "$out" | sed -n 1p)" 1
check "index 1 selects 1.html" "$(echo "$out" | sed -n 2p)" 1.html
out="$(bash "$script" 603)";       check "index 603 selects 603.html" "$(echo "$out" | sed -n 2p)" 603.html
out="$(bash "$script" 99)";        check "index 99 selects 99.html" "$(echo "$out" | sed -n 2p)" 99.html

# Invalid indexes
bash "$script" 2   >/dev/null 2>&1; check "even index exits 2" "$?" 2
bash "$script" 605 >/dev/null 2>&1; check "index > 603 exits 2" "$?" 2

# Random pick: printed n always matches the selected file
for _ in 1 2 3 4 5 6 7 8 9 10; do
  out="$(bash "$script")" || { bad "random run exits 0"; continue; }
  n="$(echo "$out" | sed -n 1p)"; f="$(echo "$out" | sed -n 2p)"
  if [ "$f" = "$n.html" ] && [ $((n % 2)) -eq 1 ] && [ "$n" -ge 1 ] && [ "$n" -le 603 ]; then ok "random n=$n matches $f"; else bad "random n=$n vs $f"; fi
done

# CSV selection: argument, env var, missing file
out="$(CSV_FILE="$tmp/small.csv" bash "$script" 1)"
check "CSV_FILE env is used" "$(echo "$out" | sed -n 2p)" 1.html
check "columns are trimmed" "$(echo "$out" | sed -n 3p)" x1
bash "$script" "$tmp/missing.csv" >/dev/null 2>&1; check "missing CSV exits 1" "$?" 1
CSV_FILE="$tmp/small.csv" bash "$script" 5 >/dev/null 2>&1; check "absent page exits 2" "$?" 2
bash "$script" --help | grep -q Usage; check "--help prints usage" "$?" 0

echo "# $pass passed, $fail failed"
[ "$fail" -eq 0 ]
