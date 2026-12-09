#!/bin/bash
# Tests for mine/koreader/plugins/estekhareh.koplugin/rand.sh
# Run: bash tests/test_rand.sh   (from any directory)
set -u
HERE="$(cd "$(dirname "$0")" && pwd)"
RAND="$HERE/../mine/koreader/plugins/estekhareh.koplugin/rand.sh"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
fails=0

check() { # name expected_exit actual_exit
    if [ "$2" = "$3" ]; then echo "ok   $1"; else echo "FAIL $1 (exit $3, want $2)"; fails=$((fails + 1)); fi
}

# Small CSV: header + rows for indexes 1, 3, 5
printf 'filename,a,b\none.html,x1,y1\nthree.html, x3 ,y3\nfive.html,x5,y5\n' > "$TMP/small.csv"

out=$(cd "$TMP" && bash "$RAND" --help); check "help exits 0" 0 $?
case "$out" in *Usage:*) echo "ok   help prints usage" ;; *) echo "FAIL help prints usage"; fails=$((fails + 1)) ;; esac

out=$(CSV_FILE="$TMP/small.csv" bash "$RAND" 3); check "index 3 via CSV_FILE" 0 $?
want=$'3\nthree.html\nx3\ny3'
[ "$out" = "$want" ] && echo "ok   index 3 prints row and trims columns" || { echo "FAIL index 3 output: $out"; fails=$((fails + 1)); }

# Regression: a numeric first arg used to be read as the CSV path
out=$(cd "$TMP" && bash "$RAND" 5); check "numeric arg uses default source.csv" 0 $?
[ "$(echo "$out" | head -1)" = "5" ] && echo "ok   numeric arg echoes index" || { echo "FAIL numeric arg output"; fails=$((fails + 1)); }

CSV_FILE="$TMP/small.csv" bash "$RAND" 4 >/dev/null 2>&1; check "even index rejected" 2 $?
CSV_FILE="$TMP/small.csv" bash "$RAND" 605 >/dev/null 2>&1; check "index > 603 rejected" 2 $?
CSV_FILE="$TMP/small.csv" bash "$RAND" 7 >/dev/null 2>&1; check "row past end of CSV" 2 $?
bash "$RAND" "$TMP/missing.csv" >/dev/null 2>&1; check "missing CSV file" 1 $?

for i in 1 2 3 4 5 6 7 8 9 10; do
    n=$(cd "$TMP" && bash "$RAND" | head -1)
    if ! [[ "$n" =~ ^[0-9]+$ ]] || [ $((n % 2)) -eq 0 ] || [ "$n" -lt 1 ] || [ "$n" -gt 603 ]; then
        echo "FAIL random index out of range: $n"; fails=$((fails + 1)); break
    fi
done
[ "$i" = 10 ] && echo "ok   random index odd and in 1..603"

echo "$fails failure(s)"
[ "$fails" -eq 0 ]
