<script setup lang="ts">
import { computed } from 'vue'
import type { QuestionRow } from '../types'
import { judgeOptions } from '../lib/logic'

const props = defineProps<{
  question: QuestionRow
  userAnswer: string[]
}>()

const answered = computed(() => props.userAnswer.length > 0)
const correct = computed(
  () => answered.value && judgeOptions(props.question.type, props.userAnswer, props.question.answer),
)
const correctText = computed(() => props.question.answer.slice().sort().join('、'))
const userText = computed(() => props.userAnswer.slice().sort().join('、'))
</script>

<template>
  <div class="answer-card">
    <p class="answer-correct">正确答案：{{ correctText }}</p>
    <p
      v-if="answered"
      class="answer-yours"
      :class="correct ? 'is-correct' : 'is-wrong'"
    >
      你的答案：{{ userText }}（{{ correct ? '回答正确' : '回答错误' }}）
    </p>
    <p class="answer-analysis-label">解析</p>
    <p class="answer-analysis">{{ question.analysis || '本题暂无解析' }}</p>
  </div>
</template>