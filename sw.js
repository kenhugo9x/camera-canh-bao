const FILES = ['./', 'index.html', 'core.js', 'app.js', 'manifest.json', 'icon.png'];
self.addEventListener('install', e => { self.skipWaiting();
  e.waitUntil(caches.open('v2').then(c => c.addAll(FILES.map(f => new Request(f, { cache: 'reload' }))))); });
self.addEventListener('activate', e => e.waitUntil(caches.keys()
  .then(k => Promise.all(k.filter(n => n !== 'v2').map(n => caches.delete(n)))).then(() => clients.claim())));
self.addEventListener('fetch', e => e.respondWith(caches.open('v2').then(c => c.match(e.request)).then(r => r || fetch(e.request))));
