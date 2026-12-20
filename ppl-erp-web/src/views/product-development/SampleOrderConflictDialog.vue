<script setup lang="ts">
import { computed, reactive, watch } from 'vue'
import {
  ElAlert,
  ElButton,
  ElDialog,
  ElRadioButton,
  ElRadioGroup,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus'
import type { SampleOrderConflictItem, SampleOrderConflictPayload } from '../../api/sampleOrders'
import type { ConflictChoice } from './sampleOrderModel'

const props = defineProps<{
  modelValue: boolean
  orderLabel?: string
  conflictPayload: SampleOrderConflictPayload | null
  submitting?: boolean
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  resolve: [choices: Record<string, ConflictChoice>]
  useLatest: []
}>()

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value),
})

const choices = reactive<Record<string, ConflictChoice>>({})

const conflicts = computed<SampleOrderConflictItem[]>(() => props.conflictPayload?.conflicts ?? [])

const otherOperator = computed(() => {
  const first = conflicts.value[0]?.serverUpdatedBy?.trim()
  if (first) return first
  return props.conflictPayload?.latest?.form?.updatedBy?.trim() || '其他用户'
})

const otherUpdatedAt = computed(() => {
  const first = conflicts.value[0]?.serverUpdatedAt?.trim()
  if (first) return first
  return props.conflictPayload?.latest?.form?.updatedAt?.trim() || ''
})

watch(
  () => props.conflictPayload,
  (payload) => {
    for (const key of Object.keys(choices)) {
      delete choices[key]
    }
    if (!payload) return
    for (const item of payload.conflicts) {
      choices[item.conflictId] = 'server'
    }
  },
  { immediate: true },
)

function chooseAll(choice: ConflictChoice) {
  for (const item of conflicts.value) {
    choices[item.conflictId] = choice
  }
}

function formatDisplayValue(val: string): string {
  return val && val.trim() ? val : '（空）'
}

function onConfirmResolve() {
  emit('resolve', { ...choices })
}

function onUseLatest() {
  emit('useLatest')
}
</script>

<template>
  <ElDialog
    v-model="visible"
    :title="`并发修改冲突确认${orderLabel ? ` - ${orderLabel}` : ''}`"
    width="920px"
    top="6vh"
    :close-on-click-modal="false"
    destroy-on-close
  >
    <div class="conflict-body">
      <ElAlert
        type="warning"
        :closable="false"
        show-icon
        :title="`检测到 ${otherOperator}${otherUpdatedAt ? ` 于 ${otherUpdatedAt}` : ''} 修改了同一字段`"
        description="未冲突的其他字段已自动保留双方修改；请针对下方同时修改的冲突项选择需要保留的内容，确认后将合并保存。"
      />

      <div class="conflict-toolbar">
        <span class="conflict-count">共 {{ conflicts.length }} 项冲突需要确认</span>
        <div class="conflict-quick-actions">
          <ElButton size="small" plain @click="chooseAll('server')">全部采用对方最新</ElButton>
          <ElButton size="small" type="primary" plain @click="chooseAll('local')">全部保留我的修改</ElButton>
        </div>
      </div>

      <ElTable
        :data="conflicts"
        border
        stripe
        size="small"
        max-height="420"
        class="conflict-table"
      >
        <ElTableColumn label="位置 / 字段" min-width="175">
          <template #default="{ row }">
            <div class="conflict-field-cell">
              <ElTag size="small" type="info" effect="plain">{{ row.section }}</ElTag>
              <span class="conflict-field-name">{{ row.field }}</span>
            </div>
          </template>
        </ElTableColumn>

        <ElTableColumn label="打开时原值" min-width="130">
          <template #default="{ row }">
            <span class="val-text val-base">{{ formatDisplayValue(row.baseValue) }}</span>
          </template>
        </ElTableColumn>

        <ElTableColumn :label="`对方最新（${otherOperator}）`" min-width="160">
          <template #default="{ row }">
            <span
              class="val-text val-server"
              :class="{ 'is-selected': choices[row.conflictId] === 'server' }"
            >
              {{ formatDisplayValue(row.serverValue) }}
            </span>
          </template>
        </ElTableColumn>

        <ElTableColumn label="我的修改" min-width="160">
          <template #default="{ row }">
            <span
              class="val-text val-local"
              :class="{ 'is-selected': choices[row.conflictId] === 'local' }"
            >
              {{ formatDisplayValue(row.localValue) }}
            </span>
          </template>
        </ElTableColumn>

        <ElTableColumn label="保留方案" width="185" align="center" fixed="right">
          <template #default="{ row }">
            <ElRadioGroup v-model="choices[row.conflictId]" size="small">
              <ElRadioButton value="server">采用最新</ElRadioButton>
              <ElRadioButton value="local">保留我的</ElRadioButton>
            </ElRadioGroup>
          </template>
        </ElTableColumn>
      </ElTable>
    </div>

    <template #footer>
      <div class="conflict-footer">
        <ElButton size="small" :disabled="submitting" @click="visible = false">取消</ElButton>
        <ElButton size="small" type="warning" plain :disabled="submitting" @click="onUseLatest">
          放弃本地修改并加载最新
        </ElButton>
        <ElButton size="small" type="primary" :loading="submitting" @click="onConfirmResolve">
          确认合并并保存
        </ElButton>
      </div>
    </template>
  </ElDialog>
</template>

<style scoped>
.conflict-body {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.conflict-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.conflict-count {
  font-size: 13px;
  color: #475569;
  font-weight: 500;
}

.conflict-quick-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.conflict-field-cell {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.conflict-field-name {
  font-weight: 600;
  color: #1e293b;
}

.val-text {
  display: inline-block;
  font-size: 12px;
  line-height: 1.45;
  word-break: break-word;
  padding: 2px 6px;
  border-radius: 4px;
}

.val-base {
  color: #64748b;
}

.val-server {
  color: #9a3412;
  background: #fff7ed;
}

.val-server.is-selected {
  outline: 1.5px solid #ea580c;
  font-weight: 600;
}

.val-local {
  color: #1d4ed8;
  background: #eff6ff;
}

.val-local.is-selected {
  outline: 1.5px solid #2563eb;
  font-weight: 600;
}

.conflict-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
</style>
