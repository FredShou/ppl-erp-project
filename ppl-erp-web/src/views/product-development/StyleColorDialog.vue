<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElAutocomplete, ElDialog } from 'element-plus'
import {
  ArrowDown,
  ArrowUp,
  Close,
  CopyDocument,
  Minus,
  Plus,
  Rank,
} from '@element-plus/icons-vue'
import { colorPresets } from './sampleOrderModel'
import type { ColorPresetOption, StyleColorItem } from './sampleOrderModel'

const open = defineModel<boolean>('open', { required: true })

const props = defineProps<{
  colors: StyleColorItem[]
}>()

const emit = defineEmits<{
  apply: [colors: StyleColorItem[]]
}>()

let colorSeq = 1
function createEmptyRow(): StyleColorItem {
  return {
    id: `color-${Date.now()}-${colorSeq++}`,
    color: '',
    color2: '',
    colorExt: '',
    swatchColor: '#ef4444',
  }
}

const rows = ref<StyleColorItem[]>([])
const selectedIndex = ref(0)
const gridWrapRef = ref<HTMLElement | null>(null)
const dragIndex = ref<number | null>(null)
const dropTarget = ref<{ index: number; position: 'before' | 'after' } | null>(null)

watch(open, (val) => {
  if (val) {
    rows.value = props.colors.length
      ? props.colors.map((item) => ({ ...item }))
      : [createEmptyRow()]
    selectedIndex.value = 0
    resetDragState()
  }
})

function closeAndApply() {
  resetDragState()
  const valid = rows.value.filter(
    (item) => item.color.trim() || item.color2.trim() || item.colorExt.trim(),
  )
  emit('apply', valid)
  open.value = false
}

function insertRow() {
  const row = createEmptyRow()
  const idx = rows.value.length ? selectedIndex.value + 1 : 0
  rows.value.splice(idx, 0, row)
  selectedIndex.value = idx
}

function copyRow() {
  const current = rows.value[selectedIndex.value]
  if (!current) {
    insertRow()
    return
  }
  const cloned: StyleColorItem = {
    ...current,
    id: `color-${Date.now()}-${colorSeq++}`,
  }
  const idx = selectedIndex.value + 1
  rows.value.splice(idx, 0, cloned)
  selectedIndex.value = idx
}

function deleteRow() {
  if (!rows.value.length) return
  rows.value.splice(selectedIndex.value, 1)
  if (!rows.value.length) {
    rows.value.push(createEmptyRow())
    selectedIndex.value = 0
  } else if (selectedIndex.value >= rows.value.length) {
    selectedIndex.value = rows.value.length - 1
  }
}

function moveRow(from: number, to: number) {
  if (from < 0 || from >= rows.value.length) return
  const clampedTo = Math.max(0, Math.min(rows.value.length - 1, to))
  if (from === clampedTo) return
  const [item] = rows.value.splice(from, 1)
  rows.value.splice(clampedTo, 0, item)
  selectedIndex.value = clampedTo
}

function moveUp() {
  moveRow(selectedIndex.value, selectedIndex.value - 1)
}

function moveDown() {
  moveRow(selectedIndex.value, selectedIndex.value + 1)
}

function resetDragState() {
  dragIndex.value = null
  dropTarget.value = null
}

function onDragStart(event: DragEvent, index: number) {
  if (!event.dataTransfer) {
    event.preventDefault()
    return
  }
  dragIndex.value = index
  selectedIndex.value = index
  event.dataTransfer.effectAllowed = 'move'
  event.dataTransfer.setData('text/plain', String(index))
  const rowEl = (event.currentTarget as HTMLElement | null)?.closest('tr')
  if (rowEl) {
    event.dataTransfer.setDragImage(rowEl, 20, Math.round(rowEl.offsetHeight / 2))
  }
}

function onRowDragOver(event: DragEvent, index: number) {
  if (dragIndex.value === null) return
  event.preventDefault()
  if (event.dataTransfer) {
    event.dataTransfer.dropEffect = 'move'
  }
  const rowEl = event.currentTarget as HTMLElement | null
  if (rowEl) {
    const rect = rowEl.getBoundingClientRect()
    const position: 'before' | 'after' = event.clientY < rect.top + rect.height / 2 ? 'before' : 'after'
    dropTarget.value = { index, position }
  }
  const scroller = gridWrapRef.value
  if (scroller) {
    const bounds = scroller.getBoundingClientRect()
    if (event.clientY > bounds.bottom - 24) scroller.scrollTop += 12
    else if (event.clientY < bounds.top + 24) scroller.scrollTop -= 12
  }
}

function onRowDrop(event: DragEvent, index: number) {
  if (dragIndex.value === null) return
  event.preventDefault()
  const from = dragIndex.value
  const position = dropTarget.value?.index === index ? dropTarget.value.position : 'before'
  const rawTarget = position === 'after' ? index + 1 : index
  const to = from < rawTarget ? rawTarget - 1 : rawTarget
  moveRow(from, to)
  resetDragState()
}

function onWrapDragOver(event: DragEvent) {
  if (dragIndex.value === null) return
  event.preventDefault()
  if (event.dataTransfer) {
    event.dataTransfer.dropEffect = 'move'
  }
}

function onWrapDrop(event: DragEvent) {
  if (dragIndex.value === null) return
  event.preventDefault()
  if (dropTarget.value) {
    const from = dragIndex.value
    const rawTarget =
      dropTarget.value.position === 'after' ? dropTarget.value.index + 1 : dropTarget.value.index
    const to = from < rawTarget ? rawTarget - 1 : rawTarget
    moveRow(from, to)
  }
  resetDragState()
}

function onDragEnd() {
  resetDragState()
}

function queryColorSuggestions(
  queryString: string,
  cb: (results: ColorPresetOption[]) => void,
) {
  const kw = queryString.trim().toLowerCase()
  if (!kw) {
    cb(colorPresets)
    return
  }
  const matched = colorPresets.filter(
    (item) =>
      item.color.toLowerCase().includes(kw) || item.color2.toLowerCase().includes(kw),
  )
  cb(matched)
}

function applyColorPreset(rowIndex: number, item: Record<string, any>) {
  const target = rows.value[rowIndex]
  if (!target) return
  if (typeof item.color === 'string') target.color = item.color
  if (typeof item.color2 === 'string') target.color2 = item.color2
  if (typeof item.swatchColor === 'string') target.swatchColor = item.swatchColor
  selectedIndex.value = rowIndex
}
</script>

<template>
  <ElDialog
    v-model="open"
    title="颜色"
    width="min(680px, 94vw)"
    class="erp-modal-dialog"
    :before-close="closeAndApply"
    destroy-on-close
  >
    <div class="dialog-shell">
      <aside class="dialog-actions" aria-label="颜色操作">
        <button type="button" class="side-action-btn is-primary" @click="closeAndApply">
          <Close class="action-icon icon-close" aria-hidden="true" />
          <span>关闭</span>
        </button>
        <button type="button" class="side-action-btn" @click="insertRow">
          <Plus class="action-icon icon-add" aria-hidden="true" />
          <span>插入</span>
        </button>
        <button type="button" class="side-action-btn" @click="copyRow">
          <CopyDocument class="action-icon icon-copy" aria-hidden="true" />
          <span>复制</span>
        </button>
        <button type="button" class="side-action-btn" @click="deleteRow">
          <Minus class="action-icon icon-delete" aria-hidden="true" />
          <span>删除</span>
        </button>
        <button type="button" class="side-action-btn" :disabled="selectedIndex <= 0" @click="moveUp">
          <ArrowUp class="action-icon icon-move" aria-hidden="true" />
          <span>向上</span>
        </button>
        <button
          type="button"
          class="side-action-btn"
          :disabled="selectedIndex >= rows.length - 1"
          @click="moveDown"
        >
          <ArrowDown class="action-icon icon-move" aria-hidden="true" />
          <span>向下</span>
        </button>
      </aside>

      <div
        ref="gridWrapRef"
        class="dialog-grid-wrap"
        @dragover="onWrapDragOver"
        @drop="onWrapDrop"
      >
        <table class="classic-grid">
          <thead>
            <tr>
              <th class="col-drag" aria-label="排序" />
              <th style="width: 38%">颜色(英)</th>
              <th style="width: 30%">颜色(中)</th>
              <th>颜色 (扩充)</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="(row, idx) in rows"
              :key="row.id"
              :class="{
                'is-selected': idx === selectedIndex,
                'is-dragging': idx === dragIndex,
                'is-drop-before':
                  dropTarget?.index === idx &&
                  dropTarget.position === 'before' &&
                  dragIndex !== idx,
                'is-drop-after':
                  dropTarget?.index === idx &&
                  dropTarget.position === 'after' &&
                  dragIndex !== idx,
              }"
              @click="selectedIndex = idx"
              @dragover.stop="onRowDragOver($event, idx)"
              @drop.stop="onRowDrop($event, idx)"
            >
              <td class="cell-drag">
                <button
                  type="button"
                  class="drag-handle"
                  draggable="true"
                  :aria-label="`拖动调整第 ${idx + 1} 行顺序`"
                  title="上下拖动调整顺序"
                  @dragstart="onDragStart($event, idx)"
                  @dragend="onDragEnd"
                  @keydown.up.prevent="moveRow(idx, idx - 1)"
                  @keydown.down.prevent="moveRow(idx, idx + 1)"
                >
                  <Rank class="drag-icon" aria-hidden="true" />
                </button>
              </td>
              <td class="cell-primary">
                <ElAutocomplete
                  v-model="row.color"
                  class="grid-autocomplete"
                  value-key="color"
                  :fetch-suggestions="queryColorSuggestions"
                  :trigger-on-focus="true"
                  aria-label="颜色(英)"
                  @focus="selectedIndex = idx"
                  @select="(item) => applyColorPreset(idx, item)"
                >
                  <template #default="{ item }">
                    <span class="preset-option">
                      <span
                        class="preset-swatch"
                        :style="{ backgroundColor: item.swatchColor }"
                      />
                      <span class="preset-en">{{ item.color }}</span>
                      <span class="preset-zh">{{ item.color2 }}</span>
                    </span>
                  </template>
                </ElAutocomplete>
              </td>
              <td>
                <ElAutocomplete
                  v-model="row.color2"
                  class="grid-autocomplete"
                  value-key="color2"
                  :fetch-suggestions="queryColorSuggestions"
                  :trigger-on-focus="true"
                  aria-label="颜色(中)"
                  @focus="selectedIndex = idx"
                  @select="(item) => applyColorPreset(idx, item)"
                >
                  <template #default="{ item }">
                    <span class="preset-option">
                      <span
                        class="preset-swatch"
                        :style="{ backgroundColor: item.swatchColor }"
                      />
                      <span class="preset-zh">{{ item.color2 }}</span>
                      <span class="preset-en">{{ item.color }}</span>
                    </span>
                  </template>
                </ElAutocomplete>
              </td>
              <td>
                <input
                  v-model="row.colorExt"
                  type="text"
                  class="grid-input"
                  aria-label="颜色 (扩充)"
                  @focus="selectedIndex = idx"
                />
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>
  </ElDialog>
</template>

<style scoped>
.dialog-shell {
  display: grid;
  grid-template-columns: 74px minmax(0, 1fr);
  min-height: 360px;
  border: 1px solid #d5dfec;
  border-radius: 6px;
  overflow: hidden;
  background: #fff;
}

.dialog-actions {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 6px;
  border-right: 1px solid #d5dfec;
  background: #f3f6fb;
}

.side-action-btn {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  padding: 7px 4px;
  border: 1px solid transparent;
  border-radius: 5px;
  background: transparent;
  color: #1f2f46;
  font: inherit;
  font-size: 12px;
  cursor: pointer;
}

.side-action-btn:hover:not(:disabled) {
  border-color: #c5d4ea;
  background: #fff;
}

.side-action-btn.is-primary {
  border-color: #cfd9e8;
  background: #fff;
  font-weight: 600;
}

.side-action-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.action-icon {
  width: 18px;
  height: 18px;
}

.icon-close { color: #245bda; }
.icon-add { color: #15803d; }
.icon-copy { color: #2563eb; }
.icon-delete { color: #dc2626; }
.icon-move { color: #0284c7; }

.dialog-grid-wrap {
  overflow: auto;
  background: #fff;
}

.classic-grid {
  width: 100%;
  border-collapse: collapse;
  table-layout: fixed;
  font-size: 13px;
}

.classic-grid th {
  height: 32px;
  padding: 0 8px;
  border-right: 1px solid #d5dfec;
  border-bottom: 1px solid #c9d5e6;
  background: #f1f5fb;
  color: #263951;
  font-weight: 600;
  text-align: left;
}

.classic-grid th.col-drag {
  width: 34px;
  padding: 0;
  text-align: center;
}

.classic-grid th:last-child {
  border-right: 0;
}

.classic-grid td {
  height: 30px;
  padding: 0;
  border-right: 1px solid #dce3ee;
  border-bottom: 1px solid #dce3ee;
}

.classic-grid td:last-child {
  border-right: 0;
}

.classic-grid tr.is-selected td.cell-primary {
  box-shadow: inset 0 0 0 2px #16a34a;
}

.classic-grid tr.is-dragging {
  opacity: 0.45;
  background: #eef4ff;
}

.classic-grid tr.is-drop-before td {
  box-shadow: inset 0 2px 0 0 #2563eb;
}

.classic-grid tr.is-drop-after td {
  box-shadow: inset 0 -2px 0 0 #2563eb;
}

.cell-drag {
  text-align: center;
  background: #f8fafd;
}

.drag-handle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  padding: 0;
  border: 0;
  background: transparent;
  color: #8294ad;
  cursor: grab;
}

.drag-handle:hover {
  color: #2563eb;
  background: #eef4ff;
}

.drag-handle:active {
  cursor: grabbing;
}

.drag-icon {
  width: 14px;
  height: 14px;
}

.grid-input {
  width: 100%;
  height: 100%;
  padding: 0 8px;
  border: 0;
  outline: none;
  background: transparent;
  color: #18263c;
  font: inherit;
  font-size: 13px;
}

.grid-autocomplete {
  display: block;
  width: 100%;
  height: 100%;
}

.grid-autocomplete :deep(.el-input) {
  height: 100%;
}

.grid-autocomplete :deep(.el-input__wrapper) {
  height: 100%;
  padding: 0 8px;
  border-radius: 0;
  background: transparent;
  box-shadow: none;
}

.grid-autocomplete :deep(.el-input__wrapper.is-focus),
.grid-autocomplete :deep(.el-input__wrapper:hover) {
  box-shadow: none;
}

.grid-autocomplete :deep(.el-input__inner) {
  height: 100%;
  color: #18263c;
  font-size: 13px;
}

.preset-option {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
}

.preset-swatch {
  flex: none;
  width: 12px;
  height: 12px;
  border: 1px solid #94a3b8;
  border-radius: 2px;
}

.preset-en {
  color: #18263c;
  font-weight: 500;
}

.preset-zh {
  color: #526580;
}
</style>
