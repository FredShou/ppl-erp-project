import type { MaterialDetail } from '../../api/materials'
import type {
  SampleOrderBaseSnapshot,
  SampleOrderConflictItem,
  SampleOrderDetail,
} from '../../api/sampleOrders'

export interface SampleOrderFormData {
  sampleOrderNo: string
  groupName: string
  orderDate: string
  season: string
  code: string
  styleName: string
  customer: string
  agent: string
  factory: string
  sampleType: string
  deliveryDate: string
  merchandiser: string
  patternMaker: string
  currency: string
  exchangeRate: string
  patternFinishDate: string
  sampleFinishDate: string
  roundNo: string
  workSeconds: string
  gst: string
  laborPrice: string
  createdBy: string
  createdAt: string
  updatedBy: string
  updatedAt: string
  orderStatus: string
  statusDate: string
  statusRemark: string
}

export interface StyleColorItem {
  id: string
  color: string
  color2: string
  colorExt: string
  swatchColor: string
}

export interface StyleSizeItem {
  id: string
  size: string
}

export interface SampleStyleFormData {
  styleNo: string
  orderGroup: string
  customerStyleNo: string
  garmentType: string
  description: string
  detailDescription: string
  sewingGst: string
  finishingGst: string
  workTimeRemark: string
  technician: string
  quantityUnit: string
  colors: StyleColorItem[]
  sizes: StyleSizeItem[]
  quantities: Record<string, Record<string, string>>
}

export type ZipperOpenCloseOption = '开' | '闭' | '导轨'
export type ZipperOpenCloseType = '' | ZipperOpenCloseOption
export type ZipperOpenWay = '' | '单开' | '双开'
export type ZipperInsertDirection = '' | '左' | '右'

export interface ZipperColorMapping {
  id: string
  garmentColor: string
  teethColor: string
  tapeColorCode: string
  tapeColorName: string
}

export interface BomSizeItem {
  garmentSize: string
  spec: string
  consumption: string
}

export interface BomColorMapping {
  garmentColorId?: string
  garmentColor: string
  swatchColor?: string
  materialColor: string
  materialSwatchColor?: string
}

export interface BomItem {
  id: string
  seq: number
  materialId?: number | null
  materialType: string
  itemNo: string
  materialNo: string
  description: string
  detailDescription: string
  position: string
  usage: string
  colorGroup?: string
  colorGroupMappings?: BomColorMapping[]
  materialColor: string
  sizeVariation: boolean
  materialSize: string
  materialSizes?: BomSizeItem[]
  remark: string
  consumption: string
  consumptionUnit: string
  garmentQty: string
  wastagePct: string
  purchaseUnit: string
  conversionRate: string
  conversionOp: '/' | '*'
  buyer: string
  supplier: string
  supplierName: string
  suggestedCurrency: string
  suggestedPrice: string
  priceUnit: string
  imageUrl: string
  zipperSpec?: string
  zipperSliderModel?: string
  zipperOpenCloseType?: string
  zipperOpenCloseTypes?: ZipperOpenCloseOption[]
  zipperOpenWay?: ZipperOpenWay
  zipperInsertDirection?: ZipperInsertDirection
  zipperColorMappings?: ZipperColorMapping[]
}

export interface SampleOrderImageItem {
  id: string
  isDefault: boolean
  name: string
  remark: string
  objectKey: string
  url: string
  imageType: string
  description: string
  selected: boolean
  originalFilename?: string
  size?: number
}

export type SampleOrderInstructions = Record<string, string>

export interface ProductionInstructionType {
  key: string
  code: string
  label: string
}

export const productionInstructionTypes: ProductionInstructionType[] = [
  { key: 'inst-customer', code: '01', label: '客人要求' },
  { key: 'inst-wash', code: '02', label: '水洗要求' },
  { key: 'inst-dye', code: '03', label: '染色要求' },
  { key: 'inst-embroidery', code: '04', label: '绣花要求' },
  { key: 'inst-quilting-cotton', code: '05', label: '绗棉要求' },
  { key: 'inst-printing', code: '06', label: '印花要求' },
  { key: 'inst-cutting', code: '07', label: '裁剪指示' },
  { key: 'inst-finishing', code: '08', label: '后道指示' },
  { key: 'inst-thread', code: '09', label: '用线指示' },
  { key: 'inst-ironing', code: '10', label: '整烫指示' },
  { key: 'inst-sewing', code: '11', label: '缝制工艺指示' },
  { key: 'inst-packing', code: '12', label: '包装要求' },
  { key: 'inst-carton', code: '13', label: '装箱要求' },
  { key: 'inst-quilting', code: '14', label: '绗缝要求' },
  { key: 'inst-gst', code: '15', label: 'GST说明' },
  { key: 'inst-pre-prod', code: '16', label: '预生产业务确认单' },
  { key: 'inst-fabric-qc', code: '17', label: '面料检品综合结论' },
]

export function formatInstructionTypeDisplay(item: ProductionInstructionType): string {
  return `(${item.code}) -- ${item.label}`
}

export interface SampleOrderTab {
  id: string
  orderId?: number
  version?: number
  title: string
  activeNodeKey: string
  form: SampleOrderFormData
  style: SampleStyleFormData
  bomItems: BomItem[]
  images: SampleOrderImageItem[]
  instructions: SampleOrderInstructions
  baseSnapshot?: SampleOrderBaseSnapshot | null
  savedSnapshot: string
}

export function createBaseSnapshot(
  data: Pick<SampleOrderTab, 'form' | 'style' | 'bomItems' | 'images' | 'instructions'>,
): SampleOrderBaseSnapshot {
  return JSON.parse(
    JSON.stringify({
      form: data.form,
      style: data.style,
      bomItems: data.bomItems,
      images: data.images.map(({ selected: _selected, ...rest }) => ({ ...rest, selected: false })),
      instructions: data.instructions,
    }),
  ) as SampleOrderBaseSnapshot
}

export function normalizeDetailSnapshot(detail: SampleOrderDetail, operator: string): SampleOrderBaseSnapshot {
  const defaultStyle = createDefaultSampleStyleForm()
  const form: SampleOrderFormData = {
    ...createDefaultSampleOrderForm(operator),
    ...detail.form,
  }
  const style: SampleStyleFormData = {
    ...defaultStyle,
    ...(detail.style ?? {}),
    colors: detail.style?.colors ?? [],
    sizes: detail.style?.sizes ?? [],
    quantities: detail.style?.quantities ?? {},
  }
  const bomItems: BomItem[] = (detail.bomItems ?? []).map((item) => cloneBomItem(item))
  const images: SampleOrderImageItem[] = (detail.images ?? []).map((img) => ({
    ...img,
    selected: false,
  }))
  const instructions: SampleOrderInstructions = { ...(detail.instructions ?? {}) }
  return createBaseSnapshot({ form, style, bomItems, images, instructions })
}

export function applyDetailToTab(tab: SampleOrderTab, detail: SampleOrderDetail, operator: string): void {
  const normalized = normalizeDetailSnapshot(detail, operator)
  tab.orderId = detail.id
  tab.version = detail.version ?? 1
  tab.title = detail.form.sampleOrderNo
    ? `样板单 (${detail.form.sampleOrderNo})`
    : `样板单 (暂存 #${detail.id})`
  Object.assign(tab.form, normalized.form)
  Object.assign(tab.style, normalized.style)
  tab.bomItems.splice(0, tab.bomItems.length, ...normalized.bomItems)
  tab.images.splice(0, tab.images.length, ...normalized.images)
  for (const key of Object.keys(tab.instructions)) {
    delete tab.instructions[key]
  }
  Object.assign(tab.instructions, normalized.instructions)
  tab.baseSnapshot = createBaseSnapshot(tab)
  tab.savedSnapshot = serializeSampleOrderSnapshot(tab)
}

export type ConflictChoice = 'local' | 'server'

export function applyConflictResolutions(
  mergedDraft: SampleOrderDetail,
  localTab: Pick<SampleOrderTab, 'form' | 'style' | 'bomItems' | 'images' | 'instructions'>,
  conflicts: SampleOrderConflictItem[],
  choices: Record<string, ConflictChoice>,
  operator: string,
): SampleOrderBaseSnapshot {
  const resolved = normalizeDetailSnapshot(mergedDraft, operator)
  const local = createBaseSnapshot(localTab)

  for (const conflict of conflicts) {
    if (choices[conflict.conflictId] !== 'local') {
      continue
    }
    const path = conflict.path
    if (path.startsWith('form.')) {
      const key = path.slice('form.'.length) as keyof SampleOrderFormData
      if (key in local.form) {
        resolved.form[key] = local.form[key]
      }
    } else if (path.startsWith('style.colors:')) {
      const colorId = path.slice('style.colors:'.length)
      const localColor = local.style.colors.find((c) => c.id === colorId)
      const idx = resolved.style.colors.findIndex((c) => c.id === colorId)
      if (localColor) {
        if (idx >= 0) resolved.style.colors[idx] = { ...localColor }
        else resolved.style.colors.push({ ...localColor })
      } else if (idx >= 0) {
        resolved.style.colors.splice(idx, 1)
      }
    } else if (path.startsWith('style.sizes:')) {
      const sizeId = path.slice('style.sizes:'.length)
      const localSize = local.style.sizes.find((s) => s.id === sizeId)
      const idx = resolved.style.sizes.findIndex((s) => s.id === sizeId)
      if (localSize) {
        if (idx >= 0) resolved.style.sizes[idx] = { ...localSize }
        else resolved.style.sizes.push({ ...localSize })
      } else if (idx >= 0) {
        resolved.style.sizes.splice(idx, 1)
      }
    } else if (path.startsWith('style.quantities:')) {
      const parts = path.slice('style.quantities:'.length).split(':')
      const colorId = parts[0]
      const sizeId = parts[1]
      if (colorId && sizeId) {
        const localQty = local.style.quantities[colorId]?.[sizeId] ?? ''
        if (!resolved.style.quantities[colorId]) {
          resolved.style.quantities[colorId] = {}
        }
        if (localQty) {
          resolved.style.quantities[colorId][sizeId] = localQty
        } else {
          delete resolved.style.quantities[colorId][sizeId]
        }
      }
    } else if (path.startsWith('style.')) {
      const key = path.slice('style.'.length)
      const localStyleRecord = local.style as unknown as Record<string, unknown>
      const resolvedStyleRecord = resolved.style as unknown as Record<string, unknown>
      if (key in localStyleRecord) {
        resolvedStyleRecord[key] = localStyleRecord[key]
      }
    } else if (path.startsWith('bomItems:')) {
      const rest = path.slice('bomItems:'.length)
      const sepIdx = rest.indexOf(':')
      if (sepIdx === -1) {
        const itemId = rest
        const localItem = local.bomItems.find((b) => b.id === itemId)
        const idx = resolved.bomItems.findIndex((b) => b.id === itemId)
        if (localItem) {
          if (idx >= 0) resolved.bomItems[idx] = cloneBomItem(localItem)
          else resolved.bomItems.push(cloneBomItem(localItem))
        } else if (idx >= 0) {
          resolved.bomItems.splice(idx, 1)
        }
      } else {
        const itemId = rest.slice(0, sepIdx)
        const field = rest.slice(sepIdx + 1)
        const localItem = local.bomItems.find((b) => b.id === itemId)
        const targetItem = resolved.bomItems.find((b) => b.id === itemId)
        if (localItem && targetItem) {
          const localRec = localItem as unknown as Record<string, unknown>
          const targetRec = targetItem as unknown as Record<string, unknown>
          targetRec[field] = localRec[field] !== undefined ? JSON.parse(JSON.stringify(localRec[field])) : undefined
        }
      }
    } else if (path.startsWith('images:')) {
      const rest = path.slice('images:'.length)
      const sepIdx = rest.indexOf(':')
      const matchImg = (img: SampleOrderImageItem, key: string) => (img.id || img.objectKey) === key
      if (sepIdx === -1) {
        const imgKey = rest
        const localImg = local.images.find((img) => matchImg(img, imgKey))
        const idx = resolved.images.findIndex((img) => matchImg(img, imgKey))
        if (localImg) {
          if (idx >= 0) resolved.images[idx] = { ...localImg }
          else resolved.images.push({ ...localImg })
        } else if (idx >= 0) {
          resolved.images.splice(idx, 1)
        }
      } else {
        const imgKey = rest.slice(0, sepIdx)
        const field = rest.slice(sepIdx + 1)
        const localImg = local.images.find((img) => matchImg(img, imgKey))
        const targetImg = resolved.images.find((img) => matchImg(img, imgKey))
        if (localImg && targetImg) {
          const localRec = localImg as unknown as Record<string, unknown>
          const targetRec = targetImg as unknown as Record<string, unknown>
          targetRec[field] = localRec[field]
        }
      }
    } else if (path.startsWith('instructions:')) {
      const instKey = path.slice('instructions:'.length)
      const localHtml = local.instructions[instKey] ?? ''
      if (localHtml) {
        resolved.instructions[instKey] = localHtml
      } else {
        delete resolved.instructions[instKey]
      }
    }
  }

  resolved.bomItems.forEach((item, index) => {
    item.seq = index + 1
  })
  return resolved
}

export function serializeSampleOrderSnapshot(
  data: Pick<SampleOrderTab, 'form' | 'style' | 'bomItems' | 'images' | 'instructions'>,
): string {
  return JSON.stringify({
    form: data.form,
    style: data.style,
    bomItems: data.bomItems,
    images: data.images.map(({ selected: _selected, ...rest }) => rest),
    instructions: data.instructions,
  })
}

export interface TreeNodeItem {
  key: string
  label: string
  kind: 'root' | 'style' | 'bom' | 'image' | 'instruction-group' | 'instruction' | 'terms'
  children?: TreeNodeItem[]
}

export function formatDateYmd(date: Date): string {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}/${m}/${d}`
}

export function formatDateTimeYmdHms(date: Date): string {
  const h = String(date.getHours()).padStart(2, '0')
  const mi = String(date.getMinutes()).padStart(2, '0')
  const s = String(date.getSeconds()).padStart(2, '0')
  return `${formatDateYmd(date)} ${h}:${mi}:${s}`
}

export function createDefaultSampleOrderForm(operator: string): SampleOrderFormData {
  const now = new Date()
  const today = formatDateYmd(now)
  const nowStr = formatDateTimeYmdHms(now)

  return {
    sampleOrderNo: '',
    groupName: '',
    orderDate: today,
    season: '',
    code: '',
    styleName: '',
    customer: '',
    agent: '',
    factory: '',
    sampleType: '',
    deliveryDate: '',
    merchandiser: '',
    patternMaker: '',
    currency: '',
    exchangeRate: '',
    patternFinishDate: '',
    sampleFinishDate: '',
    roundNo: '',
    workSeconds: '',
    gst: '',
    laborPrice: '',
    createdBy: operator,
    createdAt: nowStr,
    updatedBy: operator,
    updatedAt: nowStr,
    orderStatus: '',
    statusDate: '',
    statusRemark: '',
  }
}

export function createDefaultSampleStyleForm(): SampleStyleFormData {
  return {
    styleNo: '',
    orderGroup: '',
    customerStyleNo: '',
    garmentType: '',
    description: '',
    detailDescription: '',
    sewingGst: '',
    finishingGst: '',
    workTimeRemark: '',
    technician: '',
    quantityUnit: '',
    colors: [],
    sizes: [],
    quantities: {},
  }
}

export function formatColorDisplay(item: StyleColorItem): string {
  const base = item.color.trim()
  const c2 = item.color2.trim()
  const ext = item.colorExt.trim()
  let label = base
  if (c2) label = label ? `${label} (${c2})` : c2
  if (ext) label = label ? `${label} ${ext}` : ext
  return label
}

export function buildSampleOrderTree(rootLabel: string, styleLabel?: string): TreeNodeItem[] {
  return [
    {
      key: 'root',
      label: rootLabel || '<UNTITLED>',
      kind: 'root',
      children: [
        {
          key: 'style-new',
          label: styleLabel?.trim() || '<New>',
          kind: 'style',
          children: [
            { key: 'bom', label: '物料单', kind: 'bom' },
            { key: 'images', label: '图片', kind: 'image' },
            {
              key: 'production-instructions',
              label: '生产指令',
              kind: 'instruction-group',
              children: productionInstructionTypes.map((item) => ({
                key: item.key,
                label: item.label,
                kind: 'instruction' as const,
              })),
            },
          ],
        },
        {
          key: 'terms',
          label: '期限与条件',
          kind: 'terms',
        },
      ],
    },
  ]
}

export const defaultExpandedTreeKeys = ['root', 'style-new', 'production-instructions']

export const seasonOptions = ['SP27', 'SU27', 'FA27', 'HO27', 'APRIL 27']
export const currencyOptions = [
  { label: 'USD - 美元', value: 'USD', rate: '7.2000' },
  { label: 'CNY - 人民币', value: 'CNY', rate: '1.0000' },
  { label: 'EUR - 欧元', value: 'EUR', rate: '7.8500' },
  { label: 'HKD - 港币', value: 'HKD', rate: '0.9200' },
]

export const orderGroupOptions = ['常规组', '快反组', '开发组', '电商组']
export const garmentTypeOptions = ['外套', '夹克', '羽绒服', '风衣', '针织衫', '衬衫', '长裤', '连衣裙']
export const quantityUnitOptions = ['件 (PCS)', '套 (SET)', '打 (DOZ)', '条 (PCS)']
export const sizePresets = ['XS', 'S', 'M', 'L', 'XL', 'XXL', '14', '36', '38', '40', '42', '44']
export const zipperSpecOptions = ['#3', '#4', '#5', '#7', '#8', '#10'] as const

export function createZipperColorMapping(garmentColor = ''): ZipperColorMapping {
  return {
    id: `zcm-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
    garmentColor,
    teethColor: '',
    tapeColorCode: '',
    tapeColorName: '',
  }
}

export function normalizeZipperOpenCloseTypes(item: Pick<BomItem, 'zipperOpenCloseTypes' | 'zipperOpenCloseType'>): ZipperOpenCloseOption[] {
  const valid: ZipperOpenCloseOption[] = ['开', '闭', '导轨']
  const list = Array.isArray(item.zipperOpenCloseTypes) && item.zipperOpenCloseTypes.length > 0
    ? item.zipperOpenCloseTypes.filter((v): v is ZipperOpenCloseOption => valid.includes(v))
    : (item.zipperOpenCloseType ?? '')
        .split(/[,+/、\s]+/)
        .map((v) => v.trim())
        .filter((v): v is ZipperOpenCloseOption => valid.includes(v as ZipperOpenCloseOption))
  if (list.includes('闭')) {
    return ['闭']
  }
  return Array.from(new Set(list))
}

export function cloneBomItem(item: BomItem): BomItem {
  const openCloseTypes = normalizeZipperOpenCloseTypes(item)
  return {
    ...item,
    colorGroup: item.colorGroup ?? '',
    colorGroupMappings: (item.colorGroupMappings ?? []).map((row) => ({ ...row })),
    materialSizes: (item.materialSizes ?? []).map((row) => ({ ...row })),
    zipperOpenCloseTypes: openCloseTypes,
    zipperOpenCloseType: openCloseTypes.join('+'),
    zipperColorMappings: (item.zipperColorMappings ?? []).map((row) => ({ ...row })),
  }
}

export function formatBomMaterialColor(item: BomItem): string {
  const group = (item.colorGroup ?? '').trim()
  if (group && item.colorGroupMappings && item.colorGroupMappings.length > 0) {
    const filled = item.colorGroupMappings.filter((row) => row.materialColor.trim())
    if (filled.length > 0) {
      return filled
        .map((row) => `${row.garmentColor}:${row.materialColor.trim()}`)
        .join(' / ')
    }
    return `颜色组 ${group}`
  }
  return item.materialColor
}

export function formatBomMaterialSize(item: BomItem): string {
  if (item.sizeVariation && item.materialSizes && item.materialSizes.length > 0) {
    const withSpec = item.materialSizes.filter((row) => row.spec.trim())
    if (withSpec.length > 0) {
      return item.materialSizes
        .map((row) => (row.spec.trim() ? `${row.garmentSize}:${row.spec.trim()}` : row.garmentSize))
        .join(' / ')
    }
    return item.materialSizes.map((row) => row.garmentSize).join(' / ')
  }
  return item.materialSize
}

export function createDefaultBomItem(seq: number): BomItem {
  return {
    id: `bom-${Date.now()}-${seq}`,
    seq,
    materialId: null,
    materialType: '',
    itemNo: '',
    materialNo: '',
    description: '',
    detailDescription: '',
    position: '',
    usage: '',
    colorGroup: '',
    colorGroupMappings: [],
    materialColor: '',
    sizeVariation: false,
    materialSize: '',
    materialSizes: [],
    remark: '',
    consumption: '',
    consumptionUnit: '',
    garmentQty: '1',
    wastagePct: '',
    purchaseUnit: '',
    conversionRate: '',
    conversionOp: '/',
    buyer: '',
    supplier: '',
    supplierName: '',
    suggestedCurrency: '',
    suggestedPrice: '',
    priceUnit: '',
    imageUrl: '',
    zipperSpec: '#',
    zipperSliderModel: '',
    zipperOpenCloseType: '开',
    zipperOpenCloseTypes: ['开'],
    zipperOpenWay: '单开',
    zipperInsertDirection: '左',
    zipperColorMappings: [],
  }
}

export function applyMaterialToBomItem(target: BomItem, material: MaterialDetail): void {
  target.materialId = material.id
  target.materialNo = material.code.trim()
  if (material.materialTypeCode?.trim()) {
    target.materialType = material.materialTypeCode.trim()
  }
  const primaryDesc =
    material.majorCategory === '01'
      ? material.description || material.specification || ''
      : material.specification || material.description || ''
  target.description = primaryDesc.trim()

  const detailText = material.detailDescription?.trim()
  if (detailText) {
    target.detailDescription = detailText
  } else if (material.majorCategory === '01') {
    const parts = [
      material.composition?.trim() ? `成份: ${material.composition.trim()}` : '',
      material.gramWeight?.trim() ? `克重: ${material.gramWeight.trim()}` : '',
      material.edgeToEdgeWidth?.trim() ? `边到边门幅: ${material.edgeToEdgeWidth.trim()}` : '',
    ].filter(Boolean)
    target.detailDescription = parts.join('；')
  } else {
    const parts = [
      material.zipperBrand?.trim() ? `品牌: ${material.zipperBrand.trim()}` : '',
      material.zipperMaterial?.trim() ? `材质: ${material.zipperMaterial.trim()}` : '',
    ].filter(Boolean)
    target.detailDescription = parts.join('；')
  }

  if (material.bomUnitCode?.trim()) {
    target.consumptionUnit = material.bomUnitCode.trim()
  }
  const purchaseUnit = (material.purchaseUnitCode || material.bomUnitCode || '').trim()
  if (purchaseUnit) {
    target.purchaseUnit = purchaseUnit
    target.priceUnit = purchaseUnit
  }
  target.imageUrl = material.imageUrl || ''
  target.supplier = ''
  target.supplierName = ''
  target.suggestedCurrency = ''
  target.suggestedPrice = ''
}

export const materialTypeOptions = ['BK', 'FB', 'TR', 'PK', 'LB', 'ZP', 'BT']
export const materialUsageOptions = ['大身面料', '里布', '胆布', '拉链', '纽扣', '织带', '主唛', '洗水唛', '包装袋']
export const unitOptions = ['M', 'Y', 'PCS', 'KG', 'G', 'SET', 'ROLL', 'DOZ']
export const supplierOptions = [
  { code: 'SUP001', name: '杭州锦绣纺织有限公司' },
  { code: 'SUP002', name: '宁波永盛辅料有限公司' },
  { code: 'SUP003', name: '绍兴华宇印染有限公司' },
  { code: 'SUP004', name: 'YKK拉链（中国）有限公司' },
]

export interface ColorPresetOption {
  color: string
  color2: string
  swatchColor: string
}

export const colorPresets: ColorPresetOption[] = [
  { color: 'RED', color2: '红', swatchColor: '#dc2626' },
  { color: 'BLACK', color2: '黑', swatchColor: '#1f2937' },
  { color: 'WHITE', color2: '白', swatchColor: '#ffffff' },
  { color: 'OFF WHITE', color2: '米白', swatchColor: '#f5f5dc' },
  { color: 'NAVY', color2: '藏青', swatchColor: '#1e3a8a' },
  { color: 'BLUE', color2: '蓝', swatchColor: '#2563eb' },
  { color: 'LIGHT BLUE', color2: '浅蓝', swatchColor: '#93c5fd' },
  { color: 'GREY', color2: '灰', swatchColor: '#6b7280' },
  { color: 'LIGHT GREY', color2: '浅灰', swatchColor: '#d1d5db' },
  { color: 'DARK GREY', color2: '深灰', swatchColor: '#374151' },
  { color: 'BEIGE', color2: '米色', swatchColor: '#e7dcc8' },
  { color: 'KHAKI', color2: '卡其', swatchColor: '#c2a878' },
  { color: 'CAMEL', color2: '驼色', swatchColor: '#c19a6b' },
  { color: 'BROWN', color2: '棕', swatchColor: '#78350f' },
  { color: 'GREEN', color2: '绿', swatchColor: '#16a34a' },
  { color: 'OLIVE', color2: '军绿', swatchColor: '#4d7c0f' },
  { color: 'YELLOW', color2: '黄', swatchColor: '#eab308' },
  { color: 'ORANGE', color2: '橙', swatchColor: '#f97316' },
  { color: 'PINK', color2: '粉', swatchColor: '#f472b6' },
  { color: 'PURPLE', color2: '紫', swatchColor: '#7c3aed' },
  { color: 'WINE', color2: '酒红', swatchColor: '#7f1d1d' },
]

export const imageTypeOptions = [
  '<Undefined>',
  '款式图',
  '正面图',
  '背面图',
  '细节图',
  '工艺图',
  '辅料图',
  '色卡图',
  '包装图',
]

export function personnelOptionValue(person: { username: string; displayName: string }): string {
  return person.displayName.trim() || person.username.trim()
}

export function formatPersonnelLabel(person: { username: string; displayName: string }): string {
  const displayName = person.displayName.trim()
  const username = person.username.trim()
  if (!displayName) return username
  if (!username || displayName === username) return displayName
  return `${displayName} (${username})`
}
