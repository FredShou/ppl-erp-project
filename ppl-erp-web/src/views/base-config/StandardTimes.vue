<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch, type CSSProperties } from 'vue'
import {
  ElAlert, ElButton, ElForm, ElFormItem, ElInput, ElInputNumber, ElMessage, ElMessageBox,
  ElOption, ElPagination, ElSelect, ElTable, ElTableColumn, vLoading,
} from 'element-plus'
import type { FormInstance, FormRules, TableInstance } from 'element-plus'
import { Close, CopyDocument, Delete, Download, Rank, Plus, Search } from '@element-plus/icons-vue'
import { actionCodesApi } from '../../api/actionCodes'
import type { ActionCode } from '../../api/actionCodes'
import { standardTimesApi } from '../../api/standardTimes'
import type { StandardTimeActionForm, StandardTimeConfig, StandardTimeConfigForm, StandardTimeDetail, StandardTimeFilter } from '../../api/standardTimes'
import { canWrite } from '../../auth'
import StatusSwitch from '../../components/StatusSwitch.vue'
import { ACTION_ROW_HEIGHT, actionWindow } from './standardTimeWindow'

const filters = reactive<StandardTimeFilter>({ keyword: '', sourceFileName: '', sheetName: '', disabled: false })
const rows = ref<StandardTimeConfig[]>([])
function columnWidth(field: 'sourceFileName' | 'sheetName' | 'processName', min: number, max: number) {
  return computed(() => {
    const widths = rows.value.map(row => {
      const textWidth = Array.from(row[field]).reduce((width, character) => width + (character.charCodeAt(0) > 127 ? 14 : 8), 0)
      return textWidth + 24 + (field === 'processName' && row.variantNo > 1 ? 65 : 0)
    })
    return Math.min(max, Math.max(min, ...widths))
  })
}
const processWidth = columnWidth('sourceFileName', 72, 180)
const categoryWidth = columnWidth('sheetName', 72, 180)
const nameWidth = columnWidth('processName', 132, 400)

const total = ref(0)
const page = ref(1)
const size = ref(20)
const loading = ref(false)
const loadError = ref('')
const exporting = ref(false)
const listTable = ref<TableInstance>()
const writable = computed(() => canWrite('standard-times'))
const selectedRows = ref<StandardTimeConfig[]>([])
const deletingSelected = ref(false)
const splitElement = ref<HTMLDivElement>()
const SPLITTER_WIDTH = 14
const LIST_PANE_WIDTH = 960
const DETAIL_PANE_MIN_WIDTH = 640
const listPanePercent = ref(45)
const isResizing = ref(false)
let listPaneAdjusted = false
let splitObserver: ResizeObserver | undefined

type PaneMode = 'none' | 'view' | 'new'
const mode = ref<PaneMode>('none')
const splitStyle = computed<CSSProperties>(() => ({ '--list-share': listPanePercent.value / 100 }))
const selectedId = ref<number>()
const formId = ref<number>()
const config = ref<StandardTimeConfig>()
const detailLoading = ref(false)
const detailError = ref('')
const editor = ref<FormInstance>()
const saving = ref(false)
const formError = ref('')
const actionCodes = ref<ActionCode[]>([])
const codeLoading = ref(false)

const form = reactive<StandardTimeConfigForm>({ sourceFileName: '领圈', sheetName: '', variantNo: 1, processName: '', actions: [] })
const detailTotals = computed(() => {
  let machine = 0
  let manual = 0
  for (const action of form.actions) {
    machine += Math.round((action.machineTime ?? 0) * 100)
    manual += Math.round((action.manualTime ?? 0) * 100)
  }
  const standardSeconds = (machine * 117 + manual * 111 + 20000) / 10000
  return {
    machine: machine / 100,
    manual: manual / 100,
    net: (machine + manual) / 100,
    standardSeconds,
    standardMinutes: standardSeconds / 60,
  }
})

const rules: FormRules<StandardTimeConfigForm> = {
  sourceFileName: [{ required: true, whitespace: true, message: '请输入来源文件名', trigger: 'blur' }],
  sheetName: [{ required: true, whitespace: true, message: '请输入 Sheet 名称', trigger: 'blur' }],
  processName: [{ required: true, whitespace: true, message: '请输入工序标准工时名称', trigger: 'blur' }],
}

type ActionField = 'sourceSequence' | 'actionCode' | 'frequency' | 'machineTime' | 'manualTime'
type NumberField = Exclude<ActionField, 'actionCode'>
interface WindowRow { key: string; index: number; pad?: number; action?: StandardTimeActionForm }
const numberColumns: { field: NumberField; label: string; width: number; precision: number; min?: number }[] = [
  { field: 'sourceSequence', label: '原序号', width: 68, precision: 0 },
  { field: 'frequency', label: '频率', width: 74, precision: 2, min: 0 },
  { field: 'machineTime', label: '机器时间', width: 88, precision: 2, min: 0 },
  { field: 'manualTime', label: '手工时间', width: 88, precision: 2, min: 0 },
]

const formVisible = computed(() => mode.value === 'new' || (mode.value === 'view' && formId.value === selectedId.value))
const selectedRow = computed(() => rows.value.find((row) => row.id === selectedId.value))
const statusSource = computed(() => selectedRow.value ?? config.value)
const codeLabels = computed(() => new Map(actionCodes.value.map((code) => [code.code, `${code.code} · ${code.shortName || code.description}`])))
const snapshot = ref('')
const isDirty = computed(() => mode.value !== 'none' && JSON.stringify(form) !== snapshot.value)

const actionTable = ref<TableInstance>()
const actionArea = ref<HTMLDivElement>()
const scrollTop = ref(0)
const viewportHeight = ref(400)
const activeCell = ref<{ index: number; field: ActionField } | null>(null)
const windowRows = computed<WindowRow[]>(() => {
  const { start, end, above, below } = actionWindow(form.actions.length, scrollTop.value, viewportHeight.value)
  const list: WindowRow[] = []
  if (above > 0) list.push({ key: 'above', index: -1, pad: above })
  form.actions.slice(start, end).forEach((action, offset) => list.push({ key: `r${start + offset}`, index: start + offset, action }))
  if (below > 0) list.push({ key: 'below', index: -1, pad: below })
  return list
})
let areaObserver: ResizeObserver | undefined
let detailRequest = 0
let selectIndexAfterLoad: number | undefined

watch(actionArea, (element, previous) => {
  if (previous) areaObserver?.unobserve(previous)
  if (element) areaObserver?.observe(element)
}, { flush: 'post' })

onMounted(() => {
  areaObserver = new ResizeObserver(() => { viewportHeight.value = actionArea.value?.clientHeight ?? 0 })
  if (actionArea.value) areaObserver.observe(actionArea.value)
  splitObserver = new ResizeObserver(() => { if (!listPaneAdjusted) fitListPane() })
  if (splitElement.value) splitObserver.observe(splitElement.value)
  void loadRows(); void loadActionCodes()
})
onBeforeUnmount(() => { areaObserver?.disconnect(); splitObserver?.disconnect() })

const vFocus = { mounted: (element: HTMLElement) => element.querySelector('input')?.focus({ preventScroll: true }) }

async function loadRows() {
  loading.value = true; loadError.value = ''
  try {
    const result = await standardTimesApi.list(cleanFilters(), page.value, size.value)
    const lastPage = Math.max(1, Math.ceil(result.total / size.value))
    if (page.value > lastPage) { page.value = lastPage; await loadRows(); return }
    rows.value = result.records; total.value = result.total
    if (selectIndexAfterLoad !== undefined) {
      const next = rows.value[Math.min(selectIndexAfterLoad, rows.value.length - 1)]
      selectIndexAfterLoad = undefined
      if (next) void selectRow(next)
    }
  } catch (error) { rows.value = []; total.value = 0; loadError.value = error instanceof Error ? error.message : '列表加载失败' }
  finally { loading.value = false }
}
async function loadActionCodes() {
  codeLoading.value = true
  try {
    const signal = new AbortController().signal
    const first = await actionCodesApi.list({ keyword: '', category: '' }, 1, 100, signal)
    const all = [...first.records]
    for (let page = 2; all.length < first.total; page++) all.push(...(await actionCodesApi.list({ keyword: '', category: '' }, page, 100, signal)).records)
    actionCodes.value = all
  }
  catch { actionCodes.value = [] }
  finally { codeLoading.value = false }
}
function cleanFilters() { return { ...filters, keyword: filters.keyword.trim(), sourceFileName: filters.sourceFileName.trim(), sheetName: filters.sheetName.trim() } }
function applyFilters() { page.value = 1; void loadRows() }
function resetFilters() { Object.assign(filters, { keyword: '', sourceFileName: '', sheetName: '', disabled: false }); applyFilters() }
function changePage(value: number) { page.value = value; void loadRows() }
function toNumber(value: unknown): number | null { return value === null || value === undefined || value === '' ? null : Number(value) }
function showNumber(value: number | null | undefined, precision: number) { return value === null || value === undefined ? '' : value.toFixed(precision) }
function codeLabel(value: string) { return codeLabels.value.get(value) ?? value }
function emptyAction(): StandardTimeActionForm { return { sourceSequence: null, actionCode: '', frequency: 1, machineTime: null, manualTime: null } }
function takeSnapshot() { snapshot.value = JSON.stringify(form) }
function resetForm() { form.actions.splice(0, form.actions.length); Object.assign(form, { sourceFileName: '领圈', sheetName: '', variantNo: 1, processName: '' }) }

async function confirmDiscard() {
  if (!isDirty.value) return true
  return ElMessageBox.confirm('当前标准工时有未保存的修改，切换后将丢失这些修改。', '未保存的修改', { type: 'warning', confirmButtonText: '放弃修改', cancelButtonText: '继续编辑' }).then(() => true, () => false)
}
async function selectRow(row: StandardTimeConfig) {
  if (saving.value || (row.id === selectedId.value && mode.value === 'view')) return
  if (!await confirmDiscard()) { listTable.value?.setCurrentRow(selectedRow.value); return }
  selectedId.value = row.id; mode.value = 'view'
  await loadDetail(row.id)
}
async function loadDetail(id: number) {
  const request = ++detailRequest
  detailLoading.value = true; detailError.value = ''; formError.value = ''
  try {
    const detail: StandardTimeDetail = await standardTimesApi.detail(id)
    if (request !== detailRequest) return
    config.value = detail.config
    form.actions.splice(0, form.actions.length, ...detail.actions.map(({ sourceSequence, actionCode, frequency, machineTime, manualTime }) => ({ sourceSequence: toNumber(sourceSequence), actionCode, frequency: toNumber(frequency), machineTime: toNumber(machineTime), manualTime: toNumber(manualTime) })))
    Object.assign(form, { sourceFileName: detail.config.sourceFileName, sheetName: detail.config.sheetName, variantNo: detail.config.variantNo, processName: detail.config.processName })
    formId.value = id; activeCell.value = null; scrollTop.value = 0
    takeSnapshot()
    await nextTick()
    actionTable.value?.setScrollTop(0)
  } catch (error) {
    if (request !== detailRequest) return
    detailError.value = error instanceof Error ? error.message : '详情加载失败'
  } finally { if (request === detailRequest) detailLoading.value = false }
}
async function openNew() {
  if (saving.value || !await confirmDiscard()) return
  selectedId.value = undefined; formId.value = undefined; config.value = undefined; mode.value = 'new'
  detailRequest += 1; detailLoading.value = false; detailError.value = ''
  resetForm(); formError.value = ''; activeCell.value = null; scrollTop.value = 0; takeSnapshot()
  listTable.value?.setCurrentRow()
}
async function closeDetail() {
  if (saving.value || !await confirmDiscard()) return
  detailRequest += 1
  detailLoading.value = false
  detailError.value = ''
  mode.value = 'none'
  selectedId.value = undefined
  formId.value = undefined
  config.value = undefined
  resetForm()
  formError.value = ''
  activeCell.value = null
  snapshot.value = ''
  listTable.value?.setCurrentRow()
}
function editCell(index: number, field: ActionField) { if (writable.value && !saving.value) activeCell.value = { index, field } }
function closeCell() { activeCell.value = null }
function startResize(event: PointerEvent) {
  if (event.button !== 0 || !splitElement.value) return
  isResizing.value = true
  listPaneAdjusted = true
  ;(event.currentTarget as HTMLElement).setPointerCapture(event.pointerId)
  event.preventDefault()
}
function resizePanes(event: PointerEvent) {
  if (!isResizing.value || !splitElement.value) return
  const bounds = splitElement.value.getBoundingClientRect()
  const availableWidth = bounds.width - SPLITTER_WIDTH
  if (availableWidth <= 0) return
  listPanePercent.value = Math.min(75, Math.max(25, ((event.clientX - bounds.left - SPLITTER_WIDTH / 2) / availableWidth) * 100))
}
function stopResize() { isResizing.value = false }
function adjustSplit(amount: number) { listPaneAdjusted = true; listPanePercent.value = Math.min(75, Math.max(25, listPanePercent.value + amount)) }
function fitListPane() {
  const available = (splitElement.value?.clientWidth ?? 0) - SPLITTER_WIDTH
  if (available <= 0) return
  const wanted = Math.min(LIST_PANE_WIDTH, available - DETAIL_PANE_MIN_WIDTH)
  listPanePercent.value = Math.min(60, Math.max(45, (wanted / available) * 100))
}
function editing(row: WindowRow, field: ActionField) { return activeCell.value?.index === row.index && activeCell.value.field === field }
function blurTarget(event: KeyboardEvent) { (event.target as HTMLInputElement | null)?.blur() }
function onActionScroll(payload: { scrollTop: number }) { scrollTop.value = Math.round(payload.scrollTop) }
const rowKeyOf = (row: WindowRow) => row.key
const draggedAction = ref<StandardTimeActionForm>()
const dropIndex = ref<number>()
const rowClassOf = ({ row }: { row: WindowRow }) =>
  !row.action ? 'is-spacer' : dropIndex.value === row.index ? 'is-action is-drop-target' : 'is-action'
const rowStyleOf = ({ row }: { row: WindowRow }): CSSProperties => (row.pad ? { height: `${row.pad}px` } : {})

function actionScroller() {
  return actionArea.value?.querySelector<HTMLElement>('.el-scrollbar__wrap')
}

async function addAction() {
  if (saving.value) return
  closeCell()
  const index = form.actions.length
  form.actions.push(emptyAction())
  await focusAction(index)
}

async function duplicateAction(index: number) {
  const action = form.actions[index]
  if (!action || !writable.value || saving.value) return
  closeCell()
  form.actions.splice(index + 1, 0, { ...action })
  await focusAction(index + 1)
}

async function focusAction(index: number) {
  await nextTick()
  const scroller = actionScroller()
  if (scroller) {
    const rowTop = index * ACTION_ROW_HEIGHT
    const rowBottom = rowTop + ACTION_ROW_HEIGHT
    const top = Math.max(0, Math.min(rowTop, Math.max(scroller.scrollTop, rowBottom - scroller.clientHeight)))
    scrollTop.value = top
    actionTable.value?.setScrollTop(top)
  }
  await nextTick()
  editCell(index, 'actionCode')
}

function moveAction(from: number, to: number) {
  if (!writable.value || saving.value || from === to || !form.actions[from] || !form.actions[to]) return
  closeCell()
  const [action] = form.actions.splice(from, 1)
  form.actions.splice(to, 0, action)
}

function startActionDrag(event: DragEvent, index: number) {
  if (saving.value || !event.dataTransfer) {
    event.preventDefault()
    return
  }
  closeCell()
  draggedAction.value = form.actions[index]
  event.dataTransfer.setData('text/plain', String(index + 1))
  event.dataTransfer.effectAllowed = 'move'
}

function actionIndexAt(target: EventTarget | null) {
  if (!(target instanceof Element)) return undefined
  const marker = target.closest('tr')?.querySelector<HTMLElement>('[data-action-index]')
  return marker ? Number(marker.dataset.actionIndex) : undefined
}

function dragOverActions(event: DragEvent) {
  if (!draggedAction.value) return
  event.preventDefault()
  dropIndex.value = actionIndexAt(event.target)
  const scroller = actionScroller()
  if (!scroller) return
  const bounds = scroller.getBoundingClientRect()
  if (event.clientY > bounds.bottom - 24) scroller.scrollTop += 12
  else if (event.clientY < bounds.top + 24) scroller.scrollTop -= 12
}

function endActionDrag() {
  draggedAction.value = undefined
  dropIndex.value = undefined
}

function dropAction(event: DragEvent) {
  const action = draggedAction.value
  if (!action) return
  event.preventDefault()
  const target = actionIndexAt(event.target)
  if (target !== undefined) moveAction(form.actions.indexOf(action), target)
  endActionDrag()
}
function removeAction(index: number) { form.actions.splice(index, 1); activeCell.value = null }
async function cancelEdit() {
  activeCell.value = null
  if (mode.value === 'new') { mode.value = 'none'; return }
  if (formId.value !== undefined) await loadDetail(formId.value)
}
async function save() {
  if (!editor.value || saving.value) return
  saving.value = true; formError.value = ''
  try {
    if (!await editor.value.validate().catch(() => false)) return
    if (form.actions.some((row) => !row.actionCode.trim())) { formError.value = '请为每一行选择动作代码'; return }
    activeCell.value = null
    await standardTimesApi.save({ ...form, sourceFileName: form.sourceFileName.trim(), sheetName: form.sheetName.trim(), processName: form.processName.trim() }, formId.value)
    ElMessage.success('已保存')
    if (formId.value === undefined) { mode.value = 'none'; listTable.value?.setCurrentRow() } else takeSnapshot()
    await loadRows()
  } catch (error) { formError.value = error instanceof Error ? error.message : '保存失败' }
  finally { saving.value = false }
}
const statusChanging = ref(false)
async function changeRow(remove = false, target?: StandardTimeConfig) {
  const row = target ?? statusSource.value
  if (!row || saving.value || statusChanging.value) return
  statusChanging.value = true
  const action = remove ? '删除' : row.disabled ? '启用' : '停用'
  try {
    const confirmed = await ElMessageBox.confirm(`确定${action}「${row.processName}」？`, `${action}工序大类`, { type: 'warning', confirmButtonText: action, cancelButtonText: '取消' }).then(() => true, () => false)
    if (!confirmed) return
    if (remove) {
      const index = rows.value.findIndex((item) => item.id === row.id)
      await standardTimesApi.remove(row.id)
      selectIndexAfterLoad = index
      detailRequest += 1; detailLoading.value = false
      mode.value = 'none'; selectedId.value = undefined; formId.value = undefined; config.value = undefined
      resetForm(); activeCell.value = null; snapshot.value = ''
    } else await standardTimesApi.setDisabled(row.id, !row.disabled)
    ElMessage.success(`已${action}`); await loadRows()
  } catch (error) { ElMessage.error(error instanceof Error ? error.message : `${action}失败`) }
  finally { statusChanging.value = false }
}
function updateSelection(selection: StandardTimeConfig[]) { selectedRows.value = selection }
async function deleteSelected() {
  if (!selectedRows.value.length || deletingSelected.value || saving.value) return
  if (!await confirmDiscard()) return
  const selected = [...selectedRows.value]
  const confirmed = await ElMessageBox.confirm(
    `确定删除当前选中的 ${selected.length} 条工序大类？对应的动作明细也会一并删除。`,
    '批量删除工序大类',
    { type: 'warning', confirmButtonText: `删除 ${selected.length} 条`, cancelButtonText: '取消' },
  ).then(() => true, () => false)
  if (!confirmed) return
  deletingSelected.value = true
  try {
    await standardTimesApi.removeMany(selected.map((row) => row.id))
    detailRequest += 1
    detailLoading.value = false
    mode.value = 'none'; selectedId.value = undefined; formId.value = undefined; config.value = undefined
    resetForm(); activeCell.value = null; snapshot.value = ''
    selectedRows.value = []
    listTable.value?.clearSelection()
    ElMessage.success(`已删除 ${selected.length} 条工序大类`)
    await loadRows()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '批量删除失败')
  } finally {
    deletingSelected.value = false
  }
}
async function exportRows() {
  exporting.value = true
  try { const blob = await standardTimesApi.export(cleanFilters()); const url = URL.createObjectURL(blob); const link = document.createElement('a'); link.href = url; link.download = '工序大类.csv'; link.click(); window.setTimeout(() => URL.revokeObjectURL(url), 1000) }
  catch (error) { ElMessage.error(error instanceof Error ? error.message : '导出失败') }
  finally { exporting.value = false }
}
</script>

<template>
  <section class="config-page" aria-labelledby="page-title">
    <div class="page-heading"><h1 id="page-title">工序大类</h1><ElButton v-if="writable" type="primary" :icon="Plus" @click="openNew">新增工序大类</ElButton></div>
    <div ref="splitElement" class="split" :class="{ 'has-detail': mode !== 'none', 'is-resizing': isResizing }" :style="splitStyle">
      <div class="config-panel list-panel">
        <ElForm class="filters" :inline="true" @submit.prevent="applyFilters"><ElFormItem label="关键词"><ElInput v-model="filters.keyword" placeholder="文件名、Sheet 或工序" clearable/></ElFormItem><ElFormItem label="来源文件"><ElInput v-model="filters.sourceFileName" clearable/></ElFormItem><ElFormItem label="Sheet"><ElInput v-model="filters.sheetName" clearable/></ElFormItem><ElFormItem label="状态"><ElSelect v-model="filters.disabled" placeholder="全部状态" clearable :value-on-clear="undefined"><ElOption label="已启用" :value="false"/><ElOption label="已停用" :value="true"/></ElSelect></ElFormItem><ElButton :icon="Search" type="primary" native-type="submit">查询</ElButton><ElButton @click="resetFilters">重置</ElButton></ElForm>
        <div class="table-toolbar"><h2>文件 / Sheet / 工序标准工时</h2><div class="toolbar-actions"><span v-if="selectedRows.length" class="selection-count">已选 {{selectedRows.length}} 项</span><ElButton v-if="writable" type="danger" plain :disabled="!selectedRows.length" :loading="deletingSelected" @click="deleteSelected">批量删除</ElButton><ElButton :icon="Download" :loading="exporting" :disabled="!total" @click="exportRows">导出 CSV</ElButton></div></div>
        <div class="table-area"><ElAlert v-if="loadError" type="error" :title="loadError" :closable="false" show-icon/><ElTable v-else ref="listTable" v-loading="loading || deletingSelected" :data="rows" row-key="id" height="100%" table-layout="fixed" empty-text="暂无记录" highlight-current-row :current-row-key="selectedId" @selection-change="updateSelection" @row-click="(row) => selectRow(row as StandardTimeConfig)" @row-dblclick="(row) => selectRow(row as StandardTimeConfig)"><ElTableColumn v-if="writable" type="selection" width="44" reserve-selection/><ElTableColumn prop="sourceFileName" label="工序" :width="processWidth" show-overflow-tooltip/><ElTableColumn prop="sheetName" label="大类" :width="categoryWidth" show-overflow-tooltip/><ElTableColumn label="工序标准工时" :min-width="nameWidth" class-name="process-name-cell"><template #default="{row}"><span v-if="row.variantNo > 1" class="variant">版本 {{row.variantNo}}</span>{{row.processName}}</template></ElTableColumn><ElTableColumn label="净作业时间" min-width="112" align="right"><template #default="{ row }">{{ Number(row.totalTmu).toFixed(2) }}</template></ElTableColumn>
          <ElTableColumn label="标准作业时间（秒）" min-width="126" align="right"><template #default="{ row }">{{ Number(row.weightedTmu).toFixed(2) }}</template></ElTableColumn>
          <ElTableColumn label="标准作业时间（分）" min-width="126" align="right"><template #default="{ row }">{{ Number(row.standardMinutes).toFixed(4) }}</template></ElTableColumn><ElTableColumn label="状态" width="84" align="center"><template #default="{row}"><StatusSwitch :model-value="!row.disabled" :disabled="!writable || saving || statusChanging" @change="changeRow(false, row as StandardTimeConfig)"/></template></ElTableColumn><ElTableColumn label="操作" width="76" fixed="right" align="center"><template #default="{row}"><ElButton link type="primary" @click.stop="selectRow(row as StandardTimeConfig)">详情</ElButton></template></ElTableColumn></ElTable></div>
        <footer class="table-footer"><ElPagination :current-page="page" :page-size="size" :total="total" layout="total,prev,pager,next" background @update:current-page="changePage"/></footer>
      </div>

      <div v-if="mode !== 'none'" class="splitter" role="separator" aria-label="调整左右面板宽度" aria-orientation="vertical" :aria-valuenow="Math.round(listPanePercent)" aria-valuemin="25" aria-valuemax="75" tabindex="0" @pointerdown="startResize" @pointermove="resizePanes" @pointerup="stopResize" @pointercancel="stopResize" @keydown.left.prevent="adjustSplit(-3)" @keydown.right.prevent="adjustSplit(3)"/>

      <div v-if="mode !== 'none'" class="config-panel detail-panel">
        <ElForm v-if="formVisible" ref="editor" :model="form" :rules="rules" label-position="top" :disabled="saving || !writable" class="detail-form" @submit.prevent="save">
          <div class="detail-heading">
            <div class="detail-text">
              <h2 class="detail-title" :title="form.processName"><span v-if="mode === 'view' && form.variantNo > 1" class="variant">版本 {{ form.variantNo }}</span><span class="detail-name">{{ form.processName || (mode === 'new' ? '新增工序大类' : '') }}</span></h2>
              <p v-if="mode === 'view'" class="detail-meta"><span>{{ form.sourceFileName }} · {{ form.sheetName }}</span></p>
              <p v-else class="detail-meta">填写工序信息并添加动作明细</p>
            </div>
            <div class="detail-actions">
              <ElButton class="close-detail" link :icon="Close" title="关闭详情" aria-label="关闭详情" @click="closeDetail"/>
              <StatusSwitch v-if="mode === 'view' && statusSource" :model-value="!statusSource.disabled" :disabled="!writable || saving || statusChanging" @change="changeRow()"/>
              <ElButton v-if="mode === 'view' && writable" type="danger" plain @click="changeRow(true)">删除</ElButton>
            </div>
          </div>
          <ElAlert v-if="formError" class="form-error" type="error" :title="formError" :closable="false" show-icon/>
          <div class="detail-fields"><ElFormItem label="来源文件名" prop="sourceFileName"><ElInput v-model="form.sourceFileName"/></ElFormItem><ElFormItem label="Sheet 名称" prop="sheetName"><ElInput v-model="form.sheetName"/></ElFormItem><ElFormItem label="工序版本号" prop="variantNo"><ElInputNumber v-model="form.variantNo" :min="1" :precision="0"/></ElFormItem><ElFormItem label="工序标准工时" prop="processName"><ElInput v-model="form.processName"/></ElFormItem></div>
          <div class="action-heading"><h3>动作明细</h3><span class="action-count">共 {{ form.actions.length }} 行</span><ElButton v-if="writable" type="primary" plain :icon="Plus" @click="addAction">添加动作</ElButton></div>
          <div ref="actionArea" class="action-table" @dragover="dragOverActions" @drop="dropAction">
            <ElTable ref="actionTable" :data="windowRows" :row-key="rowKeyOf" :row-class-name="rowClassOf" :row-style="rowStyleOf" height="100%" table-layout="fixed" empty-text="暂无动作" @scroll="onActionScroll">
              <ElTableColumn label="#" :width="writable ? 66 : 40">
                <template #default="{ row }">
                  <div v-if="row.action" class="action-order">
                    <button
                      v-if="writable && !saving" type="button" class="action-drag-handle"
                      draggable="true" :data-action-index="row.index" :aria-label="`调整第 ${row.index + 1} 行顺序`"
                      title="拖动排序，或用上下方向键移动"
                      @dragstart="startActionDrag($event, row.index)" @dragend="endActionDrag"
                      @keydown.up.prevent="moveAction(row.index, row.index - 1)"
                      @keydown.down.prevent="moveAction(row.index, row.index + 1)"
                    ><Rank aria-hidden="true"/></button>
                    <span>{{ row.index + 1 }}</span>
                  </div>
                </template>
              </ElTableColumn>
              <ElTableColumn label="动作代码" min-width="128">
                <template #default="{ row }">
                  <div v-if="row.action" class="cell-body">
                    <div v-if="editing(row as WindowRow, 'actionCode')" class="cell-editor" @keydown.enter.prevent="blurTarget"><ElSelect v-focus v-model="row.action.actionCode" filterable automatic-dropdown :persistent="false" :loading="codeLoading" placeholder="选择动作代码" style="width:100%" @blur="closeCell"><ElOption v-for="code in actionCodes" :key="code.code" :label="`${code.code} · ${code.shortName || code.description}`" :value="code.code"/></ElSelect></div>
                    <span v-else-if="writable" class="editable editable-code" :class="{ placeholder: !row.action.actionCode }" :title="codeLabel(row.action.actionCode)" @click="editCell(row.index, 'actionCode')">{{ row.action.actionCode ? codeLabel(row.action.actionCode) : '选择动作代码' }}</span>
                    <span v-else :title="codeLabel(row.action.actionCode)">{{ row.action.actionCode ? codeLabel(row.action.actionCode) : '—' }}</span>
                  </div>
                </template>
              </ElTableColumn>
              <ElTableColumn v-for="column in numberColumns" :key="column.field" :label="column.label" :width="column.width" align="right">
                <template #default="{ row }">
                  <div v-if="row.action" class="cell-body">
                    <div v-if="editing(row as WindowRow, column.field)" class="cell-editor" @keydown.enter.prevent="blurTarget"><ElInputNumber v-focus v-model="row.action[column.field]" :min="column.min" :precision="column.precision" :controls="false" @blur="closeCell"/></div>
                    <span v-else-if="writable" class="editable" :class="`editable-${column.field}`" @click="editCell(row.index, column.field)">{{ showNumber(row.action[column.field], column.precision) }}</span>
                    <span v-else>{{ showNumber(row.action[column.field], column.precision) }}</span>
                  </div>
                </template>
              </ElTableColumn>
              <ElTableColumn label="操作" :width="writable ? 76 : 48">
                <template #default="{ row }">
                  <div v-if="row.action && writable" class="action-row-buttons">
                    <ElButton link type="primary" :icon="CopyDocument" :disabled="saving"
                      title="复制此行动作" aria-label="复制此行动作" @click="duplicateAction(row.index)"/>
                    <ElButton class="row-remove" link type="danger" :icon="Delete" :disabled="saving"
                      title="删除此行动作" aria-label="删除此行动作" @click="removeAction(row.index)"/>
                  </div>
                </template>
              </ElTableColumn>
            </ElTable>
          </div>
          <dl class="time-summary" aria-label="动作明细汇总">
            <div><dt>机器时间（秒）</dt><dd>{{ detailTotals.machine.toFixed(2) }}</dd></div>
            <div><dt>手工时间（秒）</dt><dd>{{ detailTotals.manual.toFixed(2) }}</dd></div>
            <div><dt>净作业时间（秒）</dt><dd>{{ detailTotals.net.toFixed(2) }}</dd></div>
            <div><dt>标准作业时间（秒）</dt><dd>{{ detailTotals.standardSeconds.toFixed(2) }}</dd></div>
            <div><dt>标准作业时间（分）</dt><dd>{{ detailTotals.standardMinutes.toFixed(4) }}</dd></div>
          </dl>
          <div class="detail-footer">
            <p class="calculation-note">标准作业时间（秒）= 手工时间 × 1.11 + 机器时间 × 1.17 + 2。</p>
            <div v-if="writable" class="editor-actions"><ElButton @click="cancelEdit">取消</ElButton><ElButton type="primary" native-type="submit" :loading="saving">保存</ElButton></div>
          </div>
        </ElForm>
        <div v-else-if="mode === 'view'" class="detail-wait" v-loading="detailLoading"><ElAlert v-if="detailError" type="error" :title="detailError" :closable="false" show-icon/></div>
      </div>
    </div>
  </section>
</template>
<style scoped src="./baseConfig.css"></style>
<style scoped>
.action-row-buttons { display: flex; align-items: center; gap: 8px; height: 36px; }
.action-row-buttons :deep(.el-button + .el-button) { margin-left: 0; }
.action-order { display: flex; align-items: center; gap: 4px; }
.action-drag-handle { display: grid; flex: none; place-items: center; width: 20px; height: 24px; padding: 0; border: 0; background: transparent; color: #596984; cursor: grab; }
.action-drag-handle svg { width: 15px; height: 15px; }
.action-drag-handle:active { cursor: grabbing; }
.action-table :deep(.is-drop-target > td) { background: var(--el-color-primary-light-9); }
.list-panel :deep(.process-name-cell .cell) { white-space: normal; overflow-wrap: anywhere; }
.config-page{container:standard-times / inline-size;height:max(calc(100dvh - var(--erp-header-height) - 2 * var(--erp-main-padding-block)),480px)}.split{display:grid;flex:1;grid-template-columns:minmax(0,1fr);gap:14px;min-height:0}.split.has-detail{grid-template-columns:minmax(0,calc((100% - 14px) * var(--list-share, .45))) 14px minmax(0,1fr);gap:0}.split.is-resizing,.split.is-resizing *{cursor:col-resize;user-select:none}.splitter{position:relative;z-index:1;display:flex;align-items:center;justify-content:center;min-width:14px;cursor:col-resize;touch-action:none;outline-offset:-2px}.splitter::after{width:3px;height:42px;border-radius:3px;background:#cbd5e1;content:"";transition:background .15s,height .15s}.splitter:hover::after,.splitter:focus-visible::after{height:64px;background:var(--el-color-primary)}.toolbar-actions{display:flex;align-items:center;gap:8px}.selection-count{color:#667085;font-size:12px;white-space:nowrap}.list-panel,.detail-panel{min-width:0;min-height:0}.list-panel :deep(.el-table__row){cursor:pointer}.list-panel .filters :deep(.el-input){width:132px}.list-panel .filters :deep(.el-form-item:first-child .el-input){width:150px}
.detail-panel{padding:14px 22px}.detail-panel>.detail-form{display:flex;flex:1;flex-direction:column;min-height:0}.detail-heading{display:flex;flex:none;align-items:flex-start;justify-content:space-between;gap:12px;margin-bottom:8px}.detail-text{min-width:0}.detail-title{display:flex;align-items:center;margin:0;font-size:16px;font-weight:650;white-space:nowrap}.detail-name{min-width:0;overflow:hidden;text-overflow:ellipsis}.detail-meta{display:flex;flex-wrap:wrap;gap:2px 14px;margin:4px 0 0;color:#667085;font-size:12px}.detail-totals{font-variant-numeric:tabular-nums}.detail-actions{display:flex;flex:none;align-items:center;gap:8px}.detail-actions :deep(.el-tag + .el-button){margin-left:0}.form-error{margin-bottom:12px}
.detail-fields{display:grid;flex:none;grid-template-columns:1.2fr 1fr .75fr 2fr;gap:0 16px}.detail-fields :deep(.el-form-item){margin-bottom:10px}.detail-fields :deep(.el-input-number){width:100%}
.action-heading{display:flex;flex:none;align-items:center;gap:10px;margin:4px 0 10px}.action-heading h3{margin:0;font-size:15px}.action-count{color:#667085;font-size:12px}.action-heading :deep(.el-button){margin-left:auto}
.action-table{flex:1 0 0;min-height:120px}.action-table :deep(.el-table__cell){height:36px;padding:0;border-bottom:0;box-shadow:inset 0 -1px 0 var(--el-table-border-color)}.action-table :deep(.cell){display:block;padding:0 10px;overflow:hidden;line-height:36px;text-overflow:ellipsis;white-space:nowrap}.action-table :deep(.is-spacer > td){box-shadow:none;background:none !important}.action-table :deep(.is-spacer .cell){line-height:0}.editable{display:block;overflow:hidden;cursor:text}.editable:hover{color:var(--el-color-primary)}.editable:focus-visible{outline-offset:-2px}.placeholder{color:var(--el-text-color-placeholder)}.cell-editor{display:flex;align-items:center;height:36px;line-height:normal}.cell-editor :deep(.el-select),.cell-editor :deep(.el-input-number){width:100%}
.time-summary{display:flex;flex:none;flex-wrap:wrap;gap:6px 16px;margin:8px 0 0;font-size:12px}.time-summary dt{color:#667085}.time-summary dd{margin:2px 0 0;font-size:14px;font-weight:650;font-variant-numeric:tabular-nums}
.detail-footer{display:flex;flex:none;align-items:center;justify-content:space-between;gap:16px;padding-top:10px}.calculation-note{flex:1;margin:0;color:#667085;font-size:12px;line-height:1.5}.detail-footer .editor-actions{display:flex;flex:none;gap:8px;padding-top:0}
.variant{display:inline-block;flex:none;margin-right:8px;padding:2px 6px;border-radius:4px;background:#eef2ff;color:#4254a6;font-size:12px}.detail-wait,.detail-empty{flex:1}.detail-wait{min-height:160px}.detail-empty{margin:auto}
@container standard-times (max-width:1399.98px){.split.has-detail{grid-template-columns:minmax(0,1fr)}.splitter{display:none}.split.has-detail .list-panel{display:none}}
@media(max-width:720px){.detail-fields{grid-template-columns:1fr 1fr}.detail-footer{flex-direction:column;align-items:stretch}.detail-footer .editor-actions{justify-content:flex-end}}
@media(max-width:480px){.detail-fields{grid-template-columns:1fr}}
</style>
