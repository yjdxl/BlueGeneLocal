/**
 * 注册离线 Service Worker 并等待首次预缓存完成。
 * 只有 Service Worker 已经接管页面、离线缓存可用时才返回 true。
 */
export async function registerOfflineWorker(): Promise<boolean> {
  if (typeof navigator === 'undefined' || !('serviceWorker' in navigator)) return false
  if (import.meta.env.DEV) return false

  try {
    const base = document.baseURI
    const swUrl = new URL('sw.js', base).href
    const scope = new URL('./', base).pathname

    const registration = await navigator.serviceWorker.register(swUrl, { scope })

    await Promise.race([
      navigator.serviceWorker.ready,
      new Promise((_, reject) => window.setTimeout(() => reject(new Error('SW ready timeout')), 8000)),
    ])

    if (!navigator.serviceWorker.controller) {
      await Promise.race([
        new Promise<void>((resolve) => {
          navigator.serviceWorker.addEventListener('controllerchange', () => resolve(), { once: true })
        }),
        new Promise<void>((resolve) => window.setTimeout(resolve, 2000)),
      ])
    }

    // 确认构建生成的预缓存确实存在，避免误报“离线就绪”。
    if ('caches' in window) {
      const keys = await caches.keys()
      const cacheKey = keys.find((key) => key.startsWith('bgl-offline-'))
      if (!cacheKey) return false
      const cache = await caches.open(cacheKey)
      const shell = await cache.match(new URL('./index.html', base).href, { ignoreVary: true })
      return Boolean(shell)
    }
    return Boolean(registration.active)
  } catch (error) {
    console.warn('[BlueGeneLocal] 离线缓存初始化失败', error)
    return false
  }
}

export function isStandalonePWA(): boolean {
  try {
    return (
      window.matchMedia('(display-mode: standalone)').matches ||
      (window.navigator as Navigator & { standalone?: boolean }).standalone === true
    )
  } catch {
    return false
  }
}