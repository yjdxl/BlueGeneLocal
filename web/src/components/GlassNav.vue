<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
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

const barRef = ref<HTMLElement | null>(null)
const slotWidth = ref(64)
const position = ref(props.modelValue)
const dragging = ref(false)
const pressed = ref(false)
const transitionEnabled = ref(true)
const stretchX = ref(1)
const stretchY = ref(1)

let resizeObserver: ResizeObserver | null = null
let pointerId: number | null = null
let startX = 0
let startY = 0
let pointerStartPos = 0
let lastX = 0
let lastTime = 0
let velocity = 0
let moved = false
let downIndex = 0
let suppressClick = false
let suppressTimer = 0

const PADDING = 4

const highlightIndex = computed(() => {
  if (!dragging.value) return props.modelValue
  return Math.max(0, Math.min(props.items.length - 1, Math.round(position.value)))
})

const lensStyle = computed(() => {
  const scaleX = stretchX.value
  const scaleY = stretchY.value
  return {
    width: `${slotWidth.value}px`,
    transform: `translate3d(${PADDING + position.value * slotWidth.value}px, 0, 0) scale(${scaleX}, ${scaleY})`,
    transition: transitionEnabled.value
      ? 'transform 460ms cubic-bezier(0.22, 1.28, 0.36, 1)'
      : 'none',
  }
})

function measure(): void {
  const el = barRef.value
  if (!el) return
  const width = el.clientWidth
  if (width > 0) slotWidth.value = (width - PADDING * 2) / props.items.length
}

function clampPosition(value: number): number {
  return Math.max(0, Math.min(props.items.length - 1, value))
}

watch(
  () => props.modelValue,
  (value) => {
    if (dragging.value) return
    transitionEnabled.value = true
    position.value = clampPosition(value)
    stretchX.value = 1
    stretchY.value = 1
  },
)

function emitSelect(index: number): void {
  if (index === props.modelValue) return
  emit('update:modelValue', index)
  emit('select', index)
}

function onPointerDown(event: PointerEvent): void {
  if (event.pointerType === 'mouse' && event.button !== 0) return
  const el = barRef.value
  if (!el) return
  measure()
  const rect = el.getBoundingClientRect()
  const localX = event.clientX - rect.left
  downIndex = clampPosition(Math.floor((localX - PADDING) / Math.max(1, slotWidth.value)))

  pointerId = event.pointerId
  startX = event.clientX
  startY = event.clientY
  lastX = event.clientX
  lastTime = performance.now()
  velocity = 0
  moved = false
  dragging.value = true
  pressed.value = true
  transitionEnabled.value = false
  stretchX.value = 1.07
  stretchY.value = 0.95
  pointerStartPos = downIndex
  position.value = downIndex
  try {
    el.setPointerCapture(event.pointerId)
  } catch {
    // 某些旧浏览器不支持 capture，不影响点击切换。
  }
}

function onPointerMove(event: PointerEvent): void {
  if (!dragging.value || event.pointerId !== pointerId) return
  const dx = event.clientX - startX
  const dy = event.clientY - startY
  if (!moved && Math.hypot(dx, dy) < 4) return
  if (!moved) {
    moved = true
    if (Math.abs(dy) > Math.abs(dx) * 1.4) {
      // 主要是竖向移动：取消拖动，保持原选中项。
      cancelDrag()
      return
    }
  }
  const now = performance.now()
  const dt = now - lastTime
  if (dt > 0) {
    velocity = (event.clientX - lastX) / dt
    lastX = event.clientX
    lastTime = now
  }
  const next = clampPosition(pointerStartPos + dx / Math.max(1, slotWidth.value))
  position.value = next
  const stretch = Math.min(Math.abs(velocity) * 0.035, 0.12)
  stretchX.value = 1.06 + stretch
  stretchY.value = 0.97 - stretch * 0.45
}

function cancelDrag(): void {
  if (!dragging.value) return
  dragging.value = false
  pressed.value = false
  pointerId = null
  transitionEnabled.value = true
  stretchX.value = 1
  stretchY.value = 1
  position.value = props.modelValue
}

function finishDrag(event: PointerEvent, cancelled = false): void {
  if (!dragging.value || event.pointerId !== pointerId) return
  dragging.value = false
  pressed.value = false
  pointerId = null
  transitionEnabled.value = true
  stretchX.value = 1
  stretchY.value = 1

  suppressClick = true
  window.clearTimeout(suppressTimer)
  suppressTimer = window.setTimeout(() => {
    suppressClick = false
  }, 80)

  if (cancelled) {
    position.value = props.modelValue
    return
  }

  let target: number
  if (!moved) {
    target = downIndex
  } else {
    const base = props.modelValue
    const dx = position.value - base
    // 拖动超过半格，或速度很快时直接切到相邻项。
    if (Math.abs(dx) > 0.5 || Math.abs(velocity) > 0.45) {
      target = clampPosition(base + Math.sign(dx || velocity))
    } else {
      target = base
    }
    // 以松手时透镜所在格为准，更符合直觉。
    const rounded = Math.round(position.value)
    if (rounded !== base) target = rounded
  }
  target = clampPosition(target)
  position.value = target
  emitSelect(target)
}

function onPointerUp(event: PointerEvent): void {
  finishDrag(event, false)
}

function onPointerCancel(event: PointerEvent): void {
  finishDrag(event, true)
}

function onTabClick(index: number): void {
  if (suppressClick) return
  emitSelect(clampPosition(index))
}

onMounted(() => {
  measure()
  if (typeof ResizeObserver !== 'undefined' && barRef.value) {
    resizeObserver = new ResizeObserver(measure)
    resizeObserver.observe(barRef.value)
  }
  window.addEventListener('resize', measure)
})

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  window.removeEventListener('resize', measure)
  window.clearTimeout(suppressTimer)
})
</script>

<template>
  <div class="glass-nav-wrap">
    <div
      ref="barRef"
      class="glass-nav"
      :class="{ 'is-dragging': dragging, 'is-pressed': pressed }"
      role="tablist"
      aria-label="主导航"
      @pointerdown="onPointerDown"
      @pointermove="onPointerMove"
      @pointerup="onPointerUp"
      @pointercancel="onPointerCancel"
    >
      <span class="glass-lens" :style="lensStyle" aria-hidden="true"></span>
      <button
        v-for="(item, index) in items"
        :key="item.name"
        type="button"
        class="glass-tab"
        :class="{ active: highlightIndex === index }"
        role="tab"
        :aria-selected="modelValue === index"
        :data-tab="index"
        @click="onTabClick(index)"
      >
        <span class="glass-tab-inner">
          <Icon :name="item.icon" :size="21" />
          <span class="glass-tab-label">{{ item.label }}</span>
        </span>
      </button>
    </div>
  </div>
</template>