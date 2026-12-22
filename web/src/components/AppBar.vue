<script setup lang="ts">
import Icon from './Icon.vue'

withDefaults(
  defineProps<{
    title: string
    subtitle?: string
    showBack?: boolean
  }>(),
  { subtitle: '', showBack: false },
)

defineEmits<{ (event: 'back'): void }>()
</script>

<template>
  <header class="app-bar" :class="{ 'has-subtitle': Boolean(subtitle) }">
    <div class="app-bar-side">
      <button
        v-if="showBack"
        type="button"
        class="icon-btn"
        aria-label="返回"
        @click="$emit('back')"
      >
        <Icon name="arrow_back" :size="24" />
      </button>
    </div>
    <div class="app-bar-title">
      <h1>{{ title }}</h1>
      <p v-if="subtitle" class="app-bar-subtitle">{{ subtitle }}</p>
    </div>
    <div class="app-bar-side app-bar-actions">
      <slot name="actions" />
    </div>
  </header>
</template>