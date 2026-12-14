// Exports SevnQuest's question data into the mod's compact question bank.
//
//   node scripts/export-bank.mjs [path-to-sevnquest]     (default: C:/project/sevnquest)
//
// Writes src/main/resources/sevnquestcraft/bank.json:
//   kotoba:    { N5: [[word, reading, meaningId], ...], ... }   questions are generated from these in Java
//   questions: { N5: [{k, p, r, o, a, e}, ...], ... }             ready-made multiple choice (bunpou, kanji)
// SevnQuest stays the single source of truth: rerun this whenever its data changes.
import { readFileSync, writeFileSync, mkdirSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const ROOT = join(dirname(fileURLToPath(import.meta.url)), '..');
const SQ = process.argv[2] ?? 'C:/project/sevnquest';
const DB = join(SQ, 'src/data/db');
const LEVELS = ['N5', 'N4', 'N3', 'N2'];
const EXPLAIN_MAX = 240;

const load = (f) => JSON.parse(readFileSync(join(DB, f), 'utf8'));
const values = (x) => (Array.isArray(x) ? x : Object.values(x));
const clip = (s) => (s && s.length > EXPLAIN_MAX ? s.slice(0, EXPLAIN_MAX - 1) + '…' : s ?? '');
const byLevel = () => Object.fromEntries(LEVELS.map((l) => [l, []]));

// --- kotoba -----------------------------------------------------------------------------
const kotoba = byLevel();
const seen = new Set();
for (const k of values(load('kotoba.json'))) {
  if (!LEVELS.includes(k.jlpt) || !k.word || !k.reading || !k.meaningId) continue;
  if (seen.has(k.word)) continue;
  seen.add(k.word);
  kotoba[k.jlpt].push([k.word, k.reading, k.meaningId.trim()]);
}

// --- ready-made multiple choice ---------------------------------------------------------
const questions = byLevel();
const valid = (o, a) => Array.isArray(o) && o.length >= 2 && o.length <= 4 && Number.isInteger(a) && a >= 0 && a < o.length;

// Bunpou: level comes from the grammar material. The weekly (w1d1g1...) materials carry no
// level; they are SevnQuest's N3 course, so they count as N3.
// A few questions have no material_id; their id still starts with it ("w2d3g2_q1").
const materialLevel = new Map(values(load('bunpou.json')).map((m) => [m.id, m.level ?? 'N3']));
for (const q of load('bunpou_questions.json')) {
  const material = q.material_id ?? q.id.replace(/_q\d+$/, '');
  const level = materialLevel.get(material) ?? 'N3';
  if (!LEVELS.includes(level) || !valid(q.options, q.correct_answer)) continue;
  questions[level].push({ k: 'bunpou', p: q.prompt, r: q.ruby ?? null, o: q.options, a: q.correct_answer, e: clip(q.explanation) });
}

// Kanji: level comes from the first kanji the question is about. The correct option often
// carries its romaji ("かんけい (kankei)") while the wrong ones do not, which gives the answer
// away, so romaji in brackets is stripped from every option.
const kanjiLevel = new Map(values(load('kanji.json')).map((k) => [k.id, k.jlpt]));
const stripRomaji = (s) => s.replace(/\s*[(（][a-zA-Zāīūēō\s'-]+[)）]\s*$/, '').trim();
for (const q of values(load('kanji_questions.json'))) {
  if (q.status && q.status !== 'published') continue;
  const level = kanjiLevel.get(q.kanji_refs?.[0]);
  if (!LEVELS.includes(level) || !valid(q.options, q.correct_index)) continue;
  const o = q.options.map(stripRomaji);
  if (new Set(o).size !== o.length) continue;
  questions[level].push({ k: 'kanji', p: q.prompt, r: null, o, a: q.correct_index, e: clip(q.explanation) });
}

const out = join(ROOT, 'src/main/resources/sevnquestcraft/bank.json');
mkdirSync(dirname(out), { recursive: true });
writeFileSync(out, JSON.stringify({ source: 'sevnquest', kotoba, questions }));
for (const l of LEVELS) console.log(l, 'kotoba', kotoba[l].length, 'questions', questions[l].length,
  '(bunpou', questions[l].filter((q) => q.k === 'bunpou').length + ', kanji', questions[l].filter((q) => q.k === 'kanji').length + ')');
console.log('wrote', out);
