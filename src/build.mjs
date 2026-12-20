// Baut die App aus src/ nach docs/ (GitHub Pages) und eine Fassung für Claude.
// Aufruf: node src/build.mjs [ordner-für-die-claude-fassung]
// Braucht: npm i html-minifier-terser (siehe src/package.json)
import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';
import { createRequire } from 'node:module';

const SRC = path.dirname(new URL(import.meta.url).pathname);
const ROOT = path.resolve(SRC, '..');
const OUT = path.join(ROOT, 'docs');
const CLAUDE_OUT = process.argv[2] ? path.resolve(process.argv[2]) : null;
const require = createRequire(path.join(SRC, 'package.json'));
let minify;
try { ({ minify } = require('html-minifier-terser')); } catch (e) {
  ({ minify } = createRequire('/home/claude/tools/package.json')('html-minifier-terser'));
}

const FONTS = JSON.parse(fs.readFileSync(path.join(SRC, 'fonts.json'), 'utf8'));
const PRELOAD = (process.env.PRELOAD ?? 'barlow-400,barlow-condensed-700').split(',').filter(Boolean)
  .map(f => `<link rel="preload" href="fonts/${f}.woff2" as="font" type="font/woff2" crossorigin>`).join('\n');

// mode: 'pwa' (GitHub Pages), 'native' (Android-App: wie pwa, aber ohne Manifest und Service Worker), sonst Claude
function prepare(mode) {
  const pwa = mode === 'pwa' || mode === 'native' || mode === true;
  let h = fs.readFileSync(path.join(SRC, 'index.html'), 'utf8')
    .replaceAll('%CORE%', FONTS.core).replaceAll('%EXT%', FONTS.ext)
    .replace('<!--preload-->', PRELOAD);
  h = pwa && mode !== 'native' ? h.replace(/<!--\/?pwa-->\n?/g, '') : h.replace(/<!--pwa-->[\s\S]*?<!--\/pwa-->\n?/, '');
  if (pwa) h = h.replace(/<meta name="claude:search"[^>]*>\n?/, '') // nur für die Suche in Claude
    .replace(/\/\*<claude>\*\/[\s\S]*?\/\*<\/claude>\*\//g, '')  // Teile, die nur in Claude laufen
    .replace(/\/\*<pwa>([\s\S]*?)<\/pwa>\*\//g, '$1');
  // Alle Stilblöcke in der Reihenfolge des Dokuments in einen einzigen Block im Kopf ziehen
  const css = [];
  h = h.replace(/<style>([\s\S]*?)<\/style>\n?/g, (m, c) => { css.push(c); return ''; });
  return h.replace('</head>', `<style>${lightDark(css.join('\n'))}</style>\n</head>`);
}

// light-dark() kennen erst Chrome und WebView ab Version 123. Für ältere Fassungen: helle und dunkle Werte
// der Variablen als Rückfall, bei einzelnen Eigenschaften die helle Farbe davor.
function lightDark(css) {
  const HEX = '(#[0-9a-fA-F]{3,8})', L = [], D = [];
  for (const m of css.matchAll(new RegExp(`(--[\\w-]+):light-dark\\(${HEX},${HEX}\\)`, 'g'))) { L.push(`${m[1]}:${m[2]}`); D.push(`${m[1]}:${m[3]}`); }
  css = css.replace(new RegExp(`([{;]\\s*)((?!--)[a-z-]+):light-dark\\(${HEX},${HEX}\\)`, 'g'), '$1$2:$3;$2:light-dark($3,$4)');
  const l = L.join(';'), d = D.join(';');
  return css + `\n@supports not (color:light-dark(#000,#fff)){:root{${l}}@media (prefers-color-scheme:dark){:root{${d}}}:root[data-theme=light]{${l}}:root[data-theme=dark]{${d}}}`;
}

const MIN = {
  collapseWhitespace: true, removeComments: true, minifyCSS: { level: 1 },
  minifyJS: { compress: { passes: 2 }, mangle: true, format: { comments: false } },
};

const write = (f, data) => { fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, data); };
const size = f => fs.statSync(f).size;

// 1. Fassung für GitHub Pages
// Zeilenumbrüche, die nur der Lesbarkeit der HTML-Vorlagen im Quelltext dienen, entfernen
const tidy = h => h.replace(/(>|\})\\n\s*(<|\$\{)/g, '$1$2');
const html = tidy(await minify(prepare('pwa'), MIN));
write(path.join(OUT, 'index.html'), html);
fs.copyFileSync(path.join(SRC, 'manifest.webmanifest'), path.join(OUT, 'manifest.webmanifest'));
write(path.join(OUT, '.nojekyll'), '');

// 2. Service Worker mit allen Dateien, die offline da sein müssen
const core = ['index.html', 'manifest.webmanifest',
  ...fs.readdirSync(path.join(OUT, 'fonts')).filter(f => f.endsWith('.woff2') && !f.includes('-ext')).map(f => 'fonts/' + f),
  ...['icon.svg', 'icon-192.png', 'icon-512.png', 'icon-maskable-512.png', 'shortcut-add-96.png'].map(f => 'icons/' + f)];
const hash = crypto.createHash('sha256');
core.forEach(f => hash.update(f).update(fs.readFileSync(path.join(OUT, f))));
const version = hash.digest('hex').slice(0, 12);
write(path.join(OUT, 'sw.js'), fs.readFileSync(path.join(SRC, 'sw.template.js'), 'utf8')
  .replace('%VERSION%', version).replace('%FILES%', JSON.stringify(['./', ...core])));
console.log('docs/ fertig, Version', version, '| index.html', size(path.join(OUT, 'index.html')), 'Bytes');

// 3. Fassung für die Android-App: Webseite und Schriften als Assets, dazu die Körperfigur fürs Widget
const AND = path.join(ROOT, 'android', 'app', 'src', 'main', 'assets');
if (fs.existsSync(path.dirname(AND))) {
  const www = path.join(AND, 'www');
  fs.rmSync(www, { recursive: true, force: true });
  write(path.join(www, 'index.html'), tidy(await minify(prepare('native'), MIN)));
  fs.mkdirSync(path.join(www, 'fonts'), { recursive: true });
  for (const f of fs.readdirSync(path.join(OUT, 'fonts'))) fs.copyFileSync(path.join(OUT, 'fonts', f), path.join(www, 'fonts', f));
  // Formen der Figur aus derselben Quelle wie in der App (FF vorne, FB hinten; gespiegelte Hälften schon ausgerechnet)
  const src = fs.readFileSync(path.join(SRC, 'index.html'), 'utf8');
  const a = src.indexOf('const mir='), b = src.indexOf('function fig(');
  const fig = new Function(src.slice(a, b) + '; return {front: FF, back: FB};')();
  write(path.join(AND, 'figure.json'), JSON.stringify(fig));
  console.log('Android-Assets fertig | index.html', size(path.join(www, 'index.html')), 'Bytes, Figur', fig.front.length + fig.back.length, 'Formen');
}

// 4. Fassung für Claude (ohne Manifest und Service Worker, Daten im Claude-Konto, nicht verkleinert)
if (CLAUDE_OUT) {
  // lesbar lassen: diese Fassung wird in Claude weiterbearbeitet
  write(path.join(CLAUDE_OUT, 'index.html'), prepare('claude'));
  fs.mkdirSync(path.join(CLAUDE_OUT, 'fonts'), { recursive: true });
  for (const f of fs.readdirSync(path.join(OUT, 'fonts'))) fs.copyFileSync(path.join(OUT, 'fonts', f), path.join(CLAUDE_OUT, 'fonts', f));
  console.log('Claude-Fassung in', CLAUDE_OUT, '| index.html', size(path.join(CLAUDE_OUT, 'index.html')), 'Bytes');
}
