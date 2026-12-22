<script setup lang="ts">
import { computed } from 'vue'
import AppBar from '../components/AppBar.vue'
import { examScore } from '../lib/logic'
import type { QuestionRow } from '../types'

const props = defineProps<{
  questions: QuestionRow[]
  selected: Map<string, string[]>
  results: Map<string, boolean>
  usedSec: number
}>()

const emit = defineEmits<{ (event: 'review'): void; (event: 'exit'): void }>()

const total = computed(() => props.questions.length)
const correct = computed(() => props.questions.filter((q) => props.results.get(q.qid) === true).length)
const wrong = computed(() => total.value - correct.value)
const unanswered = computed(
  () => props.questions.filter((q) => (props.selected.get(q.qid)?.length ?? 0) === 0).length,
)
const score = computed(() => examScore(correct.value, total.value))
const wrongQuestions = computed(() => props.questions.filter((q) => props.results.get(q.qid) === false))
const minutes = computed(() => Math.floor(props.usedSec / 60))
const seconds = computed(() => props.usedSec % 60)

function yourAnswer(q: QuestionRow): string {
  const letters = props.selected.get(q.qid) ?? []
  if (letters.length === 0) return '未作答'
  return letters.slice().sort().join('、')
}
</script>

<template>
  <div class="screen overlay-page exam-result-screen">
    <AppBar title="考试结果" show-back @back="emit('exit')" />
    <div class="screen-body scroll-view result-body">
      <div class="score">{{ score }}</div>
      <p class="score-sub">分（满分 100） · 用时 {{ minutes }} 分 {{ seconds }} 秒</p>

      <div class="result-summary-card">
        <p>共 {{ total }} 题 · 未答 {{ unanswered }} 题</p>
        <p>答对 {{ correct }} 题 · 答错 {{ wrong }} 题</p>
        <p class="result-note">答错的题目已自动加入错题本</p>
      </div>

      <button type="button" class="mi-btn primary block" @click="emit('review')">查看全部题目解析</button>
      <button type="button" class="mi-btn block result-back-btn" @click="emit('exit')">返回题库</button>

      <template v-if="wrongQuestions.length > 0">
        <h2 class="wrong-review-title">错题回顾（{{ wrongQuestions.length }}）</h2>
        <div v-for="q in wrongQuestions" :key="q.qid" class="wrong-review-card">
          <p class="wrong-review-stem">{{ q.stem }}</p>
          <p class="wrong-review-answer">
            正确答案：{{ q.answer.slice().sort().join('、') }} · 你的答案：{{ yourAnswer(q) }}
          </p>
        </div>
      </template>
    </div>
  </div>
</template>