#!/usr/bin/env bash
# Checks every KOReader plugin and shell script in mine/ without a device:
# - Lua: compiled with LuaJIT (what KOReader runs), so syntax errors fail here.
# - Shell: bash -n (syntax) + shellcheck at error level.
# Usage: tests/check_scripts.sh   (needs luajit and shellcheck)
set -u
cd "$(dirname "$0")/.."
fail=0
while IFS= read -r -d '' f; do
  luajit -bl "$f" >/dev/null 2>/tmp/luaerr || { echo "LUA  $f"; cat /tmp/luaerr; fail=1; }
done < <(find mine -name '*.lua' -print0)
while IFS= read -r -d '' f; do
  bash -n "$f" || { echo "SH   $f"; fail=1; }
  shellcheck -S error "$f" || fail=1
done < <(find mine -name '*.sh' -print0)
[ "$fail" -eq 0 ] && echo "all Lua and shell scripts OK"
exit "$fail"
