<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { GlassTabBar, type GlassTabBarItem } from '@thegw/liquidglass-vue'
import Icon from './Icon.vue'

interface NavItem {
  name: string
  label: string
  icon: string
}

const props = defineProps<{
  modelValue: number
  items: NavItem[]
}>()

const emit = defineEmits<{
  (event: 'update:modelValue', value: number): void
  (event: 'select', value: number): void
}>()

const glassItems = computed<GlassTabBarItem[]>(() =>
  props.items.map((item) => ({ value: item.name, label: item.label })),
)

const activeValue = computed(() => props.items[props.modelValue]?.name ?? null)

function selectValue(value: string): void {
  const index = props.items.findIndex((item) => item.name === value)
  if (index >= 0) emitSelect(index)
}

function emitSelect(index: number): void {
  if (index === props.modelValue) return
  emit('update:modelValue', index)
  emit('select', index)
}

// 降低透明度 / 增强对比度时，不启动 WebGL 实时采样，改用静态可读导航。
const reducedGlass = ref(false)
const wrapRef = ref<HTMLElement | null>(null)
let reducedTransparencyQuery: MediaQueryList | null = null
let contrastQuery: MediaQueryList | null = null
let paneObserver: MutationObserver | null = null
let refreshTimer = 0

function syncReducedGlass(): void {
  reducedGlass.value = Boolean(reducedTransparencyQuery?.matches || contrastQuery?.matches)
}

function refreshGlass(): void {
  wrapRef.value
    ?.querySelector<HTMLElement>('.glass-tab-bar')
    ?.dispatchEvent(new Event('glass-refresh'))
}

onMounted(() => {
  if (typeof window.matchMedia === 'function') {
    reducedTransparencyQuery = window.matchMedia('(prefers-reduced-transparency: reduce)')
    contrastQuery = window.matchMedia('(prefers-contrast: more)')
    syncReducedGlass()
    reducedTransparencyQuery.addEventListener('change', syncReducedGlass)
    contrastQuery.addEventListener('change', syncReducedGlass)
  }

  // 当前 Tab 内的列表/进度变化不会触发滚动，主动通知玻璃层重新采样背景。
  const panes = wrapRef.value?.closest('.tab-shell')?.querySelector('.tab-panes')
  if (panes && typeof MutationObserver !== 'undefined') {
    paneObserver = new MutationObserver(() => {
      window.clearTimeout(refreshTimer)
      refreshTimer = window.setTimeout(refreshGlass, 100)
    })
    paneObserver.observe(panes, { childList: true, subtree: true, characterData: true })
  }
})

onBeforeUnmount(() => {
  reducedTransparencyQuery?.removeEventListener('change', syncReducedGlass)
  contrastQuery?.removeEventListener('change', syncReducedGlass)
  paneObserver?.disconnect()
  window.clearTimeout(refreshTimer)
})
</script>

<template>
  <div ref="wrapRef" class="glass-nav-wrap">
    <nav v-if="reducedGlass" class="solid-glass-nav" aria-label="主导航">
      <button
        v-for="(item, index) in items"
        :key="item.name"
        type="button"
        class="solid-glass-tab"
        :class="{ active: index === modelValue }"
        :aria-current="index === modelValue ? 'page' : undefined"
        @click="emitSelect(index)"
      >
        <Icon :name="item.icon" :size="21" />
        <span>{{ item.label }}</span>
      </button>
    </nav>

    <GlassTabBar
      v-else
      class="bgl-glass-tab-bar"
      :model-value="activeValue"
      :items="glassItems"
      label="主导航"
      inline
      :collapse-on-scroll="false"
      :mode="'both'"
      :tint="0.42"
      :blur="4"
      @update:model-value="selectValue"
    >
      <template #icon="{ index }">
        <Icon :name="items[index]?.icon ?? ''" :size="21" />
      </template>
    </GlassTabBar>
  </div>
</template>