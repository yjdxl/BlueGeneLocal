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

async function readDb() {
  return page.evaluate(async () => {
    const db = await new Promise((res, rej) => {
      const req = indexedDB.open('bluegenelocal-web')
      req.onsuccess = () => res(req.result)
      req.onerror = () => rej(req.error)
    })
    const getAll = (store) =>
      new Promise((res, rej) => {
        const req = db.transaction(store, 'readonly').objectStore(store).getAll()
        req.onsuccess = () => res(req.result)
        req.onerror = () => rej(req.error)
      })
    const result = {
      questions: await getAll('questions'),
      records: await getAll('records'),
    }
    db.close()
    return result
  })
}

await page.goto(base, { waitUntil: 'networkidle' })
await page.waitForSelector('.bank-card', { timeout: 15000 })
await page.waitForTimeout(400)
const before = await readDb()

await page.locator('.bank-card').first().click()
await page.waitForSelector('.bank-detail-actions')
await page.waitForTimeout(350)
await page.locator('.bank-detail-actions').getByRole('button', { name: /^顺序练习/ }).click()
await page.waitForSelector('.quiz-slide .quiz-stem')
await page.waitForTimeout(500)
const firstSlide = page.locator('.quiz-screen .quiz-slide').first()
const firstStem = (await firstSlide.locator('.quiz-stem').textContent())?.trim()
const chosenOption = firstSlide.locator('.option-card').nth(0)
const chosenText = (await chosenOption.locator('.option-text').textContent())?.trim()
await chosenOption.click()
await page.waitForTimeout(400)

const qBefore = before.questions.find((q) => q.stem === firstStem)
const dbAfterAnswer = await readDb()
const recordBefore = dbAfterAnswer.records.find((r) => r.qid === qBefore.qid)

await page.reload({ waitUntil: 'domcontentloaded' })
await page.waitForSelector('.quiz-screen .quiz-slide .quiz-stem', { timeout: 15000 })
await page.waitForTimeout(900)
const after = await readDb()
const qAfter = after.questions.find((q) => q.qid === qBefore.qid)
const recordAfter = after.records.find((r) => r.id === recordBefore.id)

const answerTextBefore = qBefore.options[qBefore.answer[0].charCodeAt(0) - 65]
const answerTextAfter = qAfter.options[qAfter.answer[0].charCodeAt(0) - 65]
const userTextBefore =
  qBefore.options[recordBefore.userAnswer[0].charCodeAt(0) - 65]
const userTextAfter = qAfter.options[recordAfter.userAnswer[0].charCodeAt(0) - 65]

const changedCount = after.questions.filter((q) => {
  const old = before.questions.find((item) => item.qid === q.qid)
  return old && JSON.stringify(old.options) !== JSON.stringify(q.options)
}).length

console.log({
  changedCount,
  optionsBefore: qBefore.options,
  optionsAfter: qAfter.options,
  answerBefore: qBefore.answer,
  answerAfter: qAfter.answer,
  answerTextBefore,
  answerTextAfter,
  recordBefore: recordBefore.userAnswer,
  recordAfter: recordAfter.userAnswer,
  chosenText,
  userTextBefore,
  userTextAfter,
})
const ok =
  changedCount >= 19 &&
  answerTextBefore === answerTextAfter &&
  userTextBefore === chosenText &&
  userTextAfter === chosenText &&
  JSON.stringify(qBefore.options) !== JSON.stringify(qAfter.options) &&
  errors.length === 0
console.log(ok ? 'PASS: 冷启动选项乱序与历史记录重映射' : 'FAIL: shuffle')
if (errors.length) console.log('errors:', errors)
await browser.close()
process.exit(ok ? 0 : 1)