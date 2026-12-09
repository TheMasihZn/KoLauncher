#!/bin/sh
# Compile every plugin .lua file with LuaJIT (the Lua that KOReader runs) to catch syntax errors.
set -u
ROOT=$(cd "$(dirname "$0")/.." && pwd)
LUA=${LUAJIT:-luajit}
command -v "$LUA" >/dev/null 2>&1 || { echo "lua_syntax: $LUA not installed"; exit 1; }
fails=0; count=0
for f in $(find "$ROOT/mine" -name '*.lua' | sort); do
    count=$((count + 1))
    if ! err=$("$LUA" -b "$f" /dev/null 2>&1); then
        echo "FAIL $f"; echo "  $err"; fails=$((fails + 1))
    fi
done
echo "lua_syntax: $count file(s), $fails failure(s)"
[ $fails -eq 0 ]
