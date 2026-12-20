import { checkResponse, request } from './http'

export interface MaterialTypeFields {
  parentId: number | null
  code: string
  codePrefix: string
  name: string
  name2: string
  majorCategory: string
  disabled: boolean
}

export interface MaterialTypeNode extends MaterialTypeFields {
  id: number
  parentCode: string
  parentName: string
  pathName: string
  level: number
  sortOrder: number
  updatedAt: string
  matched: boolean
  children: MaterialTypeNode[]
}

export interface MaterialTypeTreeResponse {
  records: MaterialTypeNode[]
  total: number
  level1Count: number
  level2Count: number
  level3Count: number
}

export interface MaterialTypeFilter {
  keyword: string
  level?: number
  majorCategory?: string
  disabled?: boolean
}

export const majorCategoryOptions = [
  { value: '01', label: '面料' },
  { value: '02', label: '辅料' },
] as const

const majorCategoryLabelMap: Record<string, string> = {
  '01': '面料',
  '02': '辅料',
}

export function formatMajorCategory(code: string) {
  if (!code) return ''
  return majorCategoryLabelMap[code] ?? code
}

export function levelLabel(level: number) {
  if (level === 1) return '一级分类'
  if (level === 2) return '二级细分'
  return `${level}级`
}

export function levelShortLabel(level: number) {
  if (level === 1) return '一级'
  if (level === 2) return '二级'
  return `L${level}`
}

const ENDPOINT = '/api/base-config/material-types'
const XLSX_TYPE = 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'

function buildFilterParams(filter: MaterialTypeFilter) {
  const query = new URLSearchParams()
  if (filter.keyword) query.set('keyword', filter.keyword)
  if (filter.level !== undefined) query.set('level', String(filter.level))
  if (filter.majorCategory) query.set('majorCategory', filter.majorCategory)
  if (filter.disabled !== undefined) query.set('disabled', String(filter.disabled))
  return query
}

export const materialTypesApi = {
  tree(filter: MaterialTypeFilter, signal?: AbortSignal) {
    const query = buildFilterParams(filter)
    const suffix = query.toString() ? `?${query}` : ''
    return request<MaterialTypeTreeResponse>(`${ENDPOINT}${suffix}`, { signal })
  },
  parents(signal?: AbortSignal) {
    return request<MaterialTypeNode[]>(`${ENDPOINT}/parents`, { signal })
  },
  save(fields: MaterialTypeFields, id?: number) {
    return request<void>(id === undefined ? ENDPOINT : `${ENDPOINT}/${id}`, {
      method: id === undefined ? 'POST' : 'PUT',
      body: JSON.stringify(fields),
    })
  },
  reorder(parentId: number | null, orderedIds: number[]) {
    return request<void>(`${ENDPOINT}/reorder`, {
      method: 'PATCH',
      body: JSON.stringify({ parentId, orderedIds }),
    })
  },
  setDisabled(id: number, disabled: boolean) {
    return request<void>(`${ENDPOINT}/${id}/status`, {
      method: 'PATCH',
      body: JSON.stringify({ disabled }),
    })
  },
  remove(id: number) {
    return request<void>(`${ENDPOINT}/${id}`, { method: 'DELETE' })
  },
  async exportWorkbook(filter: MaterialTypeFilter) {
    const query = buildFilterParams(filter)
    const suffix = query.toString() ? `?${query}` : ''
    const response = await fetch(`${ENDPOINT}/export.xlsx${suffix}`)
    if (!response.ok || !response.headers.get('content-type')?.startsWith(XLSX_TYPE)) {
      await checkResponse<void>(response)
      throw new Error('导出失败，请稍后重试')
    }
    return response.blob()
  },
}
