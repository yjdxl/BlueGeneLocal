<script setup lang="ts">
import type { QuestionRow } from '../types'

defineProps<{
  questions: QuestionRow[]
  current: number
  statuses: number[]
}>()

const emit = defineEmits<{ (event: 'jump', index: number): void }>()
</script>

<template>
  <div class="answer-sheet">
    <div class="sheet-legend" aria-hidden="true">
      <span><i class="dot dot-current"></i>当前</span>
      <span><i class="dot dot-answered"></i>已答</span>
      <span><i class="dot dot-correct"></i>答对</span>
      <span><i class="dot dot-wrong"></i>答错</span>
      <span><i class="dot dot-unanswered"></i>未答</span>
    </div>
    <div class="sheet-grid" role="list">
      <button
        v-for="(q, idx) in questions"
        :key="q.qid"
        type="button"
        role="listitem"
        class="sheet-cell"
        :class="[
          idx === current ? 'current' : statuses[idx] === 2 ? 'correct' : statuses[idx] === 3 ? 'wrong' : statuses[idx] === 1 ? 'answered' : 'unanswered',
        ]"
        :aria-label="`第 ${idx + 1} 题`"
        :aria-current="idx === current ? 'true' : undefined"
        @click="emit('jump', idx)"
      >
        {{ idx + 1 }}
      </button>
    </div>
  </div>
</template>