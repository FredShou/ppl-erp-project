import { createBaseConfigApi, request } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export const planningLevelLabels = {
  WORK_ORDER: '按工作单预留',
  ORDER_GROUP: '按订单组预留',
  WAREHOUSE: '按仓库预留',
} as const

export type MaterialPlanningLevel = keyof typeof planningLevelLabels

export type MaterialMajorCategory = '01' | '02'

export const majorCategoryLabels: Record<MaterialMajorCategory, string> = {
  '01': '面料',
  '02': '辅料',
}

export const ZIPPER_BRAND_OPTIONS = [
  'YKK',
  'RIRI',
  'Lampo',
  'IDEAL Fastener',
  'YBS',
  'Talon',
  'SBS（浔兴）',
  'SAB（伟星）',
  'YCC（东龙）',
  'HSD（华圣达）',
  'CMZ（驰马）',
  '3F（福兴）',
  'KEE（开易）',
  '和合（HEHE）',
] as const

export const ZIPPER_MATERIAL_OPTIONS = [
  '尼龙',
  '尼龙隐形',
  '尼龙防水',
  '树脂',
  '金属',
] as const

export interface MaterialFields {
  materialTypeId: number | null
  code: string
  description: string
  edgeToEdgeWidth: string
  cuttableWidth: string
  composition: string
  gramWeight: string
  specification: string
  zipperBrand: string
  zipperMaterial: string
  bomUnitId: number | null
  purchaseUnitId: number | null
  inventoryUnitId: number | null
  planningLevel: MaterialPlanningLevel
  deliveryDays: number | null
  oneTimeReceipt: boolean
  underReceiptPercent: number | null
  overReceiptPercent: number | null
  detailDescription: string
  imageObjectKey: string
  attributes: Record<string, string>
}

export interface MaterialItem extends BaseConfigRecord {
  materialTypeId: number
  materialTypeCode: string
  materialTypeName: string
  majorCategory: MaterialMajorCategory
  code: string
  description: string
  edgeToEdgeWidth: string
  cuttableWidth: string
  composition: string
  gramWeight: string
  specification: string
  zipperBrand: string
  zipperMaterial: string
  bomUnitId: number | null
  bomUnitCode: string
  bomUnitName: string
  purchaseUnitId: number | null
  purchaseUnitCode: string
  purchaseUnitName: string
  inventoryUnitId: number | null
  inventoryUnitCode: string
  inventoryUnitName: string
  planningLevel: MaterialPlanningLevel
  deliveryDays: number | null
  oneTimeReceipt: boolean
  underReceiptPercent: number | null
  overReceiptPercent: number | null
  imageUrl: string
  updatedBy: string
}

export interface MaterialDetail extends MaterialItem {
  detailDescription: string
  imageObjectKey: string
  attributes: Record<string, string>
}

export interface MaterialFilter extends BaseConfigFilter {
  majorCategory?: MaterialMajorCategory
  materialTypeId?: number
  planningLevel?: MaterialPlanningLevel
}

export interface MaterialAttributeDef {
  key: string
  label: string
}

export interface MaterialTypeOption {
  id: number
  parentId: number | null
  level: number
  code: string
  codePrefix: string
  majorCategory: MaterialMajorCategory
  name: string
  name2: string
  pathName: string
  leaf: boolean
  attributeDefs: MaterialAttributeDef[]
  disabled: boolean
}

export interface MaterialUnitOption {
  id: number
  code: string
  name: string
  unitType: string
  unitTypeLabel: string
  disabled: boolean
}

export interface MaterialPartnerOption {
  id: number
  code: string
  name: string
  currencyCode: string
  disabled: boolean
}

export interface MaterialCurrencyOption {
  code: string
  name: string
  disabled: boolean
}

export interface MaterialOptions {
  materialTypes: MaterialTypeOption[]
  measurementUnits: MaterialUnitOption[]
  customers: MaterialPartnerOption[]
  suppliers: MaterialPartnerOption[]
  currencies: MaterialCurrencyOption[]
  zipperBrands?: string[]
  zipperMaterials?: string[]
  zipperSliders?: string[]
  zipperTeethColors?: string[]
}

export interface MaterialImageUploadResult {
  objectKey: string
  url: string
  filename: string
  contentType: string
  size: number
  uploadedAt: string
}

export interface MaterialEsSyncResult {
  indexName: string
  syncedCount: number
  durationMs: number
  rebuilt: boolean
}

export interface MaterialEsStatus {
  enabled: boolean
  connected: boolean
  indexName: string
  indexExists: boolean
  documentCount: number
  ikAvailable: boolean
  message: string
}

const endpoint = '/api/base-config/materials'

export const materialsApi = {
  ...createBaseConfigApi<MaterialFields, MaterialItem, MaterialFilter>(
    endpoint,
    (query, filter) => {
      if (filter.majorCategory) query.set('majorCategory', filter.majorCategory)
      if (filter.materialTypeId !== undefined) query.set('materialTypeId', String(filter.materialTypeId))
      if (filter.planningLevel) query.set('planningLevel', filter.planningLevel)
    },
  ),
  saveDetail(fields: MaterialFields, id?: number) {
    return request<MaterialDetail>(id === undefined ? endpoint : `${endpoint}/${id}`, {
      method: id === undefined ? 'POST' : 'PUT',
      body: JSON.stringify(fields),
    })
  },
  options(signal?: AbortSignal) {
    return request<MaterialOptions>(`${endpoint}/options`, { signal })
  },
  nextCode(materialTypeId: number, signal?: AbortSignal) {
    return request<string>(`${endpoint}/next-code?materialTypeId=${materialTypeId}`, { signal })
  },
  detail(id: number, signal?: AbortSignal) {
    return request<MaterialDetail>(`${endpoint}/${id}`, { signal })
  },
  uploadImage(file: File, code?: string) {
    const formData = new FormData()
    formData.append('file', file)
    if (code?.trim()) {
      formData.append('code', code.trim())
    }
    return request<MaterialImageUploadResult>(`${endpoint}/images/upload`, {
      method: 'POST',
      body: formData,
    })
  },
  syncEs(rebuild = true) {
    return request<MaterialEsSyncResult>(`${endpoint}/sync-es?rebuild=${rebuild}`, {
      method: 'POST',
    })
  },
  esStatus(signal?: AbortSignal) {
    return request<MaterialEsStatus>(`${endpoint}/es-status`, { signal })
  },
}
