import { strFromU8, unzipSync } from 'fflate'
import type { BankManifest, QuestionRow } from '../types'
import { normalizeType } from './logic'

export class BankZipError extends Error {
  constructor(message: string) {
    super(message)
    this.name = 'BankZipError'
  }
}

export interface ParsedBank {
  manifest: Required<BankManifest>
  questions: QuestionRow[]
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function decodeJsonFile(bytes: Uint8Array, fileName: string): unknown {
  try {
    const text = strFromU8(bytes).replace(/^\uFEFF/, '')
    return JSON.parse(text)
  } catch {
    throw new BankZipError(`导入失败：${fileName} 不是合法的 JSON`)
  }
}

function asString(value: unknown, fallback = ''): string {
  return typeof value === 'string' ? value : fallback
}

function asStringArray(value: unknown): string[] {
  if (!Array.isArray(value)) return []
  return value.filter((item): item is string => typeof item === 'string')
}

/**
 * 解析题库 ZIP：只读取根目录 manifest.json 与 questions.json，不向磁盘解压任何内容。
 * 校验规则对齐 Android BankRepository.importZip。
 */
export function parseBankZip(data: Uint8Array): ParsedBank {
  if (data.byteLength === 0) throw new BankZipError('导入失败：文件为空')

  let files: Record<string, Uint8Array>
  try {
    files = unzipSync(data, {
      filter: (file) => file.name === 'manifest.json' || file.name === 'questions.json',
    })
  } catch (error) {
    throw new BankZipError(`导入失败：${error instanceof Error ? error.message : '无法解析 ZIP 文件'}`)
  }

  const manifestBytes = files['manifest.json']
  const questionsBytes = files['questions.json']
  if (!manifestBytes || !questionsBytes) {
    throw new BankZipError('ZIP 中缺少 manifest.json 或 questions.json')
  }

  const manifestRaw = decodeJsonFile(manifestBytes, 'manifest.json')
  const questionsRaw = decodeJsonFile(questionsBytes, 'questions.json')

  if (!isRecord(manifestRaw)) throw new BankZipError('导入失败：manifest.json 格式不正确')
  const id = manifestRaw.id
  const name = manifestRaw.name
  if (typeof id !== 'string' || id.trim() === '' || typeof name !== 'string' || name.trim() === '') {
    throw new BankZipError('导入失败：manifest.json 缺少题库 id 或 name')
  }
  const manifest: Required<BankManifest> = {
    id,
    name,
    version: typeof manifestRaw.version === 'number' && Number.isFinite(manifestRaw.version)
      ? Math.trunc(manifestRaw.version)
      : 1,
    description: asString(manifestRaw.description),
    author: asString(manifestRaw.author),
  }

  if (!Array.isArray(questionsRaw)) {
    throw new BankZipError('导入失败：questions.json 格式不正确')
  }
  if (questionsRaw.length === 0) throw new BankZipError('questions.json 中没有题目')

  const questions: QuestionRow[] = questionsRaw.map((raw, seq) => {
    if (!isRecord(raw)) throw new BankZipError(`导入失败：第 ${seq + 1} 题格式不正确`)
    if (typeof raw.id !== 'string' || typeof raw.stem !== 'string' || typeof raw.type !== 'string') {
      throw new BankZipError(`导入失败：第 ${seq + 1} 题缺少 id、type 或 stem`)
    }
    return {
      bankKey: id,
      qid: raw.id,
      seq,
      type: normalizeType(raw.type),
      stem: raw.stem,
      options: asStringArray(raw.options),
      answer: asStringArray(raw.answer),
      analysis: asString(raw.analysis),
    }
  })

  return { manifest, questions }
}