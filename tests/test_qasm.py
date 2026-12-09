"""blochLab export tests (ORCHESTRATION P2 a + b).

(a) OpenQASM with and without the Hadamard gives the same statevector (Qiskit + Aer),
    and that state is the intended one: cos(θ/2)|0> + e^{iφ} sin(θ/2)|1> per qubit.
(b) C + Σ ronds reproduces every frame exactly.

Run:  pytest tests      (needs node, qiskit, qiskit-aer)
or:   docker build -t blochlab-tests -f tests/Dockerfile . && docker run --rm blochlab-tests
"""
import json
import math
import subprocess
from pathlib import Path

import numpy as np
import pytest
from qiskit import qasm2, transpile
from qiskit.quantum_info import Statevector, state_fidelity
from qiskit_aer import AerSimulator

HERE = Path(__file__).resolve().parent


@pytest.fixture(scope="module")
def out(tmp_path_factory):
    d = tmp_path_factory.mktemp("blochlab")
    subprocess.run(["node", str(HERE / "blochlab_export.mjs"), str(d)], check=True)
    return d


@pytest.fixture(scope="module")
def frames(out):
    return json.loads((out / "frames.json").read_text())


def aer_state(circ):
    c = circ.copy()
    c.save_statevector()
    sim = AerSimulator(method="statevector")
    return Statevector(sim.run(transpile(c, sim)).result().get_statevector())


def expected_state(frame):
    """Product state blochLab means to draw: θ = π(x+1)/2, φ = 2πd/n (qubit 0 = d0, little endian)."""
    n = len(frame)
    psi = np.array([1.0 + 0j])
    for d, x in enumerate(frame):
        th, ph = math.pi * (x + 1) / 2, 2 * math.pi * d / n
        q = np.array([math.cos(th / 2), np.exp(1j * ph) * math.sin(th / 2)])
        psi = np.kron(q, psi)
    return Statevector(psi)


def test_qasm_h_and_no_h_same_state(out, frames):
    for i, frame in enumerate(frames):
        with_h = qasm2.loads((out / f"h.{i}.qasm").read_text())
        no_h = qasm2.loads((out / f"noh.{i}.qasm").read_text())
        assert any(op.operation.name == "h" for op in with_h.data)
        assert not any(op.operation.name == "h" for op in no_h.data)
        a, b = Statevector(with_h), Statevector(no_h)
        # Same vector, global phase included (angles are written with 6 decimals).
        assert np.allclose(a.data, b.data, atol=1e-5), f"frame {i}"
        assert np.allclose(aer_state(with_h).data, aer_state(no_h).data, atol=1e-5), f"frame {i} (Aer)"
        assert state_fidelity(a, expected_state(frame)) > 1 - 1e-9, f"frame {i} intended state"


def test_rond_rebuilds_every_frame_exactly(out, frames):
    r = json.loads((out / "state.rond.json").read_text())
    assert r["format"] == "rond/0.2"
    scale = r["scale"]
    state = list(r["C"])
    assert all(isinstance(v, int) for v in state)
    rebuilt = [list(state)]
    for rond in r["ronds"]:
        assert all(isinstance(v, int) for v in rond)
        state = [s + d for s, d in zip(state, rond)]
        rebuilt.append(list(state))
    assert len(rebuilt) == len(frames)
    for i, (got, frame) in enumerate(zip(rebuilt, frames)):
        # Exact: integer sums equal the quantised frame, bit for bit.
        assert got == [math.floor(x / scale + 0.5) for x in frame], f"frame {i}"  # JS Math.round
        # And the decoded floats stay within the quantisation step of the real frame.
        assert max(abs(g * scale - x) for g, x in zip(got, frame)) <= scale / 2 + 1e-12
