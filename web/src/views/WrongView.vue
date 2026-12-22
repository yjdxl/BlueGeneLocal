<script setup lang="ts">
import { computed } from 'vue'
import AppBar from '../components/AppBar.vue'
import { getActiveWrongs, getBank, state } from '../lib/store'
import { openQuiz } from '../router'
import type { QuestionRow, WrongRow } from '../types'

interface WrongGroup {
  bankKey: string
  items: WrongRow[]
}

const groups = computed<WrongGroup[]>(() => {
  const map = new Map<string, WrongGroup>()
  for (const wrong of getActiveWrongs()) {
    let group = map.get(wrong.bankKey)
    if (!group) {
      group = { bankKey: wrong.bankKey, items: [] }
      map.set(wrong.bankKey, group)
    }
    group.items.push(wrong)
  }
  return [...map.values()]
})

const questionMap = computed(() => {
  const map = new Map<string, QuestionRow>()
  for (const question of state.questions) {
    map.set(`${question.bankKey}\u0000${question.qid}`, question)
  }
  return map
})

function bankTitle(bankKey: string): string {
  return getBank(bankKey)?.name ?? bankKey
}

function stemOf(wrong: WrongRow): string {
  return questionMap.value.get(`${wrong.bankKey}\u0000${wrong.qid}`)?.stem ?? wrong.qid
}

function retry(group: WrongGroup): void {
  openQuiz({
    bankKey: group.bankKey,
    mode: 'practice',
    source: 'wrong',
    count: -1,
    order: 'seq',
    limit: 0,
  })
}
</script>

<template>
  <div class="screen">
    <AppBar title="错题本" subtitle="答错自动收录 · 答对 1 次移出" />
    <div class="screen-body scroll-view">
      <div v-if="groups.length === 0" class="empty-state">
        <p>暂无错题，继续保持！</p>
      </div>
      <div v-else class="list-stack">
        <section v-for="group in groups" :key="group.bankKey" class="group-block">
          <div class="group-header">
            <h2>{{ bankTitle(group.bankKey) }}</h2>
            <button type="button" class="mi-btn compact primary" @click="retry(group)">
              重练（{{ group.items.length }} 题）
            </button>
          </div>
          <div class="mini-card" v-for="wrong in group.items" :key="wrong.qid">
            <p class="mini-card-stem">{{ stemOf(wrong) }}</p>
            <p class="mini-card-meta">错 {{ wrong.wrongCount }} 次 · 答对 1 次移出</p>
          </div>
        </section>
      </div>
    </div>
  </div>
</template>