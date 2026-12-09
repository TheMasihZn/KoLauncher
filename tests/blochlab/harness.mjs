// Loads the <script> of docs/blochLab.html in Node with a tiny fake DOM,
// so tests can call load(), qasm() and rond() exactly as the page does.
import fs from 'node:fs';
import vm from 'node:vm';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const html = fs.readFileSync(path.join(here, '../../docs/blochLab.html'), 'utf8');
const js = html.match(/<script>([\s\S]*)<\/script>/)[1];

export function makeLab() {
  const els = {};
  const ctx = new Proxy({}, { get: () => () => {}, set: () => true });
  const el = id => (els[id] ??= { id, value: '', checked: true, max: 0, innerHTML: '', textContent: '',
    width: 700, height: 460, getContext: () => ctx, addEventListener() {}, onpointerdown: null });
  const sandbox = {
    document: { getElementById: el, createElement: () => ({ click() {} }), addEventListener() {} },
    requestAnimationFrame: () => {}, URL: { createObjectURL: () => '' }, Blob: class {},
    Math, JSON, Number, Array, isNaN, console, window: {},
  };
  vm.createContext(sandbox);
  vm.runInContext(js + '\n;globalThis.__lab={load,qasm,rond,getF:()=>F,sel:()=>sel};', sandbox);
  return { lab: sandbox.__lab, el };
}
