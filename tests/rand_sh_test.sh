#!/bin/sh
# Tests for mine/koreader/plugins/estekhareh.koplugin/rand.sh
# Run: sh tests/rand_sh_test.sh   (uses `sh`, like KOReader does on the Kindle)
# Set SHELL_UNDER_TEST to try another shell, e.g. SHELL_UNDER_TEST="busybox sh".

ROOT=$(cd "$(dirname "$0")/.." && pwd)
SCRIPT="$ROOT/mine/koreader/plugins/estekhareh.koplugin/rand.sh"
RUN=${SHELL_UNDER_TEST:-sh}
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
fails=0

ok()   { echo "ok   - $1"; }
fail() { echo "FAIL - $1"; fails=$((fails + 1)); }

# expect NAME WANT_CODE GOT_CODE
expect_code() {
    if [ "$2" = "$3" ]; then ok "$1"; else fail "$1 (exit $3, want $2)"; fi
}

# A small CSV: header + 3 data rows, with spaces to trim
printf 'filename,a,b\n1.html, x1 ,y1\n3.html,x3,y3\n5.html,x5 , y5\n' > "$TMP/small.csv"

# 1. Requested index from the plugin (numeric first arg) uses the default CSV
out=$($RUN "$SCRIPT" 5); code=$?
expect_code "index 5 exits 0" 0 "$code"
first=$(echo "$out" | sed -n 1p)
[ "$first" = "5" ] && ok "index 5 prints 5 first" || fail "index 5 prints '$first' first"

# 2. Index with a custom CSV via CSV_FILE
out=$(CSV_FILE="$TMP/small.csv" $RUN "$SCRIPT" 3); code=$?
expect_code "CSV_FILE + index 3 exits 0" 0 "$code"
want=$(printf '3\n3.html\nx3\ny3')
[ "$out" = "$want" ] && ok "index 3 prints row 3.html, one column per line" || fail "index 3 printed: $out"

# 3. Columns are trimmed
out=$(CSV_FILE="$TMP/small.csv" $RUN "$SCRIPT" 1)
want=$(printf '1\n1.html\nx1\ny1')
[ "$out" = "$want" ] && ok "columns are trimmed" || fail "trim printed: $out"

# 4. Leading zeros are decimal, not octal
out=$(CSV_FILE="$TMP/small.csv" $RUN "$SCRIPT" 05 | sed -n 2p)
[ "$out" = "5.html" ] && ok "index 05 reads as 5" || fail "index 05 gave '$out'"

# 5. Even, zero and out-of-range indexes are rejected with exit 2
for n in 4 0 605; do
    $RUN "$SCRIPT" "$n" >/dev/null 2>&1; expect_code "index $n rejected" 2 $?
done

# 6. Index past the end of a short CSV exits 2
CSV_FILE="$TMP/small.csv" $RUN "$SCRIPT" 101 >/dev/null 2>&1
expect_code "index past end of CSV exits 2" 2 $?

# 7. Missing CSV path exits 1
$RUN "$SCRIPT" "$TMP/missing.csv" >/dev/null 2>&1
expect_code "missing CSV exits 1" 1 $?

# 8. CSV path as first arg beats CSV_FILE
out=$(CSV_FILE="$TMP/missing.csv" $RUN "$SCRIPT" "$TMP/small.csv" 2>/dev/null); code=$?
# small.csv has 3 data rows, so a random pick may be past the end (exit 2); it must not be exit 1
[ "$code" != 1 ] && ok "CSV arg overrides CSV_FILE" || fail "CSV arg ignored (exit 1)"

# 9. Random pick on the bundled CSV: odd number 1..603, then columns
i=0
while [ $i -lt 20 ]; do
    out=$($RUN "$SCRIPT"); code=$?
    n=$(echo "$out" | sed -n 1p)
    if [ "$code" != 0 ] || [ $((n % 2)) -ne 1 ] || [ "$n" -lt 1 ] || [ "$n" -gt 603 ]; then
        fail "random pick $i gave exit $code, n=$n"; break
    fi
    i=$((i + 1))
done
[ $i -eq 20 ] && ok "20 random picks are odd, in 1..603, exit 0"

# 10. --help exits 0
$RUN "$SCRIPT" --help >/dev/null; expect_code "--help exits 0" 0 $?

if [ $fails -ne 0 ]; then echo "$fails failed"; exit 1; fi
echo "all passed"
