<script setup lang="ts">
import { computed } from 'vue'
import GlassNav from '../components/GlassNav.vue'
import BankListView from './BankListView.vue'
import WrongView from './WrongView.vue'
import FavView from './FavView.vue'
import MineView from './MineView.vue'
import { TAB_ORDER, isTabRoute, router, switchTab, type TabName } from '../router'

const tabs: { name: TabName; label: string; icon: string; component: unknown }[] = [
  { name: 'banks', label: '题库', icon: 'menu_book', component: BankListView },
  { name: 'wrong', label: '错题本', icon: 'assignment_late', component: WrongView },
  { name: 'favs', label: '收藏', icon: 'star', component: FavView },
  { name: 'mine', label: '我的', icon: 'person', component: MineView },
]

const navItems = tabs.map(({ name, label, icon }) => ({ name, label, icon }))

const activeTabName = computed<TabName>(() => {
  if (isTabRoute(router.current)) return router.current.name
  return router.lastTab
})

const activeIndex = computed(() => Math.max(0, TAB_ORDER.indexOf(activeTabName.value)))

function paneStyle(index: number): Record<string, string> {
  return { transform: `translate3d(${(index - activeIndex.value) * 100}%, 0, 0)` }
}

function onTabSelect(index: number): void {
  switchTab(TAB_ORDER[index])
}
</script>

<template>
  <div class="tab-shell">
    <div class="tab-panes">
      <section
        v-for="(tab, index) in tabs"
        :key="tab.name"
        class="tab-pane"
        :style="paneStyle(index)"
        :inert="index !== activeIndex"
        :aria-hidden="index !== activeIndex"
      >
        <component :is="tab.component" />
      </section>
    </div>

    <div class="glass-nav-anchor">
      <GlassNav :model-value="activeIndex" :items="navItems" @select="onTabSelect" />
    </div>
  </div>
</template>