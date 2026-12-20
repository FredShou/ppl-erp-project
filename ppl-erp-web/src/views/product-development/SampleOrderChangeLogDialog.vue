<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import {
  ElButton,
  ElDialog,
  ElEmpty,
  ElMessage,
  ElOption,
  ElPagination,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag,
} from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { sampleOrdersApi } from '../../api/sampleOrders'
import type { SampleOrderChangeItem, SampleOrderChangeLog } from '../../api/sampleOrders'

const props = defineProps<{
  modelValue: boolean
  orderId: number | null | undefined
  orderLabel?: string
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
}>()

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value),
})

const dialogTitle = computed(() => {
  const label = props.orderLabel?.trim()
  return label ? `改动日志 - ${label}` : '样板单改动日志'
})

const records = ref<SampleOrderChangeLog[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(20)
const loading = ref(false)
const sectionFilter = ref('')
const expandedIds = ref<Set<number>>(new Set())
let controller: AbortController | undefined

const sectionOptions = [
  { label: '全部模块', value: '' },
  { label: '主表', value: '主表' },
  { label: '款式', value: '款式' },
  { label: '物料单', value: '物料单' },
  { label: '图片', value: '图片' },
  { label: '生产指令', value: '生产指令' },
]

function actionTagType(action: string): 'primary' | 'success' | 'warning' | 'info' {
  switch (action) {
    case 'CREATE':
      return 'success'
    case 'SAVE_DRAFT':
    case 'UPDATE_DRAFT':
      return 'warning'
    case 'PROMOTE':
      return 'primary'
    default:
      return 'info'
  }
}

function changeTypeTag(changeType: string): { label: string; type: 'success' | 'warning' | 'danger' | 'info' } {
  switch (changeType) {
    case 'ADD':
      return { label: '新增', type: 'success' }
    case 'REMOVE':
      return { label: '删除', type: 'danger' }
    case 'UPDATE':
      return { label: '修改', type: 'warning' }
    default:
      return { label: changeType || '变更', type: 'info' }
  }
}

function filteredChanges(log: SampleOrderChangeLog): SampleOrderChangeItem[] {
  if (!sectionFilter.value) {
    return log.changes ?? []
  }
  return (log.changes ?? []).filter((item) => item.section === sectionFilter.value)
}

const filteredRecords = computed(() => {
  if (!sectionFilter.value) {
    return records.value
  }
  return records.value.filter((log) => filteredChanges(log).length > 0)
})

function isExpanded(id: number): boolean {
  return expandedIds.value.has(id)
}

function toggleExpand(id: number) {
  const next = new Set(expandedIds.value)
  if (next.has(id)) {
    next.delete(id)
  } else {
    next.add(id)
  }
  expandedIds.value = next
}

async function fetchLogs(targetPage = page.value) {
  if (!props.orderId) {
    records.value = []
    total.value = 0
    return
  }
  controller?.abort()
  const current = new AbortController()
  controller = current
  loading.value = true
  try {
    const result = await sampleOrdersApi.changeLogs(props.orderId, targetPage, pageSize.value, current.signal)
    if (current.signal.aborted) return
    records.value = result.records
    total.value = result.total
    page.value = targetPage
    // 默认展开当前页前 3 条有明细的日志
    const defaultOpen = new Set<number>()
    result.records.slice(0, 3).forEach((item) => {
      if (item.changes && item.changes.length > 0) {
        defaultOpen.add(item.id)
      }
    })
    expandedIds.value = defaultOpen
  } catch (error) {
    if (current.signal.aborted || (error instanceof DOMException && error.name === 'AbortError')) return
    ElMessage.error(error instanceof Error ? error.message : '加载改动日志失败')
  } finally {
    if (controller === current) {
      loading.value = false
    }
  }
}

function onPageChange(nextPage: number) {
  void fetchLogs(nextPage)
}

function onSizeChange(nextSize: number) {
  pageSize.value = nextSize
  void fetchLogs(1)
}

watch(
  () => [props.modelValue, props.orderId] as const,
  ([open, orderId]) => {
    if (open && orderId) {
      sectionFilter.value = ''
      void fetchLogs(1)
    } else if (!open) {
      controller?.abort()
    }
  },
  { immediate: true },
)

onBeforeUnmount(() => {
  controller?.abort()
})
</script>

<template>
  <ElDialog
    v-model="visible"
    :title="dialogTitle"
    width="920px"
    top="6vh"
    destroy-on-close
    class="change-log-dialog"
  >
    <div class="log-toolbar">
      <div class="log-toolbar-left">
        <span class="log-count">共 {{ total }} 条记录</span>
        <ElSelect v-model="sectionFilter" size="small" class="section-filter" placeholder="按模块筛选">
          <ElOption
            v-for="opt in sectionOptions"
            :key="opt.value"
            :label="opt.label"
            :value="opt.value"
          />
        </ElSelect>
      </div>
      <ElButton size="small" :icon="Refresh" :loading="loading" @click="fetchLogs()">刷新</ElButton>
    </div>

    <div v-loading="loading" class="log-body">
      <ElEmpty
        v-if="!loading && filteredRecords.length === 0"
        :description="sectionFilter ? `当前页无「${sectionFilter}」相关的改动记录` : '暂无改动日志'"
        :image-size="72"
      />

      <div v-else class="log-list">
        <article v-for="log in filteredRecords" :key="log.id" class="log-card">
          <header class="log-card-header">
            <div class="log-card-title">
              <ElTag size="small" :type="actionTagType(log.action)" effect="light">
                {{ log.actionLabel || log.action }}
              </ElTag>
              <span class="log-summary">{{ log.summary }}</span>
            </div>
            <div class="log-card-meta">
              <span class="log-operator">操作人：{{ log.operator }}</span>
              <span class="log-time">{{ log.createdAt }}</span>
              <ElButton
                v-if="filteredChanges(log).length > 0"
                link
                type="primary"
                size="small"
                @click="toggleExpand(log.id)"
              >
                {{ isExpanded(log.id) ? '收起明细' : `展开明细 (${filteredChanges(log).length})` }}
              </ElButton>
            </div>
          </header>

          <div v-if="isExpanded(log.id) && filteredChanges(log).length > 0" class="log-card-detail">
            <ElTable :data="filteredChanges(log)" border size="small" class="changes-table">
              <ElTableColumn prop="section" label="模块" width="90" align="center" />
              <ElTableColumn prop="field" label="变更项" min-width="180" show-overflow-tooltip />
              <ElTableColumn label="类型" width="76" align="center">
                <template #default="{ row }">
                  <ElTag
                    size="small"
                    :type="changeTypeTag((row as SampleOrderChangeItem).changeType).type"
                    effect="plain"
                  >
                    {{ changeTypeTag((row as SampleOrderChangeItem).changeType).label }}
                  </ElTag>
                </template>
              </ElTableColumn>
              <ElTableColumn prop="oldValue" label="修改前" min-width="180">
                <template #default="{ row }">
                  <span class="val-cell val-old">{{ (row as SampleOrderChangeItem).oldValue || '-' }}</span>
                </template>
              </ElTableColumn>
              <ElTableColumn prop="newValue" label="修改后" min-width="180">
                <template #default="{ row }">
                  <span class="val-cell val-new">{{ (row as SampleOrderChangeItem).newValue || '-' }}</span>
                </template>
              </ElTableColumn>
            </ElTable>
          </div>
        </article>
      </div>
    </div>

    <div class="log-footer">
      <ElPagination
        v-model:current-page="page"
        v-model:page-size="pageSize"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        size="small"
        @current-change="onPageChange"
        @size-change="onSizeChange"
      />
    </div>
  </ElDialog>
</template>

<style scoped>
.log-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.log-toolbar-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.log-count {
  font-size: 13px;
  color: #4b5563;
}

.section-filter {
  width: 140px;
}

.log-body {
  min-height: 220px;
  max-height: 60vh;
  overflow-y: auto;
  padding-right: 4px;
}

.log-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.log-card {
  border: 1px solid #e5e7eb;
  border-radius: 6px;
  background: #ffffff;
  overflow: hidden;
}

.log-card-header {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px 16px;
  padding: 10px 12px;
  background: #f9fafb;
}

.log-card-title {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex: 1;
}

.log-summary {
  font-size: 13px;
  font-weight: 500;
  color: #1f2937;
  word-break: break-word;
}

.log-card-meta {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 12px;
  color: #6b7280;
  white-space: nowrap;
}

.log-card-detail {
  padding: 10px 12px;
  border-top: 1px solid #eef0f3;
}

.val-cell {
  font-size: 12px;
  white-space: pre-wrap;
  word-break: break-word;
}

.val-old {
  color: #6b7280;
}

.val-new {
  color: #111827;
  font-weight: 500;
}

.log-footer {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}
</style>
