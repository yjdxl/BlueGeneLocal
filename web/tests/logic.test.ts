import { describe, expect, it } from 'vitest'
import {
  examCountOptions,
  examScore,
  judgeOptions,
  normalizeLetters,
  normalizeType,
  positionMapOfPermutation,
  relocateUserAnswer,
  remapLetters,
  shuffledPermutation,
} from '../src/lib/logic'

describe('logic', () => {
  it('normalizeType 只把 MULTIPLE 识别为多选', () => {
    expect(normalizeType('MULTIPLE')).toBe('MULTIPLE')
    expect(normalizeType(' multiple ')).toBe('MULTIPLE')
    expect(normalizeType('SINGLE')).toBe('SINGLE')
    expect(normalizeType(undefined)).toBe('SINGLE')
  })

  it('judgeOptions 要求选项集合完全相等', () => {
    expect(judgeOptions('MULTIPLE', ['b', 'a '], ['A', 'B'])).toBe(true)
    expect(judgeOptions('MULTIPLE', ['A'], ['A', 'B'])).toBe(false)
    expect(judgeOptions('SINGLE', [], ['A'])).toBe(false)
    expect(normalizeLetters(['c', 'a', 'a']).join('')).toBe('AAC')
  })

  it('shuffledPermutation 保证与当前顺序不同', () => {
    for (let i = 0; i < 200; i += 1) {
      const perm = shuffledPermutation(4)
      expect(perm.slice().sort().join('')).toBe('0123')
      expect(perm.some((value, index) => value !== index)).toBe(true)
    }
    expect(shuffledPermutation(1)).toEqual([0])
  })

  it('位置映射与字母重写一致', () => {
    // 旧 0→新 1，旧 1→新 0，旧 2→新 2
    const perm = [1, 0, 2]
    const map = positionMapOfPermutation(perm)
    expect(map).toEqual([1, 0, 2])
    expect(remapLetters(['A', 'C'], map)).toEqual(['B', 'C'])
    expect(remapLetters(['B'], map)).toEqual(['A'])
  })

  it('备份恢复可按选项文本重新定位', () => {
    const options = ['甲', '乙', '丙', '丁']
    expect(relocateUserAnswer(['乙', '丁'], ['A', 'B'], options)).toEqual(['B', 'D'])
    expect(relocateUserAnswer([], ['A'], options)).toEqual(['A'])
    expect(relocateUserAnswer(['不存在'], ['B'], options)).toEqual(['B'])
    expect(relocateUserAnswer(undefined, ['b'], options)).toEqual(['B'])
  })

  it('考试计分与题量选项', () => {
    expect(examScore(1, 3)).toBe(33)
    expect(examScore(0, 0)).toBe(0)
    expect(examCountOptions(20)).toEqual([-1])
    expect(examCountOptions(296)).toEqual([20, 50, 100, -1])
  })
})