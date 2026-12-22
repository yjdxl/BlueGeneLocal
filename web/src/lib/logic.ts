import type { QuestionType } from '../types'

export function normalizeType(raw: unknown): QuestionType {
  return typeof raw === 'string' && raw.trim().toUpperCase() === 'MULTIPLE'
    ? 'MULTIPLE'
    : 'SINGLE'
}

export function optionLetters(count: number): string[] {
  return Array.from({ length: count }, (_, index) => String.fromCharCode(65 + index))
}

export function normalizeLetters(letters: readonly string[]): string[] {
  return letters.map((letter) => letter.trim().toUpperCase()).sort()
}

/** 与 Android Judge.judgeOptions 完全一致：选项集合完全相等才得分。 */
export function judgeOptions(
  _type: QuestionType,
  user: readonly string[],
  answer: readonly string[],
): boolean {
  const expect = normalizeLetters(answer)
  const actual = normalizeLetters(user)
  if (expect.length !== actual.length) return false
  return expect.every((letter, index) => letter === actual[index])
}

function letterIndex(raw: string): number {
  const normalized = raw.trim().toUpperCase()
  return normalized.length === 1 ? normalized.charCodeAt(0) - 65 : -1
}

/** 按“旧选项下标 → 新选项下标”的映射重写字母，越界字母原样保留。 */
export function remapLetters(letters: readonly string[], newPosOfOld: readonly number[]): string[] {
  const result = new Set<string>()
  for (const raw of letters) {
    const oldIndex = letterIndex(raw)
    if (oldIndex >= 0 && oldIndex < newPosOfOld.length) {
      result.add(String.fromCharCode(65 + newPosOfOld[oldIndex]))
    } else {
      result.add(raw)
    }
  }
  return [...result].sort()
}

/** 生成一个与当前顺序不同的随机排列；选项少于 2 个时保持原顺序。 */
export function shuffledPermutation(length: number, random: () => number = Math.random): number[] {
  const identity = Array.from({ length }, (_, index) => index)
  if (length < 2) return identity
  const perm = identity.slice()
  for (let attempt = 0; attempt < 64; attempt += 1) {
    for (let i = perm.length - 1; i > 0; i -= 1) {
      const j = Math.floor(random() * (i + 1))
      ;[perm[i], perm[j]] = [perm[j], perm[i]]
    }
    if (perm.some((value, index) => value !== index)) return perm
  }
  // 极端情况下（random 恒定）回退为确定性的错位排列，保证“一定不同”。
  return identity.map((value, index) => (index + 1) % length || (value + 1) % length)
}

/** 把旧选项顺序下的字母映射到新顺序：newPosOfOld[oldIndex] = newIndex。 */
export function positionMapOfPermutation(perm: readonly number[]): number[] {
  const newPosOfOld = new Array<number>(perm.length).fill(0)
  perm.forEach((oldIndex, newIndex) => {
    newPosOfOld[oldIndex] = newIndex
  })
  return newPosOfOld
}

/**
 * 备份里保存的是导出时的选项字母；若带有 selectedTexts，则按照选项文本重新定位到当前
 * （可能已经乱序）的选项位置，文本匹配失败时退回原始字母。与 Android relocateUserAnswer 一致。
 */
export function relocateUserAnswer(
  selectedTexts: readonly string[] | undefined,
  rawUserAnswer: readonly string[],
  options: readonly string[] | undefined,
): string[] {
  if (!selectedTexts || selectedTexts.length === 0 || !options || options.length === 0) {
    return rawUserAnswer.map((letter) => letter.trim().toUpperCase())
  }
  const used = new Array<boolean>(options.length).fill(false)
  const letters: string[] = []
  for (const text of selectedTexts) {
    const index = options.findIndex((option, candidate) => !used[candidate] && option === text)
    if (index < 0) return rawUserAnswer.map((letter) => letter.trim().toUpperCase())
    used[index] = true
    letters.push(String.fromCharCode(65 + index))
  }
  return letters.sort()
}

export function examScore(correct: number, total: number): number {
  return total > 0 ? Math.floor((correct * 100) / total) : 0
}

/** 与 Android ExamSetupDialog 的题量选项一致。 */
export function examCountOptions(total: number): number[] {
  const options: number[] = []
  for (const count of [20, 50, 100, -1]) {
    if (!options.includes(count) && (count === -1 || count < total)) options.push(count)
  }
  if (!options.includes(-1)) options.push(-1)
  return options
}