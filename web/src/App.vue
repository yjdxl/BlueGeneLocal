<script setup lang="ts">
import { computed } from 'vue'
import BankDetailView from './views/BankDetailView.vue'
import QuizView from './views/QuizView.vue'
import SplashScreen from './components/SplashScreen.vue'
import TabShell from './views/TabShell.vue'
import ToastHost from './components/ToastHost.vue'
import { isTabRoute, router } from './router'
import { state } from './lib/store'

const isTab = computed(() => isTabRoute(router.current))

const overlayInfo = computed(() => {
  const route = router.current
  if (route.name === 'bank') {
    return {
      key: `bank:${route.bankKey}`,
      component: BankDetailView,
      props: { bankKey: route.bankKey },
    }
  }
  if (route.name === 'quiz') {
    return {
      key: `quiz:${route.params.bankKey}:${route.params.mode}:${route.params.source}:${route.params.order}:${route.params.count}:${route.params.limit}`,
      component: QuizView,
      props: { params: route.params },
    }
  }
  return null
})

const transitionName = computed(() => (router.direction === 'pop' ? 'page-pop' : 'page-push'))
</script>

<template>
  <div class="app-frame">
    <div class="stage">
      <SplashScreen v-if="!state.ready" />
      <template v-else>
        <TabShell v-show="isTab" />
        <Transition :name="transitionName">
          <component
            :is="overlayInfo.component"
            v-if="overlayInfo"
            :key="overlayInfo.key"
            v-bind="overlayInfo.props"
          />
        </Transition>
        <ToastHost />
      </template>
    </div>
  </div>
</template>