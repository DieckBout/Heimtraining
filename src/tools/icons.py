"""Zeichnet die App-Symbole als PNG (über Chrome). Aufruf: python3 src/tools/icons.py
Braucht: pip install playwright ; einen Chrome-Browser."""
import os
from playwright.sync_api import sync_playwright

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', '..', 'docs', 'icons')
GREEN, INK, LABEL = '#9be15d', '#17181c', '#c9f2a6'
BELL = (f'<path d="M184 246C166 160 202 122 256 122S346 160 328 246" fill="none" stroke="{INK}" stroke-width="36" stroke-linecap="round"/>'
        f'<path d="M171 398A114 114 0 1 1 341 398Z" fill="{INK}"/>'
        f'<path d="M190 300a72 72 0 0 1 36-58" fill="none" stroke="{LABEL}" stroke-width="16" stroke-linecap="round"/>')
FULL = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512"><rect width="512" height="512" fill="{GREEN}"/>{BELL}</svg>'
ROUND = (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512"><rect width="512" height="512" rx="112" fill="{GREEN}"/>'
         f'<g transform="translate(256 258) scale(1.14) translate(-256 -262)">{BELL}</g></svg>')
ADD = (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 96 96"><circle cx="48" cy="48" r="48" fill="{GREEN}"/>'
       f'<path d="M48 28v40M28 48h40" stroke="{INK}" stroke-width="9" stroke-linecap="round"/></svg>')
JOBS = [('icon-192.png', ROUND, 192), ('icon-512.png', ROUND, 512), ('icon-maskable-512.png', FULL, 512),
        ('shortcut-add-96.png', ADD, 96)]

os.makedirs(OUT, exist_ok=True)
open(os.path.join(OUT, 'icon.svg'), 'w').write(ROUND)
with sync_playwright() as p:
    b = p.chromium.launch(executable_path='/usr/bin/google-chrome', args=['--no-sandbox'])
    for name, svg, px in JOBS:
        pg = b.new_page(viewport={'width': px, 'height': px})
        pg.set_content(f'<html><body style="margin:0;background:transparent">{svg.replace("<svg ", f"<svg width=\"{px}\" height=\"{px}\" ", 1)}</body></html>')
        pg.screenshot(path=os.path.join(OUT, name), omit_background=True)
        pg.close()
    b.close()
print('ok', sorted(os.listdir(OUT)))
