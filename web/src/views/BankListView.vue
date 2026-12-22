<script setup lang="ts">
import { computed, nextTick, ref } from 'vue'
import AppBar from '../components/AppBar.vue'
import Icon from '../components/Icon.vue'
import ModalDialog from '../components/ModalDialog.vue'
import { answeredCount, importZipFile, showToast, state } from '../lib/store'
import { openBank } from '../router'
import type { BankRow, ImportResult } from '../types'

const fileInput = ref<HTMLInputElement | null>(null)
const importing = ref(false)
const pendingDuplicate = ref<{ file: File; name: string } | null>(null)

const banks = computed(() => state.banks)

function progressOf(bank: BankRow): number {
  if (bank.questionCount <= 0) return 0
  return Math.min(1, answeredCount(bank.bankKey) / bank.questionCount)
}

function chooseZip(): void {
  if (importing.value) return
  fileInput.value?.click()
}

async function handleResult(result: ImportResult, file: File): Promise<void> {
  if (result.kind === 'success') {
    showToast(`导入成功：${result.name}（${result.count} 题）`)
  } else if (result.kind === 'duplicate') {
    pendingDuplicate.value = { file, name: result.name }
  } else {
    showToast(result.message)
  }
}

async function runImport(file: File, overwrite: boolean): Promise<void> {
  if (importing.value) return
  importing.value = true
  await nextTick()
  try {
    const result = await importZipFile(file, overwrite)
    await handleResult(result, file)
  } finally {
    importing.value = false
  }
}

function onFileChange(event: Event): void {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  void runImport(file, false)
}

function closeDuplicate(): void {
  pendingDuplicate.value = null
}

function overwriteDuplicate(): void {
  const pending = pendingDuplicate.value
  pendingDuplicate.value = null
  if (pending) void runImport(pending.file, true)
}
</script>

<template>
  <div class="screen">
    <AppBar title="题库">
      <template #actions>
        <span v-if="importing" class="spinner app-bar-spinner" role="status" aria-label="正在导入"></span>
      </template>
    </AppBar>

    <div class="screen-body bank-screen-body">
      <div v-if="banks.length === 0" class="empty-state">
        <p>还没有题库，点击右下角导入 ZIP</p>
      </div>

      <div v-else class="bank-list">
        <button
          v-for="bank in banks"
          :key="bank.bankKey"
          type="button"
          class="bank-card"
          @click="openBank(bank.bankKey)"
        >
          <span class="bank-name">{{ bank.name }}</span>
          <span v-if="bank.description" class="bank-desc">{{ bank.description }}</span>
          <span class="bank-meta">
            共 {{ bank.questionCount }} 题 · 已刷 {{ answeredCount(bank.bankKey) }} 题<template
              v-if="bank.lastIndex >= 0"
            >
              · 刷到第 {{ bank.lastIndex + 1 }} 题</template>
          </span>
          <span class="progress-track" aria-hidden="true">
            <span class="progress-fill" :style="{ width: `${progressOf(bank) * 100}%` }"></span>
          </span>
          <span class="bank-footer">
            <span class="bank-version">
              <Icon name="upload_file" :size="16" />
              <span>v{{ bank.version }}<template v-if="bank.author"> · {{ bank.author }}</template></span>
            </span>
            <span class="bank-cta">{{ bank.lastIndex >= 0 ? '继续刷题 →' : '开始刷题 →' }}</span>
          </span>
        </button>
      </div>

      <input
        ref="fileInput"
        class="visually-hidden"
        type="file"
        accept=".zip,application/zip,application/x-zip-compressed,application/octet-stream"
        @change="onFileChange"
      />
    </div>

    <button type="button" class="import-fab" :disabled="importing" @click="chooseZip">
      <Icon name="add" :size="22" />
      <span>导入题库 ZIP</span>
    </button>

    <ModalDialog
      :show="pendingDuplicate !== null"
      title="题库已存在"
      :summary="`「${pendingDuplicate?.name ?? ''}」已导入过。覆盖将更新题目内容（保留刷题记录），跳过则取消导入。`"
      @update:show="(visible) => { if (!visible) closeDuplicate() }"
    >
      <template #actions>
        <button type="button" class="text-btn" @click="closeDuplicate">跳过</button>
        <button type="button" class="text-btn" @click="overwriteDuplicate">覆盖导入</button>
      </template>
    </ModalDialog>
  </div>
</template>