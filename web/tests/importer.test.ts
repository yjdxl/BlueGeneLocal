import { describe, expect, it } from 'vitest'
import { strToU8, zipSync } from 'fflate'
import { BankZipError, parseBankZip } from '../src/lib/importer'

function makeZip(files: Record<string, string | Uint8Array>): Uint8Array {
  const entries: Record<string, Uint8Array> = {}
  for (const [name, content] of Object.entries(files)) {
    entries[name] = typeof content === 'string' ? strToU8(content) : content
  }
  return zipSync(entries)
}

const manifest = {
  id: 'demo',
  name: '示例题库',
  version: 2,
  description: '描述',
  author: '作者',
}

const questions = [
  {
    id: 'q1',
    type: 'SINGLE',
    stem: '单选题',
    options: ['甲', '乙'],
    answer: ['A'],
    analysis: '解析1',
  },
  {
    id: 'q2',
    type: 'MULTIPLE',
    stem: '多选题',
    options: ['甲', '乙', '丙'],
    answer: ['A', 'C'],
    analysis: '解析2',
  },
]

describe('parseBankZip', () => {
  it('解析根目录 manifest.json 与 questions.json', () => {
    const zip = makeZip({
      'manifest.json': JSON.stringify(manifest),
      'questions.json': JSON.stringify(questions),
      'docs/ignore.txt': 'ignored',
    })
    const parsed = parseBankZip(zip)
    expect(parsed.manifest).toEqual(manifest)
    expect(parsed.questions).toHaveLength(2)
    expect(parsed.questions[0]).toMatchObject({
      bankKey: 'demo',
      qid: 'q1',
      seq: 0,
      type: 'SINGLE',
      options: ['甲', '乙'],
      answer: ['A'],
    })
    expect(parsed.questions[1].type).toBe('MULTIPLE')
  })

  it('兼容 UTF-8 BOM 与缺省字段', () => {
    const zip = makeZip({
      'manifest.json': '\uFEFF' + JSON.stringify({ id: 'x', name: 'X' }),
      'questions.json': '\uFEFF' + JSON.stringify([{ id: 'a', type: 'single', stem: '题' }]),
    })
    const parsed = parseBankZip(zip)
    expect(parsed.manifest.version).toBe(1)
    expect(parsed.manifest.description).toBe('')
    expect(parsed.questions[0]).toMatchObject({ type: 'SINGLE', options: [], answer: [], analysis: '' })
  })

  it('缺失根目录文件时报错', () => {
    expect(() => parseBankZip(makeZip({ 'manifest.json': JSON.stringify(manifest) }))).toThrow(
      'ZIP 中缺少 manifest.json 或 questions.json',
    )
    expect(() =>
      parseBankZip(
        makeZip({
          'nested/manifest.json': JSON.stringify(manifest),
          'nested/questions.json': JSON.stringify(questions),
        }),
      ),
    ).toThrow('ZIP 中缺少 manifest.json 或 questions.json')
  })

  it('空题库、空文件与非法 JSON 均给出对应错误', () => {
    expect(() => parseBankZip(new Uint8Array())).toThrow('导入失败：文件为空')
    expect(() =>
      parseBankZip(makeZip({ 'manifest.json': JSON.stringify(manifest), 'questions.json': '[]' })),
    ).toThrow('questions.json 中没有题目')
    expect(() =>
      parseBankZip(makeZip({ 'manifest.json': '{bad', 'questions.json': '[]' })),
    ).toThrow('导入失败：manifest.json 不是合法的 JSON')
    expect(() =>
      parseBankZip(makeZip({ 'manifest.json': JSON.stringify(manifest), 'questions.json': '{}' })),
    ).toThrow('导入失败：questions.json 格式不正确')
    try {
      parseBankZip(new Uint8Array())
    } catch (error) {
      expect(error).toBeInstanceOf(BankZipError)
    }
  })

  it('题目缺少 id/type/stem 时报错', () => {
    const zip = makeZip({
      'manifest.json': JSON.stringify(manifest),
      'questions.json': JSON.stringify([{ id: 'q1', type: 'SINGLE' }]),
    })
    expect(() => parseBankZip(zip)).toThrow('导入失败：第 1 题缺少 id、type 或 stem')
  })
})