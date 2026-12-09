# Orchestration for other LLMs (Gemini, another Claude, local Gemma) — execute later
written 2026-12-04 09:10 Rome by Claude (Opus 5.5), last ~4% of its weekly budget. Priority order = execution order.
Rule for every step: log it (import/NNNN.input.csv), write one .rond (delta) to Desktop/archive, never delete; when a step ends, State = C + Σ ronds -> new snapshot.

## P1 KoLauncher APK (android/, see android/PLAN.record.md)
- Check Actions run "Build launcher APK" is green; if red, read the log, fix android/, push to master.
  - 2026-12-09 Claude: green (run 47294744894). Pull requests now build the APK too, without publishing.
- Test: install release `latest` on Fold 5, set as default launcher, open Reader / screenCam / Claude from pins, ☰ menu, send-to-device.

## P2 blochLab (docs/blochLab.html, single file, no deps)
- What it is: one Bloch sphere per selected embedding dimension (checkbox = minimal embedding Masih selects);
  black arrow = state, red arrow at its tip = rond (delta from previous frame); frames animate (seed animation);
  WinDirStat-style treemap of |value| per dim; export OpenQASM 2 (H then RY(θ−π/2) == RY(θ), plus RZ(φ)) and .rond JSON (C + ronds).
- Tests to write: (a) qasm with/without H gives identical statevector in Qiskit/Aer; (b) C + Σ ronds reproduces every frame exactly; (c) real LLM activations: export hidden states of local Gemma (llama.cpp / HF) per token as frames, paste into blochLab.
- Docker to generate: python:3.12-slim + qiskit qiskit-aer + a script tests/test_qasm.py; Masih runs it on the Zorin laptop.
  - 2026-12-09 Claude: done for (a) and (b) in tests/blochlab/ (test_blochlab.py runs the page's own export code via export.mjs in Node).
    Run: docker build -t blochlab-tests tests/blochlab && docker run --rm -v "$PWD:/repo" blochlab-tests  (also runs in GitHub Actions: Checks).
    (b) found a bug: ronds were rounded to 6 decimals, so C + Σ ronds drifted from the frames; ronds are now exact.
    (c) still open: needs the answers to the open questions below.
- Open questions for Masih (do not guess): which layer/dims of the LLM count as "active nodes"; amplitude encoding (log2 qubits) vs one-qubit-per-dim (current).

## P3 Memory sync
- Gemini: answer Desktop/0021.claude.handshake (snapshot 0022 + ACK); then Sullivan + Jarvis one memory architecture.
- Masih decides: rename old .record -> .rond, or only new files.
