"""blochLab tests (ORCHESTRATION P2):
(a) OpenQASM with and without the Hadamard gives the same statevector (Qiskit Aer),
(b) C + sum of ronds reproduces every frame.
Run: python -m pytest tests/blochlab  (needs node on PATH, plus qiskit qiskit-aer pytest)
"""
import json, pathlib, subprocess, tempfile, random
import numpy as np
import pytest

HERE = pathlib.Path(__file__).parent


def export(frames_text=None):
    args = ["node", str(HERE / "export.js")]
    if frames_text is not None:
        f = tempfile.NamedTemporaryFile("w", suffix=".txt", delete=False)
        f.write(frames_text); f.close()
        args.append(f.name)
    return json.loads(subprocess.run(args, check=True, capture_output=True, text=True).stdout)


def long_walk(n_frames=2000, dims=12, seed=7):
    rnd = random.Random(seed)
    v = [rnd.uniform(-1, 1) for _ in range(dims)]
    lines = []
    for _ in range(n_frames):
        lines.append(",".join(f"{x:.9f}" for x in v))
        v = [max(-1, min(1, x + rnd.uniform(-0.15, 0.15))) for x in v]
    return "\n".join(lines)


@pytest.fixture(scope="module")
def seeded():
    return export()


def statevector(qasm):
    from qiskit import qasm2
    from qiskit_aer import AerSimulator
    qc = qasm2.loads(qasm)
    qc.save_statevector()
    return np.asarray(AerSimulator(method="statevector").run(qc).result().get_statevector())


def test_qasm_with_and_without_hadamard_match(seeded):
    for a, b in zip(seeded["qasm_h"], seeded["qasm_plain"]):
        assert "h q[" in a and "h q[" not in b
        np.testing.assert_allclose(statevector(a), statevector(b), atol=1e-5)


def test_ronds_rebuild_every_frame_seeded(seeded):
    check_ronds(seeded)


def test_ronds_rebuild_every_frame_long_walk():
    # 2000 frames, 9 decimals: the old export (delta from the raw previous frame, rounded) drifted here.
    check_ronds(export(long_walk()))


def check_ronds(out):
    F, r = np.array(out["frames"]), out["rond"]
    state = np.array(r["C"], dtype=float)
    np.testing.assert_allclose(state, F[0], atol=1e-6)
    assert len(r["ronds"]) == len(F) - 1
    for k, d in enumerate(r["ronds"], start=1):
        state = state + np.array(d)
        np.testing.assert_allclose(state, F[k], atol=1e-6, err_msg=f"frame {k}")
