<script setup lang="ts">
import { onBeforeUnmount, watch } from 'vue'
import Icon from './Icon.vue'

const props = withDefaults(defineProps<{ show: boolean; title?: string }>(), { title: '' })
const emit = defineEmits<{ (event: 'update:show', value: boolean): void }>()

function close(): void {
  emit('update:show', false)
}

function onKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape' && props.show) close()
}

watch(
  () => props.show,
  (visible) => {
    if (visible) window.addEventListener('keydown', onKeydown)
    else window.removeEventListener('keydown', onKeydown)
  },
)

onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))
</script>

<template>
  <Teleport to=".stage">
    <Transition name="sheet">
      <div v-if="show" class="sheet-layer" @pointerdown.self="close">
        <div class="sheet-panel" role="dialog" aria-modal="true" :aria-label="title || '底部面板'">
          <div class="sheet-handle" aria-hidden="true"></div>
          <div v-if="title" class="sheet-header">
            <h2>{{ title }}</h2>
            <button type="button" class="icon-btn sheet-close" aria-label="关闭" @click="close">
              <Icon name="close" :size="20" />
            </button>
          </div>
          <div class="sheet-body">
            <slot />
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>