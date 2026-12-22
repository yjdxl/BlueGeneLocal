<script setup lang="ts">
import { computed, ref } from 'vue'
import AppBar from '../components/AppBar.vue'
import Icon from '../components/Icon.vue'
import ModalDialog from '../components/ModalDialog.vue'
import {
  answeredCount,
  clearRecords,
  deleteBank,
  exportBackupJson,
  importBackupJson,
  requestPersistence,
  showToast,
  state,
} from '../lib/store'

const restoreInput = ref<HTMLInputElement | null>(null)
const showClear = ref(false)
const deleteKey = ref<string | null>(null)

const banks = computed(() => state.banks)
const deleteBankName = computed(() => banks.value.find((bank) => bank.bankKey === deleteKey.value)?.name ?? '')

function percentOf(done: number, total: number): number {
  return total > 0 ? Math.floor((done * 100) / total) : 0
}

function downloadBlob(filename: string, blob: Blob): void {
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = filename
  anchor.rel = 'noopener'
  document.body.appendChild(anchor)
  anchor.click()
  anchor.remove()
  window.setTimeout(() => URL.revokeObjectURL(url), 15000)
}

function exportBackup(): void {
  try {
    const { text, count } = exportBackupJson()
    downloadBlob('BlueGeneLocal_备份.json', new Blob([text], { type: 'application/json;charset=utf-8' }))
    void requestPersistence()
    showToast(`备份成功，共 ${count} 条答题记录`)
  } catch (error) {
    showToast(`备份失败：${error instanceof Error ? error.message : '未知错误'}`)
  }
}

function chooseRestore(): void {
  restoreInput.value?.click()
}

async function onRestoreFile(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  try {
    const text = await file.text()
    const count = await importBackupJson(text)
    showToast(`恢复成功，共 ${count} 条答题记录`)
  } catch (error) {
    showToast(`恢复失败：${error instanceof Error ? error.message : '未知错误'}`)
  }
}

async function shareSpec(): Promise<void> {
  const url = new URL('题库ZIP规范.md', document.baseURI).href
  try {
    const response = await fetch(url)
    if (!response.ok) throw new Error('无法读取规范文件')
    const blob = await response.blob()
    const file = new File([blob], 'BlueGeneLocal_题库ZIP制作规范.md', { type: 'text/markdown' })
    const nav = navigator as Navigator & {
      canShare?: (data: { files?: File[] }) => boolean
      share?: (data: { files?: File[]; title?: string }) => Promise<void>
    }
    if (nav.canShare?.({ files: [file] }) && nav.share) {
      await nav.share({ files: [file], title: 'BlueGeneLocal 题库 ZIP 制作规范' })
      return
    }
    downloadBlob('BlueGeneLocal_题库ZIP制作规范.md', blob)
    showToast('已开始下载题库 ZIP 制作规范')
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') return
    showToast('无法直接分享，已在新窗口打开规范文件')
    window.open(url, '_blank', 'noopener,noreferrer')
  }
}

async function confirmClear(): Promise<void> {
  showClear.value = false
  await clearRecords()
  showToast('已清空')
}

async function confirmDelete(): Promise<void> {
  const key = deleteKey.value
  deleteKey.value = null
  if (!key) return
  await deleteBank(key)
}
</script>

<template>
  <div class="screen">
    <AppBar title="我的" />
    <div class="screen-body scroll-view mine-body">
      <div class="section-title-row">
        <h2 class="section-title">题库进度</h2>
      </div>

      <p v-if="banks.length === 0" class="muted-text">暂无题库</p>

      <div v-for="bank in banks" :key="bank.bankKey" class="mine-bank-card">
        <div class="mine-bank-head">
          <span class="mine-bank-name">{{ bank.name }}</span>
          <button
            type="button"
            class="icon-btn small"
            aria-label="删除题库"
            @click="deleteKey = bank.bankKey"
          >
            <Icon name="delete" :size="18" />
          </button>
        </div>
        <div class="progress-track">
          <div
            class="progress-fill"
            :style="{ width: `${bank.questionCount > 0 ? (answeredCount(bank.bankKey) / bank.questionCount) * 100 : 0}%` }"
          ></div>
        </div>
        <p class="mine-bank-meta">
          {{ answeredCount(bank.bankKey) }} / {{ bank.questionCount }} 题<template v-if="bank.questionCount > 0">
            （{{ percentOf(answeredCount(bank.bankKey), bank.questionCount) }}%）</template>
        </p>
      </div>

      <hr class="divider" />
      <h2 class="section-title">数据管理</h2>

      <div class="button-stack">
        <button type="button" class="mi-btn" @click="exportBackup">备份答题数据（JSON）</button>
        <button type="button" class="mi-btn" @click="chooseRestore">从备份恢复</button>
        <button type="button" class="mi-btn" @click="shareSpec">分享题库 ZIP 制作规范（MD）</button>
        <button type="button" class="mi-btn danger" @click="showClear = true">
          清空全部刷题记录（保留题库/收藏/斩题）
        </button>
      </div>

      <div class="offline-note">
        <div class="offline-note-head">
          <Icon name="system_update" :size="18" />
          <span>离线与安装</span>
        </div>
        <p v-if="state.isDev">
          开发模式：执行构建后会自动生成离线缓存，首次加载完成即可断网使用。
        </p>
        <p v-else-if="state.offlineReady">
          离线缓存已就绪：首次加载完成后，断网也能正常打开、导入题库和刷题。
        </p>
        <p v-else>
          离线缓存尚未就绪：请检查网络后刷新页面重试。
        </p>
        <p class="offline-note-tip">
          iPhone 可在 Safari 分享菜单选择“添加到主屏幕”，鸿蒙浏览器可在菜单选择“添加到桌面”；浏览器清理站点数据会删除本地题库，请先在上方备份。
        </p>
      </div>

      <input
        ref="restoreInput"
        class="visually-hidden"
        type="file"
        accept=".json,application/json,application/octet-stream"
        @change="onRestoreFile"
      />
    </div>

    <ModalDialog
      :show="showClear"
      title="清空刷题记录？"
      summary="将删除全部答题记录、错题本与刷题进度，题库、收藏和斩题标记保留。建议先备份。"
      @update:show="(visible) => { showClear = visible }"
    >
      <template #actions>
        <button type="button" class="text-btn" @click="showClear = false">取消</button>
        <button type="button" class="text-btn danger" @click="confirmClear">清空</button>
      </template>
    </ModalDialog>

    <ModalDialog
      :show="deleteKey !== null"
      title="删除题库？"
      :summary="deleteBankName ? `将删除「${deleteBankName}」的全部题目。` : '将删除该题库全部题目。'"
      @update:show="(visible) => { if (!visible) deleteKey = null }"
    >
      <template #actions>
        <button type="button" class="text-btn" @click="deleteKey = null">取消</button>
        <button type="button" class="text-btn danger" @click="confirmDelete">删除</button>
      </template>
    </ModalDialog>
  </div>
</template>