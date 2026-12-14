import { request } from './http'

export interface StandardTimeActionForm {
  sourceSequence: number | null; actionCode: string; frequency: number | null; machineTime: number | null; manualTime: number | null
}
export interface StandardTimeConfig {
  id: number; sourceFileName: string; sheetName: string; variantNo: number; processName: string
  machineTimeTotal: string; manualTimeTotal: string; totalTmu: string; weightedTmu: string; standardMinutes: string
  disabled: boolean; updatedAt: string
}
export interface StandardTimeConfigForm {
  sourceFileName: string; sheetName: string; variantNo: number; processName: string; actions: StandardTimeActionForm[]
}
export interface StandardTimeAction extends StandardTimeActionForm { id: number; standardTimeId: number; lineNo: number; updatedAt: string }
export interface StandardTimeDetail { config: StandardTimeConfig; actions: StandardTimeAction[] }
export interface StandardTimeFilter { keyword: string; sourceFileName: string; sheetName: string; disabled?: boolean }
interface Page { records: StandardTimeConfig[]; total: number }

function params(filter: StandardTimeFilter, page?: number, size?: number) {
  const query = new URLSearchParams()
  if (filter.keyword) query.set('keyword', filter.keyword)
  if (filter.sourceFileName) query.set('sourceFileName', filter.sourceFileName)
  if (filter.sheetName) query.set('sheetName', filter.sheetName)
  if (filter.disabled !== undefined) query.set('disabled', String(filter.disabled))
  if (page !== undefined) query.set('page', String(page))
  if (size !== undefined) query.set('size', String(size))
  return query
}

export const standardTimesApi = {
  list(filter: StandardTimeFilter, page: number, size: number, signal?: AbortSignal) {
    return request<Page>(`/api/base-config/standard-times?${params(filter, page, size)}`, { signal })
  },
  detail(id: number) { return request<StandardTimeDetail>(`/api/base-config/standard-times/${id}`) },
  save(fields: StandardTimeConfigForm, id?: number) {
    return request<void>(id === undefined ? '/api/base-config/standard-times' : `/api/base-config/standard-times/${id}`, { method: id === undefined ? 'POST' : 'PUT', body: JSON.stringify(fields) })
  },
  setDisabled(id: number, disabled: boolean) { return request<void>(`/api/base-config/standard-times/${id}/status`, { method: 'PATCH', body: JSON.stringify({ disabled }) }) },
  remove(id: number) { return request<void>(`/api/base-config/standard-times/${id}`, { method: 'DELETE' }) },
  removeMany(ids: number[]) { return request<void>('/api/base-config/standard-times/batch-delete', { method: 'POST', body: JSON.stringify({ ids }) }) },
  async export(filter: StandardTimeFilter) {
    const response = await fetch(`/api/base-config/standard-times/export?${params(filter)}`)
    if (!response.ok || !response.headers.get('content-type')?.startsWith('text/csv')) throw new Error('导出失败，请稍后重试')
    return response.blob()
  },
}
