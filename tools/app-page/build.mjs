// Takes the texts for the Android app out of the web page (index.html, languages/*.json), adds the app's own
// (android/texts/) and writes them to android/app/src/main/assets/, one file for the content and one per language.
// Run: node tools/app-page/build.mjs          needs no packages
//      node tools/app-page/build.mjs master   prints the English explanations that android/texts/content-<language>.json translate
import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';
import { fileURLToPath } from 'node:url';

const root = path.join(path.dirname(fileURLToPath(import.meta.url)), '../..');
const out = path.join(root, 'android/app/src/main/assets');
const read = (p) => fs.readFileSync(path.join(root, p), 'utf8');
const json = (p) => JSON.parse(read(p));
const fail = (why) => { console.error(why); process.exit(1); };

// 100 to 105: traditional, or by Maria Konopnicka (died 1910). The rest: written with AI for this app, compared with known
// poems on 29 Dec 2026 (hq/HQ.md). A new rhyme goes into the app only when it is added here.
const KEEP = [100, 101, 102, 103, 104, 105, 3, 5, 7, 8, 9, 10, 13, 15];
const LANGS = ['en', 'pl', 'bg', 'cy', 'de', 'es', 'fr', 'it', 'ja', 'nb', 'nn', 'pt-BR', 'vi', 'zh-Hans'];

const html = read('index.html');
const take = (name, open, close) => {
  const i = html.indexOf(`const ${name} = ${open}`), j = html.indexOf(`\n${close};`, i) + 3;
  if (i < 0 || j < 3) fail(`${name} was not found in index.html`);
  return vm.runInNewContext(`${html.slice(i, j)};${name}`);
};
const content = {
  rhymes: KEEP.map((id) => take('rhymes', '[', ']').find((r) => r.id === id) || fail(`rhyme ${id} is missing`)),
  sayings: take('sayings', '[', ']'), idioms: take('idioms', '[', ']'), jokes: take('jokes', '[', ']'),
  jokeKinds: take('JOKE_CAT_LABELS', '{', '}'), idiomThemes: take('IDIOM_THEMES', '[', ']'), dictionary: take('MINI_DICT', '{', '}'),
};
// Slips on the web page that the app does not repeat. Put them right there too when the page next changes.
const once = (o, k, a, b) => { if (!o[k].includes(a)) fail(`already put right on the web page, take it out here: ${a}`); o[k] = o[k].replace(a, b); };
once(content.rhymes.find((r) => r.id === 104).grammar[2], 'note', 'as with the bear in Batch 1', 'as in the song about the old bear');
once(content.jokes.find((j) => j.id === 110), 'literal_setup', 'raw egg', 'egg');
content.dictionary = Object.fromEntries(Object.entries(content.dictionary).map(([w, m]) => [w === 'mogł' ? 'mógł' : w, m]));

if (/Tuwim|Szelburg/i.test(JSON.stringify(content))) fail('a protected author is still in the app');
for (const r of content.rhymes) for (const q of r.questions) {
  if (!q.choices.includes(q.answer) || !q.hint.includes('_____')) fail(`rhyme ${r.id}: a question without its answer or gap`);
}

// Every English explanation by a short key, for the other languages
const master = {};
const put = (k, v) => { if (v) master[k] = v; };
for (const r of content.rhymes) {
  put(`r${r.id}.t`, r.english_title); put(`r${r.id}.a`, r.author); put(`r${r.id}.e`, r.era); put(`r${r.id}.n`, r.cultural_note);
  r.lines.forEach((l, i) => put(`r${r.id}.l${i}`, l.en));
  r.vocab.forEach((v, i) => put(`r${r.id}.v${i}`, v.meaning));
  r.grammar.forEach((g, i) => { put(`r${r.id}.g${i}p`, g.point); put(`r${r.id}.g${i}n`, g.note); });
}
for (const s of content.sayings) { put(`s${s.id}.e`, s.en); put(`s${s.id}.m`, s.meaning); put(`s${s.id}.x`, s.explanation); }
for (const s of content.idioms) { put(`${s.id}.e`, s.en); put(`${s.id}.m`, s.meaning); put(`${s.id}.x`, s.explanation); }
for (const j of content.jokes) {
  put(`j${j.id}.s`, j.literal_setup); put(`j${j.id}.p`, j.literal_punchline); put(`j${j.id}.x`, j.explanation);
  j.vocab.forEach((v, i) => put(`j${j.id}.v${i}`, v.meaning));
}
for (const w in content.dictionary) put(`d.${w}`, content.dictionary[w]);
if (process.argv[2] === 'master') { console.log(JSON.stringify(master, null, 1)); process.exit(0); }

const from = html.indexOf('const STRINGS = {'), to = html.indexOf('\n};\n', from) + 4;
const IN = html.indexOf('if (IN_APP) {', to), OUT = html.indexOf('\n}\n', IN) + 3;
const STRINGS = vm.runInNewContext(`const IN_APP=true;${html.slice(from, to)}${html.slice(IN, OUT)};STRINGS`);
const own = json('android/texts/app.json');
for (const k in own) for (const l of LANGS) if (!own[k][l]) fail(`android/texts/app.json: ${k} has no ${l}`);

fs.rmSync(out, { recursive: true, force: true });
fs.mkdirSync(out, { recursive: true });
fs.writeFileSync(path.join(out, 'content.json'), JSON.stringify(content));
let translated = 0;
for (const l of LANGS) {
  const web = l === 'en' ? {} : json(`languages/${l}.json`), ui = { ...(STRINGS[l] || {}) };
  for (const k in web) if (!k.startsWith('app:')) ui[k] = web[k];
  for (const k in web) if (k.startsWith('app:')) ui[k.slice(4)] = web[k];
  for (const k in own) ui[k] = own[k][l];
  const NAMES = { home: 'menu.home', cards: 'menu.flashcards', quiz: 'sec.quiz', mine: 'menu.mystuff', progress: 'menu.progress', settings: 'menu.settings' };
  ui['help.nav'] = ui['help.nav'].replace(/\{(\w+)\}/g, (_, n) => ui[NAMES[n]] || STRINGS.en[NAMES[n]] || fail(`help.nav names ${n}`));
  for (const k in STRINGS.en) if (!ui[k]) ui[k] = STRINGS.en[k]; // only what the web page alone shows
  const file = path.join(root, `android/texts/content-${l}.json`);
  const c = fs.existsSync(file) ? JSON.parse(fs.readFileSync(file, 'utf8')) : {};
  if (fs.existsSync(file)) {
    const missing = Object.keys(master).filter((k) => typeof c[k] !== 'string' || !c[k].trim()), extra = Object.keys(c).filter((k) => !(k in master));
    if (missing.length || extra.length) fail(`content-${l}.json: missing ${missing.slice(0, 8)} (${missing.length}), not in the English ${extra.slice(0, 8)} (${extra.length})`);
    translated++;
  }
  fs.writeFileSync(path.join(out, `${l}.json`), JSON.stringify({ ui, content: c }));
}
console.log(`${KEEP.length} rhymes, ${content.sayings.length} sayings, ${content.idioms.length} idioms, ${content.jokes.length} jokes; ${Object.keys(master).length} explanations, translated into ${translated} languages`);
