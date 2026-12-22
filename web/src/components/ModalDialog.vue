<script setup lang="ts">
import { nextTick, onBeforeUnmount, ref, watch } from 'vue'

const props = withDefaults(
  defineProps<{
    show: boolean
    title: string
    summary?: string
    dismissible?: boolean
  }>(),
  { summary: '', dismissible: true },
)

const emit = defineEmits<{ (event: 'update:show', value: boolean): void }>()
const card = ref<HTMLElement | null>(null)

function close(): void {
  if (props.dismissible) emit('update:show', false)
}

function onKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape' && props.show) close()
}

watch(
  () => props.show,
  async (visible) => {
    if (visible) {
      window.addEventListener('keydown', onKeydown)
      await nextTick()
      card.value?.focus()
    } else {
      window.removeEventListener('keydown', onKeydown)
    }
  },
)

onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))
</script>

<template>
  <Teleport to=".stage">
    <Transition name="fade">
      <div v-if="show" class="modal-layer" @pointerdown.self="close">
        <div
          ref="card"
          class="dialog-card"
          role="dialog"
          aria-modal="true"
          :aria-label="title"
          tabindex="-1"
        >
          <h2 class="dialog-title">{{ title }}</h2>
          <p v-if="summary" class="dialog-summary">{{ summary }}</p>
          <slot />
          <div class="dialog-actions">
            <slot name="actions" />
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>