<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import {
  ElAutocomplete,
  ElButton,
  ElCheckbox,
  ElCheckboxButton,
  ElCheckboxGroup,
  ElDialog,
  ElInput,
  ElMessage,
  ElOption,
  ElPopover,
  ElRadioButton,
  ElRadioGroup,
  ElSelect,
  ElTag,
} from 'element-plus'
import { Check, Close, Delete, Link, Operation, Plus, Refresh } from '@element-plus/icons-vue'
import type { MaterialDetail, MaterialOptions } from '../../api/materials'
import { sampleOrdersApi } from '../../api/sampleOrders'
import type { SampleOrderPersonnelOption } from '../../api/sampleOrders'
import MaterialPickerDialog from './MaterialPickerDialog.vue'
import {
  applyMaterialToBomItem,
  cloneBomItem,
  colorPresets,
  createDefaultBomItem,
  createZipperColorMapping,
  currencyOptions,
  formatColorDisplay,
  formatPersonnelLabel,
  personnelOptionValue,
  supplierOptions,
  unitOptions,
  zipperSpecOptions,
} from './sampleOrderModel'
import type {
  BomColorMapping,
  BomItem,
  BomSizeItem,
  StyleColorItem,
  StyleSizeItem,
  ZipperInsertDirection,
  ZipperOpenCloseOption,
  ZipperOpenWay,
} from './sampleOrderModel'

const open = defineModel<boolean>('open', { required: true })

const props = defineProps<{
  mode: 'create' | 'edit'
  initialItem: BomItem | null
  nextSeq: number
  buyerOptions: SampleOrderPersonnelOption[]
  personnelLoading?: boolean
  materialOptions?: MaterialOptions | null
  styleColors?: StyleColorItem[]
  styleSizes?: StyleSizeItem[]
  existingBomItems?: BomItem[]
  definedColorGroups?: { code: string; itemCount?: number; mappings: BomColorMapping[] }[]
}>()

const emit = defineEmits<{
  submit: [item: BomItem]
}>()

const draft = reactive<BomItem>(createDefaultBomItem(1))
const materialPickerOpen = ref(false)
const pickerInitialKeyword = ref('')
const lookingUpCode = ref(false)
const linkedMaterialCode = ref('')
const imagePreviewOpen = ref(false)
const activeSizeCell = ref<string>('')
const formulaPopoverOpen = ref(false)
const formulaStart = ref('')
const formulaStep = ref('')
const formulaUnit = ref('CM')
const colorGroupPopoverRef = ref<{ hide?: () => void } | null>(null)
const colorGroupPresetCodes = ['A', 'B', 'C', 'D', 'E'] as const

const resolvedUnitOptions = computed(() => {
  const fromMaster = props.materialOptions?.measurementUnits
    ?.filter((item) => !item.disabled)
    .map((item) => ({
      value: item.code,
      label: item.name && item.name !== item.code ? `${item.code} - ${item.name}` : item.code,
    }))
  if (fromMaster && fromMaster.length > 0) {
    return fromMaster
  }
  return unitOptions.map((code) => ({ value: code, label: code }))
})

const resolvedSupplierOptions = computed(() => {
  const fromMaster = props.materialOptions?.suppliers
    ?.filter((item) => !item.disabled)
    .map((item) => ({
      code: item.code,
      name: item.name,
    }))
  if (fromMaster && fromMaster.length > 0) {
    return fromMaster
  }
  return supplierOptions
})

const resolvedCurrencyOptions = computed(() => {
  const fromMaster = props.materialOptions?.currencies
    ?.filter((item) => !item.disabled)
    .map((item) => ({
      value: item.code,
      label: item.name && item.name !== item.code ? `${item.code} - ${item.name}` : item.code,
    }))
  if (fromMaster && fromMaster.length > 0) {
    return fromMaster
  }
  return currencyOptions.map((item) => ({ value: item.value, label: item.value }))
})

const isMaterialLinked = computed(() => Boolean(draft.materialId))

const selectedMaterialTypeOption = computed(() =>
  props.materialOptions?.materialTypes?.find(
    (item) => item.code.trim().toUpperCase() === draft.materialType.trim().toUpperCase(),
  ),
)

const isZipper = computed(() => {
  const code = draft.materialType.trim().toUpperCase()
  if (code === 'ZP' || code.includes('拉链')) return true
  if (draft.materialNo.trim().toUpperCase().startsWith('ZP-')) return true
  const opt = selectedMaterialTypeOption.value
  if (!opt) return false
  return (
    opt.codePrefix.trim().toUpperCase() === 'ZP' ||
    opt.name.includes('拉链') ||
    opt.name2.toLowerCase().includes('zipper')
  )
})

const zipperSliderOptions = computed(() => props.materialOptions?.zipperSliders ?? [])
const zipperTeethColorOptions = computed(() => props.materialOptions?.zipperTeethColors ?? [])

const styleColorOptions = computed(() => {
  const list = props.styleColors ?? []
  return list
    .map((item) => {
      const value = item.color.trim() || formatColorDisplay(item)
      const label = formatColorDisplay(item) || value
      return { value, label }
    })
    .filter((item) => Boolean(item.value))
})

const hasColorGroup = computed(() => Boolean((draft.colorGroup ?? '').trim()))

const existingColorGroups = computed(() => {
  const map = new Map<string, { code: string; mappings: BomColorMapping[]; itemCount: number; sourceMaterialNo: string; sourceSeq: number }>()
  for (const grp of props.definedColorGroups ?? []) {
    const code = grp.code.trim()
    if (!code) continue
    const key = code.toUpperCase()
    map.set(key, {
      code,
      mappings: (grp.mappings ?? []).map((row) => ({ ...row })),
      itemCount: grp.itemCount ?? 0,
      sourceMaterialNo: '',
      sourceSeq: 0,
    })
  }
  for (const item of props.existingBomItems ?? []) {
    if (item.id === draft.id) continue
    const code = (item.colorGroup ?? '').trim()
    if (!code) continue
    const key = code.toUpperCase()
    const existing = map.get(key)
    if (!existing) {
      map.set(key, {
        code,
        mappings: (item.colorGroupMappings ?? []).map((row) => ({ ...row })),
        itemCount: 1,
        sourceMaterialNo: item.materialNo || item.description || '',
        sourceSeq: item.seq,
      })
    } else {
      if (!existing.sourceSeq) {
        existing.sourceSeq = item.seq
        existing.sourceMaterialNo = item.materialNo || item.description || ''
      }
      if (existing.mappings.length === 0 && (item.colorGroupMappings?.length ?? 0) > 0) {
        existing.mappings = (item.colorGroupMappings ?? []).map((row) => ({ ...row }))
      }
    }
  }
  return Array.from(map.values()).sort((a, b) => a.code.localeCompare(b.code))
})

function closeColorGroupPopover() {
  colorGroupPopoverRef.value?.hide?.()
}

function hasExistingGroupCode(code: string): boolean {
  return existingColorGroups.value.some((g) => g.code.toUpperCase() === code.toUpperCase())
}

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

function syncStyleColorsToColorGroup(options: { sourceMappings?: BomColorMapping[] } = {}) {
  const colors = props.styleColors ?? []
  const sourceList = options.sourceMappings ?? draft.colorGroupMappings ?? []
  if (colors.length === 0) {
    draft.colorGroupMappings = sourceList.map((row) => ({ ...row }))
    return
  }
  const byId = new Map<string, BomColorMapping>()
  const byName = new Map<string, BomColorMapping>()
  for (const row of sourceList) {
    if (row.garmentColorId) {
      byId.set(row.garmentColorId, row)
    }
    const key = row.garmentColor.trim().toUpperCase()
    if (key) {
      byName.set(key, row)
    }
  }
  draft.colorGroupMappings = colors.map((sc) => {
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

function applyColorGroupSelection(code: string) {
  const trimmed = code.trim()
  draft.colorGroup = trimmed
  if (!trimmed) {
    draft.colorGroupMappings = []
    return
  }
  const existing = existingColorGroups.value.find((g) => g.code.toUpperCase() === trimmed.toUpperCase())
  if (existing && existing.mappings.length > 0) {
    syncStyleColorsToColorGroup({ sourceMappings: existing.mappings })
    ElMessage.success(`已选择颜色组「${trimmed}」并载入配色`)
  } else {
    syncStyleColorsToColorGroup({ sourceMappings: [] })
    ElMessage.success(`已选择颜色组「${trimmed}」，配色可在「颜色组配色一览」中维护`)
  }
}

function onColorGroupInput(val: string) {
  const trimmed = val.trim()
  if (!trimmed) {
    draft.colorGroupMappings = []
    return
  }
  const existing = existingColorGroups.value.find((g) => g.code.toUpperCase() === trimmed.toUpperCase())
  syncStyleColorsToColorGroup({ sourceMappings: existing?.mappings ?? [] })
}

const styleSizeList = computed(() => {
  const list = props.styleSizes ?? []
  const seen = new Set<string>()
  const result: string[] = []
  for (const item of list) {
    const label = item.size.trim()
    if (label && !seen.has(label)) {
      seen.add(label)
      result.push(label)
    }
  }
  return result
})

function syncStyleSizesToMaterialSizes(options: { notify?: boolean } = {}) {
  const sizes = styleSizeList.value
  if (sizes.length === 0) {
    if (options.notify) {
      ElMessage.warning('当前款式尚未维护尺码，请先在「款式」页签添加尺码')
    }
    return
  }
  const existingMap = new Map<string, BomSizeItem>()
  for (const row of draft.materialSizes ?? []) {
    const key = row.garmentSize.trim()
    if (key) {
      existingMap.set(key, row)
    }
  }
  const defaultSpec = draft.materialSize.trim()
  const next: BomSizeItem[] = sizes.map((sz) => {
    const prev = existingMap.get(sz)
    if (prev) {
      return {
        garmentSize: sz,
        spec: prev.spec,
        consumption: prev.consumption,
      }
    }
    return {
      garmentSize: sz,
      spec: defaultSpec,
      consumption: '',
    }
  })
  draft.materialSizes = next
  if (next.length > 0 && !activeSizeCell.value) {
    activeSizeCell.value = `spec::${next[0].garmentSize}`
  }
  if (options.notify) {
    ElMessage.success(`已同步 ${next.length} 个款式尺码`)
  }
}

function onSizeVariationChange(checked: string | number | boolean) {
  if (Boolean(checked)) {
    syncStyleSizesToMaterialSizes({ notify: true })
  }
}

function applyFirstSpecToAll() {
  const list = draft.materialSizes ?? []
  if (!list.length) return
  const firstSpec = list[0].spec.trim()
  if (!firstSpec) {
    ElMessage.warning(`请先填写首尺码（${list[0].garmentSize}）的规格`)
    return
  }
  for (const row of list) {
    row.spec = firstSpec
  }
  formulaPopoverOpen.value = false
  ElMessage.success(`已将全部尺码规格填充为 ${firstSpec}`)
}

function applyFirstConsumptionToAll() {
  const list = draft.materialSizes ?? []
  if (!list.length) return
  const firstVal = list[0].consumption.trim()
  if (!firstVal) {
    ElMessage.warning(`请先填写首尺码（${list[0].garmentSize}）的用量`)
    return
  }
  for (const row of list) {
    row.consumption = firstVal
  }
  formulaPopoverOpen.value = false
  ElMessage.success(`已将全部尺码用量填充为 ${firstVal}`)
}

function applySpecFormula() {
  const list = draft.materialSizes ?? []
  if (!list.length) return
  const start = Number(formulaStart.value)
  const step = Number(formulaStep.value || '0')
  if (!Number.isFinite(start) || formulaStart.value.trim() === '') {
    ElMessage.warning('请输入有效的起始数值')
    return
  }
  if (!Number.isFinite(step)) {
    ElMessage.warning('请输入有效的递增步长')
    return
  }
  const unit = formulaUnit.value.trim()
  list.forEach((row, idx) => {
    const val = Math.round((start + step * idx) * 10000) / 10000
    row.spec = unit ? `${val}${unit}` : String(val)
  })
  formulaPopoverOpen.value = false
  ElMessage.success('已按公式生成各尺码规格')
}

watch(open, (val) => {
  if (!val) {
    materialPickerOpen.value = false
    imagePreviewOpen.value = false
    formulaPopoverOpen.value = false
    closeColorGroupPopover()
    activeSizeCell.value = ''
    return
  }
  if (props.mode === 'edit' && props.initialItem) {
    const cloned = cloneBomItem(props.initialItem)
    Object.assign(draft, createDefaultBomItem(props.initialItem.seq), cloned)
    if (draft.colorGroup?.trim() && (props.styleColors?.length ?? 0) > 0) {
      syncStyleColorsToColorGroup()
    }
    if (draft.sizeVariation && styleSizeList.value.length > 0) {
      syncStyleSizesToMaterialSizes()
    }
    if (!draft.zipperSpec?.trim()) {
      draft.zipperSpec = '#'
    }
    if (!draft.zipperOpenCloseTypes?.length) {
      draft.zipperOpenCloseTypes = ['开']
      draft.zipperOpenCloseType = '开'
    }
    if (!draft.zipperOpenCloseTypes.includes('闭')) {
      if (!draft.zipperOpenWay) {
        draft.zipperOpenWay = '单开'
      }
      if (!draft.zipperInsertDirection) {
        draft.zipperInsertDirection = '左'
      }
    }
    linkedMaterialCode.value = props.initialItem.materialId ? props.initialItem.materialNo.trim().toUpperCase() : ''
  } else {
    Object.assign(draft, createDefaultBomItem(props.nextSeq))
    linkedMaterialCode.value = ''
  }
})

const isClosedZipper = computed(() => (draft.zipperOpenCloseTypes ?? []).includes('闭'))

function queryZipperSpecs(queryString: string, cb: (results: { value: string }[]) => void) {
  const q = queryString.trim()
  const list = zipperSpecOptions
    .filter((item) => !q || q === '#' || item.toLowerCase().includes(q.toLowerCase()))
    .map((value) => ({ value }))
  cb(list)
}

function normalizeZipperSpec(raw?: string): string {
  const trimmed = (raw ?? '').trim()
  if (!trimmed || trimmed === '#') return '#'
  return trimmed.startsWith('#') ? trimmed : `#${trimmed}`
}

function onZipperSpecBlur() {
  draft.zipperSpec = normalizeZipperSpec(draft.zipperSpec)
}

function toggleOpenCloseOption(val: ZipperOpenCloseOption) {
  const current = draft.zipperOpenCloseTypes ?? []
  const exists = current.includes(val)
  let next: ZipperOpenCloseOption[]
  if (val === '闭') {
    next = exists ? [] : ['闭']
  } else {
    const withoutClosed = current.filter((item) => item !== '闭')
    next = exists ? withoutClosed.filter((item) => item !== val) : [...withoutClosed, val]
  }
  draft.zipperOpenCloseTypes = next
  draft.zipperOpenCloseType = next.join('+')
  if (next.includes('闭')) {
    draft.zipperOpenWay = ''
    draft.zipperInsertDirection = ''
  } else {
    if (!draft.zipperOpenWay) {
      draft.zipperOpenWay = '单开'
    }
    if (!draft.zipperInsertDirection) {
      draft.zipperInsertDirection = '左'
    }
  }
}

function toggleOpenWay(val: Exclude<ZipperOpenWay, ''>) {
  draft.zipperOpenWay = draft.zipperOpenWay === val ? '' : val
}

function toggleInsertDirection(val: Exclude<ZipperInsertDirection, ''>) {
  draft.zipperInsertDirection = draft.zipperInsertDirection === val ? '' : val
}

function addZipperColorRow(garmentColor = '') {
  if (!draft.zipperColorMappings) {
    draft.zipperColorMappings = []
  }
  draft.zipperColorMappings.push(createZipperColorMapping(garmentColor))
}

function removeZipperColorRow(index: number) {
  draft.zipperColorMappings?.splice(index, 1)
}

function syncStyleColorsToZipper() {
  if (!styleColorOptions.value.length) return
  if (!draft.zipperColorMappings) {
    draft.zipperColorMappings = []
  }
  const existing = new Set(
    draft.zipperColorMappings.map((row) => row.garmentColor.trim().toUpperCase()).filter(Boolean),
  )
  let added = 0
  for (const option of styleColorOptions.value) {
    const key = option.value.trim().toUpperCase()
    if (key && !existing.has(key)) {
      draft.zipperColorMappings.push(createZipperColorMapping(option.value))
      existing.add(key)
      added++
    }
  }
  if (added > 0) {
    ElMessage.success(`已同步 ${added} 个款式配色`)
  } else {
    ElMessage.info('款式配色已全部在映射表中')
  }
}

function onSupplierChange(code: string) {
  const found = resolvedSupplierOptions.value.find((item) => item.code === code)
  draft.supplierName = found ? found.name : ''
}

function onMaterialNoInput(val: string) {
  if (draft.materialId && val.trim().toUpperCase() !== linkedMaterialCode.value) {
    draft.materialId = null
    linkedMaterialCode.value = ''
  }
}

function openMaterialPicker(keyword = '') {
  pickerInitialKeyword.value = keyword.trim()
  materialPickerOpen.value = true
}

function onOpenMaterialPickerClick() {
  const kw = isMaterialLinked.value ? '' : draft.materialNo.trim()
  openMaterialPicker(kw)
}

function onMaterialPicked(material: MaterialDetail) {
  applyMaterialToBomItem(draft, material)
  linkedMaterialCode.value = material.code.trim().toUpperCase()
  ElMessage.success(`已关联物料 ${material.code}`)
}

async function onLookupMaterialByCode() {
  const code = draft.materialNo.trim()
  if (!code) {
    openMaterialPicker('')
    return
  }
  if (lookingUpCode.value) return
  lookingUpCode.value = true
  try {
    const detail = await sampleOrdersApi.materialByCode(code)
    applyMaterialToBomItem(draft, detail)
    linkedMaterialCode.value = detail.code.trim().toUpperCase()
    ElMessage.success(`已关联物料 ${detail.code}`)
  } catch {
    openMaterialPicker(code)
  } finally {
    lookingUpCode.value = false
  }
}

function onImageBoxClick() {
  if (draft.imageUrl) {
    imagePreviewOpen.value = true
    return
  }
  onLookupNotice('物料图片')
}

function onLookupNotice(label: string) {
  ElMessage.info(`「${label}」选择弹窗将在后续接入基础资料`)
}

function onConfirm() {
  const payload = cloneBomItem(draft)
  const trimmedColorGroup = (payload.colorGroup ?? '').trim()
  payload.colorGroup = trimmedColorGroup
  if (!trimmedColorGroup) {
    payload.colorGroupMappings = []
  } else {
    payload.colorGroupMappings = (payload.colorGroupMappings ?? [])
      .map((row) => ({
        ...row,
        garmentColor: row.garmentColor.trim(),
        materialColor: row.materialColor.trim(),
      }))
      .filter((row) => Boolean(row.garmentColor))
  }
  if (!payload.sizeVariation) {
    payload.materialSizes = []
  } else {
    payload.materialSizes = (payload.materialSizes ?? [])
      .map((row) => ({
        garmentSize: row.garmentSize.trim(),
        spec: row.spec.trim(),
        consumption: row.consumption.trim(),
      }))
      .filter((row) => Boolean(row.garmentSize))
  }
  if (!isZipper.value) {
    payload.zipperSpec = ''
    payload.zipperSliderModel = ''
    payload.zipperOpenCloseType = ''
    payload.zipperOpenCloseTypes = []
    payload.zipperOpenWay = ''
    payload.zipperInsertDirection = ''
    payload.zipperColorMappings = []
  } else {
    const spec = (payload.zipperSpec ?? '').trim()
    payload.zipperSpec = !spec || spec === '#' ? '' : (spec.startsWith('#') ? spec : `#${spec}`)
    payload.zipperSliderModel = (payload.zipperSliderModel ?? '').trim()
    const types = payload.zipperOpenCloseTypes ?? []
    payload.zipperOpenCloseTypes = types
    payload.zipperOpenCloseType = types.join('+')
    if (types.includes('闭')) {
      payload.zipperOpenWay = ''
      payload.zipperInsertDirection = ''
    }
    payload.zipperColorMappings = (payload.zipperColorMappings ?? [])
      .map((row) => ({
        ...row,
        garmentColor: row.garmentColor.trim(),
        teethColor: row.teethColor.trim(),
        tapeColorCode: row.tapeColorCode.trim(),
        tapeColorName: row.tapeColorName.trim(),
      }))
      .filter((row) => row.garmentColor || row.teethColor || row.tapeColorCode || row.tapeColorName)
  }
  emit('submit', payload)
  open.value = false
}
</script>

<template>
  <ElDialog
    v-model="open"
    title="物料单"
    :width="isZipper || draft.sizeVariation ? 'min(760px, 95vw)' : 'min(600px, 95vw)'"
    top="3vh"
    class="bom-item-dialog"
    destroy-on-close
  >
    <div class="bom-dialog-body">
      <div class="bom-top-grid">
        <div class="bom-top-fields">
          <div class="bom-row">
            <label class="bom-label">项目编号</label>
            <ElInput v-model="draft.itemNo" size="small" />
          </div>

          <div class="bom-row">
            <label class="bom-label">物料编号</label>
            <div class="bom-lookup-wrap">
              <ElInput
                v-model="draft.materialNo"
                size="small"
                placeholder="输入编号回车匹配，或点击右侧选择"
                :disabled="lookingUpCode"
                @input="onMaterialNoInput"
                @keyup.enter="onLookupMaterialByCode"
              >
                <template v-if="isMaterialLinked" #suffix>
                  <ElTag size="small" type="success" effect="light" class="linked-tag">
                    <Link class="linked-tag-icon" aria-hidden="true" />
                    已关联
                  </ElTag>
                </template>
              </ElInput>
              <button
                type="button"
                class="lookup-btn"
                title="从物料库选择物料"
                @click="onOpenMaterialPickerClick"
              >
                ...
              </button>
            </div>
          </div>

          <div class="bom-row">
            <label class="bom-label">描述</label>
            <ElInput v-model="draft.description" size="small" />
          </div>

          <div class="bom-row bom-row--top">
            <label class="bom-label">详述</label>
            <ElInput
              v-model="draft.detailDescription"
              type="textarea"
              :rows="3"
              resize="none"
            />
          </div>

          <div class="bom-row">
            <label class="bom-label">部位</label>
            <ElInput v-model="draft.position" size="small" />
          </div>
        </div>

        <div class="bom-image-box" :title="draft.imageUrl ? '点击查看大图' : '物料图片'" @click="onImageBoxClick">
          <img
            v-if="draft.imageUrl"
            :src="draft.imageUrl"
            :alt="draft.materialNo || '物料图片'"
            class="bom-image-preview"
          />
          <span v-else class="bom-image-text">图片</span>
        </div>
      </div>

      <fieldset v-if="isZipper" class="zipper-fieldset">
        <legend>拉链规格定义</legend>

        <div class="zipper-section-title">1. 结构与规格属性</div>
        <div class="zipper-attr-grid">
          <div class="zipper-row">
            <label class="bom-label">拉链规格（型号大小）</label>
            <ElAutocomplete
              v-model="draft.zipperSpec"
              size="small"
              clearable
              :fetch-suggestions="queryZipperSpecs"
              placeholder="如 #3"
              @blur="onZipperSpecBlur"
            />
          </div>

          <div class="zipper-row">
            <label class="bom-label">拉头型号</label>
            <ElSelect
              v-model="draft.zipperSliderModel"
              size="small"
              clearable
              filterable
              allow-create
              default-first-option
              placeholder="如 DAL"
            >
              <ElOption v-for="slider in zipperSliderOptions" :key="slider" :label="slider" :value="slider" />
            </ElSelect>
          </div>
        </div>

        <div class="zipper-row zipper-row--full">
          <label class="bom-label">开闭 / 类型</label>
          <div class="zipper-radio-groups">
            <ElCheckboxGroup :model-value="draft.zipperOpenCloseTypes" size="small">
              <ElCheckboxButton value="开" @click.prevent="toggleOpenCloseOption('开')">开（开尾）</ElCheckboxButton>
              <ElCheckboxButton value="闭" @click.prevent="toggleOpenCloseOption('闭')">闭（闭尾）</ElCheckboxButton>
              <ElCheckboxButton value="导轨" @click.prevent="toggleOpenCloseOption('导轨')">导轨</ElCheckboxButton>
            </ElCheckboxGroup>
            <template v-if="!isClosedZipper">
              <span class="zipper-radio-divider" aria-hidden="true">|</span>
              <ElRadioGroup :model-value="draft.zipperOpenWay" size="small">
                <ElRadioButton value="单开" @click.prevent="toggleOpenWay('单开')">单开</ElRadioButton>
                <ElRadioButton value="双开" @click.prevent="toggleOpenWay('双开')">双开</ElRadioButton>
              </ElRadioGroup>
            </template>
          </div>
        </div>

        <div v-if="!isClosedZipper" class="zipper-row zipper-row--full">
          <label class="bom-label">左 / 右（插销方向）</label>
          <ElRadioGroup :model-value="draft.zipperInsertDirection" size="small">
            <ElRadioButton value="左" @click.prevent="toggleInsertDirection('左')">左（左插）</ElRadioButton>
            <ElRadioButton value="右" @click.prevent="toggleInsertDirection('右')">右（右插）</ElRadioButton>
          </ElRadioGroup>
        </div>

        <div class="zipper-color-header">
          <div>
            <div class="zipper-section-title">2. 颜色定义（配色映射表）</div>
            <div class="zipper-section-hint">用于将成衣配色对应到拉链的具体拉齿色与布带色</div>
          </div>
          <div class="zipper-color-actions">
            <ElButton
              v-if="styleColorOptions.length > 0"
              size="small"
              plain
              @click="syncStyleColorsToZipper"
            >
              同步款式配色
            </ElButton>
            <ElButton size="small" type="primary" plain :icon="Plus" @click="addZipperColorRow()">
              添加行
            </ElButton>
          </div>
        </div>

        <div class="zipper-color-table-wrap">
          <table class="zipper-color-table">
            <thead>
              <tr>
                <th class="zcol-garment">成衣色 / 配色</th>
                <th class="zcol-teeth">拉链色（拉齿色）</th>
                <th class="zcol-tape-code">布带色（色卡号）</th>
                <th class="zcol-tape-name">布带色（颜色名）</th>
                <th class="zcol-op">操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-if="!draft.zipperColorMappings?.length">
                <td colspan="5" class="zipper-color-empty">暂无配色映射，点击右上角「添加行」维护</td>
              </tr>
              <tr v-for="(row, idx) in draft.zipperColorMappings" :key="row.id">
                <td>
                  <ElSelect
                    v-model="row.garmentColor"
                    size="small"
                    clearable
                    filterable
                    allow-create
                    default-first-option
                    placeholder="如 Blk / Red"
                  >
                    <ElOption
                      v-for="opt in styleColorOptions"
                      :key="opt.value"
                      :label="opt.label"
                      :value="opt.value"
                    />
                  </ElSelect>
                </td>
                <td>
                  <ElSelect
                    v-model="row.teethColor"
                    size="small"
                    clearable
                    filterable
                    allow-create
                    default-first-option
                    placeholder="如 青古铜 / 红古铜"
                  >
                    <ElOption v-for="color in zipperTeethColorOptions" :key="color" :label="color" :value="color" />
                  </ElSelect>
                </td>
                <td>
                  <ElInput v-model="row.tapeColorCode" size="small" maxlength="100" placeholder="如 YKK 141# / 580" />
                </td>
                <td>
                  <ElInput v-model="row.tapeColorName" size="small" maxlength="64" placeholder="如 黑色" />
                </td>
                <td class="zcol-op-cell">
                  <ElButton
                    link
                    type="danger"
                    size="small"
                    :icon="Delete"
                    title="删除此行"
                    @click="removeZipperColorRow(idx)"
                  />
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </fieldset>

      <div class="bom-full-fields">
        <div class="bom-row bom-color-group-row">
          <label class="bom-label">颜色组</label>
          <div class="bom-color-group-field">
            <div class="bom-lookup-wrap">
              <ElInput
                v-model="draft.colorGroup"
                size="small"
                clearable
                placeholder="输入颜色组（如 A / B / C）或点击右侧选择"
                @input="onColorGroupInput"
                @clear="applyColorGroupSelection('')"
              />
              <ElPopover
                ref="colorGroupPopoverRef"
                placement="bottom-end"
                :width="360"
                trigger="click"
              >
                <template #reference>
                  <button
                    type="button"
                    class="lookup-btn"
                    title="快速选择颜色组"
                  >
                    ...
                  </button>
                </template>
                <div class="color-group-popover">
                  <div class="cg-pop-header">
                    <div class="cg-pop-title">快速选择颜色组</div>
                    <button
                      type="button"
                      class="cg-pop-close-icon"
                      title="关闭"
                      aria-label="关闭快速选择颜色组"
                      @click="closeColorGroupPopover"
                    >
                      <Close class="cg-pop-close-svg" aria-hidden="true" />
                    </button>
                  </div>
                  <div class="cg-preset-row">
                    <button
                      v-for="code in colorGroupPresetCodes"
                      :key="code"
                      type="button"
                      class="cg-preset-chip"
                      :class="{
                        'is-active': (draft.colorGroup ?? '').trim().toUpperCase() === code,
                        'has-data': hasExistingGroupCode(code),
                      }"
                      @click="applyColorGroupSelection(code)"
                    >
                      <span>{{ code }}</span>
                      <span v-if="hasExistingGroupCode(code)" class="cg-preset-dot" title="本单已维护配色" />
                    </button>
                  </div>

                  <template v-if="existingColorGroups.length > 0">
                    <div class="cg-pop-divider" />
                    <div class="cg-pop-title">本单已有颜色组（点击选择）</div>
                    <div class="cg-existing-list">
                      <button
                        v-for="grp in existingColorGroups"
                        :key="grp.code"
                        type="button"
                        class="cg-existing-card"
                        :class="{ 'is-active': (draft.colorGroup ?? '').trim().toUpperCase() === grp.code.toUpperCase() }"
                        @click="applyColorGroupSelection(grp.code)"
                      >
                        <div class="cg-existing-card-head">
                          <span class="cg-existing-code">{{ grp.code }}</span>
                          <span class="cg-existing-meta">
                            <template v-if="grp.sourceSeq">#{{ grp.sourceSeq }}{{ grp.sourceMaterialNo ? ` · ${grp.sourceMaterialNo}` : '' }}</template>
                            <template v-else>{{ grp.itemCount > 0 ? `${grp.itemCount} 项物料` : '已预配置配色' }}</template>
                          </span>
                        </div>
                        <div v-if="grp.mappings.length > 0" class="cg-existing-pairs">
                          <span
                            v-for="m in grp.mappings"
                            :key="m.garmentColorId || m.garmentColor"
                            class="cg-existing-pair"
                          >
                            <span class="cg-swatch" :style="{ backgroundColor: m.swatchColor || '#1f2937' }" />
                            <span class="cg-pair-g">{{ m.garmentColor }}</span>
                            <span class="cg-pair-arrow">→</span>
                            <span
                              v-if="m.materialSwatchColor"
                              class="cg-swatch"
                              :style="{ backgroundColor: m.materialSwatchColor }"
                            />
                            <span class="cg-pair-m">{{ m.materialColor || '未填' }}</span>
                          </span>
                        </div>
                        <div v-else class="cg-existing-empty">暂无配色明细</div>
                      </button>
                    </div>
                  </template>

                  <div class="cg-pop-footer">
                    <ElButton
                      v-if="hasColorGroup"
                      size="small"
                      text
                      type="danger"
                      @click="applyColorGroupSelection('')"
                    >
                      清除颜色组
                    </ElButton>
                    <ElButton size="small" @click="closeColorGroupPopover">
                      关闭
                    </ElButton>
                  </div>
                </div>
              </ElPopover>
            </div>
            <div v-if="hasColorGroup" class="bom-cg-hint">
              颜色组配色请在物料单页签的「颜色组配色一览」中统一维护
            </div>
          </div>
        </div>

        <div v-if="!hasColorGroup" class="bom-row">
          <label class="bom-label">物料颜色</label>
          <div class="bom-lookup-wrap">
            <ElInput v-model="draft.materialColor" size="small" />
            <button
              type="button"
              class="lookup-btn"
              title="选择物料颜色"
              @click="onLookupNotice('物料颜色')"
            >
              ...
            </button>
          </div>
        </div>

        <div class="bom-row">
          <label class="bom-label">尺码变化</label>
          <div class="bom-checkbox-cell">
            <ElCheckbox v-model="draft.sizeVariation" @change="onSizeVariationChange" />
          </div>
        </div>

        <div class="bom-row bom-row--half">
          <label class="bom-label">尺 码</label>
          <div class="bom-lookup-wrap">
            <ElInput v-model="draft.materialSize" size="small" />
            <button
              type="button"
              class="lookup-btn"
              title="选择物料尺码"
              @click="onLookupNotice('物料尺码')"
            >
              ...
            </button>
          </div>
        </div>

        <div v-if="draft.sizeVariation" class="material-size-panel">
          <div class="material-size-header">
            <span class="material-size-title">物料尺码</span>
            <div class="material-size-actions">
              <ElPopover
                v-model:visible="formulaPopoverOpen"
                placement="bottom-end"
                :width="270"
                trigger="click"
              >
                <template #reference>
                  <ElButton
                    size="small"
                    text
                    :icon="Operation"
                    :disabled="!draft.materialSizes?.length"
                  >
                    公式
                  </ElButton>
                </template>
                <div class="size-formula-box">
                  <div class="size-formula-quick">
                    <ElButton size="small" plain @click="applyFirstSpecToAll">规格同首尺码</ElButton>
                    <ElButton size="small" plain @click="applyFirstConsumptionToAll">用量同首尺码</ElButton>
                  </div>
                  <div class="size-formula-divider" />
                  <div class="size-formula-title">规格等差递增</div>
                  <div class="size-formula-grid">
                    <ElInput v-model="formulaStart" size="small" placeholder="起始如 10.5" />
                    <ElInput v-model="formulaStep" size="small" placeholder="步长如 0.5" />
                    <ElInput v-model="formulaUnit" size="small" placeholder="单位" />
                  </div>
                  <div class="size-formula-submit">
                    <ElButton size="small" type="primary" @click="applySpecFormula">应用公式</ElButton>
                  </div>
                </div>
              </ElPopover>

              <ElButton
                size="small"
                text
                type="primary"
                :icon="Refresh"
                @click="syncStyleSizesToMaterialSizes({ notify: true })"
              >
                同步款式尺码
              </ElButton>
            </div>
          </div>

          <div class="material-size-table-wrap">
            <table v-if="draft.materialSizes?.length" class="material-size-table">
              <thead>
                <tr>
                  <th class="ms-row-head">衣服尺码</th>
                  <th
                    v-for="item in draft.materialSizes"
                    :key="item.garmentSize"
                    class="ms-size-col"
                  >
                    {{ item.garmentSize }}
                  </th>
                </tr>
              </thead>
              <tbody>
                <tr>
                  <th scope="row" class="ms-row-head">规格</th>
                  <td
                    v-for="item in draft.materialSizes"
                    :key="`spec-${item.garmentSize}`"
                    class="ms-input-cell"
                    :class="{ 'is-active': activeSizeCell === `spec::${item.garmentSize}` }"
                    @click="activeSizeCell = `spec::${item.garmentSize}`"
                  >
                    <input
                      v-model="item.spec"
                      type="text"
                      class="ms-cell-input"
                      :aria-label="`${item.garmentSize} 规格`"
                      @focus="activeSizeCell = `spec::${item.garmentSize}`"
                    />
                  </td>
                </tr>
                <tr>
                  <th scope="row" class="ms-row-head">用量</th>
                  <td
                    v-for="item in draft.materialSizes"
                    :key="`cons-${item.garmentSize}`"
                    class="ms-input-cell"
                    :class="{ 'is-active': activeSizeCell === `cons::${item.garmentSize}` }"
                    @click="activeSizeCell = `cons::${item.garmentSize}`"
                  >
                    <input
                      v-model="item.consumption"
                      type="text"
                      class="ms-cell-input"
                      :aria-label="`${item.garmentSize} 用量`"
                      @focus="activeSizeCell = `cons::${item.garmentSize}`"
                    />
                  </td>
                </tr>
              </tbody>
            </table>
            <div v-else class="material-size-empty">
              当前款式尚未维护尺码，请先在「款式」页签添加尺码后点击「同步款式尺码」
            </div>
          </div>
        </div>

        <div class="bom-row bom-row--top">
          <label class="bom-label">备注</label>
          <ElInput v-model="draft.remark" type="textarea" :rows="3" resize="none" />
        </div>
      </div>

      <div class="consumption-block">
        <div class="consumption-grid">
          <div class="consumption-col">
            <label class="bom-label">用量</label>
            <ElInput v-model="draft.consumption" size="small" />
          </div>
          <div class="consumption-col">
            <label class="bom-label">&nbsp;</label>
            <ElSelect v-model="draft.consumptionUnit" size="small" clearable filterable allow-create placeholder="">
              <ElOption v-for="u in resolvedUnitOptions" :key="u.value" :label="u.label" :value="u.value" />
            </ElSelect>
          </div>
          <div class="consumption-col">
            <label class="bom-label">衣服数量</label>
            <ElInput v-model="draft.garmentQty" size="small" class="align-right-input" />
          </div>
          <div class="consumption-col">
            <label class="bom-label">损耗%</label>
            <ElInput v-model="draft.wastagePct" size="small" />
          </div>
        </div>

        <div class="conversion-row">
          <label class="bom-label">采购单位</label>
          <ElSelect v-model="draft.purchaseUnit" size="small" clearable filterable allow-create placeholder="" class="short-select">
            <ElOption v-for="u in resolvedUnitOptions" :key="u.value" :label="u.label" :value="u.value" />
          </ElSelect>
          <label class="bom-label conversion-rate-label">比率</label>
          <ElInput v-model="draft.conversionRate" size="small" class="rate-input" />
          <ElSelect v-model="draft.conversionOp" size="small" class="op-select">
            <ElOption label="/" value="/" />
            <ElOption label="*" value="*" />
          </ElSelect>
        </div>
      </div>

      <fieldset class="purchase-fieldset">
        <legend>采购建议</legend>

        <div class="purchase-row purchase-row--buyer">
          <label class="bom-label">采购者</label>
          <ElSelect
            v-model="draft.buyer"
            size="small"
            clearable
            filterable
            :loading="personnelLoading"
            no-data-text="暂无采购者，请在用户管理中分配"
            placeholder=""
          >
            <ElOption
              v-for="b in buyerOptions"
              :key="b.id"
              :label="formatPersonnelLabel(b)"
              :value="personnelOptionValue(b)"
            />
          </ElSelect>
          <label class="bom-label bom-label--inline">供应商</label>
          <ElSelect
            v-model="draft.supplier"
            size="small"
            clearable
            filterable
            allow-create
            placeholder=""
            @change="onSupplierChange"
          >
            <ElOption
              v-for="s in resolvedSupplierOptions"
              :key="s.code"
              :label="`${s.code} - ${s.name}`"
              :value="s.code"
            />
          </ElSelect>
        </div>

        <div class="purchase-row purchase-row--price">
          <label class="bom-label">采购建议价格</label>
          <ElSelect v-model="draft.suggestedCurrency" size="small" clearable filterable allow-create placeholder="">
            <ElOption v-for="c in resolvedCurrencyOptions" :key="c.value" :label="c.label" :value="c.value" />
          </ElSelect>
          <ElInput v-model="draft.suggestedPrice" size="small" />
          <span class="currency-dollar" aria-hidden="true">$</span>
        </div>

        <div class="purchase-row purchase-row--unit">
          <label class="bom-label">价格单位</label>
          <ElSelect v-model="draft.priceUnit" size="small" clearable filterable allow-create placeholder="">
            <ElOption v-for="u in resolvedUnitOptions" :key="u.value" :label="u.label" :value="u.value" />
          </ElSelect>
        </div>
      </fieldset>
    </div>

    <template #footer>
      <div class="bom-dialog-footer">
        <div class="bom-footer-buttons">
          <button type="button" class="classic-btn" @click="onConfirm">
            <Check class="classic-btn-icon icon-ok" aria-hidden="true" />
            <span>确定</span>
          </button>
          <button type="button" class="classic-btn" @click="open = false">
            <Close class="classic-btn-icon icon-cancel" aria-hidden="true" />
            <span>取消</span>
          </button>
        </div>
        <div class="bom-status-bar">
          <span>{{ mode === 'edit' ? '修改' : '新增' }}</span>
          <span v-if="isMaterialLinked" class="bom-status-linked">· 已关联物料：{{ draft.materialNo }}</span>
        </div>
      </div>
    </template>
  </ElDialog>

  <MaterialPickerDialog
    v-model:open="materialPickerOpen"
    :material-types="materialOptions?.materialTypes ?? []"
    :initial-keyword="pickerInitialKeyword"
    :initial-material-type-code="draft.materialType"
    :selected-material-id="draft.materialId ?? null"
    @select="onMaterialPicked"
  />

  <ElDialog
    v-model="imagePreviewOpen"
    :title="draft.materialNo ? `物料图片 - ${draft.materialNo}` : '物料图片'"
    width="min(640px, 92vw)"
    append-to-body
  >
    <div class="bom-image-modal">
      <img v-if="draft.imageUrl" :src="draft.imageUrl" :alt="draft.materialNo || '物料图片'" />
    </div>
  </ElDialog>
</template>

<style scoped>
.bom-dialog-body {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 74vh;
  overflow-y: auto;
  padding-right: 4px;
}

.bom-color-group-field {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.bom-cg-hint {
  color: #64748b;
  font-size: 11.5px;
  line-height: 1.3;
}

.cg-swatch {
  flex: none;
  width: 11px;
  height: 11px;
  border: 1px solid rgba(15, 23, 42, 0.28);
  border-radius: 1px;
}

.color-group-popover {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.cg-pop-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.cg-pop-close-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  padding: 0;
  border: none;
  border-radius: 4px;
  background: transparent;
  color: #64748b;
  cursor: pointer;
}

.cg-pop-close-icon:hover {
  background: #f1f5f9;
  color: #0f172a;
}

.cg-pop-close-svg {
  width: 14px;
  height: 14px;
}

.cg-pop-title {
  color: #334155;
  font-size: 12px;
  font-weight: 600;
}

.cg-preset-row {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.cg-preset-chip {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  min-width: 36px;
  height: 26px;
  padding: 0 8px;
  border: 1px solid #cbd5e1;
  border-radius: 4px;
  background: #f8fafd;
  color: #1f2f46;
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
}

.cg-preset-chip.has-data {
  border-color: #93c5fd;
  background: #eff6ff;
  color: #1d4ed8;
}

.cg-preset-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #2563eb;
}

.cg-preset-chip.is-active .cg-preset-dot {
  background: #fff;
}

.cg-preset-chip:hover {
  border-color: #93b4e8;
  background: #eef4fe;
}

.cg-preset-chip.is-active {
  border-color: #2563eb;
  background: #2563eb;
  color: #fff;
}

.cg-pop-divider {
  height: 1px;
  background: #e2e8f0;
}

.cg-existing-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  max-height: 240px;
  overflow-y: auto;
}

.cg-existing-card {
  display: flex;
  flex-direction: column;
  gap: 5px;
  padding: 7px 8px;
  border: 1px solid #dce5f2;
  border-radius: 5px;
  background: #fff;
  color: #18263c;
  font-size: 12px;
  cursor: pointer;
  text-align: left;
}

.cg-existing-card:hover {
  border-color: #93b4e8;
  background: #f4f8ff;
}

.cg-existing-card.is-active {
  border-color: #2563eb;
  background: #eff6ff;
}

.cg-existing-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.cg-existing-code {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 22px;
  height: 19px;
  padding: 0 6px;
  border: 1px solid #bfdbfe;
  border-radius: 4px;
  background: #eff6ff;
  font-weight: 700;
  color: #1d4ed8;
}

.cg-existing-meta {
  color: #64748b;
  font-size: 11.5px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.cg-existing-pairs {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.cg-existing-pair {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 1px 5px;
  border: 1px solid #e2e8f0;
  border-radius: 3px;
  background: #f8fafd;
  font-size: 11px;
}

.cg-pair-g {
  color: #475569;
}

.cg-pair-arrow {
  color: #94a3b8;
}

.cg-pair-m {
  font-weight: 600;
  color: #0f172a;
}

.cg-existing-empty {
  color: #94a3b8;
  font-size: 11.5px;
}

.cg-pop-footer {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  padding-top: 6px;
  border-top: 1px solid #e2e8f0;
}

.bom-top-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 156px;
  gap: 8px;
  align-items: stretch;
}

.bom-top-fields,
.bom-full-fields {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.bom-image-box {
  display: grid;
  place-items: center;
  min-height: 150px;
  overflow: hidden;
  border: 1px solid #cbd5e1;
  border-radius: 4px;
  background: #f3f6fb;
  color: #394960;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}

.bom-image-box:hover {
  border-color: #93b4e8;
  background: #eaf1fc;
}

.bom-image-preview {
  width: 100%;
  height: 100%;
  max-height: 184px;
  object-fit: contain;
  display: block;
}

.bom-image-modal {
  display: grid;
  place-items: center;
}

.bom-image-modal img {
  max-width: 100%;
  max-height: 70vh;
  object-fit: contain;
}

.linked-tag {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  height: 18px;
  padding: 0 5px;
  font-size: 11px;
}

.linked-tag-icon {
  width: 11px;
  height: 11px;
}

.bom-status-linked {
  margin-left: 8px;
  color: #15803d;
  font-weight: 500;
}

.bom-row {
  display: grid;
  grid-template-columns: 112px minmax(0, 1fr);
  align-items: center;
  gap: 8px;
}

.bom-row--type {
  grid-template-columns: 112px minmax(0, 1fr) auto 64px;
}

.bom-row--half {
  grid-template-columns: 112px minmax(0, 190px);
}

.bom-row--top {
  align-items: start;
}

.bom-row--top .bom-label {
  padding-top: 4px;
}

.bom-label {
  color: #1f2f46;
  font-size: 12.5px;
  font-weight: 600;
  white-space: nowrap;
}

.bom-label--inline {
  padding-left: 4px;
}

.bom-row :deep(.el-input),
.bom-row :deep(.el-select) {
  width: 100%;
}

.bom-lookup-wrap {
  display: flex;
  align-items: center;
  gap: 4px;
}

.lookup-btn {
  flex: none;
  width: 24px;
  height: 24px;
  border: 1px solid #c5d1e2;
  border-radius: 3px;
  background: #f1f5fb;
  color: #394960;
  font-weight: 700;
  line-height: 1;
  cursor: pointer;
}

.lookup-btn:hover {
  background: #e2ebf8;
}

.bom-checkbox-cell {
  display: flex;
  align-items: center;
  height: 24px;
}

.material-size-panel {
  display: flex;
  flex-direction: column;
  margin: 2px 0 4px;
  border: 1px solid #cbd5e1;
  border-radius: 5px;
  background: #fff;
  overflow: hidden;
}

.material-size-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 4px 10px;
  border-bottom: 1px solid #dce3ee;
  background: #f3f6fb;
}

.material-size-title {
  color: #1f2f46;
  font-size: 12.5px;
  font-weight: 700;
}

.material-size-actions {
  display: inline-flex;
  align-items: center;
  gap: 2px;
}

.material-size-table-wrap {
  overflow-x: auto;
  background: #fff;
}

.material-size-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 12.5px;
  table-layout: fixed;
}

.material-size-table th,
.material-size-table td {
  border-right: 1px solid #d5dfec;
  border-bottom: 1px solid #d5dfec;
  height: 28px;
  padding: 0;
}

.material-size-table tr:last-child th,
.material-size-table tr:last-child td {
  border-bottom: none;
}

.material-size-table th:last-child,
.material-size-table td:last-child {
  border-right: none;
}

.ms-row-head {
  position: sticky;
  left: 0;
  z-index: 1;
  width: 84px;
  min-width: 84px;
  padding: 0 8px !important;
  background: #f1f5fb;
  color: #1f2f46;
  font-weight: 600;
  text-align: left;
  white-space: nowrap;
}

.ms-size-col {
  min-width: 84px;
  padding: 0 8px !important;
  background: #f5f8fc;
  color: #1f2f46;
  font-weight: 600;
  text-align: left;
  white-space: nowrap;
}

.ms-input-cell {
  min-width: 84px;
  background: #fff;
}

.ms-input-cell.is-active {
  background: #0078d7;
}

.ms-cell-input {
  width: 100%;
  height: 27px;
  padding: 0 8px;
  border: none;
  outline: none;
  background: transparent;
  color: #18263c;
  font: inherit;
  box-sizing: border-box;
}

.ms-input-cell.is-active .ms-cell-input {
  color: #fff;
}

.material-size-empty {
  padding: 14px 12px;
  color: #64748b;
  font-size: 12px;
  text-align: center;
}

.size-formula-box {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.size-formula-quick {
  display: flex;
  gap: 6px;
}

.size-formula-quick :deep(.el-button) {
  flex: 1;
  margin-left: 0;
}

.size-formula-divider {
  height: 1px;
  background: #e2e8f0;
}

.size-formula-title {
  color: #334155;
  font-size: 12px;
  font-weight: 600;
}

.size-formula-grid {
  display: grid;
  grid-template-columns: 1fr 1fr 64px;
  gap: 6px;
}

.size-formula-submit {
  display: flex;
  justify-content: flex-end;
}

.consumption-block {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding-top: 6px;
  border-top: 1px solid #e2e8f1;
}

.consumption-grid {
  display: grid;
  grid-template-columns: 1.2fr 0.9fr 0.9fr 1.2fr;
  gap: 8px;
}

.consumption-col {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.align-right-input :deep(.el-input__inner) {
  text-align: right;
}

.conversion-row {
  display: grid;
  grid-template-columns: 70px 84px 54px 104px minmax(0, 1fr);
  align-items: center;
  gap: 8px;
}

.conversion-rate-label {
  text-align: right;
}

.purchase-fieldset {
  display: flex;
  flex-direction: column;
  gap: 7px;
  margin: 4px 0 0;
  padding: 10px 12px 12px;
  border: 1px solid #cfd9e8;
  border-radius: 6px;
  background: #fafcff;
}

.purchase-fieldset legend {
  padding: 0 6px;
  color: #263951;
  font-size: 12.5px;
  font-weight: 600;
}

.purchase-row {
  display: grid;
  align-items: center;
  gap: 8px;
}

.purchase-row--buyer {
  grid-template-columns: 98px 116px auto minmax(0, 1fr);
}

.purchase-row--price {
  grid-template-columns: 98px 116px 96px auto;
}

.purchase-row--unit {
  grid-template-columns: 98px 116px;
}

.currency-dollar {
  color: #15803d;
  font-size: 16px;
  font-weight: 800;
  line-height: 1;
}

.bom-dialog-footer {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.bom-footer-buttons {
  display: flex;
  align-items: center;
  gap: 10px;
}

.classic-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  min-width: 88px;
  height: 30px;
  padding: 0 14px;
  border: 1px solid #c5d1e2;
  border-radius: 4px;
  background: #f8fafd;
  color: #18263c;
  font: inherit;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
}

.classic-btn:hover {
  border-color: #93b4e8;
  background: #eef4fe;
}

.classic-btn-icon {
  width: 15px;
  height: 15px;
}

.icon-ok { color: #16a34a; }
.icon-cancel { color: #dc2626; }

.bom-status-bar {
  margin: 0 -16px -12px;
  padding: 4px 12px;
  border-top: 1px solid #dce3ee;
  background: #f3f6fb;
  color: #4b5d75;
  font-size: 12px;
  text-align: left;
}

.zipper-fieldset {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin: 4px 0;
  padding: 10px 12px 12px;
  border: 1px solid #bfdbfe;
  border-radius: 6px;
  background: #f8fbff;
}

.zipper-fieldset legend {
  padding: 0 6px;
  color: #1d4ed8;
  font-size: 12.5px;
  font-weight: 700;
}

.zipper-section-title {
  color: #1f2f46;
  font-size: 12.5px;
  font-weight: 700;
}

.zipper-section-hint {
  margin-top: 2px;
  color: #64748b;
  font-size: 11.5px;
}

.zipper-attr-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px 14px;
}

.zipper-row {
  display: grid;
  grid-template-columns: 132px minmax(0, 1fr);
  align-items: center;
  gap: 8px;
}

.zipper-row--full {
  grid-template-columns: 132px minmax(0, 1fr);
}

.zipper-row :deep(.el-input),
.zipper-row :deep(.el-select) {
  width: 100%;
}

.zipper-radio-groups {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.zipper-radio-divider {
  color: #cbd5e1;
  font-size: 13px;
}

.zipper-color-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 8px;
  padding-top: 6px;
  border-top: 1px dashed #cbd5e1;
}

.zipper-color-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.zipper-color-table-wrap {
  overflow-x: auto;
  border: 1px solid #d5dfec;
  border-radius: 4px;
  background: #fff;
}

.zipper-color-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 12px;
}

.zipper-color-table th {
  padding: 6px 8px;
  border-right: 1px solid #e2e8f0;
  border-bottom: 1px solid #d5dfec;
  background: #f1f5fb;
  color: #263951;
  font-weight: 600;
  text-align: left;
  white-space: nowrap;
}

.zipper-color-table th:last-child,
.zipper-color-table td:last-child {
  border-right: none;
}

.zipper-color-table td {
  padding: 4px 6px;
  border-right: 1px solid #edf2f7;
  border-bottom: 1px solid #edf2f7;
  vertical-align: middle;
}

.zipper-color-table tbody tr:last-child td {
  border-bottom: none;
}

.zipper-color-table td :deep(.el-input),
.zipper-color-table td :deep(.el-select) {
  width: 100%;
}

.zcol-garment { width: 22%; }
.zcol-teeth { width: 22%; }
.zcol-tape-code { width: 28%; }
.zcol-tape-name { width: 20%; }
.zcol-op { width: 48px; text-align: center !important; }

.zcol-op-cell {
  text-align: center;
}

.zipper-color-empty {
  padding: 14px 8px !important;
  color: #94a3b8;
  text-align: center;
}

@media (max-width: 600px) {
  .bom-top-grid,
  .zipper-attr-grid {
    grid-template-columns: 1fr;
  }

  .bom-image-box {
    min-height: 88px;
  }

  .consumption-grid,
  .conversion-row,
  .purchase-row--buyer,
  .purchase-row--price {
    grid-template-columns: 1fr 1fr;
  }
}
</style>
