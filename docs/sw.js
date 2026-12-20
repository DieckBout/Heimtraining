/* Service Worker: hält die App offline bereit. Die Version ändert sich bei jedem Build automatisch. */
const V = 'ht-9c87147a959d';
const FILES = ["./","index.html","manifest.webmanifest","fonts/barlow-400.woff2","fonts/barlow-600.woff2","fonts/barlow-700.woff2","fonts/barlow-condensed-700.woff2","icons/icon.svg","icons/icon-192.png","icons/icon-512.png","icons/icon-maskable-512.png","icons/shortcut-add-96.png"];

self.addEventListener('install', e => {
  e.waitUntil(caches.open(V)
    .then(c => c.addAll(FILES.map(u => new Request(u, { cache: 'reload' }))))
    .then(() => self.skipWaiting()));
});

self.addEventListener('activate', e => {
  e.waitUntil(caches.keys()
    .then(keys => Promise.all(keys.filter(k => k.startsWith('ht-') && k !== V).map(k => caches.delete(k))))
    .then(() => self.clients.claim()));
});

self.addEventListener('fetch', e => {
  const r = e.request;
  if (r.method !== 'GET') return;
  const u = new URL(r.url);
  if (u.origin !== location.origin) return;
  // Seitenaufrufe: immer die App aus dem Speicher, auch ohne Netz. Neue Versionen kommen über ein neues sw.js.
  if (r.mode === 'navigate') {
    e.respondWith(caches.open(V).then(c => c.match('index.html')).then(m => m || fetch(r)));
    return;
  }
  e.respondWith(caches.open(V).then(c => c.match(r, { ignoreSearch: true }).then(m => m || fetch(r).then(res => {
    if (res.ok && res.type === 'basic') c.put(r, res.clone());
    return res;
  }))));
});
