// Lists the interface texts that need translating (English is the master), and checks languages/*.json against them.
//   node tools/languages.mjs master   prints the English texts as JSON
//   node tools/languages.mjs          checks every language and writes languages.js for the page
// Keys: a key of STRINGS; "app:" + key where the Android app's wording differs; "x:" + the English text for tx() texts.
// Not listed: what only the web page shows about OpenAI and other browsers. That stays English in the other languages.
import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';
import { fileURLToPath } from 'node:url';
const root = path.join(path.dirname(fileURLToPath(import.meta.url)), '..');
const html = fs.readFileSync(path.join(root, 'index.html'), 'utf8');
const from = html.indexOf('const STRINGS = {'), to = html.indexOf('\n};\n', from) + 4;
const S = vm.runInNewContext(html.slice(from, to) + ';STRINGS');
const IN = html.indexOf('if (IN_APP) {', to), OUT = html.indexOf('\n}\n', IN) + 3;
const app = vm.runInNewContext('const IN_APP=true;const STRINGS={en:{},pl:{}};' + html.slice(IN, OUT) + ';STRINGS');
const WEB_ONLY = /^(set\.(ai|aiBlurb|key|keyPh|prefer|warn|testKey|testing|keyOk|keyBad|keyErr)|speak\.(none|keyset|optional)|add\.(generate|generating|needKey)|help\.b3|welcome\.speechB|voice\.sample|support\.thanks)$/;
const master = {};
for (const k in S.en) if (!WEB_ONLY.test(k) && !(k in app.en)) master[k] = S.en[k];
for (const k in app.en) master['app:' + k] = app.en[k];
for (const m of html.matchAll(/\btx\(("(?:[^"\\]|\\.)*")/g)) { const t = JSON.parse(m[1]); master['x:' + t] = t; }
for (const t of ['All', 'Puns', 'Stories', 'Easy', 'Medium', 'Hard', 'Rhyme', 'Vocab', 'Grammar', 'Practice', 'Quiz']) master['x:' + t] = t;
for (const m of html.slice(html.indexOf('const IDIOM_THEMES')).slice(0, 700).matchAll(/en:"([^"]+)"/g)) master['x:' + m[1]] = m[1];
const SAY = html.indexOf('const sayings = [');
for (const m of html.slice(SAY, html.indexOf('\n];', SAY)).matchAll(/\btheme:"([^"]+)"/g)) master['x:' + m[1]] = m[1];
if (process.argv[2] === 'master') { console.log(JSON.stringify(master, null, 1)); process.exit(0); }

const LANGS = ['bg', 'cy', 'de', 'es', 'fr', 'it', 'ja', 'nb', 'nn', 'pt-BR', 'vi', 'zh-Hans'];
const holes = (t) => (t.match(/\{\w+\}|☰|☆|🎤|🔊|‹|→/gu) || []).sort().join();
const bad = [], out = {};
const check = (lang, keys) => {
  const d = JSON.parse(fs.readFileSync(path.join(root, 'languages', lang + '.json'), 'utf8'));
  for (const k of keys) {
    if (typeof d[k] !== 'string' || !d[k].trim()) bad.push(`${lang}: missing ${k}`);
    else if (holes(d[k]) !== holes(master[k])) bad.push(`${lang}: placeholders or symbols differ in ${k}`);
  }
  for (const k in d) if (!keys.includes(k)) bad.push(`${lang}: not in the English texts: ${k}`);
  out[lang] = d;
};
check('pl', Object.keys(master).filter((k) => k.startsWith('x:'))); // the rest of the Polish is in index.html
for (const k in master) if (!k.startsWith('x:') && !(k.startsWith('app:') ? app.pl[k.slice(4)] : S.pl[k])) bad.push('pl: missing ' + k);
for (const l of LANGS) check(l, Object.keys(master));
if (bad.length) { console.error(bad.join('\n')); process.exit(1); }
const js = '// Made by tools/languages.mjs from languages/*.json. Do not edit.\nwindow.WZ_LANGS = ' + JSON.stringify(out, null, 0) + ';\n';
const file = path.join(root, 'languages.js');
if (process.argv[2] === 'check') { if (fs.readFileSync(file, 'utf8') !== js) { console.error('languages.js is out of date: run node tools/languages.mjs'); process.exit(1); } }
else fs.writeFileSync(file, js);
console.log(`${LANGS.length + 2} languages, ${Object.keys(master).length} texts each`);
