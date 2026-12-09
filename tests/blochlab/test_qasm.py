"""Test (a) from ORCHESTRATION.record.md: blochLab's OpenQASM with and without the
Hadamard gives the same statevector in Qiskit/Aer.

Usage: python test_qasm.py [H.qasm noH.qasm]
Without args it reads out/frame0.H.qasm and out/frame0.noH.qasm (made by test_rond.mjs).
"""
import os
import sys

from qiskit import qasm2, transpile
from qiskit.quantum_info import Statevector, state_fidelity
from qiskit_aer import AerSimulator

here = os.path.dirname(os.path.abspath(__file__))
paths = sys.argv[1:3] or [os.path.join(here, "out", "frame0.H.qasm"), os.path.join(here, "out", "frame0.noH.qasm")]
with_h, without_h = (qasm2.load(p) for p in paths)

# blochLab writes angles with 6 decimals, so the two files differ by rounding only
# (about 1e-12 infidelity). Anything above TOL would be a real mismatch.
TOL = 1e-9

sv_h, sv_no = Statevector(with_h), Statevector(without_h)
gap = 1 - state_fidelity(sv_h, sv_no)
assert gap < TOL, f"statevectors differ (quantum_info), 1-fidelity={gap}"
print(f"ok   - quantum_info: same state over {with_h.num_qubits} qubits (1-fidelity {gap:.1e})")

# Same check on the Aer simulator
sim = AerSimulator(method="statevector")
def aer_sv(qc):
    qc = qc.copy()
    qc.save_statevector()
    return Statevector(sim.run(transpile(qc, sim)).result().get_statevector())
gap = 1 - state_fidelity(aer_sv(with_h), aer_sv(without_h))
assert gap < TOL, f"statevectors differ (Aer), 1-fidelity={gap}"
print(f"ok   - Aer: same state (1-fidelity {gap:.1e})")
