import { createBaseConfigApi, request } from './baseConfig'
import type { BaseConfigFilter, BaseConfigRecord } from './baseConfig'

export interface SizeFields {
  groupCode: string
  code: string
  seqNo: number
}

export interface SizeRecord extends SizeFields, BaseConfigRecord {}

export interface SizeFilter extends BaseConfigFilter {
  groupCode?: string
}

export const sizesApi = createBaseConfigApi<SizeFields, SizeRecord, SizeFilter>(
  '/api/base-config/sizes',
  (query, filter) => {
    if (filter.groupCode) query.set('groupCode', filter.groupCode)
  },
)

export function listSizeGroups() {
  return request<string[]>('/api/base-config/sizes/groups')
}
