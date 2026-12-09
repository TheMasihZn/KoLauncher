// Runs the real <script> of docs/blochLab.html in Node (no browser) and prints, as JSON:
// the normalized frames F, OpenQASM per frame with and without the Hadamard, and the .rond export.
// Usage: node export.js [frames.txt]   (one frame per line, comma numbers; default = the page's own seed())
const fs = require('fs'), path = require('path'), vm = require('vm');
const html = fs.readFileSync(path.join(__dirname, '../../docs/blochLab.html'), 'utf8');
const code = html.match(/<script>([\s\S]*?)<\/script>/)[1];

const noop = () => {};
const ctx2d = new Proxy({}, { get: () => noop, set: () => true });
const els = {};
const el = id => els[id] ||= { id, value: '', checked: id === 'useH', textContent: '', innerHTML: '', max: 0,
  width: 700, height: 460, getContext: () => ctx2d, click: noop };
const sandbox = {
  document: { getElementById: el, createElement: () => el('_a') },
  requestAnimationFrame: noop, URL: { createObjectURL: () => '' }, Blob: class {},
  Math, JSON, Number, Array, isNaN, console,
};
sandbox.window = sandbox;
vm.createContext(sandbox);
vm.runInContext(code, sandbox);

if (process.argv[2]) { el('src').value = fs.readFileSync(process.argv[2], 'utf8'); vm.runInContext('load()', sandbox); }
vm.runInContext('sel = sel.map(() => true)', sandbox);  // export every dim

const F = vm.runInContext('F', sandbox), out = { frames: F, qasm_h: [], qasm_plain: [] };
F.forEach((_, i) => {
  el('fr').value = String(i);
  el('useH').checked = true;  out.qasm_h.push(vm.runInContext('qasm()', sandbox));
  el('useH').checked = false; out.qasm_plain.push(vm.runInContext('qasm()', sandbox));
});
out.rond = JSON.parse(vm.runInContext('rond()', sandbox));
process.stdout.write(JSON.stringify(out));
