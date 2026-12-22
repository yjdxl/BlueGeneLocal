import { defineConfig } from 'vitest/config'
import type { Plugin } from 'vite'
import vue from '@vitejs/plugin-vue'
import { createHash } from 'node:crypto'
import { readdirSync, readFileSync, statSync, writeFileSync } from 'node:fs'
import { join, relative, resolve, sep } from 'node:path'

/**
 * 构建结束时生成离线 Service Worker：把 dist 中全部静态资源写入预缓存清单。
 * 资源 URL 使用相对路径，因此部署在域名根目录或 /BlueGeneLocal/ 子路径都能工作。
 */
function offlineServiceWorker(): Plugin {
  let outDir = ''
  return {
    name: 'bluegene-offline-sw',
    apply: 'build',
    configResolved(config) {
      outDir = resolve(config.root, config.build.outDir)
    },
    closeBundle() {
      const walk = (dir: string): string[] =>
        readdirSync(dir).flatMap((name) => {
          const full = join(dir, name)
          if (statSync(full).isDirectory()) return walk(full)
          return [full]
        })

      const files = walk(outDir)
        .map((full) => relative(outDir, full).split(sep).join('/'))
        .filter((file) => !file.endsWith('sw.js') && !file.endsWith('.map'))
        .sort()

      const hash = createHash('sha256')
      for (const file of files) {
        hash.update(file)
        hash.update(readFileSync(join(outDir, file)))
      }
      const version = hash.digest('hex').slice(0, 12)
      const assets = files.map((file) => `./${file}`)
      assets.push('./')

      const worker = `/* BlueGeneLocal 离线 Service Worker（构建时自动生成） */
const VERSION = ${JSON.stringify(version)};
const CACHE = 'bgl-offline-' + VERSION;
const ASSETS = ${JSON.stringify(assets, null, 2)};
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
`
      writeFileSync(join(outDir, 'sw.js'), worker, 'utf8')
    },
  }
}

export default defineConfig({
  base: './',
  plugins: [vue(), offlineServiceWorker()],
  server: {
    port: 5173,
    strictPort: true,
  },
  preview: {
    port: 4173,
    strictPort: true,
  },
  build: {
    target: 'es2020',
    cssCodeSplit: false,
  },
  test: {
    environment: 'jsdom',
    include: ['tests/**/*.test.ts'],
  },
})