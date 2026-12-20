<script setup lang="ts">
import { computed, onActivated, onBeforeUnmount, onDeactivated, onMounted, ref, shallowRef } from 'vue'
import {
  ElAutocomplete,
  ElButton,
  ElDropdown,
  ElDropdownItem,
  ElDropdownMenu,
  ElInput,
  ElMessage,
  ElPopover,
} from 'element-plus'
import {
  ArrowDown,
  ArrowUp,
  Check,
  Close,
  CopyDocument,
  Delete,
  Document,
  Edit,
  EditPen,
  Grid,
  Link,
  Minus,
  Operation,
  Plus,
  Sort,
  Switch,
  Upload,
} from '@element-plus/icons-vue'
import type { MaterialDetail, MaterialOptions } from '../../api/materials'
import { sampleOrdersApi } from '../../api/sampleOrders'
import type { SampleOrderPersonnelOption } from '../../api/sampleOrders'
import BomItemDialog from './BomItemDialog.vue'
import MaterialPickerDialog from './MaterialPickerDialog.vue'
import {
  applyMaterialToBomItem,
  cloneBomItem,
  colorPresets,
  createDefaultBomItem,
  formatBomMaterialColor,
  formatBomMaterialSize,
  formatColorDisplay,
} from './sampleOrderModel'
import type { BomColorMapping, BomItem, StyleColorItem, StyleSizeItem } from './sampleOrderModel'

const props = defineProps<{
  orderNo: string
  styleNo: string
  items: BomItem[]
  styleColors?: StyleColorItem[]
  styleSizes?: StyleSizeItem[]
  buyerOptions: SampleOrderPersonnelOption[]
  personnelLoading?: boolean
}>()

const selectedId = ref<string | null>(null)
const hoveredId = ref<string | null>(null)
const isTransposed = ref(false)
const colorGroupsExpanded = ref(true)
const colorGroupEditMode = ref(false)
const activeEditGroupCode = ref('')
const activeColorRowIdx = ref<number | null>(null)
const newColorGroupInput = ref('')
const addGroupPopoverRef = ref<{ hide?: () => void } | null>(null)
const colorCellPopoverRefs = ref<Record<number, { hide?: () => void } | null>>({})
const colorGroupPresetCodes = ['A', 'B', 'C', 'D', 'E'] as const
const customColorGroups = ref<Record<string, { code: string; mappings: BomColorMapping[] }>>({})
const dialogOpen = ref(false)
const dialogMode = ref<'create' | 'edit'>('create')
const editingItem = ref<BomItem | null>(null)
const importPickerOpen = ref(false)
const materialOptions = shallowRef<MaterialOptions | null>(null)
let materialOptionsController: AbortController | undefined

async function loadMaterialOptions() {
  materialOptionsController?.abort()
  const controller = new AbortController()
  materialOptionsController = controller
  try {
    const options = await sampleOrdersApi.materialOptions(controller.signal)
    if (!controller.signal.aborted) {
      materialOptions.value = options
    }
  } catch (error) {
    if (controller.signal.aborted || (error instanceof DOMException && error.name === 'AbortError')) return
    ElMessage.error(error instanceof Error ? error.message : '加载物料基础选项失败')
  }
}

let isDeactivated = false

onMounted(() => {
  void loadMaterialOptions()
})

onActivated(() => {
  if (!isDeactivated) return
  isDeactivated = false
  void loadMaterialOptions()
})

onDeactivated(() => {
  isDeactivated = true
  materialOptionsController?.abort()
})

onBeforeUnmount(() => {
  materialOptionsController?.abort()
})

const selectedIndex = computed(() =>
  selectedId.value ? props.items.findIndex((item) => item.id === selectedId.value) : -1,
)

const displayOrderNo = computed(() => props.orderNo.trim() || 'UNTITLED')
const displayStyleNo = computed(() => props.styleNo.trim() || '<New>')

interface ColorGroupSummaryItem {
  code: string
  itemCount: number
  mappings: BomColorMapping[]
}

interface MaterialColorSuggestion {
  value: string
  label: string
  swatchColor: string
}

const colorGroupsSummary = computed<ColorGroupSummaryItem[]>(() => {
  const map = new Map<string, ColorGroupSummaryItem>()
  for (const [key, entry] of Object.entries(customColorGroups.value)) {
    map.set(key, {
      code: entry.code,
      itemCount: 0,
      mappings: entry.mappings.map((m) => ({ ...m })),
    })
  }
  for (const item of props.items) {
    const code = (item.colorGroup ?? '').trim()
    if (!code) continue
    const key = code.toUpperCase()
    const existing = map.get(key)
    const itemMappings = item.colorGroupMappings ?? []
    if (!existing) {
      map.set(key, {
        code,
        itemCount: 1,
        mappings: itemMappings.map((m) => ({ ...m })),
      })
    } else {
      existing.itemCount += 1
      if (existing.mappings.length === 0 && itemMappings.length > 0) {
        existing.mappings = itemMappings.map((m) => ({ ...m }))
      }
    }
  }
  return Array.from(map.values()).sort((a, b) => a.code.localeCompare(b.code))
})

const activeEditGroup = computed<ColorGroupSummaryItem | null>(() => {
  if (colorGroupsSummary.value.length === 0) return null
  const key = activeEditGroupCode.value.trim().toUpperCase()
  if (key) {
    const found = colorGroupsSummary.value.find((g) => g.code.toUpperCase() === key)
    if (found) return found
  }
  return colorGroupsSummary.value[0]
})

function resolveSwatchColor(text: string): string {
  const raw = text.trim()
  if (!raw) return ''
  const upper = raw.toUpperCase()
  for (const sc of props.styleColors ?? []) {
    const base = sc.color.trim().toUpperCase()
    const display = formatColorDisplay(sc).trim().toUpperCase()
    if ((base && (upper === base || upper.startsWith(`${base} `))) || (display && upper === display)) {
      return sc.swatchColor || '#1f2937'
    }
  }
  for (const preset of colorPresets) {
    if (upper.includes(preset.color) || (preset.color2 && raw.includes(preset.color2))) {
      return preset.swatchColor
    }
  }
  return ''
}

function buildSyncedMappings(sourceMappings: BomColorMapping[] = []): BomColorMapping[] {
  const colors = props.styleColors ?? []
  if (colors.length === 0) {
    return sourceMappings.map((m) => ({ ...m }))
  }
  const byId = new Map<string, BomColorMapping>()
  const byName = new Map<string, BomColorMapping>()
  for (const row of sourceMappings) {
    if (row.garmentColorId) {
      byId.set(row.garmentColorId, row)
    }
    const key = row.garmentColor.trim().toUpperCase()
    if (key) {
      byName.set(key, row)
    }
  }
  return colors.map((sc) => {
    const label = formatColorDisplay(sc) || sc.color.trim()
    const matched = byId.get(sc.id) ?? byName.get(label.trim().toUpperCase()) ?? byName.get(sc.color.trim().toUpperCase())
    const matColor = matched?.materialColor ?? ''
    return {
      garmentColorId: sc.id,
      garmentColor: label,
      swatchColor: sc.swatchColor || '#1f2937',
      materialColor: matColor,
      materialSwatchColor: matched?.materialSwatchColor || resolveSwatchColor(matColor),
    }
  })
}

const displayGarmentRows = computed<BomColorMapping[]>(() => {
  const grp = activeEditGroup.value
  if (grp && grp.mappings.length > 0) {
    return buildSyncedMappings(grp.mappings)
  }
  return buildSyncedMappings([])
})

function hasColorGroupCode(code: string): boolean {
  const key = code.trim().toUpperCase()
  return colorGroupsSummary.value.some((g) => g.code.toUpperCase() === key)
}

function getGroupMappingForRow(
  group: { mappings: BomColorMapping[] },
  row: BomColorMapping,
): BomColorMapping | undefined {
  if (row.garmentColorId) {
    const byId = group.mappings.find((m) => m.garmentColorId === row.garmentColorId)
    if (byId) return byId
  }
  const key = row.garmentColor.trim().toUpperCase()
  return group.mappings.find((m) => m.garmentColor.trim().toUpperCase() === key)
}

function commitGroupMappings(code: string, mappings: BomColorMapping[]) {
  const trimmed = code.trim()
  if (!trimmed) return
  const key = trimmed.toUpperCase()
  const cloned = mappings.map((m) => ({ ...m }))
  customColorGroups.value = {
    ...customColorGroups.value,
    [key]: { code: trimmed, mappings: cloned },
  }
  for (const item of props.items) {
    if ((item.colorGroup ?? '').trim().toUpperCase() === key) {
      item.colorGroupMappings = cloned.map((m) => ({ ...m }))
    }
  }
}

function openGroupEditor(code?: string) {
  colorGroupsExpanded.value = true
  colorGroupEditMode.value = true
  const target = code
    ? colorGroupsSummary.value.find((g) => g.code.toUpperCase() === code.trim().toUpperCase())
    : colorGroupsSummary.value[0]
  if (target) {
    activeEditGroupCode.value = target.code
    if (target.mappings.length === 0 && (props.styleColors?.length ?? 0) > 0) {
      commitGroupMappings(target.code, buildSyncedMappings([]))
    }
  }
}

function closeGroupEditor() {
  colorGroupEditMode.value = false
  activeColorRowIdx.value = null
}

function addOrSelectColorGroup(rawCode: string) {
  const trimmed = rawCode.trim()
  if (!trimmed) return
  const key = trimmed.toUpperCase()
  const existing = colorGroupsSummary.value.find((g) => g.code.toUpperCase() === key)
  if (!existing) {
    commitGroupMappings(trimmed, buildSyncedMappings([]))
    ElMessage.success(`已新增颜色组「${trimmed}」`)
  } else if (existing.mappings.length === 0 && (props.styleColors?.length ?? 0) > 0) {
    commitGroupMappings(existing.code, buildSyncedMappings([]))
  }
  activeEditGroupCode.value = existing?.code ?? trimmed
  colorGroupsExpanded.value = true
  colorGroupEditMode.value = true
  newColorGroupInput.value = ''
  addGroupPopoverRef.value?.hide?.()
}

function removeUnusedColorGroup(code: string) {
  const key = code.trim().toUpperCase()
  const target = colorGroupsSummary.value.find((g) => g.code.toUpperCase() === key)
  if (!target) return
  if (target.itemCount > 0) {
    ElMessage.warning(`颜色组「${target.code}」已有 ${target.itemCount} 项物料使用，无法直接删除`)
    return
  }
  const next = { ...customColorGroups.value }
  delete next[key]
  customColorGroups.value = next
  if (activeEditGroupCode.value.trim().toUpperCase() === key) {
    const remaining = colorGroupsSummary.value.filter((g) => g.code.toUpperCase() !== key)
    activeEditGroupCode.value = remaining[0]?.code ?? ''
    if (remaining.length === 0) {
      colorGroupEditMode.value = false
    }
  }
  ElMessage.success(`已删除颜色组「${target.code}」`)
}

function setColorCellPopoverRef(idx: number, el: unknown) {
  colorCellPopoverRefs.value[idx] = (el as { hide?: () => void } | null) ?? null
}

function queryMaterialColorSuggestions(
  queryString: string,
  cb: (results: MaterialColorSuggestion[]) => void,
) {
  const q = queryString.trim().toLowerCase()
  const list: MaterialColorSuggestion[] = []
  const seen = new Set<string>()
  for (const sc of props.styleColors ?? []) {
    const label = formatColorDisplay(sc) || sc.color.trim()
    if (!label) continue
    const key = label.toUpperCase()
    if (!seen.has(key)) {
      seen.add(key)
      list.push({
        value: label,
        label,
        swatchColor: sc.swatchColor || '#1f2937',
      })
    }
  }
  for (const preset of colorPresets) {
    const value = `${preset.color} (${preset.color2})`
    const key = value.toUpperCase()
    if (!seen.has(key)) {
      seen.add(key)
      list.push({
        value,
        label: value,
        swatchColor: preset.swatchColor,
      })
    }
  }
  cb(q ? list.filter((item) => item.label.toLowerCase().includes(q)) : list)
}

function updateActiveGroupRowColor(row: BomColorMapping, materialColor: string, swatchColor?: string) {
  const grp = activeEditGroup.value
  if (!grp) return
  const rows = displayGarmentRows.value.map((r) => ({ ...r }))
  const target = rows.find((r) =>
    (row.garmentColorId && r.garmentColorId === row.garmentColorId)
    || r.garmentColor.trim().toUpperCase() === row.garmentColor.trim().toUpperCase(),
  )
  if (!target) return
  target.materialColor = materialColor
  target.materialSwatchColor = swatchColor || resolveSwatchColor(materialColor)
  commitGroupMappings(grp.code, rows)
}

function onColorGroupMaterialInput(row: BomColorMapping, val: string) {
  updateActiveGroupRowColor(row, val)
}

function onColorGroupAutocompleteSelect(row: BomColorMapping, item: Record<string, unknown>) {
  const value = String(item.value ?? '')
  const swatch = String(item.swatchColor ?? '')
  updateActiveGroupRowColor(row, value, swatch)
}

function pickMaterialColorForRow(idx: number, row: BomColorMapping, label: string, swatchColor?: string) {
  updateActiveGroupRowColor(row, label, swatchColor)
  colorCellPopoverRefs.value[idx]?.hide?.()
}

function onColorGroupCopyCommand(command: string) {
  const grp = activeEditGroup.value
  if (!grp) return
  const rows = displayGarmentRows.value.map((r) => ({ ...r }))
  if (command === 'sync-style-colors') {
    if ((props.styleColors?.length ?? 0) === 0) {
      ElMessage.warning('当前款式尚未维护颜色，请先在「款式」页签添加颜色')
      return
    }
    const synced = buildSyncedMappings(grp.mappings)
    commitGroupMappings(grp.code, synced)
    ElMessage.success(`已同步 ${synced.length} 个款式颜色`)
    return
  }
  if (command === 'copy-garment-colors') {
    if (!rows.length) return
    for (const row of rows) {
      row.materialColor = row.garmentColor
      row.materialSwatchColor = row.swatchColor || resolveSwatchColor(row.garmentColor)
    }
    commitGroupMappings(grp.code, rows)
    ElMessage.success(`已将颜色组「${grp.code}」设为同色配`)
    return
  }
  if (command === 'copy-first-row') {
    if (!rows.length) return
    const firstVal = rows[0].materialColor.trim()
    if (!firstVal) {
      ElMessage.warning('请先填写第一行的物料颜色')
      return
    }
    for (const row of rows) {
      row.materialColor = firstVal
      row.materialSwatchColor = rows[0].materialSwatchColor || resolveSwatchColor(firstVal)
    }
    commitGroupMappings(grp.code, rows)
    ElMessage.success(`已将颜色组「${grp.code}」全部物料颜色填充为 ${firstVal}`)
    return
  }
  if (command.startsWith('copy-group::')) {
    const sourceCode = command.slice('copy-group::'.length)
    const source = colorGroupsSummary.value.find((g) => g.code === sourceCode)
    if (source) {
      commitGroupMappings(grp.code, buildSyncedMappings(source.mappings))
      ElMessage.success(`已从颜色组「${sourceCode}」复制配色到「${grp.code}」`)
    }
  }
}

function openCreateDialog() {
  dialogMode.value = 'create'
  editingItem.value = null
  dialogOpen.value = true
}

function openEditDialog(row?: BomItem) {
  const target = row ?? (selectedIndex.value >= 0 ? props.items[selectedIndex.value] : null)
  if (!target) {
    ElMessage.warning('请先选择一条物料单记录')
    return
  }
  selectedId.value = target.id
  dialogMode.value = 'edit'
  editingItem.value = cloneBomItem(target)
  dialogOpen.value = true
}

function onDialogSubmit(item: BomItem) {
  const groupCode = (item.colorGroup ?? '').trim()
  if (groupCode) {
    const existingGroup = colorGroupsSummary.value.find(
      (g) => g.code.toUpperCase() === groupCode.toUpperCase(),
    )
    if (existingGroup && existingGroup.mappings.length > 0) {
      item.colorGroupMappings = existingGroup.mappings.map((m) => ({ ...m }))
    } else if (!item.colorGroupMappings || item.colorGroupMappings.length === 0) {
      item.colorGroupMappings = buildSyncedMappings([])
    }
  }
  if (dialogMode.value === 'edit') {
    const idx = props.items.findIndex((x) => x.id === item.id)
    if (idx >= 0) {
      props.items.splice(idx, 1, item)
      selectedId.value = item.id
    }
  } else {
    props.items.push(item)
    selectedId.value = item.id
  }
}

function copySelected() {
  if (selectedIndex.value < 0) {
    ElMessage.warning('请先选择要复制的物料单记录')
    return
  }
  const source = props.items[selectedIndex.value]
  const cloned: BomItem = {
    ...cloneBomItem(source),
    id: `bom-${Date.now()}-${props.items.length + 1}`,
    seq: props.items.length + 1,
  }
  props.items.splice(selectedIndex.value + 1, 0, cloned)
  selectedId.value = cloned.id
}

function deleteSelected() {
  const idx = selectedIndex.value
  if (idx < 0) {
    ElMessage.warning('请先选择要删除的物料单记录')
    return
  }
  props.items.splice(idx, 1)
  const fallback = props.items[idx] ?? props.items[idx - 1]
  selectedId.value = fallback ? fallback.id : null
}

function moveUp() {
  const idx = selectedIndex.value
  if (idx <= 0) return
  const [item] = props.items.splice(idx, 1)
  props.items.splice(idx - 1, 0, item)
}

function moveDown() {
  const idx = selectedIndex.value
  if (idx < 0 || idx >= props.items.length - 1) return
  const [item] = props.items.splice(idx, 1)
  props.items.splice(idx + 1, 0, item)
}

function renumberRows() {
  props.items.forEach((item, index) => {
    item.seq = index + 1
  })
  ElMessage.success('已重新编号')
}

function onImportCommand(command: string) {
  if (command === '从物料库导入') {
    importPickerOpen.value = true
    return
  }
  onToolNotice(command)
}

function onImportMaterials(materials: MaterialDetail[]) {
  if (!materials.length) return
  const baseSeq = props.items.length
  const now = Date.now()
  let lastId: string | null = null
  materials.forEach((material, idx) => {
    const seq = baseSeq + idx + 1
    const item = createDefaultBomItem(seq)
    item.id = `bom-${now}-${seq}-${idx}`
    applyMaterialToBomItem(item, material)
    props.items.push(item)
    lastId = item.id
  })
  if (lastId) {
    selectedId.value = lastId
  }
  ElMessage.success(`已从物料库导入 ${materials.length} 条物料`)
}

function toggleTranspose() {
  isTransposed.value = !isTransposed.value
  selectedId.value = null
  hoveredId.value = null
}

function onOptionCommand(command: string) {
  if (command === 'transpose') {
    toggleTranspose()
    return
  }
  onToolNotice(command)
}

function onToolNotice(name: string) {
  ElMessage.info(`「${name}」功能将在后续接入`)
}

function formatUnitConsumption(item: BomItem): string {
  const qty = item.consumption.trim()
  const unit = item.consumptionUnit.trim()
  if (!qty) return ''
  return unit ? `${qty} ${unit}` : qty
}

interface BomFieldDef {
  key: string
  label: string
  editable?: boolean
  isMaterialNo?: boolean
  getValue: (item: BomItem) => string | number
  getTitle?: (item: BomItem) => string
}

const bomFields: BomFieldDef[] = [
  { key: 'seq', label: '序列', getValue: (row) => row.seq },
  { key: 'materialType', label: '种类', getValue: (row) => row.materialType },
  { key: 'itemNo', label: '项目编号', getValue: (row) => row.itemNo },
  { key: 'position', label: '部位', editable: true, getValue: (row) => row.position, getTitle: (row) => row.position },
  {
    key: 'materialNo',
    label: '物料编号',
    isMaterialNo: true,
    getValue: (row) => row.materialNo,
    getTitle: (row) => (row.materialId ? `已关联物料库 (${row.materialNo})` : row.materialNo),
  },
  { key: 'description', label: '描述', getValue: (row) => row.description, getTitle: (row) => row.description },
  { key: 'unitConsumption', label: '单位用量', getValue: (row) => formatUnitConsumption(row) },
  { key: 'wastagePct', label: '损耗%', editable: true, getValue: (row) => row.wastagePct },
  { key: 'colorGroup', label: '颜色组', getValue: (row) => row.colorGroup ?? '', getTitle: (row) => row.colorGroup ?? '' },
  { key: 'materialColor', label: '物料颜色', getValue: (row) => formatBomMaterialColor(row), getTitle: (row) => formatBomMaterialColor(row) },
  { key: 'materialSize', label: '物料尺码', getValue: (row) => formatBomMaterialSize(row), getTitle: (row) => formatBomMaterialSize(row) },
  { key: 'supplier', label: '供应商', editable: true, getValue: (row) => row.supplier, getTitle: (row) => row.supplier },
  { key: 'supplierName', label: '供应商名称', getValue: (row) => row.supplierName, getTitle: (row) => row.supplierName },
]
</script>

<template>
  <div class="bom-panel">
    <div class="bom-toolbar" role="toolbar" aria-label="物料单操作栏">
      <div class="toolbar-group">
        <ElDropdown trigger="click" @command="(cmd) => (cmd === 'copy' ? copySelected() : onToolNotice(cmd))">
          <ElButton size="small" text :icon="CopyDocument">
            复制
            <ArrowDown class="btn-caret" aria-hidden="true" />
          </ElButton>
          <template #dropdown>
            <ElDropdownMenu>
              <ElDropdownItem command="copy">复制选中行</ElDropdownItem>
              <ElDropdownItem command="从款式复制物料单">从款式复制物料单</ElDropdownItem>
            </ElDropdownMenu>
          </template>
        </ElDropdown>

        <ElButton size="small" text class="btn-add" :icon="Plus" @click="openCreateDialog">
          新增
        </ElButton>

        <ElButton size="small" text class="btn-edit" :icon="Edit" @click="openEditDialog()">
          修改
        </ElButton>

        <ElButton size="small" text class="btn-delete" :icon="Minus" @click="deleteSelected">
          删除
        </ElButton>
      </div>

      <span class="toolbar-divider" aria-hidden="true" />

      <div class="toolbar-group">
        <ElButton size="small" text :icon="EditPen" @click="onToolNotice('批量修改')">批量修改</ElButton>
      </div>

      <span class="toolbar-divider" aria-hidden="true" />

      <div class="toolbar-group">
        <ElButton size="small" text :icon="ArrowUp" :disabled="selectedIndex <= 0" @click="moveUp">
          向上
        </ElButton>
        <ElButton
          size="small"
          text
          :icon="ArrowDown"
          :disabled="selectedIndex < 0 || selectedIndex >= items.length - 1"
          @click="moveDown"
        >
          向下
        </ElButton>
        <ElButton size="small" text :icon="Sort" :disabled="!items.length" @click="renumberRows">
          重新编号
        </ElButton>
      </div>

      <span class="toolbar-divider" aria-hidden="true" />

      <div class="toolbar-group">
        <ElButton size="small" text :icon="Document" @click="onToolNotice('Excel')">Excel</ElButton>
        <ElButton size="small" text :icon="Grid" @click="onToolNotice('列设置')">列</ElButton>
        <ElButton
          size="small"
          text
          :icon="Switch"
          :class="{ 'btn-toggle-active': isTransposed }"
          :aria-pressed="isTransposed"
          :title="isTransposed ? '切换回标准行展示' : '切换为行转列展示'"
          @click="toggleTranspose"
        >
          行转列
        </ElButton>
        <ElDropdown trigger="click" @command="onOptionCommand">
          <ElButton size="small" text :icon="Operation">
            选项
            <ArrowDown class="btn-caret" aria-hidden="true" />
          </ElButton>
          <template #dropdown>
            <ElDropdownMenu>
              <ElDropdownItem command="transpose">
                <span class="dropdown-check-item">
                  <Check v-if="isTransposed" class="dropdown-check-icon" aria-hidden="true" />
                  <span v-else class="dropdown-check-placeholder" aria-hidden="true" />
                  <span>行转列展示</span>
                </span>
              </ElDropdownItem>
              <ElDropdownItem divided command="显示/隐藏停用物料">显示/隐藏停用物料</ElDropdownItem>
              <ElDropdownItem command="按种类分组">按种类分组</ElDropdownItem>
            </ElDropdownMenu>
          </template>
        </ElDropdown>
      </div>

      <span class="toolbar-divider" aria-hidden="true" />

      <div class="toolbar-group">
        <ElDropdown trigger="click" @command="onImportCommand">
          <ElButton size="small" text :icon="Upload">
            导入
            <ArrowDown class="btn-caret" aria-hidden="true" />
          </ElButton>
          <template #dropdown>
            <ElDropdownMenu>
              <ElDropdownItem command="从 Excel 导入">从 Excel 导入</ElDropdownItem>
              <ElDropdownItem command="从物料库导入">从物料库导入</ElDropdownItem>
            </ElDropdownMenu>
          </template>
        </ElDropdown>
      </div>
    </div>

    <div class="bom-context-bar">
      <div class="context-field">
        <label>订单编号</label>
        <ElInput :model-value="displayOrderNo" size="small" readonly class="context-input" />
      </div>
      <div class="context-field">
        <label>款式编号</label>
        <ElInput :model-value="displayStyleNo" size="small" readonly class="context-input context-input--style" />
      </div>
    </div>

    <div class="bom-cg-overview">
      <div class="bom-cg-overview-head">
        <span class="bom-cg-overview-title">
          颜色组配色一览
          <span class="bom-cg-overview-count">（{{ colorGroupsSummary.length }} 组）</span>
        </span>
        <div class="bom-cg-overview-actions">
          <ElPopover
            ref="addGroupPopoverRef"
            placement="bottom-end"
            :width="260"
            trigger="click"
          >
            <template #reference>
              <button type="button" class="bom-cg-action-btn">
                <Plus class="bom-cg-action-icon" aria-hidden="true" />
                新增颜色组
              </button>
            </template>
            <div class="bom-cg-add-pop">
              <div class="bom-cg-add-pop-title">快速新增颜色组</div>
              <div class="bom-cg-preset-row">
                <button
                  v-for="code in colorGroupPresetCodes"
                  :key="code"
                  type="button"
                  class="bom-cg-preset-chip"
                  :class="{ 'has-data': hasColorGroupCode(code) }"
                  @click="addOrSelectColorGroup(code)"
                >
                  {{ code }}
                </button>
              </div>
              <div class="bom-cg-add-custom">
                <ElInput
                  v-model="newColorGroupInput"
                  size="small"
                  placeholder="自定义组名（如 F / 主料）"
                  @keyup.enter="addOrSelectColorGroup(newColorGroupInput)"
                />
                <ElButton
                  size="small"
                  type="primary"
                  :disabled="!newColorGroupInput.trim()"
                  @click="addOrSelectColorGroup(newColorGroupInput)"
                >
                  确定
                </ElButton>
              </div>
            </div>
          </ElPopover>
          <button
            v-if="colorGroupsSummary.length > 0 && !colorGroupEditMode"
            type="button"
            class="bom-cg-action-btn"
            @click="openGroupEditor()"
          >
            <Edit class="bom-cg-action-icon" aria-hidden="true" />
            维护配色
          </button>
          <button
            v-else-if="colorGroupEditMode"
            type="button"
            class="bom-cg-action-btn is-done"
            @click="closeGroupEditor"
          >
            <Check class="bom-cg-action-icon" aria-hidden="true" />
            完成编辑
          </button>
          <button
            v-if="colorGroupsSummary.length > 0"
            type="button"
            class="bom-cg-toggle-btn"
            @click="colorGroupsExpanded = !colorGroupsExpanded"
          >
            {{ colorGroupsExpanded ? '收起' : '展开' }}
          </button>
        </div>
      </div>

      <div v-if="colorGroupsSummary.length === 0" class="bom-cg-empty-bar">
        暂无颜色组，点击右上角「新增颜色组」预先配置配色，或在物料单中选择颜色组
      </div>

      <template v-else-if="colorGroupsExpanded">
        <div v-if="!colorGroupEditMode" class="bom-cg-cards">
          <div
            v-for="grp in colorGroupsSummary"
            :key="grp.code"
            class="bom-cg-card is-clickable"
            title="点击维护该颜色组配色"
            @click="openGroupEditor(grp.code)"
          >
            <div class="bom-cg-card-head">
              <span class="bom-cg-badge">{{ grp.code }}</span>
              <span class="bom-cg-card-meta">{{ grp.itemCount }} 项物料</span>
            </div>
            <div v-if="grp.mappings.length > 0" class="bom-cg-pair-list">
              <span
                v-for="m in grp.mappings"
                :key="m.garmentColorId || m.garmentColor"
                class="bom-cg-pair"
                :title="`${m.garmentColor} → ${m.materialColor || '未填'}`"
              >
                <span class="bom-swatch" :style="{ backgroundColor: m.swatchColor || '#1f2937' }" />
                <span class="bom-cg-pair-garment">{{ m.garmentColor }}</span>
                <span class="bom-cg-pair-arrow">→</span>
                <span
                  v-if="m.materialSwatchColor"
                  class="bom-swatch"
                  :style="{ backgroundColor: m.materialSwatchColor }"
                />
                <span class="bom-cg-pair-mat" :class="{ 'is-empty': !m.materialColor.trim() }">
                  {{ m.materialColor.trim() || '未填' }}
                </span>
              </span>
            </div>
            <span v-else class="bom-cg-card-empty">暂无配色明细，点击维护</span>
            <span class="bom-cg-card-edit-hint">编辑配色</span>
          </div>
        </div>

        <div v-else class="bom-cg-editor">
          <div class="bom-cg-editor-toolbar">
            <div class="bom-cg-editor-tabs">
              <button
                v-for="grp in colorGroupsSummary"
                :key="grp.code"
                type="button"
                class="bom-cg-tab-chip"
                :class="{ 'is-active': activeEditGroup?.code === grp.code }"
                @click="openGroupEditor(grp.code)"
              >
                <span>{{ grp.code }}</span>
                <span class="bom-cg-tab-count">{{ grp.itemCount }}</span>
              </button>
            </div>
            <div class="bom-cg-editor-actions">
              <ElDropdown v-if="activeEditGroup" trigger="click" @command="onColorGroupCopyCommand">
                <ElButton size="small" text :icon="CopyDocument">
                  复制 / 填充
                </ElButton>
                <template #dropdown>
                  <ElDropdownMenu>
                    <ElDropdownItem command="copy-garment-colors">复制衣服颜色（同色配）</ElDropdownItem>
                    <ElDropdownItem command="copy-first-row">首行物料颜色填充全部</ElDropdownItem>
                    <ElDropdownItem command="sync-style-colors">刷新款式颜色</ElDropdownItem>
                    <template v-if="colorGroupsSummary.length > 1">
                      <ElDropdownItem
                        v-for="(grp, gIdx) in colorGroupsSummary.filter((g) => g.code !== activeEditGroup?.code)"
                        :key="grp.code"
                        :divided="gIdx === 0"
                        :command="`copy-group::${grp.code}`"
                      >
                        从颜色组「{{ grp.code }}」复制配色
                      </ElDropdownItem>
                    </template>
                  </ElDropdownMenu>
                </template>
              </ElDropdown>
              <ElButton
                v-if="activeEditGroup && activeEditGroup.itemCount === 0"
                size="small"
                text
                type="danger"
                :icon="Delete"
                @click="removeUnusedColorGroup(activeEditGroup.code)"
              >
                删除组
              </ElButton>
              <ElButton
                size="small"
                text
                :icon="Close"
                title="退出配色编辑"
                @click="closeGroupEditor"
              />
            </div>
          </div>

          <div class="bom-cg-table-wrap">
            <table
              v-if="displayGarmentRows.length > 0"
              class="bom-cg-table"
              :class="{ 'is-comparing': colorGroupsSummary.length > 1 }"
            >
              <thead>
                <tr>
                  <th class="cg-col-garment">衣服颜色</th>
                  <th
                    v-for="col in colorGroupsSummary"
                    :key="col.code"
                    :class="activeEditGroup?.code === col.code ? 'cg-col-material cg-col-current' : 'cg-col-ref'"
                    :title="activeEditGroup?.code === col.code ? `正在编辑颜色组 ${col.code}` : `点击切换到颜色组「${col.code}」`"
                    @click="activeEditGroup?.code !== col.code && openGroupEditor(col.code)"
                  >
                    <span>{{ col.code }}</span>
                    <span v-if="activeEditGroup?.code === col.code" class="cg-col-tag">编辑中</span>
                    <span class="cg-col-count">{{ col.itemCount }}项</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                <tr
                  v-for="(row, idx) in displayGarmentRows"
                  :key="row.garmentColorId || row.garmentColor"
                  :class="{ 'is-active-row': activeColorRowIdx === idx }"
                >
                  <td class="cg-garment-cell" :title="row.garmentColor">
                    <span class="cg-color-label">
                      <span
                        class="cg-swatch"
                        :style="{ backgroundColor: row.swatchColor || '#1f2937' }"
                      />
                      <span class="cg-color-text">{{ row.garmentColor }}</span>
                    </span>
                  </td>
                  <template
                    v-for="col in colorGroupsSummary"
                    :key="`${col.code}-${row.garmentColorId || row.garmentColor}`"
                  >
                    <td
                      v-if="activeEditGroup?.code === col.code"
                      class="cg-material-cell"
                      @click="activeColorRowIdx = idx"
                    >
                      <div class="cg-material-input-wrap">
                        <span
                          v-if="row.materialSwatchColor"
                          class="cg-swatch"
                          :style="{ backgroundColor: row.materialSwatchColor }"
                        />
                        <ElAutocomplete
                          :model-value="row.materialColor"
                          class="cg-cell-autocomplete"
                          size="small"
                          :fetch-suggestions="queryMaterialColorSuggestions"
                          :trigger-on-focus="true"
                          :aria-label="`${row.garmentColor} 对应物料颜色`"
                          @focus="activeColorRowIdx = idx"
                          @update:model-value="(v) => onColorGroupMaterialInput(row, String(v ?? ''))"
                          @select="(item) => onColorGroupAutocompleteSelect(row, item)"
                        >
                          <template #default="{ item }">
                            <span class="cg-ac-option">
                              <span class="cg-swatch" :style="{ backgroundColor: item.swatchColor }" />
                              <span>{{ item.label }}</span>
                            </span>
                          </template>
                        </ElAutocomplete>
                        <ElPopover
                          :ref="(el) => setColorCellPopoverRef(idx, el)"
                          placement="bottom-end"
                          :width="240"
                          trigger="click"
                        >
                          <template #reference>
                            <button
                              type="button"
                              class="cg-cell-lookup-btn"
                              title="选择颜色"
                            >
                              ...
                            </button>
                          </template>
                          <div class="cg-cell-picker">
                            <template v-if="styleColors?.length">
                              <div class="cg-pop-title">款式颜色</div>
                              <div class="cg-cell-picker-list">
                                <button
                                  v-for="sc in styleColors"
                                  :key="sc.id"
                                  type="button"
                                  class="cg-cell-picker-item"
                                  @click="pickMaterialColorForRow(idx, row, formatColorDisplay(sc) || sc.color, sc.swatchColor)"
                                >
                                  <span class="cg-swatch" :style="{ backgroundColor: sc.swatchColor || '#1f2937' }" />
                                  <span>{{ formatColorDisplay(sc) || sc.color }}</span>
                                </button>
                              </div>
                              <div class="cg-pop-divider" />
                            </template>
                            <div class="cg-pop-title">常用颜色</div>
                            <div class="cg-cell-picker-list">
                              <button
                                v-for="preset in colorPresets"
                                :key="preset.color"
                                type="button"
                                class="cg-cell-picker-item"
                                @click="pickMaterialColorForRow(idx, row, `${preset.color} (${preset.color2})`, preset.swatchColor)"
                              >
                                <span class="cg-swatch" :style="{ backgroundColor: preset.swatchColor }" />
                                <span>{{ preset.color }} ({{ preset.color2 }})</span>
                              </button>
                            </div>
                          </div>
                        </ElPopover>
                      </div>
                    </td>
                    <td
                      v-else
                      class="cg-ref-cell"
                      :title="`${col.code}: ${getGroupMappingForRow(col, row)?.materialColor || '未填'}（点击切换到该组编辑）`"
                      @click="openGroupEditor(col.code)"
                    >
                      <span
                        v-if="getGroupMappingForRow(col, row)?.materialColor"
                        class="cg-color-label"
                      >
                        <span
                          v-if="getGroupMappingForRow(col, row)?.materialSwatchColor"
                          class="cg-swatch"
                          :style="{ backgroundColor: getGroupMappingForRow(col, row)?.materialSwatchColor }"
                        />
                        <span class="cg-color-text">{{ getGroupMappingForRow(col, row)?.materialColor }}</span>
                      </span>
                      <span v-else class="cg-ref-empty">-</span>
                    </td>
                  </template>
                </tr>
              </tbody>
            </table>
            <div v-else class="cg-table-empty">
              <div>当前款式尚未维护颜色，请先在「款式」页签添加颜色</div>
            </div>
          </div>
        </div>
      </template>
    </div>

    <div class="bom-table-wrap">
      <table v-if="!isTransposed" class="bom-table">
        <thead>
          <tr>
            <th class="col-seq">序列 <span class="sort-arrow">▲</span></th>
            <th class="col-type">种类</th>
            <th class="col-item-no">项目编号</th>
            <th class="col-pos">
              <span class="editable-head"><EditPen class="head-pen" aria-hidden="true" />部位</span>
            </th>
            <th class="col-mat-no">物料编号</th>
            <th class="col-desc">描述</th>
            <th class="col-qty">单位用量</th>
            <th class="col-loss">
              <span class="editable-head"><EditPen class="head-pen" aria-hidden="true" />损耗%</span>
            </th>
            <th class="col-color-group">颜色组</th>
            <th class="col-color">物料颜色</th>
            <th class="col-size">物料尺码</th>
            <th class="col-sup">
              <span class="editable-head"><EditPen class="head-pen" aria-hidden="true" />供应商</span>
            </th>
            <th class="col-sup-name">供应商名称</th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="row in items"
            :key="row.id"
            :class="{ 'is-selected': row.id === selectedId }"
            @click="selectedId = row.id"
            @dblclick="openEditDialog(row)"
          >
            <td class="col-seq">{{ row.seq }}</td>
            <td>{{ row.materialType }}</td>
            <td>{{ row.itemNo }}</td>
            <td>{{ row.position }}</td>
            <td :title="row.materialId ? `已关联物料库 (${row.materialNo})` : row.materialNo">
              <span class="mat-no-cell">
                <Link v-if="row.materialId" class="mat-link-icon" aria-hidden="true" />
                <span>{{ row.materialNo }}</span>
              </span>
            </td>
            <td :title="row.description">{{ row.description }}</td>
            <td class="align-right">{{ formatUnitConsumption(row) }}</td>
            <td class="align-right">{{ row.wastagePct }}</td>
            <td class="col-color-group">
              <span v-if="row.colorGroup" class="bom-cg-badge">{{ row.colorGroup }}</span>
            </td>
            <td class="col-color-cell" :title="formatBomMaterialColor(row)">
              <div v-if="row.colorGroup && row.colorGroupMappings?.length" class="bom-color-chips">
                <span
                  v-for="m in row.colorGroupMappings.filter((x) => x.materialColor.trim())"
                  :key="m.garmentColorId || m.garmentColor"
                  class="bom-color-chip"
                >
                  <span
                    v-if="m.materialSwatchColor"
                    class="bom-swatch"
                    :style="{ backgroundColor: m.materialSwatchColor }"
                  />
                  <span>{{ m.materialColor }}</span>
                </span>
                <span
                  v-if="!row.colorGroupMappings.some((x) => x.materialColor.trim())"
                  class="bom-color-empty"
                >
                  待配色
                </span>
              </div>
              <template v-else>{{ formatBomMaterialColor(row) }}</template>
            </td>
            <td :title="formatBomMaterialSize(row)">{{ formatBomMaterialSize(row) }}</td>
            <td>{{ row.supplier }}</td>
            <td :title="row.supplierName">{{ row.supplierName }}</td>
          </tr>
        </tbody>
      </table>

      <table v-else class="bom-table bom-table--transposed">
        <thead>
          <tr>
            <th class="transpose-corner-col">字段</th>
            <th
              v-for="row in items"
              :key="row.id"
              class="transpose-item-col"
              :class="{
                'is-selected': row.id === selectedId,
                'is-hovered': row.id === hoveredId && row.id !== selectedId,
              }"
              :title="row.materialNo ? `序列 ${row.seq} · ${row.materialNo}` : `序列 ${row.seq}`"
              @click="selectedId = row.id"
              @dblclick="openEditDialog(row)"
              @mouseenter="hoveredId = row.id"
              @mouseleave="hoveredId = null"
            >
              <span class="transpose-col-title">
                <span>#{{ row.seq }}</span>
                <span v-if="row.materialNo" class="transpose-col-sub">{{ row.materialNo }}</span>
              </span>
            </th>
            <th v-if="!items.length" class="transpose-empty-head">物料记录</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(field, fieldIndex) in bomFields" :key="field.key">
            <th scope="row" class="transpose-field-head">
              <span v-if="field.editable" class="editable-head">
                <EditPen class="head-pen" aria-hidden="true" />{{ field.label }}
              </span>
              <span v-else>{{ field.label }}</span>
            </th>
            <td
              v-for="row in items"
              :key="`${field.key}-${row.id}`"
              class="transpose-item-cell"
              :class="{
                'is-selected': row.id === selectedId,
                'is-hovered': row.id === hoveredId && row.id !== selectedId,
                'col-color-cell': field.key === 'materialColor',
              }"
              :title="field.getTitle ? field.getTitle(row) : String(field.getValue(row) ?? '')"
              @click="selectedId = row.id"
              @dblclick="openEditDialog(row)"
              @mouseenter="hoveredId = row.id"
              @mouseleave="hoveredId = null"
            >
              <span v-if="field.isMaterialNo" class="mat-no-cell">
                <Link v-if="row.materialId" class="mat-link-icon" aria-hidden="true" />
                <span>{{ row.materialNo }}</span>
              </span>
              <div
                v-else-if="field.key === 'materialColor' && row.colorGroup && row.colorGroupMappings?.length"
                class="bom-color-chips"
              >
                <span
                  v-for="m in row.colorGroupMappings.filter((x) => x.materialColor.trim())"
                  :key="m.garmentColorId || m.garmentColor"
                  class="bom-color-chip"
                >
                  <span
                    v-if="m.materialSwatchColor"
                    class="bom-swatch"
                    :style="{ backgroundColor: m.materialSwatchColor }"
                  />
                  <span>{{ m.materialColor }}</span>
                </span>
                <span
                  v-if="!row.colorGroupMappings.some((x) => x.materialColor.trim())"
                  class="bom-color-empty"
                >
                  待配色
                </span>
              </div>
              <template v-else>{{ field.getValue(row) }}</template>
            </td>
            <td
              v-if="!items.length && fieldIndex === 0"
              :rowspan="bomFields.length"
              class="transpose-empty-cell"
            >
              暂无物料记录，请点击「新增」或「导入」
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <BomItemDialog
      v-model:open="dialogOpen"
      :mode="dialogMode"
      :initial-item="editingItem"
      :next-seq="items.length + 1"
      :buyer-options="buyerOptions"
      :personnel-loading="personnelLoading"
      :material-options="materialOptions"
      :style-colors="styleColors"
      :style-sizes="styleSizes"
      :existing-bom-items="items"
      :defined-color-groups="colorGroupsSummary"
      @submit="onDialogSubmit"
    />

    <MaterialPickerDialog
      v-model:open="importPickerOpen"
      :material-types="materialOptions?.materialTypes ?? []"
      multiple
      @select-multiple="onImportMaterials"
    />
  </div>
</template>

<style scoped>
.bom-panel {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
  background: #fff;
}

.bom-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 2px;
  padding: 5px 10px;
  border-bottom: 1px solid #dce3ee;
  background: #f5f8fc;
}

.toolbar-group {
  display: inline-flex;
  align-items: center;
  gap: 1px;
}

.toolbar-divider {
  width: 1px;
  height: 18px;
  margin: 0 5px;
  background: #d3dce9;
}

.btn-caret {
  width: 11px;
  height: 11px;
  margin-left: 3px;
}

.btn-add :deep(.el-icon) { color: #16a34a; }
.btn-edit :deep(.el-icon) { color: #2563eb; }
.btn-delete :deep(.el-icon) { color: #dc2626; }

.btn-toggle-active {
  background: #e0edff;
  color: #1d4ed8;
  font-weight: 600;
}

.btn-toggle-active:hover,
.btn-toggle-active:focus {
  background: #d3e5ff;
  color: #1d4ed8;
}

.dropdown-check-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.dropdown-check-icon,
.dropdown-check-placeholder {
  width: 13px;
  height: 13px;
  flex: none;
}

.dropdown-check-icon {
  color: #2563eb;
}

.bom-context-bar {
  display: flex;
  flex: none;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: 10px;
  padding: 8px 12px 10px;
  border-bottom: 1px solid #dce3ee;
  background: #f8fafd;
}

.context-field {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.context-field label {
  color: #394960;
  font-size: 12px;
  font-weight: 600;
}

.context-input {
  width: 148px;
}

.context-input--style {
  width: 132px;
}

.context-input :deep(.el-input__wrapper) {
  background: #eef2f7;
  box-shadow: 0 0 0 1px #cfd9e8 inset;
}

.bom-table-wrap {
  flex: 1;
  min-height: 0;
  overflow: auto;
  background: #fff;
}

.bom-table {
  width: 100%;
  min-width: 1180px;
  border-collapse: collapse;
  table-layout: fixed;
  font-size: 12.5px;
}

.bom-table thead th {
  position: sticky;
  top: 0;
  z-index: 1;
  height: 28px;
  padding: 0 8px;
  border-right: 1px solid #d5dfec;
  border-bottom: 1px solid #c7d4e6;
  background: #f1f5fb;
  color: #263951;
  font-weight: 600;
  text-align: center;
  white-space: nowrap;
}

.bom-table td {
  height: 28px;
  padding: 0 8px;
  border-right: 1px solid #e6ecf5;
  border-bottom: 1px solid #e6ecf5;
  color: #18263c;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bom-table tbody tr {
  cursor: pointer;
}

.bom-table tbody tr:hover {
  background: #f4f8ff;
}

.bom-table tbody tr.is-selected {
  background: #0078d7;
}

.bom-table tbody tr.is-selected td {
  color: #fff;
}

.mat-no-cell {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  max-width: 100%;
}

.mat-link-icon {
  flex: none;
  width: 12px;
  height: 12px;
  color: #16a34a;
}

.bom-table tbody tr.is-selected .mat-link-icon {
  color: #bbf7d0;
}

.editable-head {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 3px;
}

.head-pen {
  width: 12px;
  height: 12px;
  color: #65a30d;
}

.sort-arrow {
  color: #64748b;
  font-size: 10px;
}

.align-right {
  text-align: right;
  font-variant-numeric: tabular-nums;
}

.col-seq { width: 58px; text-align: center; }
.col-type { width: 62px; }
.col-item-no { width: 78px; }
.col-pos { width: 130px; }
.col-mat-no { width: 105px; }
.col-desc { width: 170px; }
.col-qty { width: 96px; }
.col-loss { width: 76px; }
.col-color-group { width: 68px; text-align: center; }
.col-color { width: 220px; }

.bom-table td.col-color-cell {
  height: auto;
  padding: 4px 8px;
  overflow: visible;
  text-overflow: clip;
  white-space: normal;
  word-break: break-word;
}

.bom-cg-overview {
  flex: none;
  padding: 6px 12px 8px;
  border-bottom: 1px solid #dce3ee;
  background: #f8fbff;
}

.bom-cg-overview-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.bom-cg-overview-title {
  color: #1f2f46;
  font-size: 12px;
  font-weight: 700;
}

.bom-cg-overview-count {
  color: #64748b;
  font-weight: 500;
}

.bom-cg-overview-actions {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.bom-cg-action-btn {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  height: 22px;
  padding: 0 7px;
  border: 1px solid #cbd5e1;
  border-radius: 4px;
  background: #fff;
  color: #1f2f46;
  font-size: 11.5px;
  font-weight: 500;
  cursor: pointer;
}

.bom-cg-action-btn:hover {
  border-color: #93b4e8;
  background: #eef4fe;
  color: #1d4ed8;
}

.bom-cg-action-btn.is-done {
  border-color: #2563eb;
  background: #2563eb;
  color: #fff;
}

.bom-cg-action-btn.is-done:hover {
  background: #1d4ed8;
}

.bom-cg-action-icon {
  width: 12px;
  height: 12px;
}

.bom-cg-empty-bar {
  margin-top: 4px;
  color: #64748b;
  font-size: 11.5px;
}

.bom-cg-add-pop {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.bom-cg-add-pop-title {
  color: #334155;
  font-size: 12px;
  font-weight: 600;
}

.bom-cg-preset-row {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.bom-cg-preset-chip {
  min-width: 34px;
  height: 24px;
  padding: 0 8px;
  border: 1px solid #cbd5e1;
  border-radius: 4px;
  background: #f8fafd;
  color: #1f2f46;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}

.bom-cg-preset-chip.has-data {
  border-color: #93c5fd;
  background: #eff6ff;
  color: #1d4ed8;
}

.bom-cg-preset-chip:hover {
  border-color: #93b4e8;
  background: #e8f1ff;
}

.bom-cg-add-custom {
  display: flex;
  align-items: center;
  gap: 6px;
}

.bom-cg-toggle-btn {
  padding: 0 4px;
  border: none;
  background: transparent;
  color: #2563eb;
  font-size: 12px;
  cursor: pointer;
}

.bom-cg-toggle-btn:hover {
  text-decoration: underline;
}

.bom-cg-cards {
  display: flex;
  flex-direction: column;
  gap: 5px;
  margin-top: 6px;
}

.bom-cg-card {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 10px;
  padding: 5px 8px;
  border: 1px solid #dbe4f3;
  border-radius: 5px;
  background: #fff;
}

.bom-cg-card.is-clickable {
  cursor: pointer;
  transition: border-color 0.12s, background-color 0.12s;
}

.bom-cg-card.is-clickable:hover {
  border-color: #93b4e8;
  background: #f4f8ff;
}

.bom-cg-card-edit-hint {
  margin-left: auto;
  color: #2563eb;
  font-size: 11.5px;
  font-weight: 500;
  opacity: 0.85;
}

.bom-cg-card.is-clickable:hover .bom-cg-card-edit-hint {
  opacity: 1;
  text-decoration: underline;
}

.bom-cg-editor {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-top: 6px;
}

.bom-cg-editor-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}

.bom-cg-editor-tabs {
  display: inline-flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 5px;
}

.bom-cg-tab-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 24px;
  padding: 0 8px;
  border: 1px solid #cbd5e1;
  border-radius: 4px;
  background: #fff;
  color: #334155;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}

.bom-cg-tab-chip:hover:not(.is-active) {
  border-color: #93b4e8;
  background: #eef4fe;
  color: #1d4ed8;
}

.bom-cg-tab-chip.is-active {
  border-color: #2563eb;
  background: #2563eb;
  color: #fff;
}

.bom-cg-tab-count {
  padding: 0 4px;
  border-radius: 8px;
  background: rgba(15, 23, 42, 0.08);
  font-size: 10.5px;
  font-weight: 500;
  line-height: 15px;
}

.bom-cg-tab-chip.is-active .bom-cg-tab-count {
  background: rgba(255, 255, 255, 0.24);
  color: #fff;
}

.bom-cg-editor-actions {
  display: inline-flex;
  align-items: center;
  gap: 2px;
}

.bom-cg-table-wrap {
  max-height: 240px;
  overflow: auto;
  border: 1px solid #cbd5e1;
  border-radius: 4px;
  background: #fff;
}

.bom-cg-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 12.5px;
  table-layout: fixed;
}

.bom-cg-table.is-comparing {
  table-layout: auto;
}

.bom-cg-table th {
  position: sticky;
  top: 0;
  z-index: 1;
  height: 28px;
  padding: 0 8px;
  border-right: 1px solid #d5dfec;
  border-bottom: 1px solid #cbd5e1;
  background: #f1f5fb;
  color: #1f2f46;
  font-weight: 600;
  text-align: left;
  white-space: nowrap;
}

.bom-cg-table th:last-child,
.bom-cg-table td:last-child {
  border-right: none;
}

.bom-cg-table td {
  height: 28px;
  border-right: 1px solid #e2e8f0;
  border-bottom: 1px solid #e2e8f0;
  vertical-align: middle;
}

.cg-col-garment {
  width: 220px;
  min-width: 160px;
}

.cg-col-material {
  min-width: 220px;
}

.cg-col-current {
  background: #e8f1ff !important;
  color: #1d4ed8 !important;
}

.cg-col-tag {
  display: inline-block;
  margin-left: 5px;
  padding: 0 4px;
  border-radius: 3px;
  background: #2563eb;
  color: #fff;
  font-size: 10.5px;
  font-weight: 600;
  line-height: 15px;
  vertical-align: middle;
}

.cg-col-count {
  margin-left: 5px;
  color: #64748b;
  font-size: 11px;
  font-weight: 500;
}

.cg-col-ref {
  min-width: 150px;
  cursor: pointer;
}

.cg-col-ref:hover {
  background: #e2ebf8 !important;
  color: #1d4ed8 !important;
}

.cg-garment-cell {
  padding: 0 8px;
  background: #f8fafd;
  color: #18263c;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.cg-color-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  max-width: 100%;
}

.cg-color-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.cg-swatch {
  flex: none;
  width: 11px;
  height: 11px;
  border: 1px solid rgba(15, 23, 42, 0.28);
  border-radius: 1px;
}

.cg-material-cell {
  padding: 0;
  background: #fff;
}

.bom-cg-table tbody tr.is-active-row .cg-material-cell {
  outline: 1.5px solid #2563eb;
  outline-offset: -1.5px;
}

.cg-material-input-wrap {
  display: flex;
  align-items: center;
  gap: 4px;
  height: 28px;
  padding: 0 2px 0 6px;
}

.cg-cell-autocomplete {
  flex: 1;
  min-width: 0;
}

.cg-cell-autocomplete :deep(.el-input__wrapper) {
  padding: 0 4px;
  background: transparent;
  box-shadow: none !important;
}

.cg-cell-autocomplete :deep(.el-input__inner) {
  height: 26px;
  color: #18263c;
  font-size: 12.5px;
}

.cg-ac-option {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 12.5px;
}

.cg-cell-lookup-btn {
  flex: none;
  min-width: 24px;
  height: 22px;
  padding: 0 4px;
  border: 1px solid #cbd5e1;
  border-radius: 2px;
  background: #f1f5fb;
  color: #394960;
  font-weight: 700;
  line-height: 1;
  white-space: nowrap;
  cursor: pointer;
}

.cg-cell-lookup-btn:hover {
  background: #e2ebf8;
}

.cg-ref-cell {
  padding: 0 8px;
  background: #fafcff;
  color: #334155;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  cursor: pointer;
}

.cg-ref-cell:hover {
  background: #eef4fe;
}

.cg-ref-empty {
  color: #cbd5e1;
}

.cg-table-empty {
  padding: 16px 12px;
  color: #64748b;
  font-size: 12px;
  text-align: center;
}

.cg-cell-picker {
  display: flex;
  flex-direction: column;
  gap: 6px;
  max-height: 260px;
  overflow-y: auto;
}

.cg-pop-title {
  color: #334155;
  font-size: 12px;
  font-weight: 600;
}

.cg-pop-divider {
  height: 1px;
  background: #e2e8f0;
}

.cg-cell-picker-list {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.cg-cell-picker-item {
  display: flex;
  align-items: center;
  gap: 7px;
  width: 100%;
  padding: 4px 6px;
  border: none;
  border-radius: 3px;
  background: transparent;
  color: #1f2f46;
  font-size: 12px;
  text-align: left;
  cursor: pointer;
}

.cg-cell-picker-item:hover {
  background: #eef4fe;
}

.bom-cg-card-head {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.bom-cg-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 22px;
  height: 19px;
  padding: 0 6px;
  border: 1px solid #bfdbfe;
  border-radius: 4px;
  background: #eff6ff;
  color: #1d4ed8;
  font-size: 11.5px;
  font-weight: 700;
  line-height: 1;
}

.bom-cg-card-meta {
  color: #64748b;
  font-size: 11.5px;
}

.bom-cg-pair-list {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 5px 8px;
}

.bom-cg-pair {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 6px;
  border: 1px solid #e2e8f0;
  border-radius: 4px;
  background: #f8fafd;
  font-size: 11.5px;
  color: #1e293b;
}

.bom-cg-pair-garment {
  color: #475569;
}

.bom-cg-pair-arrow {
  color: #94a3b8;
  font-size: 11px;
}

.bom-cg-pair-mat {
  font-weight: 600;
  color: #0f172a;
}

.bom-cg-pair-mat.is-empty {
  font-weight: 400;
  color: #94a3b8;
}

.bom-cg-card-empty {
  color: #94a3b8;
  font-size: 11.5px;
}

.bom-swatch {
  flex: none;
  display: inline-block;
  width: 10px;
  height: 10px;
  border: 1px solid rgba(15, 23, 42, 0.25);
  border-radius: 1px;
}

.bom-color-chips {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 3px 4px;
  max-width: 100%;
}

.bom-color-chip {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 1px 5px;
  border: 1px solid #e2e8f0;
  border-radius: 3px;
  background: #f8fafd;
  color: #18263c;
  font-size: 11.5px;
  line-height: 1.35;
  white-space: nowrap;
}

.bom-table tbody tr.is-selected .bom-color-chip {
  border-color: rgba(255, 255, 255, 0.35);
  background: rgba(255, 255, 255, 0.94);
  color: #18263c;
}

.bom-color-empty {
  color: #94a3b8;
  font-size: 11.5px;
}

.bom-table tbody tr.is-selected .bom-color-empty {
  color: rgba(255, 255, 255, 0.85);
}
.col-size { width: 88px; }
.col-sup { width: 92px; }
.col-sup-name { width: 140px; }

.bom-table--transposed {
  width: max-content;
  min-width: 0;
  table-layout: fixed;
}

.bom-table--transposed tbody tr {
  cursor: default;
}

.bom-table--transposed tbody tr:hover {
  background: transparent;
}

.bom-table--transposed thead th.transpose-corner-col {
  position: sticky;
  top: 0;
  left: 0;
  z-index: 3;
  width: 124px;
  min-width: 124px;
  text-align: left;
  padding-left: 12px;
  background: #e9f0fa;
  border-right: 1px solid #c7d4e6;
}

.bom-table--transposed tbody th.transpose-field-head {
  position: sticky;
  left: 0;
  z-index: 2;
  width: 124px;
  min-width: 124px;
  height: 28px;
  padding: 0 12px;
  border-right: 1px solid #c7d4e6;
  border-bottom: 1px solid #e6ecf5;
  background: #f1f5fb;
  color: #263951;
  font-weight: 600;
  text-align: left;
  white-space: nowrap;
}

.bom-table--transposed tbody th.transpose-field-head .editable-head {
  justify-content: flex-start;
}

.bom-table--transposed thead th.transpose-item-col {
  width: 180px;
  min-width: 180px;
  cursor: pointer;
  user-select: none;
}

.transpose-col-title {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  max-width: 100%;
  overflow: hidden;
}

.transpose-col-sub {
  color: #5b6e87;
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
}

.bom-table--transposed thead th.transpose-item-col.is-hovered {
  background: #e8f1ff;
}

.bom-table--transposed thead th.transpose-item-col.is-selected {
  background: #e0edff;
  color: #1d4ed8;
  border-bottom-color: #2563eb;
}

.bom-table--transposed thead th.transpose-item-col.is-selected .transpose-col-sub {
  color: #2563eb;
}

.bom-table--transposed td.transpose-item-cell {
  width: 180px;
  min-width: 180px;
  text-align: left;
  cursor: pointer;
}

.bom-table--transposed td.transpose-item-cell.is-hovered {
  background: #f6f9ff;
}

.bom-table--transposed td.transpose-item-cell.is-selected {
  background: #eff6ff;
  color: #18263c;
}

.bom-table--transposed thead th.transpose-empty-head {
  width: 280px;
  min-width: 280px;
  text-align: left;
  padding-left: 12px;
}

.bom-table--transposed td.transpose-empty-cell {
  text-align: center;
  color: #64748b;
  background: #fafcff;
  cursor: default;
}
</style>
