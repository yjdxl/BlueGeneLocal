<script setup lang="ts">
import { computed } from 'vue'
import AppBar from '../components/AppBar.vue'
import { getBank, getFavoritesSorted, state, toggleFavorite } from '../lib/store'
import { openQuiz } from '../router'
import type { MarkRow, QuestionRow } from '../types'

interface FavGroup {
  bankKey: string
  items: MarkRow[]
}

const groups = computed<FavGroup[]>(() => {
  const map = new Map<string, FavGroup>()
  for (const favorite of getFavoritesSorted()) {
    let group = map.get(favorite.bankKey)
    if (!group) {
      group = { bankKey: favorite.bankKey, items: [] }
      map.set(favorite.bankKey, group)
    }
    group.items.push(favorite)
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

function stemOf(favorite: MarkRow): string {
  return questionMap.value.get(`${favorite.bankKey}\u0000${favorite.qid}`)?.stem ?? favorite.qid
}

function viewInRecite(group: FavGroup): void {
  openQuiz({
    bankKey: group.bankKey,
    mode: 'recite',
    source: 'fav',
    count: -1,
    order: 'seq',
    limit: 0,
  })
}

function cancelFavorite(favorite: MarkRow): void {
  void toggleFavorite(favorite.bankKey, favorite.qid)
}
</script>

<template>
  <div class="screen">
    <AppBar title="收藏" />
    <div class="screen-body scroll-view">
      <div v-if="groups.length === 0" class="empty-state">
        <p>刷题时点击右上角 ☆ 即可收藏题目</p>
      </div>
      <div v-else class="list-stack">
        <section v-for="group in groups" :key="group.bankKey" class="group-block">
          <div class="group-header">
            <h2>{{ bankTitle(group.bankKey) }}</h2>
            <button type="button" class="mi-btn compact" @click="viewInRecite(group)">背题模式查看</button>
          </div>
          <div class="mini-card row-card" v-for="favorite in group.items" :key="favorite.qid">
            <p class="mini-card-stem">{{ stemOf(favorite) }}</p>
            <button type="button" class="text-btn" @click="cancelFavorite(favorite)">取消</button>
          </div>
        </section>
      </div>
    </div>
  </div>
</template>