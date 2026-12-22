<script setup lang="ts">
withDefaults(
  defineProps<{
    letter: string
    text: string
    selected: boolean
    judged: boolean
    isCorrect: boolean
    disabled?: boolean
  }>(),
  { disabled: false },
)

const emit = defineEmits<{ (event: 'select'): void }>()

function onClick(): void {
  emit('select')
}
</script>

<template>
  <button
    type="button"
    class="option-card"
    :class="{
      correct: judged && isCorrect,
      wrong: judged && selected && !isCorrect,
      selected: !judged && selected,
    }"
    :aria-pressed="selected"
    :disabled="disabled"
    @click="onClick"
  >
    <span class="option-letter">{{ letter }}.</span>
    <span class="option-text">{{ text }}</span>
  </button>
</template>