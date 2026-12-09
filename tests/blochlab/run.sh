#!/bin/sh
# blochLab export tests. Needs node, python3 with qiskit, qiskit-aer and pytest.
cd "$(dirname "$0")" || exit 1
exec python3 -m pytest -q .
