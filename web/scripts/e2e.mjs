import { chromium } from 'playwright-core'
import { existsSync, mkdirSync } from 'node:fs'
import { resolve } from 'node:path'

const base = process.env.BGL_URL || 'http://127.0.0.1:4173/'
const chrome = 'C:/Program Files/Google/Chrome/Application/chrome.exe'
const zipPath = 'C:/Users/Administrator/Desktop/BlueGeneLocal_MedicalEthics_Xuexitong_20261222.zip'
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
const quizSubtitle = () => quiz().locator('.app-bar-subtitle')
const quizBack = () => quiz().locator('.app-bar-side .icon-btn[aria-label="返回"]')
const quizActions = () => quiz().locator('.app-bar-actions .icon-btn')

await page.goto(base, { waitUntil: 'networkidle' })
await page.waitForSelector('.bank-card', { timeout: 15000 })
await page.evaluate(() => navigator.serviceWorker.ready)
await page.waitForTimeout(300)

// ---- 首页 ----
check('首页显示内置示例题库', (await page.locator('.bank-name').first().textContent())?.includes('马原'))
await page.screenshot({ path: 'screenshots/01-home.png' })

// ---- 题库详情 ----
await page.locator('.bank-card').first().click()
await page.waitForSelector('.bank-detail-actions')
await page.waitForTimeout(450)
await page.screenshot({ path: 'screenshots/02-bank-detail.png' })
check('详情页四个入口', (await page.locator('.bank-detail-actions .mi-btn').count()) === 4)

// ---- 顺序练习 ----
await page.locator('.bank-detail-actions').getByRole('button', { name: /^顺序练习/ }).click()
await page.waitForSelector('.quiz-slide .quiz-stem')
await page.waitForTimeout(500)
const title1 = (await quizTitle().textContent())?.trim()
check('练习页标题为 1/20 · 单选', title1 === '1/20 · 单选', `got ${title1}`)
await page.screenshot({ path: 'screenshots/03-quiz-initial.png' })
const optCount = await quiz().locator('.quiz-slide').first().locator('.option-card').count()
check('首题有选项', optCount >= 2, `options=${optCount}`)

// 选第一个选项（练习单选立即判分）
await quiz().locator('.quiz-slide').first().locator('.option-card').first().click()
await page.waitForTimeout(350)
const judged = await quiz().locator('.quiz-slide').first().locator('.answer-card').count()
check('单选点击后立即显示解析卡片', judged === 1)
const classes = await quiz()
  .locator('.quiz-slide')
  .first()
  .locator('.option-card')
  .evaluateAll((els) => els.map((el) => el.className))
check(
  '判分后选项有 correct/wrong 状态',
  classes.some((c) => c.includes('correct') || c.includes('wrong')),
  classes.join('|'),
)
await page.screenshot({ path: 'screenshots/04-quiz-answered.png' })
const answerText = await quiz().locator('.quiz-slide').first().locator('.answer-card').innerText()
check(
  '解析卡片包含正确答案和解析',
  answerText.includes('正确答案') && answerText.includes('解析'),
  answerText.slice(0, 80),
)

// 下一题
await quiz().locator('.quiz-footer').getByRole('button', { name: '下一题' }).click()
await page.waitForTimeout(600)
check('下一题后标题 2/20', (await quizTitle().textContent())?.trim() === '2/20 · 单选')

// 收藏当前题
await quizActions().first().click()
await page.waitForTimeout(250)
check(
  '收藏按钮高亮',
  (await quizActions().first().getAttribute('class'))?.includes('is-active'),
)

// 答题卡跳题
await quizActions().last().click()
await page.waitForSelector('.sheet-grid')
await page.waitForTimeout(350)
check('答题卡有 20 个题号', (await page.locator('.sheet-cell').count()) === 20)
await page.screenshot({ path: 'screenshots/05-answer-sheet.png' })
// 跳到第 13 题（多选第一题）
await page.locator('.sheet-cell').nth(12).click()
await page.waitForTimeout(650)
const title13 = (await quizTitle().textContent())?.trim()
check('答题卡跳到第 13 题多选', title13 === '13/20 · 多选', `got ${title13}`)
check('多选出现确定按钮', (await quiz().locator('.quiz-confirm-btn').count()) === 1)
await quiz().locator('.quiz-slide').nth(12).locator('.option-card').first().click()
await page.waitForTimeout(120)
await quiz().locator('.quiz-slide').nth(12).locator('.option-card').nth(1).click()
await page.waitForTimeout(120)
await quiz().locator('.quiz-confirm-btn').click()
await page.waitForTimeout(300)
check(
  '多选确定后显示解析',
  (await quiz().locator('.quiz-slide').nth(12).locator('.answer-card').count()) === 1,
)
await page.screenshot({ path: 'screenshots/06-quiz-multiple.png' })

// 上一题再斩题
await quiz().locator('.quiz-footer').getByRole('button', { name: '上一题' }).click()
await page.waitForTimeout(650)
const beforeSlashTitle = (await quizTitle().textContent())?.trim()
await quizActions().nth(1).click()
await page.waitForTimeout(550)
const afterSlashTitle = (await quizTitle().textContent())?.trim()
check(
  '斩题后题量减 1',
  Boolean(afterSlashTitle?.includes('/19 ·')),
  `${beforeSlashTitle} -> ${afterSlashTitle}`,
)

// 返回题库详情
await quizBack().click()
await page.waitForSelector('.bank-detail-actions')
await page.waitForTimeout(550)
check('详情页显示已斩题目', (await page.locator('.slashed-section').innerText()).includes('已斩题目（1）'))

// ---- 模拟考试 ----
await page.locator('.bank-detail-actions').getByRole('button', { name: '模拟考试' }).click()
await page.waitForSelector('.dialog-card')
await page.waitForTimeout(300)
await page.screenshot({ path: 'screenshots/07-exam-setup.png' })
await page.locator('.switch').click()
await page.locator('.minutes-input').fill('1')
await page.locator('.dialog-actions').getByRole('button', { name: '开始考试' }).click()
await page.waitForSelector('.quiz-slide .quiz-stem')
await page.waitForTimeout(550)
const examSub = await quizSubtitle().textContent()
check(
  '考试模式显示剩余时间',
  Boolean(examSub?.includes('考试 · 剩余 0:5') || examSub?.includes('考试 · 剩余 1:0')),
  `got ${examSub}`,
)
await page.screenshot({ path: 'screenshots/08-exam.png' })
// 考试答第一题（不判分）
await quiz().locator('.quiz-slide').first().locator('.option-card').first().click()
await page.waitForTimeout(250)
check(
  '考试中不立即显示解析',
  (await quiz().locator('.quiz-slide').first().locator('.answer-card').count()) === 0,
)
// 答题卡交卷
await quizActions().last().click()
await page.waitForSelector('.sheet-grid')
await page.waitForTimeout(300)
await page.screenshot({ path: 'screenshots/09-exam-sheet.png' })
await page.locator('.sheet-panel').getByRole('button', { name: '交卷并查看结果' }).click()
await page.waitForSelector('.dialog-card')
const confirmSummary = await page.locator('.dialog-summary').textContent()
check('交卷确认显示已作答 1/19', Boolean(confirmSummary?.includes('已作答 1/19 题')), `got ${confirmSummary}`)
await page.screenshot({ path: 'screenshots/10-exam-confirm.png' })
await page.locator('.dialog-actions').getByRole('button', { name: '交卷' }).click()
await page.waitForSelector('.exam-result-screen', { timeout: 10000 })
await page.waitForTimeout(500)
await page.screenshot({ path: 'screenshots/11-exam-result.png' })
const scoreText = await page.locator('.score').textContent()
check('考试结果页显示分数', /\d+/.test(scoreText ?? ''), `score=${scoreText}`)
check('考试结果含错题回顾', (await page.locator('.wrong-review-card').count()) >= 1)
// 查看全部解析
await page.getByRole('button', { name: '查看全部题目解析' }).click()
await page.waitForSelector('.quiz-screen')
await page.waitForTimeout(550)
const reviewSub = await quizSubtitle().textContent()
check('解析复习模式副标题', Boolean(reviewSub?.includes('错题复习')), `got ${reviewSub}`)
await page.screenshot({ path: 'screenshots/12-exam-review.png' })
await quizBack().click()
await page.waitForSelector('.bank-detail-actions')
await page.waitForTimeout(500)

// 回首页
await page.locator('.overlay-page .app-bar-side .icon-btn[aria-label="返回"]').click()
await page.waitForSelector('.bank-card')
await page.waitForTimeout(650)
await page.screenshot({ path: 'screenshots/13-home-after.png' })

// ---- 导入真实 ZIP ----
if (existsSync(zipPath)) {
  await page.locator('.bank-screen-body input[type=file]').setInputFiles(zipPath)
  await page.waitForFunction(() => document.querySelectorAll('.bank-card').length >= 2, null, {
    timeout: 15000,
  })
  await page.waitForTimeout(650)
  const cards = await page.locator('.bank-card').allInnerTexts()
  check('导入医学伦理学题库出现在列表首位', cards[0].includes('医学伦理'), cards[0].slice(0, 60))
  await page.screenshot({ path: 'screenshots/14-imported.png' })
  await page.locator('.bank-screen-body input[type=file]').setInputFiles(zipPath)
  await page.waitForSelector('.dialog-card')
  await page.waitForTimeout(300)
  check('重复导入弹出覆盖/跳过', (await page.locator('.dialog-title').textContent())?.includes('题库已存在'))
  await page.screenshot({ path: 'screenshots/15-duplicate-dialog.png' })
  await page.locator('.dialog-actions').getByRole('button', { name: '跳过' }).click()
  await page.waitForTimeout(350)
  check('跳过重复导入后仍为 2 个题库', (await page.locator('.bank-card').count()) === 2)
} else {
  console.log('skip import: zip missing')
}

// ---- 错题本 & 收藏 Tab ----
await page.locator('.glass-tab').nth(1).click()
await page.waitForTimeout(750)
const wrongText = await page.locator('.tab-pane').nth(1).innerText()
check(
  '错题本有考试错题分组',
  wrongText.includes('马原示例题库') && wrongText.includes('重练'),
  wrongText.slice(0, 120),
)
await page.screenshot({ path: 'screenshots/16-wrong-tab.png' })

await page.locator('.glass-tab').nth(2).click()
await page.waitForTimeout(750)
const favText = await page.locator('.tab-pane').nth(2).innerText()
check(
  '收藏页显示收藏的题',
  favText.includes('马原示例题库') && favText.includes('背题模式查看'),
  favText.slice(0, 120),
)
await page.screenshot({ path: 'screenshots/17-fav-tab.png' })

await page.locator('.glass-tab').nth(3).click()
await page.waitForTimeout(750)
await page.screenshot({ path: 'screenshots/18-mine-tab.png' })
const mineText = await page.locator('.tab-pane').nth(3).innerText()
check('我的页显示离线已就绪', mineText.includes('离线缓存已就绪'), mineText.slice(0, 160))

// ---- 备份下载 ----
const downloadPromise = page.waitForEvent('download', { timeout: 10000 })
await page.getByRole('button', { name: '备份答题数据（JSON）' }).click()
const download = await downloadPromise
check('备份下载文件名', download.suggestedFilename() === 'BlueGeneLocal_备份.json', download.suggestedFilename())
const backupPath = resolve('screenshots', 'backup.json')
await download.saveAs(backupPath)

// 回题库 Tab 后离线重载
await page.locator('.glass-tab').nth(0).click()
await page.waitForTimeout(750)
const bankCountBefore = await page.locator('.bank-card').count()
await context.setOffline(true)
await page.reload({ waitUntil: 'domcontentloaded' })
await page.waitForSelector('.bank-card', { timeout: 15000 })
await page.waitForTimeout(750)
const offlineCards = await page.locator('.bank-card').count()
check(
  '断网后重载仍可用且题库数量一致',
  offlineCards === bankCountBefore,
  `before=${bankCountBefore}, offline=${offlineCards}`,
)
const offlineTitle = (await page.locator('.bank-screen-body').locator('..').locator('.app-bar-title h1').textContent())?.trim()
check('断网重载后回到题库页', offlineTitle === '题库', `got ${offlineTitle}`)
await page.screenshot({ path: 'screenshots/19-offline-home.png' })
// 离线进入题库详情
await page.locator('.bank-card').first().click()
await page.waitForSelector('.bank-detail-actions')
await page.waitForTimeout(500)
const detailTitle = await page.locator('.overlay-page .app-bar-title h1').textContent()
check('离线状态仍能打开题库详情', detailTitle?.trim() === '医学伦理学学习通题库', `got ${detailTitle}`)
// 离线进入练习答题
await page.locator('.bank-detail-actions').getByRole('button', { name: /^顺序练习/ }).click()
await page.waitForSelector('.quiz-slide .quiz-stem')
await page.waitForTimeout(500)
const offlineQuizTitle = (await quizTitle().textContent())?.trim()
check('离线状态仍能进入答题页', Boolean(offlineQuizTitle?.includes('· 单选')), `got ${offlineQuizTitle}`)
await page.screenshot({ path: 'screenshots/20-offline-quiz.png' })
await context.setOffline(false)

console.log('\nErrors:', JSON.stringify(errors, null, 2))
const failed = results.filter((r) => !r.ok)
console.log(`\nTOTAL ${results.length}, PASS ${results.length - failed.length}, FAIL ${failed.length}`)
if (failed.length) console.log(JSON.stringify(failed, null, 2))
await browser.close()
process.exit(failed.length || errors.length ? 1 : 0)