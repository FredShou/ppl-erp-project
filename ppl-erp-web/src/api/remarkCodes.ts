import { checkResponse, request } from './http'
import type { RemarkTypeCategory } from './remarkTypes'

export interface RemarkTypeTreeOption {
  id: number
  category: RemarkTypeCategory
  code: string
  description: string
  disabled: boolean
  codeCount: number
}

export interface RemarkCodeFields {
  remarkTypeId: number
  code: string
  content: string
}

export interface RemarkCode {
  id: number
  remarkTypeId: number
  code: string
  content: string
  updatedAt: string
}

export interface RemarkCodePage {
  records: RemarkCode[]
  total: number
}

export interface RemarkCodeFilter {
  remarkTypeId?: number
  keyword: string
}

const endpoint = '/api/base-config/remark-codes'

function filterParams(filter: RemarkCodeFilter) {
  const query = new URLSearchParams()
  if (filter.remarkTypeId !== undefined) query.set('remarkTypeId', String(filter.remarkTypeId))
  if (filter.keyword) query.set('keyword', filter.keyword)
  return query
}

export const remarkCodesApi = {
  listTypes(signal?: AbortSignal) {
    return request<RemarkTypeTreeOption[]>(`${endpoint}/types`, { signal })
  },
  list(filter: RemarkCodeFilter, page: number, size: number, signal?: AbortSignal) {
    const query = filterParams(filter)
    query.set('page', String(page))
    query.set('size', String(size))
    return request<RemarkCodePage>(`${endpoint}?${query}`, { signal })
  },
  save(fields: RemarkCodeFields, id?: number) {
    return request<void>(id === undefined ? endpoint : `${endpoint}/${id}`, {
      method: id === undefined ? 'POST' : 'PUT',
      body: JSON.stringify(fields),
    })
  },
  remove(id: number) {
    return request<void>(`${endpoint}/${id}`, { method: 'DELETE' })
  },
  async export(filter: RemarkCodeFilter) {
    const response = await fetch(`${endpoint}/export?${filterParams(filter)}`)
    if (!response.ok || !response.headers.get('content-type')?.startsWith('text/csv')) {
      await checkResponse<void>(response)
      throw new Error('导出失败，请稍后重试')
    }
    return response.blob()
  },
}
