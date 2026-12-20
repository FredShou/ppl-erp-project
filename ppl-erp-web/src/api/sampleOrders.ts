import { request } from './http'
import type {
  MaterialDetail,
  MaterialFilter,
  MaterialItem,
  MaterialOptions,
} from './materials'
import type {
  BomItem,
  SampleOrderFormData,
  SampleOrderImageItem,
  SampleOrderInstructions,
  SampleStyleFormData,
} from '../views/product-development/sampleOrderModel'

export interface SampleOrderSeasonOption {
  seasonCode: string
  options: string[]
}

export interface SampleOrderSalesGroupOption {
  code: string
  description: string
}

export interface SampleOrderSampleTypeOption {
  code: string
  description: string
}

export type SampleOrderPartnerKind = 'CUSTOMER' | 'AGENT' | 'MANUFACTURER'

export interface SampleOrderPartnerOption {
  id: number
  code: string
  name: string
}

export interface SampleOrderCurrencyOption {
  id: number
  code: string
  name: string
  exchangeRate: string | number | null
}

export interface SampleOrderPersonnelOption {
  id: number
  username: string
  displayName: string
}

export interface SampleOrderPersonnelOptions {
  merchandisers: SampleOrderPersonnelOption[]
  patternMakers: SampleOrderPersonnelOption[]
  technicians: SampleOrderPersonnelOption[]
  buyers: SampleOrderPersonnelOption[]
}

export interface SampleOrderNoResult {
  sampleOrderNo: string
  seq: number
}

export interface SampleOrderSummary {
  id: number
  sampleOrderNo: string
  groupName: string
  orderDate: string
  season: string
  styleNo: string
  styleName: string
  customer: string
  factory: string
  sampleType: string
  deliveryDate: string
  merchandiser: string
  orderStatus: string
  imageUrl: string
  createdBy: string
  createdAt: string
  updatedBy: string
  updatedAt: string
}

export interface SampleOrderPage {
  records: SampleOrderSummary[]
  total: number
}

export interface SampleOrderMaterialPage {
  records: MaterialItem[]
  total: number
}

export interface SampleOrderBaseSnapshot {
  form: SampleOrderFormData
  style: SampleStyleFormData
  bomItems: BomItem[]
  images: SampleOrderImageItem[]
  instructions: SampleOrderInstructions
}

export interface SampleOrderSavePayload {
  form: SampleOrderFormData
  style: SampleStyleFormData
  bomItems: BomItem[]
  images: SampleOrderImageItem[]
  instructions: SampleOrderInstructions
  draft?: boolean
  baseVersion?: number
  base?: SampleOrderBaseSnapshot | null
}

export interface SampleOrderDetail {
  id: number
  version?: number
  merged?: boolean
  mergedWithOperator?: string
  form: SampleOrderFormData
  style: Partial<SampleStyleFormData> | null
  bomItems: BomItem[] | null
  images: SampleOrderImageItem[] | null
  instructions: SampleOrderInstructions | null
}

export interface SampleOrderConflictItem {
  conflictId: string
  section: string
  field: string
  path: string
  baseValue: string
  serverValue: string
  localValue: string
  serverUpdatedBy: string
  serverUpdatedAt: string
}

export interface SampleOrderConflictPayload {
  latest: SampleOrderDetail
  mergedDraft: SampleOrderDetail
  conflicts: SampleOrderConflictItem[]
}

export interface SampleOrderImageUploadResult {
  objectKey: string
  url: string
  originalFilename: string
  contentType: string
  size: number
  lastModified?: string | null
}

export interface SampleOrderChangeItem {
  section: string
  field: string
  changeType: 'ADD' | 'UPDATE' | 'REMOVE' | string
  oldValue: string
  newValue: string
}

export interface SampleOrderChangeLog {
  id: number
  sampleOrderId: number
  sampleOrderNo: string
  action: string
  actionLabel: string
  summary: string
  changes: SampleOrderChangeItem[]
  operator: string
  createdAt: string
}

export interface SampleOrderChangeLogPage {
  records: SampleOrderChangeLog[]
  total: number
}

export const sampleOrdersApi = {
  list(keyword = '', page = 1, size = 20, signal?: AbortSignal) {
    const query = new URLSearchParams({
      page: String(page),
      size: String(size),
    })
    if (keyword.trim()) {
      query.set('keyword', keyword.trim())
    }
    return request<SampleOrderPage>(`/api/product-development/sample-orders?${query}`, { signal })
  },
  detail(id: number) {
    return request<SampleOrderDetail>(`/api/product-development/sample-orders/${id}`)
  },
  changeLogs(id: number, page = 1, size = 20, signal?: AbortSignal) {
    const query = new URLSearchParams({
      page: String(page),
      size: String(size),
    })
    return request<SampleOrderChangeLogPage>(
      `/api/product-development/sample-orders/${id}/change-logs?${query}`,
      { signal },
    )
  },
  create(payload: SampleOrderSavePayload) {
    return request<SampleOrderDetail>('/api/product-development/sample-orders', {
      method: 'POST',
      body: JSON.stringify(payload),
    })
  },
  update(id: number, payload: SampleOrderSavePayload) {
    return request<SampleOrderDetail>(`/api/product-development/sample-orders/${id}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    })
  },
  remove(id: number) {
    return request<void>(`/api/product-development/sample-orders/${id}`, {
      method: 'DELETE',
    })
  },
  nextOrderNo() {
    return request<SampleOrderNoResult>('/api/product-development/sample-orders/next-no', {
      method: 'POST',
    })
  },
  seasonOptions() {
    return request<SampleOrderSeasonOption[]>('/api/product-development/sample-orders/season-options')
  },
  salesGroupOptions(signal?: AbortSignal) {
    return request<SampleOrderSalesGroupOption[]>('/api/product-development/sample-orders/sales-group-options', { signal })
  },
  sampleTypeOptions(signal?: AbortSignal) {
    return request<SampleOrderSampleTypeOption[]>('/api/product-development/sample-orders/sample-type-options', { signal })
  },
  partnerOptions(kind: SampleOrderPartnerKind, keyword = '', size = 100, signal?: AbortSignal) {
    const query = new URLSearchParams({
      kind,
      size: String(size),
    })
    if (keyword.trim()) {
      query.set('keyword', keyword.trim())
    }
    return request<SampleOrderPartnerOption[]>(`/api/product-development/sample-orders/partner-options?${query}`, { signal })
  },
  currencyOptions(signal?: AbortSignal) {
    return request<SampleOrderCurrencyOption[]>('/api/product-development/sample-orders/currency-options', { signal })
  },
  personnelOptions(signal?: AbortSignal) {
    return request<SampleOrderPersonnelOptions>('/api/product-development/sample-orders/personnel-options', { signal })
  },
  materialOptions(signal?: AbortSignal) {
    return request<MaterialOptions>('/api/product-development/sample-orders/material-options', { signal })
  },
  listMaterials(filter: Partial<MaterialFilter> = {}, page = 1, size = 20, signal?: AbortSignal) {
    const query = new URLSearchParams({
      page: String(page),
      size: String(size),
    })
    if (filter.keyword?.trim()) query.set('keyword', filter.keyword.trim())
    if (filter.majorCategory) query.set('majorCategory', filter.majorCategory)
    if (filter.materialTypeId !== undefined) query.set('materialTypeId', String(filter.materialTypeId))
    if (filter.planningLevel) query.set('planningLevel', filter.planningLevel)
    if (filter.disabled !== undefined) query.set('disabled', String(filter.disabled))
    return request<SampleOrderMaterialPage>(`/api/product-development/sample-orders/materials?${query}`, { signal })
  },
  materialDetail(id: number, signal?: AbortSignal) {
    return request<MaterialDetail>(`/api/product-development/sample-orders/materials/${id}`, { signal })
  },
  materialByCode(code: string, signal?: AbortSignal) {
    const query = new URLSearchParams({ code: code.trim() })
    return request<MaterialDetail>(`/api/product-development/sample-orders/materials/by-code?${query}`, { signal })
  },
  uploadImage(file: File, orderNo?: string, styleNo?: string) {
    const formData = new FormData()
    formData.append('file', file)
    if (orderNo?.trim()) formData.append('orderNo', orderNo.trim())
    if (styleNo?.trim()) formData.append('styleNo', styleNo.trim())
    return request<SampleOrderImageUploadResult>('/api/product-development/sample-orders/images/upload', {
      method: 'POST',
      body: formData,
    })
  },
  imageLibrary() {
    return request<SampleOrderImageUploadResult[]>('/api/product-development/sample-orders/images/library')
  },
  deleteImage(objectKey: string) {
    const query = new URLSearchParams({ objectKey }).toString()
    return request<void>(`/api/product-development/sample-orders/images?${query}`, {
      method: 'DELETE',
    })
  },
}
