import { createApp } from 'vue'
import App from './App.vue'
import '@thegw/liquidglass-vue/style.css'
import './style.css'
import { registerOfflineWorker } from './lib/pwa'
import { initStore, requestPersistence, state } from './lib/store'
import { setupRouter } from './router'

async function bootstrap(): Promise<void> {
  setupRouter()
  try {
    await initStore()
    if (import.meta.env.PROD) {
      state.offlineReady = await registerOfflineWorker()
      state.isDev = false
    } else {
      state.offlineReady = false
      state.isDev = true
    }
    if (state.offlineReady) {
      void requestPersistence()
    }
  } catch (error) {
    state.bootError = error instanceof Error ? error.message : String(error)
  } finally {
    state.ready = true
  }
}

createApp(App).mount('#app')
void bootstrap()