<script setup lang="ts">
import { computed } from 'vue'
import { state, dismissToast } from '../lib/store'

const visible = computed(() => state.toasts[state.toasts.length - 1] ?? null)
</script>

<template>
  <Teleport to=".stage">
    <Transition name="toast">
      <div v-if="visible" class="toast" role="status" @click="dismissToast(visible.id)">
        {{ visible.message }}
      </div>
    </Transition>
  </Teleport>
</template>