<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import {
  ElAlert, ElButton, ElCheckbox, ElDialog, ElForm, ElFormItem, ElInput, ElPagination, ElSelect, ElOption,
  ElMessage, ElMessageBox,
} from 'element-plus'
import type { FormRules } from 'element-plus'
import { Download, Plus, Search } from '@element-plus/icons-vue'
import { actionCodesApi } from '../../api/actionCodes'
import type { ActionCode, ActionCodeDraft, ActionCodeFields, ActionCodeFilter } from '../../api/actionCodes'
import { canWrite } from '../../auth'
import { useBaseConfig } from './useBaseConfig'
import ActionCodeSheet from './ActionCodeSheet.vue'

const filters = reactive<ActionCodeFilter>({ keyword: '', category: '', disabled: false })
const emptyDraft: ActionCodeDraft = {
  category: '', actionGroup: '', sourceSequence: '', description: '', shortName: '', code: '',
  tmu: '', minutes: '', motionElements: '', applicationScope: '',
}
const draft = reactive<ActionCodeDraft>({ ...emptyDraft })
const selection = ref(new Set<number>())
const deletingSelected = ref(false)
const writable = computed(() => canWrite('action-codes'))
const rules: FormRules<ActionCodeDraft> = {
  category: [{ required: true, whitespace: true, message: '请输入动作分类', trigger: 'blur' }],
  code: [{ required: true, whitespace: true, message: '请输入动作代码', trigger: 'blur' }],
}

const {
  tableArea, rows, page, total, loading, loadError, exporting,
  editorOpen, editingId, editor, saving, formError,
  applyFilters, changePage, openEditor, save, changeRow, exportRows,
} = useBaseConfig({
  api: actionCodesApi, rowLabel: (row) => row.code, title: '动作代码', filename: '动作代码.csv',
  paginateByLayout: true,
  getFilters: () => ({ ...filters, keyword: filters.keyword.trim(), category: filters.category.trim() }),
  getFields: (): ActionCodeFields => ({
    category: draft.category.trim(), actionGroup: draft.actionGroup.trim(), sourceSequence: optionalNumber(draft.sourceSequence),
    description: draft.description.trim(), shortName: draft.shortName.trim(), code: draft.code.trim().toUpperCase(),
    tmu: optionalNumber(draft.tmu), minutes: optionalNumber(draft.minutes), motionElements: draft.motionElements.trim(), applicationScope: draft.applicationScope.trim(),
  }),
  resetFields(row) {
    Object.assign(draft, row ? {
      category: row.category, actionGroup: row.actionGroup, sourceSequence: row.sourceSequence?.toString() ?? '', description: row.description,
      shortName: row.shortName, code: row.code, tmu: row.tmu ?? '', minutes: row.minutes ?? '', motionElements: row.motionElements, applicationScope: row.applicationScope,
    } : emptyDraft)
  },
})

function optionalNumber(value: string) { return value.trim() === '' ? null : Number(value) }

const section = ref<HTMLElement>()
const footer = ref<HTMLElement>()
const probe = ref<HTMLDivElement>()
const compact = ref(false)
const pageEnds = ref<number[]>([])
const pageRows = computed(() => rows.value.slice(pageEnds.value[page.value - 2] ?? 0, pageEnds.value[page.value - 1] ?? 0))
const selectedRows = computed(() => rows.value.filter(row => selection.value.has(row.id)))
const pageSelection = computed(() => pageRows.value.filter(row => selection.value.has(row.id)).length)
let resizeObserver: ResizeObserver | undefined

type RowHeight = { data: number; category: number; group: number }

function measureRow(row: HTMLTableRowElement): RowHeight {
  if (compact.value) return { data: row.getBoundingClientRect().height, category: 0, group: 0 }

  const height = { data: 36, category: 0, group: 0 }
  for (const cell of row.cells) {
    const content = Math.ceil(cell.firstElementChild?.getBoundingClientRect().height ?? 0) + 1
    if (cell.classList.contains('category-cell')) height.category = content
    else if (cell.classList.contains('group-cell')) height.group = content
    else height.data = Math.max(height.data, content)
  }
  return height
}

function pageHeight(start: number, end: number, heights: RowHeight[]) {
  let height = 0
  while (start < end) {
    const first = rows.value[start]
    const categoryLabelHeight = heights[start].category
    let categoryHeight = 0
    do {
      const group = rows.value[start].actionGroup
      const groupLabelHeight = heights[start].group
      let groupHeight = 0
      do {
        groupHeight += heights[start++].data
      } while (start < end && rows.value[start].category === first.category && rows.value[start].actionGroup === group)
      categoryHeight += Math.max(groupHeight, groupLabelHeight)
    } while (start < end && rows.value[start].category === first.category)
    height += Math.max(categoryHeight, categoryLabelHeight)
  }
  return height
}

function measurePages() {
  const area = tableArea.value
  const root = section.value
  const table = probe.value?.querySelector('table')
  if (!area || !root || !table?.tBodies.length || !area.clientWidth) return
  const nextCompact = area.clientWidth < 740
  if (compact.value !== nextCompact) {
    compact.value = nextCompact
    return
  }

  const style = getComputedStyle(root)
  const minHeight = Number.parseFloat(style.minHeight)
  const areaTop = area.getBoundingClientRect().top - root.getBoundingClientRect().top
  const headerHeight = table.tHead?.getBoundingClientRect().height ?? 0
  const availableHeight = Math.floor(minHeight - areaTop - (footer.value?.offsetHeight ?? 0) - headerHeight) - 2
  const heights = Array.from(table.tBodies[0].rows, measureRow)
  const ends: number[] = []
  let start = 0
  for (let end = 1; end <= heights.length; end++) {
    if (end > start + 1 && pageHeight(start, end, heights) > availableHeight) {
      start = end - 1
      ends.push(start)
    }
  }
  if (heights.length) ends.push(heights.length)
  pageEnds.value = ends
  page.value = Math.min(page.value, Math.max(ends.length, 1))
}

onMounted(() => {
  resizeObserver = new ResizeObserver(measurePages)
  for (const element of [section.value, tableArea.value, footer.value, probe.value?.firstElementChild]) {
    if (element) resizeObserver.observe(element)
  }
  window.addEventListener('resize', measurePages)
})
onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  window.removeEventListener('resize', measurePages)
})
watch([rows, compact, writable], measurePages, { flush: 'post' })

function search() {
  selection.value.clear()
  applyFilters()
}
function resetFilters() { Object.assign(filters, { keyword: '', category: '', disabled: false }); search() }
function toggleSelection(id: number, selected: boolean) {
  if (selected) selection.value.add(id)
  else selection.value.delete(id)
}
function togglePage(selected: boolean) {
  for (const row of pageRows.value) toggleSelection(row.id, selected)
}

async function deleteSelected() {
  if (!selectedRows.value.length || deletingSelected.value) return
  const selected = [...selectedRows.value]
  const confirmed = await ElMessageBox.confirm(
    `确定删除当前选中的 ${selected.length} 条动作代码？仍被标准工时引用的动作代码会阻止本次批量删除。`,
    '批量删除动作代码',
    { type: 'warning', confirmButtonText: `删除 ${selected.length} 条`, cancelButtonText: '取消' },
  ).then(() => true, () => false)
  if (!confirmed) return
  deletingSelected.value = true
  try {
    await actionCodesApi.removeMany(selected.map((row) => row.id))
    selection.value.clear()
    ElMessage.success(`已删除 ${selected.length} 条动作代码`)
    await applyFilters()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '批量删除失败')
  } finally {
    deletingSelected.value = false
  }
}
</script>

<template>
  <section ref="section" class="config-page action-code-page" aria-labelledby="page-title">
    <div class="page-heading"><h1 id="page-title">动作代码配置</h1><ElButton v-if="canWrite('action-codes')" type="primary" :icon="Plus" @click="openEditor()">新增</ElButton></div>
    <div class="config-panel">
      <ElForm class="filters" :inline="true" aria-label="筛选动作代码" @submit.prevent="search">
        <ElFormItem label="关键词"><ElInput v-model="filters.keyword" placeholder="代码、描述或分组" clearable /></ElFormItem>
        <ElFormItem label="动作分类"><ElInput v-model="filters.category" clearable /></ElFormItem>
        <ElFormItem label="状态"><ElSelect v-model="filters.disabled" placeholder="全部状态" clearable :value-on-clear="undefined"><ElOption label="已启用" :value="false"/><ElOption label="已停用" :value="true"/></ElSelect></ElFormItem>
        <ElButton :icon="Search" native-type="submit" type="primary">查询</ElButton><ElButton @click="resetFilters">重置</ElButton>
      </ElForm>
      <div class="table-toolbar">
        <h2>GST系统动作代码总表</h2>
        <div class="toolbar-actions">
          <ElCheckbox
            v-if="compact && writable" :model-value="pageRows.length > 0 && pageSelection === pageRows.length"
            :indeterminate="pageSelection > 0 && pageSelection < pageRows.length" :disabled="!pageRows.length || loading || deletingSelected"
            @change="togglePage($event === true)"
          >选择本页</ElCheckbox>
          <span v-if="selectedRows.length" class="selection-count">已选 {{ selectedRows.length }} 项</span>
          <ElButton v-if="writable" type="danger" plain :disabled="!selectedRows.length || loading" :loading="deletingSelected" @click="deleteSelected">批量删除</ElButton>
          <ElButton :icon="Download" :loading="exporting" :disabled="!total" @click="exportRows">导出 CSV</ElButton>
        </div>
      </div>
      <div ref="tableArea" class="sheet-area" :aria-busy="loading || deletingSelected">
        <ElAlert v-if="loadError" type="error" :title="loadError" :closable="false" show-icon />
        <ActionCodeSheet
          v-else :rows="pageRows" :selection="selection" :compact="compact" :writable="writable"
          :inert="loading || deletingSelected"
          @select="toggleSelection" @select-page="togglePage"
          @edit="openEditor" @status="changeRow" @remove="changeRow($event, true)"
        />
        <p v-if="!loadError && !loading && !rows.length" class="empty-state">暂无记录</p>
        <div ref="probe" class="sheet-probe" aria-hidden="true" inert>
          <ActionCodeSheet :rows="rows" :selection="selection" :compact="compact" :writable="writable" measure />
        </div>
      </div>
      <footer ref="footer" class="table-footer">
        <span class="record-count">共 {{ total }} 条</span>
        <ElPagination :current-page="page" :page-count="Math.max(pageEnds.length, 1)" :pager-count="5" layout="prev,pager,next" background @update:current-page="changePage" />
      </footer>
    </div>
    <ElDialog v-model="editorOpen" :title="editingId===undefined?'新增动作代码':writable?'编辑动作代码':'动作代码详情'" width="min(760px,calc(100% - 32px))" :close-on-click-modal="false" destroy-on-close>
      <ElAlert v-if="formError" type="error" :title="formError" :closable="false" show-icon/>
      <ElForm ref="editor" :model="draft" :rules="rules" label-position="top" :disabled="saving || (editingId !== undefined && !writable)" @submit.prevent="(editingId === undefined || writable) && save()">
        <div class="vocabulary-form-grid"><ElFormItem label="动作分类" prop="category"><ElInput v-model="draft.category"/></ElFormItem><ElFormItem label="动作分组"><ElInput v-model="draft.actionGroup"/></ElFormItem><ElFormItem label="动作代码" prop="code"><ElInput v-model="draft.code"/></ElFormItem><ElFormItem label="中文缩写"><ElInput v-model="draft.shortName"/></ElFormItem><ElFormItem label="序号"><ElInput v-model="draft.sourceSequence" inputmode="numeric"/></ElFormItem><ElFormItem label="TMU"><ElInput v-model="draft.tmu" inputmode="decimal"/></ElFormItem><ElFormItem label="分钟"><ElInput v-model="draft.minutes" inputmode="decimal"/></ElFormItem></div>
        <ElFormItem label="动作描述"><ElInput v-model="draft.description" type="textarea" :rows="2"/></ElFormItem><ElFormItem label="动素"><ElInput v-model="draft.motionElements"/></ElFormItem><ElFormItem label="应用范围"><ElInput v-model="draft.applicationScope" type="textarea" :rows="3"/></ElFormItem>
        <div class="editor-actions"><ElButton :disabled="saving" @click="editorOpen=false">{{ editingId !== undefined && !writable ? '关闭' : '取消' }}</ElButton><ElButton v-if="editingId === undefined || writable" type="primary" native-type="submit" :loading="saving">保存</ElButton></div>
      </ElForm>
    </ElDialog>
  </section>
</template>
<style scoped src="./baseConfig.css"></style>
<style scoped>
.toolbar-actions{display:flex;flex-wrap:wrap;align-items:center;gap:8px}
.selection-count{color:#667085;font-size:12px;white-space:nowrap}
.vocabulary-form-grid{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));column-gap:16px}
.action-code-page { min-height: calc(100dvh - var(--erp-header-height) - 2 * var(--erp-main-padding-block)); height: auto; }
.sheet-area { position: relative; flex: 1 0 auto; min-width: 0; }
.sheet-probe { position: absolute; inset: 0 0 auto; height: 0; overflow: hidden; visibility: hidden; }
.table-footer { align-items: center; flex-wrap: wrap; gap: 6px 10px; padding-right: 1px; overflow: visible; }
.record-count, .empty-state { color: #667085; font-size: 13px; }
.empty-state { text-align: center; }
.table-toolbar h2 { font-family: SimSun, "Songti SC", serif; font-size: 20px; }
@media(max-width:520px){.table-toolbar,.toolbar-actions{flex-wrap:wrap}.table-footer{justify-content:space-between}}
@media(max-width:680px){.vocabulary-form-grid{grid-template-columns:1fr 1fr}}
@media(max-width:480px){.vocabulary-form-grid{grid-template-columns:1fr}}
</style>
