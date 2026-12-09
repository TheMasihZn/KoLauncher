// Runs docs/blochLab.html's own <script> in Node (DOM stubbed) and prints, as JSON,
// what the page's Export buttons would produce for every frame:
//   { frames: F (normalized), dims, qasm: [{frame, H, noH}], rond: <parsed .rond JSON> }
// Usage: node export.mjs <blochLab.html> <frames.csv> [--all-dims]
import fs from 'node:fs';
import vm from 'node:vm';

const [html, csvPath, flag] = process.argv.slice(2);
if (!html || !csvPath) { console.error('usage: node export.mjs <blochLab.html> <frames.csv> [--all-dims]'); process.exit(2); }
const src = fs.readFileSync(html, 'utf8');
const m = src.match(/<script>([\s\S]*?)<\/script>/);
if (!m) { console.error('no <script> in ' + html); process.exit(2); }

const noop = () => {};
const ctx2d = new Proxy({}, { get: () => noop, set: () => true });
const els = {};
const el = id => (els[id] ??= { id, value: '', checked: false, max: 0, textContent: '', innerHTML: '', width: 700, height: 460, getContext: () => ctx2d });
const sandbox = {
  document: { getElementById: el, createElement: () => ({ click: noop }) },
  requestAnimationFrame: noop, URL: { createObjectURL: () => '' }, Blob: class {},
  Math, JSON, Number, Array, isNaN, String, console,
};
vm.createContext(sandbox);
vm.runInContext(m[1], sandbox);               // defines the page's functions, runs seed()

el('src').value = fs.readFileSync(csvPath, 'utf8');
vm.runInContext('load()', sandbox);
if (flag === '--all-dims') vm.runInContext('sel=sel.map(()=>true)', sandbox);

const F = vm.runInContext('F', sandbox);
const dims = vm.runInContext('sel.map((s,i)=>s?i:-1).filter(i=>i>=0)', sandbox);
const qasm = F.map((_, k) => {
  el('fr').value = String(k);
  el('useH').checked = true;  const H = vm.runInContext('qasm()', sandbox);
  el('useH').checked = false; const noH = vm.runInContext('qasm()', sandbox);
  return { frame: k, H, noH };
});
const rond = JSON.parse(vm.runInContext('rond()', sandbox));
process.stdout.write(JSON.stringify({ frames: F, dims, qasm, rond }));
