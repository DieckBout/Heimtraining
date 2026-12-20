"""Erzeugt die Schriftdateien der App aus den Barlow-Paketen von Fontsource (SIL Open Font License).

Je Schnitt zwei Dateien: einen kleinen Kern (Deutsch und gängige Satzzeichen), der immer geladen wird,
und eine Ergänzung (restliches Latin-1), die der Browser nur lädt, wenn solche Zeichen vorkommen.
Ohne Hinting (Android ignoriert es) und nur mit den Schriftfunktionen, die die App nutzt.

Aufruf:  python3 src/tools/fonts.py <node_modules-Ordner>
Braucht: pip install fonttools brotli ; npm i @fontsource/barlow @fontsource/barlow-condensed
"""
import json, os, shutil, sys
from fontTools import subset
from fontTools.ttLib import TTFont

NM = sys.argv[1] if len(sys.argv) > 1 else 'node_modules'
HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', '..', 'docs', 'fonts')
FACES = [('barlow-400', 'barlow/files/barlow-latin-400-normal.woff2'),
         ('barlow-600', 'barlow/files/barlow-latin-600-normal.woff2'),
         ('barlow-700', 'barlow/files/barlow-latin-700-normal.woff2'),
         ('barlow-condensed-700', 'barlow-condensed/files/barlow-condensed-latin-700-normal.woff2')]
CORE = set(range(0x20, 0x7F)) | {0xA0, 0xA7, 0xB0, 0xB7, 0xC4, 0xD6, 0xD7, 0xDC, 0xDF, 0xE4, 0xF6, 0xFC,
                                 0x2009, 0x2013, 0x2014, 0x2019, 0x201A, 0x201C, 0x201E, 0x2022, 0x2026,
                                 0x202F, 0x20AC, 0x2192, 0x2212, 0x2248}
EXTRA = set(range(0xA1, 0x100)) | {0x152, 0x153, 0x2018, 0x201D, 0x2039, 0x203A, 0x2122, 0x2190, 0x2191, 0x2193}
FEATURES = ['kern', 'liga', 'tnum', 'ccmp', 'locl', 'mark', 'mkmk', 'calt']


def ranges(cps):
    cps = sorted(cps); out = []; i = 0
    while i < len(cps):
        j = i
        while j + 1 < len(cps) and cps[j + 1] == cps[j] + 1:
            j += 1
        out.append('U+%04X' % cps[i] if i == j else 'U+%04X-%04X' % (cps[i], cps[j]))
        i = j + 1
    return ','.join(out)


def make(src, dst, cps):
    opt = subset.Options()
    opt.flavor = 'woff2'; opt.hinting = False; opt.layout_features = FEATURES; opt.name_IDs = [0, 1, 2, 3, 4, 5, 6]
    f = TTFont(src)
    have = set(f.getBestCmap())
    use = sorted(cps & have)
    s = subset.Subsetter(opt); s.populate(unicodes=use); s.subset(f)
    subset.save_font(f, dst, opt)
    return set(use)


os.makedirs(OUT, exist_ok=True)
cov = None
for name, rel in FACES:
    src = os.path.join(NM, '@fontsource', rel)
    core = make(src, os.path.join(OUT, name + '.woff2'), CORE)
    ext = make(src, os.path.join(OUT, name + '-ext.woff2'), EXTRA - CORE)
    cov = (core, ext) if cov is None else (cov[0] & core, cov[1] & ext)
    print(name, os.path.getsize(os.path.join(OUT, name + '.woff2')), os.path.getsize(os.path.join(OUT, name + '-ext.woff2')))
shutil.copy(os.path.join(NM, '@fontsource', 'barlow', 'LICENSE'), os.path.join(OUT, 'OFL.txt'))
json.dump({'core': ranges(cov[0]), 'ext': ranges(cov[1])}, open(os.path.join(HERE, '..', 'fonts.json'), 'w'), indent=1)
print('Kern:', ranges(cov[0]))
print('Ergänzung:', ranges(cov[1]))
