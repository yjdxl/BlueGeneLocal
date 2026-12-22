import { chromium } from 'playwright-core'

const base = process.env.BGL_URL || 'http://127.0.0.1:4173/'
const browser = await chromium.launch({
  executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe',
  headless: true,
})
const context = await browser.newContext({ viewport: { width: 390, height: 844 }, locale: 'zh-CN' })
const page = await context.newPage()
const errors = []
page.on('console', (m) => {
  if (m.type() === 'error') errors.push(m.text())
})
page.on('pageerror', (e) => errors.push(e.message))

await page.goto(base, { waitUntil: 'networkidle' })
await page.waitForSelector('.bank-card', { timeout: 15000 })
await page.locator('.bank-card').first().click()
await page.waitForSelector('.bank-detail-actions')
await page.waitForTimeout(400)

await page.clock.install()
await page.locator('.bank-detail-actions').getByRole('button', { name: '模拟考试' }).click()
await page.waitForSelector('.dialog-card')
await page.locator('.switch').click()
await page.locator('.minutes-input').fill('1')
await page.locator('.dialog-actions').getByRole('button', { name: '开始考试' }).click()
await page.waitForSelector('.quiz-slide .quiz-stem')
await page.waitForTimeout(200)
const quiz = page.locator('.quiz-screen')
const before = await quiz.locator('.app-bar-subtitle').textContent()
console.log('subtitle before:', before)
await page.clock.fastForward(61_000)
await page.waitForSelector('.exam-result-screen', { timeout: 10000 })
await page.waitForTimeout(300)
const resultText = await page.locator('.exam-result-screen').innerText()
console.log('result has score:', /\n0\n/.test(resultText) || resultText.includes('0'))
console.log('result summary:', resultText.split('\n').slice(0, 12).join(' | '))
const ok = resultText.includes('用时 1 分 0 秒') && resultText.includes('未答 20 题')
console.log(ok ? 'PASS: 限时考试到点自动交卷' : 'FAIL: timed exam')
console.log('errors:', errors)
await browser.close()
process.exit(ok && errors.length === 0 ? 0 : 1)