<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import {
  ElAlert, ElButton, ElDialog, ElForm, ElFormItem, ElInput, ElInputNumber, ElMessage, ElOption,
  ElPagination, ElSelect, ElTable, ElTableColumn, ElTabPane, ElTabs, ElTag, vLoading,
} from 'element-plus'
import type { FormRules } from 'element-plus'
import { DCaret, Download, Plus, Search } from '@element-plus/icons-vue'
import { zipperOptionTypeLabels, zippersApi } from '../../api/zippers'
import type {
  ZipperOptionFields,
  ZipperOptionFilter,
  ZipperOptionRecord,
  ZipperOptionType,
} from '../../api/zippers'
import { canWrite } from '../../auth'
import StatusSwitch from '../../components/StatusSwitch.vue'
import { useBaseConfig } from './useBaseConfig'

const activeType = ref<ZipperOptionType>('BRAND')
const activeTypeLabel = computed(() => zipperOptionTypeLabels[activeType.value])

const typeMeta: Record<
  ZipperOptionType,
  { columnLabel: string; searchPlaceholder: string; inputPlaceholder: string; tagType: 'primary' | 'success' | 'warning' | 'info' }
> = {
  BRAND: {
    columnLabel: '拉链品牌',
    searchPlaceholder: '输入拉链品牌或备注',
    inputPlaceholder: '如 YKK、RIRI、SBS（浔兴）',
    tagType: 'primary',
  },
  MATERIAL: {
    columnLabel: '拉链材质',
    searchPlaceholder: '输入拉链材质或备注',
    inputPlaceholder: '如 尼龙、尼龙隐形、尼龙防水、树脂、金属',
    tagType: 'success',
  },
  SLIDER: {
    columnLabel: '拉头型号',
    searchPlaceholder: '输入拉头型号或备注',
    inputPlaceholder: '如 DA、DA8、DAL',
    tagType: 'warning',
  },
  TEETH_COLOR: {
    columnLabel: '拉齿颜色',
    searchPlaceholder: '输入拉齿颜色或备注',
    inputPlaceholder: '如 青古铜、黑古铜、亮银色',
    tagType: 'info',
  },
}

const activeMeta = computed(() => typeMeta[activeType.value])

const filters = reactive<ZipperOptionFilter>({
  keyword: '',
  optionType: 'BRAND',
  disabled: false,
})

const fields = reactive<ZipperOptionFields>({
  optionType: 'BRAND',
  value: '',
  sortOrder: 0,
  remark: '',
})

const rules: FormRules<ZipperOptionFields> = {
  value: [{ required: true, whitespace: true, message: '请输入名称', trigger: 'blur' }],
  sortOrder: [{ required: true, type: 'number', message: '请输入排序号', trigger: 'change' }],
}

const {
  tableArea, rows, page, size, total, loading, loadError, exporting, actionInProgress,
  editorOpen, editingId, editor, saving, formError,
  applyFilters, changePage, openEditor, save, changeRow, exportRows, loadRows,
} = useBaseConfig({
  api: zippersApi,
  rowLabel: (row) => `${zipperOptionTypeLabels[row.optionType]} · ${row.value}`,
  title: '拉链配置',
  filename: '拉链配置.csv',
  getFilters: () => ({
    ...filters,
    optionType: activeType.value,
    keyword: filters.keyword.trim(),
  }),
  getFields: () => ({
    optionType: fields.optionType,
    value: fields.value.trim(),
    sortOrder: fields.sortOrder,
    remark: fields.remark.trim(),
  }),
  resetFields(row) {
    Object.assign(fields, {
      optionType: row?.optionType ?? activeType.value,
      value: row?.value ?? '',
      sortOrder: row?.sortOrder ?? (total.value + 1),
      remark: row?.remark ?? '',
    })
  },
})

const reordering = ref(false)
const draggingRow = ref<ZipperOptionRecord>()
const dropTargetId = ref<number>()
const dropPosition = ref<'before' | 'after'>('before')

const canDragReorder = computed(
  () => canWrite('zippers') && !loading.value && !reordering.value && !actionInProgress.value,
)

function rowClassName({ row }: { row: ZipperOptionRecord }) {
  const classes: string[] = []
  if (draggingRow.value?.id === row.id) classes.push('is-dragging-row')
  if (dropTargetId.value === row.id) {
    classes.push(dropPosition.value === 'before' ? 'drop-target-before' : 'drop-target-after')
  }
  return classes.join(' ')
}

function onDragStart(event: DragEvent, row: ZipperOptionRecord) {
  if (!canDragReorder.value) {
    event.preventDefault()
    return
  }
  draggingRow.value = row
  dropTargetId.value = undefined
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = 'move'
    event.dataTransfer.setData('text/plain', String(row.id))
  }
}

function resolveTargetRowFromEvent(event: DragEvent): { row: ZipperOptionRecord; tr: HTMLElement } | undefined {
  const target = event.target as HTMLElement | null
  const tr = target?.closest('tr.el-table__row') as HTMLElement | null
  if (!tr) return undefined
  const handle = tr.querySelector<HTMLElement>('[data-row-id]')
  if (!handle?.dataset.rowId) return undefined
  const id = Number(handle.dataset.rowId)
  if (!Number.isFinite(id)) return undefined
  const row = rows.value.find((item) => item.id === id)
  return row ? { row, tr } : undefined
}

function onTableDragOver(event: DragEvent) {
  const source = draggingRow.value
  if (!source) return
  const resolved = resolveTargetRowFromEvent(event)
  if (!resolved || resolved.row.id === source.id) {
    dropTargetId.value = undefined
    return
  }
  event.preventDefault()
  if (event.dataTransfer) {
    event.dataTransfer.dropEffect = 'move'
  }
  const rect = resolved.tr.getBoundingClientRect()
  dropTargetId.value = resolved.row.id
  dropPosition.value = event.clientY < rect.top + rect.height / 2 ? 'before' : 'after'
}

function onTableDragLeave(event: DragEvent) {
  const currentTarget = event.currentTarget as HTMLElement | null
  const related = event.relatedTarget as Node | null
  if (currentTarget && related && currentTarget.contains(related)) return
  dropTargetId.value = undefined
}

async function onTableDrop(event: DragEvent) {
  const source = draggingRow.value
  const targetId = dropTargetId.value
  const position = dropPosition.value
  onDragEnd()
  if (!source || targetId === undefined || source.id === targetId) return
  event.preventDefault()

  const list = [...rows.value]
  const fromIndex = list.findIndex((item) => item.id === source.id)
  const rawTargetIndex = list.findIndex((item) => item.id === targetId)
  if (fromIndex < 0 || rawTargetIndex < 0) return

  const [moved] = list.splice(fromIndex, 1)
  if (!moved) return
  let insertIndex = list.findIndex((item) => item.id === targetId)
  if (insertIndex < 0) return
  if (position === 'after') {
    insertIndex += 1
  }
  if (insertIndex === fromIndex) return
  list.splice(insertIndex, 0, moved)

  const sortSlots = rows.value.map((item) => item.sortOrder).sort((a, b) => a - b)
  rows.value = list.map((item, idx) => ({
    ...item,
    sortOrder: sortSlots[idx] ?? idx + 1,
  }))

  reordering.value = true
  try {
    await zippersApi.reorder(activeType.value, list.map((item) => item.id))
    ElMessage.success('顺序已更新')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '更新顺序失败')
    await loadRows()
  } finally {
    reordering.value = false
  }
}

function onDragEnd() {
  draggingRow.value = undefined
  dropTargetId.value = undefined
}

function onTabChange(name: string | number) {
  const valid: ZipperOptionType[] = ['BRAND', 'MATERIAL', 'SLIDER', 'TEETH_COLOR']
  activeType.value = valid.includes(name as ZipperOptionType) ? (name as ZipperOptionType) : 'BRAND'
  filters.optionType = activeType.value
  applyFilters()
}

function resetFilters() {
  Object.assign(filters, {
    keyword: '',
    optionType: activeType.value,
    disabled: false,
  })
  applyFilters()
}
</script>

<template>
  <section class="config-page" aria-labelledby="page-title">
    <div class="page-heading">
      <h1 id="page-title">拉链</h1>
      <ElButton v-if="canWrite('zippers')" type="primary" :icon="Plus" @click="openEditor()">
        新增{{ activeTypeLabel }}
      </ElButton>
    </div>

    <div class="config-panel">
      <ElTabs v-model="activeType" class="category-tabs" @tab-change="onTabChange">
        <ElTabPane label="品牌" name="BRAND" />
        <ElTabPane label="材质" name="MATERIAL" />
        <ElTabPane label="拉头" name="SLIDER" />
        <ElTabPane label="拉齿颜色" name="TEETH_COLOR" />
      </ElTabs>

      <ElForm class="filters" :inline="true" aria-label="筛选拉链配置" @submit.prevent="applyFilters">
        <ElFormItem label="关键词">
          <ElInput
            v-model="filters.keyword"
            :placeholder="activeMeta.searchPlaceholder"
            clearable
            maxlength="120"
          />
        </ElFormItem>
        <ElFormItem label="状态">
          <ElSelect v-model="filters.disabled" placeholder="全部状态" clearable :value-on-clear="undefined">
            <ElOption label="已启用" :value="false" />
            <ElOption label="已停用" :value="true" />
          </ElSelect>
        </ElFormItem>
        <div class="filter-actions">
          <ElButton :icon="Search" native-type="submit" type="primary">查询</ElButton>
          <ElButton @click="resetFilters">重置</ElButton>
        </div>
      </ElForm>

      <div class="table-toolbar">
        <div class="toolbar-heading">
          <h2>{{ activeTypeLabel }}列表</h2>
          <span v-if="canWrite('zippers')" class="drag-hint">按住左侧图标可拖动调整顺序</span>
        </div>
        <ElButton :icon="Download" :loading="exporting" :disabled="!total || loading" @click="exportRows">
          导出 CSV
        </ElButton>
      </div>

      <div
        ref="tableArea"
        class="table-area"
        @dragover="onTableDragOver"
        @dragleave="onTableDragLeave"
        @drop="onTableDrop"
      >
        <ElAlert v-if="loadError" type="error" :title="loadError" :closable="false" show-icon class="feedback" />
        <ElTable
          v-else
          :key="activeType"
          v-loading="loading || reordering"
          :data="rows"
          :empty-text="`暂无符合条件的${activeTypeLabel}`"
          :row-class-name="rowClassName"
          row-key="id"
          table-layout="fixed"
          :aria-label="`${activeTypeLabel}列表`"
          @row-dblclick="(row) => openEditor(row as ZipperOptionRecord)"
        >
          <ElTableColumn prop="value" :label="activeMeta.columnLabel" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">
              <span
                v-if="canWrite('zippers')"
                class="drag-handle"
                :data-row-id="row.id"
                :draggable="canDragReorder"
                title="按住拖动调整顺序"
                @dragstart="onDragStart($event, row as ZipperOptionRecord)"
                @dragend="onDragEnd"
              >
                <DCaret class="drag-icon" />
              </span>
              <span class="record-code">{{ row.value }}</span>
            </template>
          </ElTableColumn>
          <ElTableColumn prop="sortOrder" label="排序号" width="110" align="right" />
          <ElTableColumn prop="remark" label="备注" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">{{ row.remark || '—' }}</template>
          </ElTableColumn>
          <ElTableColumn label="状态" width="84" align="center">
            <template #default="{ row }">
              <StatusSwitch
                :model-value="!row.disabled"
                :disabled="!canWrite('zippers') || actionInProgress"
                @change="changeRow(row as ZipperOptionRecord)"
              />
            </template>
          </ElTableColumn>
          <ElTableColumn label="最后修改日期" width="172">
            <template #default="{ row }">
              {{ row.updatedAt ? row.updatedAt.slice(0, 19).replace('T', ' ') : '' }}
            </template>
          </ElTableColumn>
          <ElTableColumn label="操作" :width="canWrite('zippers') ? 116 : 76">
            <template #default="{ row }">
              <ElButton link type="primary" @click="openEditor(row as ZipperOptionRecord)">详情</ElButton>
              <ElButton
                v-if="canWrite('zippers')"
                link
                type="danger"
                :disabled="actionInProgress"
                @click.stop="changeRow(row as ZipperOptionRecord, true)"
                @dblclick.stop
              >
                删除
              </ElButton>
            </template>
          </ElTableColumn>
        </ElTable>
      </div>

      <footer class="table-footer">
        <ElPagination
          :current-page="page"
          :page-size="size"
          :total="total"
          :pager-count="5"
          layout="total, prev, pager, next"
          size="small"
          background
          @update:current-page="changePage"
        />
      </footer>
    </div>

    <ElDialog
      v-model="editorOpen"
      :title="editingId === undefined ? `新增${activeTypeLabel}` : canWrite('zippers') ? `编辑${activeTypeLabel}` : `${activeTypeLabel}详情`"
      width="min(520px, calc(100% - 32px))"
      :close-on-click-modal="false"
      :close-on-press-escape="!saving"
      :show-close="!saving"
      destroy-on-close
    >
      <ElAlert v-if="formError" type="error" :title="formError" :closable="false" show-icon class="feedback" />
      <ElForm
        ref="editor"
        :model="fields"
        :rules="rules"
        label-position="top"
        :disabled="saving || (editingId !== undefined && !canWrite('zippers'))"
        @submit.prevent="(editingId === undefined || canWrite('zippers')) && save()"
      >
        <ElFormItem label="类型">
          <ElTag :type="typeMeta[fields.optionType].tagType" effect="light">
            {{ zipperOptionTypeLabels[fields.optionType] }}
          </ElTag>
        </ElFormItem>
        <ElFormItem :label="typeMeta[fields.optionType].columnLabel" prop="value">
          <ElInput
            v-model.trim="fields.value"
            maxlength="100"
            :placeholder="typeMeta[fields.optionType].inputPlaceholder"
          />
        </ElFormItem>
        <ElFormItem label="排序号" prop="sortOrder">
          <ElInputNumber
            v-model="fields.sortOrder"
            :min="0"
            :max="999999"
            :precision="0"
            controls-position="right"
            style="width: 100%"
          />
        </ElFormItem>
        <ElFormItem label="备注" prop="remark">
          <ElInput v-model="fields.remark" maxlength="255" placeholder="选填备注" />
        </ElFormItem>
        <div class="editor-actions">
          <ElButton :disabled="saving" @click="editorOpen = false">
            {{ editingId !== undefined && !canWrite('zippers') ? '关闭' : '取消' }}
          </ElButton>
          <ElButton v-if="editingId === undefined || canWrite('zippers')" type="primary" native-type="submit" :loading="saving">
            保存
          </ElButton>
        </div>
      </ElForm>
    </ElDialog>
  </section>
</template>

<style scoped src="./baseConfig.css"></style>
<style scoped>
.category-tabs {
  margin-bottom: 12px;
}

.category-tabs :deep(.el-tabs__header) {
  margin-bottom: 0;
}

.toolbar-heading {
  display: flex;
  align-items: baseline;
  gap: 10px;
}

.drag-hint {
  font-size: 12px;
  color: #7c8da5;
}

.drag-handle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  margin-right: 6px;
  vertical-align: middle;
  border-radius: 4px;
  color: #8a9bb2;
  cursor: grab;
  transition: background-color 0.15s ease, color 0.15s ease;
}

.drag-handle:hover {
  background-color: #eef4fe;
  color: #2563eb;
}

.drag-handle:active {
  cursor: grabbing;
}

.drag-icon {
  width: 14px;
  height: 14px;
}

.config-panel :deep(.is-dragging-row) {
  opacity: 0.45;
}

.config-panel :deep(.drop-target-before td) {
  box-shadow: inset 0 2px 0 0 #2563eb;
}

.config-panel :deep(.drop-target-after td) {
  box-shadow: inset 0 -2px 0 0 #2563eb;
}
</style>
