export type QuestionType = 'SINGLE' | 'MULTIPLE'

export interface BankManifest {
  id: string
  name: string
  version?: number
  description?: string
  author?: string
}

export interface QuestionJson {
  id: string
  type: string
  stem: string
  options?: string[]
  answer?: string[]
  analysis?: string
}

export interface BankRow {
  bankKey: string
  name: string
  description: string
  version: number
  author: string
  questionCount: number
  importedAt: number
  /** 顺序练习记忆到的题目序号（seq），-1 表示未开始 */
  lastIndex: number
}

export interface QuestionRow {
  bankKey: string
  qid: string
  seq: number
  type: QuestionType
  stem: string
  options: string[]
  answer: string[]
  analysis: string
}

export interface AnswerRecordRow {
  id?: number
  bankKey: string
  qid: string
  /** practice / exam / wrong */
  mode: string
  isCorrect: boolean
  userAnswer: string[]
  ts: number
}

export interface WrongRow {
  bankKey: string
  qid: string
  wrongCount: number
  correctStreak: number
  resolved: boolean
  lastTs: number
}

export interface MarkRow {
  bankKey: string
  qid: string
  ts: number
}

export interface BackupRecord {
  bankKey: string
  qid: string
  mode: string
  isCorrect: boolean
  userAnswerJson: string
  ts: number
  selectedTexts?: string[]
}

export interface BackupWrong {
  bankKey: string
  qid: string
  wrongCount: number
  correctStreak: number
  resolved: boolean
  lastTs: number
}

export interface BackupMark {
  bankKey: string
  qid: string
  ts: number
}

export interface BackupData {
  app?: string
  version?: number
  exportedAt?: number
  records?: BackupRecord[]
  wrongs?: BackupWrong[]
  favorites?: BackupMark[]
  slashed?: BackupMark[]
  progress?: Record<string, number>
}

export type ExamOrder = 'random' | 'seq'
export type QuizMode = 'practice' | 'exam' | 'recite'
export type QuizSource = 'all' | 'wrong' | 'fav'

export interface QuizRouteParams {
  bankKey: string
  mode: QuizMode
  source: QuizSource
  count: number
  order: ExamOrder
  limit: number
}

export interface SavedAnswer {
  selected: string[]
  isCorrect: boolean
}

export interface ImportSuccess {
  kind: 'success'
  name: string
  count: number
}
export interface ImportDuplicate {
  kind: 'duplicate'
  name: string
}
export interface ImportError {
  kind: 'error'
  message: string
}
export type ImportResult = ImportSuccess | ImportDuplicate | ImportError