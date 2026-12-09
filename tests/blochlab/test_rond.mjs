// Test (b) from ORCHESTRATION.record.md: C + Σ ronds reproduces every frame.
// Also writes frame0.H.qasm / frame0.noH.qasm into tests/blochlab/out/ for test_qasm.py.
// Run: node tests/blochlab/test_rond.mjs
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { makeLab } from './harness.mjs';

const { lab, el } = makeLab();
let s = 12345; const rnd = () => ((s = (s * 1103515245 + 12345) % 2147483648) / 2147483648) * 2 - 1;
const frames = Array.from({ length: 40 }, () => Array.from({ length: 8 }, () => rnd().toFixed(4)).join(','));
el('src').value = frames.join('\n');
lab.load();

const F = lab.getF();
const R = JSON.parse(lab.rond());
let fail = 0, worst = 0;
let state = R.C.slice();
for (let n = 0; n < F.length; n++) {
  if (n > 0) state = state.map((x, i) => x + R.ronds[n - 1][i]);
  F[n].forEach((x, i) => { worst = Math.max(worst, Math.abs(x - state[i])); });
}
if (R.ronds.length !== F.length - 1) { console.log('FAIL - ronds count', R.ronds.length); fail = 1; }
if (worst > 1e-12) { console.log('FAIL - C + Σ ronds drifts by', worst); fail = 1; }
else console.log(`ok   - C + Σ ronds reproduces all ${F.length} frames (max error ${worst.toExponential(1)})`);

const out = path.join(path.dirname(fileURLToPath(import.meta.url)), 'out');
fs.mkdirSync(out, { recursive: true });
el('fr').value = '0';
el('useH').checked = true;  fs.writeFileSync(path.join(out, 'frame0.H.qasm'), lab.qasm());
el('useH').checked = false; fs.writeFileSync(path.join(out, 'frame0.noH.qasm'), lab.qasm());
console.log('ok   - wrote', out + '/frame0.{H,noH}.qasm');
process.exit(fail);
