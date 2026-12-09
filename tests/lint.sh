#!/bin/sh
# Static checks: every Lua file compiles under LuaJIT (KOReader's runtime),
# and every shell script passes shellcheck at error level.
# Needs: luajit, shellcheck.
ROOT=$(cd "$(dirname "$0")/.." && pwd)
cd "$ROOT" || exit 1
fails=0

for f in $(git ls-files '*.lua'); do
    if ! luajit -b "$f" /dev/null; then
        echo "FAIL - Lua syntax: $f"; fails=$((fails + 1))
    fi
done
echo "Lua: $(git ls-files '*.lua' | wc -l | tr -d ' ') files checked"

# SC3043: `local` is fine in BusyBox ash and dash, which is what runs these on device.
if ! git ls-files '*.sh' | xargs shellcheck -s sh -e SC3043 -S error; then
    echo "FAIL - shellcheck"; fails=$((fails + 1))
fi
echo "Shell: $(git ls-files '*.sh' | wc -l | tr -d ' ') files checked"

[ $fails -eq 0 ] && echo "lint passed" || exit 1
