#!/bin/sh
# Tests for mine/koreader/plugins/estekhareh.koplugin/rand.sh
# Runs the script with every shell given in $SHELLS (default: sh, plus bash and
# busybox when installed), because the plugin starts it with `sh`.
set -u
ROOT=$(cd "$(dirname "$0")/.." && pwd)
SCRIPT="$ROOT/mine/koreader/plugins/estekhareh.koplugin/rand.sh"
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
fails=0

if [ -z "${SHELLS:-}" ]; then
    SHELLS="sh"
    command -v bash >/dev/null 2>&1 && SHELLS="$SHELLS bash"
    command -v busybox >/dev/null 2>&1 && SHELLS="$SHELLS busybox_sh"
fi

run() { # run <shell> args...
    s=$1; shift
    if [ "$s" = busybox_sh ]; then busybox sh "$SCRIPT" "$@"; else "$s" "$SCRIPT" "$@"; fi
}

check() { # check <name> <expected> <actual>
    if [ "$2" = "$3" ]; then echo "ok   $1"
    else echo "FAIL $1"; echo "  expected: $2"; echo "  actual:   $3"; fails=$((fails + 1)); fi
}

# Small CSV: header + 3 data rows -> valid N are 1, 3, 5
printf 'filename,a,b\n1.html, one ,uno\n2.html,two,dos\n3.html,three,tres\n' > "$TMP/small.csv"

for sh in $SHELLS; do
    out=$(CSV_FILE="$TMP/small.csv" run "$sh" 3); code=$?
    check "$sh: fixed N picks data row (N+1)/2" "$(printf '3\n2.html\ntwo\ndos')" "$out"
    check "$sh: fixed N exits 0" 0 "$code"

    out=$(CSV_FILE="$TMP/small.csv" run "$sh" 1)
    check "$sh: columns are trimmed" "$(printf '1\n1.html\none\nuno')" "$out"

    out=$(run "$sh" 5 "$TMP/small.csv")
    check "$sh: N then CSV path" "$(printf '5\n3.html\nthree\ntres')" "$out"

    run "$sh" 4 "$TMP/small.csv" >/dev/null 2>&1; check "$sh: even N is rejected" 2 "$?"
    run "$sh" 605 >/dev/null 2>&1;                 check "$sh: N above 603 is rejected" 2 "$?"
    run "$sh" 7 "$TMP/small.csv" >/dev/null 2>&1;  check "$sh: missing row exits 2" 2 "$?"
    run "$sh" "$TMP/none.csv" >/dev/null 2>&1;     check "$sh: missing CSV exits 1" 1 "$?"
    run "$sh" --help >/dev/null 2>&1;              check "$sh: --help exits 0" 0 "$?"

    # Random pick from the shipped source.csv: N is odd, in range, and its row has 5 columns
    i=0
    while [ $i -lt 20 ]; do
        out=$(run "$sh"); code=$?
        n=$(echo "$out" | head -n 1)
        lines=$(echo "$out" | wc -l | tr -d ' ')
        if [ $code -ne 0 ] || [ $((n % 2)) -ne 1 ] || [ "$n" -lt 1 ] || [ "$n" -gt 603 ] || [ "$lines" -ne 6 ]; then
            check "$sh: random pick #$i is valid" "odd N in 1..603 and 5 columns" "code=$code N=$n lines=$lines"
        fi
        i=$((i + 1))
    done
    echo "ok   $sh: 20 random picks valid (unless listed above)"

    # Every odd N maps to an existing row of source.csv
    out=$(run "$sh" 603); check "$sh: N=603 exists in source.csv" 603 "$(echo "$out" | head -n 1)"
done

echo "rand_test: $fails failure(s)"
[ $fails -eq 0 ]
