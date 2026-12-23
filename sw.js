/* BlueGeneLocal 离线 Service Worker（构建时自动生成） */
const VERSION = "124c87043f2a";
const CACHE = 'bgl-offline-' + VERSION;
const ASSETS = [
  "./assets/index-lGcu7UFQ.js",
  "./assets/style-CZ9F7ETP.css",
  "./icons/apple-touch-icon.png",
  "./icons/icon-192.png",
  "./icons/icon-512.png",
  "./index.html",
  "./manifest.webmanifest",
  "./题库ZIP规范.md",
  "./"
];
const SCOPE = self.registration.scope;
const urlOf = (path) => new URL(path, SCOPE).href;

self.addEventListener('install', (event) => {
  event.waitUntil((async () => {
    const cache = await caches.open(CACHE);
    await cache.addAll(ASSETS.map((path) => new Request(urlOf(path), { cache: 'reload' })));
    await self.skipWaiting();
  })());
});

self.addEventListener('activate', (event) => {
  event.waitUntil((async () => {
    const keys = await caches.keys();
    await Promise.all(
      keys
        .filter((key) => key.startsWith('bgl-offline-') && key !== CACHE)
        .map((key) => caches.delete(key)),
    );
    await self.clients.claim();
  })());
});

self.addEventListener('fetch', (event) => {
  const request = event.request;
  if (request.method !== 'GET') return;
  const url = new URL(request.url);
  if (url.origin !== self.location.origin) return;

  if (request.mode === 'navigate') {
    event.respondWith((async () => {
      const cache = await caches.open(CACHE);
      const shell =
        (await cache.match(urlOf('./index.html'), { ignoreVary: true })) ||
        (await cache.match(urlOf('./'), { ignoreVary: true }));
      if (shell) return shell;
      return fetch(request);
    })());
    return;
  }

  event.respondWith((async () => {
    const cache = await caches.open(CACHE);
    const cacheKey = url.origin + url.pathname;
    const cached =
      (await cache.match(cacheKey, { ignoreVary: true })) ||
      (await cache.match(request, { ignoreSearch: true, ignoreVary: true }));
    if (cached) return cached;
    try {
      const response = await fetch(request);
      if (response && response.ok && response.type === 'basic') {
        cache.put(request, response.clone());
      }
      return response;
    } catch {
      return new Response('Offline', { status: 504, statusText: 'Offline' });
    }
  })());
});
