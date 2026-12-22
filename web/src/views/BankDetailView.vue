<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import AppBar from '../components/AppBar.vue'
import Icon from '../components/Icon.vue'
import ModalDialog from '../components/ModalDialog.vue'
import { deleteBank, getBank, getSlashes, unslash } from '../lib/store'
import { examCountOptions } from '../lib/logic'
import { goBack, openQuiz } from '../router'
import type { ExamOrder, QuizMode, QuizSource } from '../types'

const props = defineProps<{ bankKey: string }>()

const bank = computed(() => getBank(props.bankKey))
const slashes = computed(() => getSlashes(props.bankKey))

const showExamSetup = ref(false)
const showDelete = ref(false)

const examTotal = computed(() => bank.value?.questionCount ?? 0)
const countOptions = computed(() => examCountOptions(examTotal.value))
const count = ref(-1)
const order = ref<ExamOrder>('random')
const timed = ref(false)
const minutes = ref('30')

watch(showExamSetup, (visible) => {
  if (visible) {
    count.value = countOptions.value[0] ?? -1
    order.value = 'random'
    timed.value = false
    minutes.value = '30'
  }
})

function startQuiz(mode: QuizMode, source: QuizSource, orderValue: ExamOrder): void {
  openQuiz({ bankKey: props.bankKey, mode, source, count: -1, order: orderValue, limit: 0 })
}

function onMinutesInput(event: Event): void {
  const input = event.target as HTMLInputElement
  minutes.value = input.value.replace(/\D/g, '').slice(0, 4)
}

function startExam(): void {
  const parsed = Number.parseInt(minutes.value, 10)
  const limit = timed.value && Number.isFinite(parsed) ? parsed : 0
  showExamSetup.value = false
  openQuiz({
    bankKey: props.bankKey,
    mode: 'exam',
    source: 'all',
    count: count.value,
    order: order.value,
    limit,
  })
}

async function confirmDelete(): Promise<void> {
  showDelete.value = false
  await deleteBank(props.bankKey)
  goBack({ name: 'banks' })
}

function restoreSlash(qid: string): void {
  void unslash(props.bankKey, qid)
}
</script>

<template>
  <div class="screen overlay-page">
    <AppBar
      :title="bank?.name ?? '题库详情'"
      show-back
      @back="goBack({ name: 'banks' })"
    >
      <template #actions>
        <button
          v-if="bank"
          type="button"
          class="icon-btn"
          aria-label="删除题库"
          @click="showDelete = true"
        >
          <Icon name="delete" :size="24" />
        </button>
      </template>
    </AppBar>

    <div v-if="!bank" class="screen-body empty-state">
      <p>题库不存在或已删除</p>
    </div>

    <div v-else class="screen-body scroll-view bank-detail-body">
      <p v-if="bank.description" class="bank-detail-desc">{{ bank.description }}</p>
      <p class="bank-detail-meta">
        共 {{ bank.questionCount }} 题<template v-if="bank.lastIndex >= 0">
          · 上次刷到第 {{ bank.lastIndex + 1 }} 题</template>
      </p>

      <div class="bank-detail-actions">
        <button type="button" class="mi-btn primary block" @click="startQuiz('practice', 'all', 'seq')">
          {{ bank.lastIndex >= 0 ? '顺序练习（继续上次）' : '顺序练习' }}
        </button>
        <button type="button" class="mi-btn block" @click="startQuiz('practice', 'all', 'random')">
          随机练习
        </button>
        <button type="button" class="mi-btn block" @click="startQuiz('recite', 'all', 'seq')">
          背题模式（直接看答案）
        </button>
        <button type="button" class="mi-btn primary-variant block" @click="showExamSetup = true">
          模拟考试
        </button>
      </div>

      <div class="slashed-section">
        <h2 class="section-title">已斩题目（{{ slashes.length }}）</h2>
        <p class="muted-text">斩掉的题不会出现在顺序/随机练习中</p>
        <p v-if="slashes.length === 0" class="muted-text slashed-empty">暂无</p>
        <div v-else class="slashed-card">
          <div v-for="item in slashes" :key="item.qid" class="slashed-row">
            <span class="slashed-qid">{{ item.qid }}</span>
            <button type="button" class="text-btn" @click="restoreSlash(item.qid)">恢复</button>
          </div>
        </div>
      </div>
    </div>

    <ModalDialog
      :show="showExamSetup"
      title="模拟考试组卷"
      @update:show="(visible) => { showExamSetup = visible }"
    >
      <div class="exam-setup">
        <p class="field-label">题量</p>
        <label
          v-for="option in countOptions"
          :key="option"
          class="radio-row"
          @click="count = option"
        >
          <span class="radio" :class="{ checked: count === option }" aria-hidden="true"></span>
          <span>{{ option === -1 ? `全部（${examTotal} 题）` : `${option} 题` }}</span>
        </label>

        <p class="field-label">抽题方式</p>
        <div class="radio-inline">
          <label class="radio-row" @click="order = 'random'">
            <span class="radio" :class="{ checked: order === 'random' }" aria-hidden="true"></span>
            <span>随机抽题</span>
          </label>
          <label class="radio-row" @click="order = 'seq'">
            <span class="radio" :class="{ checked: order === 'seq' }" aria-hidden="true"></span>
            <span>顺序出题</span>
          </label>
        </div>

        <div class="timed-row">
          <button
            type="button"
            class="switch"
            :class="{ on: timed }"
            role="switch"
            :aria-checked="timed"
            aria-label="限时"
            @click="timed = !timed"
          >
            <span class="switch-knob"></span>
          </button>
          <span>限时</span>
          <template v-if="timed">
            <input
              class="minutes-input"
              inputmode="numeric"
              pattern="[0-9]*"
              :value="minutes"
              aria-label="考试时长（分钟）"
              @input="onMinutesInput"
            />
            <span>分钟</span>
          </template>
        </div>
      </div>

      <template #actions>
        <button type="button" class="text-btn" @click="showExamSetup = false">取消</button>
        <button type="button" class="text-btn" @click="startExam">开始考试</button>
      </template>
    </ModalDialog>

    <ModalDialog
      :show="showDelete"
      title="删除题库？"
      :summary="bank ? `将删除「${bank.name}」及其全部题目，刷题记录会保留但不再显示。` : ''"
      @update:show="(visible) => { showDelete = visible }"
    >
      <template #actions>
        <button type="button" class="text-btn" @click="showDelete = false">取消</button>
        <button type="button" class="text-btn danger" @click="confirmDelete">删除</button>
      </template>
    </ModalDialog>
  </div>
</template>