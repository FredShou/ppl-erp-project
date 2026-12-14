import { checkResponse, request } from './http'

export { request } from './http'

export interface BaseConfigRecord {
  id: number
  disabled: boolean
  updatedAt: string
}

export interface BaseConfigFilter {
  keyword: string
  disabled?: boolean
}

interface BaseConfigPage<Row> {
  records: Row[]
  total: number
}

export function createBaseConfigApi<Fields, Row extends BaseConfigRecord, Filter extends BaseConfigFilter>(
  endpoint: string,
  addFilterParams?: (query: URLSearchParams, filter: Filter) => void,
  spreadsheetExport = false,
) {
  function filterParams(filter: Filter) {
    const query = new URLSearchParams()
    if (filter.keyword) query.set('keyword', filter.keyword)
    if (filter.disabled !== undefined) query.set('disabled', String(filter.disabled))
    addFilterParams?.(query, filter)
    return query
  }

  return {
    list(filter: Filter, page: number, size: number, signal: AbortSignal) {
      const query = filterParams(filter)
      query.set('page', String(page))
      query.set('size', String(size))
      return request<BaseConfigPage<Row>>(`${endpoint}?${query}`, { signal })
    },
    save(fields: Fields, id?: number) {
      return request<void>(id === undefined ? endpoint : `${endpoint}/${id}`, {
        method: id === undefined ? 'POST' : 'PUT',
        body: JSON.stringify(fields),
      })
    },
    setDisabled(id: number, disabled: boolean) {
      return request<void>(`${endpoint}/${id}/status`, {
        method: 'PATCH',
        body: JSON.stringify({ disabled }),
      })
    },
    remove(id: number) {
      return request<void>(`${endpoint}/${id}`, { method: 'DELETE' })
    },
    removeMany(ids: number[]) {
      return request<void>(`${endpoint}/batch-delete`, { method: 'POST', body: JSON.stringify({ ids }) })
    },
    async export(filter: Filter) {
      const path = spreadsheetExport ? 'export.xlsx' : 'export'
      const contentType = spreadsheetExport
        ? 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'
        : 'text/csv'
      const response = await fetch(`${endpoint}/${path}?${filterParams(filter)}`)
      if (!response.ok || !response.headers.get('content-type')?.startsWith(contentType)) {
        await checkResponse<void>(response)
        throw new Error('导出失败，请稍后重试')
      }
      return response.blob()
    },
  }
}
