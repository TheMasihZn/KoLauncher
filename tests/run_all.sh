#!/bin/sh
# Run every check this machine has the tools for. Exit code = number of failed checks.
cd "$(dirname "$0")/.." || exit 1
failed=0
step() { echo "== $1"; shift; "$@" || failed=$((failed + 1)); }

step "rand.sh tests" tests/rand_test.sh
if command -v luajit >/dev/null 2>&1; then step "Lua syntax" tests/lua_syntax.sh; else echo "== Lua syntax: skipped (no luajit)"; fi
if command -v shellcheck >/dev/null 2>&1; then
    step "shellcheck" shellcheck mine/koreader/plugins/estekhareh.koplugin/rand.sh tests/*.sh
else echo "== shellcheck: skipped (not installed)"; fi
if command -v node >/dev/null 2>&1 && python3 -c "import qiskit, qiskit_aer" 2>/dev/null; then
    step "blochLab" tests/blochlab/run.sh
else echo "== blochLab: skipped (needs node + qiskit; use the Docker image in tests/blochlab)"; fi

echo "run_all: $failed failed check(s)"
exit $failed
