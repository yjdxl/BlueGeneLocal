import { reactive, toRaw } from 'vue'
import type {
  AnswerRecordRow,
  BackupData,
  BackupMark,
  BackupRecord,
  BackupWrong,
  BankRow,
  ImportResult,
  MarkRow,
  QuestionRow,
  SavedAnswer,
  WrongRow,
} from '../types'
import * as db from './db'
import { BankZipError, parseBankZip } from './importer'
import { buildSampleQuestions, SAMPLE_MANIFEST } from './sample'
import {
  positionMapOfPermutation,
  remapLetters,
  relocateUserAnswer,
  shuffledPermutation,
} from './logic'

export interface ToastItem {
  id: number
  message: string
}

export interface AppState {
  ready: boolean
  bootError: string
  offlineReady: boolean
  isDev: boolean
  offlineSupported: boolean
  banks: BankRow[]
  questions: QuestionRow[]
  records: AnswerRecordRow[]
  wrongs: WrongRow[]
  favorites: MarkRow[]
  slashes: MarkRow[]
  toasts: ToastItem[]
}

export const state = reactive<AppState>({
  ready: false,
  bootError: '',
  offlineReady: false,
  isDev: Boolean(import.meta.env.DEV),
  offlineSupported: typeof navigator !== 'undefined' && 'serviceWorker' in navigator,
  banks: [],
  questions: [],
  records: [],
  wrongs: [],
  favorites: [],
  slashes: [],
  toasts: [],
})

let initialized = false
let toastSeq = 0
let persistenceRequested = false

export function showToast(message: string, duration = 2600): void {
  const id = ++toastSeq
  state.toasts.push({ id, message })
  window.setTimeout(() => {
    const index = state.toasts.findIndex((toast) => toast.id === id)
    if (index >= 0) state.toasts.splice(index, 1)
  }, duration)
}

export function dismissToast(id: number): void {
  const index = state.toasts.findIndex((toast) => toast.id === id)
  if (index >= 0) state.toasts.splice(index, 1)
}

function sortBanks(): void {
  state.banks.sort((a, b) => b.importedAt - a.importedAt)
}

function questionsOfBankSorted(bankKey: string): QuestionRow[] {
  return state.questions
    .filter((question) => question.bankKey === bankKey)
    .sort((a, b) => a.seq - b.seq)
}

export function getBank(bankKey: string): BankRow | undefined {
  return state.banks.find((bank) => bank.bankKey === bankKey)
}

export function getQuestions(bankKey: string): QuestionRow[] {
  return questionsOfBankSorted(bankKey)
}

export function answeredCount(bankKey: string): number {
  const ids = new Set<string>()
  for (const record of state.records) {
    if (record.bankKey === bankKey) ids.add(record.qid)
  }
  return ids.size
}

export function getFavoriteIds(bankKey: string): Set<string> {
  return new Set(state.favorites.filter((item) => item.bankKey === bankKey).map((item) => item.qid))
}

export function getSlashedIds(bankKey: string): Set<string> {
  return new Set(state.slashes.filter((item) => item.bankKey === bankKey).map((item) => item.qid))
}

export function getSlashes(bankKey: string): MarkRow[] {
  return state.slashes
    .filter((item) => item.bankKey === bankKey)
    .sort((a, b) => a.ts - b.ts || a.qid.localeCompare(b.qid))
}

export function getActiveWrongIds(bankKey: string): Set<string> {
  return new Set(
    state.wrongs
      .filter((item) => item.bankKey === bankKey && !item.resolved && item.correctStreak < 1)
      .map((item) => item.qid),
  )
}

export function getActiveWrongs(): WrongRow[] {
  return state.wrongs
    .filter((item) => !item.resolved && item.correctStreak < 1)
    .sort((a, b) => b.lastTs - a.lastTs)
}

export function getFavoritesSorted(): MarkRow[] {
  return state.favorites.slice().sort((a, b) => b.ts - a.ts)
}

export function latestAnswers(bankKey: string, mode: string): Map<string, SavedAnswer> {
  const rows = state.records
    .filter((record) => record.bankKey === bankKey && record.mode === mode)
    .sort((a, b) => b.ts - a.ts || (b.id ?? 0) - (a.id ?? 0))
  const result = new Map<string, SavedAnswer>()
  for (const record of rows) {
    if (!result.has(record.qid)) {
      result.set(record.qid, {
        selected: [...record.userAnswer],
        isCorrect: record.isCorrect,
      })
    }
  }
  return result
}

export async function requestPersistence(): Promise<void> {
  if (persistenceRequested) return
  persistenceRequested = true
  try {
    if (typeof navigator !== 'undefined' && navigator.storage?.persist) {
      await navigator.storage.persist()
    }
  } catch {
    // 部分浏览器不支持或拒绝持久化申请，不影响使用。
  }
}

function updateWrongInMemory(next: WrongRow): void {
  const index = state.wrongs.findIndex(
    (item) => item.bankKey === next.bankKey && item.qid === next.qid,
  )
  if (index >= 0) state.wrongs.splice(index, 1, next)
  else state.wrongs.push(next)
}

/**
 * 冷启动全局选项乱序：每个选项数 ≥ 2 的题目都得到与当前顺序不同的新排列，
 * 正确答案与历史作答记录同步映射；写入 IndexedDB 后再允许界面读取数据。
 */
export async function shuffleAllOnColdStart(random: () => number = Math.random): Promise<number> {
  const changedQuestions: QuestionRow[] = []
  const mapByQuestion = new Map<string, number[]>()
  const recordKey = (bankKey: string, qid: string) => `${bankKey}\u0000${qid}`

  for (const question of state.questions) {
    if (question.options.length < 2) continue
    const oldOptions = question.options.slice()
    const oldAnswer = question.answer.slice()
    const perm = shuffledPermutation(oldOptions.length, random)
    const newPosOfOld = positionMapOfPermutation(perm)
    question.options = perm.map((oldIndex) => oldOptions[oldIndex])
    question.answer = remapLetters(oldAnswer, newPosOfOld)
    mapByQuestion.set(recordKey(question.bankKey, question.qid), newPosOfOld)
    changedQuestions.push(question)
  }

  const changedRecords: AnswerRecordRow[] = []
  for (const record of state.records) {
    const map = mapByQuestion.get(recordKey(record.bankKey, record.qid))
    if (!map) continue
    const next = remapLetters(record.userAnswer, map)
    if (next.join(',') !== record.userAnswer.join(',')) {
      record.userAnswer = next
      changedRecords.push(record)
    }
  }

  if (changedQuestions.length > 0 || changedRecords.length > 0) {
    await db.persistShuffle(changedQuestions.map((q) => toRaw(q)), changedRecords.map((r) => toRaw(r)))
  }
  return changedQuestions.length
}

export async function initStore(): Promise<void> {
  if (initialized) return
  initialized = true
  try {
    const snapshot = await db.loadSnapshot()
    state.banks = snapshot.banks
    state.questions = snapshot.questions
    state.records = snapshot.records
    state.wrongs = snapshot.wrongs
    state.favorites = snapshot.favorites
    state.slashes = snapshot.slashes
    sortBanks()

    const seededRow = snapshot.meta.find((row) => row.key === 'seeded')
    const seeded = seededRow?.value === true
    if (!seeded) {
      if (state.banks.length === 0) {
        const bank: BankRow = {
          bankKey: SAMPLE_MANIFEST.id,
          name: SAMPLE_MANIFEST.name,
          description: SAMPLE_MANIFEST.description ?? '',
          version: SAMPLE_MANIFEST.version ?? 1,
          author: SAMPLE_MANIFEST.author ?? '',
          questionCount: 20,
          importedAt: Date.now(),
          lastIndex: -1,
        }
        const questions = buildSampleQuestions()
        await db.putBankWithQuestions(bank, questions, bank.bankKey)
        state.banks.push(bank)
        state.questions.push(...questions)
        sortBanks()
      }
      await db.setMeta('seeded', true)
    }

    await shuffleAllOnColdStart()
  } catch (error) {
    console.error('[BlueGeneLocal] 初始化失败', error)
    state.bootError = error instanceof Error ? error.message : '本地数据库初始化失败'
  }
}

export async function importZipFile(file: Blob, overwrite = false): Promise<ImportResult> {
  try {
    const buffer = await file.arrayBuffer()
    const parsed = parseBankZip(new Uint8Array(buffer))
    const { manifest, questions } = parsed
    const existing = getBank(manifest.id)
    if (existing && !overwrite) {
      return { kind: 'duplicate', name: manifest.name }
    }

    const bank: BankRow = {
      bankKey: manifest.id,
      name: manifest.name,
      description: manifest.description,
      version: manifest.version,
      author: manifest.author,
      questionCount: questions.length,
      importedAt: Date.now(),
      lastIndex: existing ? existing.lastIndex : -1,
    }

    await db.putBankWithQuestions(bank, questions, manifest.id)

    state.banks = state.banks.filter((item) => item.bankKey !== manifest.id)
    state.banks.unshift(bank)
    sortBanks()
    state.questions = state.questions.filter((item) => item.bankKey !== manifest.id)
    state.questions.push(...questions)
    void requestPersistence()
    return { kind: 'success', name: manifest.name, count: questions.length }
  } catch (error) {
    if (error instanceof BankZipError) return { kind: 'error', message: error.message }
    return {
      kind: 'error',
      message: `导入失败：${error instanceof Error ? error.message : '未知错误'}`,
    }
  }
}

export async function deleteBank(bankKey: string): Promise<void> {
  await db.deleteBankRows(bankKey)
  state.banks = state.banks.filter((bank) => bank.bankKey !== bankKey)
  state.questions = state.questions.filter((question) => question.bankKey !== bankKey)
}

export async function saveLastIndex(bankKey: string, seq: number): Promise<void> {
  const bank = getBank(bankKey)
  if (!bank || bank.lastIndex === seq) return
  bank.lastIndex = seq
  await db.putBank({ ...bank })
}

export async function recordAnswer(
  bankKey: string,
  qid: string,
  mode: string,
  isCorrect: boolean,
  userAnswer: string[],
): Promise<void> {
  const now = Date.now()
  const record: AnswerRecordRow = {
    bankKey,
    qid,
    mode,
    isCorrect,
    userAnswer: [...userAnswer],
    ts: now,
  }
  const id = await db.addRecord(record)
  record.id = id
  state.records.push(record)

  const old = state.wrongs.find((item) => item.bankKey === bankKey && item.qid === qid)
  if (!isCorrect) {
    const next: WrongRow = {
      bankKey,
      qid,
      wrongCount: (old?.wrongCount ?? 0) + 1,
      correctStreak: 0,
      resolved: false,
      lastTs: now,
    }
    await db.putWrong(next)
    updateWrongInMemory(next)
  } else if (old && !old.resolved) {
    const next: WrongRow = {
      ...old,
      correctStreak: old.correctStreak + 1,
      resolved: true,
      lastTs: now,
    }
    await db.putWrong(next)
    updateWrongInMemory(next)
  }
}

export async function toggleFavorite(bankKey: string, qid: string): Promise<boolean> {
  const index = state.favorites.findIndex((item) => item.bankKey === bankKey && item.qid === qid)
  if (index >= 0) {
    await db.deleteFavorite(bankKey, qid)
    state.favorites.splice(index, 1)
    return false
  }
  const mark: MarkRow = { bankKey, qid, ts: Date.now() }
  await db.putFavorite(mark)
  state.favorites.push(mark)
  return true
}

export async function toggleSlash(bankKey: string, qid: string): Promise<boolean> {
  const index = state.slashes.findIndex((item) => item.bankKey === bankKey && item.qid === qid)
  if (index >= 0) {
    await db.deleteSlash(bankKey, qid)
    state.slashes.splice(index, 1)
    return false
  }
  const mark: MarkRow = { bankKey, qid, ts: Date.now() }
  await db.putSlash(mark)
  state.slashes.push(mark)
  return true
}

export async function unslash(bankKey: string, qid: string): Promise<void> {
  const index = state.slashes.findIndex((item) => item.bankKey === bankKey && item.qid === qid)
  if (index < 0) return
  await db.deleteSlash(bankKey, qid)
  state.slashes.splice(index, 1)
}

export async function clearRecords(): Promise<void> {
  const nextBanks = state.banks.map((bank) => ({ ...bank, lastIndex: -1 }))
  await db.clearRecordsAndResetProgress(nextBanks)
  state.banks = nextBanks
  sortBanks()
  state.records = []
  state.wrongs = []
}

function buildBackup(): BackupData {
  const questionMap = new Map<string, QuestionRow>()
  for (const question of state.questions) {
    questionMap.set(`${question.bankKey}\u0000${question.qid}`, question)
  }
  const records: BackupRecord[] = state.records.map((record) => {
    const question = questionMap.get(`${record.bankKey}\u0000${record.qid}`)
    const options = question?.options ?? []
    const texts = record.userAnswer.map((raw) => {
      const index = raw.trim().toUpperCase().charCodeAt(0) - 65
      return index >= 0 && index < options.length ? options[index] : null
    })
    const selectedTexts =
      record.userAnswer.length > 0 && texts.every((text): text is string => text !== null)
        ? texts
        : []
    return {
      bankKey: record.bankKey,
      qid: record.qid,
      mode: record.mode,
      isCorrect: record.isCorrect,
      userAnswerJson: JSON.stringify(record.userAnswer),
      ts: record.ts,
      selectedTexts,
    }
  })
  const wrongs: BackupWrong[] = state.wrongs.map((item) => ({ ...item }))
  const favorites: BackupMark[] = state.favorites.map((item) => ({ ...item }))
  const slashed: BackupMark[] = state.slashes.map((item) => ({ ...item }))
  const progress: Record<string, number> = {}
  for (const bank of state.banks) progress[bank.bankKey] = bank.lastIndex
  return {
    app: 'BlueGeneLocal',
    version: 1,
    exportedAt: Date.now(),
    records,
    wrongs,
    favorites,
    slashed,
    progress,
  }
}

export function exportBackupJson(): { text: string; count: number } {
  const data = buildBackup()
  return { text: JSON.stringify(data, null, 2), count: data.records?.length ?? 0 }
}

function coerceMark(raw: unknown): MarkRow | null {
  if (typeof raw !== 'object' || raw === null) return null
  const item = raw as Record<string, unknown>
  if (typeof item.bankKey !== 'string' || typeof item.qid !== 'string') return null
  return {
    bankKey: item.bankKey,
    qid: item.qid,
    ts: typeof item.ts === 'number' ? item.ts : 0,
  }
}

export async function importBackupJson(text: string): Promise<number> {
  let parsed: unknown
  try {
    parsed = JSON.parse(text.replace(/^\uFEFF/, ''))
  } catch {
    throw new Error('备份文件不是合法的 JSON')
  }
  if (typeof parsed !== 'object' || parsed === null || Array.isArray(parsed)) {
    throw new Error('备份文件格式不正确')
  }
  const data = parsed as BackupData
  if (data.app && data.app !== 'BlueGeneLocal') {
    throw new Error('不是 BlueGeneLocal 的备份文件')
  }

  const questionMap = new Map<string, QuestionRow>()
  for (const question of state.questions) {
    questionMap.set(`${question.bankKey}\u0000${question.qid}`, question)
  }

  const rawRecords = Array.isArray(data.records) ? data.records : []
  const records: AnswerRecordRow[] = rawRecords.map((raw, index) => {
    if (typeof raw !== 'object' || raw === null) throw new Error(`第 ${index + 1} 条答题记录格式不正确`)
    const item = raw as BackupRecord
    if (typeof item.bankKey !== 'string' || typeof item.qid !== 'string') {
      throw new Error(`第 ${index + 1} 条答题记录格式不正确`)
    }
    let letters: string[]
    try {
      const decoded = JSON.parse(item.userAnswerJson || '[]')
      if (!Array.isArray(decoded)) throw new Error('not array')
      letters = decoded.map((letter) => String(letter))
    } catch {
      throw new Error(`第 ${index + 1} 条答题记录的用户答案格式不正确`)
    }
    const question = questionMap.get(`${item.bankKey}\u0000${item.qid}`)
    const relocated = relocateUserAnswer(
      Array.isArray(item.selectedTexts) ? item.selectedTexts : undefined,
      letters,
      question?.options,
    )
    return {
      bankKey: item.bankKey,
      qid: item.qid,
      mode: typeof item.mode === 'string' ? item.mode : 'practice',
      isCorrect: Boolean(item.isCorrect),
      userAnswer: relocated,
      ts: typeof item.ts === 'number' ? item.ts : 0,
    }
  })

  const rawWrongs = Array.isArray(data.wrongs) ? data.wrongs : []
  const wrongs: WrongRow[] = rawWrongs
    .filter(
      (item): item is BackupWrong =>
        typeof item === 'object' && item !== null && typeof item.bankKey === 'string' && typeof item.qid === 'string',
    )
    .map((item) => ({
      bankKey: item.bankKey,
      qid: item.qid,
      wrongCount: typeof item.wrongCount === 'number' ? item.wrongCount : 0,
      correctStreak: typeof item.correctStreak === 'number' ? item.correctStreak : 0,
      resolved: Boolean(item.resolved),
      lastTs: typeof item.lastTs === 'number' ? item.lastTs : 0,
    }))

  const favorites = (Array.isArray(data.favorites) ? data.favorites : [])
    .map(coerceMark)
    .filter((item): item is MarkRow => item !== null)
  const slashes = (Array.isArray(data.slashed) ? data.slashed : [])
    .map(coerceMark)
    .filter((item): item is MarkRow => item !== null)

  const progress = data.progress && typeof data.progress === 'object' ? data.progress : {}
  const nextBanks = state.banks.map((bank) => {
    const value = progress[bank.bankKey]
    return typeof value === 'number' && Number.isFinite(value)
      ? { ...bank, lastIndex: Math.trunc(value) }
      : bank
  })

  await db.replaceBackupRows({ records, wrongs, favorites, slashes, banks: nextBanks })
  const snapshot = await db.loadSnapshot()
  state.banks = snapshot.banks
  sortBanks()
  state.records = snapshot.records
  state.wrongs = snapshot.wrongs
  state.favorites = snapshot.favorites
  state.slashes = snapshot.slashes
  void requestPersistence()
  return records.length
}