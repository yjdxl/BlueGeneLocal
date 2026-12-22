import { openDB, type DBSchema, type IDBPDatabase } from 'idb'
import type {
  AnswerRecordRow,
  BankRow,
  MarkRow,
  QuestionRow,
  WrongRow,
} from '../types'

interface MetaRow {
  key: string
  value: unknown
}

interface BlueGeneDB extends DBSchema {
  banks: {
    key: string
    value: BankRow
  }
  questions: {
    key: [string, number]
    value: QuestionRow
    indexes: { byBank: string }
  }
  records: {
    key: number
    value: AnswerRecordRow
    indexes: { byBank: string; byBankMode: [string, string] }
  }
  wrongs: {
    key: [string, string]
    value: WrongRow
    indexes: { byLastTs: number }
  }
  favorites: {
    key: [string, string]
    value: MarkRow
  }
  slashes: {
    key: [string, string]
    value: MarkRow
  }
  meta: {
    key: string
    value: MetaRow
  }
}

export interface DbSnapshot {
  banks: BankRow[]
  questions: QuestionRow[]
  records: AnswerRecordRow[]
  wrongs: WrongRow[]
  favorites: MarkRow[]
  slashes: MarkRow[]
  meta: MetaRow[]
}

const DB_NAME = 'bluegenelocal-web'
const DB_VERSION = 1

let dbPromise: Promise<IDBPDatabase<BlueGeneDB>> | null = null

export function getDb(): Promise<IDBPDatabase<BlueGeneDB>> {
  if (!dbPromise) {
    dbPromise = openDB<BlueGeneDB>(DB_NAME, DB_VERSION, {
      upgrade(db) {
        db.createObjectStore('banks', { keyPath: 'bankKey' })

        const questions = db.createObjectStore('questions', { keyPath: ['bankKey', 'seq'] })
        questions.createIndex('byBank', 'bankKey')

        const records = db.createObjectStore('records', { keyPath: 'id', autoIncrement: true })
        records.createIndex('byBank', 'bankKey')
        records.createIndex('byBankMode', ['bankKey', 'mode'])

        const wrongs = db.createObjectStore('wrongs', { keyPath: ['bankKey', 'qid'] })
        wrongs.createIndex('byLastTs', 'lastTs')

        db.createObjectStore('favorites', { keyPath: ['bankKey', 'qid'] })
        db.createObjectStore('slashes', { keyPath: ['bankKey', 'qid'] })
        db.createObjectStore('meta', { keyPath: 'key' })
      },
    })
  }
  return dbPromise
}

export async function loadSnapshot(): Promise<DbSnapshot> {
  const db = await getDb()
  const tx = db.transaction(['banks', 'questions', 'records', 'wrongs', 'favorites', 'slashes', 'meta'], 'readonly')
  const [banks, questions, records, wrongs, favorites, slashes, meta] = await Promise.all([
    tx.objectStore('banks').getAll(),
    tx.objectStore('questions').getAll(),
    tx.objectStore('records').getAll(),
    tx.objectStore('wrongs').getAll(),
    tx.objectStore('favorites').getAll(),
    tx.objectStore('slashes').getAll(),
    tx.objectStore('meta').getAll(),
  ])
  await tx.done
  return { banks, questions, records, wrongs, favorites, slashes, meta }
}

export async function getMeta(key: string): Promise<unknown> {
  const db = await getDb()
  const row = await db.get('meta', key)
  return row?.value
}

export async function setMeta(key: string, value: unknown): Promise<void> {
  const db = await getDb()
  await db.put('meta', { key, value })
}

export async function putBank(bank: BankRow): Promise<void> {
  const db = await getDb()
  await db.put('banks', bank)
}

export async function putBankWithQuestions(
  bank: BankRow,
  questions: QuestionRow[],
  replaceBankKey: string,
): Promise<void> {
  const db = await getDb()
  const tx = db.transaction(['banks', 'questions'], 'readwrite')
  const qStore = tx.objectStore('questions')
  await qStore.delete(IDBKeyRange.bound([replaceBankKey, -Infinity], [replaceBankKey, Infinity]))
  await tx.objectStore('banks').put(bank)
  for (const question of questions) {
    await qStore.put(question)
  }
  await tx.done
}

export async function deleteBankRows(bankKey: string): Promise<void> {
  const db = await getDb()
  const tx = db.transaction(['banks', 'questions'], 'readwrite')
  await tx.objectStore('banks').delete(bankKey)
  await tx.objectStore('questions').delete(
    IDBKeyRange.bound([bankKey, -Infinity], [bankKey, Infinity]),
  )
  await tx.done
}

export async function addRecord(record: AnswerRecordRow): Promise<number> {
  const db = await getDb()
  const key = await db.add('records', record)
  return Number(key)
}

export async function putRecord(record: AnswerRecordRow): Promise<void> {
  const db = await getDb()
  await db.put('records', record)
}

export async function putWrong(wrong: WrongRow): Promise<void> {
  const db = await getDb()
  await db.put('wrongs', wrong)
}

export async function putFavorite(mark: MarkRow): Promise<void> {
  const db = await getDb()
  await db.put('favorites', mark)
}

export async function deleteFavorite(bankKey: string, qid: string): Promise<void> {
  const db = await getDb()
  await db.delete('favorites', [bankKey, qid])
}

export async function putSlash(mark: MarkRow): Promise<void> {
  const db = await getDb()
  await db.put('slashes', mark)
}

export async function deleteSlash(bankKey: string, qid: string): Promise<void> {
  const db = await getDb()
  await db.delete('slashes', [bankKey, qid])
}

/** 冷启动选项乱序后，把更新过的题目与历史作答记录一次性写回。 */
export async function persistShuffle(
  questions: QuestionRow[],
  records: AnswerRecordRow[],
): Promise<void> {
  const db = await getDb()
  const tx = db.transaction(['questions', 'records'], 'readwrite')
  const qStore = tx.objectStore('questions')
  const rStore = tx.objectStore('records')
  for (const question of questions) await qStore.put(question)
  for (const record of records) await rStore.put(record)
  await tx.done
}

export async function clearRecordsAndResetProgress(banks: BankRow[]): Promise<void> {
  const db = await getDb()
  const tx = db.transaction(['records', 'wrongs', 'banks'], 'readwrite')
  await tx.objectStore('records').clear()
  await tx.objectStore('wrongs').clear()
  const bStore = tx.objectStore('banks')
  for (const bank of banks) await bStore.put(bank)
  await tx.done
}

export async function replaceBackupRows(params: {
  records: AnswerRecordRow[]
  wrongs: WrongRow[]
  favorites: MarkRow[]
  slashes: MarkRow[]
  banks: BankRow[]
}): Promise<void> {
  const db = await getDb()
  const tx = db.transaction(
    ['records', 'wrongs', 'favorites', 'slashes', 'banks'],
    'readwrite',
  )
  const rStore = tx.objectStore('records')
  const wStore = tx.objectStore('wrongs')
  const fStore = tx.objectStore('favorites')
  const sStore = tx.objectStore('slashes')
  const bStore = tx.objectStore('banks')

  await rStore.clear()
  await wStore.clear()
  await fStore.clear()
  await sStore.clear()
  for (const record of params.records) {
    const copy = { ...record }
    delete copy.id
    await rStore.add(copy)
  }
  for (const wrong of params.wrongs) await wStore.put(wrong)
  for (const favorite of params.favorites) await fStore.put(favorite)
  for (const slash of params.slashes) await sStore.put(slash)
  for (const bank of params.banks) await bStore.put(bank)
  await tx.done
}

/** 仅在测试或用户明确要求重置时使用。 */
export async function wipeDatabase(): Promise<void> {
  const db = await getDb()
  const stores = ['banks', 'questions', 'records', 'wrongs', 'favorites', 'slashes', 'meta'] as const
  const tx = db.transaction(stores, 'readwrite')
  for (const store of stores) await tx.objectStore(store).clear()
  await tx.done
}