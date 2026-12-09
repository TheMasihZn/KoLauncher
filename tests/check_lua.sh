#!/usr/bin/env bash
# Compile every tracked .lua file with LuaJIT (KOReader's runtime) to catch syntax errors.
# Run: bash tests/check_lua.sh   (needs luajit)
set -u
cd "$(dirname "$0")/.."
fail=0; n=0
while IFS= read -r f; do
  n=$((n + 1))
  if ! err="$(luajit -bl "$f" 2>&1 >/dev/null)"; then echo "FAIL $f: $err"; fail=1; fi
done < <(git ls-files '*.lua')
echo "# $n Lua files checked"
exit $fail
