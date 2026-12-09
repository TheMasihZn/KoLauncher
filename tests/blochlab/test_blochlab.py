"""blochLab export tests (ORCHESTRATION.record.md, P2 tests a and b).

(a) The OpenQASM export gives the same statevector with and without the
    Hadamard gate, and that state is the Bloch point the page draws:
    cos(θ/2)|0> + e^{iφ} sin(θ/2)|1>, θ = π(x+1)/2, φ = 2πk/n.
(b) The .rond export rebuilds every frame: State(t_n) = C + Σ_{k=1..n} rond_k.

The exports come from the page's own <script>, run in Node by export.mjs.
Run: pytest tests/blochlab  (needs node, qiskit, qiskit-aer, pytest)
"""
import json
import math
import pathlib
import subprocess

import numpy as np
import pytest
from qiskit import QuantumCircuit, transpile
from qiskit_aer import AerSimulator

HERE = pathlib.Path(__file__).resolve().parent
PAGE = HERE.parents[1] / "docs" / "blochLab.html"
QASM_TOL = 1e-5   # the page prints angles with 6 decimals
ROND_TOL = 1e-12  # float addition only, no rounding allowed


def export(csv, all_dims=True):
    cmd = ["node", str(HERE / "export.mjs"), str(PAGE), str(csv)] + (["--all-dims"] if all_dims else [])
    return json.loads(subprocess.run(cmd, check=True, capture_output=True, text=True).stdout)


@pytest.fixture(scope="module")
def data():
    return export(HERE / "frames.csv")


def statevector(qasm):
    qc = QuantumCircuit.from_qasm_str(qasm)
    qc.save_statevector()
    sim = AerSimulator(method="statevector")
    return np.asarray(sim.run(transpile(qc, sim)).result().get_statevector())


def same_up_to_phase(a, b, tol):
    overlap = abs(np.vdot(a, b))
    return abs(overlap - 1) < tol


def qubit_states(qasm):
    """Each qubit is prepared alone (no entangling gates), so check it alone."""
    lines = qasm.splitlines()
    head, body = lines[:3], lines[4:]
    per_q = {}
    for line in body:
        q = int(line.split("q[")[1].split("]")[0])
        per_q.setdefault(q, []).append(line.replace(f"q[{q}]", "q[0]"))
    return {q: statevector("\n".join(head + ["qreg q[1];"] + gates)) for q, gates in sorted(per_q.items())}


def test_page_exports_every_dim(data):
    assert data["dims"] == list(range(10))
    assert len(data["qasm"]) == len(data["frames"]) == 8


def test_qasm_with_and_without_hadamard_is_the_same_state(data):
    for q in data["qasm"]:
        assert "h q[" in q["H"] and "h q[" not in q["noH"]
        assert same_up_to_phase(statevector(q["H"]), statevector(q["noH"]), QASM_TOL), f"frame {q['frame']}"


def test_qasm_state_is_the_drawn_bloch_point(data):
    frames, n = data["frames"], len(data["frames"][0])
    for q in data["qasm"]:
        f = frames[q["frame"]]
        for j, sv in qubit_states(q["H"]).items():
            d = data["dims"][j]
            th, ph = math.pi * (f[d] + 1) / 2, 2 * math.pi * d / n
            want = np.array([math.cos(th / 2), np.exp(1j * ph) * math.sin(th / 2)])
            assert same_up_to_phase(sv, want, QASM_TOL), f"frame {q['frame']} dim {d}"


def test_rond_rebuilds_every_frame(data):
    r, frames = data["rond"], data["frames"]
    assert r["format"] == "rond/0.1"
    assert len(r["ronds"]) == len(frames) - 1
    state = list(r["C"])
    assert state == frames[0]
    for k, rond in enumerate(r["ronds"], start=1):
        state = [s + d for s, d in zip(state, rond)]
        err = max(abs(s - f) for s, f in zip(state, frames[k]))
        assert err <= ROND_TOL, f"frame {k} off by {err}"


def test_default_selection_is_first_8_dims(tmp_path):
    d = export(HERE / "frames.csv", all_dims=False)
    assert d["dims"] == list(range(8))
    assert "qreg q[8];" in d["qasm"][0]["H"]
