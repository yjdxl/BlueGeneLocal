import { chromium } from 'playwright-core'
import { mkdirSync } from 'node:fs'

const base = process.env.BGL_URL || 'http://127.0.0.1:4173/'
const chrome = 'C:/Program Files/Google/Chrome/Application/chrome.exe'
mkdirSync('screenshots', { recursive: true })

const browser = await chromium.launch({ executablePath: chrome, headless: true })
const context = await browser.newContext({
  viewport: { width: 390, height: 844 },
  deviceScaleFactor: 2,
  locale: 'zh-CN',
})
const page = await context.newPage()
const errors = []
page.on('console', (msg) => {
  if (msg.type() === 'error') errors.push(`console: ${msg.text()}`)
})
page.on('pageerror', (err) => errors.push(`pageerror: ${err.message}`))
await page.goto(base, { waitUntil: 'networkidle' })
await page.waitForSelector('.bank-card', { timeout: 15000 })
await page.waitForTimeout(500)
const info = await page.evaluate(async () => {
  const reg = await navigator.serviceWorker.ready
  const keys = await caches.keys()
  const cache = keys.length ? await caches.open(keys[0]) : null
  const cached = cache ? (await cache.keys()).map((r) => r.url) : []
  return {
    title: document.title,
    sw: !!reg.active,
    scope: reg.scope,
    keys,
    cached,
    banks: [...document.querySelectorAll('.bank-name')].map((el) => el.textContent),
    hash: location.hash,
  }
})
console.log(JSON.stringify(info, null, 2))
await page.screenshot({ path: 'screenshots/home.png' })
console.log('errors:', errors)
await browser.close()