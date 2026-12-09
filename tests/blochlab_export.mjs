// Runs the real <script> of docs/blochLab.html in Node (no browser) and writes its exports.
// Usage: node tests/blochlab_export.mjs OUT_DIR
// Writes: frames.json (normalised frames), h.qasm / noh.qasm per frame, state.rond.json
import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const html = fs.readFileSync(path.join(here, '..', 'docs', 'blochLab.html'), 'utf8');
const code = html.match(/<script>([\s\S]*?)<\/script>/)[1];
const out = process.argv[2] || path.join(here, 'out');
fs.mkdirSync(out, { recursive: true });

// Minimal DOM: every element is a plain object; 2D context calls do nothing.
const noop = () => {};
const ctx2d = new Proxy({}, { get: () => noop, set: () => true });
const els = {};
const el = id => (els[id] ??= { id, value: '', checked: true, max: 0, width: 700, height: 460,
  textContent: '', innerHTML: '', getContext: () => ctx2d });
const sandbox = {
  document: { getElementById: el, createElement: () => ({ click: noop }) },
  requestAnimationFrame: noop, URL: { createObjectURL: () => '' }, Blob: class {},
  Math, JSON, Number, Array, isNaN, console,
};
const context = vm.createContext(sandbox);
vm.runInContext(code, context);

// Deterministic frames (12 frames x 6 dims), including the edges x = -1 and x = 1.
const frames = [];
for (let f = 0; f < 12; f++) {
  const row = [];
  for (let d = 0; d < 6; d++) row.push(Math.sin(0.7 * f + 1.3 * d) * (d === 0 ? 1 : 0.37 + 0.1 * d));
  frames.push(row);
}
frames[0][0] = -1; frames[1][0] = 1;
el('src').value = frames.map(r => r.map(x => x.toPrecision(12)).join(',')).join('\n');
vm.runInContext('load(); sel = sel.map(() => true);', context);

const F = vm.runInContext('F', context);
fs.writeFileSync(path.join(out, 'frames.json'), JSON.stringify(F));
for (let i = 0; i < F.length; i++) {
  el('fr').value = String(i);
  el('useH').checked = true;
  fs.writeFileSync(path.join(out, `h.${i}.qasm`), vm.runInContext('qasm()', context));
  el('useH').checked = false;
  fs.writeFileSync(path.join(out, `noh.${i}.qasm`), vm.runInContext('qasm()', context));
}
fs.writeFileSync(path.join(out, 'state.rond.json'), vm.runInContext('rond()', context));
console.log(`wrote ${F.length} frames to ${out}`);
