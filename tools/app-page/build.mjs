// Builds the page that goes inside the Android app from the web page (index.html), into android/app/src/main/assets/.
// Differences from the web page:
//   - only the rhymes that may be published everywhere (see KEEP and hq/HQ.md)
//   - the code is compiled here, and React and the font are included, so the app needs no internet
//   - no service worker
// Run: npm ci --prefix tools/app-page && node tools/app-page/build.mjs
import fs from 'node:fs';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';
import babel from '@babel/core';

const here = path.dirname(fileURLToPath(import.meta.url));
const root = path.join(here, '../..');
const out = path.join(root, 'android/app/src/main/assets');
const require = createRequire(import.meta.url);
const fail = (m) => { console.error('build.mjs: ' + m); process.exit(1); };
const one = (s, from, to, what) => { if (s.split(from).length !== 2) fail(what + ' not found exactly once'); return s.split(from).join(to); };

// 100 to 105: traditional, or by Maria Konopnicka (died 1910). The rest: written with AI for this app, compared with known
// poems on 29 Dec 2026 (hq/HQ.md). A new rhyme goes into the app only when it is added here.
const KEEP = [100, 101, 102, 103, 104, 105, 3, 5, 7, 8, 9, 10, 13, 15];

let html = fs.readFileSync(path.join(root, 'index.html'), 'utf8');
const m = html.match(/<script type="text\/babel">([\s\S]*?)<\/script>/);
if (!m) fail('the page code was not found');

const kept = [];
const keepRhymes = ({ types: t }) => ({ visitor: { VariableDeclarator(p) {
  if (!t.isIdentifier(p.node.id, { name: 'rhymes' }) || !p.parentPath.parentPath.isProgram()) return;
  p.node.init.elements = p.node.init.elements.filter((e) => {
    const id = e.properties.find((x) => x.key.name === 'id').value.value;
    if (KEEP.includes(id)) kept.push(id);
    return KEEP.includes(id);
  });
} } });
const code = babel.transformSync(m[1], {
  babelrc: false, configFile: false, comments: false, compact: false,
  plugins: [keepRhymes],
  presets: [[require.resolve('@babel/preset-env'), { targets: { chrome: '74' }, modules: false }], [require.resolve('@babel/preset-react'), { runtime: 'classic' }]],
}).code;
if (kept.join() !== KEEP.join()) fail(`expected rhymes ${KEEP}, found ${kept}`);
if (/Tuwim|Szelburg/i.test(code)) fail('a protected author is still in the page');

const gradle = fs.readFileSync(path.join(root, 'android/app/build.gradle.kts'), 'utf8').match(/versionName = "(.*)"/)[1];
if (!m[1].includes(`const APP_VERSION = "${gradle}";`)) fail(`APP_VERSION in index.html must be ${gradle}, as in build.gradle.kts`);

fs.rmSync(out, { recursive: true, force: true });
fs.mkdirSync(path.join(out, 'fonts'), { recursive: true });
const nm = (p) => path.join(here, 'node_modules', p);
fs.copyFileSync(nm('react/umd/react.production.min.js'), path.join(out, 'react.js'));
fs.copyFileSync(nm('react-dom/umd/react-dom.production.min.js'), path.join(out, 'react-dom.js'));
fs.copyFileSync(path.join(here, 'bridge.js'), path.join(out, 'bridge.js'));
fs.writeFileSync(path.join(out, 'app.js'), code);
execFileSync(process.execPath, [path.join(root, 'tools/languages.mjs'), 'check'], { stdio: 'inherit' }); // every language complete
fs.copyFileSync(path.join(root, 'languages.js'), path.join(out, 'languages.js'));
const font = '@fontsource-variable/playfair-display/';
fs.copyFileSync(nm(font + 'LICENSE'), path.join(out, 'fonts/OFL.txt'));
const range = { latin: 'U+0000-00FF,U+0131,U+0152-0153,U+02BB-02BC,U+02C6,U+02DA,U+02DC,U+2000-206F,U+20AC,U+2122,U+2191,U+2193,U+2212,U+2215,U+FEFF,U+FFFD', 'latin-ext': 'U+0100-0130,U+0132-0151,U+0154-02BA,U+02BD-02C5,U+02C7-02CC,U+02CE-02D7,U+02DD-02FF,U+1E00-1E9F,U+1EF2-1EFF,U+2020,U+20A0-20AB,U+20AD-20C0,U+2113',
  cyrillic: 'U+0301,U+0400-045F,U+0490-0491,U+04B0-04B1,U+2116',
  vietnamese: 'U+0102-0103,U+0110-0111,U+0128-0129,U+0168-0169,U+01A0-01A1,U+01AF-01B0,U+0300-0301,U+0303-0304,U+0308-0309,U+0323,U+0329,U+1EA0-1EF9,U+20AB' };
let faces = '';
for (const set of Object.keys(range)) for (const style of ['normal', 'italic']) {
  const f = `playfair-display-${set}-wght-${style}.woff2`;
  fs.copyFileSync(nm(font + 'files/' + f), path.join(out, 'fonts', f));
  faces += `@font-face{font-family:'Playfair Display';font-style:${style};font-weight:400 900;src:url(fonts/${f}) format('woff2');unicode-range:${range[set]}}\n`;
}

html = one(html, m[0], '<script src="app.js"></script>', 'the page code');
html = html.replace(/\s*<!-- Register service worker[\s\S]*?<\/script>/, '');
html = html.replace(/\s*<script src="https:[^>]*><\/script>/g, '');
html = html.replace(/\s*<link [^>]*>/g, '').replace(/\s*<meta name="(apple|msapplication|theme|description)[^>]*>/g, '');
html = one(html, '<style>', `<script src="bridge.js"></script>\n  <script src="react.js"></script>\n  <script src="react-dom.js"></script>\n  <style>\n${faces}`, 'the style block');
if (/https?:/.test(html)) fail('the page still loads something from the internet');
fs.writeFileSync(path.join(out, 'app.html'), html);
console.log(`Wierszyki ${gradle}: ${kept.length} rhymes, ${Math.round(code.length / 1024)} KB of code, into ${path.relative(root, out)}`);
