<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import AppBar from '../components/AppBar.vue'
import AnswerCard from '../components/AnswerCard.vue'
import AnswerSheetGrid from '../components/AnswerSheetGrid.vue'
import BottomSheet from '../components/BottomSheet.vue'
import ExamResultView from './ExamResultView.vue'
import Icon from '../components/Icon.vue'
import ModalDialog from '../components/ModalDialog.vue'
import OptionCard from '../components/OptionCard.vue'
import {
  getActiveWrongIds,
  getBank,
  getFavoriteIds,
  getQuestions,
  getSlashedIds,
  latestAnswers,
  recordAnswer,
  saveLastIndex,
  toggleFavorite,
  toggleSlash,
} from '../lib/store'
import { judgeOptions } from '../lib/logic'
import { goBack } from '../router'
import type { QuestionRow, QuizRouteParams } from '../types'

const props = defineProps<{ params: QuizRouteParams }>()
const p = props.params

const loading = ref(true)
const questions = ref<QuestionRow[]>([])
const index = ref(0)
const selected = reactive(new Map<string, string[]>())
const judged = reactive(new Set<string>())
const results = reactive(new Map<string, boolean>())
const favorites = reactive(new Set<string>())
const finished = ref(false)
const review = ref(false)
const remainingSec = ref(-1)
const usedSec = ref(0)
const showSheet = ref(false)
const showSubmit = ref(false)
const submitting = ref(false)

const pagerEl = ref<HTMLElement | null>(null)
const dragX = ref(0)
const dragging = ref(false)
const reciting = computed(() => p.mode === 'recite')
const isExam = computed(() => p.mode === 'exam')

const currentQuestion = computed<QuestionRow | null>(() => questions.value[index.value] ?? null)
const hasAnyQuestion = computed(() => questions.value.length > 0)
const title = computed(() => {
  const q = currentQuestion.value
  if (!q) return '刷题'
  return `${index.value + 1}/${questions.value.length} · ${q.type === 'SINGLE' ? '单选' : '多选'}`
})
const subtitle = computed(() => {
  if (review.value) return '错题复习'
  if (isExam.value && remainingSec.value >= 0) {
    return `考试 · 剩余 ${Math.floor(remainingSec.value / 60)}:${String(remainingSec.value % 60).padStart(2, '0')}`
  }
  if (isExam.value) return '考试模式 · 交卷后统一判分'
  if (reciting.value) return '背题模式'
  return '练习模式'
})
const progressPct = computed(() => {
  if (questions.value.length === 0) return 0
  return ((index.value + 1) / questions.value.length) * 100
})
const showConfirm = computed(() => {
  const q = currentQuestion.value
  return Boolean(
    q &&
      p.mode === 'practice' &&
      q.type === 'MULTIPLE' &&
      !judged.has(q.qid) &&
      !reciting.value,
  )
})
const hasSelectionForCurrent = computed(() => {
  const q = currentQuestion.value
  return Boolean(q && (selected.get(q.qid)?.length ?? 0) > 0)
})
const sheetStatuses = computed(() => questions.value.map((q) => statusOf(q)))
const answeredInSession = computed(
  () => questions.value.filter((q) => (selected.get(q.qid)?.length ?? 0) > 0).length,
)

const trackStyle = computed(() => ({
  transform: `translate3d(calc(${-index.value * 100}% + ${dragX.value}px), 0, 0)`,
  transition: dragging.value ? 'none' : 'transform 460ms cubic-bezier(0.2, 1.05, 0.3, 1)',
}))

function recordMode(): string {
  if (p.mode === 'exam') return 'exam'
  if (p.source === 'wrong') return 'wrong'
  return 'practice'
}

function shuffle<T>(items: T[]): T[] {
  const list = items.slice()
  for (let i = list.length - 1; i > 0; i -= 1) {
    const j = Math.floor(Math.random() * (i + 1))
    ;[list[i], list[j]] = [list[j], list[i]]
  }
  return list
}

// ---------- 计时器 ----------
let timerId: number | null = null
let examStartedAt = 0
let deadline = 0

function tickTimer(): void {
  if (p.mode !== 'exam' || finished.value || review.value) return
  const now = Date.now()
  usedSec.value = Math.floor((now - examStartedAt) / 1000)
  if (p.limit > 0 && deadline > 0) {
    const remain = Math.max(0, Math.ceil((deadline - now) / 1000))
    remainingSec.value = remain
    if (remain <= 0 && !finished.value && !submitting.value) {
      void submitExam()
    }
  }
}

function startTimer(): void {
  examStartedAt = Date.now()
  usedSec.value = 0
  if (p.limit > 0) {
    deadline = examStartedAt + p.limit * 60 * 1000
    remainingSec.value = p.limit * 60
  } else {
    deadline = 0
    remainingSec.value = -1
  }
  tickTimer()
  timerId = window.setInterval(tickTimer, 250)
  document.addEventListener('visibilitychange', tickTimer)
}

function stopTimer(): void {
  if (timerId !== null) {
    window.clearInterval(timerId)
    timerId = null
  }
  document.removeEventListener('visibilitychange', tickTimer)
}

// ---------- 初始化 ----------
async function init(): Promise<void> {
  const bank = getBank(p.bankKey)
  let list = getQuestions(p.bankKey)
  const favSet = getFavoriteIds(p.bankKey)
  favSet.forEach((qid) => favorites.add(qid))

  if (p.source === 'wrong') {
    const ids = getActiveWrongIds(p.bankKey)
    list = list.filter((q) => ids.has(q.qid))
  } else if (p.source === 'fav') {
    list = list.filter((q) => favSet.has(q.qid))
  } else {
    const slashed = getSlashedIds(p.bankKey)
    list = list.filter((q) => !slashed.has(q.qid))
  }

  if (p.order === 'random') list = shuffle(list)
  if (p.count > 0) list = list.slice(0, p.count)

  const saved =
    p.mode === 'practice' && p.source !== 'wrong'
      ? latestAnswers(p.bankKey, recordMode())
      : new Map()
  for (const q of list) {
    const answer = saved.get(q.qid)
    if (!answer) continue
    selected.set(q.qid, [...answer.selected])
    judged.add(q.qid)
    results.set(q.qid, answer.isCorrect)
  }

  let start = 0
  if (p.mode === 'practice' && p.source === 'all' && p.order === 'seq' && bank) {
    start = Math.min(Math.max(bank.lastIndex + 1, 0), Math.max(list.length - 1, 0))
  }

  questions.value = list
  index.value = start
  loading.value = false
  await nextTick()
  if (p.mode === 'exam' && list.length > 0) startTimer()
}

// ---------- 选项与判分 ----------
function optionLettersOf(q: QuestionRow): string[] {
  return q.options.map((_, i) => String.fromCharCode(65 + i))
}

function isSelected(q: QuestionRow, letter: string): boolean {
  return (selected.get(q.qid) ?? []).includes(letter)
}

function isCorrectOption(q: QuestionRow, letter: string): boolean {
  return q.answer.some((item) => item.trim().toUpperCase() === letter)
}

function judgedFor(q: QuestionRow): boolean {
  return judged.has(q.qid) || reciting.value
}

function applyJudge(q: QuestionRow): void {
  const user = selected.get(q.qid) ?? []
  const correct = judgeOptions(q.type, user, q.answer)
  judged.add(q.qid)
  results.set(q.qid, correct)
  void recordAnswer(p.bankKey, q.qid, recordMode(), correct, [...user])
}

function selectOption(q: QuestionRow, letter: string): void {
  if (reciting.value || finished.value || review.value || submitting.value) return
  if (p.mode === 'practice' && judged.has(q.qid)) return
  const current = selected.get(q.qid) ?? []
  let next: string[]
  if (q.type === 'MULTIPLE') {
    next = current.includes(letter)
      ? current.filter((item) => item !== letter)
      : [...current, letter].sort()
  } else {
    next = [letter]
  }
  selected.set(q.qid, next)
  if (p.mode === 'practice' && q.type !== 'MULTIPLE') applyJudge(q)
}

function confirmSelection(): void {
  const q = currentQuestion.value
  if (!q || p.mode !== 'practice' || judged.has(q.qid)) return
  const current = selected.get(q.qid) ?? []
  if (current.length === 0) return
  applyJudge(q)
}

// ---------- 收藏 / 斩题 ----------
async function onToggleFavorite(): Promise<void> {
  const q = currentQuestion.value
  if (!q || submitting.value) return
  const now = await toggleFavorite(p.bankKey, q.qid)
  if (now) favorites.add(q.qid)
  else favorites.delete(q.qid)
}

async function onToggleSlash(): Promise<void> {
  const q = currentQuestion.value
  if (!q || submitting.value) return
  const slashed = await toggleSlash(p.bankKey, q.qid)
  if (slashed && p.source === 'all') {
    const nextList = questions.value.filter((item) => item.qid !== q.qid)
    questions.value = nextList
    if (nextList.length === 0) {
      index.value = 0
    } else {
      index.value = Math.min(index.value, nextList.length - 1)
    }
  }
}

// ---------- 切题 / 滑动 ----------
function onIndexChanged(nextIndex: number): void {
  if (p.mode === 'practice' && p.source === 'all' && p.order === 'seq') {
    const q = questions.value[nextIndex]
    if (q) void saveLastIndex(p.bankKey, q.seq)
  }
}

function goToPage(target: number): void {
  const last = questions.value.length - 1
  if (last < 0) return
  const next = Math.max(0, Math.min(last, target))
  if (next === index.value) return
  index.value = next
  onIndexChanged(next)
}

interface Gesture {
  pointerId: number
  startX: number
  startY: number
  lastX: number
  lastTime: number
  velocity: number
  axis: 'x' | 'y' | null
  moved: boolean
}

let gesture: Gesture | null = null
let suppressClickUntil = 0

function onPagerPointerDown(event: PointerEvent): void {
  if (questions.value.length <= 1) return
  if (event.pointerType === 'mouse' && event.button !== 0) return
  gesture = {
    pointerId: event.pointerId,
    startX: event.clientX,
    startY: event.clientY,
    lastX: event.clientX,
    lastTime: performance.now(),
    velocity: 0,
    axis: null,
    moved: false,
  }
}

function onPagerPointerMove(event: PointerEvent): void {
  const g = gesture
  if (!g || g.pointerId !== event.pointerId) return
  const dx = event.clientX - g.startX
  const dy = event.clientY - g.startY
  if (g.axis === null) {
    if (Math.abs(dx) < 6 && Math.abs(dy) < 6) return
    g.axis = Math.abs(dx) > Math.abs(dy) * 1.1 ? 'x' : 'y'
    if (g.axis === 'x') {
      dragging.value = true
      g.moved = true
      suppressClickUntil = performance.now() + 5000
      try {
        pagerEl.value?.setPointerCapture(event.pointerId)
      } catch {
        // ignore
      }
    } else {
      return
    }
  }
  if (g.axis !== 'x') return
  event.preventDefault()
  const now = performance.now()
  const dt = now - g.lastTime
  if (dt > 0) {
    g.velocity = (event.clientX - g.lastX) / dt
    g.lastX = event.clientX
    g.lastTime = now
  }
  let offset = dx
  if ((index.value === 0 && dx > 0) || (index.value === questions.value.length - 1 && dx < 0)) {
    offset = dx * 0.3
  }
  dragX.value = offset
}

function onPagerPointerUp(event: PointerEvent): void {
  const g = gesture
  if (!g || g.pointerId !== event.pointerId) return
  gesture = null
  const wasDragging = dragging.value
  dragging.value = false
  if (!wasDragging || g.axis !== 'x') {
    dragX.value = 0
    return
  }
  const width = pagerEl.value?.clientWidth || 1
  const dx = event.clientX - g.startX
  const velocity = g.velocity
  let target = index.value
  if (dx < -width * 0.18 || velocity < -0.35) target = index.value + 1
  else if (dx > width * 0.18 || velocity > 0.35) target = index.value - 1
  target = Math.max(0, Math.min(questions.value.length - 1, target))
  dragX.value = 0
  if (target !== index.value) {
    index.value = target
    onIndexChanged(target)
  }
  window.setTimeout(() => {
    suppressClickUntil = 0
  }, 60)
}

function onPagerPointerCancel(): void {
  gesture = null
  dragging.value = false
  dragX.value = 0
}

function onPagerClickCapture(event: MouseEvent): void {
  if (performance.now() < suppressClickUntil) {
    event.stopPropagation()
    event.preventDefault()
  }
}

// ---------- 答题卡 ----------
function statusOf(q: QuestionRow): number {
  if (p.mode === 'recite') return 1
  const answeredNow = (selected.get(q.qid)?.length ?? 0) > 0 || judged.has(q.qid)
  if (review.value || p.mode === 'practice' || finished.value) {
    const result = results.get(q.qid)
    if (result !== undefined) return result ? 2 : 3
  }
  return answeredNow ? 1 : 0
}

function jumpTo(nextIndex: number): void {
  showSheet.value = false
  goToPage(nextIndex)
}

// ---------- 考试交卷 ----------
async function submitExam(): Promise<void> {
  if (p.mode !== 'exam' || finished.value || submitting.value) return
  submitting.value = true
  if (p.limit > 0 && deadline > 0) {
    usedSec.value = Math.min(Math.floor((Date.now() - examStartedAt) / 1000), p.limit * 60)
    remainingSec.value = Math.max(0, Math.ceil((deadline - Date.now()) / 1000))
  } else {
    usedSec.value = Math.floor((Date.now() - examStartedAt) / 1000)
  }
  stopTimer()
  for (const q of questions.value) {
    const user = selected.get(q.qid) ?? []
    const correct = judgeOptions(q.type, user, q.answer)
    judged.add(q.qid)
    results.set(q.qid, correct)
    await recordAnswer(p.bankKey, q.qid, 'exam', correct, [...user])
  }
  finished.value = true
  submitting.value = false
}

function confirmSubmit(): void {
  showSubmit.value = false
  void submitExam()
}

function startReview(): void {
  if (p.mode !== 'exam') return
  finished.value = false
  review.value = true
  index.value = 0
  dragX.value = 0
}

function onExit(): void {
  stopTimer()
  goBack({ name: 'bank', bankKey: p.bankKey })
}

onMounted(() => {
  void init()
})

onBeforeUnmount(() => {
  stopTimer()
})
</script>

<template>
  <ExamResultView
    v-if="finished && isExam"
    :questions="questions"
    :selected="selected"
    :results="results"
    :used-sec="usedSec"
    @review="startReview"
    @exit="onExit"
  />

  <div v-else class="screen overlay-page quiz-screen">
    <AppBar :title="title" :subtitle="subtitle" title-align="start" show-back @back="onExit">
      <template #actions>
        <template v-if="currentQuestion && hasAnyQuestion">
          <button
            type="button"
            class="icon-btn"
            :class="{ 'is-active': favorites.has(currentQuestion.qid) }"
            aria-label="收藏"
            @click="onToggleFavorite"
          >
            <Icon :name="favorites.has(currentQuestion.qid) ? 'star' : 'star_border'" :size="24" />
          </button>
          <button type="button" class="icon-btn" aria-label="斩题" @click="onToggleSlash">
            <Icon name="block" :size="24" />
          </button>
          <button type="button" class="icon-btn" aria-label="答题卡" @click="showSheet = true">
            <Icon name="grid_on" :size="24" />
          </button>
        </template>
      </template>
    </AppBar>

    <div v-if="!hasAnyQuestion" class="empty-state screen-body">
      <p>{{ loading ? '加载中…' : '没有可刷的题目（可能全部被斩，或错题/收藏为空）' }}</p>
    </div>

    <template v-else>
      <div class="quiz-progress" aria-hidden="true">
        <div class="quiz-progress-fill" :style="{ width: `${progressPct}%` }"></div>
      </div>

      <div
        ref="pagerEl"
        class="quiz-pager"
        @pointerdown="onPagerPointerDown"
        @pointermove="onPagerPointerMove"
        @pointerup="onPagerPointerUp"
        @pointercancel="onPagerPointerCancel"
        @click.capture="onPagerClickCapture"
      >
        <div class="quiz-track" :style="trackStyle">
          <section
            v-for="(q, qIndex) in questions"
            :key="q.qid"
            class="quiz-slide"
            :aria-hidden="qIndex !== index"
          >
            <template v-if="Math.abs(qIndex - index) <= 1">
              <p class="quiz-stem">{{ q.stem }}</p>
              <OptionCard
                v-for="(option, optIndex) in q.options"
                :key="`${q.qid}-${optIndex}`"
                :letter="String.fromCharCode(65 + optIndex)"
                :text="option"
                :selected="isSelected(q, String.fromCharCode(65 + optIndex))"
                :judged="judgedFor(q)"
                :is-correct="isCorrectOption(q, String.fromCharCode(65 + optIndex))"
                @select="selectOption(q, String.fromCharCode(65 + optIndex))"
              />
              <div v-if="judgedFor(q)" class="answer-wrap">
                <AnswerCard :question="q" :user-answer="selected.get(q.qid) ?? []" />
              </div>
              <div class="quiz-slide-bottom-space"></div>
            </template>
          </section>
        </div>
      </div>

      <footer class="quiz-footer">
        <button
          type="button"
          class="quiz-nav-btn"
          :disabled="index === 0"
          @click="goToPage(index - 1)"
        >
          上一题
        </button>
        <button
          v-if="showConfirm"
          type="button"
          class="mi-btn primary quiz-confirm-btn"
          :disabled="!hasSelectionForCurrent"
          @click="confirmSelection"
        >
          确定
        </button>
        <span class="flex-spacer"></span>
        <button
          v-if="isExam && !review"
          type="button"
          class="text-btn quiz-submit-link"
          @click="showSubmit = true"
        >
          交卷
        </button>
        <button
          type="button"
          class="quiz-nav-btn"
          :disabled="index >= questions.length - 1"
          @click="goToPage(index + 1)"
        >
          下一题
        </button>
      </footer>
    </template>

    <BottomSheet v-model:show="showSheet" title="答题卡（点击题号跳转）">
      <AnswerSheetGrid
        :questions="questions"
        :current="index"
        :statuses="sheetStatuses"
        @jump="jumpTo"
      />
      <button
        v-if="isExam && !review"
        type="button"
        class="mi-btn primary block sheet-submit-btn"
        @click="showSheet = false; showSubmit = true"
      >
        交卷并查看结果
      </button>
    </BottomSheet>

    <ModalDialog
      :show="showSubmit"
      title="确认交卷？"
      :summary="`已作答 ${answeredInSession}/${questions.length} 题，交卷后统一判分。`"
      @update:show="(visible) => { showSubmit = visible }"
    >
      <template #actions>
        <button type="button" class="text-btn" @click="showSubmit = false">再检查一下</button>
        <button type="button" class="text-btn" @click="confirmSubmit">交卷</button>
      </template>
    </ModalDialog>
  </div>
</template>