import { chromium } from 'playwright-core'
import { mkdirSync, readFileSync } from 'node:fs'
import { resolve } from 'node:path'

const base = process.env.BGL_URL || 'http://127.0.0.1:4173/'
const chrome = 'C:/Program Files/Google/Chrome/Application/chrome.exe'
mkdirSync('screenshots', { recursive: true })

const results = []
function check(name, condition, detail = '') {
  results.push({ name, ok: !!condition, detail })
  if (!condition) console.log(`FAIL: ${name} ${detail}`)
  else console.log(`PASS: ${name}`)
}

const browser = await chromium.launch({ executablePath: chrome, headless: true })
const context = await browser.newContext({
  viewport: { width: 390, height: 844 },
  deviceScaleFactor: 2,
  locale: 'zh-CN',
  acceptDownloads: true,
})
const page = await context.newPage()
const errors = []
page.on('console', (msg) => {
  if (msg.type() === 'error') errors.push(`console: ${msg.text()}`)
})
page.on('pageerror', (err) => errors.push(`pageerror: ${err.message}`))

const quiz = () => page.locator('.quiz-screen')
const quizTitle = () => quiz().locator('.app-bar-title h1')
const quizBack = () => quiz().locator('.app-bar-side .icon-btn[aria-label="返回"]')
const quizActions = () => quiz().locator('.app-bar-actions .icon-btn')

async function idbQuestions() {
  return page.evaluate(async () => {
    const db = await new Promise((res, rej) => {
      const req = indexedDB.open('bluegenelocal-web')
      req.onsuccess = () => res(req.result)
      req.onerror = () => rej(req.error)
    })
    const all = await new Promise((res, rej) => {
      const req = db.transaction('questions', 'readonly').objectStore('questions').getAll()
      req.onsuccess = () => res(req.result)
      req.onerror = () => rej(req.error)
    })
    db.close()
    return all
  })
}

async function answerCurrentCorrectly() {
  const stem = (await quiz().locator('.quiz-slide').nth(0).locator('.quiz-stem').textContent())?.trim()
  const title = (await quizTitle().textContent())?.trim() ?? ''
  // 找到当前页（已渲染内容的 slide）
  const currentSlide = quiz().locator('.quiz-slide').filter({ has: page.locator('.quiz-stem') }).filter({ hasText: stem })
  const slideCount = await currentSlide.count()
  let slide = quiz().locator('.quiz-slide').nth(0)
  if (slideCount === 0) {
    // 从所有渲染的 slide 中找包含当前题干的
    const slides = quiz().locator('.quiz-slide')
    const n = await slides.count()
    for (let i = 0; i < n; i += 1) {
      if ((await slides.nth(i).locator('.quiz-stem').count()) === 0) continue
      const text = (await slides.nth(i).locator('.quiz-stem').textContent())?.trim()
      if (text === stem) {
        slide = slides.nth(i)
        break
      }
    }
  }
  const all = await idbQuestions()
  const question = all.find((q) => q.stem === stem)
  if (!question) throw new Error(`question not found for stem: ${stem}`)
  if (question.type === 'SINGLE') {
    const index = question.answer[0].charCodeAt(0) - 65
    await slide.locator('.option-card').nth(index).click()
  } else {
    for (const letter of question.answer) {
      const index = letter.charCodeAt(0) - 65
      await slide.locator('.option-card').nth(index).click()
      await page.waitForTimeout(80)
    }
    await quiz().locator('.quiz-confirm-btn').click()
  }
  await page.waitForTimeout(350)
  return { title, type: question.type, answer: question.answer }
}

await page.goto(base, { waitUntil: 'networkidle' })
await page.waitForSelector('.bank-card', { timeout: 15000 })
await page.evaluate(() => navigator.serviceWorker.ready)
await page.waitForTimeout(300)

// ---- 1. 滑动切题 ----
await page.locator('.bank-card').first().click()
await page.waitForSelector('.bank-detail-actions')
await page.waitForTimeout(400)
await page.locator('.bank-detail-actions').getByRole('button', { name: /^顺序练习/ }).click()
await page.waitForSelector('.quiz-slide .quiz-stem')
await page.waitForTimeout(500)
check('滑动前 1/20', (await quizTitle().textContent())?.trim() === '1/20 · 单选')

await page.mouse.move(330, 600)
await page.mouse.down()
await page.mouse.move(80, 600, { steps: 12 })
await page.mouse.up()
await page.waitForTimeout(700)
check('左滑到下一题 2/20', (await quizTitle().textContent())?.trim() === '2/20 · 单选', await quizTitle().textContent())

await page.mouse.move(70, 600)
await page.mouse.down()
await page.mouse.move(320, 600, { steps: 12 })
await page.mouse.up()
await page.waitForTimeout(700)
check('右滑回上一题 1/20', (await quizTitle().textContent())?.trim() === '1/20 · 单选', await quizTitle().textContent())
await page.screenshot({ path: 'screenshots/21-swipe-back.png' })

// ---- 2. 背题模式与收藏 ----
await quizBack().click()
await page.waitForSelector('.bank-detail-actions')
await page.waitForTimeout(500)
await page.locator('.bank-detail-actions').getByRole('button', { name: /背题模式/ }).click()
await page.waitForSelector('.quiz-slide .quiz-stem')
await page.waitForTimeout(550)
check('背题模式副标题', (await quiz().locator('.app-bar-subtitle').textContent())?.includes('背题模式'))
const recite = quiz().locator('.quiz-slide').first()
check('背题模式直接显示解析', (await recite.locator('.answer-card').count()) === 1)
check(
  '背题模式正确选项高亮',
  (await recite.locator('.option-card.correct').count()) >= 1,
)
await quizActions().first().click()
await page.waitForTimeout(250)
check('背题模式可收藏', (await quizActions().first().getAttribute('class'))?.includes('is-active'))
await page.screenshot({ path: 'screenshots/22-recite.png' })
await quizBack().click()
await page.waitForSelector('.bank-detail-actions')
await page.waitForTimeout(500)

// ---- 3. 考试全未答交卷 ----
await page.locator('.bank-detail-actions').getByRole('button', { name: '模拟考试' }).click()
await page.waitForSelector('.dialog-card')
await page.waitForTimeout(250)
await page.locator('.dialog-actions').getByRole('button', { name: '开始考试' }).click()
await page.waitForSelector('.quiz-slide .quiz-stem')
await page.waitForTimeout(500)
const examStartTitle = (await quizTitle().textContent())?.trim() ?? ''
check('考试起始 1/20', /^1\/20 · (单选|多选)$/.test(examStartTitle), `got ${examStartTitle}`)
await quiz().locator('.quiz-submit-link').click()
await page.waitForSelector('.dialog-card')
const summary = await page.locator('.dialog-summary').textContent()
check('未答交卷摘要 0/20', Boolean(summary?.includes('已作答 0/20 题')), `got ${summary}`)
await page.locator('.dialog-actions').getByRole('button', { name: '交卷' }).click()
await page.waitForSelector('.exam-result-screen', { timeout: 10000 })
await page.waitForTimeout(500)
check('全未答得 0 分', (await page.locator('.score').textContent())?.trim() === '0')
await page.getByRole('button', { name: '返回题库' }).click()
await page.waitForSelector('.bank-detail-actions')
await page.waitForTimeout(500)
await page.locator('.overlay-page .app-bar-side .icon-btn[aria-label="返回"]').click()
await page.waitForSelector('.bank-card')
await page.waitForTimeout(600)

// ---- 4. 错题重练答对移出 ----
await page.locator('.glass-tab').nth(1).click()
await page.waitForTimeout(750)
const wrongPane = page.locator('.tab-pane').nth(1)
check('错题本有 20 题', (await wrongPane.innerText()).includes('重练（20 题）'), (await wrongPane.innerText()).slice(0, 80))
await wrongPane.getByRole('button', { name: /重练/ }).click()
await page.waitForSelector('.quiz-slide .quiz-stem')
await page.waitForTimeout(550)
check('错题重练副标题为练习模式', (await quiz().locator('.app-bar-subtitle').textContent())?.includes('练习模式'))
const firstStemBefore = (await quiz().locator('.quiz-slide').nth(0).locator('.quiz-stem').textContent())?.trim()
// 用页面当前 slide 查找；因为 slide 顺序从 0 开始，首屏即第一题
const q = await page.evaluate(async (stem) => {
  const db = await new Promise((res, rej) => {
    const req = indexedDB.open('bluegenelocal-web')
    req.onsuccess = () => res(req.result)
    req.onerror = () => rej(req.error)
  })
  const all = await new Promise((res, rej) => {
    const req = db.transaction('questions', 'readonly').objectStore('questions').getAll()
    req.onsuccess = () => res(req.result)
    req.onerror = () => rej(req.error)
  })
  db.close()
  return all.find((item) => item.stem === stem) ?? null
}, firstStemBefore)
if (q.type === 'SINGLE') {
  await quiz().locator('.quiz-slide').nth(0).locator('.option-card').nth(q.answer[0].charCodeAt(0) - 65).click()
} else {
  for (const letter of q.answer) {
    await quiz().locator('.quiz-slide').nth(0).locator('.option-card').nth(letter.charCodeAt(0) - 65).click()
    await page.waitForTimeout(80)
  }
  await quiz().locator('.quiz-confirm-btn').click()
}
await page.waitForTimeout(450)
const wrongRetryText = await quiz().locator('.quiz-slide').nth(0).innerText()
check('错题重练答对', wrongRetryText.includes('回答正确'), wrongRetryText.slice(0, 100))
await quizBack().click()
await page.waitForSelector('.tab-pane:nth-child(2)')
await page.waitForTimeout(750)
check(
  '答对 1 次后错题移出（剩 19）',
  (await wrongPane.innerText()).includes('重练（19 题）'),
  (await wrongPane.innerText()).slice(0, 80),
)
await page.screenshot({ path: 'screenshots/23-wrong-after-retry.png' })

// ---- 5. 备份 / 清空 / 恢复 ----
await page.locator('.glass-tab').nth(3).click()
await page.waitForTimeout(700)
const downloadPromise = page.waitForEvent('download', { timeout: 10000 })
await page.getByRole('button', { name: '备份答题数据（JSON）' }).click()
const download = await downloadPromise
const backupPath = resolve('screenshots', 'backup-interactions.json')
await download.saveAs(backupPath)
const backupJson = JSON.parse(readFileSync(backupPath, 'utf8'))
check('备份包含错题与记录', backupJson.wrongs.length === 20 && backupJson.records.length >= 21, `wrongs=${backupJson.wrongs.length}, records=${backupJson.records.length}`)
check('备份包含收藏', backupJson.favorites.length === 1)

await page.getByRole('button', { name: '清空全部刷题记录（保留题库/收藏/斩题）' }).click()
await page.waitForSelector('.dialog-card')
await page.locator('.dialog-actions').getByRole('button', { name: '清空' }).click()
await page.waitForTimeout(600)
const mineTextAfterClear = await page.locator('.tab-pane').nth(3).innerText()
check('清空后进度归零', mineTextAfterClear.includes('0 / 20 题'), mineTextAfterClear.slice(0, 100))
await page.locator('.glass-tab').nth(1).click()
await page.waitForTimeout(750)
check('清空后错题本为空', (await wrongPane.innerText()).includes('暂无错题，继续保持！'))
await page.locator('.glass-tab').nth(2).click()
await page.waitForTimeout(750)
const favPane = page.locator('.tab-pane').nth(2)
check('清空后收藏保留', (await favPane.innerText()).includes('背题模式查看'), (await favPane.innerText()).slice(0, 80))

await page.locator('.glass-tab').nth(3).click()
await page.waitForTimeout(700)
await page.locator('.mine-body input[type=file]').setInputFiles(backupPath)
await page.waitForFunction(() => document.body.innerText.includes('恢复成功'), null, { timeout: 10000 })
await page.waitForTimeout(500)
await page.locator('.glass-tab').nth(1).click()
await page.waitForTimeout(800)
check('恢复备份后错题回来（19）', (await wrongPane.innerText()).includes('重练（19 题）'), (await wrongPane.innerText()).slice(0, 80))
await page.locator('.glass-tab').nth(3).click()
await page.waitForTimeout(700)
const mineTextAfterRestore = await page.locator('.tab-pane').nth(3).innerText()
check('恢复备份后进度回来', mineTextAfterRestore.includes('20 / 20 题'), mineTextAfterRestore.slice(0, 120))
await page.screenshot({ path: 'screenshots/24-after-restore.png' })

// ---- 6. 删除题库后刷新不复活 ----
await page.locator('.mine-bank-card .icon-btn.small').first().click()
await page.waitForSelector('.dialog-card')
await page.locator('.dialog-actions').getByRole('button', { name: '删除' }).click()
await page.waitForTimeout(650)
check('删除后我的页无题库', (await page.locator('.tab-pane').nth(3).innerText()).includes('暂无题库'))
await page.locator('.glass-tab').nth(0).click()
await page.waitForTimeout(750)
const bankPane = page.locator('.tab-pane').nth(0)
check('删除后题库页空态', (await bankPane.innerText()).includes('还没有题库'), (await bankPane.innerText()).slice(0, 60))
await page.reload({ waitUntil: 'domcontentloaded' })
await page.waitForSelector('.bank-card, .empty-state', { timeout: 10000 })
await page.waitForTimeout(800)
check('刷新后不重新生成示例题库', (await page.locator('.bank-card').count()) === 0)
await page.screenshot({ path: 'screenshots/25-empty-after-delete.png' })

console.log('\nErrors:', JSON.stringify(errors, null, 2))
const failed = results.filter((r) => !r.ok)
console.log(`\nTOTAL ${results.length}, PASS ${results.length - failed.length}, FAIL ${failed.length}`)
if (failed.length) console.log(JSON.stringify(failed, null, 2))
await browser.close()
process.exit(failed.length || errors.length ? 1 : 0)